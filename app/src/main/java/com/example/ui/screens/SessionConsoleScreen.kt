package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BootStyle
import com.example.data.SessionPhase
import com.example.data.SjivoUiPrefs
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.KernelConsoleCard
import com.example.ui.components.ProbeStatusColors
import com.example.ui.components.ProbeStatusIcon
import com.example.ui.components.SjivoLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.SapphireBlue
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MiniApp {
    NONE, TERMINAL, MONITOR, SETTINGS, FILES
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun SessionConsoleScreen(
    uiState: SjivoUiState,
    onExitSession: () -> Unit,
    onScreenshot: () -> Unit,
    bootStyle: BootStyle = BootStyle.GLOW,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showControlCenter by remember { mutableStateOf(false) }
    var activeMiniApp by remember { mutableStateOf(MiniApp.NONE) }
    var showHud by remember(context) { mutableStateOf(SjivoUiPrefs.isHudDefault(context)) }
    var verboseBoot by remember(bootStyle) { mutableStateOf(bootStyle == BootStyle.VERBOSE) }
    var brightness by remember { mutableFloatStateOf(0.85f) }
    var uptimeSeconds by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(uiState.sessionPhase) {
        if (uiState.sessionPhase == SessionPhase.RUNNING) {
            uptimeSeconds = 0L
            while (true) {
                delay(1000L)
                uptimeSeconds += 1L
                nowMs = System.currentTimeMillis()
            }
        }
    }

    val clockText = remember(nowMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
    }
    val uptimeText = remember(uptimeSeconds) {
        val m = uptimeSeconds / 60L
        val s = uptimeSeconds % 60L
        "%02d:%02d".format(m, s)
    }

    BackHandler {
        when {
            showControlCenter -> showControlCenter = false
            activeMiniApp != MiniApp.NONE -> activeMiniApp = MiniApp.NONE
            else -> onExitSession()
        }
    }

    val profile = uiState.activeProfile
    val telemetry = uiState.telemetry

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060911))
    ) {
        if (uiState.sessionPhase == SessionPhase.BOOTING) {
            BootSequenceView(
                uiState = uiState,
                verbose = verboseBoot,
                onAbort = onExitSession
            )
        } else {
            // Interactive sjivoOS SpringBoard Environment Preview
            Image(
                painter = painterResource(id = R.drawable.img_springboard_bg),
                contentDescription = stringResource(R.string.cd_springboard_bg),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x45050811))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top iOS-style Status Bar + Honest Preview & Kirin HUD Banner
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = clockText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        // Dynamic Island-inspired sjivoOS live status pill
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showControlCenter = !showControlCenter }
                                .testTag("session_dynamic_pill"),
                            color = Color(0xE8000000),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldOk)
                                )
                                Text(
                                    text = "SjivoOS · ${telemetry?.maxRefreshRateHz ?: 60}Hz",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.SignalCellular4Bar, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Icon(Icons.Rounded.BatteryChargingFull, null, tint = EmeraldOk, modifier = Modifier.size(17.dp))
                            Text(
                                text = "${telemetry?.batteryPercent ?: 100}%",
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Honest Preview Mode Banner + Quick Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val isRealRunning = uiState.runtimeReport?.canBootRealIos == true
                        StatusPill(
                            label = if (isRealRunning) {
                                tr("libikernel.so aktywny · wyjście w Terminalu", "libikernel.so active · output in Terminal")
                            } else {
                                stringResource(R.string.session_preview_badge)
                            },
                            containerColor = Color(0xB8090D16),
                            contentColor = if (isRealRunning) EmeraldOk else KirinAmber,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onScreenshot,
                                modifier = Modifier.testTag("session_screenshot_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = stringResource(R.string.action_screenshot), tint = Color.White)
                            }
                            IconButton(
                                onClick = { showControlCenter = true },
                                modifier = Modifier.testTag("session_control_center_button")
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.action_control_center), tint = Color.White)
                            }
                            IconButton(
                                onClick = onExitSession,
                                modifier = Modifier.testTag("session_exit_button")
                            ) {
                                Icon(Icons.Rounded.ExitToApp, contentDescription = stringResource(R.string.session_hud_exit), tint = Color.White)
                            }
                        }
                    }

                    // Toggleable Live Performance HUD Pill
                    AnimatedVisibility(visible = showHud) {
                        val rt = remember(uptimeSeconds) {
                            val jrt = Runtime.getRuntime()
                            val usedMb = (jrt.totalMemory() - jrt.freeMemory()) / (1024 * 1024)
                            usedMb
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("session_perf_hud"),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xBD060A14),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "UP $uptimeText · JVM ${rt} MB",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "${telemetry?.maxRefreshRateHz ?: 60}Hz · ${"%.1f".format(telemetry?.batteryTempC ?: 30f)}°C · ${telemetry?.availableRamMb ?: 0} MB free",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }

                // SpringBoard Widgets & App Grid
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Glass Kirin Telemetry Widget
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x660A1020),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.name ?: "SjivoOS ARM64",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "${profile?.socName ?: "ARM64"} · ${profile?.gpuName ?: "Vulkan"}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7DD3FC)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = tr(
                                        "RAM: ${telemetry?.availableRamMb ?: 0} MB wolne · Temp: ${"%.1f".format(telemetry?.batteryTempC ?: 30f)}°C",
                                        "RAM: ${telemetry?.availableRamMb ?: 0} MB free · Temp: ${"%.1f".format(telemetry?.batteryTempC ?: 30f)}°C"
                                    ),
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                            SjivoLogoBadge(size = 46.dp)
                        }
                    }

                    // Interactive SpringBoard Icons Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SpringBoardIcon(
                            label = "Monitor",
                            icon = Icons.Rounded.DeveloperBoard,
                            bg = Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF0369A1))),
                            testTag = "app_monitor",
                            onClick = { activeMiniApp = MiniApp.MONITOR }
                        )
                        SpringBoardIcon(
                            label = "Terminal",
                            icon = Icons.Rounded.Terminal,
                            bg = Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
                            testTag = "app_terminal",
                            onClick = { activeMiniApp = MiniApp.TERMINAL }
                        )
                        SpringBoardIcon(
                            label = tr("Pliki IPSW", "IPSW Files"),
                            icon = Icons.Rounded.Folder,
                            bg = Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))),
                            testTag = "app_files",
                            onClick = { activeMiniApp = MiniApp.FILES }
                        )
                        SpringBoardIcon(
                            label = tr("Ustawienia", "Settings"),
                            icon = Icons.Rounded.Settings,
                            bg = Brush.linearGradient(listOf(Color(0xFF64748B), Color(0xFF334155))),
                            testTag = "app_settings",
                            onClick = { activeMiniApp = MiniApp.SETTINGS }
                        )
                    }
                }

                // Bottom Translucent Dock + Home Gesture Pill
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(30.dp),
                        color = Color(0x5EFFFFFF),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            DockIcon(
                                icon = Icons.Rounded.Phone,
                                bg = Color(0xFF22C55E),
                                label = tr("Telefon", "Phone"),
                                onClick = { activeMiniApp = MiniApp.MONITOR }
                            )
                            DockIcon(
                                icon = Icons.Rounded.Terminal,
                                bg = Color(0xFF0F172A),
                                label = "sjikernel",
                                onClick = { activeMiniApp = MiniApp.TERMINAL }
                            )
                            DockIcon(
                                icon = Icons.Rounded.Folder,
                                bg = Color(0xFF2563EB),
                                label = tr("Obrazy", "Images"),
                                onClick = { activeMiniApp = MiniApp.FILES }
                            )
                            DockIcon(
                                icon = Icons.Rounded.ExitToApp,
                                bg = Color(0xFFEF4444),
                                label = tr("Wyjdź", "Exit"),
                                onClick = onExitSession
                            )
                        }
                    }

                    // Home indicator pill
                    Box(
                        modifier = Modifier
                            .width(134.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.85f))
                            .clickable {
                                if (activeMiniApp != MiniApp.NONE) activeMiniApp = MiniApp.NONE
                            }
                    )
                }
            }

            // Active Mini-App Overlay Sheet
            AnimatedVisibility(
                visible = activeMiniApp != MiniApp.NONE,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC060A14))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (activeMiniApp) {
                                        MiniApp.TERMINAL -> tr("Terminal sjikernel", "sjikernel Terminal")
                                        MiniApp.MONITOR -> tr("Monitor Kirin / ARM64", "Kirin / ARM64 Monitor")
                                        MiniApp.SETTINGS -> tr("Konfiguracja sesji", "Session config")
                                        MiniApp.FILES -> tr("Biblioteka IPSW / IPA", "IPSW / IPA Library")
                                        MiniApp.NONE -> ""
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = { activeMiniApp = MiniApp.NONE },
                                    modifier = Modifier.testTag("close_miniapp_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when (activeMiniApp) {
                                    MiniApp.TERMINAL -> KernelConsoleCard(
                                        logs = uiState.logs,
                                        maxLines = 40,
                                        showFilters = true
                                    )
                                    MiniApp.MONITOR -> {
                                        telemetry?.probes?.forEach { probe ->
                                            val (bg, fg) = ProbeStatusColors(probe.status)
                                            Surface(
                                                shape = MaterialTheme.shapes.medium,
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(ProbeStatusIcon(probe.status), null, tint = fg)
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(probe.title, style = MaterialTheme.typography.titleSmall)
                                                        Text(probe.value, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = fg)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    MiniApp.FILES -> {
                                        if (uiState.images.isEmpty()) {
                                            Text(
                                                tr(
                                                    "Brak zaimportowanych obrazów IPSW/IPA. Wróć do zakładki Obrazy w panelu głównym, aby dodać plik.",
                                                    "No imported IPSW/IPA images. Return to the Images tab in the main panel to add a file."
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            uiState.images.forEach { img ->
                                                Surface(
                                                    shape = MaterialTheme.shapes.medium,
                                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(12.dp)) {
                                                        Text(img.displayName, style = MaterialTheme.typography.titleSmall)
                                                        Text(img.prepStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    MiniApp.SETTINGS -> {
                                        Text("${tr("Profil aktywny", "Active profile")}: ${profile?.name ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                                        Text("SoC: ${profile?.socName ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                                        Text("${tr("Arena RAM", "RAM arena")}: ${profile?.allocatedRamMb ?: 0} MB", style = MaterialTheme.typography.bodyMedium)
                                        Text("${tr("Odświeżanie", "Refresh rate")}: ${uiState.settings.refreshRateMode}", style = MaterialTheme.typography.bodyMedium)
                                        Text("${tr("Skala UI", "UI scale")}: ${uiState.settings.renderScaleMode}", style = MaterialTheme.typography.bodyMedium)
                                        Text("${tr("Mostek audio", "Audio bridge")}: ${if (uiState.settings.audioBridgeEnabled) tr("Wł.", "On") else tr("Wył.", "Off")}", style = MaterialTheme.typography.bodyMedium)
                                        Text("${tr("Mostek sensorów", "Sensor bridge")}: ${if (uiState.settings.sensorBridgeEnabled) tr("Wł.", "On") else tr("Wył.", "Off")}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    MiniApp.NONE -> Unit
                                }
                            }
                        }
                    }
                }
            }

            // Control Center Overlay
            AnimatedVisibility(
                visible = showControlCenter,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000))
                        .clickable { showControlCenter = false }
                        .statusBarsPadding()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = false) {},
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xE8131B2C),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("Centrum sterowania SjivoOS", "SjivoOS Control Center"), style = MaterialTheme.typography.titleMedium, color = Color.White)
                                IconButton(onClick = { showControlCenter = false }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ControlTile("HUD", Icons.Rounded.Speed, showHud, {
                                    showHud = !showHud
                                    SjivoUiPrefs.setHudDefault(context, showHud)
                                }, Modifier.weight(1f))
                                ControlTile("Verbose", Icons.Rounded.Terminal, verboseBoot, {
                                    verboseBoot = !verboseBoot
                                    SjivoUiPrefs.setBootStyle(context, if (verboseBoot) BootStyle.VERBOSE else BootStyle.GLOW)
                                }, Modifier.weight(1f))
                                ControlTile("Monitor", Icons.Rounded.DeveloperBoard, false, {
                                    showControlCenter = false
                                    activeMiniApp = MiniApp.MONITOR
                                }, Modifier.weight(1f))
                                ControlTile("Log", Icons.Rounded.Folder, false, {
                                    showControlCenter = false
                                    activeMiniApp = MiniApp.TERMINAL
                                }, Modifier.weight(1f))
                            }
                            // Real in-window brightness slider (zero extra permissions)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Brightness6,
                                    contentDescription = tr("Jasność ekranu sesji", "Session screen brightness"),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Slider(
                                    value = brightness,
                                    onValueChange = { value ->
                                        brightness = value
                                        context.findActivity()?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = value.coerceIn(0.05f, 1f)
                                            win.attributes = lp
                                        }
                                    },
                                    valueRange = 0.05f..1f,
                                    modifier = Modifier.weight(1f).testTag("session_brightness_slider")
                                )
                                Text(
                                    text = "${(brightness * 100).toInt()}%",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable {
                                            showControlCenter = false
                                            onScreenshot()
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Zrzut", "Shot"), color = Color.White, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { onExitSession() },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xCCEF4444)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.ExitToApp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Wyjdź", "Exit"), color = Color.White, style = MaterialTheme.typography.labelLarge)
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

@Composable
private fun BootSequenceView(
    uiState: SjivoUiState,
    verbose: Boolean,
    onAbort: () -> Unit
) {
    val completedCount = uiState.bootSteps.count { it.completed }
    val totalCount = uiState.bootSteps.size.coerceAtLeast(1)
    val animatedProgress by animateFloatAsState(
        targetValue = (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0.08f, 1f),
        animationSpec = tween(320),
        label = "boot_progress"
    )
    val infinite = rememberInfiniteTransition(label = "session_boot_ring")
    val ringAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "session_ring_angle"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E1B33), Color(0xFF060911)),
                    radius = 1100f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f - 6.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                rotate(ringAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(Color.Transparent, ElectricCyan, SapphireBlue, Color.Transparent),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 220f,
                        useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            SjivoLogoBadge(size = 76.dp)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.session_boot_title),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${uiState.activeProfile?.name ?: "ARM64"} · ${uiState.activeProfile?.socName ?: ""}",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyan
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(SapphireBlue, ElectricCyan, Color.White)))
            )
        }
        Spacer(Modifier.height(18.dp))

        if (verbose && uiState.logs.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xCC04070D),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    uiState.logs.take(5).reversed().forEach { log ->
                        Text(
                            text = "[${log.tag}] ${log.message}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            uiState.bootSteps.forEach { step ->
                val (_, fg) = ProbeStatusColors(step.status)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = Color(0xFF101829),
                    border = BorderStroke(
                        1.dp,
                        if (step.completed) fg.copy(alpha = 0.45f) else Color(0xFF1E293B)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (step.completed) {
                            Icon(ProbeStatusIcon(step.status), null, tint = fg, modifier = Modifier.size(20.dp))
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = step.detail,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Surface(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onAbort() }
                .testTag("abort_boot_button"),
            color = Color(0xFF1E293B),
            shape = RoundedCornerShape(14.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.action_cancel), color = Color.White)
            }
        }
    }
}

@Composable
private fun SpringBoardIcon(
    label: String,
    icon: ImageVector,
    bg: Brush,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable { onClick() }
            .padding(4.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DockIcon(
    icon: ImageVector,
    bg: Color,
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun ControlTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
