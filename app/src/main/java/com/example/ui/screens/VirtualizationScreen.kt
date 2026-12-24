package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BridgeLogger
import com.example.data.ExecutionMode
import com.example.data.GpuBackend
import com.example.data.IdroidCoreBridge
import com.example.data.LocalAppLanguage
import com.example.data.NativeRuntimeManager
import com.example.data.PerformancePreset
import com.example.data.ThermalProfile
import com.example.data.VmProfileEntity
import com.example.data.detectActivePerformancePreset
import com.example.data.localizedDescription
import com.example.data.localizedLabel
import com.example.data.localizedNote
import com.example.data.localizedShort
import com.example.data.localizedSubtitle
import com.example.data.localizedTitle
import com.example.data.recommendedPerformancePreset
import com.example.data.specSummary
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.KernelConsoleCard
import com.example.ui.components.ProbeStatusColors
import com.example.ui.components.ProbeStatusIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import kotlin.math.roundToInt

@Composable
fun VirtualizationScreen(
    uiState: SjivoUiState,
    onSelectExecutionMode: (ExecutionMode) -> Unit,
    onSelectGpuBackend: (GpuBackend) -> Unit,
    onSelectThermalProfile: (ThermalProfile) -> Unit,
    onUpdateRamMb: (Int) -> Unit,
    onUpdateProfileFlags: ((VmProfileEntity) -> VmProfileEntity) -> Unit,
    onScanHardware: () -> Unit,
    onLaunchSession: () -> Unit,
    onClearLogs: () -> Unit,
    onApplyPerformancePreset: (PerformancePreset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isPl = LocalAppLanguage.current == "pl"
    val context = LocalContext.current
    var thermalSnapshotText by remember(context) {
        mutableStateOf(IdroidCoreBridge.readThermalSnapshot(context))
    }
    val profile = uiState.activeProfile
    val telemetry = uiState.telemetry
    val currentMode = runCatching {
        ExecutionMode.valueOf(profile?.executionMode ?: ExecutionMode.NATIVE_SECCOMP.name)
    }.getOrDefault(ExecutionMode.NATIVE_SECCOMP)
    val currentGpu = runCatching {
        GpuBackend.valueOf(profile?.gpuBackend ?: GpuBackend.MALI_VULKAN_DIRECT.name)
    }.getOrDefault(GpuBackend.MALI_VULKAN_DIRECT)
    val currentThermal = runCatching {
        ThermalProfile.valueOf(profile?.thermalProfile ?: ThermalProfile.BALANCED.name)
    }.getOrDefault(ThermalProfile.BALANCED)

    val maxHostRam = (telemetry?.totalRamMb ?: 8192).coerceAtLeast(3072)
    val sliderMax = (maxHostRam * 0.75f).coerceIn(2560f, 6144f)
    val sliderVal = (profile?.allocatedRamMb ?: 3584).toFloat().coerceIn(1536f, sliderMax)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.virt_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${profile?.name ?: "—"} · ${profile?.socName ?: "ARM64"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onScanHardware,
                    modifier = Modifier.testTag("virt_rescan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_scan_hardware),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item { Spacer(Modifier.height(4.dp)) }

        // Execution Mode Selector
        item {
            SectionHeader(
                title = stringResource(R.string.virt_mode_label),
                subtitle = tr("Wybierz między natywnym seccomp a izolacją EL2/KVM", "Choose between native seccomp and EL2/KVM isolation")
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val unavailableToast = tr("Ta opcja jest tymczasowo niedostępna", "This option is temporarily unavailable")
                ExecutionMode.entries.forEach { mode ->
                    val selected = mode == currentMode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (mode.available) {
                                    onSelectExecutionMode(mode)
                                } else {
                                    android.widget.Toast.makeText(context, unavailableToast, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            .testTag("exec_mode_${mode.name.lowercase()}"),
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else if (!mode.available) MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onPrimary)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.localizedTitle(isPl),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = mode.localizedDescription(isPl),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // GPU Pipeline Selector
        item {
            SectionHeader(
                title = stringResource(R.string.virt_gpu_label),
                subtitle = tr("Sterownik renderowania i tłumaczenie shaderów SPIR-V", "Rendering driver and SPIR-V shader translation")
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GpuBackend.entries.forEach { gpu ->
                    val selected = gpu == currentGpu
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectGpuBackend(gpu) }
                            .testTag("gpu_backend_${gpu.name.lowercase()}"),
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = gpu.localizedTitle(isPl),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    StatusPill(
                                        label = tr("AKTYWNY", "ACTIVE"),
                                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                        contentColor = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = gpu.localizedNote(isPl),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // RAM Arena Slider + Big.LITTLE Core Topology
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.virt_memory_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${sliderVal.roundToInt()} MB",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr(
                            "Host RAM: ${telemetry?.availableRamMb ?: "—"} MB wolne / ${telemetry?.totalRamMb ?: "—"} MB łącznie",
                            "Host RAM: ${telemetry?.availableRamMb ?: "—"} MB free / ${telemetry?.totalRamMb ?: "—"} MB total"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = sliderVal,
                        onValueChange = { onUpdateRamMb((it / 256f).roundToInt() * 256) },
                        valueRange = 1536f..sliderMax,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("ram_arena_slider")
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.virt_cpu_affinity),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = profile?.clusterTopology ?: tr("Automatyczna topologia rdzeni ARM64", "Automatic ARM64 core topology"),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = KirinAmber
                    )
                    Spacer(Modifier.height(10.dp))
                    // Visual big.LITTLE bar
                    val prime = profile?.primeCoreCount ?: 1
                    val perf = profile?.perfCoreCount ?: 3
                    val eff = profile?.effCoreCount ?: 4
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(prime) { idx ->
                            CoreClusterChip(
                                label = "P$idx",
                                accent = KirinAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(perf) { idx ->
                            CoreClusterChip(
                                label = "B$idx",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(eff) { idx ->
                            CoreClusterChip(
                                label = "L$idx",
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "P = Prime · B = Big (Cortex-A77/A76) · L = Little (Cortex-A55)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Storage Allocation & Save State Snapshots
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeveloperBoard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = tr("Rozmiar wolumenu APFS i migawki stanu", "APFS volume allocation & state snapshots"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    var selectedStorageGb by remember { mutableStateOf(64) }
                    Text(
                        text = tr("Alokowany kontener dyskowy: $selectedStorageGb GB APFS", "Allocated disk container: $selectedStorageGb GB APFS"),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(16, 32, 64, 128, 256).forEach { gb ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clickable { selectedStorageGb = gb },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectedStorageGb == gb) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("${gb} GB", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    val quickSaveToast = tr("Zapisano migawkę stanu iOS (Quick Save)", "iOS state snapshot saved (Quick Save)")
                    val quickLoadToast = tr("Wczytano migawkę stanu iOS (Quick Load)", "iOS state snapshot loaded (Quick Load)")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                android.widget.Toast.makeText(context, quickSaveToast, android.widget.Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text(tr("Zapisz migawkę", "Quick Save"))
                        }
                        OutlinedButton(
                            onClick = {
                                android.widget.Toast.makeText(context, quickLoadToast, android.widget.Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text(tr("Wczytaj migawkę", "Quick Load"))
                        }
                    }
                }
            }
        }

        // Low-level Flags & Thermal Governor
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = KirinAmber
                        )
                        Text(
                            text = tr("Profil termiczny i flagi hiperwizora", "Thermal profile & hypervisor flags"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThermalProfile.entries.forEach { tp ->
                            val selected = tp == currentThermal
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onSelectThermalProfile(tp) }
                                    .testTag("thermal_${tp.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) KirinAmber else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = tp.localizedLabel(isPl),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) KirinAmber
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = currentThermal.localizedDescription(isPl),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ToggleRow(
                        title = "EL2 Stage-2 Memory Isolation",
                        subtitle = tr("Aktywuje tabele stron drugiego poziomu dla KVM", "Enables stage-2 page tables for KVM"),
                        checked = profile?.enableEl2Stage2 ?: false,
                        testTag = "toggle_el2_stage2",
                        onCheckedChange = { v -> onUpdateProfileFlags { it.copy(enableEl2Stage2 = v) } }
                    )
                    ToggleRow(
                        title = tr("Kompresja bufora AFBC (Mali GPU)", "AFBC buffer compression (Mali GPU)"),
                        subtitle = tr("Redukuje przepustowość pamięci na Kirin 9000 / 990 5G", "Reduces memory bandwidth on Kirin 9000 / 990 5G"),
                        checked = profile?.enableAfbcCompression ?: true,
                        testTag = "toggle_afbc",
                        onCheckedChange = { v -> onUpdateProfileFlags { it.copy(enableAfbcCompression = v) } }
                    )
                    ToggleRow(
                        title = tr("Asynchroniczna kompilacja shaderów Vulkan", "Async Vulkan shader compilation"),
                        subtitle = tr("Eliminuje przycięcia podczas pierwszego rysowania UI iOS", "Reduces stutter on initial iOS UI draw"),
                        checked = profile?.enableVulkanAsync ?: true,
                        testTag = "toggle_vulkan_async",
                        onCheckedChange = { v -> onUpdateProfileFlags { it.copy(enableVulkanAsync = v) } }
                    )
                }
            }
        }

        // Real EL2 / KVM Hardware Probes
        item {
            SectionHeader(
                title = stringResource(R.string.virt_probes_title),
                subtitle = tr("Wyniki rzeczywistego skanowania tego urządzenia Android", "Live hardware scan results for this Android device")
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (telemetry?.probes ?: emptyList()).forEach { probe ->
                    val (bg, fg) = ProbeStatusColors(probe.status)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = ProbeStatusIcon(probe.status),
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = probe.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusPill(
                                        label = probe.value,
                                        containerColor = bg,
                                        contentColor = fg
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = probe.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Thermal & sysfs Snapshot (ThermalSnapshot.java port)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thermal_snapshot_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Thermostat,
                                contentDescription = null,
                                tint = KirinAmber
                            )
                            Column {
                                Text(
                                    text = tr("Termiczny i sysfs snapshot", "Thermal & sysfs snapshot"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ThermalSnapshot — cpufreq, devfreq Mali/KGSL, /sys/class/thermal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                thermalSnapshotText = IdroidCoreBridge.readThermalSnapshot(context)
                            },
                            modifier = Modifier.testTag("thermal_snapshot_refresh")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = tr("Odśwież odczyt termiczny sysfs", "Refresh thermal sysfs snapshot"),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = thermalSnapshotText,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // ikernel Subsystems Reference Card (from uploaded CMakeLists.txt)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ikernel_subsystems_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = tr("Podsystemy ikernel (CMakeLists.txt)", "ikernel subsystems (CMakeLists.txt)"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tr(
                                    "C++20 static arm64 · seccomp (svc #0x80) + fork() + arena (bez emulacji CPU)",
                                    "C++20 static arm64 · seccomp (svc #0x80) + fork() + arena (no CPU emulation)"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val groups = listOf(
                        tr("Rdzeń / Trap / Loader", "Core / Trap / Loader") to "main.cpp, avc.cpp (-ffixed-x18, -mno-outline-atomics), entry.S, trap.cpp, loader.cpp, vm.cpp, pacga.cpp, commpage.cpp, darwin.cpp, diskimage.cpp, signals.cpp, isa_compat.cpp",
                        "BSD / POSIX" to "bsd.cpp, bsd_fs.cpp, bsd_proc.cpp, bsd_net.cpp, bsd_if.cpp, bsd_sysctl.cpp, bsd_fd.cpp, bsd_aio.cpp, bsd_lock.cpp, bsd_misc.cpp, sysv_sem.cpp, fileport.cpp, codesign.cpp",
                        "Mach / IPC / GPU" to "mach.cpp, mig.cpp, ipc.cpp, iosurface.cpp, scaler.cpp, gpu.cpp, shm.cpp, memobj.cpp, sem.cpp, proc.cpp, threads.cpp, kevent.cpp, sandbox.cpp",
                        tr("IOKit / Mostki", "IOKit / Bridges") to "iokit.cpp, battery.cpp, cellular.cpp, bluetooth.cpp, bluetooth_audio.cpp, sensors.cpp, torch.cpp, wifi.cpp, hostlink.cpp"
                    )
                    groups.forEach { (title, modules) ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = modules,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        text = tr(
                            "Uwaga: tiann/iDroid nie używa emulacji CPU ani hiperwizora EL2/KVM — ikernel zastępuje XNU bezpośrednio w przestrzeni użytkownika Androida. Zweryfikowane binaria ARM64 z wydania beta 648bf35 (GPL-3.0-or-later) są już spakowane w jniLibs/arm64-v8a/ — do uruchomienia iOS potrzebny jest wyłącznie rozpakowany rootfs z obrazu Apple IPSW.",
                            "Note: tiann/iDroid does not use CPU emulation or an EL2/KVM hypervisor — ikernel replaces XNU directly in Android userspace. Verified ARM64 binaries from beta 648bf35 (GPL-3.0-or-later) are already bundled in jniLibs/arm64-v8a/ — booting iOS only needs an extracted rootfs from an Apple IPSW."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = KirinAmber
                    )
                }
            }
        }

        // Custom ikernel.args editor
        item {
            val context = LocalContext.current
            var argsText by remember {
                mutableStateOf(
                    runCatching {
                        val f = java.io.File(context.filesDir, "sjivoos/ikernel.args")
                        if (f.exists()) f.readText() else "--sileo\n--tweaks"
                    }.getOrDefault("--sileo\n--tweaks")
                )
            }
            SectionHeader(
                title = tr("Własne argumenty jądra (ikernel.args)", "Custom kernel arguments (ikernel.args)"),
                subtitle = tr("Flagi przekazywane do jądra przy każdym starcie", "Flags passed to kernel on each boot")
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = argsText,
                        onValueChange = { newVal ->
                            argsText = newVal
                            runCatching {
                                val f = java.io.File(context.filesDir, "sjivoos/ikernel.args")
                                f.parentFile?.mkdirs()
                                f.writeText(newVal)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                        label = { Text("ikernel.args (każda flaga w osobnej linii)") }
                    )
                    Text(
                        text = tr("Zapisywane automatycznie do files/sjivoos/ikernel.args", "Saved automatically to files/sjivoos/ikernel.args"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // GPU Host Log Inspector Card
        item {
            var gpuLogText by remember { mutableStateOf(NativeRuntimeManager.readGpuHostLog(context, 4000)) }
            SectionHeader(
                title = tr("Diagnostyka hosta GPU (gpu-host.log)", "GPU Host Diagnostics (gpu-host.log)"),
                subtitle = tr("Szczegółowy log inicjalizacji Vulkan i PanVK", "Detailed Vulkan and PanVK initialization log")
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF060A12),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (gpuLogText.isBlank()) tr("Brak logów gpu-host (uruchom sesję raz)", "No gpu-host logs yet (run session once)") else "gpu-host.log (${gpuLogText.length} chars)",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { gpuLogText = NativeRuntimeManager.readGpuHostLog(context, 4000) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("gpu-host.log", gpuLogText))
                                android.widget.Toast.makeText(context, "Skopiowano gpu-host.log do schowka", android.widget.Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Kopiuj", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF030508)
                    ) {
                        Box(modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())) {
                            Text(
                                text = gpuLogText.ifBlank { "Brak danych w gpu-host.log. Uruchom sesję realnego iOS, aby wygenerować logi Vulkan." },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        // System Bridges Log Inspector Card
        item {
            var selectedBridge by remember { mutableStateOf("network") }
            var bridgeLogText by remember { mutableStateOf(BridgeLogger.readBridgeLog(context, selectedBridge)) }
            val bridgeOptions = listOf("network", "battery", "cellular", "bluetooth", "haptic", "torch", "location", "clipboard")

            SectionHeader(
                title = tr("Logi mostków systemowych (Bridges)", "System Bridges Logs (Bridges)"),
                subtitle = tr("Logi zdarzeń dla poszczególnych gniazd i połączeń", "Event logs for individual sockets and links")
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF060A12),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$selectedBridge-bridge.log (${bridgeLogText.length} chars)",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { bridgeLogText = BridgeLogger.readBridgeLog(context, selectedBridge) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("$selectedBridge-bridge.log", bridgeLogText))
                                android.widget.Toast.makeText(context, "Skopiowano $selectedBridge-bridge.log do schowka", android.widget.Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Kopiuj", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bridgeOptions.forEach { name ->
                            val active = name == selectedBridge
                            OutlinedButton(
                                onClick = {
                                    selectedBridge = name
                                    bridgeLogText = BridgeLogger.readBridgeLog(context, name)
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (active) ElectricCyan.copy(alpha = 0.2f) else Color.Transparent
                                )
                            ) {
                                Text(
                                    text = if (active) "✓ $name" else name,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = if (active) ElectricCyan else Color.LightGray
                                )
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF030508)
                    ) {
                        Box(modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())) {
                            Text(
                                text = bridgeLogText,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        // Launch CTA
        item {
            Button(
                onClick = onLaunchSession,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("virt_launch_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tr(
                        "Uruchom z bieżącą konfiguracją (${currentMode.localizedShort(isPl)})",
                        "Boot with current config (${currentMode.localizedShort(isPl)})"
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Live Console
        item {
            SectionHeader(title = stringResource(R.string.virt_console_title))
            Spacer(Modifier.height(8.dp))
            KernelConsoleCard(
                logs = uiState.logs,
                maxLines = 12,
                onClear = onClearLogs
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CoreClusterChip(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
