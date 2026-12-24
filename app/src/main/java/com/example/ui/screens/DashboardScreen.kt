package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BootTarget
import com.example.data.ExecutionMode
import com.example.data.GpuBackend
import com.example.data.HostHardwareInspector
import com.example.data.LocalAppLanguage
import com.example.data.NavTab
import com.example.data.PerformancePreset
import com.example.data.detectActivePerformancePreset
import com.example.data.localizedShort
import com.example.data.recommendedPerformancePreset
import com.example.data.specSummary
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.KernelConsoleCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SjivoLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryMetricCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.KirinAmberContainer

@Composable
fun DashboardScreen(
    uiState: SjivoUiState,
    onAttemptRealBoot: () -> Unit,
    onLaunchPreview: () -> Unit,
    onScanHardware: () -> Unit,
    onNavigate: (NavTab) -> Unit,
    onSelectExecutionMode: (ExecutionMode) -> Unit,
    onClearLogs: () -> Unit,
    onReplayBoot: () -> Unit = {},
    onExportDiagnostics: () -> Unit = {},
    onApplyPerformancePreset: (PerformancePreset) -> Unit = {},
    onSelectBootTarget: (BootTarget) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isPl = LocalAppLanguage.current == "pl"
    val telemetry = uiState.telemetry
    val profile = uiState.activeProfile
    val mode = runCatching { ExecutionMode.valueOf(profile?.executionMode ?: ExecutionMode.NATIVE_SECCOMP.name) }
        .getOrDefault(ExecutionMode.NATIVE_SECCOMP)
    val gpu = runCatching { GpuBackend.valueOf(profile?.gpuBackend ?: GpuBackend.MALI_VULKAN_DIRECT.name) }
        .getOrDefault(GpuBackend.MALI_VULKAN_DIRECT)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SjivoLogoBadge(size = 42.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onScanHardware,
                    enabled = !uiState.isScanningHardware,
                    modifier = Modifier.testTag("scan_hardware_button")
                ) {
                    if (uiState.isScanningHardware) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_scan_hardware),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Hero Card with generated ARM64 Silicon art
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_hero_card"),
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF0A101D),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_sjivo),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color(0xF0070B14),
                                    0.62f to Color(0xCC070B14),
                                    1.0f to Color(0x4D070B14)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = if (uiState.runtimeReport?.canBootRealIos == true) tr("GOTOWY", "READY") else tr("NIEGOTOWY", "NOT READY"),
                                containerColor = EmeraldContainer.copy(alpha = 0.9f),
                                contentColor = EmeraldOk,
                                icon = Icons.Rounded.Verified
                            )
                            
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = stringResource(R.string.dashboard_hero_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.dashboard_hero_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCBD5E1),
                            maxLines = 2
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onAttemptRealBoot,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("launch_real_ios_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tr("Uruchom iOS", "Boot iOS"),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            
                        }
                    }
                }
            }
        }

        // Boot checklist
        item {
            val rt = uiState.runtimeReport
            val steps = listOf(
                tr("Biblioteki silnika", "Engine libraries") to (rt?.allBinariesPresent == true),
                tr("Plik IPSW dodany", "IPSW file added") to uiState.images.any { it.kind == "IPSW" },
                tr("System iOS wypakowany", "iOS system extracted") to (rt?.hasPreparedRootfs == true)
            )
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("boot_checklist"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        tr("Do uruchomienia: ${steps.count { it.second }}/3", "Ready to boot: ${steps.count { it.second }}/3"),
                        style = MaterialTheme.typography.titleSmall
                    )
                    steps.forEach { (name, done) ->
                        Text((if (done) "✓ " else "○ ") + name, style = MaterialTheme.typography.bodyMedium)
                    }
                    val vulkan13 = androidx.compose.ui.platform.LocalContext.current.packageManager
                        .hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x00403000)
                    Text(
                        if (vulkan13) tr("GPU: systemowy Vulkan 1.3 lub nowszy", "GPU: system Vulkan 1.3 or newer")
                        else tr("GPU: systemowy Vulkan starszy niż 1.3 – potrzebny PanVK/Turnip albo CPU",
                                "GPU: system Vulkan older than 1.3 - needs PanVK/Turnip or CPU"),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (steps.any { !it.second }) {
                        androidx.compose.material3.TextButton(onClick = { onNavigate(NavTab.IMAGES) }) {
                            Text(tr("Przejdź do plików", "Go to files"))
                        }
                    }
                }
            }
        }

        // Real Multi-OS Boot Selection (gated by IPSW whitelist + host RAM)
        item {
            val ctx = LocalContext.current
            val am = ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val mem = android.app.ActivityManager.MemoryInfo(); am.getMemoryInfo(mem)
            val hostRamMb = (mem.totalMem / (1024L * 1024L)).toInt()
            val activeImage = uiState.images.firstOrNull { it.kind == com.example.data.FirmwareKind.IPSW.name && it.prepStatus == "READY" }
                ?: uiState.images.firstOrNull { it.kind == com.example.data.FirmwareKind.IPSW.name }
            val selected = BootTarget.fromId(uiState.settings.bootTargetId)

            SectionHeader(
                title = tr("Wybór systemu do bootowania", "Boot target selection"),
                subtitle = tr("Dostępne cele są blokowane, jeśli IPSW lub RAM nie pasują", "Targets are blocked when IPSW or RAM does not match")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BootTarget.entries.forEach { target ->
                    val imageOk = target.matchesImage(activeImage)
                    val ramOk = target.isSupportedByHost(hostRamMb)
                    val enabled = imageOk && ramOk
                    val isSelected = target == selected
                    val col = if (isSelected) EmeraldOk else if (enabled) MaterialTheme.colorScheme.primary else KirinAmber
                    Surface(
                        modifier = Modifier
                            .width(150.dp)

                            .clickable(enabled = enabled) { onSelectBootTarget(target) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, col.copy(alpha = if (isSelected) 0.9f else 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(target.shortName, style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, color = col)
                            Text(target.appleModel, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (!ramOk) tr("Za mało RAM", "Low RAM")
                                else if (!imageOk) tr("Zablokowany IPSW", "IPSW locked")
                                else if (isSelected) tr("WYBRANY", "SELECTED")
                                else tr("Dostępny", "Available"),
                                style = MaterialTheme.typography.labelSmall, color = col
                            )
                        }
                    }
                }
            }
        }

        // Quick Tools Strip (Diagnostics Export, IPSW)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickToolChip(
                    label = tr("Raport", "Report"),
                    icon = Icons.Rounded.Share,
                    onClick = onExportDiagnostics,
                    testTag = "quick_export_report_button",
                    modifier = Modifier.weight(1f)
                )
                QuickToolChip(
                    label = tr("Obrazy", "Images"),
                    icon = Icons.Rounded.SystemUpdateAlt,
                    onClick = { onNavigate(NavTab.IMAGES) },
                    testTag = "quick_open_images_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Real Native Runtime Readiness Card (libikernel.so / libfwprep.so / libreims_vgpu.so / rootfs)
        item {
            val rt = uiState.runtimeReport
            if (rt != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAttemptRealBoot() }
                        .testTag("native_runtime_status_card"),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (rt.canBootRealIos) EmeraldOk.copy(alpha = 0.5f) else KirinAmber.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Silnik natywny iOS (${rt.engineVersion})", "Native iOS engine (${rt.engineVersion})"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                label = when {
                                    rt.canBootRealIos -> tr("GOTOWY", "READY")
                                    rt.allBinariesPresent -> tr("BRAK ROOTFS", "NO ROOTFS")
                                    else -> tr("BRAK BINARIÓW", "NO BINARIES")
                                },
                                containerColor = if (rt.canBootRealIos) EmeraldContainer else KirinAmberContainer,
                                contentColor = if (rt.canBootRealIos) EmeraldOk else KirinAmber
                            )
                        }
                        rt.components.forEach { comp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = comp.fileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (comp.present) tr("OBECNY", "PRESENT") else tr("BRAK", "MISSING"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (comp.present) EmeraldOk else KirinAmber
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "assets/gpu/reims-graphics.bundle",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (rt.hasGuestAssets) tr("OBECNY", "PRESENT") else tr("BRAK", "MISSING"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rt.hasGuestAssets) EmeraldOk else KirinAmber
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "rootfs (/sbin/launchd)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (rt.hasPreparedRootfs) tr("OBECNY", "PRESENT") else tr("BRAK", "MISSING"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rt.hasPreparedRootfs) EmeraldOk else KirinAmber
                            )
                        }
                        Text(
                            text = if (rt.allBinariesPresent && !rt.hasPreparedRootfs) {
                                tr(
                                    "Binaria ARM64 i zasoby gościa (tiann/iDroid ${rt.engineVersion}, GPL-3.0) są spakowane. Kliknij, aby zobaczyć jak przygotować rootfs z obrazu Apple IPSW.",
                                    "ARM64 binaries and guest assets (tiann/iDroid ${rt.engineVersion}, GPL-3.0) are bundled. Tap to see how to prepare rootfs from an Apple IPSW."
                                )
                            } else {
                                tr(
                                    "Kliknij, aby zobaczyć szczegóły wymagań dla prawdziwego środowiska ARM64.",
                                    "Tap to view requirements for the native ARM64 runtime."
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(4.dp)) }

        item { Spacer(Modifier.height(4.dp)) }

        // Real Host Telemetry Grid
        item {
            AnimatedVisibility(
                visible = telemetry != null,
                enter = fadeIn() + slideInVertically { it / 6 }
            ) {
                if (telemetry != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.dashboard_host_telemetry),
                            subtitle = "${telemetry.manufacturer} ${telemetry.model} · Android ${telemetry.androidVersion}"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryMetricCard(
                                label = "SoC / ABI",
                                value = telemetry.primaryAbi,
                                sublabel = "${telemetry.cpuCores} ${tr("rdzeni", "cores")} · ${telemetry.socLabel}",
                                icon = Icons.Rounded.DeveloperBoard,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMetricCard(
                                label = tr("Pamięć RAM", "Memory (RAM)"),
                                value = "${telemetry.availableRamMb} MB",
                                sublabel = tr("z ${telemetry.totalRamMb} MB łącznie", "of ${telemetry.totalRamMb} MB total"),
                                icon = Icons.Rounded.Memory,
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryMetricCard(
                                label = tr("Grafika GPU", "Graphics GPU"),
                                value = if (telemetry.vulkanSupported) telemetry.vulkanVersionLabel else "CPU",
                                sublabel = gpu.shortLabel,
                                icon = Icons.Rounded.Speed,
                                accent = if (telemetry.vulkanSupported) EmeraldOk else KirinAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMetricCard(
                                label = tr("Ekran & Temp", "Display & Temp"),
                                value = "${telemetry.maxRefreshRateHz} Hz",
                                sublabel = "${"%.1f".format(telemetry.batteryTempC)}°C · ${telemetry.batteryPercent}%",
                                icon = Icons.Rounded.Thermostat,
                                accent = KirinAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryMetricCard(
                                label = tr("Wolne miejsce", "Free storage"),
                                value = "%.1f GB".format(telemetry.freeStorageGb),
                                sublabel = tr("z %.0f GB", "of %.0f GB").format(telemetry.totalStorageGb),
                                icon = Icons.Rounded.Storage,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMetricCard(
                                label = tr("Obrazy IPSW/IPA", "IPSW/IPA images"),
                                value = "${uiState.images.size} ${tr("pliki", "files")}",
                                sublabel = tr("Dodane do aplikacji", "Added to the app"),
                                icon = Icons.Rounded.SystemUpdateAlt,
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigate(NavTab.IMAGES) }
                            )
                        }
                    }
                }
            }
        }

        // Recent Kernel Log Console
        item {
            SectionHeader(
                title = stringResource(R.string.dashboard_recent_logs),
                subtitle = tr("Ostatnie zdarzenia i import plików", "Recent events and file imports")
            )
            Spacer(Modifier.height(8.dp))
            KernelConsoleCard(
                logs = uiState.logs,
                maxLines = 12,
                onClear = onClearLogs,
                showFilters = true
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
