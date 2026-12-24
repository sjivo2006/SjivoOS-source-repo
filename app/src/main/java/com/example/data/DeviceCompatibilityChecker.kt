// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.os.Build

data class DeviceCompatibilityResult(
    val isSupported: Boolean,
    val deviceModelName: String,
    val architecture: String,
    val androidVersion: Int,
    val isArm64: Boolean,
    val warningMessage: String?
)

/**
 * Pre-launch device gate for SjivoOS / tiann-iDroid ARM64 runtime.
 * Must run BEFORE setContent() so unsupported hardware never enters the UI.
 */
object DeviceCompatibilityChecker {

    fun analyzeDevice(): DeviceCompatibilityResult {
        val archs = Build.SUPPORTED_ABIS.joinToString(", ")
        val isArm64 = Build.SUPPORTED_64_BIT_ABIS.any { it.contains("arm64", ignoreCase = true) }
        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val supported = isArm64 && Build.VERSION.SDK_INT >= 24

        val warning = if (!supported) {
            "Urządzenie $deviceName ($archs, Android ${Build.VERSION.RELEASE}) nie jest wspierane. " +
                "Silnik iDroid/ikernel wymaga 64-bitowego ARMv8 (arm64-v8a) oraz Android 7.0+ (API 24)."
        } else {
            null
        }

        return DeviceCompatibilityResult(
            isSupported = supported,
            deviceModelName = deviceName,
            architecture = archs,
            androidVersion = Build.VERSION.SDK_INT,
            isArm64 = isArm64,
            warningMessage = warning
        )
    }
}
