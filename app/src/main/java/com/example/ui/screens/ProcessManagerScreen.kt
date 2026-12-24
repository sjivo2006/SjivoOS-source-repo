// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.ui.screens

import android.os.Process
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.tr
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import java.io.File

data class ProcInfo(val name: String, val pid: Int, val exe: String)

@Composable
fun ProcessManagerScreen(
    onStopProcesses: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var procs by remember { mutableStateOf(emptyList<ProcInfo>()) }

    fun scanProcs() {
        val list = mutableListOf<ProcInfo>()
        runCatching {
            File("/proc").listFiles()?.forEach { dir ->
                val pid = dir.name.toIntOrNull() ?: return@forEach
                val exe = runCatching { android.system.Os.readlink("/proc/$pid/exe") }.getOrNull() ?: "unknown"
                if (exe.contains("ikernel") || exe.contains("gpuhost") || exe.contains("sjivoos")) {
                    list.add(ProcInfo(File(exe).name, pid, exe))
                }
            }
        }
        procs = list
    }

    LaunchedEffect(Unit) { scanProcs() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = tr("Menedżer procesów jądra", "Kernel Process Manager"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = tr("Monitoruj i kontroluj aktywne procesy libikernel.so", "Monitor and control active libikernel.so processes"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { scanProcs() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież")
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Aktywne procesy gościa i hosta", "Active guest and host processes"), style = MaterialTheme.typography.titleSmall)
                        Button(
                            onClick = {
                                onStopProcesses()
                                scanProcs()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoseContainer, contentColor = RoseError),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Zabij wszystkie", "Kill all"))
                        }
                    }

                    if (procs.isEmpty()) {
                        Text(
                            text = tr("Brak uruchomionych procesów jądra (sesja nieaktywna).", "No active kernel processes (session idle)."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        procs.forEach { p ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text("PID: ${p.pid} · ${p.exe}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = {
                                        runCatching { Process.killProcess(p.pid) }
                                        scanProcs()
                                    }) {
                                        Icon(Icons.Rounded.Stop, contentDescription = "Zabij", tint = RoseError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
