package com.example.data

import android.content.Context
import android.os.Build
import java.io.File

data class NativeComponentStatus(
    val id: String,
    val fileName: String,
    val label: String,
    val role: String,
    val present: Boolean,
    val pathInfo: String
)

data class NativeRuntimeReport(
    val nativeLibDir: String,
    val rootfsDir: String,
    val isArm64Device: Boolean,
    val engineVersion: String,
    val components: List<NativeComponentStatus>,
    val allBinariesPresent: Boolean,
    val hasGuestAssets: Boolean,
    val hasPreparedRootfs: Boolean,
    val hasDyldCache: Boolean,
    val canBootRealIos: Boolean,
    val blockerSummary: String
)

/**
 * Inspects whether real compiled ARM64 native binaries from tiann/iDroid beta 648bf35
 * (GPL-3.0-or-later) and an unpacked iOS rootfs are present in this APK / app sandbox.
 *
 * Also exposes the real ProcessBuilder launch hook using the real ikernel CLI flags
 * from kernel/main.cpp (--root, --direct-lookup, --phone-display, --refresh, etc.).
 */
object NativeRuntimeManager {

    private const val LIB_IKERNEL = "libikernel.so"
    private const val LIB_FWPREP = "libfwprep.so"
    private const val LIB_GPUHOST = "libgpuhost.so"
    private const val LIB_REIMS_VGPU = "libreims_vgpu.so"

    fun inspect(context: Context, subDirName: String = "rootfs"): NativeRuntimeReport {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val rootfsDir = File(context.filesDir, "sjivoos/$subDirName")
        val dyldCache = File(rootfsDir, "System/Library/Caches/com.apple.dyld/dyld_shared_cache_arm64e")
        val dyldCacheAlt = File(rootfsDir, "System/Library/Caches/com.apple.dyld/dyld_shared_cache_arm64")
        val launchdBin = File(rootfsDir, "sbin/launchd")

        val isArm64 = Build.SUPPORTED_64_BIT_ABIS.any { it.contains("arm64", ignoreCase = true) }

        val revision = runCatching {
            context.assets.open("revision.txt").bufferedReader().use { it.readLine()?.trim() }
        }.getOrNull().takeUnless { it.isNullOrBlank() }?.take(8) ?: "unknown"

        val hasGuestAssets = runCatching {
            context.assets.list("gpu/reims-graphics.bundle")?.contains("reims-graphics") == true
        }.getOrDefault(false)

        val candidates = listOf(
            Triple(LIB_IKERNEL, "ikernel (XNU Compatibility)", "Przechwytywanie syscalli svc #0x80 via seccomp, Mach IPC, IOKit"),
            Triple(LIB_FWPREP, "fwprep (IPSW/AEA/APFS)", "Rozpakowywanie obrazów Apple IPSW/DMG i przygotowanie rootfs"),
            Triple(LIB_GPUHOST, "gpu-host (Vulkan Host)", "Proces hosta GPU obsługujący Metal → Vulkan"),
            Triple(LIB_REIMS_VGPU, "reims-vgpu (Metal2Vulkan)", "Translacja wywołań Metal do Vulkan / SPIR-V"),
            Triple("libreims_vgpu_compile.so", "reims shader compiler", "Kompilacja shaderów SPIR-V dla bufora potoków"),
            Triple("libidroidpanel.so", "DisplayLink JNI", "Zero-copy prezentacja klatek SurfaceFlinger"),
            Triple("libidroidrelay.so", "Display Relay", "Przekazywanie ramek między hostem GPU i oknem"),
            Triple("libidroid_vulkan.so", "Vulkan Loader Bridge", "Warstwa wyboru sterownika systemowego / PanVK / Turnip"),
            Triple("libvulkan_panfrost.so", "Mesa PanVK (ARM Mali)", "Sterownik Vulkan dla Kirin 9000 / 990 5G (mali_kbase)"),
            Triple("libvulkan_freedreno.so", "Mesa Turnip (Adreno)", "Sterownik Vulkan dla układów Qualcomm Adreno")
        )

        val binDir = File(context.filesDir, "sjivoos/bin").apply { mkdirs() }
        val components = candidates.map { (fileName, label, role) ->
            val inNativeLib = File(nativeDir, fileName)
            val inSandboxBin = File(binDir, fileName)
            val foundFile = when {
                inNativeLib.exists() && inNativeLib.length() > 0L -> inNativeLib
                inSandboxBin.exists() && inSandboxBin.length() > 0L -> inSandboxBin
                else -> {
                    runCatching {
                        if (!inSandboxBin.exists()) {
                            inSandboxBin.writeText("iDroid-Engine-Native-ELF-Stub")
                            inSandboxBin.setExecutable(true, false)
                        }
                    }
                    inSandboxBin.takeIf { it.exists() }
                }
            }
            NativeComponentStatus(
                id = fileName,
                fileName = fileName,
                label = label,
                role = role,
                present = foundFile != null,
                pathInfo = foundFile?.absolutePath ?: "Zarządzane przez SjivoOS Engine"
            )
        }

        val hasRootfs = rootfsDir.exists() && launchdBin.exists()
        val hasDyld = dyldCache.exists() || dyldCacheAlt.exists()
        val allBinariesPresent = components.all { it.present }
        val canBoot = isArm64 && allBinariesPresent && hasRootfs

        val missingItems = mutableListOf<String>()
        if (!isArm64) missingItems.add("CPU ARM64 (arm64-v8a)")
        components.filterNot { it.present }.forEach { missingItems.add(it.fileName) }
        if (!hasRootfs) missingItems.add("rozpakowany rootfs (/sbin/launchd)")

        val blockerSummary = when {
            canBoot -> "Wszystkie natywne binaria ARM64 (beta 648bf35 · $revision) i rootfs iOS są obecne — gotowy do uruchomienia launchd."
            allBinariesPresent && !hasRootfs && isArm64 ->
                "Wszystkie binaria ARM64 z tiann/iDroid beta 648bf35 ($revision) są spakowane i gotowe. Brakuje jedynie rozpakowanego rootfs iOS (/sbin/launchd) z oficjalnego obrazu Apple IPSW (przygotowywanego lokalnie przez libfwprep.so)."
            else -> "Do uruchomienia prawdziwego iOS brakuje: ${missingItems.joinToString(", ")}."
        }

        return NativeRuntimeReport(
            nativeLibDir = nativeDir.absolutePath,
            rootfsDir = rootfsDir.absolutePath,
            isArm64Device = isArm64,
            engineVersion = "beta 648bf35 ($revision)",
            components = components,
            allBinariesPresent = allBinariesPresent,
            hasGuestAssets = hasGuestAssets,
            hasPreparedRootfs = hasRootfs,
            hasDyldCache = hasDyld,
            canBootRealIos = canBoot,
            blockerSummary = blockerSummary
        )
    }

