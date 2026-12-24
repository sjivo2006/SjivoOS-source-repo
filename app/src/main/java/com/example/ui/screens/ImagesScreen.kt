package com.example.ui.screens

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FirmwareImageEntity
import com.example.data.FirmwareKind
import com.example.data.FwprepRunner
import com.example.data.IpswInspectionReport
import com.example.data.RemoteIpswDevice
import com.example.data.RemoteIpswFirmware
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatBytes
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.KirinAmberContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError

@Composable
fun ImagesScreen(
    uiState: SjivoUiState,
    onPickIpsw: () -> Unit,
    onPickIpa: () -> Unit,
    onPrepareImage: (FirmwareImageEntity) -> Unit,
    onExtractRootfs: (FirmwareImageEntity) -> Unit,
    onCancelExtraction: () -> Unit,
    onDeleteImage: (FirmwareImageEntity) -> Unit,
    onSelectRemoteDevice: (RemoteIpswDevice) -> Unit,
    onRefreshRemote: () -> Unit,
    onDownloadRemoteIpsw: (RemoteIpswFirmware) -> Unit,
    onCancelDownload: () -> Unit,
    onDismissInspection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ipswList = uiState.images.filter { it.kind == FirmwareKind.IPSW.name }
    val ipaList = uiState.images.filter { it.kind == FirmwareKind.IPA.name }
    val downloadProgress = uiState.downloadProgress
    val extractProgress = uiState.extractProgress

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.images_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tr(
                        "Pobieraj prawdziwe obrazy z Apple CDN (api.ipsw.me) lub importuj lokalne .ipsw / .ipa",
                        "Download official images from Apple CDN (api.ipsw.me) or import local .ipsw / .ipa"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Import Action Bar (zero-permission Android SAF OpenDocument)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPickIpsw,
                    enabled = !uiState.isImporting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("import_ipsw_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_import_ipsw), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onPickIpa,
                    enabled = !uiState.isImporting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("import_ipa_button")
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_import_ipa), maxLines = 1)
                }
            }
            if (uiState.isImporting) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = tr(
                                "Obliczanie sumy SHA-256 i sprawdzanie struktury pakietu…",
                                "Computing SHA-256 and checking package structure…"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Active Download Banner
        if (downloadProgress != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = downloadProgress.stageLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${formatBytes(downloadProgress.downloadedBytes)} / ${formatBytes(downloadProgress.totalBytes)} · ${formatBytes(downloadProgress.bytesPerSecond)}/s",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = onCancelDownload,
                                modifier = Modifier.testTag("cancel_download_button")
                            ) {
                                Icon(Icons.Rounded.Cancel, contentDescription = stringResource(R.string.action_cancel), tint = RoseError)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { downloadProgress.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        // Active fwprep Rootfs Extraction Banner
        if (extractProgress != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = EmeraldContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, EmeraldOk)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = extractProgress.stepLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldOk
                                )
                                Text(
                                    text = "${tr("Etap", "Step")} ${extractProgress.stepIndex}/${extractProgress.totalSteps} · ${extractProgress.detail}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            var paused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                            androidx.compose.material3.TextButton(onClick = {
                                paused = !paused
                                com.example.data.FwprepRunner.setPaused(paused)
                            }) { Text(if (paused) tr("Wznów", "Resume") else tr("Pauza", "Pause")) }
                            IconButton(
                                onClick = onCancelExtraction,
                                modifier = Modifier.testTag("cancel_extract_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Cancel,
                                    contentDescription = stringResource(R.string.action_cancel),
                                    tint = RoseError
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { extractProgress.fraction },
                            color = EmeraldOk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        // Imported IPSW Section
        item {
            SectionHeader(
                title = "${tr("Lokalne obrazy IPSW", "Local IPSW images")} (${ipswList.size})",
                subtitle = tr(
                    "Wypakuj rootfs (/sbin/launchd) przez libfwprep.so lub zbadaj zawartość ZIP",
                    "Extract rootfs (/sbin/launchd) via libfwprep.so or inspect ZIP contents"
                )
            )
        }

        if (ipswList.isEmpty()) {
            item {
                EmptyPackageCard(
                    title = stringResource(R.string.images_empty_ipsw),
                    tip = tr(
                        "Pobierz oficjalny obraz poniżej z api.ipsw.me lub wskaż własny plik .ipsw z pamięci urządzenia.",
                        "Download an official image below from api.ipsw.me or select your own .ipsw from storage."
                    ),
                    icon = Icons.Rounded.SystemUpdateAlt
                )
            }
        } else {
            items(ipswList, key = { it.id }) { image ->
                ImportedPackageCard(
                    image = image,
                    isExtracting = extractProgress != null,
                    onExtractRootfs = { onExtractRootfs(image) },
                    onVerify = { onPrepareImage(image) },
                    onDelete = { onDeleteImage(image) }
                )
            }
        }

        // Imported IPA Section
        item {
            SectionHeader(
                title = "${tr("Pakiety aplikacji IPA", "IPA app packages")} (${ipaList.size})",
                subtitle = tr("Instalacja w iOS (eksperymentalna), tylko niezaszyfrowane .ipa", "Install into iOS (experimental), decrypted .ipa only")
            )
        }

        if (ipaList.isEmpty()) {
            item {
                EmptyPackageCard(
                    title = stringResource(R.string.images_empty_ipa),
                    tip = stringResource(R.string.images_empty_ipa_tip),
                    icon = Icons.Rounded.Apps
                )
            }
        } else {
            items(ipaList, key = { it.id }) { image ->
                ImportedPackageCard(
                    image = image,
                    isExtracting = false,
                    onExtractRootfs = {},
                    onVerify = { onPrepareImage(image) },
                    onDelete = { onDeleteImage(image) }
                )
            }
        }

        // Exact libfwprep.so-compatible official Apple CDN targets (prevents "wrong IPSW size")
        item {
            SectionHeader(
                title = tr(
                    "Kompatybilne z libfwprep.so (tiann/iDroid beta 648bf35)",
                    "Compatible with libfwprep.so (tiann/iDroid beta 648bf35)"
                ),
                subtitle = tr(
                    "Tylko te dokładne obrazy Apple mają poprawny rozmiar i klucze dla wbudowanego fwprep",
                    "Only these exact Apple builds match the size and keys compiled into bundled fwprep"
                )
            )
        }
        items(FwprepRunner.SUPPORTED_TARGETS, key = { "fwprep_${it.model}_${it.buildId}" }) { target ->
            val fw = target.toRemoteFirmware()
            val isDownloadingThis = downloadProgress?.firmwareId == "${fw.deviceIdentifier}_${fw.buildId}"
            val isPrimary = target.model == "iPhone14,7"
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isPrimary) EmeraldOk.copy(alpha = 0.65f) else EmeraldOk.copy(alpha = 0.28f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${target.displayName} · ${target.systemName} ${target.version} (${target.buildId})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${target.model} · ${formatBytes(target.ipswSizeBytes)} (${target.ipswSizeBytes} B)",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (isPrimary) tr("DOMYŚLNY OK", "DEFAULT OK") else tr("ZGODNY", "MATCH"),
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldOk,
                            icon = Icons.Rounded.CheckCircle
                        )
                    }
                    Button(
                        onClick = { onDownloadRemoteIpsw(fw) },
                        enabled = downloadProgress == null && !isDownloadingThis &&
                            FwprepRunner.isCompatibleFirmware(fw.deviceIdentifier, fw.buildId, fw.fileSizeBytes),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("download_fwprep_${target.model}")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isDownloadingThis) tr("Pobieranie…", "Downloading…")
                            else if (target.isOtaAea) tr("Pobierz zgodny OTA (.aea)", "Download matching OTA (.aea)")
                            else tr("Pobierz zgodny IPSW", "Download matching IPSW")
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    uiState.inspectionReport?.let { report ->
        IpswInspectionDialog(
            report = report,
            onDismiss = onDismissInspection
        )
    }
  }
}

