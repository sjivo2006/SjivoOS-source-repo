package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Display
import java.io.File
import kotlin.math.roundToInt

object HostHardwareInspector {

    const val PROFILE_P50_PRO = "kirin_9000_p50_pro"
    const val PROFILE_P40_PRO = "kirin_990_p40_pro"
    const val PROFILE_UNIVERSAL = "universal_arm64"

    private val P50_PRO_CODES = listOf("JAD-LX9", "JAD-AL00", "JAD-AL50", "JAD-AL60", "HWJAD", "KIRIN9000", "HI36A0")
    private val P40_PRO_CODES = listOf("ELS-NX9", "ELS-N04", "ELS-AN00", "ELS-TN00", "HWELS", "KIRIN990", "HI3690", "ELS-N29", "ELS-N39")

    fun inspect(context: Context): HostTelemetry {
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Nieznany" }
        val model = Build.MODEL.orEmpty().ifBlank { "Urządzenie Android" }
        val deviceCode = Build.DEVICE.orEmpty().ifBlank { "unknown" }
        val hardware = Build.HARDWARE.orEmpty().ifBlank { "unknown" }
        val board = Build.BOARD.orEmpty().ifBlank { "unknown" }
        val socRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }

        val cpuInfoText = readCpuInfoSafe()
        val socLabel = when {
            socRaw.isNotBlank() && socRaw != "unknown" -> socRaw
            cpuInfoText.contains("hi36a0", ignoreCase = true) ||
                hardware.contains("kirin9000", ignoreCase = true) -> "HiSilicon Kirin 9000"
            cpuInfoText.contains("hi3690", ignoreCase = true) ||
                hardware.contains("kirin990", ignoreCase = true) -> "HiSilicon Kirin 990 5G"
            else -> "$hardware ($board)"
        }

