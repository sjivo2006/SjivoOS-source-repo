// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import java.io.File

data class ErrorDiagnosticReport(
    val errorType: String,
    val description: String,
    val suggestedFix: String,
    val rawSnippet: String
)

object ErrorAnalyzer {

    fun analyzeLatestErrors(context: Context): List<ErrorDiagnosticReport> {
        val reports = mutableListOf<ErrorDiagnosticReport>()
        val runtimeDir = File(context.filesDir, "sjivoos")

        val ikernelLog = File(runtimeDir, "ikernel.log")
        val gpuLog = File(runtimeDir, "gpu-host.log")
        val fwprepLog = File(runtimeDir, "fwprep.log")

        if (ikernelLog.exists()) {
            val text = runCatching { ikernelLog.readText() }.getOrDefault("")
            if (text.contains("brak cache dyld") || text.contains("Niepełny system iOS")) {
                reports.add(
                    ErrorDiagnosticReport(
                        errorType = "INCOMPLETE_ROOTFS_DYLD",
                        description = "Wykryto brak wymaganego cache dyld lub struktur Cryptexes w katalogu rootfs.",
                        suggestedFix = "Przejdź do zakładki Obrazy, usuń obecny uszkodzony rootfs i wypakuj czysty obraz IPSW ponownie.",
                        rawSnippet = text.takeLast(400)
                    )
                )
            }
            if (text.contains("exit code 2") || text.contains("usage: ikernel")) {
                reports.add(
                    ErrorDiagnosticReport(
                        errorType = "IKERNEL_USAGE_ERROR",
                        description = "Jądro libikernel.so otrzymało nieobsługiwany argument w linii komend.",
                        suggestedFix = "Zaktualizowano parametry jądra w NativeRuntimeManager do standardowych flag kompatybilnych z iDroid.",
                        rawSnippet = text.takeLast(400)
                    )
                )
            }
        }

        if (gpuLog.exists()) {
            val text = runCatching { gpuLog.readText() }.getOrDefault("")
            if (text.contains("lkan-runtime refused") || text.contains("no graphics device")) {
                reports.add(
                    ErrorDiagnosticReport(
                        errorType = "GPU_VULKAN_FLOOR_REFUSAL",
                        description = "Host GPU zgłosił ograniczenie sterownika Mali/Vulkan (wymagany wyższy profil).",
                        suggestedFix = "SjivoOS automatycznie przełącza się na stabilny sterownik Mesa PanVK lub tryb programowy CPU Fallback.",
                        rawSnippet = text.takeLast(400)
                    )
                )
            }
        }

        if (fwprepLog.exists()) {
            val text = runCatching { fwprepLog.readText() }.getOrDefault("")
            if (text.contains("wrong IPSW size") || text.contains("Niezgodny rozmiar")) {
                reports.add(
                    ErrorDiagnosticReport(
                        errorType = "IPSW_SIZE_MISMATCH",
                        description = "Rozmiar pliku IPSW nie zgadza się z oczekiwanym przez libfwprep.so.",
                        suggestedFix = "Pobierz oficjalny obraz IPSW bezpośrednio z zakładki Obrazy (api.ipsw.me).",
                        rawSnippet = text.takeLast(400)
                    )
                )
            }
        }

        if (reports.isEmpty()) {
            reports.add(
                ErrorDiagnosticReport(
                    errorType = "NO_CRITICAL_ERRORS",
                    description = "Brak wykrytych krytycznych błędów w bieżącej sesji.",
                    suggestedFix = "System działa poprawnie. Gotowy do uruchomienia.",
                    rawSnippet = ""
                )
            )
        }

        return reports
    }
}
