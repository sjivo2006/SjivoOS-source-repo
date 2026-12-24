package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExecutionMode
import com.example.data.GpuBackend
import com.example.data.HostHardwareInspector
import com.example.data.PROFILE_FLAGSHIP_ANDROID
import com.example.data.PROFILE_LOW_END_ANDROID
import com.example.data.PerformancePreset
import com.example.data.RefreshRateMode
import com.example.data.VmProfileEntity
import com.example.data.recommendedPerformancePreset
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.KirinAmberContainer
import kotlin.math.roundToInt

@Composable
fun ProfilesScreen(
    uiState: SjivoUiState,
    onActivateProfile: (VmProfileEntity) -> Unit,
    onDeleteProfile: (VmProfileEntity) -> Unit,
    onCreateProfile: (
        name: String,
        deviceModel: String,
        socName: String,
        ramMb: Int,
        executionMode: ExecutionMode,
        gpuBackend: GpuBackend,
        refreshRate: RefreshRateMode,
        isKirin: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var huaweiTab by remember { mutableStateOf(true) }
    var detailProfile by remember { mutableStateOf<VmProfileEntity?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.profiles_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.profiles_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Kirin Compatibility Summary Matrix
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, KirinAmber.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = KirinAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tr("Macierz optymalizacji HiSilicon Kirin", "HiSilicon Kirin optimization matrix"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        MatrixRow("P50 Pro · Kirin 9000", "5nm · Mali-G78 MP24 · 120 Hz · AFBC")
                        MatrixRow("P40 Pro · Kirin 990 5G", tr("7nm+ · Mali-G76 MP16 · 90 Hz · 2× skala", "7nm+ · Mali-G76 MP16 · 90 Hz · 2× scale"))
                        MatrixRow("Flagship ARM64 (Perf)", "8–16 GB · 120 Hz · 3× · Async Vulkan")
                        MatrixRow("Low-End ARM64 (Lite)", tr("4–6 GB · 60 Hz · 2× · Eco seccomp", "4–6 GB · 60 Hz · 2× · Eco seccomp"))
                    }
                }
            }

            val recPreset = recommendedPerformancePreset(uiState.telemetry)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to tr("Inne", "Other"), true to "Huawei").forEach { (value, name) ->
                        androidx.compose.material3.FilterChip(
                            selected = huaweiTab == value,
                            onClick = { huaweiTab = value },
                            label = { Text(name) }
                        )
                    }
                }
            }

            items(
                uiState.profiles.filter { (it.id in setOf("kirin_9000_p50_pro", "kirin_990_p40_pro", "p50_pro_snapdragon_special", "e_waste_profile")) == huaweiTab },
                key = { it.id }
            ) { profile ->
                val isActive = uiState.activeProfile?.id == profile.id
                val isDetected = uiState.telemetry?.detectedKirinProfileId == profile.id ||
                    (uiState.telemetry?.detectedKirinProfileId == null && (
                        (recPreset == PerformancePreset.FLAGSHIP_PERFORMANCE && profile.id == PROFILE_FLAGSHIP_ANDROID) ||
                            (recPreset == PerformancePreset.LOW_END_LITE && profile.id == PROFILE_LOW_END_ANDROID)
                        ))
                ProfileCard(
                    profile = profile,
                    isActive = isActive,
                    isDetected = isDetected,
                    onApply = { onActivateProfile(profile) },
                    onDetails = { detailProfile = profile },
                    onDelete = if (!profile.isBuiltIn) ({ onDeleteProfile(profile) }) else null
                )
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("create_profile_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_create_profile))
        }
    }

    if (showCreateDialog) {
        CreateProfileDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, model, soc, ram, mode, gpu, hz, isKirin ->
                onCreateProfile(name, model, soc, ram, mode, gpu, hz, isKirin)
                showCreateDialog = false
            }
        )
    }

    detailProfile?.let { profile ->
        ProfileDetailDialog(
            profile = profile,
            onDismiss = { detailProfile = null },
            onApply = {
                onActivateProfile(profile)
                detailProfile = null
            }
        )
    }
}

