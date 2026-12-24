package com.example.data

enum class NavTab(val label: String) {
    DASHBOARD("Start"),
    SPEC("Spec"),
    VIRTUALIZATION("Wirtualizacja"),
    IMAGES("Obrazy"),
    SETTINGS("Ustawienia")
}

enum class EngineType(
    val title: String,
    val shortLabel: String,
    val description: String
) {
    IDROID(
        title = "Silnik tiann/iDroid (OS Rootfs / XNU Compatibility)",
        shortLabel = "iDroid",
        description = "Wirtualizacja iDroid z pełnym rozpakowywaniem IPSW rootfs i emulacją XNU."
    ),
    ASOFT(
        title = "Silnik ASoft iOS Subsystem (alpersamur3)",
        shortLabel = "ASoft iOS",
        description = "Niezależny podsystem translacyjny ASoft dla bezpośredniego uruchamiania IPA bez kolizji z iDroid."
    )
}

enum class ExecutionMode(
    val title: String,
    val shortLabel: String,
    val description: String,
    val available: Boolean = true
) {
    NATIVE_SECCOMP(
        title = "Natywny seccomp (sjikernel)",
        shortLabel = "seccomp",
        description = "Bezpośrednie wykonanie kodu ARM64 z przechwytywaniem syscalli svc #0x80 (BSD / Mach IPC / IOKit) bez narzutu hiperwizora.",
        available = true
    )
}

enum class GpuBackend(
    val title: String,
    val shortLabel: String,
    val note: String
) {
    MALI_VULKAN_DIRECT(
        title = "Mali Vulkan 1.2 (Kirin Direct)",
        shortLabel = "Mali Vulkan",
        note = "Zoptymalizowany pod Mali-G78 MP24 (Kirin 9000) i Mali-G76 MP16 (Kirin 990 5G) z obsługą ASTC i AFBC."
    ),
    METAL_TO_VULKAN(
        title = "Metal2Vulkan (reims-vgpu)",
        shortLabel = "Metal2Vulkan",
        note = "Translacja shaderów AIR/Metal do SPIR-V na żywo z buforowaniem potoków."
    ),
    MESA_PANVK(
        title = "Panfrost / PanVK (Eksperymentalny)",
        shortLabel = "PanVK",
        note = "Otwarty sterownik Vulkan dla architektury ARM Bifrost/Valhall (wymaga jądra Linux z DRM)."
    ),
    MESA_TURNIP(
        title = "Mesa Turnip (Adreno / Snapdragon)",
        shortLabel = "Turnip Adreno",
        note = "Sterownik Vulkan z kompilacją shaderów SPIR-V dla procesorów Qualcomm Snapdragon (Adreno 6xx/7xx, np. P50 Pro Snapdragon)."
    ),
    SOFTWARE_CPU(
        title = "Renderowanie programowe (CPU)",
        shortLabel = "CPU Fallback",
        note = "Awaryjny tryb renderowania SwiftShader/LLVMpipe bez użycia sprzętowego GPU."
    )
}

enum class RefreshRateMode(val label: String, val hzValue: Int?) {
    AUTO("Auto", null),
    HZ_165("165 Hz", 165),
    HZ_144("144 Hz", 144),
    HZ_120("120 Hz", 120),
    HZ_90("90 Hz", 90),
    HZ_60("60 Hz", 60),
    HZ_30("30 Hz", 30)
}

enum class RenderScaleMode(val label: String, val description: String) {
    AUTO("Auto", "Dopasowane do gęstości ekranu i temperatury SoC"),
    SCALE_3X("3× (Retina)", "Pełna ostrość UI iOS — wyższe obciążenie Mali GPU"),
    SCALE_2X("2× (Wydajność)", "Lepsza płynność i niższe temperatury na Kirin 990/9000")
}

enum class ThermalProfile(val label: String, val description: String) {
    PERFORMANCE("Wydajność", "Pełne taktowanie Prime Cortex-A77/A76 bez limitu 60 FPS"),
    BALANCED("Zrównoważony", "Dynamiczny governor big.LITTLE i kontrola temperatury <42°C"),
    ECO("Oszczędny", "Priorytet rdzeni Cortex-A55 i ograniczenie potoku GPU do 60 Hz")
}

const val PROFILE_FLAGSHIP_ANDROID = "android_flagship_perf"
const val PROFILE_LOW_END_ANDROID = "android_low_end_lite"

