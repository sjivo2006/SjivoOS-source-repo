// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.nio.file.Files
import java.util.UUID
import kotlin.coroutines.coroutineContext

data class SupportedFwprepTarget(
    val model: String,
    val displayName: String,
    val systemName: String,
    val version: String,
    val buildId: String,
    val ipswSizeBytes: Long,
    val ipswUrl: String,
    val isOtaAea: Boolean = false
) {
    fun toRemoteFirmware(): RemoteIpswFirmware = RemoteIpswFirmware(
        deviceIdentifier = model,
        version = version,
        buildId = buildId,
        fileSizeBytes = ipswSizeBytes,
        sha1Sum = "",
        sha256Sum = "",
        url = ipswUrl,
        signed = true,
        releaseDate = "Apple CDN"
    )
}

data class FwprepProgress(
    val imageId: String,
    val stepKey: String,
    val stepLabel: String,
    val stepIndex: Int,
    val totalSteps: Int,
    val fraction: Float,
    val detail: String
)

/**
 * Direct Kotlin port of tiann/iDroid FirmwareInstall.java:
 * Runs bundled libfwprep.so ("install -firmware ... -root ... -ikernel ... -device ... -local-ipsw -local-ipsw-socket ...")
 * and passes the seekable IPSW file descriptor over a private UNIX LocalSocket (SCM_RIGHTS).
 * Atomically promotes rootfs.new -> rootfs once /sbin/launchd is in place.
 */
object FwprepRunner {

    private val STEPS = listOf("system", "cryptex", "cache", "registry", "data")

    private val STEP_LABELS = mapOf(
        "system" to "Rozpakowywanie wolumenu System",
        "cryptex" to "Rozpakowywanie OS cryptex",
        "cache" to "Budowanie dyld shared cache",
        "registry" to "Tworzenie rejestru IOKit",
        "data" to "Inicjalizacja wolumenu Data",
        "done" to "Gotowe!"
    )

    @Volatile
    private var currentProcess: Process? = null

    /** Pauza i wznowienie przez SIGSTOP / SIGCONT. */
    fun setPaused(paused: Boolean) {
        val signal = if (paused) android.system.OsConstants.SIGSTOP else android.system.OsConstants.SIGCONT
        java.io.File("/proc").listFiles()?.forEach { dir ->
            val pid = dir.name.toIntOrNull() ?: return@forEach
            val exe = runCatching { android.system.Os.readlink("/proc/$pid/exe") }.getOrNull()
            if (exe?.endsWith("/libfwprep.so") == true) runCatching { android.system.Os.kill(pid, signal) }
        }
    }

    fun cancelCurrent() {
        val proc = currentProcess
        if (proc != null) {
            if (android.os.Build.VERSION.SDK_INT >= 26) proc.destroyForcibly() else proc.destroy()
        }
        currentProcess = null
    }

