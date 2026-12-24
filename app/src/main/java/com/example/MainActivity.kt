package com.example

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.AppLanguageManager
import com.example.data.BootStyle
import com.example.data.DiagnosticsExporter
import com.example.data.FirmwareKind
import com.example.data.LocalAppLanguage
import com.example.data.NavTab
import com.example.data.SessionKind
import com.example.data.SessionPhase
import com.example.data.SjivoUiPrefs
import com.example.data.ThemePreference
import com.example.data.tr
import com.example.ui.SjivoViewModel
import com.example.ui.components.SjivoBootSplash
import com.example.ui.components.SjivoLogoBadge
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceSpecScreen
import com.example.ui.screens.ImagesScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.RealIosDisplayScreen
import com.example.ui.screens.SessionConsoleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VirtualizationScreen
import com.example.ui.theme.SjivoOSTheme

class MainActivity : ComponentActivity() {
    private val viewModel: SjivoViewModel by viewModels()

    /** Fizyczne przyciski głośności trafiają do iOS, gdy jego ekran jest otwarty. */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val send = com.example.data.VolumeKeyBridge.handler
        val up = event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP
        if (send != null && (up || event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.repeatCount == 0) send(up, event.action == android.view.KeyEvent.ACTION_DOWN)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun attachBaseContext(newBase: Context) {
        val lang = AppLanguageManager.load(newBase)
        super.attachBaseContext(AppLanguageManager.wrapContext(newBase, lang))
    }

    private fun publishShortcuts(context: Context) {
        if (Build.VERSION.SDK_INT >= 25) {
            val sm = context.getSystemService(android.content.pm.ShortcutManager::class.java) ?: return
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
            }
            val shortcut = android.content.pm.ShortcutInfo.Builder(context, "shortcut_launch")
                .setShortLabel("Uruchom iOS")
                .setLongLabel("Uruchom środowisko iOS")
                .setIcon(android.graphics.drawable.Icon.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(launchIntent)
                .build()
            runCatching { sm.setDynamicShortcuts(listOf(shortcut)) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Pre-launch hardware analysis runs BEFORE any Compose UI is created.
        val preflightCompat = com.example.data.DeviceCompatibilityChecker.analyzeDevice()
        android.util.Log.i("SjivoPreflight",
            "${preflightCompat.deviceModelName} | ${preflightCompat.architecture} | API ${preflightCompat.androidVersion} | supported=${preflightCompat.isSupported}")

        // Request all user-grantable permissions; protected ones are reported in diagnostics.
        com.example.data.SystemPermissionManager.requestRuntimePermissions(this)
        publishShortcuts(this)
        enableEdgeToEdge()
        setContent {
            var showUnsupported by remember { mutableStateOf(!preflightCompat.isSupported) }
            if (showUnsupported) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {},
                    title = { androidx.compose.material3.Text("Urządzenie nieobsługiwane") },
                    text = { androidx.compose.material3.Text(
                        preflightCompat.warningMessage ?: "Wymagany ARM64 (arm64-v8a) i Android 7.0+."
                    ) },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { showUnsupported = false }) {
                            androidx.compose.material3.Text("Uruchom mimo to")
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { finish() }) {
                            androidx.compose.material3.Text("Zamknij")
                        }
                    }
                )
            }
            val baseContext = LocalContext.current
            var appLanguage by remember { mutableStateOf(AppLanguageManager.load(baseContext)) }
            val resolvedCode = remember(appLanguage) { AppLanguageManager.resolveCode(appLanguage) }
            val localizedContext = remember(baseContext, appLanguage) {
                AppLanguageManager.wrapActivityContext(baseContext, appLanguage)
            }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val themePref = runCatching { ThemePreference.valueOf(uiState.settings.themePreference) }
                .getOrDefault(ThemePreference.DARK)
            val isDark = when (themePref) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalResources provides localizedContext.resources,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity,
                LocalAppLanguage provides resolvedCode
            ) {
                SjivoOSTheme(darkTheme = isDark) {
                    SjivoRootApp(
                        viewModel = viewModel,
                        appLanguage = appLanguage,
                        onUpdateLanguage = { newLang ->
                            AppLanguageManager.save(baseContext, newLang)
                            appLanguage = newLang
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SjivoRootApp(
    viewModel: SjivoViewModel,
    appLanguage: AppLanguage,
    onUpdateLanguage: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showFirstRunWizard by remember(context) {
        mutableStateOf(!context.getSharedPreferences("sjivo_prefs", Context.MODE_PRIVATE).getBoolean("first_run_wizard_shown", false))
    }
    if (showFirstRunWizard) {
        com.example.ui.screens.FirstRunWizardDialog(
            onDismiss = {
                showFirstRunWizard = false
                context.getSharedPreferences("sjivo_prefs", Context.MODE_PRIVATE).edit().putBoolean("first_run_wizard_shown", true).apply()
            }
        )
    }

    var bootAnimEnabled by remember(context) { mutableStateOf(SjivoUiPrefs.isBootAnimEnabled(context)) }
    var bootStyle by remember(context) { mutableStateOf(SjivoUiPrefs.getBootStyle(context)) }
    var showBootSplash by remember { mutableStateOf(SjivoUiPrefs.isBootAnimEnabled(context)) }

    val exportReportTitle = tr("Raport diagnostyczny SjivoOS v0.2 beta", "SjivoOS v0.2 beta Diagnostics Report")
    val onExportDiagnostics: () -> Unit = {
        val reportText = DiagnosticsExporter.buildReport(
            context = context,
            telemetry = uiState.telemetry,
            runtime = uiState.runtimeReport,
            activeProfile = uiState.activeProfile,
            logs = uiState.logs
        )
        DiagnosticsExporter.shareZip(context, exportReportTitle, reportText)
    }

    // Zero-permission SAF OpenDocument pickers (Google Play Policy compliant)
    val ipswPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPackage(uri, FirmwareKind.IPSW)
        }
    }

    val ipaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPackage(uri, FirmwareKind.IPA)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Back from secondary tabs returns to Dashboard
    BackHandler(enabled = !showBootSplash && uiState.sessionPhase == SessionPhase.IDLE && uiState.selectedTab != NavTab.DASHBOARD) {
        viewModel.selectTab(NavTab.DASHBOARD)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.sessionPhase != SessionPhase.IDLE) {
            if (uiState.sessionKind == SessionKind.REAL_IOS) {
                RealIosDisplayScreen(
                    uiState = uiState,
                    onExitSession = viewModel::stopSession,
                    onClearLogs = viewModel::clearLogs
                )
                // Animacja startu nad ekranem iOS
                var iosSplash by remember { mutableStateOf(SjivoUiPrefs.isBootAnimEnabled(context)) }
                if (iosSplash) {
                    SjivoBootSplash(
                        bootStyle = bootStyle,
                        telemetry = uiState.telemetry,
                        runtimeReport = uiState.runtimeReport,
                        onFinished = { iosSplash = false }
                    )
                }
            } else {
                SessionConsoleScreen(
                    uiState = uiState,
                    onExitSession = viewModel::stopSession,
                    onScreenshot = viewModel::logScreenshotEvent,
                    bootStyle = bootStyle
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 840.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 0.dp,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                NavTab.entries.forEach { tab ->
                                    val selected = tab == uiState.selectedTab
                                    val tabText = stringResource(tabLabelRes(tab))
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tabText
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tabText,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                header = {
                                    SjivoLogoBadge(
                                        size = 40.dp,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)
                                    )
                                }
                            ) {
                                NavTab.entries.forEach { tab ->
                                    val selected = tab == uiState.selectedTab
                                    val tabText = stringResource(tabLabelRes(tab))
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tabText
                                            )
                                        },
                                        label = { Text(tabText, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val contentModifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)

                            Crossfade(
                                targetState = uiState.selectedTab,
                                label = "sjivo_tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    NavTab.DASHBOARD -> DashboardScreen(
                                        uiState = uiState,
                                        onAttemptRealBoot = viewModel::attemptRealIosBoot,
                                        onLaunchPreview = viewModel::startSession,
                                        onScanHardware = viewModel::refreshHardwareScan,
                                        onNavigate = viewModel::selectTab,
                                        onSelectExecutionMode = viewModel::updateExecutionMode,
                                        onClearLogs = viewModel::clearLogs,
                                        onReplayBoot = { showBootSplash = true },
                                        onExportDiagnostics = onExportDiagnostics,
                                        onApplyPerformancePreset = viewModel::applyPerformancePreset,
                                        onSelectBootTarget = viewModel::selectBootTarget,
                                        modifier = contentModifier
                                    )

                                    NavTab.SPEC -> DeviceSpecScreen(
                                        uiState = uiState,
                                        onScanHardware = viewModel::refreshHardwareScan,
                                        modifier = contentModifier
                                    )

                                    NavTab.VIRTUALIZATION -> VirtualizationScreen(
                                        uiState = uiState,
                                        onSelectExecutionMode = viewModel::updateExecutionMode,
                                        onSelectGpuBackend = viewModel::updateGpuBackend,
                                        onSelectThermalProfile = viewModel::updateThermalProfile,
                                        onUpdateRamMb = viewModel::updateAllocatedRam,
                                        onUpdateProfileFlags = viewModel::updateActiveProfile,
                                        onScanHardware = viewModel::refreshHardwareScan,
                                        onLaunchSession = viewModel::attemptRealIosBoot,
                                        onClearLogs = viewModel::clearLogs,
                                        onApplyPerformancePreset = viewModel::applyPerformancePreset,
                                        modifier = contentModifier
                                    )

                                    NavTab.IMAGES -> ImagesScreen(
                                        uiState = uiState,
                                        onPickIpsw = { ipswPicker.launch(arrayOf("*/*")) },
                                        onPickIpa = { ipaPicker.launch(arrayOf("*/*")) },
                                        onPrepareImage = viewModel::prepareImage,
                                        onExtractRootfs = viewModel::extractRootfsFromImage,
                                        onCancelExtraction = viewModel::cancelExtraction,
                                        onDeleteImage = viewModel::deleteImage,
                                        onSelectRemoteDevice = viewModel::fetchRemoteFirmwares,
                                        onRefreshRemote = { viewModel.fetchRemoteFirmwares(uiState.selectedRemoteDevice) },
                                        onDownloadRemoteIpsw = viewModel::downloadRemoteIpsw,
                                        onCancelDownload = viewModel::cancelDownload,
                                        onDismissInspection = viewModel::dismissInspectionReport,
                                        modifier = contentModifier
                                    )

                                    NavTab.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        appLanguage = appLanguage,
                                        onUpdateLanguage = onUpdateLanguage,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onUpdateTheme = viewModel::updateThemePreference,
                                        onClearLogs = viewModel::clearLogs,
                                        bootAnimEnabled = bootAnimEnabled,
                                        bootStyle = bootStyle,
                                        onUpdateBootAnimEnabled = { enabled ->
                                            bootAnimEnabled = enabled
                                            SjivoUiPrefs.setBootAnimEnabled(context, enabled)
                                        },
                                        onUpdateBootStyle = { style ->
                                            bootStyle = style
                                            SjivoUiPrefs.setBootStyle(context, style)
                                        },
                                        onReplayBoot = { showBootSplash = true },
                                        onExportDiagnostics = onExportDiagnostics,
                                        modifier = contentModifier
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.showMissingRuntimeDialog) {
            val report = uiState.runtimeReport
            val context = LocalContext.current
            val copiedMsg = tr("Skopiowano instrukcję kompilacji", "Build instructions copied")
            val buildGuideText = """
                git clone https://github.com/tiann/iDroid.git
                cd iDroid
                # Required: Android SDK + NDK 29, CMake, Ninja, Go, Xcode (iOS SDK)
                ./scripts/build.sh
                # Copy ARM64 binaries to:
                # app/src/main/jniLibs/arm64-v8a/libikernel.so
                # app/src/main/jniLibs/arm64-v8a/libfwprep.so
                # app/src/main/jniLibs/arm64-v8a/libreims_vgpu.so
                # rootfs (/sbin/launchd) is prepared by fwprep from an official Apple IPSW on device.
            """.trimIndent()

            androidx.compose.material3.AlertDialog(
                onDismissRequest = viewModel::dismissMissingRuntimeDialog,
                title = {
                    Text(
                        if (report?.allBinariesPresent == true) {
                            tr("Binaria gotowe — brak rootfs iOS", "Binaries ready — iOS rootfs missing")
                        } else {
                            tr("Silnik natywny iOS — wymagane binaria", "Native iOS engine — binaries required")
                        }
                    )
                },
                text = {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = report?.blockerSummary ?: tr(
                                "Brak natywnych bibliotek ARM64 i rootfs iOS.",
                                "Missing ARM64 native libraries and iOS rootfs."
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (report?.allBinariesPresent == true) {
                                tr(
                                    "SjivoOS v0.2 beta zawiera zweryfikowane binaria ARM64 z tiann/iDroid ${report.engineVersion} (GPL-3.0-or-later, SHA-256 potwierdzone), w tym libikernel.so, libfwprep.so, libgpuhost.so, libreims_vgpu.so, Mesa PanVK (Kirin Mali) i Turnip (Adreno) oraz zasoby gościa.\n\n" +
                                        "• rootfs (/sbin/launchd) pochodzi z zastrzeżonego obrazu Apple IPSW (np. iPhone14,7 iOS 27.2.1), dlatego pobierz obraz w zakładce Obrazy i kliknij „Wypakuj i przygotuj rootfs (fwprep)”.",
                                    "SjivoOS v0.2 beta bundles verified ARM64 binaries from tiann/iDroid ${report.engineVersion} (GPL-3.0-or-later, SHA-256 verified), including libikernel.so, libfwprep.so, libgpuhost.so, libreims_vgpu.so, Mesa PanVK (Kirin Mali), Turnip (Adreno), and guest assets.\n\n" +
                                        "• rootfs (/sbin/launchd) comes from a proprietary Apple IPSW image (e.g. iPhone14,7 iOS 27.2.1), so download it in the Images tab and tap \"Extract & prepare rootfs (fwprep)\"."
                                )
                            } else {
                                tr(
                                    "Dlaczego są oznaczone jako BRAK:\n" +
                                        "• libikernel.so, libfwprep.so i libreims_vgpu.so muszą być spakowane w jniLibs/arm64-v8a/.\n" +
                                        "• rootfs (/sbin/launchd) pochodzi z zastrzeżonego obrazu Apple IPSW i nie może być dołączony do APK.",
                                    "Why they are marked MISSING:\n" +
                                        "• libikernel.so, libfwprep.so and libreims_vgpu.so must be bundled in jniLibs/arm64-v8a/.\n" +
                                        "• rootfs (/sbin/launchd) comes from a proprietary Apple IPSW image and cannot be bundled in the APK."
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/tiann/iDroid/releases")
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.testTag("open_idroid_releases_button")
                        ) {
                            Text(tr("Otwórz oficjalne wydania tiann/iDroid", "Open official tiann/iDroid releases"))
                        }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("SjivoOS v0.2 beta build", buildGuideText))
                                android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("copy_build_steps_button")
                        ) {
                            Text(tr("Kopiuj instrukcję kompilacji", "Copy build instructions"))
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(onClick = {
                        viewModel.dismissMissingRuntimeDialog()
                        viewModel.selectTab(NavTab.IMAGES)
                    }) {
                        Text(tr("Otwórz IPSW", "Open IPSW"))
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = viewModel::dismissMissingRuntimeDialog) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = showBootSplash,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SjivoBootSplash(
                bootStyle = bootStyle,
                telemetry = uiState.telemetry,
                runtimeReport = uiState.runtimeReport,
                onFinished = { showBootSplash = false }
            )
        }
    }
}

private fun tabLabelRes(tab: NavTab): Int {
    return when (tab) {
        NavTab.DASHBOARD -> R.string.nav_dashboard
        NavTab.SPEC -> R.string.nav_spec
        NavTab.VIRTUALIZATION -> R.string.nav_virtualization
        NavTab.IMAGES -> R.string.nav_images
        NavTab.SETTINGS -> R.string.nav_settings
    }
}

private fun tabIcon(tab: NavTab, selected: Boolean): ImageVector {
    return when (tab) {
        NavTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        NavTab.SPEC -> if (selected) Icons.Rounded.PhoneAndroid else Icons.Outlined.PhoneAndroid
        NavTab.VIRTUALIZATION -> if (selected) Icons.Rounded.Layers else Icons.Outlined.Layers
        NavTab.IMAGES -> if (selected) Icons.Rounded.FolderOpen else Icons.Outlined.FolderOpen
        NavTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
}
