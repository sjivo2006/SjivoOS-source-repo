// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.system.ErrnoException
import android.system.Os
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.regex.Pattern

/**
 * Direct Kotlin ports of the host-side probes, device specs, and runtime rules from the
 * uploaded tiann/iDroid panel sources (Device.java, Setup.java, Gpu.java, ThermalSnapshot.java,
 * PhoneDisplay.java). Adapted for sjivoOS with full HiSilicon Kirin 9000 / 990 5G support.
 */
data class IdroidDeviceSpec(
    val id: String,
    val model: String,
    val displayName: String,
    val system: String,
    val version: String,
    val build: String,
    val ipswUrl: String,
    val ipswSizeBytes: Long,
    val downloadSizeBytes: Long,
    val storageNeededBytes: Long,
    val members: List<String>,
    val isOta: Boolean = false
)

enum class PhantomStatus(val label: String) {
    NONE("Niewymagane (Android < 12)"),
    OFF("Wyłączony (gotowy)"),
    ADB("Potwierdzony przez ADB"),
    ON("Aktywny (wymaga wyłączenia)")
}

enum class IdroidDriverMode(val label: String) {
    AUTO("Auto (systemowy → PanVK/Turnip)"),
    PANVK("PanVK (Mesa ARM Mali)"),
    TURNIP("Turnip (Mesa Adreno)"),
    SYSTEM("Systemowy sterownik GPU")
}

object IdroidCoreBridge {

    const val PHANTOM_ADB_COMMANDS =
        "adb shell device_config set_sync_disabled_for_tests persistent\n" +
            "adb shell device_config put activity_manager max_phantom_processes 2147483647\n" +
            "adb shell settings put global settings_enable_monitor_phantom_procs false"

    /** Exact 6 systems and official Apple CDN URLs from uploaded Device_85d1b34b.java */
    val officialDevices: List<IdroidDeviceSpec> = listOf(
        IdroidDeviceSpec(
            id = "phone",
            model = "iPhone14,7",
            displayName = "iPhone 14 (domyślny)",
            system = "iOS",
            version = "27.2.1",
            build = "24B156",
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/c88fcdd7-5c0b-4f57-81f3-42fc081327fc/iPhone14,7_27.2.1_24B156_Restore.ipsw",
            ipswSizeBytes = 11_435_790_353L,
            downloadSizeBytes = 51_588L + 8_965_061L + 2_415_919_104L + 8_388_608_000L,
            storageNeededBytes = 50_000_000_000L,
            members = listOf(
                "Firmware/all_flash/DeviceTree.d27ap.im4p",
                "141-08824-252.dmg",
                "141-09773-235.dmg.aea",
                "141-10327-223.dmg.aea"
            )
        ),
        IdroidDeviceSpec(
            id = "pad",
            model = "iPad14,1",
            displayName = "iPad mini (6. gen)",
            system = "iPadOS",
            version = "27.2.1",
            build = "24B156",
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/3817acb0-03ca-45b0-9e74-e37622c5d7a6/iPad_Fall_2021_27.2.1_24B156_Restore.ipsw",
            ipswSizeBytes = 11_076_975_641L,
            downloadSizeBytes = 40_094L + 8_965_061L + 2_415_919_104L + 8_053_063_680L,
            storageNeededBytes = 50_000_000_000L,
            members = listOf(
                "Firmware/all_flash/DeviceTree.j310ap.im4p",
                "141-08824-252.dmg",
                "141-09336-234.dmg.aea",
                "141-10472-224.dmg.aea"
            )
        ),
        IdroidDeviceSpec(
            id = "mac",
            model = "MacBookAir10,1",
            displayName = "MacBook Air (M1)",
            system = "macOS",
            version = "27.2.1",
            build = "26B131",
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/c202a724-db7e-4d56-917b-110aa0226507/UniversalMac_27.2.1_26B131_Restore.ipsw",
            ipswSizeBytes = 25_595_954_706L,
            downloadSizeBytes = 43_125L + 32_865_328L + 2_415_919_104L + 11_274_289_152L,
            storageNeededBytes = 65_000_000_000L,
            members = listOf(
                "Firmware/all_flash/DeviceTree.j313ap.im4p",
                "141-12233-179.dmg",
                "141-12293-176.dmg.aea",
                "141-12228-174.dmg.aea"
            )
        ),
        IdroidDeviceSpec(
            id = "watch",
            model = "Watch7,1",
            displayName = "Apple Watch Series 9",
            system = "watchOS",
            version = "27.2",
            build = "24S118",
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/fullrestores/142-48899/8300757E-0764-4393-ACB8-F3B486BF7D19/Watch7,1_27.2_24S118_Restore.ipsw",
            ipswSizeBytes = 5_578_255_034L,
            downloadSizeBytes = 39_628L + 5_033_164_800L,
            storageNeededBytes = 24_000_000_000L,
            members = listOf(
                "Firmware/all_flash/DeviceTree.n207sap.im4p",
                "141-08453-168.dmg.aea"
            )
        ),
        IdroidDeviceSpec(
            id = "homeview",
            model = "HomeAccessory17,1",
            displayName = "Apple HomeView",
            system = "HomeView Software",
            version = "27.3",
            build = "24V669",
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/3f1c29a3-3ef4-4b35-b4fd-c3db59a4fe11/HomeAccessory17,1,HomeAccessory17,2_27.3_24V669_Restore.ipsw",
            ipswSizeBytes = 8_534_079_936L,
            downloadSizeBytes = 48_783L + 7_449_083_904L,
            storageNeededBytes = 29_000_000_000L,
            members = listOf(
                "Firmware/all_flash/DeviceTree.j490ap.im4p",
                "141-74088-081.dmg.aea"
            )
        ),
        IdroidDeviceSpec(
            id = "tv",
            model = "AppleTV14,1",
            displayName = "Apple TV 4K",
            system = "tvOS",
            version = "27.3",
            build = "24K312",
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/a93d10cd-4d00-446a-9de2-b795e2d4c68e/com_apple_MobileAsset_SoftwareUpdate/e5684ea174d0f327dbd3b8ecb297520eb0aa24f6d6d0a79facce1273800e80b3.aea",
            ipswSizeBytes = 4_966_055_936L,
            downloadSizeBytes = 4_966_055_936L,
            storageNeededBytes = 26_000_000_000L,
            members = listOf("e5684ea174d0f327dbd3b8ecb297520eb0aa24f6d6d0a79facce1273800e80b3.aea"),
            isOta = true
        )
    )

