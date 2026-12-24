package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import java.io.File
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AppLanguage
import com.example.data.BootStyle
import com.example.data.IdroidCoreBridge
import com.example.data.LocalAppLanguage
import com.example.data.PhantomStatus
import com.example.data.RefreshRateMode
import com.example.data.RenderScaleMode
import com.example.data.SjivoSettingsEntity
import com.example.data.ThemePreference
import com.example.data.localizedDescription
import com.example.data.localizedLabel
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.SjivoLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.KirinAmberContainer

@Composable
fun SettingsScreen(
    uiState: SjivoUiState,
    appLanguage: AppLanguage,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateSettings: ((SjivoSettingsEntity) -> SjivoSettingsEntity) -> Unit,
    onUpdateTheme: (ThemePreference) -> Unit,
    onClearLogs: () -> Unit,
    bootAnimEnabled: Boolean = true,
    bootStyle: BootStyle = BootStyle.GLOW,
    onUpdateBootAnimEnabled: (Boolean) -> Unit = {},
    onUpdateBootStyle: (BootStyle) -> Unit = {},
    onReplayBoot: () -> Unit = {},
    onExportDiagnostics: () -> Unit = {},
    onPickConfirmedFolder: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var powerShell by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val adbCommands = IdroidCoreBridge.PHANTOM_ADB_COMMANDS.let { if (powerShell) it.replace("adb shell", ".\\adb shell") else it }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var phantomStatus by remember(context) { mutableStateOf(IdroidCoreBridge.phantomStatus(context)) }
    var batteryFree by remember(context) { mutableStateOf(IdroidCoreBridge.batteryUnrestricted(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                phantomStatus = IdroidCoreBridge.phantomStatus(context)
                batteryFree = IdroidCoreBridge.batteryUnrestricted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isPl = LocalAppLanguage.current == "pl"
    val settings = uiState.settings
    val refreshMode = runCatching { RefreshRateMode.valueOf(settings.refreshRateMode) }
        .getOrDefault(RefreshRateMode.AUTO)
    val scaleMode = runCatching { RenderScaleMode.valueOf(settings.renderScaleMode) }
        .getOrDefault(RenderScaleMode.AUTO)
    val themePref = runCatching { ThemePreference.valueOf(settings.themePreference) }
        .getOrDefault(ThemePreference.DARK)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Language Selector (System / Polski / English)
        item {
            SectionHeader(
                title = stringResource(R.string.settings_language_group),
                subtitle = tr("Zmiana języka interfejsu natychmiast", "Instant interface language switching")
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val label = when (lang) {
                            AppLanguage.SYSTEM -> tr("System", "System")
                            AppLanguage.POLISH -> "Polski"
                            AppLanguage.ENGLISH -> "English"
                            AppLanguage.GERMAN -> "Deutsch"
                            AppLanguage.FRENCH -> "Français"
                            AppLanguage.SPANISH -> "Español"
                            AppLanguage.UKRAINIAN -> "Українська"
                        }
                        val selected = appLanguage == lang
                        Surface(
                            modifier = Modifier
                                .width(110.dp)
                                .height(48.dp)
                                .clickable { onUpdateLanguage(lang) }
                                .testTag("language_${lang.code}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Boot Animation & Diagnostics Group
        item {
            SectionHeader(
                title = tr("Animacja startu i diagnostyka", "Boot animation & diagnostics"),
                subtitle = tr("Styl bootowania SjivoOS i eksport raportu", "SjivoOS boot style and diagnostic report export")
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSwitchRow(
                        title = tr("Animacja przy uruchamianiu", "Startup boot animation"),
                        subtitle = tr("Odtwarzaj ekran startowy SjivoOS po włączeniu aplikacji", "Play the SjivoOS splash sequence on app launch"),
                        checked = bootAnimEnabled,
                        testTag = "setting_boot_anim_enabled",
                        onCheckedChange = onUpdateBootAnimEnabled
                    )
                    Text(
                        text = tr("Styl animacji startowej", "Boot animation style"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val styles = listOf(
                            BootStyle.GLOW to tr("Logo Glow", "Logo Glow"),
                            BootStyle.VERBOSE to tr("Verbose (-v)", "Verbose (-v)"),
                            BootStyle.MINIMAL to tr("Minimalna", "Minimal")
                        )
                        styles.forEach { (style, label) ->
                            val selected = bootStyle == style
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onUpdateBootStyle(style) }
                                    .testTag("boot_style_${style.code}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onReplayBoot,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_replay_boot_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Odtwórz", "Replay"), style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onExportDiagnostics,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_export_diagnostics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Raport", "Report"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Display & Refresh Rate Group (matching iDroid README settings)
        item {
            SectionHeader(title = stringResource(R.string.settings_display_group))
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = tr("Częstotliwość odświeżania", "Refresh rate"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RefreshRateMode.entries.forEach { mode ->
                            val selected = mode == refreshMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onUpdateSettings { it.copy(refreshRateMode = mode.name) } }
                                    .testTag("refresh_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label.replace(" Hz", ""),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = tr("Skala renderowania interfejsu", "Interface render scale"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RenderScaleMode.entries.forEach { mode ->
                            val selected = mode == scaleMode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                                    )
                                    .clickable { onUpdateSettings { it.copy(renderScaleMode = mode.name) } }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.localizedLabel(isPl),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.localizedDescription(isPl),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = tr("Motyw panelu SjivoOS", "SjivoOS panel theme"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemePreference.entries.forEach { pref ->
                            val selected = pref == themePref
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onUpdateTheme(pref) }
                                    .testTag("theme_${pref.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (pref) {
                                            ThemePreference.DARK -> tr("Ciemny", "Dark")
                                            ThemePreference.LIGHT -> tr("Jasny", "Light")
                                            ThemePreference.SYSTEM -> "Auto"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Android Integration Group
        item {
            SectionHeader(title = stringResource(R.string.settings_integration_group))
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSwitchRow(
                        title = tr("Pasek nawigacji Androida", "Android navigation bar"),
                        subtitle = tr("Pokaż dolny pasek, gdy gesty iOS kolidują z systemem", "Show bottom bar when iOS gestures conflict with system"),
                        checked = settings.showAndroidNavBar,
                        testTag = "setting_android_nav",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showAndroidNavBar = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Synchronizacja motywu jasny/ciemny", "Light/dark theme sync"),
                        subtitle = tr("Przekaż tryb motywu Androida do SpringBoard", "Forward Android theme mode to SpringBoard"),
                        checked = settings.syncSystemTheme,
                        testTag = "setting_sync_theme",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(syncSystemTheme = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Synchronizacja formatu zegara 12/24h", "12/24h clock format sync"),
                        subtitle = tr("Dopasuj pasek statusu SjivoOS do regionu urządzenia", "Match SjivoOS status bar to device locale"),
                        checked = settings.syncClockFormat,
                        testTag = "setting_sync_clock",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(syncClockFormat = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Zrzut ekranu klawiszami głośności", "Volume button screenshot"),
                        subtitle = tr("Przytrzymaj Głośność+ i Głośność- w trakcie sesji", "Hold Volume+ and Volume- during a session"),
                        checked = settings.volumeButtonsScreenshot,
                        testTag = "setting_vol_shot",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(volumeButtonsScreenshot = v) } }
                    )
                }
            }
        }

        // Android Host Preparation: Phantom Process Killer & Battery Optimization (SetupActivity port)
        item {
            SectionHeader(
                title = tr("Przygotowanie Androida (Phantom Process & Bateria)", "Android host prep (Phantom Process & Battery)"),
                subtitle = tr("Wymagane przez tiann/iDroid dla stabilnej pracy procesów fork() iOS", "Required by tiann/iDroid for stable iOS fork() processes")
            )
            Spacer(Modifier.height(8.dp))
            val phantomOk = phantomStatus == PhantomStatus.OFF || phantomStatus == PhantomStatus.NONE || phantomStatus == PhantomStatus.ADB
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("android_prep_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (phantomOk && batteryFree) EmeraldOk.copy(alpha = 0.45f)
                    else KirinAmber.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Phantom Process Killer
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
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (phantomOk) EmeraldOk else KirinAmber
                            )
                            Column {
                                Text(
                                    text = "Phantom Process Killer",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = phantomStatus.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = if (phantomOk) "OK" else tr("WYMAGA", "ACTION"),
                            containerColor = if (phantomOk) EmeraldContainer else KirinAmberContainer,
                            contentColor = if (phantomOk) EmeraldOk else KirinAmber
                        )
                    }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(false to "CMD", true to "PowerShell").forEach { (value, name) ->
                                androidx.compose.material3.FilterChip(
                                    selected = powerShell == value,
                                    onClick = { powerShell = value },
                                    label = { Text(name) }
                                )
                            }
                        }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Text(
                            text = adbCommands,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    val adbCopiedToast = tr("Skopiowano komendy ADB do schowka", "ADB commands copied to clipboard")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(
                                    ClipData.newPlainText("SjivoOS ADB Phantom", adbCommands)
                                )
                                Toast.makeText(context, adbCopiedToast, Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_phantom_adb_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Kopiuj ADB", "Copy ADB"), style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val opened = runCatching {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                                }.isSuccess
                                if (!opened) {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_dev_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeveloperMode,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Programista", "Developer"), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Docker CLI Helper Section
                    val dockerCmd = "docker run --rm -it \\\n  --platform linux/arm64 \\\n  --security-opt seccomp=unconfined \\\n  -p 127.0.0.1:8080:8080 \\\n  -v idroid-data:/data \\\n  ghcr.io/tiann/idroid:latest"
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("Kontener Docker (ARM64 Linux / Mac)", "Docker Container (ARM64 Linux / Mac)"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Text(
                                text = dockerCmd,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        val copiedDockerToast = tr("Skopiowano komendę Docker", "Copied Docker command")
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("iDroid Docker Run", dockerCmd))
                                Toast.makeText(context, copiedDockerToast, Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Kopiuj komendę Docker CLI", "Copy Docker CLI command"), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Battery Optimization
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
                                imageVector = Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                tint = if (batteryFree) EmeraldOk else KirinAmber
                            )
                            Column {
                                Text(
                                    text = tr("Optymalizacja baterii", "Battery optimization"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (batteryFree) tr("Bez ograniczeń (gotowy)", "Unrestricted (ready)")
                                    else tr("Ograniczona przez system", "Restricted by system"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = if (batteryFree) "OK" else tr("WYMAGA", "ACTION"),
                            containerColor = if (batteryFree) EmeraldContainer else KirinAmberContainer,
                            contentColor = if (batteryFree) EmeraldOk else KirinAmber
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val openedList = runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }.isSuccess
                            if (!openedList) {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("request_battery_unrestricted_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (batteryFree) tr("Otwórz ustawienia baterii", "Open battery settings")
                            else tr("Wyłącz optymalizację baterii", "Disable battery optimization"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Hardware & Kirin Peripherals Group
        item {
            SectionHeader(title = stringResource(R.string.settings_hardware_group))
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSwitchRow(
                        title = tr("Mostek audio (guest/audio)", "Audio bridge (guest/audio)"),
                        subtitle = tr("Kieruj dźwięk sesji iOS na głośnik Androida", "Route iOS session audio to Android speaker"),
                        checked = settings.audioBridgeEnabled,
                        testTag = "setting_audio_bridge",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(audioBridgeEnabled = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Mostek sensorów ruchu", "Motion sensor bridge"),
                        subtitle = tr("Żyroskop, akcelerometr i magnetometr", "Gyroscope, accelerometer, and magnetometer"),
                        checked = settings.sensorBridgeEnabled,
                        testTag = "setting_sensor_bridge",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(sensorBridgeEnabled = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Mostek sieciowy", "Network bridge"),
                        subtitle = tr("Współdziel połączenie Wi-Fi / LTE z hosta", "Share host Wi-Fi / LTE connection"),
                        checked = settings.networkBridgeEnabled,
                        testTag = "setting_network_bridge",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(networkBridgeEnabled = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Rozszerzone logi sjikernel", "Verbose sjikernel logs"),
                        subtitle = tr("Zapisuj szczegółowe zdarzenia svc #0x80 i IPC", "Record detailed svc #0x80 and IPC events"),
                        checked = settings.verboseKernelLog,
                        testTag = "setting_verbose_log",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(verboseKernelLog = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Dynamiczna wyspa (Dynamic Island)", "Dynamic Island Overlay"),
                        subtitle = tr("Wyświetlaj interaktywną wyspę systemową na górze ekranu", "Display interactive system island at top of screen"),
                        checked = settings.dynamicIslandEnabled,
                        testTag = "setting_dynamic_island",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicIslandEnabled = v) } }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Dynamic Island — tryb jądra", "Dynamic Island — kernel mode"),
                            style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("off" to "Wył.", "activities" to "Aktywności", "always" to "Zawsze").forEach { (mode, lbl) ->
                                OutlinedButton(
                                    onClick = { onUpdateSettings { it.copy(dynamicIslandMode = mode, dynamicIslandEnabled = mode != "off") } },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                                ) { Text(if (settings.dynamicIslandMode == mode) "✓ $lbl" else lbl, style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                    SettingsSwitchRow(
                        title = tr("Ukrywaj menu podczas używania iOS", "Hide menu while using iOS"),
                        subtitle = tr("Pasek nawigacji i górny pasek znikają po wejściu do iOS", "Navigation and top bars hide when iOS is active"),
                        checked = settings.hideMenuInIos,
                        testTag = "setting_hide_menu_ios",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hideMenuInIos = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("iOS na pełnym ekranie (przypięty)", "iOS fullscreen pinned"),
                        subtitle = tr("Chowa pasek powiadomień i przyciski nawigacji Androida", "Hides Android notification shade and navigation buttons"),
                        checked = settings.fullscreenPinnedIos,
                        testTag = "setting_fullscreen_ios",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(fullscreenPinnedIos = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Sileo / Jailbreak (rootless)", "Sileo / Jailbreak (rootless)"),
                        subtitle = tr("Przygotowuje /private/var/jb i włącza flagi --sileo / --tweaks", "Prepares /private/var/jb and enables --sileo / --tweaks"),
                        checked = settings.sileoEnabled,
                        testTag = "setting_sileo",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(sileoEnabled = v, jailbreakEnabled = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Tweaks (--tweaks)", "Tweaks (--tweaks)"),
                        subtitle = tr("Włącza wstrzykiwanie tweaków, gdy Sileo jest aktywne", "Enables tweak injection when Sileo is active"),
                        checked = settings.jailbreakTweaksEnabled,
                        testTag = "setting_tweaks",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(jailbreakTweaksEnabled = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("GPU Patch: M2V Trace Passes", "GPU Patch: M2V Trace Passes"),
                        subtitle = tr("Rejestruje znaczniki czasu i statystyki przekładań shaderów", "Record timestamp pairs around render passes"),
                        checked = settings.m2vTracePasses,
                        testTag = "setting_m2v_trace",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(m2vTracePasses = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("GPU Patch: M2V Dump SPIR-V", "GPU Patch: M2V Dump SPIR-V"),
                        subtitle = tr("Zapisuje wygenerowane shadery SPIR-V do diagnostyki", "Dump generated SPIR-V modules for diagnostics"),
                        checked = settings.m2vDumpSpirv,
                        testTag = "setting_m2v_dump",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(m2vDumpSpirv = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("GPU Patch: Reims Precompile", "GPU Patch: Reims Precompile"),
                        subtitle = tr("Wstępna kompilacja pipeline cache w tle", "Precompile pipeline cache in background"),
                        checked = settings.reimsPrecompile,
                        testTag = "setting_reims_precompile",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(reimsPrecompile = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Tryb awaryjny (--safe-mode)", "Safe Mode (--safe-mode)"),
                        subtitle = tr("Uruchom bez blokady ekranu i tweaków dla awaryjnej diagnozy", "Boot without lock screen or tweaks for diagnostics"),
                        checked = settings.safeModeBoot,
                        testTag = "setting_safe_mode",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(safeModeBoot = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Naprawa cache ikon (--rebuild-icons)", "Icon Cache Repair (--rebuild-icons)"),
                        subtitle = tr("Odbudowuje bufor ikon SpringBoard przy starcie", "Rebuild SpringBoard icon cache on boot"),
                        checked = settings.iconCacheRepair,
                        testTag = "setting_icon_repair",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(iconCacheRepair = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Efekty miksera audio (normal mixer)", "System Audio Effects"),
                        subtitle = tr("Zastosuj efekty systemowe Androida do dźwięku gościa", "Apply Android system audio effects to guest audio"),
                        checked = settings.audioEffectsEnabled,
                        testTag = "setting_audio_effects",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(audioEffectsEnabled = v) } }
                    )
                    SettingsSwitchRow(
                        title = tr("Wymuś stabilne renderowanie CPU (IDFB)", "Force CPU Software Rendering (IDFB)"),
                        subtitle = tr("Gwarantuje poprawne wyświetlanie obrazu na wszystkich telefonach", "Guarantees reliable display rendering on all phones"),
                        checked = settings.forceSoftwareCpu,
                        testTag = "setting_force_cpu",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(forceSoftwareCpu = v) } }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Sterownik GPU (Wymuszenie)", "GPU Driver Backend (Enforced)"),
                            style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("AUTO" to "Auto", "HARD_PANVK" to "PanVK (Wymuś)", "HARD_TURNIP" to "Turnip (Wymuś)", "SOFTWARE_CPU" to "CPU").forEach { (mode, lbl) ->
                                OutlinedButton(
                                    onClick = { onUpdateSettings { it.copy(gpuDriverMode = mode) } },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                                ) { Text(if (settings.gpuDriverMode == mode) "✓ $lbl" else lbl, style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Miejsce pobierania i przechowywania IPSW", "IPSW Storage Location"),
                            style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("INTERNAL" to "Pamięć telefonu", "MICROSD" to "Karta MicroSD").forEach { (loc, lbl) ->
                                OutlinedButton(
                                    onClick = { onUpdateSettings { it.copy(ipswStorageLocation = loc) } },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                                ) { Text(if (settings.ipswStorageLocation == loc) "✓ $lbl" else lbl, style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                        OutlinedButton(
                            onClick = onPickConfirmedFolder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Zatwierdź folder publiczny (Android 10+)", "Confirm public folder (Android 10+)"))
                        }
                    }
                }
            }
        }

        // Maintenance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onClearLogs,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_clear_logs_button")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(tr("Wyczyść dziennik zdarzeń sjikernel", "Clear sjikernel event log"))
                }
                OutlinedButton(
                    onClick = {
                        com.example.data.EmailLogReporter.sendEmail(
                            context,
                            settings.notificationEmail,
                            "Ręczne żądanie wysłania logów diagnostycznych z poziomu Ustawień",
                            "Użytkownik wywołał ręczne wysłanie logów."
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(tr("Wyślij logi na e-mail", "Send logs via email"))
                }
                OutlinedButton(
                    onClick = {
                        val activity = context as? android.app.Activity
                        if (activity != null) {
                            com.example.data.SystemPermissionManager.requestRuntimePermissions(activity)
                        }
                        val opened = com.example.data.SystemPermissionManager.openNextSpecialAccess(context)
                        val protected = com.example.data.SystemPermissionManager.adbGrantCommands(context)
                        Toast.makeText(
                            context,
                            if (opened) "Otwieranie ustawień uprawnień…"
                            else if (protected.isNotBlank()) "Nadaj uprawnienia systemowe przez ADB:\n$protected"
                            else "Wszystkie uprawnienia są nadane",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(tr("Nadaj uprawnienia systemowe", "Grant system permissions"))
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val sjivoosDir = java.io.File(context.filesDir, "sjivoos")
                            if (sjivoosDir.exists()) {
                                sjivoosDir.walkTopDown().forEach { file ->
                                    if (file.name.endsWith(".sock") || file.name.endsWith(".lock") || file.name.endsWith(".tmp")) {
                                        file.delete()
                                    }
                                }
                            }
                        }
                        Toast.makeText(context, "Zresetowano gniazda i blokady piaskownicy", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Build, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(tr("Napraw / zresetuj piaskownicę", "Repair / Reset sandbox"))
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val zipFile = java.io.File(context.cacheDir, "sjivoos_logs_${System.currentTimeMillis()}.zip")
                            java.util.zip.ZipOutputStream(zipFile.outputStream()).use { zout ->
                                val sjivoosDir = java.io.File(context.filesDir, "sjivoos")
                                if (sjivoosDir.exists()) {
                                    sjivoosDir.walkTopDown().forEach { file ->
                                        if (file.isFile) {
                                            val entryName = file.absolutePath.removePrefix(context.filesDir.absolutePath + "/")
                                            zout.putNextEntry(java.util.zip.ZipEntry(entryName))
                                            file.inputStream().use { it.copyTo(zout) }
                                            zout.closeEntry()
                                        }
                                    }
                                }
                                val logcatProcess = ProcessBuilder("logcat", "-d", "-t", "1000").start()
                                val logcatText = logcatProcess.inputStream.bufferedReader().use { it.readText() }
                                zout.putNextEntry(java.util.zip.ZipEntry("logcat.txt"))
                                zout.write(logcatText.toByteArray())
                                zout.closeEntry()
                            }
                            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/zip"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Udostępnij logi SjivoOS (ZIP)"))
                        }.onFailure {
                            Toast.makeText(context, "Błąd eksportu logów: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_export_logs_zip")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(tr("Eksportuj logi diagnostyczne w ZIP", "Export diagnostic logs in ZIP"))
                }
            }
        }

        // About sjivoOS
        item {
            SectionHeader(title = stringResource(R.string.settings_about_group))
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SjivoLogoBadge(size = 44.dp)
                        Column {
                            Text(
                                text = "SjivoOS v0.2 beta",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.creator_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = KirinAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "com.aistudio.sjivoos.krmvxa · ARM64",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_about_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val tiktokUrl = stringResource(R.string.tiktok_url)
                    val tiktokHandle = stringResource(R.string.tiktok_handle)
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tiktokUrl)))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_tiktok_button")
                    ) {
                        Text(
                            text = "TikTok: $tiktokHandle",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingsSwitchRow(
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