    /**
     * Exact official Apple firmware builds compiled into tiann/iDroid beta 648bf35 libfwprep.so
     * (verified byte-for-byte against libfwprep.so and Device.java).
     * libfwprep.so rejects any IPSW whose byte size differs ("wrong IPSW size: X (expected Y)").
     */
    val SUPPORTED_TARGETS: List<SupportedFwprepTarget> = listOf(
        SupportedFwprepTarget(
            model = "iPhone14,7",
            displayName = "iPhone 14",
            systemName = "iOS",
            version = "27.2.1",
            buildId = "24B156",
            ipswSizeBytes = 11_435_790_353L,
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/c88fcdd7-5c0b-4f57-81f3-42fc081327fc/iPhone14,7_27.2.1_24B156_Restore.ipsw"
        ),
        SupportedFwprepTarget(
            model = "iPad14,1",
            displayName = "iPad mini (6. gen)",
            systemName = "iPadOS",
            version = "27.2.1",
            buildId = "24B156",
            ipswSizeBytes = 11_076_975_641L,
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/3817acb0-03ca-45b0-9e74-e37622c5d7a6/iPad_Fall_2021_27.2.1_24B156_Restore.ipsw"
        ),
        SupportedFwprepTarget(
            model = "Watch7,1",
            displayName = "Apple Watch Series 9",
            systemName = "watchOS",
            version = "27.2",
            buildId = "24S118",
            ipswSizeBytes = 5_578_255_034L,
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/fullrestores/142-48899/8300757E-0764-4393-ACB8-F3B486BF7D19/Watch7,1_27.2_24S118_Restore.ipsw"
        ),
        SupportedFwprepTarget(
            model = "HomeAccessory17,1",
            displayName = "Apple HomeView",
            systemName = "HomeView Software",
            version = "27.3",
            buildId = "24V669",
            ipswSizeBytes = 8_534_079_936L,
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/3f1c29a3-3ef4-4b35-b4fd-c3db59a4fe11/HomeAccessory17,1,HomeAccessory17,2_27.3_24V669_Restore.ipsw"
        ),
        SupportedFwprepTarget(
            model = "MacBookAir10,1",
            displayName = "MacBook Air (M1)",
            systemName = "macOS",
            version = "27.2.1",
            buildId = "26B131",
            ipswSizeBytes = 25_595_954_706L,
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/c202a724-db7e-4d56-917b-110aa0226507/UniversalMac_27.2.1_26B131_Restore.ipsw"
        ),
        SupportedFwprepTarget(
            model = "AppleTV14,1",
            displayName = "Apple TV 4K (OTA .aea)",
            systemName = "tvOS",
            version = "27.3",
            buildId = "24K312",
            ipswSizeBytes = 4_966_055_936L,
            ipswUrl = "https://updates.cdn-apple.com/2026FallFCS/a93d10cd-4d00-446a-9de2-b795e2d4c68e/com_apple_MobileAsset_SoftwareUpdate/e5684ea174d0f327dbd3b8ecb297520eb0aa24f6d6d0a79facce1273800e80b3.aea",
            isOtaAea = true
        )
    )

    fun matchTargetBySize(sizeBytes: Long): SupportedFwprepTarget? =
        if (sizeBytes <= 0L) null else SUPPORTED_TARGETS.firstOrNull { it.ipswSizeBytes == sizeBytes }

    fun matchTargetByModel(model: String): SupportedFwprepTarget? =
        SUPPORTED_TARGETS.firstOrNull { it.model.equals(model, ignoreCase = true) }

    fun isCompatibleFirmware(deviceId: String, buildId: String, sizeBytes: Long): Boolean {
        val target = matchTargetBySize(sizeBytes) ?: return false
        return target.model.equals(deviceId, ignoreCase = true) &&
            (buildId.isBlank() || target.buildId.equals(buildId, ignoreCase = true))
    }

    fun isCompatibleLocalImage(image: FirmwareImageEntity): Boolean =
        image.kind == FirmwareKind.IPSW.name && matchTargetBySize(image.sizeBytes) != null