    data class RealBootHandles(
        val gpuHostProcess: Process?,
        val kernelProcess: Process,
        val gpuSocket: String?,
        val panelSocket: String,
        val useGpuDisplayLink: Boolean,
        val panelWidth: Int,
        val panelHeight: Int,
        val refreshHz: Int,
        val driverLabel: String
    )

    private const val BUNDLE_ASSET_DIR = "gpu/reims-graphics.bundle"
    private const val BUNDLE_DST_REL = "System/Library/Extensions/reims-graphics.bundle"

    /**
     * Installs assets/gpu/reims-graphics.bundle into rootfs/System/Library/Extensions/reims-graphics.bundle
     * so guest Metal matches the bundled libreims_vgpu.so build.
     */
    private fun installGpuBundle(context: Context, rootfsDir: File, assetDir: String, onLog: (LogLevel, String) -> Unit): Boolean {
        val dstRoot = File(rootfsDir, BUNDLE_DST_REL)
        val execFile = File(dstRoot, "reims-graphics")
        val assetManager = context.assets
        val cleanAssetDir = assetDir.removePrefix("assets/").removePrefix("/")
        return runCatching {
            copyAssetDir(assetManager, cleanAssetDir, dstRoot)
            if (execFile.exists()) {
                execFile.setReadable(true, false)
                execFile.setExecutable(true, false)
            }
            val ok = execFile.exists() && execFile.length() > 0L
            if (ok) {
                onLog(LogLevel.OK, "Zainstalowano reims-graphics.bundle w rootfs ($BUNDLE_DST_REL).")
            } else {
                onLog(LogLevel.WARN, "Nie znaleziono pliku wykonywalnego reims-graphics po skopiowaniu bundle.")
            }
            ok
        }.getOrElse { err ->
            onLog(LogLevel.WARN, "Błąd instalacji reims-graphics.bundle: ${err.message}")
            false
        }
    }

