package com.example.data

import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BootStyle(val code: String, val label: String) {
    GLOW("glow", "Sjivo Neon Glow"),
    APPLE_CLASSIC("apple_classic", "Klasyczne Apple Logo"),
    CYBERPUNK("cyberpunk", "Cyberpunk Matrix"),
    DYNAMIC_WAVE("dynamic_wave", "iOS Dynamic Wave"),
    VERBOSE("verbose", "Szczegółowy dmesg"),
    MINIMAL("minimal", "Minimalistyczny pasek");

    companion object {
        fun fromCode(code: String?): BootStyle =
            entries.firstOrNull { it.code == code } ?: GLOW
    }
}

object SjivoUiPrefs {
    private const val PREFS_NAME = "sjivo_ui_prefs"
    private const val KEY_BOOT_ANIM_ENABLED = "boot_anim_enabled"
    private const val KEY_BOOT_STYLE = "boot_style"
    private const val KEY_SHOW_HUD_DEFAULT = "show_hud_default"

    fun isBootAnimEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BOOT_ANIM_ENABLED, true)

    fun setBootAnimEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BOOT_ANIM_ENABLED, enabled)
            .apply()
    }

    fun getBootStyle(context: Context): BootStyle {
        val code = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BOOT_STYLE, BootStyle.GLOW.code)
        return BootStyle.fromCode(code)
    }

    fun setBootStyle(context: Context, style: BootStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BOOT_STYLE, style.code)
            .apply()
    }

    fun isHudDefault(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_HUD_DEFAULT, true)

    fun setHudDefault(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_HUD_DEFAULT, enabled)
            .apply()
    }
}

