// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Requests every grantable Android permission and reports protected/signature-only
 * permissions that require platform signing or explicit ADB grant.
 */
object SystemPermissionManager {

    private val PROTECTED = arrayOf(
        "android.permission.WRITE_SECURE_SETTINGS",
        "android.permission.READ_LOGS",
        "android.permission.INSTALL_PACKAGES"
    )

    fun runtimePermissions(): Array<String> {
        val list = mutableListOf(
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.CAMERA",
            "android.permission.RECORD_AUDIO"
        )
        if (Build.VERSION.SDK_INT <= 32) {
            list += "android.permission.READ_EXTERNAL_STORAGE"
            list += "android.permission.WRITE_EXTERNAL_STORAGE"
        }
        return list.toTypedArray()
    }

    fun missingRuntimePermissions(context: Context): List<String> =
        runtimePermissions().filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

    fun missingProtectedPermissions(context: Context): List<String> =
        PROTECTED.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

    fun requestRuntimePermissions(activity: Activity, requestCode: Int = 9001) {
        val missing = missingRuntimePermissions(activity)
        if (missing.isNotEmpty()) activity.requestPermissions(missing.toTypedArray(), requestCode)
    }

    /** Opens the first pending special-access screen (storage, overlay, write settings, battery, install). */
    fun openNextSpecialAccess(context: Context): Boolean {
        val intents = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            intents += Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        if (!Settings.canDrawOverlays(context)) {
            intents += Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        if (!Settings.System.canWrite(context)) {
            intents += Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
            intents += Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            intents += Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        val next = intents.firstOrNull() ?: return false
        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(next)
        return true
    }

    fun adbGrantCommands(context: Context): String =
        missingProtectedPermissions(context).joinToString("\n") {
            "adb shell pm grant ${context.packageName} $it"
        }
}
