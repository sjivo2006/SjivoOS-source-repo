// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.os.Environment
import java.io.File

object IpswStorageManager {

    enum class StorageLocation(val label: String, val folderName: String) {
        INTERNAL("Pamięć telefonu (Internal)", "SjivoOS"),
        MICROSD("Karta MicroSD / Zewnętrzna", "SjivoOS_SD")
    }

    fun getStorageDirectory(context: Context, location: StorageLocation = StorageLocation.INTERNAL): File {
        val targetFolder = location.folderName

        // 1. Try public Download/SjivoOS (with write test)
        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val publicDir = File(publicDownloads, targetFolder)
        val canWritePublic = runCatching {
            publicDir.mkdirs()
            val testFile = File(publicDir, ".test_write_${System.currentTimeMillis()}")
            testFile.writeText("test")
            testFile.delete()
            true
        }.getOrDefault(false)

        if (canWritePublic) return publicDir

        // 2. Try App-Specific External Storage (100% writable across Android 8 to 17)
        val externalDirs = context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)
        val targetExtIndex = if (location == StorageLocation.MICROSD && externalDirs.size > 1) 1 else 0
        val baseExtDir = externalDirs.getOrNull(targetExtIndex) ?: context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (baseExtDir != null) {
            val sjivoDir = File(baseExtDir, targetFolder)
            sjivoDir.mkdirs()
            if (sjivoDir.exists()) return sjivoDir
        }

        // 3. Fallback to sandbox filesDir
        val fallback = File(context.filesDir, targetFolder)
        fallback.mkdirs()
        return fallback
    }

    fun scanAllIpswFiles(context: Context): List<File> {
        val results = mutableListOf<File>()
        for (loc in StorageLocation.values()) {
            val dir = getStorageDirectory(context, loc)
            if (dir.exists()) {
                dir.listFiles()?.filter { it.isFile && it.name.endsWith(".ipsw", ignoreCase = true) }?.let {
                    results.addAll(it)
                }
            }
        }
        return results.distinctBy { it.absolutePath }
    }

    fun saveConfirmedDirectoryUri(context: Context, uri: android.net.Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        context.getSharedPreferences("sjivo_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("confirmed_public_dir_uri", uri.toString())
            .apply()
    }

    fun getConfirmedDirectoryUri(context: Context): android.net.Uri? {
        val str = context.getSharedPreferences("sjivo_prefs", Context.MODE_PRIVATE)
            .getString("confirmed_public_dir_uri", null) ?: return null
        return runCatching { android.net.Uri.parse(str) }.getOrNull()
    }
}