    val phoneDisplayWidths = listOf(320, 346, 360, 390, 406, 460, 520)

    /** Direct port of Setup.kernelRelease() */
    fun kernelRelease(): String = runCatching { Os.uname().release }.getOrElse {
        System.getProperty("os.version").orEmpty().ifBlank { "unknown" }
    }

    /** Direct port of Setup.kernelVersionOk() */
    fun kernelVersionOk(release: String, minMajor: Int, minMinor: Int): Boolean {
        val parts = release.split(Regex("[.-]"))
        return try {
            val major = parts[0].toInt()
            val minor = parts[1].toInt()
            major > minMajor || (major == minMajor && minor >= minMinor)
        } catch (_: RuntimeException) {
            true
        }
    }

    /**
     * Direct port of Setup.kernelOk(Boolean pauth):
     * Calls Linux prctl(60 / PR_PAC_SET_ENABLED_KEYS, 0, 0, 0, 0) safely.
     */
    fun kernelPacProbeOk(pauth: Boolean?): Boolean {
        if (pauth == false) return kernelVersionOk(kernelRelease(), 4, 19)
        return try {
            Os.prctl(60 /* PR_PAC_SET_ENABLED_KEYS */, 0L, 0L, 0L, 0L)
            true
        } catch (_: ErrnoException) {
            pauth == null && kernelVersionOk(kernelRelease(), 5, 13)
        } catch (_: Throwable) {
            kernelVersionOk(kernelRelease(), 5, 13)
        }
    }

    /** Direct port of Gpu.hasMaliKbase() — essential for Huawei P50 Pro (Kirin 9000) & P40 Pro (Kirin 990 5G) */
    fun hasMaliKbase(): Boolean =
        runCatching { File("/dev/mali0").exists() || File("/dev/mali").exists() }.getOrDefault(false)

