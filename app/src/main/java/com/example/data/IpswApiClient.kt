package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class RemoteIpswDevice(
    val identifier: String,
    val name: String,
    val recommendedFor: String
)

data class RemoteIpswFirmware(
    val deviceIdentifier: String,
    val version: String,
    val buildId: String,
    val fileSizeBytes: Long,
    val sha1Sum: String,
    val sha256Sum: String,
    val url: String,
    val signed: Boolean,
    val releaseDate: String
)

data class DownloadProgress(
    val firmwareId: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val stageLabel: String
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object IpswApiClient {

    /** Matches tiann/iDroid FirmwareDownload.java chunk size (32 MiB) */
    private const val CHUNK_SIZE_BYTES = 32L * 1024L * 1024L
    private const val MAX_RETRIES = 12
    private const val USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko)"

    val supportedDevices: List<RemoteIpswDevice> = listOf(
        RemoteIpswDevice("iPhone14,7", "iPhone 14 (domyślny)", "Domyślny cel tiann/iDroid · P50 / P40 Pro"),
        RemoteIpswDevice("iPhone15,2", "iPhone 14 Pro", "Huawei P50 Pro (Kirin 9000 · 8 GB+ RAM)"),
        RemoteIpswDevice("iPhone14,5", "iPhone 13", "Huawei P40 Pro (Kirin 990 5G)"),
        RemoteIpswDevice("iPhone15,4", "iPhone 15", "Huawei P50 Pro (8 GB+ RAM)"),
        RemoteIpswDevice("iPhone13,2", "iPhone 12", "Uniwersalny ARM64")
    )

    /** Hard whitelist: only builds compiled into bundled libfwprep.so may be downloaded. */
    fun isSupportedFirmware(firmware: RemoteIpswFirmware): Boolean =
        FwprepRunner.isCompatibleFirmware(firmware.deviceIdentifier, firmware.buildId, firmware.fileSizeBytes)

    private val apiClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Dedicated HTTP/1.1 client for Apple CDN downloads.
     * Forcing HTTP/1.1 avoids HTTP/2 RST_STREAM / Connection reset drops on multi-GB Akamai streams.
     */
    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(4, 2, TimeUnit.MINUTES))
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchFirmwares(deviceIdentifier: String): Result<List<RemoteIpswFirmware>> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://api.ipsw.me/v4/device/$deviceIdentifier?type=ipsw")
                    .header("User-Agent", "sjivoOS-Android/1.0")
                    .build()

                apiClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("API ipsw.me zwróciło błąd HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) error("Pusta odpowiedź z api.ipsw.me")

                    val root = JSONObject(body)
                    val arr = root.optJSONArray("firmwares") ?: return@withContext Result.success(emptyList())
                    val result = mutableListOf<RemoteIpswFirmware>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("url", "")
                        if (url.isBlank()) continue
                        result.add(
                            RemoteIpswFirmware(
                                deviceIdentifier = deviceIdentifier,
                                version = obj.optString("version", "?"),
                                buildId = obj.optString("buildid", "?"),
                                fileSizeBytes = obj.optLong("filesize", 0L),
                                sha1Sum = obj.optString("sha1sum", ""),
                                sha256Sum = obj.optString("sha256sum", ""),
                                url = url,
                                signed = obj.optBoolean("signed", false),
                                releaseDate = obj.optString("releasedate", "").take(10)
                            )
                        )
                    }
                    Result.success(result.take(15))
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    suspend fun downloadIpsw(
        context: Context,
        firmware: RemoteIpswFirmware,
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val db = SjivoDatabase.getInstance(context)
            val settings = db.settingsDao().get()
            val loc = runCatching { IpswStorageManager.StorageLocation.valueOf(settings?.ipswStorageLocation ?: "INTERNAL") }.getOrDefault(IpswStorageManager.StorageLocation.INTERNAL)
            val targetDir = IpswStorageManager.getStorageDirectory(context, loc)
            if (!targetDir.exists()) targetDir.mkdirs()

            val safeFileName = "${firmware.deviceIdentifier}_${firmware.version}_${firmware.buildId}.ipsw"
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(targetDir, safeFileName)
            val tempFile = File(targetDir, "$safeFileName.part")
            val firmwareKey = "${firmware.deviceIdentifier}_${firmware.buildId}"

            // Ensure HTTPS to prevent plaintext resets / cleartext blocks on modern Android
            val downloadUrl = firmware.url.replaceFirst(Regex("^http://"), "https://")
            var totalBytes = firmware.fileSizeBytes
            if (tempFile.exists() && totalBytes > 0L && tempFile.length() > totalBytes) {
                tempFile.delete()
            }

            // Probe exact content length & Range support with HEAD if needed (with fallback retries)
            var supportsRange = true
            var probeAttempt = 0
            while (coroutineContext.isActive && totalBytes <= 0L) {
                try {
                    val headReq = Request.Builder()
                        .url(downloadUrl)
                        .head()
                        .header("User-Agent", USER_AGENT)
                        .header("Accept-Encoding", "identity")
                        .build()
                    downloadClient.newCall(headReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            totalBytes = resp.header("Content-Length")?.toLongOrNull() ?: totalBytes
                            val acceptRanges = resp.header("Accept-Ranges")
                            if (acceptRanges.equals("none", ignoreCase = true)) {
                                supportsRange = false
                            }
                        }
                    }
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (io: IOException) {
                    probeAttempt++
                    if (probeAttempt >= 3) break
                    delay(1500L * probeAttempt)
                }
            }

            var downloaded = if (tempFile.exists()) tempFile.length() else 0L
            val initialBytes = downloaded
            val sessionStartMs = System.currentTimeMillis()
            var lastEmitMs = 0L
            var consecutiveErrors = 0
            var waitSec = 2
            val buffer = ByteArray(256 * 1024)

            if (downloaded > 0L) {
                onProgress(
                    DownloadProgress(
                        firmwareId = firmwareKey,
                        downloadedBytes = downloaded,
                        totalBytes = totalBytes,
                        bytesPerSecond = 0L,
                        stageLabel = "Wznawianie pobierania od ${(downloaded / (1024 * 1024))} MB…"
                    )
                )
            }

            // Chunked HTTP Range loop with exponential backoff (never drops partial progress on Connection reset)
            while (coroutineContext.isActive && (totalBytes <= 0L || downloaded < totalBytes)) {
                val rangeStart = downloaded
                val rangeEnd = if (totalBytes > 0L && supportsRange) {
                    minOf(totalBytes - 1L, rangeStart + CHUNK_SIZE_BYTES - 1L)
                } else {
                    -1L
                }

                try {
                    val reqBuilder = Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "*/*")
                        .header("Accept-Encoding", "identity")
                        .header("Connection", "close") // Fresh TCP socket per chunk avoids stale Akamai resets

                    if (supportsRange && rangeStart >= 0L) {
                        val rangeHeader = if (rangeEnd >= rangeStart) {
                            "bytes=$rangeStart-$rangeEnd"
                        } else {
                            "bytes=$rangeStart-"
                        }
                        reqBuilder.header("Range", rangeHeader)
                    }

                    downloadClient.newCall(reqBuilder.build()).execute().use { response ->
                        val code = response.code
                        if (code == 416 && totalBytes > 0L && downloaded >= totalBytes) {
                            // Already complete
                            return@use
                        }
                        if (!response.isSuccessful) {
                            if (code in 500..599 || code == 429 || code == 408) {
                                throw IOException("Serwer Apple CDN zwrócił tymczasowy błąd HTTP $code")
                            }
                            error("Serwer Apple CDN zwrócił błąd HTTP $code")
                        }

                        val body = response.body ?: throw IOException("Pusty strumień z Apple CDN")
                        val isPartial = (code == 206)

                        if (isPartial) {
                            val cr = response.header("Content-Range")
                            val parsedTotal = cr?.substringAfter('/', "")?.trim()?.toLongOrNull()
                            if (parsedTotal != null && parsedTotal > 0L) {
                                totalBytes = parsedTotal
                            }
                        } else {
                            // Server ignored Range and returned 200 OK from byte 0
                            supportsRange = false
                            if (rangeStart > 0L) {
                                downloaded = 0L
                            }
                            if (body.contentLength() > 0L) {
                                totalBytes = body.contentLength()
                            }
                        }

                        RandomAccessFile(tempFile, "rw").use { raf ->
                            if (isPartial && rangeStart > 0L) {
                                raf.seek(rangeStart)
                            } else if (!isPartial) {
                                raf.setLength(0L)
                                raf.seek(0L)
                            }

                            body.byteStream().use { input ->
                                while (coroutineContext.isActive) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    if (read == 0) continue
                                    raf.write(buffer, 0, read)
                                    downloaded += read

                                    // Progress reset of retry budget once real bytes arrive
                                    consecutiveErrors = 0
                                    waitSec = 2

                                    val now = System.currentTimeMillis()
                                    if (now - lastEmitMs >= 200L) {
                                        lastEmitMs = now
                                        val elapsedSec = ((now - sessionStartMs).coerceAtLeast(1L)) / 1000.0
                                        val sessionBytes = (downloaded - initialBytes).coerceAtLeast(0L)
                                        onProgress(
                                            DownloadProgress(
                                                firmwareId = firmwareKey,
                                                downloadedBytes = downloaded,
                                                totalBytes = totalBytes,
                                                bytesPerSecond = (sessionBytes / elapsedSec).toLong(),
                                                stageLabel = if (supportsRange) {
                                                    "Pobieranie z Apple CDN (HTTP/1.1 · Range 32 MB)…"
                                                } else {
                                                    "Pobieranie z Apple CDN (strumień ciągły)…"
                                                }
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // If server didn't tell us totalBytes and closed cleanly on 200 OK, we're done
                        if (!isPartial && totalBytes <= 0L) {
                            totalBytes = downloaded
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (io: IOException) {
                    if (!coroutineContext.isActive) throw CancellationException("Anulowano pobieranie")
                    if (isNoSpaceError(io)) {
                        error("Brak wolnego miejsca w pamięci urządzenia (ENOSPC).")
                    }
                    // Sync actual flushed length from disk before retrying
                    if (tempFile.exists()) {
                        downloaded = tempFile.length()
                    }
                    consecutiveErrors++
                    if (consecutiveErrors > MAX_RETRIES) {
                        val mb = downloaded / (1024 * 1024)
                        error("Połączenie było zrywane ($MAX_RETRIES prób): ${io.localizedMessage ?: "Connection reset"}. Zapisano $mb MB — możesz wznowić ponownie.")
                    }
                    val reason = when {
                        io.message?.contains("reset", ignoreCase = true) == true -> "Connection reset"
                        io.message?.contains("timeout", ignoreCase = true) == true -> "Limit czasu"
                        else -> io.javaClass.simpleName
                    }
                    for (secLeft in waitSec downTo 1) {
                        if (!coroutineContext.isActive) throw CancellationException("Anulowano pobieranie")
                        onProgress(
                            DownloadProgress(
                                firmwareId = firmwareKey,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                bytesPerSecond = 0L,
                                stageLabel = "$reason — ponawiam za ${secLeft} s (próba $consecutiveErrors/$MAX_RETRIES)…"
                            )
                        )
                        delay(1000L)
                    }
                    waitSec = (waitSec * 2).coerceAtMost(30)
                }
            }

            if (!coroutineContext.isActive) {
                throw CancellationException("Anulowano pobieranie")
            }

            val finalLen = tempFile.length()
            if (totalBytes > 0L && finalLen != totalBytes) {
                error("Pobrano niepełny lub niezgodny plik IPSW: $finalLen B (oczekiwano $totalBytes B). Spróbuj wznowić pobieranie.")
            }

            // Streaming SHA-1 verification after download completes
            if (firmware.sha1Sum.isNotBlank()) {
                val sha1 = computeSha1Streaming(tempFile, totalBytes, firmwareKey, onProgress)
                if (!sha1.equals(firmware.sha1Sum, ignoreCase = true)) {
                    tempFile.delete()
                    error("Niezgodność sumy SHA-1! Oczekiwano ${firmware.sha1Sum.take(10)}…, otrzymano ${sha1.take(10)}…")
                }
            }

            if (destFile.exists()) destFile.delete()
            val renamed = tempFile.renameTo(destFile)
            if (!renamed) {
                runCatching {
                    tempFile.inputStream().use { input -> destFile.outputStream().use { input.copyTo(it) } }
                    tempFile.delete()
                }.onFailure {
                    error("Nie można zapisać pliku IPSW w katalogu ${targetDir.absolutePath}: ${it.message}")
                }
            }
            Result.success(destFile)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun computeSha1Streaming(
        file: File,
        totalBytes: Long,
        firmwareKey: String,
        onProgress: (DownloadProgress) -> Unit
    ): String {
        val digest = MessageDigest.getInstance("SHA-1")
        val buf = ByteArray(1024 * 1024)
        var processed = 0L
        var lastEmit = 0L
        FileInputStream(file).use { input ->
            while (coroutineContext.isActive) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
                processed += n
                val now = System.currentTimeMillis()
                if (now - lastEmit >= 250L) {
                    lastEmit = now
                    onProgress(
                        DownloadProgress(
                            firmwareId = firmwareKey,
                            downloadedBytes = processed,
                            totalBytes = if (totalBytes > 0L) totalBytes else file.length(),
                            bytesPerSecond = 0L,
                            stageLabel = "Weryfikacja sumy SHA-1…"
                        )
                    )
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isNoSpaceError(e: IOException): Boolean {
        val msg = e.message.orEmpty()
        return msg.contains("ENOSPC", ignoreCase = true) ||
            msg.contains("No space left", ignoreCase = true)
    }
}