enum class PerformancePreset {
    FLAGSHIP_PERFORMANCE,
    BALANCED,
    LOW_END_LITE
}

fun PerformancePreset.localizedShort(isPl: Boolean): String = when (this) {
    PerformancePreset.FLAGSHIP_PERFORMANCE -> if (isPl) "Mocny" else "Flagship"
    PerformancePreset.BALANCED -> if (isPl) "Balans" else "Balanced"
    PerformancePreset.LOW_END_LITE -> if (isPl) "Słabszy" else "Lite"
}

fun PerformancePreset.localizedTitle(isPl: Boolean): String = when (this) {
    PerformancePreset.FLAGSHIP_PERFORMANCE -> if (isPl) "Mocny Android (Performance)" else "Flagship Android (Performance)"
    PerformancePreset.BALANCED -> if (isPl) "Zrównoważony (Balanced)" else "Balanced"
    PerformancePreset.LOW_END_LITE -> if (isPl) "Słabszy Android (Lite / Eco)" else "Low-End Android (Lite / Eco)"
}

fun PerformancePreset.localizedSubtitle(isPl: Boolean): String = when (this) {
    PerformancePreset.FLAGSHIP_PERFORMANCE -> if (isPl) {
        "Snapdragon / Dimensity / Exynos 8–16 GB RAM · 120 Hz · Async Vulkan"
    } else {
        "Snapdragon / Dimensity / Exynos 8–16 GB RAM · 120 Hz · Async Vulkan"
    }
    PerformancePreset.BALANCED -> if (isPl) {
        "Optymalny kompromis płynności i temperatur dla większości urządzeń"
    } else {
        "Best balance of smoothness and thermals for most devices"
    }
    PerformancePreset.LOW_END_LITE -> if (isPl) {
        "4–6 GB RAM / starsze SoC · skala 2× · 60 Hz · mała arena RAM · Eco"
    } else {
        "4–6 GB RAM / older SoCs · 2× scale · 60 Hz · compact RAM arena · Eco"
    }
}

fun PerformancePreset.computeRamMb(totalRamMb: Int): Int {
    val safeTotal = totalRamMb.coerceAtLeast(3072)
    return when (this) {
        PerformancePreset.FLAGSHIP_PERFORMANCE ->
            ((safeTotal * 0.55f).toInt() / 256 * 256).coerceIn(3072, 6144)
        PerformancePreset.BALANCED ->
            ((safeTotal * 0.45f).toInt() / 256 * 256).coerceIn(2560, 4096)
        PerformancePreset.LOW_END_LITE ->
            ((safeTotal * 0.35f).toInt() / 256 * 256).coerceIn(1536, 2560)
    }
}

fun PerformancePreset.specSummary(telemetry: HostTelemetry?, isPl: Boolean): String {
    val ramMb = computeRamMb(telemetry?.totalRamMb ?: 8192)
    val maxHz = telemetry?.maxRefreshRateHz ?: 120
    val vulkanOk = telemetry?.vulkanSupported ?: true
    return when (this) {
        PerformancePreset.FLAGSHIP_PERFORMANCE -> {
            val hz = when {
                maxHz >= 120 -> "120 Hz"
                maxHz >= 90 -> "90 Hz"
                else -> "60 Hz"
            }
            val gpu = if (vulkanOk) "Vulkan Async" else "CPU"
            "$ramMb MB · $hz · 3× · EL2+Hybrid · $gpu"
        }
        PerformancePreset.BALANCED -> {
            val hz = if (maxHz >= 90) "90 Hz" else "60 Hz"
            val gpu = if (vulkanOk) "Vulkan" else "CPU"
            "$ramMb MB · $hz · Auto · $gpu"
        }
        PerformancePreset.LOW_END_LITE -> {
            val gpu = if (vulkanOk) "Vulkan 2×" else "CPU"
            val extra = if (isPl) "bez czujników" else "sensors off"
            "$ramMb MB · 60 Hz · seccomp · $gpu · $extra"
        }
    }
}

fun recommendedPerformancePreset(telemetry: HostTelemetry?): PerformancePreset {
    if (telemetry == null) return PerformancePreset.BALANCED
    return when {
        telemetry.totalRamMb >= 7500 && telemetry.cpuCores >= 8 && telemetry.vulkanSupported ->
            PerformancePreset.FLAGSHIP_PERFORMANCE
        telemetry.totalRamMb <= 5500 || telemetry.cpuCores <= 6 || !telemetry.vulkanSupported ->
            PerformancePreset.LOW_END_LITE
        else -> PerformancePreset.BALANCED
    }
}