    /** Direct port of Setup.batteryUnrestricted(Context) */
    fun batteryUnrestricted(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    /** Direct port of Setup.phantom(Context) */
    fun phantomStatus(context: Context): PhantomStatus {
        if (Build.VERSION.SDK_INT < 31) return PhantomStatus.NONE
        val flag = "settings_enable_monitor_phantom_procs"
        var value: String? = runCatching {
            Settings.Global.getString(context.contentResolver, flag)
        }.getOrNull()
        if (value.isNullOrEmpty()) {
            value = readSystemProperty("persist.sys.fflag.override.$flag")
        }
        val flagOn = value.isNullOrEmpty() || value.equals("true", ignoreCase = true)
        return if (!flagOn) PhantomStatus.OFF else PhantomStatus.ON
    }

    private fun readSystemProperty(name: String): String? {
        return runCatching {
            val p = ProcessBuilder("/system/bin/getprop", name).redirectErrorStream(true).start()
            try {
                BufferedReader(InputStreamReader(p.inputStream)).use { it.readLine()?.trim() }
            } finally {
                p.destroy()
            }
        }.getOrNull()
    }

    /**
     * Direct port of ThermalSnapshot.describe() — reads real CPU cluster frequencies,
     * Mali/KGSL GPU frequency, and thermal zone temperatures straight from /sys.
     */
    fun readThermalSnapshot(context: Context): String {
        val sys = File("/sys")
        val status = if (Build.VERSION.SDK_INT >= 29) {
            runCatching {
                context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: -1
            }.getOrDefault(-1)
        } else -1
        val levels = listOf("none", "light", "moderate", "severe", "critical", "emergency", "shutdown")
        val statusText = when {
            status < 0 -> "niedostępny"
            status < levels.size -> levels[status]
            else -> status.toString()
        }
        val sb = StringBuilder()
        sb.append("Status termiczny: ").append(statusText)
        sb.append("\nCPU (kHz): ").append(sampleSysfs(File(sys, "devices/system/cpu/cpufreq"), "policy[0-9]+", "scaling_cur_freq", 12))
        val gpuFreq = readSysNumber(File(sys, "class/kgsl/kgsl-3d0/gpuclk"), false)
        sb.append("\nGPU (Hz): ").append(
            gpuFreq?.let { "kgsl-3d0=$it" }
                ?: sampleSysfs(File(sys, "class/devfreq"), "([a-z0-9._:-]+[.:])?(gpu|mali|kgsl-3d0)", "cur_freq", 8)
        )
        sb.append("\nStrefy termiczne: ").append(sampleSysfs(File(sys, "class/thermal"), "thermal_zone[0-9]+", "temp", 10))
        return sb.toString()
    }

    private fun sampleSysfs(dir: File, pattern: String, attribute: String, limit: Int): String {
        val out = StringBuilder()
        runCatching {
            val regex = Pattern.compile(pattern)
            val names = dir.list { _, name ->
                name.length <= 64 && regex.matcher(name.lowercase(Locale.ROOT)).matches()
            } ?: return@runCatching
            names.sortWith(compareBy({ it.length }, { it }))
            for (i in 0 until minOf(limit, names.size)) {
                val node = File(dir, names[i])
                val value = readSysNumber(File(node, attribute), attribute == "temp") ?: continue
                if (out.isNotEmpty()) out.append(", ")
                out.append(names[i])
                if (attribute == "temp") {
                    val type = readSysText(File(node, "type"))
                    if (type != null && type.matches(Regex("[a-zA-Z0-9_.: -]+"))) {
                        out.append('(').append(type).append(')')
                    }
                }
                out.append('=').append(value)
            }
        }
        return if (out.isEmpty()) "brak dostępu sysfs" else out.toString()
    }

    private fun readSysNumber(file: File, allowNegative: Boolean): String? {
        val v = readSysText(file) ?: return null
        val regex = if (allowNegative) Regex("-?[0-9]{1,10}") else Regex("[0-9]{1,12}")
        return if (v.matches(regex)) v else null
    }

    private fun readSysText(file: File): String? {
        return runCatching {
            FileInputStream(file).use { input ->
                val data = ByteArray(128)
                var n = 0
                while (n < data.size) {
                    val read = input.read(data, n, data.size - n)
                    if (read <= 0) break
                    n += read
                }
                if (n <= 0 || n == data.size) null else String(data, 0, n, StandardCharsets.US_ASCII).trim()
            }
        }.getOrNull()
    }
}