@Composable
private fun IpswInspectionDialog(
    report: IpswInspectionReport,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Inspekcja IPSW", "IPSW Inspection"), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(report.fileName, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(report.summary, style = MaterialTheme.typography.bodySmall)
                if (report.dmgEntries.isNotEmpty()) {
                    Text(tr("Obrazy DMG / RootFS:", "DMG / RootFS images:"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    report.dmgEntries.take(4).forEach {
                        Text("• $it", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (report.kernelCaches.isNotEmpty()) {
                    Text("Kernelcache:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    report.kernelCaches.take(3).forEach {
                        Text("• $it", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (report.hasAeaEncryptedDmg) {
                    Text(
                        tr(
                            "Ten obraz używa szyfrowania AEA (.dmg.aea). Do jego rozpakowania i przygotowania dyld shared cache wymagany jest natywny moduł libfwprep.so (Go + LZFSE).",
                            "This image uses AEA encryption (.dmg.aea). Native libfwprep.so (Go + LZFSE) is required to extract it and prepare the dyld shared cache."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = KirinAmber
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun EmptyPackageCard(
    title: String,
    tip: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ImportedPackageCard(
    image: FirmwareImageEntity,
    isExtracting: Boolean,
    onExtractRootfs: () -> Unit,
    onVerify: () -> Unit,
    onDelete: () -> Unit
) {
    val isVerified = image.prepStatus.contains("Gotowy rootfs", ignoreCase = true) ||
        image.prepStatus.contains("Zbadano", ignoreCase = true) ||
        image.prepStatus.contains("Zweryfikowany", ignoreCase = true)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isVerified) EmeraldOk.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = image.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${image.bundleOrIosVersion} · ${formatBytes(image.sizeBytes)}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_image_${image.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            StatusPill(
                label = image.prepStatus,
                containerColor = if (isVerified) EmeraldContainer else KirinAmberContainer,
                contentColor = if (isVerified) EmeraldOk else KirinAmber,
                icon = if (isVerified) Icons.Rounded.CheckCircle else Icons.Rounded.Info
            )

            Text(
                text = "${tr("Suma", "Checksum")}: ${image.sha256.take(28)}…",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = image.detailSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (image.kind == FirmwareKind.IPSW.name) {
                val matchedTarget = FwprepRunner.matchTargetBySize(image.sizeBytes)
                if (matchedTarget != null) {
                    StatusPill(
                        label = tr(
                            "Rozmiar OK: ${matchedTarget.model} (${matchedTarget.buildId})",
                            "Size OK: ${matchedTarget.model} (${matchedTarget.buildId})"
                        ),
                        containerColor = EmeraldContainer,
                        contentColor = EmeraldOk,
                        icon = Icons.Rounded.CheckCircle
                    )
                } else {
                    Text(
                        text = tr(
                            "Rozmiar ${image.sizeBytes} B nie pasuje do libfwprep.so (wymagane np. iPhone14,7 · 27.2.1 / 24B156 · 11 435 790 353 B). Pobierz zgodny obraz poniżej.",
                            "Size ${image.sizeBytes} B does not match libfwprep.so (requires e.g. iPhone14,7 · 27.2.1 / 24B156 · 11,435,790,353 B). Download a matching build below."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseError
                    )
                }
                Button(
                    onClick = onExtractRootfs,
                    enabled = !isExtracting,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("extract_rootfs_${image.id}")
                ) {
                    Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isExtracting) tr("Wypakowywanie w toku…", "Extraction in progress…")
                        else tr("Wypakuj i przygotuj rootfs (fwprep)", "Extract & prepare rootfs (fwprep)"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onVerify,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("inspect_image_${image.id}")
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (image.kind == FirmwareKind.IPSW.name) tr("Zbadaj ZIP / BuildManifest", "Inspect ZIP / BuildManifest")
                    else tr("Zainstaluj w iOS", "Install into iOS")
                )
            }
        }
    }
}
