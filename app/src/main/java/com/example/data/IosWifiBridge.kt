// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.*
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.net.Inet4Address
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

object IosWifiBridge {
    private const val MAGIC = 0x46574449
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var receiver: BroadcastReceiver? = null

    @SuppressLint("MissingPermission")
    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockFile = File(home, "wifi.sock")
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val wm = app.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        val publish = {
            runCatching {
                val active = cm.activeNetwork
                val caps = active?.let { cm.getNetworkCapabilities(it) }
                val props = active?.let { cm.getLinkProperties(it) }
                val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

                val powered = wm?.isWifiEnabled == true || isWifi
                val associated = isWifi

                var rssi = -52
                var freq = 5180
                var speed = 866
                var ssid = "Android Wi-Fi"
                var bssid = byteArrayOf(0x02, 0xd2.toByte(), 0x7a, 0x00, 0x00, 0x02)

                if (Build.VERSION.SDK_INT >= 29 && caps?.transportInfo is WifiInfo) {
                    val info = caps.transportInfo as WifiInfo
                    rssi = info.rssi
                    freq = info.frequency
                    speed = info.linkSpeed
                    val rawSsid = info.ssid
                    if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>") {
                        ssid = rawSsid.removeSurrounding("\"")
                    }
                    val rawBssid = info.bssid
                    if (!rawBssid.isNullOrBlank()) {
                        bssid = parseMac(rawBssid) ?: bssid
                    }
                } else if (wm != null) {
                    runCatching {
                        val info = wm.connectionInfo
                        if (info != null) {
                            rssi = info.rssi
                            freq = info.frequency
                            speed = info.linkSpeed
                            val rawSsid = info.ssid
                            if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>") {
                                ssid = rawSsid.removeSurrounding("\"")
                            }
                            val rawBssid = info.bssid
                            if (!rawBssid.isNullOrBlank()) {
                                bssid = parseMac(rawBssid) ?: bssid
                            }
                        }
                    }
                }

                var ip4 = ByteArray(4)
                var mask4 = ByteArray(4)
                var gw4 = ByteArray(4)

                if (props != null) {
                    for (la in props.linkAddresses) {
                        val addr = la.address
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            ip4 = addr.address
                            val prefix = la.prefixLength.coerceIn(0, 32)
                            val m = if (prefix == 0) 0 else (0xffffffffL shl (32 - prefix)).toInt()
                            mask4[0] = ((m ushr 24) and 0xff).toByte()
                            mask4[1] = ((m ushr 16) and 0xff).toByte()
                            mask4[2] = ((m ushr 8) and 0xff).toByte()
                            mask4[3] = (m and 0xff).toByte()
                            break
                        }
                    }
                    for (ri in props.routes) {
                        val gw = ri.gateway
                        if (ri.isDefaultRoute && gw is Inet4Address) {
                            gw4 = gw.address
                            break
                        }
                    }
                }

                val ssidBytes = ssid.toByteArray(StandardCharsets.UTF_8)
                val buf = ByteBuffer.allocate(88).order(ByteOrder.LITTLE_ENDIAN).apply {
                    putInt(MAGIC)
                    putInt(if (powered) 1 else 0)
                    putInt(if (associated) 1 else 0)
                    putInt(rssi)
                    putInt(freq)
                    putInt(speed)
                    put(ip4)
                    put(mask4)
                    put(gw4)
                    putInt(minOf(ssidBytes.size, 32))
                    val ssidField = ByteArray(32)
                    System.arraycopy(ssidBytes, 0, ssidField, 0, minOf(ssidBytes.size, 32))
                    put(ssidField)
                    put(bssid, 0, 6)
                    put(3.toByte())
                    put(0.toByte())
                    putInt(0)
                    putInt(0)
                }

                FileOutputStream(sockFile, true).use { it.write(buf.array()) }
                BridgeLogger.log(app, "wifi", "Published Wi-Fi state: SSID=$ssid, RSSI=$rssi dBm")
            }
        }

        if (callback == null) {
            callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { publish() }
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) { publish() }
                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) { publish() }
                override fun onLost(network: Network) { publish() }
            }.also {
                val req = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build()
                runCatching { cm.registerNetworkCallback(req, it) }
            }
        }

        if (receiver == null) {
            receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) { publish() }
            }.also {
                val filter = IntentFilter().apply {
                    addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                    addAction(WifiManager.RSSI_CHANGED_ACTION)
                    addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    app.registerReceiver(it, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    app.registerReceiver(it, filter)
                }
            }
        }
        publish()
    }

    fun stop(context: Context) {
        val app = context.applicationContext
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        callback?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        callback = null
        receiver?.let { runCatching { app.unregisterReceiver(it) } }
        receiver = null
    }

    private fun parseMac(s: String?): ByteArray? {
        if (s.isNullOrBlank() || s == "02:00:00:00:00:00") return null
        val parts = s.split(":")
        if (parts.size != 6) return null
        return try {
            ByteArray(6) { i -> parts[i].toInt(16).toByte() }
        } catch (_: Exception) {
            null
        }
    }
}