        val supported64 = Build.SUPPORTED_64_BIT_ABIS.toList()
        val primaryAbi = supported64.firstOrNull()
            ?: Build.SUPPORTED_ABIS.firstOrNull()
            ?: "unknown"
        val isArm64 = supported64.any { it.contains("arm64", ignoreCase = true) }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        val totalRamMb = (memoryInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val availableRamMb = (memoryInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(0)

        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalStorageGb = statFs?.let {
            (it.totalBytes / (1024f * 1024f * 1024f))
        } ?: 0f
        val freeStorageGb = statFs?.let {
            (it.availableBytes / (1024f * 1024f * 1024f))
        } ?: 0f

        val pm = context.packageManager
        val vulkanFeature = pm.systemAvailableFeatures.firstOrNull {
            it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
        }
        val vulkanSupported = vulkanFeature != null
        val vulkanVersionLabel = vulkanFeature?.let { feature ->
            val v = feature.version
            val major = (v shr 22) and 0x3FF
            val minor = (v shr 12) and 0x3FF
            "Vulkan $major.$minor"
        } ?: "Brak wsparcia Vulkan"

        val kvmFile = File("/dev/kvm")
        val kvmNodeExists = runCatching { kvmFile.exists() }.getOrDefault(false)
        val kvmAccessible = runCatching { kvmNodeExists && kvmFile.canRead() && kvmFile.canWrite() }.getOrDefault(false)

        val displayManager = context.getSystemService(DisplayManager::class.java)
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val maxRefreshRateHz = defaultDisplay?.supportedModes
            ?.maxOfOrNull { it.refreshRate.roundToInt() }
            ?: defaultDisplay?.refreshRate?.roundToInt()
            ?: 60

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val batteryTempC = tempTenths / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cpuFlagsSummary = extractCpuFlags(cpuInfoText)
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val fingerprint = listOf(manufacturer, model, deviceCode, hardware, board, socRaw, cpuInfoText.take(400))
            .joinToString(" ")
            .uppercase()

        val detectedKirinProfileId = when {
            P50_PRO_CODES.any { fingerprint.contains(it) } || fingerprint.contains("P50 PRO") -> PROFILE_P50_PRO
            P40_PRO_CODES.any { fingerprint.contains(it) } || fingerprint.contains("P40 PRO") -> PROFILE_P40_PRO
            else -> null
        }

        val probes = listOf(
            HardwareProbeItem(
                id = "abi_arm64",
                title = "Architektura ARM64 (AArch64)",
                value = primaryAbi,
                detail = if (isArm64) {
                    "Wykryto natywne wsparcie 64-bit ARM — wymagane do uruchamiania kodu iOS bez emulacji CPU."
                } else {
                    "Host nie zgłasza ABI arm64-v8a (${primaryAbi}). Tryb natywny sjikernel może wymagać translacji lub podglądu."
                },
                status = if (isArm64) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            HardwareProbeItem(
                id = "kvm_el2",
                title = "Węzeł hiperwizora /dev/kvm (EL2)",
                value = when {
                    kvmAccessible -> "Dostępny (R/W)"
                    kvmNodeExists -> "Istnieje (brak uprawnień)"
                    else -> "Niedostępny w jądrze"
                },
                detail = when {
                    kvmAccessible -> "Pełny dostęp do rozszerzeń wirtualizacji ARMv8 EL2 / Stage-2."
                    kvmNodeExists -> "Jądro eksportuje /dev/kvm, ale SELinux/uprawnienia blokują bezpośredni dostęp użytkownika."
                    else -> "Standardowe jądro Android/EMUI nie udostępnia /dev/kvm — zalecany tryb natywny seccomp (sjikernel)."
                },
                status = when {
                    kvmAccessible -> ProbeStatus.PASS
                    kvmNodeExists -> ProbeStatus.WARN
                    else -> ProbeStatus.WARN
                }
            ),
            HardwareProbeItem(
                id = "vulkan_pipeline",
                title = "Potok sprzętowy Vulkan (Metal2Vulkan)",
                value = vulkanVersionLabel,
                detail = if (vulkanSupported) {
                    "GPU udostępnia sterownik Vulkan gotowy do translacji shaderów Metal → SPIR-V."
                } else {
                    "Brak sprzętowego Vulkan — interfejs przełączy się na wolniejsze renderowanie CPU."
                },
                status = if (vulkanSupported) ProbeStatus.PASS else ProbeStatus.FAIL
            ),
            HardwareProbeItem(
                id = "ram_arena",
                title = "Pamięć operacyjna (arena XNU)",
                value = "${availableRamMb} / ${totalRamMb} MB",
                detail = if (totalRamMb >= 6000) {
                    "Wystarczająca ilość RAM dla SpringBoard, dyld shared cache i bufora Metal2Vulkan."
                } else {
                    "Zalecane min. 6 GB RAM. Dla stabilności ustaw arenę XNU na 2048–2560 MB i skalę 2×."
                },
                status = if (totalRamMb >= 6000) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            HardwareProbeItem(
                id = "kirin_detect",
                title = "Profil HiSilicon Kirin (P50 / P40 Pro)",
                value = when (detectedKirinProfileId) {
                    PROFILE_P50_PRO -> "Huawei P50 Pro · Kirin 9000"
                    PROFILE_P40_PRO -> "Huawei P40 Pro · Kirin 990 5G"
                    else -> "Inny host ARM64"
                },
                detail = when (detectedKirinProfileId) {
                    PROFILE_P50_PRO -> "Automatycznie dopasowano strojenie Mali-G78 MP24, klastry A77/A55 i profil termiczny."
                    PROFILE_P40_PRO -> "Automatycznie dopasowano strojenie Mali-G76 MP16, klastry A76/A55 i AFBC."
                    else -> "Możesz ręcznie przełączyć się na gotowy profil Huawei P50 Pro (Kirin 9000) lub P40 Pro (Kirin 990 5G)."
                },
                status = if (detectedKirinProfileId != null) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            HardwareProbeItem(
                id = "lse_atomics",
                title = "Instrukcje ARMv8.1 LSE (atomics)",
                value = if (cpuFlagsSummary.contains("atomics", ignoreCase = true)) "Wspierane" else "Nie wykryto",
                detail = if (cpuFlagsSummary.contains("atomics", ignoreCase = true)) {
                    "Rdzenie CPU wspierają sprzętowe instrukcje atomowe LSE wymagane przez tiann/iDroid."
                } else {
                    "iDroid wymaga procesora ARM64 z instrukcjami LSE (atomics) — Kirin 9000 i Kirin 990 5G wspierają ARMv8.2-A LSE."
                },
                status = if (cpuFlagsSummary.contains("atomics", ignoreCase = true)) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            run {
                val kernelRaw = IdroidCoreBridge.kernelRelease()
                val hasPac = cpuFlagsSummary.contains("paca", ignoreCase = true) ||
                    cpuFlagsSummary.contains("pacg", ignoreCase = true) ||
                    cpuFlagsSummary.contains("pac", ignoreCase = true)
                val kernelOk = IdroidCoreBridge.kernelPacProbeOk(if (cpuFlagsSummary.isBlank()) null else hasPac)
                HardwareProbeItem(
                    id = "linux_kernel",
                    title = "Jądro Linux (${if (hasPac) "PR_PAC / 5.13+" else "4.19+ bez PAuth"})",
                    value = kernelRaw.take(18),
                    detail = if (kernelOk) {
                        "Sonda jądra Os.uname / prctl(PR_PAC_SET_ENABLED_KEYS) zakończona pomyślnie."
                    } else {
                        "Starsze jądro ($kernelRaw) — iDroid wymaga Linux 4.19+ (bez PAuth) lub 5.13+ / 5.10 GKI z PAC prctl."
                    },
                    status = if (kernelOk) ProbeStatus.PASS else ProbeStatus.WARN
                )
            },
            run {
                val hasMali = IdroidCoreBridge.hasMaliKbase()
                HardwareProbeItem(
                    id = "mali_kbase",
                    title = "Interfejs ARM Mali kbase (/dev/mali0)",
                    value = if (hasMali) "Wykryto Mali kbase" else "Brak /dev/mali0",
                    detail = if (hasMali) {
                        "Wykryto węzeł jądra Mali — sterownik Mesa PanVK (libvulkan_panfrost.so) może działać na Kirin 9000 / 990 5G."
                    } else {
                        "Ten host nie używa sterownika ARM Mali kbase (normalne na Snapdragon / emulatorze)."
                    },
                    status = if (hasMali) ProbeStatus.PASS else ProbeStatus.WARN
                )
            },
            run {
                val phantom = IdroidCoreBridge.phantomStatus(context)
                HardwareProbeItem(
                    id = "phantom_procs",
                    title = "Limit procesów potomnych (Phantom Procs)",
                    value = phantom.label,
                    detail = when (phantom) {
                        PhantomStatus.NONE -> "Android < 12 nie ogranicza liczby procesów potomnych (32)."
                        PhantomStatus.OFF -> "Monitor wyłączony — Android nie zabije daemonów iOS (launchd/fork)."
                        PhantomStatus.ADB -> "Potwierdzone przez użytkownika poleceniem ADB."
                        PhantomStatus.ON -> "Android 12+ może zabić launchd sygnałem SIGKILL (137). Wyłącz ograniczenie w Opcjach programisty."
                    },
                    status = when (phantom) {
                        PhantomStatus.NONE, PhantomStatus.OFF, PhantomStatus.ADB -> ProbeStatus.PASS
                        PhantomStatus.ON -> ProbeStatus.WARN
                    }
                )
            },
            HardwareProbeItem(
                id = "battery_unrestricted",
                title = "Optymalizacja baterii (tło iOS)",
                value = if (IdroidCoreBridge.batteryUnrestricted(context)) "Bez ograniczeń" else "Ograniczona",
                detail = if (IdroidCoreBridge.batteryUnrestricted(context)) {
                    "Android nie uśpi procesów SjivoOS w tle."
                } else {
                    "Wyłącz optymalizację baterii dla SjivoOS, aby uniknąć ubijania procesów na EMUI / Android."
                },
                status = if (IdroidCoreBridge.batteryUnrestricted(context)) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            HardwareProbeItem(
                id = "android_gpu_floor",
                title = "Próg Android 11+ dla hosta Vulkan",
                value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                detail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    "Spełnia wymaganie Android 11+ dla biblioteki Vulkan GPU host (reims-vgpu / PanVK)."
                } else {
                    "Android 10 i starsze nie wspierają sprzętowego hosta GPU — dostępne tylko wolne renderowanie CPU."
                },
                status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ProbeStatus.PASS else ProbeStatus.FAIL
            ),
            HardwareProbeItem(
                id = "storage_ipsw",
                title = "Przestrzeń dyskowa na IPSW / APFS",
                value = "%.1f GB wolne".format(freeStorageGb),
                detail = if (freeStorageGb >= 50f) {
                    "Spełnia pełne wymaganie tiann/iDroid (~50 GB na iOS, rootfs i dyld_shared_cache)."
                } else {
                    "tiann/iDroid zaleca ~50 GB wolnej pamięci na iOS (24–65 GB zależnie od systemu)."
                },
                status = if (freeStorageGb >= 50f) ProbeStatus.PASS else ProbeStatus.WARN
            )
        )

        return HostTelemetry(
            manufacturer = manufacturer,
            model = model,
            deviceCode = deviceCode,
            hardware = hardware,
            board = board,
            socLabel = socLabel,
            androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "?" },
            apiLevel = Build.VERSION.SDK_INT,
            cpuCores = cpuCores,
            primaryAbi = primaryAbi,
            isArm64 = isArm64,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            totalStorageGb = totalStorageGb,
            freeStorageGb = freeStorageGb,
            vulkanSupported = vulkanSupported,
            vulkanVersionLabel = vulkanVersionLabel,
            kvmNodeExists = kvmNodeExists,
            kvmAccessible = kvmAccessible,
            maxRefreshRateHz = maxRefreshRateHz,
            batteryPercent = batteryPercent,
            batteryTempC = batteryTempC,
            isCharging = isCharging,
            cpuFlagsSummary = cpuFlagsSummary,
            detectedKirinProfileId = detectedKirinProfileId,
            probes = probes
        )
    }

    private fun readCpuInfoSafe(): String {
        return runCatching {
            val f = File("/proc/cpuinfo")
            if (f.exists() && f.canRead()) {
                f.useLines { lines -> lines.take(80).joinToString("\n") }
            } else ""
        }.getOrDefault("")
    }

    private fun extractCpuFlags(cpuInfo: String): String {
        val featuresLine = cpuInfo.lineSequence()
            .firstOrNull { it.startsWith("Features", ignoreCase = true) }
            ?.substringAfter(":", "")
            ?.trim()
            .orEmpty()
        if (featuresLine.isBlank()) return "asimd · crc32 · aes (szacowane)"
        val tokens = featuresLine.split(" ").filter { it.isNotBlank() }
        val interesting = listOf("fp", "asimd", "aes", "pmull", "sha1", "sha2", "crc32", "atomics", "fphp", "dotprod", "pac", "paca", "bti", "mte")
        val matched = tokens.filter { it.lowercase() in interesting }.distinct()
        return if (matched.isNotEmpty()) matched.joinToString(" · ") else tokens.take(8).joinToString(" · ")
    }

    fun detectOptimalGpuMode(): String {
        val hw = Build.HARDWARE.lowercase()
        val board = Build.BOARD.lowercase()
        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.lowercase() else ""
        val cpu = readCpuInfoSafe().lowercase()

        return when {
            hw.contains("adreno") || board.contains("qcom") || soc.contains("snapdragon") || cpu.contains("qcom") -> "MESA_TURNIP"
            hw.contains("mali") || hw.contains("kirin") || cpu.contains("kirin") || cpu.contains("exynos") || cpu.contains("tensor") -> "MESA_PANVK"
            else -> "MESA_PANVK"
        }
    }
}