object DiagnosticsExporter {
    fun buildReport(
        context: Context,
        telemetry: HostTelemetry?,
        runtime: NativeRuntimeReport?,
        activeProfile: VmProfileEntity?,
        logs: List<KernelLogEntity>
    ): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val phantom = IdroidCoreBridge.phantomStatus(context)
        val batteryFree = IdroidCoreBridge.batteryUnrestricted(context)
        val sb = StringBuilder()
        sb.appendLine("=== SjivoOS v0.1 beta — Diagnostics Report ===")
        sb.appendLine("Generated: $ts")
        sb.appendLine("Creator: SJIVO (@sjivo2006.techtok)")
        sb.appendLine()
        sb.appendLine("[Host Hardware]")
        if (telemetry != null) {
            sb.appendLine("Device: ${telemetry.manufacturer} ${telemetry.model}")
            sb.appendLine("Android: ${telemetry.androidVersion} (SDK ${android.os.Build.VERSION.SDK_INT})")
            sb.appendLine("SoC: ${telemetry.socLabel}")
            sb.appendLine("ABI: ${telemetry.primaryAbi} | Cores: ${telemetry.cpuCores}")
            sb.appendLine("RAM: ${telemetry.availableRamMb} / ${telemetry.totalRamMb} MB free")
            sb.appendLine("Storage: ${"%.1f".format(telemetry.freeStorageGb)} / ${"%.0f".format(telemetry.totalStorageGb)} GB free")
            sb.appendLine("Vulkan: ${if (telemetry.vulkanSupported) telemetry.vulkanVersionLabel else "N/A"}")
            sb.appendLine("Display: ${telemetry.maxRefreshRateHz} Hz | Battery: ${telemetry.batteryPercent}% (${"%.1f".format(telemetry.batteryTempC)}°C)")
            sb.appendLine("KVM: ${if (telemetry.kvmAccessible) "RW" else if (telemetry.kvmNodeExists) "LOCKED" else "NONE"}")
        } else {
            sb.appendLine("Telemetry not yet collected.")
        }
        sb.appendLine()
        sb.appendLine("[Android Prep]")
        sb.appendLine("Phantom Process Killer: ${phantom.label}")
        sb.appendLine("Battery Unrestricted: $batteryFree")
        sb.appendLine()
        sb.appendLine("[Active Profile]")
        if (activeProfile != null) {
            sb.appendLine("Name: ${activeProfile.name}")
            sb.appendLine("Mode: ${activeProfile.executionMode} | GPU: ${activeProfile.gpuBackend}")
            sb.appendLine("RAM Arena: ${activeProfile.allocatedRamMb} MB | Thermal: ${activeProfile.thermalProfile}")
        } else {
            sb.appendLine("None")
        }
        sb.appendLine()
        sb.appendLine("[Native Engine]")
        if (runtime != null) {
            sb.appendLine("Version: ${runtime.engineVersion}")
            sb.appendLine("Can Boot Real iOS: ${runtime.canBootRealIos}")
            sb.appendLine("All Binaries Present: ${runtime.allBinariesPresent}")
            sb.appendLine("Guest Assets: ${runtime.hasGuestAssets}")
            sb.appendLine("Prepared rootfs: ${runtime.hasPreparedRootfs}")
            runtime.components.forEach {
                sb.appendLine("  - ${it.fileName}: ${if (it.present) "OK" else "MISSING"}")
            }
        }
        sb.appendLine()
        sb.appendLine("[Recent sjikernel Logs (${minOf(logs.size, 40)})]")
        val logFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        logs.take(40).reversed().forEach { log ->
            sb.appendLine("${logFmt.format(Date(log.timestampMs))} [${log.level}/${log.tag}] ${log.message}")
        }
        sb.appendLine()
        sb.appendLine("[gpu-host.log]")
        sb.appendLine(NativeRuntimeManager.readLogTail(context, "gpu-host.log", 4000))
        return sb.toString()
    }

    /** Zapisuje raport i wszystkie logi jako ZIP w Pobranych i otwiera udostępnianie (Android 10+). */
    fun shareZip(context: Context, title: String, report: String) {
        if (android.os.Build.VERSION.SDK_INT < 29) return shareText(context, title, report)
        runCatching {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "sjivoos-logi-${System.currentTimeMillis()}.zip")
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            }
            val uri = context.contentResolver.insert(
                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
            )!!
            java.util.zip.ZipOutputStream(context.contentResolver.openOutputStream(uri)!!).use { zip ->
                // 1. Main report
                zip.putNextEntry(java.util.zip.ZipEntry("raport.txt"))
                zip.write(report.toByteArray())

                // 2. All root sjivoos logs
                val sjivoosDir = java.io.File(context.filesDir, "sjivoos")
                sjivoosDir.listFiles()?.filter { it.isFile && it.extension == "log" }?.forEach { log ->
                    zip.putNextEntry(java.util.zip.ZipEntry(log.name))
                    log.inputStream().use { it.copyTo(zip) }
                }

                // 3. All bridge logs
                val bridgesDir = java.io.File(sjivoosDir, "bridges")
                if (bridgesDir.exists()) {
                    bridgesDir.listFiles()?.filter { it.isFile && it.extension == "log" }?.forEach { log ->
                        zip.putNextEntry(java.util.zip.ZipEntry("bridges/${log.name}"))
                        log.inputStream().use { it.copyTo(zip) }
                    }
                }

                // 4. Complete hardware system info
                zip.putNextEntry(java.util.zip.ZipEntry("system_info.txt"))
                val sysInfo = buildString {
                    appendLine("Build.FINGERPRINT: ${android.os.Build.FINGERPRINT}")
                    appendLine("Build.HARDWARE: ${android.os.Build.HARDWARE}")
                    appendLine("Build.BOARD: ${android.os.Build.BOARD}")
                    appendLine("Build.MANUFACTURER: ${android.os.Build.MANUFACTURER}")
                    appendLine("Build.MODEL: ${android.os.Build.MODEL}")
                    appendLine("Build.DEVICE: ${android.os.Build.DEVICE}")
                    appendLine("Build.PRODUCT: ${android.os.Build.PRODUCT}")
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        appendLine("Build.SOC_MODEL: ${android.os.Build.SOC_MODEL}")
                    }
                    appendLine()
                    appendLine("=== /proc/cpuinfo ===")
                    appendLine(runCatching { java.io.File("/proc/cpuinfo").readText() }.getOrDefault("N/A"))
                }
                zip.write(sysInfo.toByteArray())
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
        }.onFailure { shareText(context, title, report) }
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, title))
        }
    }
}
