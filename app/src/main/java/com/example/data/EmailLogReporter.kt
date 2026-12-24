// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.content.Intent

object EmailLogReporter {

    fun sendEmail(context: Context, recipientEmail: String, errorSummary: String, fullLogs: String) {
        val subject = "SjivoOS v0.2 beta - Automatyczny raport błędu / Logi"
        val body = buildString {
            appendLine("=== SjivoOS Error / Crash Report ===")
            appendLine("Wykryto krytyczny błąd w sesji SjivoOS na urządzeniu.")
            appendLine()
            appendLine("Podsumowanie błędu:")
            appendLine(errorSummary)
            appendLine()
            appendLine("Ostatnie logi systemowe:")
            appendLine(fullLogs.takeLast(4000))
        }

        val targetEmail = if (recipientEmail.isNotBlank()) recipientEmail else "sjivo2006@gmail.com"

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(targetEmail))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        runCatching {
            context.startActivity(Intent.createChooser(intent, "Wyślij logi błędów przez e-mail").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
}
