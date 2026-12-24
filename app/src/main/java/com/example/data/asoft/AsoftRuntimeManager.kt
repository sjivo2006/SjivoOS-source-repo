// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data.asoft

import android.content.Context
import com.example.data.LogLevel
import dev.asoft.runtime.AsoftCoreBridge
import dev.asoft.runtime.AsoftIpaRunner
import java.io.File

data class AsoftRuntimeReport(
    val engineName: String = AsoftCoreBridge.ENGINE_NAME,
    val version: String = AsoftCoreBridge.ENGINE_VERSION,
    val isInitialized: Boolean,
    val installedAppsCount: Int,
    val asoftHomePath: String,
    val statusSummary: String
)

/**
 * Kotlin manager for ASoft iOS Runtime engine (alpersamur3/asoft-ios-android).
 * Operates in complete isolation from tiann/iDroid.
 */
object AsoftRuntimeManager {

    fun inspect(context: Context): AsoftRuntimeReport {
        AsoftCoreBridge.initAsoftEnvironment(context)
        val home = AsoftCoreBridge.getAsoftHome(context)
        val apps = AsoftCoreBridge.getAsoftAppsDir(context)
        val isInit = AsoftCoreBridge.isAsoftReady(context)

        val installedApps = apps.listFiles { f -> f.isDirectory && f.name.startsWith("asoft_app_") }?.size ?: 0

        val summary = if (isInit) {
            "Silnik ASoft iOS Subsystem jest gotowy ($installedApps zlokalizowanych pakietów IPA)."
        } else {
            "Silnik ASoft nie został zainicjowany w katalogu ${home.name}."
        }

        return AsoftRuntimeReport(
            isInitialized = isInit,
            installedAppsCount = installedApps,
            asoftHomePath = home.absolutePath,
            statusSummary = summary
        )
    }

    fun installIpaToAsoftEngine(
        context: Context,
        uri: android.net.Uri,
        appName: String,
        onLog: (LogLevel, String) -> Unit
    ): Result<String> {
        return runCatching {
            onLog(LogLevel.INFO, "ASoft: Instalacja pakietu IPA w podsystemie ASoft…")
            val appId = AsoftIpaRunner.installIpaToAsoft(context, uri, appName)
            onLog(LogLevel.OK, "ASoft: Pomyślnie zainstalowano $appName ($appId) w silniku ASoft.")
            appId
        }.onFailure { err ->
            onLog(LogLevel.ERROR, "ASoft błąd instalacji IPA: ${err.message}")
        }
    }
}