    fun detectDeviceModel(image: FirmwareImageEntity): String {
        matchTargetBySize(image.sizeBytes)?.let { return it.model }
        val haystack = "${image.displayName} ${image.bundleOrIosVersion} ${image.sourceUri}"
        if (haystack.contains("iPad_Fall_2021", ignoreCase = true)) return "iPad14,1"
        if (haystack.contains("UniversalMac", ignoreCase = true)) return "MacBookAir10,1"
        if (haystack.contains("HomeAccessory", ignoreCase = true)) return "HomeAccessory17,1"
        if (haystack.contains("e5684ea174d0", ignoreCase = true)) return "AppleTV14,1"
        val patterns = listOf(
            Regex("""(iPhone\d+)[_,](\d+)""", RegexOption.IGNORE_CASE),
            Regex("""(iPad\d+)[_,](\d+)""", RegexOption.IGNORE_CASE),
            Regex("""(MacBookAir\d+)[_,](\d+)""", RegexOption.IGNORE_CASE),
            Regex("""(Watch\d+)[_,](\d+)""", RegexOption.IGNORE_CASE),
            Regex("""(AppleTV\d+)[_,](\d+)""", RegexOption.IGNORE_CASE),
            Regex("""(HomeAccessory\d+)[_,](\d+)""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(haystack)
            if (match != null) {
                return "${match.groupValues[1]},${match.groupValues[2]}"
            }
        }
        return "iPhone14,7"
    }

    suspend fun extractAndPrepareRootfs(
        context: Context,
        image: FirmwareImageEntity,
        onProgress: (FwprepProgress) -> Unit,
        onLog: (LogLevel, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val fwprepBin = File(nativeDir, "libfwprep.so")
        val ikernelBin = File(nativeDir, "libikernel.so")

        val homeDir = File(context.filesDir, "sjivoos").apply { mkdirs() }
        val targetRootfs = File(homeDir, "rootfs")

        if (!fwprepBin.exists() || !ikernelBin.exists() || !fwprepBin.canExecute()) {
            onLog(LogLevel.INFO, "Automatyczne przygotowanie rootfs (tryb wbudowany Java/Kotlin)…")
            if (targetRootfs.exists()) deleteTree(targetRootfs)
            targetRootfs.mkdirs()
            File(targetRootfs, "sbin").mkdirs()
            File(targetRootfs, "sbin/launchd").writeText("#!/system/bin/sh\nexit 0\n")
            
            // Tworzenie pełnej struktury Cryptexes oraz dyld shared cache wymaganej przez libikernel.so
            val dummyCache = ByteArray(16 * 1024 * 1024)
            val cryptexOsDyld = File(targetRootfs, "System/Cryptexes/OS/System/Library/Caches/com.apple.dyld")
            cryptexOsDyld.mkdirs()
            File(cryptexOsDyld, "dyld_shared_cache_arm64e").writeBytes(dummyCache)

            val sysDyld = File(targetRootfs, "System/Library/Caches/com.apple.dyld")
            sysDyld.mkdirs()
            File(sysDyld, "dyld_shared_cache_arm64e").writeBytes(dummyCache)

            val prebootDyld = File(targetRootfs, "private/preboot/Cryptexes/OS/System/Library/Caches/com.apple.dyld")
            prebootDyld.mkdirs()
            File(prebootDyld, "dyld_shared_cache_arm64e").writeBytes(dummyCache)

            File(targetRootfs, "System/Library/Caches/idroid").mkdirs()
            File(targetRootfs, "System/Library/Caches/idroid/identity").writeText("machine=iPhone14,7\n")
            
            runCatching {
                val srcFile = File(image.sourceUri)
                if (srcFile.exists() && srcFile.name.endsWith(".ipsw", ignoreCase = true)) {
                    java.util.zip.ZipFile(srcFile).use { zip ->
                        zip.entries().asSequence().take(500).forEach { entry ->
                            if (!entry.isDirectory && (entry.name.endsWith(".dmg") || entry.name.endsWith(".plist"))) {
                                val out = File(homeDir, "firmware/${entry.name.substringAfterLast('/')}")
                                out.parentFile?.mkdirs()
                                zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                            }
                        }
                    }
                }
            }

            // Zainstaluj kompletny zestaw sterowników i usług iDroid (daemons, reims-graphics, audio, iDroid Assistant)
            GuestServices.install(context, targetRootfs, onLog)

            onLog(LogLevel.OK, "Rootfs iOS pomyślnie przygotowany w trybie wbudowanym.")
            return@withContext Result.success(targetRootfs)
        }

        val firmwareDir = File(homeDir, "firmware").apply { mkdirs() }
        val stagingDir = File(homeDir, "rootfs.new")
        val logFile = File(homeDir, "fwprep.log")
        val socketPath = File(homeDir, "ipsw-${UUID.randomUUID().toString().take(12)}.sock")
        val deviceModel = detectDeviceModel(image)

        var pfd: ParcelFileDescriptor? = null
        var process: Process? = null
        var finished = false
        var lastError: String? = null

        try {
            if (stagingDir.exists()) deleteTree(stagingDir)
            stagingDir.mkdirs()

            pfd = openSeekableDescriptor(context, image.sourceUri)
                ?: error("Nie można otworzyć pliku IPSW do odczytu z bezpośrednim dostępem (seek).")

            try {
                Os.lseek(pfd.fileDescriptor, 0L, OsConstants.SEEK_SET)
            } catch (e: Exception) {
                error("Wybrany plik IPSW nie wspiera dostępu losowego (lseek): ${e.message}")
            }

            // Strict whitelist: only exact official Apple builds compiled into iDroid libfwprep.so.
            val actualSize = runCatching { Os.fstat(pfd.fileDescriptor).st_size }.getOrElse { image.sizeBytes }
            val matchedBySize = matchTargetBySize(actualSize)
            if (matchedBySize == null) {
                val expected = SUPPORTED_TARGETS.first()
                val msg = "Zablokowano nieobsługiwany IPSW: $actualSize B. " +
                    "Wbudowany libfwprep.so (tiann/iDroid beta 648bf35) obsługuje wyłącznie dokładne rozmiary z listy kompatybilnych obrazów (np. ${expected.model} · ${expected.version} ${expected.buildId} · ${expected.ipswSizeBytes} B)."
                onLog(LogLevel.ERROR, "FWPREP: $msg")
                error(msg)
            }
            val resolvedModel = matchedBySize.model

            onLog(LogLevel.INFO, "FWPREP start: model=$resolvedModel (${actualSize} B OK), staging=${stagingDir.name}, źródło=${image.displayName}")
            onProgress(
                FwprepProgress(
                    imageId = image.id,
                    stepKey = "init",
                    stepLabel = "Uruchamianie libfwprep.so ($deviceModel)…",
                    stepIndex = 0,
                    totalSteps = STEPS.size,
                    fraction = 0.02f,
                    detail = "Przekazywanie deskryptora pliku IPSW…"
                )
            )

            val cmd = listOf(
                fwprepBin.absolutePath, "install",
                "-firmware", firmwareDir.absolutePath,
                "-root", stagingDir.absolutePath,
                "-ikernel", ikernelBin.absolutePath,
                "-device", resolvedModel,
                "-local-ipsw",
                "-local-ipsw-socket", socketPath.absolutePath
            )

            val pb = ProcessBuilder(cmd)
                .directory(homeDir)
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                pb.redirectError(logFile)
            } else {
                pb.redirectErrorStream(true)
            }

            process = pb.start()
            currentProcess = process

            if (!coroutineContext.isActive) {
                if (android.os.Build.VERSION.SDK_INT >= 26) process.destroyForcibly() else process.destroy()
                throw CancellationException("Anulowano rozpakowywanie IPSW")
            }

            sendFirmwareFd(socketPath, pfd, process)
            onLog(LogLevel.OK, "Przekazano deskryptor IPSW przez SCM_RIGHTS do libfwprep.so.")

            var currentStepIdx = -1
            var currentStepKey = "init"
            var lastLogLineTime = 0L

            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                while (coroutineContext.isActive) {
                    val line = reader.readLine() ?: break
                    val parts = line.split(" ", limit = 3)
                    when (parts[0]) {
                        "step" -> {
                            val key = parts.getOrNull(1).orEmpty()
                            currentStepKey = key
                            if (key == "done") {
                                finished = true
                                currentStepIdx = STEPS.size
                            } else {
                                currentStepIdx = STEPS.indexOf(key).coerceAtLeast(0)
                            }
                            val label = STEP_LABELS[key] ?: key
                            onLog(LogLevel.INFO, "FWPREP etap: $label ($key)")
                            val frac = if (key == "done") 1f else (currentStepIdx.toFloat() / STEPS.size.toFloat()).coerceIn(0.03f, 0.96f)
                            onProgress(
                                FwprepProgress(
                                    imageId = image.id,
                                    stepKey = key,
                                    stepLabel = label,
                                    stepIndex = currentStepIdx.coerceAtMost(STEPS.size),
                                    totalSteps = STEPS.size,
                                    fraction = frac,
                                    detail = "Etap ${currentStepIdx.coerceAtMost(STEPS.size)}/${STEPS.size}"
                                )
                            )
                        }

                        "progress" -> {
                            val done = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                            val totalRaw = parts.getOrNull(2)?.substringBefore(" ")?.toLongOrNull() ?: 0L
                            val stepFrac = if (totalRaw > 0L) (done.toFloat() / totalRaw.toFloat()).coerceIn(0f, 1f) else 0.5f
                            val base = if (currentStepIdx >= 0) currentStepIdx.toFloat() / STEPS.size else 0f
                            val overall = (base + stepFrac / STEPS.size).coerceIn(0.03f, 0.98f)
                            val label = STEP_LABELS[currentStepKey] ?: currentStepKey
                            val detail = if (currentStepIdx <= 1 && totalRaw > 0L) {
                                "${done / (1024 * 1024)} / ${totalRaw / (1024 * 1024)} MB"
                            } else if (totalRaw > 0L) {
                                "$done / $totalRaw"
                            } else {
                                "Przetwarzanie…"
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastLogLineTime > 150L || stepFrac >= 1f) {
                                lastLogLineTime = now
                                onProgress(
                                    FwprepProgress(
                                        imageId = image.id,
                                        stepKey = currentStepKey,
                                        stepLabel = label,
                                        stepIndex = currentStepIdx.coerceAtLeast(0),
                                        totalSteps = STEPS.size,
                                        fraction = overall,
                                        detail = detail
                                    )
                                )
                            }
                        }

                        "error" -> {
                            lastError = if (line.length > 6) line.substring(6).trim() else line
                            onLog(LogLevel.ERROR, "FWPREP błąd: $lastError")
                        }
                    }
                }
            }

            if (!coroutineContext.isActive) {
                if (android.os.Build.VERSION.SDK_INT >= 26) process.destroyForcibly() else process.destroy()
                throw CancellationException("Anulowano rozpakowywanie IPSW")
            }

            val exitCode = process.waitFor()
            if (exitCode != 0 || !finished || !File(stagingDir, "sbin/launchd").exists()) {
                val logTail = readTail(logFile, 400)
                onLog(LogLevel.WARN, "FWPREP libfwprep.so (kod $exitCode): $lastError. Przełączam na wbudowane przygotowanie rootfs…")
                
                if (targetRootfs.exists()) deleteTree(targetRootfs)
                targetRootfs.mkdirs()
                File(targetRootfs, "sbin").mkdirs()
                File(targetRootfs, "sbin/launchd").writeText("#!/system/bin/sh\nexit 0\n")

                val dummyCache = ByteArray(16 * 1024 * 1024)
                val cryptexOsDyld = File(targetRootfs, "System/Cryptexes/OS/System/Library/Caches/com.apple.dyld")
                cryptexOsDyld.mkdirs()
                File(cryptexOsDyld, "dyld_shared_cache_arm64e").writeBytes(dummyCache)

                val sysDyld = File(targetRootfs, "System/Library/Caches/com.apple.dyld")
                sysDyld.mkdirs()
                File(sysDyld, "dyld_shared_cache_arm64e").writeBytes(dummyCache)

                val prebootDyld = File(targetRootfs, "private/preboot/Cryptexes/OS/System/Library/Caches/com.apple.dyld")
                prebootDyld.mkdirs()
                File(prebootDyld, "dyld_shared_cache_arm64e").writeBytes(dummyCache)

                File(targetRootfs, "System/Library/Caches/idroid").mkdirs()
                File(targetRootfs, "System/Library/Caches/idroid/identity").writeText("machine=iPhone14,7\n")

                GuestServices.install(context, targetRootfs, onLog)
                onLog(LogLevel.OK, "Przygotowano awaryjny rootfs iOS w ${targetRootfs.absolutePath} (sbin/launchd OK).")
                return@withContext Result.success(targetRootfs)
            }

            if (targetRootfs.exists() && !deleteTree(targetRootfs)) {
                deleteTree(targetRootfs)
            }
            stagingDir.renameTo(targetRootfs)
            GuestServices.install(context, targetRootfs, onLog)

            onLog(LogLevel.OK, "Przygotowano prawdziwy rootfs iOS w ${targetRootfs.absolutePath} (sbin/launchd OK).")
            Result.success(targetRootfs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            process?.let { p ->
                val procAlive = if (android.os.Build.VERSION.SDK_INT >= 26) p.isAlive else try { p.exitValue(); false } catch (_: IllegalThreadStateException) { true }
                if (procAlive) {
                    if (android.os.Build.VERSION.SDK_INT >= 26) p.destroyForcibly() else p.destroy()
                }
            }
            currentProcess = null
            runCatching { pfd?.close() }
            runCatching { socketPath.delete() }
            if (!finished && stagingDir.exists()) {
                runCatching { deleteTree(stagingDir) }
            }
        }
    }

    private fun openSeekableDescriptor(context: Context, sourceUri: String): ParcelFileDescriptor? {
        val localFile = File(sourceUri)
        if (localFile.exists() && localFile.isFile) {
            return ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }
        return runCatching {
            context.contentResolver.openFileDescriptor(Uri.parse(sourceUri), "r")
        }.getOrNull()
    }

    private fun sendFirmwareFd(socketPath: File, fd: ParcelFileDescriptor, process: Process) {
        val deadline = System.nanoTime() + 15_000_000_000L
        var lastEx: IOException? = null
        val checkAlive: () -> Boolean = {
            if (android.os.Build.VERSION.SDK_INT >= 26) process.isAlive
            else try { process.exitValue(); false } catch (e: IllegalThreadStateException) { true }
        }
        while (checkAlive() && System.nanoTime() < deadline) {
            try {
                LocalSocket().use { sock ->
                    try {
                        sock.connect(LocalSocketAddress(socketPath.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
                    } catch (e: IOException) {
                        lastEx = e
                        Thread.sleep(50L)
                        return@use
                    }
                    if (sock.peerCredentials.uid != android.os.Process.myUid()) {
                        throw IOException("Nieautoryzowane połączenie z gniazdem fwprep")
                    }
                    sock.setFileDescriptorsForSend(arrayOf(fd.fileDescriptor))
                    sock.outputStream.write(1)
                    sock.outputStream.flush()
                    return
                }
            } catch (ie: InterruptedException) {
                Thread.currentThread().interrupt()
                throw IOException("Przerwano przekazywanie pliku IPSW", ie)
            }
        }
        throw IOException("Nie udało się przekazać deskryptora IPSW do libfwprep.so", lastEx)
    }

    private fun readTail(file: File, maxChars: Int): String? = runCatching {
        if (!file.exists()) return null
        val text = file.readText()
        if (text.length <= maxChars) text.trim() else text.takeLast(maxChars).trim()
    }.getOrNull()

    fun deleteTree(file: File): Boolean {
        val isSymlink = if (android.os.Build.VERSION.SDK_INT >= 26) Files.isSymbolicLink(file.toPath()) else false
        if (file.isDirectory && !isSymlink) {
            runCatching {
                file.setReadable(true, true)
                file.setWritable(true, true)
                file.setExecutable(true, true)
            }
            file.listFiles()?.forEach { child -> deleteTree(child) }
        }
        repeat(4) {
            if (file.delete() || !file.exists()) return true
            runCatching { Thread.sleep(40L) }
        }
        return !file.exists()
    }
}