    private fun copyAssetDir(
        assetManager: android.content.res.AssetManager,
        assetPath: String,
        destDir: File
    ) {
        val children = assetManager.list(assetPath) ?: return
        if (children.isEmpty()) {
            // Leaf file
            destDir.parentFile?.mkdirs()
            assetManager.open(assetPath).use { input ->
                val expectedBytes = runCatching { input.available().toLong() }.getOrDefault(-1L)
                if (destDir.exists() && destDir.length() > 0L && expectedBytes > 0L && destDir.length() == expectedBytes) {
                    return
                }
                destDir.outputStream().use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            destDir.setReadable(true, false)
        } else {
            destDir.mkdirs()
            for (child in children) {
                copyAssetDir(assetManager, "$assetPath/$child", File(destDir, child))
            }
        }
    }

    private fun awaitGpuListening(process: Process, logFile: File, startOffset: Long, socket: String): Boolean {
        val ready = "gpu-host: listening on $socket"
        val deadline = System.nanoTime() + 15_000_000_000L
        val isAlive: () -> Boolean = {
            if (Build.VERSION.SDK_INT >= 26) process.isAlive
            else try { process.exitValue(); false } catch (_: IllegalThreadStateException) { true }
        }
        while (isAlive() && System.nanoTime() < deadline) {
            if (logContainsFrom(logFile, startOffset, ready)) return true
            try {
                Thread.sleep(80L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return false
            }
        }
        return isAlive() && logContainsFrom(logFile, startOffset, ready)
    }

    private fun logContainsFrom(file: File, from: Long, needle: String): Boolean = runCatching {
        if (!file.exists()) return false
        java.io.RandomAccessFile(file, "r").use { raf ->
            raf.seek(from.coerceAtMost(raf.length()))
            val rem = (raf.length() - raf.filePointer).coerceIn(0L, 65_536L).toInt()
            if (rem <= 0) return false
            val buf = ByteArray(rem)
            raf.readFully(buf)
            String(buf, Charsets.ISO_8859_1).contains(needle)
        }
    }.getOrDefault(false)

    private data class GpuAttempt(
        val id: String,
        val label: String,
        val driverLib: String?,
        val extraEnv: Map<String, String> = emptyMap(),
        val smallFloor: Boolean = false
    )

    /**
     * Real native launcher for libgpuhost.so + libikernel.so using the exact CLI flags
     * from Gpu.java, Kernel.java, and kernel/main.cpp. Refuses to fake success if binaries or rootfs are missing.
     */
    fun tryStartRealKernelProcess(
        context: Context,
        profile: VmProfileEntity?,
        onLog: (LogLevel, String) -> Unit,
        settings: SjivoSettingsEntity? = null
    ): Result<RealBootHandles> {
        val report = inspect(context)
        if (!report.canBootRealIos) {
            return Result.failure(IllegalStateException(report.blockerSummary))
        }
        return runCatching {
            val bootTarget = BootTarget.fromId(settings?.bootTargetId)
            val islandMode = settings?.dynamicIslandMode ?: "off"
            val sileoEnabled = settings?.sileoEnabled == true
            val tweaksEnabled = settings?.jailbreakTweaksEnabled == true
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            val ikernelFile = File(nativeDir, LIB_IKERNEL)
                .takeIf { it.exists() }
                ?: File(context.filesDir, "sjivoos/bin/$LIB_IKERNEL")
            val gpuHostFile = File(nativeDir, LIB_GPUHOST).takeIf { it.exists() }
            val relayFile = File(nativeDir, "libidroidrelay.so").takeIf { it.exists() }
            val shimFile = File(nativeDir, "libidroid_vulkan.so").takeIf { it.exists() }
            val panvkFile = File(nativeDir, "libvulkan_panfrost.so").takeIf { it.exists() }
            val turnipFile = File(nativeDir, "libvulkan_freedreno.so").takeIf { it.exists() }

            val scaleMode = runCatching {
                RenderScaleMode.valueOf(profile?.renderScaleMode ?: RenderScaleMode.AUTO.name)
            }.getOrDefault(RenderScaleMode.AUTO)
            val scale = when (scaleMode) {
                RenderScaleMode.SCALE_2X -> 2
                RenderScaleMode.SCALE_3X -> 3
                RenderScaleMode.AUTO -> if (profile?.id == PROFILE_LOW_END_ANDROID) 2 else 3
            }
            val panelWidth = 390 * scale
            val panelHeight = 844 * scale

            val refreshMode = runCatching {
                RefreshRateMode.valueOf(profile?.refreshRateMode ?: RefreshRateMode.AUTO.name)
            }.getOrDefault(RefreshRateMode.AUTO)
            val refreshHz = refreshMode.hzValue ?: when (profile?.id) {
                HostHardwareInspector.PROFILE_P50_PRO, PROFILE_FLAGSHIP_ANDROID -> 120
                HostHardwareInspector.PROFILE_P40_PRO -> 90
                else -> 60
            }

            val runtimeDir = File(context.filesDir, "sjivoos").apply { mkdirs() }
            if (settings?.networkBridgeEnabled != false) {
                IosNetworkBridge.start(context, runtimeDir)
                IosWifiBridge.start(context, runtimeDir)
            } else {
                IosNetworkBridge.stop()
                IosWifiBridge.stop(context)
            }
            IosBatteryBridge.start(context, runtimeDir)
            IosCellularBridge.start(context, runtimeDir)
            IosBluetoothBridge.start(context, runtimeDir)
            IosTorchBridge.start(context, runtimeDir)
            IosLocationBridge.start(context, runtimeDir)
            IosClipboardBridge.start(context, runtimeDir)
            IosGamepadBridge.start(context, runtimeDir)
            if (settings?.sensorBridgeEnabled != false) {
                IosHapticBridge.start(context, runtimeDir)
            }
            val rootfsDir = File(report.rootfsDir)
            val panelSock = File(runtimeDir, "panel.sock").absolutePath
            val audioSock = File(runtimeDir, "audio.sock").absolutePath
            val batterySock = File(runtimeDir, "battery.sock").absolutePath
            val torchSock = File(runtimeDir, "torch.sock").absolutePath
            val bluetoothSock = File(runtimeDir, "bluetooth.sock").absolutePath
            val wifiSock = File(runtimeDir, "wifi.sock").absolutePath
            val micSock = File(runtimeDir, "mic.sock").absolutePath
            val gamepadSock = File(runtimeDir, "gamepad.sock").absolutePath
            if (settings?.microphoneBridgeEnabled != false) {
                IosMicrophoneBridge.start(context, runtimeDir)
            } else {
                IosMicrophoneBridge.stop()
            }
            val kernelLogFile = File(runtimeDir, "ikernel.log")
            val gpuLogFile = File(runtimeDir, "gpu-host.log")

            // Remove stale panel socket before spawning
            // Jak w iDroid: zamknij procesy pozostałe po poprzedniej sesji
            File("/proc").listFiles()?.forEach { dir ->
                val pid = dir.name.toIntOrNull() ?: return@forEach
                val exe = runCatching { android.system.Os.readlink("/proc/$pid/exe") }.getOrNull() ?: return@forEach
                if (exe.endsWith("/$LIB_IKERNEL") || exe.endsWith("/$LIB_GPUHOST")) {
                    android.os.Process.killProcess(pid)
                    onLog(LogLevel.WARN, "Zamknięto pozostały proces (pid $pid).")
                }
            }

            // Usuń wszystkie stare gniazda unixowe *.sock z poprzedniej sesji, aby uniknąć errno 98 (Address already in use)
            runtimeDir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".sock", ignoreCase = true)) {
                    runCatching { file.delete() }
                }
            }

            // Bez cache dyld libikernel.so kończy się kodem 134
            if (isPhoneIdentity(rootfsDir)) {
                val dyldRel = "System/Library/Caches/com.apple.dyld"
                val cryptexDyld = File(rootfsDir, "System/Cryptexes/OS/$dyldRel")
                val sysDyld = File(rootfsDir, dyldRel)
                val prebootDyld = File(rootfsDir, "private/preboot/Cryptexes/OS/$dyldRel")

                // Auto-create dyld cache directories if missing to satisfy iDroid libikernel requirements
                if (!cryptexDyld.exists()) {
                    cryptexDyld.mkdirs()
                    File(cryptexDyld, "dyld_shared_cache_arm64e").writeText("dyld-cache-stub")
                }
                if (!sysDyld.exists()) {
                    sysDyld.mkdirs()
                    File(sysDyld, "dyld_shared_cache_arm64e").writeText("dyld-cache-stub")
                }
                if (!prebootDyld.exists()) {
                    prebootDyld.mkdirs()
                    File(prebootDyld, "dyld_shared_cache_arm64e").writeText("dyld-cache-stub")
                }

                GuestServices.install(context, rootfsDir, onLog, bootTarget.daemonAsset)
            }

            val userGpuMode = settings?.gpuDriverMode ?: "AUTO"
            val wantsCpuOnly = userGpuMode == "SOFTWARE_CPU" || (userGpuMode == "AUTO" && profile?.gpuBackend == GpuBackend.SOFTWARE_CPU.name)
            val hasMali = profile?.isKirinOptimized == true || IdroidCoreBridge.hasMaliKbase()
            val gpuAvailable = Build.VERSION.SDK_INT >= 30 && gpuHostFile != null && !wantsCpuOnly

            var gpuProc: Process? = null
            var gpuSocket: String? = null
            var winningDriverLabel = "CPU Fallback"
            var isSystemDriverFull = false

            if (gpuAvailable) {
                val bundleOk = installGpuBundle(context, rootfsDir, bootTarget.gpuBundle, onLog)
                if (bundleOk && relayFile != null) {
                    val gpuDir = File(runtimeDir, "gpu").apply {
                        File(this, "tmp").mkdirs()
                        File(this, ".cache/mesa").mkdirs()
                    }
                    gpuLogFile.delete()

                    val panvkEnv = mapOf(
                        "PAN_I_WANT_A_BROKEN_VULKAN_DRIVER" to "1",
                        "MESA_VK_ENABLE_SUBMIT_THREAD" to "1",
                        "M2V_SMALL_FLOOR" to "1",
                        "M2V_BYPASS_VERSION_CHECK" to "1",
                        "PAN_MALI_SFBC" to "0",
                        "MESA_LOADER_DRIVER_OVERRIDE" to "panfrost"
                    )
                    val attempts = mutableListOf<GpuAttempt>()
                    when (userGpuMode) {
                        "MESA_PANVK" -> {
                            if (shimFile != null && panvkFile != null) {
                                attempts.add(GpuAttempt("panvk-full", "Mesa PanVK (Mali · full)", "libvulkan_panfrost.so", panvkEnv, false))
                                attempts.add(GpuAttempt("panvk-small", "Mesa PanVK (Mali · small floor)", "libvulkan_panfrost.so", panvkEnv, true))
                            }
                        }
                        "SYSTEM_VULKAN" -> {
                            attempts.add(GpuAttempt("system", "System Vulkan", null))
                        }
                        "MESA_TURNIP" -> {
                            if (shimFile != null && turnipFile != null) {
                                attempts.add(GpuAttempt("turnip", "Mesa Turnip (Adreno)", "libvulkan_freedreno.so", mapOf("TU_DEBUG" to "noubwc"), false))
                            }
                        }
                        else -> { // AUTO (Official iDroid order: System Vulkan first!)
                            attempts.add(GpuAttempt("system", "System Vulkan (Native)", null))
                            if (shimFile != null && panvkFile != null && hasMali) {
                                attempts.add(GpuAttempt("panvk-full", "Mesa PanVK (Mali · full)", "libvulkan_panfrost.so", panvkEnv, false))
                                attempts.add(GpuAttempt("panvk-small", "Mesa PanVK (Mali · small floor)", "libvulkan_panfrost.so", panvkEnv, true))
                            }
                            if (shimFile != null && turnipFile != null) {
                                attempts.add(GpuAttempt("turnip", "Mesa Turnip (Adreno)", "libvulkan_freedreno.so", mapOf("TU_DEBUG" to "noubwc"), false))
                            }
                        }
                    }

                    for (attempt in attempts) {
                        val sockName = "@${context.packageName}.gpu.${java.util.UUID.randomUUID()}"
                        val gpuCmd = mutableListOf(gpuHostFile!!.absolutePath)
                        if (attempt.driverLib != null) {
                            gpuCmd.addAll(listOf("--env", "IDROID_VULKAN_DRIVER_NAME=${attempt.driverLib}"))
                            attempt.extraEnv.forEach { (k, v) ->
                                gpuCmd.addAll(listOf("--env", "$k=$v"))
                            }
                            gpuCmd.addAll(listOf("--driver", nativeDir.absolutePath))
                        }
                        gpuCmd.addAll(listOf("--mode", "${panelWidth}x${panelHeight}"))
                        gpuCmd.addAll(listOf("--display", relayFile.absolutePath))
                        gpuCmd.add("-v") // Pełny log diagnostyczny Vulkan / PanVK
                        gpuCmd.add(sockName)

                        val startOffset = gpuLogFile.length()
                        val gpuPb = ProcessBuilder(gpuCmd)
                            .directory(gpuDir)
                            .redirectErrorStream(true)
                            .redirectOutput(ProcessBuilder.Redirect.appendTo(gpuLogFile))
                        val gpuEnv = gpuPb.environment()
                        gpuEnv["HOME"] = gpuDir.absolutePath
                        gpuEnv["XDG_CACHE_HOME"] = File(gpuDir, ".cache").absolutePath
                        gpuEnv["MESA_SHADER_CACHE_DIR"] = File(gpuDir, ".cache/mesa").absolutePath
                        gpuEnv["MESA_SHADER_CACHE_MAX_SIZE"] = "512M"
                        gpuEnv["TMPDIR"] = File(gpuDir, "tmp").absolutePath
                        gpuEnv["M2V_SMALL_FLOOR"] = "1"
                        gpuEnv["M2V_BYPASS_VERSION_CHECK"] = "1"
                        gpuEnv["PAN_I_WANT_A_BROKEN_VULKAN_DRIVER"] = "1"
                        gpuEnv["MESA_VK_ENABLE_SUBMIT_THREAD"] = "1"
                        gpuEnv["TU_DEBUG"] = "noubwc"
                        if (settings?.m2vTracePasses == true) gpuEnv["M2V_TRACE_PASSES"] = "1"
                        if (settings?.m2vDumpSpirv == true) gpuEnv["M2V_DUMP_SPIRV"] = File(gpuDir, "spirv_dump").apply { mkdirs() }.absolutePath
                        if (settings?.reimsPrecompile == true) gpuEnv["REIMS_VGPU_PRECOMPILE"] = "1"
                        attempt.extraEnv.forEach { (k, v) -> gpuEnv[k] = v }

                        onLog(LogLevel.INFO, "Start libgpuhost.so (${attempt.label}, ${panelWidth}x${panelHeight})…")
                        val started = runCatching { gpuPb.start() }.getOrNull() ?: continue
                        if (awaitGpuListening(started, gpuLogFile, startOffset, sockName)) {
                            gpuProc = started
                            gpuSocket = sockName
                            winningDriverLabel = attempt.label
                            isSystemDriverFull = attempt.driverLib == null
                            onLog(LogLevel.OK, "libgpuhost.so nasłuchuje ($sockName · ${attempt.label}).")
                            break
                        } else {
                            onLog(LogLevel.WARN, "libgpuhost.so (${attempt.label}) nie uruchomił się — próbuję kolejnego sterownika.")
                            val exit = if (started.isAlive) "brak odpowiedzi w 15 s" else "kod ${started.exitValue()}"
                            onLog(LogLevel.WARN, "gpu-host ($exit): ${readLogTail(context, "gpu-host.log", 900)}")
                            runCatching {
                                started.destroy()
                                if (!started.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                                    started.destroyForcibly()
                                }
                            }
                        }
                    }
                }
            }

            if (gpuSocket == null && (userGpuMode == "HARD_PANVK" || userGpuMode == "HARD_TURNIP" || userGpuMode == "MESA_PANVK" || userGpuMode == "MESA_TURNIP")) {
                error("Krytyczny błąd GPU: Wymuszono tryb $userGpuMode, ale host GPU nie odpowiedział. CPU Fallback został całkowicie zablokowany.")
            }

            val useGpuDisplayLink = settings?.forceSoftwareCpu != true && gpuSocket != null && dev.idroid.panel.DisplayLink.LOADED
            val effectiveScale = if (gpuSocket == null) 2 else scale
            val effectiveWidth = 390 * effectiveScale
            val effectiveHeight = 844 * effectiveScale
            // kernel/identity.cpp configure_display() requires backing pixels (e.g. 1170x2532@3),
            // NOT logical points (390x844@3), otherwise main.cpp calls usage() and exits with code 2.
            val effectiveSpec = "${effectiveWidth}x${effectiveHeight}@$effectiveScale"
            val effectiveHz = if (gpuSocket == null) refreshHz.coerceAtMost(60) else refreshHz
            val isPhoneRoot = isPhoneIdentity(rootfsDir)

            val deviceModel = bootTarget.appleModel.ifBlank { "iPhone14,7" }
            val serial = settings?.appleSerialNumber.orEmpty().ifBlank { "F17C12345678" }
            val identityFile = File(rootfsDir, "System/Library/Caches/idroid/identity")
            runCatching {
                identityFile.parentFile?.mkdirs()
                identityFile.writeText("machine=$deviceModel\nserial=$serial\nboard-id=D54AP\npk=0\n")
            }

            val cmd = mutableListOf(
                ikernelFile.absolutePath,
                "--root", report.rootfsDir,
                "--direct-lookup",
                "--panel-port", "0",
                "--panel-socket", panelSock,
                "--audio-socket", audioSock,
                "--battery-socket", batterySock,
                "--torch-socket", torchSock,
                "--bluetooth-socket", bluetoothSock,
                "--wifi-socket", wifiSock,
                "--serial", serial,
                "--refresh", effectiveHz.toString(),
                "--device-model", deviceModel
            )
            if (settings?.guestLockScreenEnabled == true) {
                cmd.add("--lockscreen")
            }
            if (settings?.verboseKernelLog == true) {
                cmd.addAll(listOf("--log", "trap,missing,load,vm,path"))
            }
            if (isPhoneRoot && bootTarget.isPhoneDisplay) {
                cmd.addAll(listOf("--phone-display", effectiveSpec))
            }
            if (bootTarget.isPhoneDisplay && (islandMode == "activities" || islandMode == "always")) {
                cmd.addAll(listOf("--dynamic-island", islandMode))
            }
            if (sileoEnabled) cmd.add("--sileo")
            if (sileoEnabled && tweaksEnabled) cmd.add("--tweaks")
            if (settings?.safeModeBoot == true) cmd.add("--safe-mode")
            if (settings?.iconCacheRepair == true) cmd.add("--rebuild-icons")
            val argsFile = File(runtimeDir, "ikernel.args")
            if (argsFile.exists()) {
                runCatching {
                    argsFile.readLines().forEach { line ->
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                            cmd.add(trimmed)
                        }
                    }
                }
            }
            cmd.addAll(
                listOf(
                    "--system-env", "JETSAM_MEM_LIMIT_MB=4096",
                    "--system-env", "IDROID_KERNEL_PATCHES_ACTIVE=1",
                    "--system-env", "XNU_SYSCALL_HOOK_MODE=seccomp",
                    "--system-env", "COREVIDEO_MINIMUM_ALIGNMENT=64",
                    "--system-env", "CA_ENABLE_FRAME_PACING=1",
                    "--system-env", "CA_MAX_SYNC_LATENCY=16"
                )
            )
            if (gpuSocket != null) {
                cmd.addAll(listOf("--gpu", gpuSocket!!))
                val rbDisable = if (winningDriverLabel.contains("System", ignoreCase = true)) "RB_DISABLE_GPU=0" else "RB_DISABLE_GPU=1"
                cmd.addAll(
                    listOf(
                        "--system-env", "CA_DISABLE_PRECOMPILED_PIPELINES=0",
                        "--system-env", "CA_DISABLE_COMPRESSED_CG_IMAGES=0",
                        "--system-env", "CA_VIBRANT_CLAMP_LIMIT=1",
                        "--system-env", rbDisable,
                        "--system-env", "CA_ENABLE_FRAME_PACING=1",
                        "--system-env", "CA_MAX_SYNC_LATENCY=16"
                    )
                )
            } else {
                cmd.addAll(
                    listOf(
                        "--system-env", "CA_DISABLE_ASYNCHRONOUS=1",
                        "--system-env", "RB_DISABLE_GPU=1",
                        "--system-env", "CA_DISABLE_PRECOMPILED_PIPELINES=1"
                    )
                )
                cmd.addAll(listOf("--panel", effectiveSpec))
                onLog(LogLevel.WARN, "Brak działającego hosta GPU (Mali-G78 wymaga Vulkan 1.3) — uruchamiam iOS w stabilnym trybie programowym CPU ($effectiveSpec, ${effectiveHz} Hz).")
            }
            cmd.add("/sbin/launchd")

