// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BridgeLogger {

    fun log(context: Context, bridgeName: String, message: String) {
        runCatching {
            val bridgeDir = File(context.filesDir, "sjivoos/bridges").apply { mkdirs() }
            val logFile = File(bridgeDir, "$bridgeName-bridge.log")
            val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
            val line = "$ts [$bridgeName] $message\n"
            logFile.appendText(line)
        }
    }

    fun readBridgeLog(context: Context, bridgeName: String, maxChars: Int = 4000): String {
        return runCatching {
            val logFile = File(context.filesDir, "sjivoos/bridges/$bridgeName-bridge.log")
            if (!logFile.exists()) "Brak logów dla mostka $bridgeName."
            else {
                val text = logFile.readText()
                if (text.length <= maxChars) text else text.takeLast(maxChars)
            }
        }.getOrDefault("Nie można odczytać logów mostka $bridgeName.")
    }
}
