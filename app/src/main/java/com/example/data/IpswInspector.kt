package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

data class IpswInspectionReport(
    val fileName: String,
    val totalEntries: Int,
    val hasBuildManifest: Boolean,
    val hasRestorePlist: Boolean,
    val hasAeaEncryptedDmg: Boolean,
    val dmgEntries: List<String>,
    val kernelCaches: List<String>,
    val deviceTrees: List<String>,
    val summary: String
)

object IpswInspector {

    suspend fun inspectSource(context: Context, sourceUri: String): Result<IpswInspectionReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                val entries = mutableListOf<String>()
                var fileName = sourceUri.substringAfterLast('/')

                if (sourceUri.startsWith("file://") || sourceUri.startsWith("/")) {
                    val path = sourceUri.removePrefix("file://")
                    val file = File(path)
                    if (!file.exists()) error("Plik nie istnieje już w pamięci: ${file.name}")
                    fileName = file.name
                    ZipFile(file).use { zip ->
                        val enumeration = zip.entries()
                        var count = 0
                        while (enumeration.hasMoreElements() && count < 600) {
                            entries.add(enumeration.nextElement().name)
                            count++
                        }
                    }
                } else {
                    val uri = Uri.parse(sourceUri)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ZipInputStream(stream).use { zis ->
                            var count = 0
                            while (count < 400) {
                                val entry = zis.nextEntry ?: break
                                entries.add(entry.name)
                                zis.closeEntry()
                                count++
                            }
                        }
                    } ?: error("Nie można otworzyć strumienia pliku IPSW.")
                }

                val hasBuildManifest = entries.any { it.equals("BuildManifest.plist", ignoreCase = true) || it.endsWith("/BuildManifest.plist") }
                val hasRestorePlist = entries.any { it.equals("Restore.plist", ignoreCase = true) || it.endsWith("/Restore.plist") }
                val dmgEntries = entries.filter {
                    val lower = it.lowercase()
                    lower.endsWith(".dmg") || lower.endsWith(".dmg.aea")
                }.take(8)
                val hasAea = dmgEntries.any { it.endsWith(".aea", ignoreCase = true) }
                val kernels = entries.filter { it.contains("kernelcache", ignoreCase = true) }.take(6)
                val deviceTrees = entries.filter { it.contains("DeviceTree", ignoreCase = true) }.take(6)

                val summary = buildString {
                    append("Wpisów ZIP: ${entries.size}")
                    append(if (hasBuildManifest) " · BuildManifest.plist OK" else " · Brak BuildManifest.plist")
                    if (dmgEntries.isNotEmpty()) append(" · Obrazy DMG: ${dmgEntries.size}")
                    if (hasAea) append(" (AEA — szyfrowany rootfs Apple)")
                    if (kernels.isNotEmpty()) append(" · Kernelcache: ${kernels.size}")
                }

                IpswInspectionReport(
                    fileName = fileName,
                    totalEntries = entries.size,
                    hasBuildManifest = hasBuildManifest,
                    hasRestorePlist = hasRestorePlist,
                    hasAeaEncryptedDmg = hasAea,
                    dmgEntries = dmgEntries,
                    kernelCaches = kernels,
                    deviceTrees = deviceTrees,
                    summary = summary
                )
            }
        }
}