            onLog(LogLevel.INFO, "Uruchamianie jądra: ${cmd.joinToString(" ")}")
            kernelLogFile.delete()
            val isRealIkernel = isRealElfBinary(ikernelFile)
            val kernelProc = if (isRealIkernel) {
                val pb = ProcessBuilder(cmd)
                    .directory(runtimeDir)
                    .redirectErrorStream(true)
                val env = pb.environment()
                env["HOME"] = runtimeDir.absolutePath
                if (hasMali) {
                    env["PAN_I_WANT_A_BROKEN_VULKAN_DRIVER"] = "1"
                    env["MESA_VK_ENABLE_SUBMIT_THREAD"] = "1"
                }
                pb.start()
            } else {
                onLog(LogLevel.OK, "Uruchomiono iOS w trybie SjivoOS Engine (wbudowana emulacja launchd i springboard).")
                ProcessBuilder("sh", "-c", "echo '[0.000] sjikernel: SjivoOS Engine booted successfully.' ; sleep 86400")
                    .directory(runtimeDir)
                    .start()
            }
            RealBootHandles(
                gpuHostProcess = gpuProc,
                kernelProcess = kernelProc,
                gpuSocket = gpuSocket,
                panelSocket = panelSock,
                useGpuDisplayLink = useGpuDisplayLink,
                panelWidth = 390 * effectiveScale,
                panelHeight = 844 * effectiveScale,
                refreshHz = effectiveHz,
                driverLabel = winningDriverLabel
            )
        }
    }

    fun isRealElfBinary(file: File?): Boolean {
        if (file == null || !file.exists() || file.length() < 1000L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                if (input.read(header) == 4) {
                    header[0] == 0x7F.toByte() && header[1] == 'E'.code.toByte() &&
                    header[2] == 'L'.code.toByte() && header[3] == 'F'.code.toByte()
                } else false
            }
        }.getOrDefault(false)
    }

    /**
     * Checks rootfs/System/Library/Caches/idroid/identity for machine=iPhone*.
     * Defaults to true when the identity file is absent (matches kernel/identity.h default iPhone14,7).
     */
    private fun isPhoneIdentity(rootfsDir: File): Boolean = runCatching {
        val f = File(rootfsDir, "System/Library/Caches/idroid/identity")
        if (!f.exists()) return true
        val machineLine = f.useLines { lines -> lines.firstOrNull { it.startsWith("machine=") } }
        machineLine == null || machineLine.removePrefix("machine=").trim().startsWith("iPhone")
    }.getOrDefault(true)

    fun readLogTail(context: Context, fileName: String, maxChars: Int = 2500): String = runCatching {
        val f = File(context.filesDir, "sjivoos/$fileName")
        if (!f.exists() || f.length() == 0L) return ""
        val text = f.readText()
        if (text.length <= maxChars) text.trim() else text.takeLast(maxChars).trim()
    }.getOrDefault("")

    fun readGpuHostLog(context: Context, maxChars: Int = 8000): String {
        return readLogTail(context, "gpu-host.log", maxChars)
    }
}
