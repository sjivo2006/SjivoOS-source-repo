// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.DeviceCompatibilityChecker
import com.example.data.SystemPermissionManager
import com.example.data.tr

@Composable
fun FirstRunWizardDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val compat = remember { DeviceCompatibilityChecker.analyzeDevice() }
    val adbGrant = remember { SystemPermissionManager.adbGrantCommands(context) }

    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(tr("Konfiguracja startowa SjivoOS", "SjivoOS First-Run Setup"))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${compat.deviceModelName} · ${compat.architecture} · API ${compat.androidVersion}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!compat.isSupported) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = compat.warningMessage ?: "Urządzenie może wymagać trybu kompatybilności CPU.",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                Text(
                    text = tr(
                        "Aby wszystkie funkcje (prawa administratora jądra, logi systemowe, instalacja pakietów) działały poprawnie, nadaj uprawnienia:",
                        "For full features (kernel root privileges, logcat, package installer) to work, grant permissions:"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )

                Button(
                    onClick = {
                        activity?.let { SystemPermissionManager.requestRuntimePermissions(it) }
                        SystemPermissionManager.openNextSpecialAccess(context)
                        Toast.makeText(context, "Otwierano uprawnienia systemowe", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(tr("Nadaj uprawnienia dynamiczne", "Grant Runtime & Special Access"))
                }

                if (adbGrant.isNotBlank()) {
                    Text(
                        text = tr("Wymagane komendy ADB (dla pełnego dostępu rootless/systemowego):", "Required ADB commands for system/rootless access:"),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = adbGrant,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("SjivoADB", adbGrant))
                                Toast.makeText(context, "Skopiowano komendy ADB do schowka", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(tr("Pomiń i uruchom", "Skip & Launch"))
            }
        }
    )
}