fun detectActivePerformancePreset(profile: VmProfileEntity?): PerformancePreset {
    if (profile == null) return PerformancePreset.BALANCED
    return when {
        profile.id == PROFILE_FLAGSHIP_ANDROID -> PerformancePreset.FLAGSHIP_PERFORMANCE
        profile.id == PROFILE_LOW_END_ANDROID -> PerformancePreset.LOW_END_LITE
        profile.thermalProfile == ThermalProfile.PERFORMANCE.name -> PerformancePreset.FLAGSHIP_PERFORMANCE
        profile.thermalProfile == ThermalProfile.ECO.name -> PerformancePreset.LOW_END_LITE
        else -> PerformancePreset.BALANCED
    }
}

enum class FirmwareKind(val label: String) {
    IPSW("IPSW (System iOS)"),
    IPA("IPA (Aplikacja)")
}

enum class ProbeStatus {
    PASS,
    WARN,
    FAIL
}

enum class LogLevel {
    INFO,
    OK,
    WARN,
    ERROR
}

enum class ThemePreference(val label: String) {
    DARK("Obsidian (Ciemny)"),
    LIGHT("Glacier (Jasny)"),
    SYSTEM("Systemowy")
}

fun ExecutionMode.localizedTitle(isPl: Boolean): String = when (this) {
    ExecutionMode.NATIVE_SECCOMP -> if (isPl) "Natywny seccomp (sjikernel)" else "Native seccomp (sjikernel)"
}

fun ExecutionMode.localizedShort(isPl: Boolean): String = when (this) {
    ExecutionMode.NATIVE_SECCOMP -> "seccomp"
}

fun ExecutionMode.localizedDescription(isPl: Boolean): String = when (this) {
    ExecutionMode.NATIVE_SECCOMP -> if (isPl) {
        "Bezpośrednie wykonanie kodu ARM64 z przechwytywaniem syscalli svc #0x80 (BSD / Mach IPC / IOKit) bez narzutu hiperwizora."
    } else {
        "Direct ARM64 execution trapping svc #0x80 syscalls (BSD / Mach IPC / IOKit) without hypervisor overhead."
    }
}

fun GpuBackend.localizedTitle(isPl: Boolean): String = when (this) {
    GpuBackend.MALI_VULKAN_DIRECT -> "Mali Vulkan 1.2 (Kirin Direct)"
    GpuBackend.METAL_TO_VULKAN -> "Metal2Vulkan (reims-vgpu)"
    GpuBackend.MESA_PANVK -> if (isPl) "Panfrost / PanVK (Eksperymentalny)" else "Panfrost / PanVK (Experimental)"
    GpuBackend.MESA_TURNIP -> if (isPl) "Mesa Turnip (Adreno / Snapdragon)" else "Mesa Turnip (Adreno / Snapdragon)"
    GpuBackend.SOFTWARE_CPU -> if (isPl) "Renderowanie programowe (CPU)" else "Software rendering (CPU)"
}

fun GpuBackend.localizedNote(isPl: Boolean): String = when (this) {
    GpuBackend.MALI_VULKAN_DIRECT -> if (isPl) {
        "Zoptymalizowany pod Mali-G78 MP24 (Kirin 9000) i Mali-G76 MP16 (Kirin 990 5G) z obsługą ASTC i AFBC."
    } else {
        "Tuned for Mali-G78 MP24 (Kirin 9000) and Mali-G76 MP16 (Kirin 990 5G) with ASTC and AFBC support."
    }
    GpuBackend.METAL_TO_VULKAN -> if (isPl) {
        "Translacja shaderów AIR/Metal do SPIR-V na żywo z buforowaniem potoków."
    } else {
        "Live AIR/Metal to SPIR-V shader translation with pipeline caching."
    }
    GpuBackend.MESA_PANVK -> if (isPl) {
        "Otwarty sterownik Vulkan dla architektury ARM Bifrost/Valhall (wymaga jądra Linux z DRM)."
    } else {
        "Open-source Vulkan driver for ARM Bifrost/Valhall GPUs (requires Linux kernel DRM)."
    }
    GpuBackend.MESA_TURNIP -> if (isPl) {
        "Sterownik Vulkan z kompilacją shaderów SPIR-V dla procesorów Qualcomm Snapdragon (Adreno 6xx/7xx, np. P50 Pro Snapdragon)."
    } else {
        "Vulkan driver with SPIR-V compilation for Qualcomm Snapdragon CPUs (Adreno 6xx/7xx, e.g. P50 Pro Snapdragon)."
    }
    GpuBackend.SOFTWARE_CPU -> if (isPl) {
        "Awaryjny tryb renderowania SwiftShader/LLVMpipe bez użycia sprzętowego GPU."
    } else {
        "Fallback SwiftShader/LLVMpipe rendering mode without hardware GPU."
    }
}