@Composable
private fun MatrixRow(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ProfileCard(
    profile: VmProfileEntity,
    isActive: Boolean,
    isDetected: Boolean,
    onApply: () -> Unit,
    onDetails: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val isP50 = profile.id == HostHardwareInspector.PROFILE_P50_PRO
    val isP40 = profile.id == HostHardwareInspector.PROFILE_P40_PRO
    val isFlagshipPerf = profile.id == PROFILE_FLAGSHIP_ANDROID
    val isLowEndLite = profile.id == PROFILE_LOW_END_ANDROID
    val hasBanner = isP50 || isP40
    val bannerRes = if (isP50) R.drawable.img_kirin_p50 else R.drawable.img_kirin_p40
    val accentColor = when {
        isP50 -> MaterialTheme.colorScheme.primary
        isP40 -> KirinAmber
        isFlagshipPerf -> MaterialTheme.colorScheme.primary
        isLowEndLite -> EmeraldOk
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onDetails() }
            .testTag("profile_card_${profile.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (isActive) 1.6.dp else 1.dp,
            if (isActive) accentColor else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column {
            if (hasBanner) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                ) {
                    Image(
                        painter = painterResource(id = bannerRes),
                        contentDescription = stringResource(
                            if (isP50) R.string.cd_kirin_p50 else R.string.cd_kirin_p40
                        ),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    1.0f to Color(0xEC0C1322)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = stringResource(R.string.profiles_badge_kirin),
                            containerColor = KirinAmberContainer.copy(alpha = 0.92f),
                            contentColor = KirinAmber,
                            icon = Icons.Rounded.Bolt
                        )
                        if (isDetected) {
                            StatusPill(
                                label = stringResource(R.string.profiles_badge_detected),
                                containerColor = EmeraldContainer.copy(alpha = 0.92f),
                                contentColor = EmeraldOk,
                                icon = Icons.Rounded.Verified
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "${profile.socName} · ${profile.processNode} · ${profile.gpuName}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isP50) Color(0xFF7DD3FC) else Color(0xFFFCD34D)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasBanner) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    isFlagshipPerf -> Icons.Rounded.Speed
                                    isLowEndLite -> Icons.Rounded.BatterySaver
                                    else -> Icons.Rounded.PhoneAndroid
                                },
                                contentDescription = null,
                                tint = accentColor
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isFlagshipPerf) {
                                        StatusPill(
                                            label = "PERF",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    } else if (isLowEndLite) {
                                        StatusPill(
                                            label = "LITE",
                                            containerColor = EmeraldContainer,
                                            contentColor = EmeraldOk
                                        )
                                    }
                                    if (isDetected) {
                                        StatusPill(
                                            label = tr("ZALECANY", "BEST"),
                                            containerColor = EmeraldContainer,
                                            contentColor = EmeraldOk
                                        )
                                    }
                                }
                                Text(
                                    text = "${profile.socName} · ${profile.gpuName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accentColor
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_profile_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Text(
                    text = profile.clusterTopology,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpecChip(label = "RAM ${profile.allocatedRamMb} MB", modifier = Modifier.weight(1f))
                    SpecChip(label = "AFBC: ${if (profile.enableAfbcCompression) tr("TAK", "ON") else tr("NIE", "OFF")}", modifier = Modifier.weight(1f))
                    SpecChip(label = "EL2: ${if (profile.enableEl2Stage2) tr("TAK", "ON") else "OFF"}", modifier = Modifier.weight(1f))
                }

                Text(
                    text = "${tr("Kody modeli", "Model codes")}: ${profile.modelCodes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDetails,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(tr("Szczegóły", "Details"))
                    }
                    Button(
                        onClick = onApply,
                        enabled = !isActive,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("apply_profile_${profile.id}")
                    ) {
                        if (isActive) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.profiles_badge_active))
                        } else {
                            Text(stringResource(R.string.action_apply_profile))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecChip(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileDetailDialog(
    profile: VmProfileEntity,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(profile.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${profile.socName} · ${profile.processNode}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${tr("Modele", "Models")}: ${profile.deviceModel}", style = MaterialTheme.typography.bodySmall)
                Text("${tr("Architektura", "Architecture")}: ${profile.architectureNote}", style = MaterialTheme.typography.bodySmall)
                Text("GPU: ${profile.gpuName}", style = MaterialTheme.typography.bodySmall)
                Text("NPU: ${profile.npuName}", style = MaterialTheme.typography.bodySmall)
                Text("${tr("Rdzenie", "Cores")}: ${profile.clusterTopology}", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profile.driverNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onApply) { Text(stringResource(R.string.action_apply_profile)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun CreateProfileDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, ExecutionMode, GpuBackend, RefreshRateMode, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("Huawei P50 Pro / Custom") }
    var soc by remember { mutableStateOf("HiSilicon Kirin 9000") }
    var ramMb by remember { mutableFloatStateOf(4096f) }
    var isKirin by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_create_profile)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Nazwa profilu", "Profile name")) },
                    placeholder = { Text(tr("np. P50 Pro Performance 120Hz", "e.g. P50 Pro Performance 120Hz")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text(tr("Model urządzenia", "Device model")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = soc,
                    onValueChange = { soc = it },
                    label = { Text(tr("Układ SoC", "SoC chipset")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Arena RAM", "RAM arena"), style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${ramMb.roundToInt()} MB",
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = ramMb,
                    onValueChange = { ramMb = (it / 256f).roundToInt() * 256f },
                    valueRange = 2048f..6144f
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isKirin, onCheckedChange = { isKirin = it })
                    Text(tr("Optymalizacja Kirin / Mali AFBC", "Kirin / Mali AFBC tuning"), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        model,
                        soc,
                        ramMb.roundToInt(),
                        if (isKirin) ExecutionMode.NATIVE_SECCOMP else ExecutionMode.NATIVE_SECCOMP,
                        if (isKirin) GpuBackend.MALI_VULKAN_DIRECT else GpuBackend.METAL_TO_VULKAN,
                        if (isKirin) RefreshRateMode.HZ_120 else RefreshRateMode.AUTO,
                        isKirin
                    )
                },
                modifier = Modifier.testTag("save_profile_dialog_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
