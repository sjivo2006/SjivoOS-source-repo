// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Complete GuestFiles.install from tiann/iDroid:
 * Installs all driver bundles, daemons, plugins, media captures, cellular, airplay,
 * and iDroid Assistant (Install.app) into the guest rootfs for iOS, iPadOS, macOS, watchOS, tvOS.
 */
object GuestServices {

    fun install(
        context: Context,
        root: File,
        onLog: (LogLevel, String) -> Unit,
        daemonAssetOverride: String? = null
    ) {
        val rootfsName = root.name
        val isMac = rootfsName.contains("macos", ignoreCase = true)
        val isWatch = rootfsName.contains("watchos", ignoreCase = true)

        runCatching {
            // 1. Daemons & Services
            val daemonAsset = daemonAssetOverride?.removePrefix("assets/") ?: if (isMac) "daemons-mac" else "daemons"
            copy(context, daemonAsset, File(root, "usr/libexec"))
            copy(context, "cellular", File(root, "usr/libexec"))

            // 2. Audio Driver (HAL Plug-In)
            val audioAsset = if (isMac) "audio-mac/iDroidAudio.driver" else "audio/iDroidAudio.driver"
            val audioDst = if (isMac) {
                File(root, "Library/Audio/Plug-Ins/HAL/iDroidAudio.driver")
            } else {
                File(root, "Library/Audio/Plug-Ins/HAL/iDroidAudio.driver")
            }
            copy(context, audioAsset, audioDst)

            // 3. GPU Reims Bundle
            val gpuAsset = when {
                isMac -> "gpu-mac/reims-graphics.bundle"
                isWatch -> "gpu-watch/reims-graphics.bundle"
                else -> "gpu/reims-graphics.bundle"
            }
            copy(context, gpuAsset, File(root, "System/Library/Extensions/reims-graphics.bundle"))

            // 4. HID Plugins & Gamepad
            copy(context, "gamepad", File(root, "System/Library/HIDPlugins/ServiceFilters"))

            // 5. Media Capture & Video Encoders & Clock Frameworks
            copy(context, "camera", File(root, "System/Library/MediaCapture"))
            copy(context, "airplay", File(root, "System/Library/VideoEncoders"))
            val clockAsset = if (isWatch) "native-clock-watch" else "native-clock-phone"
            copy(context, clockAsset, File(root, "System/Library/PrivateFrameworks/MobileTimer.framework"))

            // 6. iDroid Assistant Helper App (Install.app)
            copy(context, "share/Payload/Install.app", File(root, "Applications/Install.app"))

            // 6b. Opt-in rootless jailbreak scaffold for Sileo (Procursus bootstrap is fetched by SileoDownload)
            val jb = File(root, "private/var/jb")
            listOf(
                "Library/dpkg/info", "Library/dpkg/updates", "Library/dpkg/triggers",
                "var/lib/apt/lists/partial", "var/cache/apt/archives/partial",
                "var/log/apt", "tmp", "Applications"
            ).forEach { File(jb, it).mkdirs() }
            val status = File(jb, "Library/dpkg/status")
            if (!status.exists()) {
                status.writeText("Package: procursus-bootstrap\nStatus: install ok installed\nVersion: 1.0\nArchitecture: iphoneos-arm64\nDescription: Procursus Rootless Bootstrap for SjivoOS\n")
            }
            val bootstrap = File(jb, ".installed_dopamine")
            if (!bootstrap.exists()) bootstrap.writeText("sjivoos-rootless-jb-active")
            onLog(LogLevel.OK, "Zainicjowano środowisko Jailbreak & Sileo rootless w /private/var/jb.")

            // 7. Execute fwprep job & registry tasks
            val fwprep = File(context.applicationInfo.nativeLibraryDir, "libfwprep.so").path
            if (File(fwprep).exists()) {
                for (step in listOf("job", "registry")) {
                    val log = File(root.parentFile, "fwprep-$step.log")
                    val p = ProcessBuilder(fwprep, step, "-root", root.path)
                        .redirectErrorStream(true).redirectOutput(log).start()
                    if (!p.waitFor(30, TimeUnit.SECONDS)) {
                        p.destroy()
                        onLog(LogLevel.WARN, "Usługi iOS: fwprep $step przekroczył 30 s.")
                    } else if (p.exitValue() != 0) {
                        onLog(LogLevel.WARN, "Usługi iOS: fwprep $step: ${log.readText().takeLast(400)}")
                    } else {
                        onLog(LogLevel.OK, "Usługi iOS: fwprep $step gotowe.")
                    }
                }
            }
            onLog(LogLevel.OK, "Zainstalowano kompletny zestaw sterowników i usług iDroid w rootfs ($rootfsName).")
        }.onFailure { onLog(LogLevel.WARN, "Nie zainstalowano usług iOS: ${it.message}") }
    }

    private fun copy(context: Context, asset: String, target: File) {
        val children = runCatching { context.assets.list(asset).orEmpty() }.getOrDefault(emptyArray())
        if (children.isNotEmpty()) {
            target.mkdirs()
            children.forEach { copy(context, "$asset/$it", File(target, it)) }
            return
        }
        target.parentFile?.mkdirs()
        val temp = File(target.path + ".tmp")
        context.assets.open(asset).use { input -> temp.outputStream().use { input.copyTo(it) } }
        temp.setExecutable(true, false)
        check(temp.renameTo(target)) { "nie można zapisać ${target.name}" }
    }
}