fun RenderScaleMode.localizedLabel(isPl: Boolean): String = when (this) {
    RenderScaleMode.AUTO -> "Auto"
    RenderScaleMode.SCALE_3X -> "3× (Retina)"
    RenderScaleMode.SCALE_2X -> if (isPl) "2× (Wydajność)" else "2× (Performance)"
}

fun RenderScaleMode.localizedDescription(isPl: Boolean): String = when (this) {
    RenderScaleMode.AUTO -> if (isPl) {
        "Dopasowane do gęstości ekranu i temperatury SoC"
    } else {
        "Matched to screen density and SoC thermals"
    }
    RenderScaleMode.SCALE_3X -> if (isPl) {
        "Pełna ostrość UI iOS — wyższe obciążenie Mali GPU"
    } else {
        "Full iOS UI sharpness — higher Mali GPU load"
    }
    RenderScaleMode.SCALE_2X -> if (isPl) {
        "Lepsza płynność i niższe temperatury na Kirin 990/9000"
    } else {
        "Smoother frame pacing and cooler thermals on Kirin 990/9000"
    }
}

fun ThermalProfile.localizedLabel(isPl: Boolean): String = when (this) {
    ThermalProfile.PERFORMANCE -> if (isPl) "Wydajność" else "Performance"
    ThermalProfile.BALANCED -> if (isPl) "Zrównoważony" else "Balanced"
    ThermalProfile.ECO -> if (isPl) "Oszczędny" else "Eco"
}

fun ThermalProfile.localizedDescription(isPl: Boolean): String = when (this) {
    ThermalProfile.PERFORMANCE -> if (isPl) {
        "Pełne taktowanie rdzeni Prime/Big, priorytet płynności 90–120 Hz"
    } else {
        "Full Prime/Big core clocks, prioritizing 90–120 Hz smoothness"
    }
    ThermalProfile.BALANCED -> if (isPl) {
        "Dynamiczny governor big.LITTLE i kontrola temperatur poniżej ~42°C"
    } else {
        "Dynamic big.LITTLE governor keeping thermals under ~42°C"
    }
    ThermalProfile.ECO -> if (isPl) {
        "Priorytet rdzeni energooszczędnych, niższe zużycie RAM i limit 60 Hz"
    } else {
        "Prefers efficiency cores, lower RAM usage, capped at 60 Hz"
    }
}

data class HardwareProbeItem(
    val id: String,
    val title: String,
    val value: String,
    val detail: String,
    val status: ProbeStatus
)

data class HostTelemetry(
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val hardware: String,
    val board: String,
    val socLabel: String,
    val androidVersion: String,
    val apiLevel: Int,
    val cpuCores: Int,
    val primaryAbi: String,
    val isArm64: Boolean,
    val totalRamMb: Int,
    val availableRamMb: Int,
    val totalStorageGb: Float,
    val freeStorageGb: Float,
    val vulkanSupported: Boolean,
    val vulkanVersionLabel: String,
    val kvmNodeExists: Boolean,
    val kvmAccessible: Boolean,
    val maxRefreshRateHz: Int,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val isCharging: Boolean,
    val cpuFlagsSummary: String,
    val detectedKirinProfileId: String?,
    val probes: List<HardwareProbeItem>
)

data class CatalogFirmware(
    val id: String,
    val name: String,
    val iosVersion: String,
    val buildId: String,
    val targetDevice: String,
    val sizeLabel: String,
    val recommendedFor: String,
    val officialUrlHint: String
)

enum class SessionPhase {
    IDLE,
    BOOTING,
    RUNNING
}

enum class SessionKind {
    NONE,
    REAL_IOS,
    UI_PREVIEW
}

data class BootStep(
    val id: String,
    val title: String,
    val detail: String,
    val completed: Boolean,
    val status: ProbeStatus
)
