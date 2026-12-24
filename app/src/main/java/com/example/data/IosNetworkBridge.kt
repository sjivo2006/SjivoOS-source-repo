// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.RouteInfo
import android.os.Build
import android.system.Os
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.Inet4Address
import java.nio.charset.StandardCharsets
import java.util.LinkedHashSet

/**
 * Port of tiann/iDroid NetworkLink.java.
 * Publishes host IPv4 routes (16-byte records) and DNS servers into the app's runtime dir
 * so libikernel.so can route iOS traffic through the Android default network.
 */
object IosNetworkBridge {

    private var active: Bridge? = null

    @Synchronized
    fun start(context: Context, home: File) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        if (active?.home == home) return
        active?.stop(cm)
        active = Bridge(cm, home).also { it.start() }
    }

    @Synchronized
    fun stop() {
        val cm = active?.cm
        if (cm != null) active?.stop(cm)
        active = null
    }

    private class Bridge(val cm: ConnectivityManager, val home: File) : ConnectivityManager.NetworkCallback() {
        private var defaultNetwork: Network? = null
        private val caps = HashMap<Network, NetworkCapabilities>()

        fun start() {
            runCatching {
                defaultNetwork = cm.activeNetwork
                cm.registerDefaultNetworkCallback(this)
                refresh()
            }
        }

        fun stop(cm: ConnectivityManager) {
            runCatching { cm.unregisterNetworkCallback(this) }
        }

        override fun onAvailable(network: Network) {
            defaultNetwork = network
            refresh()
        }

        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            defaultNetwork = network
            refresh()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            caps[network] = capabilities
            refresh()
        }

        override fun onLost(network: Network) {
            if (defaultNetwork == network) defaultNetwork = null
            caps.remove(network)
            refresh()
        }

        private fun refresh() {
            val def = defaultNetwork ?: runCatching { cm.activeNetwork }.getOrNull()
            val lp = def?.let { runCatching { cm.getLinkProperties(it) }.getOrNull() }
            val tmp = File(home, "network-v4.tmp")
            val dnsTmp = File(home, "network-dns.tmp")

            runCatching {
                val seen = LinkedHashSet<Int>()
                DataOutputStream(FileOutputStream(tmp)).use { out ->
                    if (lp != null) {
                        val hasDefault = hasFullV4Default(lp)
                        val gw = if (hasDefault) selectDefaultGateway(lp.routes) else ByteArray(4)
                        val flags = flags(
                            caps[def] ?: runCatching { cm.getNetworkCapabilities(def) }.getOrNull(),
                            lp.interfaceName
                        ) or if (hasDefault) 1 else 0
                        for (a: LinkAddress in lp.linkAddresses) {
                            val addr = a.address as? Inet4Address ?: continue
                            val bytes = addr.address
                            val ip = ((bytes[0].toInt() and 0xff) shl 24) or
                                ((bytes[1].toInt() and 0xff) shl 16) or
                                ((bytes[2].toInt() and 0xff) shl 8) or (bytes[3].toInt() and 0xff)
                            if (ip == 0 || !seen.add(ip)) continue
                            val prefix = a.prefixLength
                            val mask = if (prefix <= 0) 0 else -1 shl (32 - prefix)
                            out.write(bytes)
                            out.writeInt(mask)
                            out.write(gw)
                            out.writeInt(flags)
                        }
                    }
                }
                val dns = StringBuilder()
                if (lp != null && !privateDnsActive(lp)) {
                    val servers = LinkedHashSet<String>()
                    for (s in lp.dnsServers) {
                        val host = s?.hostAddress ?: continue
                        if (s.isAnyLocalAddress || s.isLoopbackAddress) continue
                        if (s is Inet4Address && servers.size < 4) servers.add(host)
                    }
                    for (s in lp.dnsServers) {
                        val host = s?.hostAddress ?: continue
                        if (s.isAnyLocalAddress || s.isLoopbackAddress) continue
                        if (s !is Inet4Address && servers.size < 8) servers.add(host)
                    }
                    for (s in servers) dns.append(s).append('\n')
                }
                FileOutputStream(dnsTmp).use { it.write(dns.toString().toByteArray(StandardCharsets.UTF_8)) }
                if (!tmp.renameTo(File(home, "network-v4"))) throw java.io.IOException("network-v4 rename")
                if (!dnsTmp.renameTo(File(home, "network-dns"))) throw java.io.IOException("network-dns rename")
            }.onFailure {
                tmp.delete(); dnsTmp.delete()
                File(home, "network-v4").delete()
                File(home, "network-dns").delete()
            }
        }

        private fun flags(caps: NetworkCapabilities?, iface: String?): Int {
            if (caps == null) return 36 or indexBits(iface)
            var v = 36
            val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
                (Build.VERSION.SDK_INT >= 30 && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED))
            if (!unmetered) v = v or 64
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) v = v or 2
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) v = v or 8
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) v = v or 16
            }
            return v or indexBits(iface)
        }

        private fun indexBits(name: String?): Int {
            if (name == null || Build.VERSION.SDK_INT < 26) return 0
            return runCatching {
                val idx = Os.if_nametoindex(name)
                if (idx > 0 && idx <= 0xffffff) idx shl 8 else 0
            }.getOrDefault(0)
        }

        private fun hasFullV4Default(lp: LinkProperties): Boolean {
            val ranges = ArrayList<LongArray>()
            for (r: RouteInfo in lp.routes) {
                if (Build.VERSION.SDK_INT >= 33 && r.type != RouteInfo.RTN_UNICAST) continue
                val dest = r.destination.address as? Inet4Address ?: continue
                val p = r.destination.prefixLength
                if (p == 0) return true
                val b = dest.address
                var start = 0L
                for (x in b) start = (start shl 8) or (x.toLong() and 0xff)
                ranges.add(longArrayOf(start, start + (1L shl (32 - p))))
            }
            ranges.sortBy { it[0] }
            var end = 0L
            for (r in ranges) {
                if (r[0] > end) return false
                end = maxOf(end, r[1])
                if (end == (1L shl 32)) return true
            }
            return false
        }

        private fun selectDefaultGateway(routes: List<RouteInfo>): ByteArray {
            var half: ByteArray? = null
            for (r: RouteInfo in routes) {
                if (Build.VERSION.SDK_INT >= 33 && r.type != RouteInfo.RTN_UNICAST) continue
                if (r.destination.address !is Inet4Address) continue
                if (r.isDefaultRoute) {
                    val g = r.gateway
                    return if (g is Inet4Address && !g.isAnyLocalAddress) g.address else ByteArray(4)
                }
                if (half == null && r.destination.prefixLength == 1) {
                    val first = r.destination.address.address[0].toInt() and 0xff
                    val g = r.gateway
                    if ((first == 0 || first == 128) && g is Inet4Address && !g.isAnyLocalAddress) {
                        half = g.address
                    }
                }
            }
            return half ?: ByteArray(4)
        }

        private fun privateDnsActive(lp: LinkProperties): Boolean =
            Build.VERSION.SDK_INT >= 28 && (lp.privateDnsServerName != null || lp.isPrivateDnsActive)
    }
}
