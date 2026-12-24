// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import java.io.File
import java.nio.charset.StandardCharsets

object IosClipboardBridge {
    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val clipFile = File(home, "clipboard.txt")
        runCatching {
            val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val text = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: return
            clipFile.writeText(text, StandardCharsets.UTF_8)
        }.onFailure {
            Log.w("IosClipboardBridge", "Clipboard bridge error: ${it.message}")
        }
    }
}
