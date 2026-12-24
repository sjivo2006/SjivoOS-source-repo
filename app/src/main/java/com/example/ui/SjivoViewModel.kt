package com.example.ui

import com.example.data.ExtractionService

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BootStep
import com.example.data.BootTarget
import com.example.data.CatalogFirmware
import com.example.data.DownloadProgress
import com.example.data.ExecutionMode
import com.example.data.FirmwareImageEntity
import com.example.data.FirmwareKind
import com.example.data.FwprepProgress
import com.example.data.FwprepRunner
import com.example.data.GpuBackend
import com.example.data.HostHardwareInspector
import com.example.data.HostTelemetry
import com.example.data.IpswApiClient
import com.example.data.IpswInspectionReport
import com.example.data.KernelLogEntity
import com.example.data.LogLevel
import com.example.data.NativeRuntimeManager
import com.example.data.NativeRuntimeReport
import com.example.data.NavTab
import com.example.data.PROFILE_FLAGSHIP_ANDROID
import com.example.data.PROFILE_LOW_END_ANDROID
import com.example.data.PerformancePreset
import com.example.data.ProbeStatus
import com.example.data.RefreshRateMode
import com.example.data.RemoteIpswDevice
import com.example.data.RemoteIpswFirmware
import com.example.data.RenderScaleMode
import com.example.data.SessionKind
import com.example.data.SessionPhase
import com.example.data.SjivoDatabase
import com.example.data.SjivoRepository
import com.example.data.SjivoSettingsEntity
import com.example.data.ThemePreference
import com.example.data.ThermalProfile
import com.example.data.VmProfileEntity
import com.example.data.computeRamMb
import com.example.data.localizedTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.UUID

data class SjivoUiState(
    val selectedTab: NavTab = NavTab.DASHBOARD,
    val telemetry: HostTelemetry? = null,
    val runtimeReport: NativeRuntimeReport? = null,
    val profiles: List<VmProfileEntity> = emptyList(),
    val activeProfile: VmProfileEntity? = null,
    val images: List<FirmwareImageEntity> = emptyList(),
    val settings: SjivoSettingsEntity = SjivoSettingsEntity(),
    val logs: List<KernelLogEntity> = emptyList(),
    val catalog: List<CatalogFirmware> = emptyList(),
    val remoteDevices: List<RemoteIpswDevice> = IpswApiClient.supportedDevices,
    val selectedRemoteDevice: RemoteIpswDevice = IpswApiClient.supportedDevices.first(),
    val remoteFirmwares: List<RemoteIpswFirmware> = emptyList(),
    val isLoadingRemote: Boolean = false,
    val remoteError: String? = null,
    val downloadProgress: DownloadProgress? = null,
    val extractProgress: FwprepProgress? = null,
    val inspectionReport: IpswInspectionReport? = null,
    val showMissingRuntimeDialog: Boolean = false,
    val sessionPhase: SessionPhase = SessionPhase.IDLE,
    val sessionKind: SessionKind = SessionKind.NONE,
    val realPanelSocket: String = "",
    val realUseGpuDisplayLink: Boolean = false,
    val realPanelWidth: Int = 1170,
    val realPanelHeight: Int = 2532,
    val realRefreshHz: Int = 60,
    val realDriverLabel: String = "CPU Fallback",
    val bootSteps: List<BootStep> = emptyList(),
    val isImporting: Boolean = false,
    val isScanningHardware: Boolean = false,
    val snackbarMessage: String? = null
)

class SjivoViewModel(application: Application) : AndroidViewModel(application) {

    // Poza viewModelScope: instalacja trwa także po zamknięciu ekranu aplikacji
    private companion object {
        val extractScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)
        val sharedProgress = kotlinx.coroutines.flow.MutableStateFlow<FwprepProgress?>(null)
        var extractJob: kotlinx.coroutines.Job? = null
    }

    private val db = SjivoDatabase.getInstance(application)
    private val repository = SjivoRepository(application, db)

    private val _selectedTab = MutableStateFlow(NavTab.DASHBOARD)
    private val _telemetry = MutableStateFlow<HostTelemetry?>(null)
    private val _runtimeReport = MutableStateFlow<NativeRuntimeReport?>(null)
    private val _sessionPhase = MutableStateFlow(SessionPhase.IDLE)
    private val _realSession = MutableStateFlow(RealSessionInfo())
    private val _bootSteps = MutableStateFlow<List<BootStep>>(emptyList())
    private val _isImporting = MutableStateFlow(false)
    private val _isScanning = MutableStateFlow(false)
    private val _snackbar = MutableStateFlow<String?>(null)
    private val _selectedRemoteDevice = MutableStateFlow(IpswApiClient.supportedDevices.first())
    private val _remoteFirmwares = MutableStateFlow<List<RemoteIpswFirmware>>(emptyList())
    private val _isLoadingRemote = MutableStateFlow(false)
    private val _remoteError = MutableStateFlow<String?>(null)
    private val _downloadProgress = MutableStateFlow<DownloadProgress?>(null)
    private val _extractProgress get() = sharedProgress
    private val _inspectionReport = MutableStateFlow<IpswInspectionReport?>(null)
    private val _showMissingRuntimeDialog = MutableStateFlow(false)

    private var bootJob: Job? = null
    private var downloadJob: Job? = null
    private var kernelLogJob: Job? = null
    private var activeGpuProcess: Process? = null
    private var activeKernelProcess: Process? = null

    val uiState: StateFlow<SjivoUiState> = combine(
        combine(_selectedTab, _telemetry, _runtimeReport, _sessionPhase, _realSession) { tab, tel, rt, phase, real ->
            NavPack(tab, tel, rt, phase, real)
        },
        combine(
            repository.profilesFlow,
            repository.imagesFlow,
            repository.settingsFlow,
            repository.logsFlow
        ) { profiles, images, settings, logs ->
            Quad(profiles, images, settings ?: SjivoSettingsEntity(), logs)
        },
        combine(_bootSteps, _isImporting, _isScanning, _snackbar) { steps, imp, scan, msg ->
            Quad(steps, imp, scan, msg)
        },
        combine(
            _selectedRemoteDevice,
            _remoteFirmwares,
            _isLoadingRemote,
            _remoteError
        ) { dev, list, loading, err ->
            Quad(dev, list, loading, err)
        },
        combine(
            _downloadProgress,
            _extractProgress,
            _inspectionReport,
            _showMissingRuntimeDialog
        ) { dl, ext, insp, dialog ->
            Quad(dl, ext, insp, dialog)
        }
    ) { navPack, dbPack, transientPack, remotePack, overlayPack ->
        val profiles = dbPack.first
        val settings = dbPack.third
        val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId }
            ?: profiles.firstOrNull()
            ?: com.example.data.SjivoProfiles.defaultProfiles().first()
        val real = navPack.realSession
        SjivoUiState(
            selectedTab = navPack.tab,
            telemetry = navPack.telemetry,
            runtimeReport = navPack.runtimeReport,
            sessionPhase = navPack.sessionPhase,
            sessionKind = real.kind,
            realPanelSocket = real.panelSocket,
            realUseGpuDisplayLink = real.useGpuDisplayLink,
            realPanelWidth = real.panelWidth,
            realPanelHeight = real.panelHeight,
            realRefreshHz = real.refreshHz,
            realDriverLabel = real.driverLabel,
            profiles = profiles,
            activeProfile = activeProfile,
            images = dbPack.second,
            settings = settings,
            logs = dbPack.fourth,
            catalog = repository.referenceCatalog,
            selectedRemoteDevice = remotePack.first,
            remoteFirmwares = remotePack.second,
            isLoadingRemote = remotePack.third,
            remoteError = remotePack.fourth,
            downloadProgress = overlayPack.first,
            extractProgress = overlayPack.second,
            inspectionReport = overlayPack.third,
            showMissingRuntimeDialog = overlayPack.fourth,
            bootSteps = transientPack.first,
            isImporting = transientPack.second,
            isScanningHardware = transientPack.third,
            snackbarMessage = transientPack.fourth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SjivoUiState(catalog = repository.referenceCatalog)
    )

    init {
        viewModelScope.launch {
            val tel = HostHardwareInspector.inspect(getApplication())
            val runtime = NativeRuntimeManager.inspect(getApplication())
            _telemetry.value = tel
            _runtimeReport.value = runtime
            repository.ensureSeeded(tel.detectedKirinProfileId)
            repository.addLog(
                "RUNTIME",
                if (runtime.canBootRealIos) LogLevel.OK else LogLevel.WARN,
                runtime.blockerSummary
            )
            fetchRemoteFirmwares(IpswApiClient.supportedDevices.first())
        }
    }

    fun selectTab(tab: NavTab) {
        _selectedTab.value = tab
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    fun dismissInspectionReport() {
        _inspectionReport.value = null
    }

    fun dismissMissingRuntimeDialog() {
        _showMissingRuntimeDialog.value = false
    }

    fun refreshHardwareScan() {
        viewModelScope.launch {
            _isScanning.value = true
            delay(350)
            val tel = HostHardwareInspector.inspect(getApplication())
            val runtime = NativeRuntimeManager.inspect(getApplication())
            _telemetry.value = tel
            _runtimeReport.value = runtime
            repository.addLog(
                "PROBE",
                LogLevel.OK,
                "Skanowanie hosta: ${tel.socLabel} · RAM ${tel.availableRamMb}/${tel.totalRamMb} MB · ${tel.vulkanVersionLabel} · KVM=${if (tel.kvmAccessible) "RW" else if (tel.kvmNodeExists) "LOCKED" else "NONE"}"
            )
            repository.addLog(
                "RUNTIME",
                if (runtime.canBootRealIos) LogLevel.OK else LogLevel.WARN,
                runtime.blockerSummary
            )
            _snackbar.value = "Zaktualizowano telemetrię i status binariów sjikernel"
            _isScanning.value = false
        }
    }

    fun fetchRemoteFirmwares(device: RemoteIpswDevice) {
        _selectedRemoteDevice.value = device
        viewModelScope.launch {
            _isLoadingRemote.value = true
            _remoteError.value = null
            val res = IpswApiClient.fetchFirmwares(device.identifier)
            _isLoadingRemote.value = false
            res.onSuccess { list ->
                _remoteFirmwares.value = list
                repository.addLog("IPSW-API", LogLevel.OK, "Pobrano katalog api.ipsw.me dla ${device.name} (${list.size} wersji).")
            }.onFailure { err ->
                _remoteError.value = err.localizedMessage ?: "Błąd połączenia z api.ipsw.me"
                repository.addLog("IPSW-API", LogLevel.WARN, "Nie udało się pobrać listy z api.ipsw.me: ${err.message}")
            }
        }
    }

    fun downloadRemoteIpsw(firmware: RemoteIpswFirmware) {
        if (downloadJob?.isActive == true) {
            _snackbar.value = "Trwa już inne pobieranie IPSW"
            return
        }
        val target = BootTarget.fromId(uiState.value.settings.bootTargetId)
        if (!IpswApiClient.isSupportedFirmware(firmware) ||
            !firmware.deviceIdentifier.equals(target.appleModel, ignoreCase = true)) {
            viewModelScope.launch {
                repository.addLog("DOWNLOAD", LogLevel.ERROR,
                    "Zablokowano pobieranie: ${firmware.deviceIdentifier} ${firmware.version} (${firmware.buildId}) nie pasuje do celu ${target.label}.")
            }
            _snackbar.value = "Zablokowano: wybrany cel to ${target.label} — zmień cel lub pobierz pasujący IPSW"
            return
        }
        downloadJob = viewModelScope.launch {
            val key = "${firmware.deviceIdentifier}_${firmware.buildId}"
            repository.addLog("DOWNLOAD", LogLevel.INFO, "Start pobierania iOS ${firmware.version} (${firmware.buildId}) z Apple CDN…")
            _downloadProgress.value = DownloadProgress(
                firmwareId = key,
                downloadedBytes = 0L,
                totalBytes = firmware.fileSizeBytes,
                bytesPerSecond = 0L,
                stageLabel = "Łączenie z Apple CDN…"
            )
            val result = IpswApiClient.downloadIpsw(
                context = getApplication(),
                firmware = firmware,
                onProgress = { progress -> _downloadProgress.value = progress }
            )
            _downloadProgress.value = null
            result.onSuccess { file ->
                repository.registerDownloadedIpsw(file, firmware)
                _snackbar.value = "Pobrano i zweryfikowano: ${file.name}"
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) return@onFailure
                repository.addLog("DOWNLOAD", LogLevel.ERROR, "Błąd pobierania IPSW: ${err.message}")
                _snackbar.value = "Błąd pobierania: ${err.localizedMessage ?: "przerwano"}"
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        _downloadProgress.value = null
        viewModelScope.launch {
            repository.addLog("DOWNLOAD", LogLevel.WARN, "Anulowano pobieranie obrazu IPSW.")
        }
        _snackbar.value = "Anulowano pobieranie IPSW"
    }

    fun selectBootTarget(target: BootTarget) {
        val current = uiState.value.settings
        val image = uiState.value.images.firstOrNull { it.kind == FirmwareKind.IPSW.name && it.prepStatus == "READY" }
            ?: uiState.value.images.firstOrNull { it.kind == FirmwareKind.IPSW.name }
        if (!target.matchesImage(image)) {
            _snackbar.value = "Zablokowano: ${target.label} wymaga innego obrazu IPSW (${target.whitelistSize} B)"
            return
        }
        val am = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo(); am.getMemoryInfo(mem)
        val totalRamMb = (mem.totalMem / (1024L * 1024L)).toInt()
        if (!target.isSupportedByHost(totalRamMb)) {
            _snackbar.value = "Zablokowano: ${target.label} wymaga więcej RAM niż ma to urządzenie"
            return
        }
        viewModelScope.launch {
            repository.saveSettings(current.copy(bootTargetId = target.id))
            repository.addLog("BOOT-TARGET", LogLevel.OK, "Wybrano cel bootowania: ${target.label} (${target.appleModel})")
            _snackbar.value = "Wybrano: ${target.label}"
        }
    }

    fun activateProfile(profile: VmProfileEntity) {
        viewModelScope.launch {
            val current = uiState.value.settings
            repository.saveSettings(
                current.copy(
                    activeProfileId = profile.id,
                    refreshRateMode = profile.refreshRateMode,
                    renderScaleMode = profile.renderScaleMode
                )
            )
            repository.addLog(
                "KIRIN",
                LogLevel.OK,
                "Aktywowano profil ${profile.name} (${profile.socName} · ${profile.gpuName})"
            )
            _snackbar.value = "Aktywowano profil: ${profile.name}"
        }
    }

    fun updateActiveProfile(transform: (VmProfileEntity) -> VmProfileEntity) {
        val current = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            repository.upsertProfile(transform(current))
        }
    }

    fun updateExecutionMode(mode: ExecutionMode) {
        updateActiveProfile { it.copy(executionMode = mode.name) }
        viewModelScope.launch {
            repository.addLog("HYPERV", LogLevel.INFO, "Tryb wykonania zmieniono na: ${mode.title}")
        }
    }

    fun updateGpuBackend(backend: GpuBackend) {
        updateActiveProfile { it.copy(gpuBackend = backend.name) }
        viewModelScope.launch {
            repository.addLog("VGPU", LogLevel.INFO, "Potok graficzny ustawiono na: ${backend.title}")
        }
    }

    fun updateThermalProfile(profile: ThermalProfile) {
        updateActiveProfile { it.copy(thermalProfile = profile.name) }
    }

    fun updateAllocatedRam(ramMb: Int) {
        updateActiveProfile { it.copy(allocatedRamMb = ramMb) }
    }

    fun applyPerformancePreset(preset: PerformancePreset) {
        viewModelScope.launch {
            val tel = _telemetry.value ?: uiState.value.telemetry
            val profiles = uiState.value.profiles
            val currentSettings = uiState.value.settings
            val active = uiState.value.activeProfile
            val totalRam = tel?.totalRamMb ?: 8192
            val maxHz = tel?.maxRefreshRateHz ?: 120
            val vulkanOk = tel?.vulkanSupported ?: true
            val isKirinHost = active?.isKirinOptimized == true && tel?.detectedKirinProfileId == active.id

            val targetProfileBase = when (preset) {
                PerformancePreset.FLAGSHIP_PERFORMANCE -> {
                    if (isKirinHost && active != null) active
                    else profiles.firstOrNull { it.id == PROFILE_FLAGSHIP_ANDROID } ?: active
                }
                PerformancePreset.LOW_END_LITE -> {
                    profiles.firstOrNull { it.id == PROFILE_LOW_END_ANDROID } ?: active
                }
                PerformancePreset.BALANCED -> {
                    val detected = tel?.detectedKirinProfileId?.let { id ->
                        profiles.firstOrNull { it.id == id }
                    }
                    detected ?: profiles.firstOrNull { it.id == HostHardwareInspector.PROFILE_UNIVERSAL } ?: active
                }
            } ?: return@launch

            val ramMb = preset.computeRamMb(totalRam)
            val hzMode = when (preset) {
                PerformancePreset.FLAGSHIP_PERFORMANCE -> when {
                    maxHz >= 120 -> RefreshRateMode.HZ_120
                    maxHz >= 90 -> RefreshRateMode.HZ_90
                    else -> RefreshRateMode.HZ_60
                }
                PerformancePreset.BALANCED -> if (maxHz >= 90) RefreshRateMode.HZ_90 else RefreshRateMode.HZ_60
                PerformancePreset.LOW_END_LITE -> RefreshRateMode.HZ_60
            }
            val scaleMode = when (preset) {
                PerformancePreset.FLAGSHIP_PERFORMANCE -> RenderScaleMode.SCALE_3X
                PerformancePreset.BALANCED -> RenderScaleMode.AUTO
                PerformancePreset.LOW_END_LITE -> RenderScaleMode.SCALE_2X
            }
            val thermal = when (preset) {
                PerformancePreset.FLAGSHIP_PERFORMANCE -> ThermalProfile.PERFORMANCE
                PerformancePreset.BALANCED -> ThermalProfile.BALANCED
                PerformancePreset.LOW_END_LITE -> ThermalProfile.ECO
            }
            val execMode = when (preset) {
                PerformancePreset.FLAGSHIP_PERFORMANCE -> ExecutionMode.NATIVE_SECCOMP
                PerformancePreset.BALANCED -> if (targetProfileBase.isKirinOptimized) ExecutionMode.NATIVE_SECCOMP else ExecutionMode.NATIVE_SECCOMP
                PerformancePreset.LOW_END_LITE -> ExecutionMode.NATIVE_SECCOMP
            }
            val gpuBackend = when {
                !vulkanOk -> GpuBackend.SOFTWARE_CPU
                targetProfileBase.isKirinOptimized -> GpuBackend.MALI_VULKAN_DIRECT
                else -> GpuBackend.METAL_TO_VULKAN
            }

            val updatedProfile = targetProfileBase.copy(
                allocatedRamMb = ramMb,
                executionMode = execMode.name,
                gpuBackend = gpuBackend.name,
                refreshRateMode = hzMode.name,
                renderScaleMode = scaleMode.name,
                thermalProfile = thermal.name,
                enableEl2Stage2 = preset == PerformancePreset.FLAGSHIP_PERFORMANCE,
                enableAfbcCompression = targetProfileBase.isKirinOptimized,
                enableVulkanAsync = vulkanOk,
                enableAudioBridge = true,
                enableSensorBridge = preset != PerformancePreset.LOW_END_LITE
            )

            repository.upsertProfile(updatedProfile)
            repository.saveSettings(
                currentSettings.copy(
                    activeProfileId = updatedProfile.id,
                    refreshRateMode = hzMode.name,
                    renderScaleMode = scaleMode.name
                )
            )
            val isPl = com.example.data.AppLanguageManager.resolveCode(
                com.example.data.AppLanguageManager.load(getApplication())
            ) == "pl"
            val label = preset.localizedTitle(isPl)
            repository.addLog(
                "PERF",
                LogLevel.OK,
                "Tryb wydajności: $label · RAM=$ramMb MB · ${hzMode.label} · ${scaleMode.label} · ${execMode.shortLabel} · ${gpuBackend.shortLabel}"
            )
            _snackbar.value = if (isPl) {
                "Aktywowano: $label ($ramMb MB · ${hzMode.label})"
            } else {
                "Applied: $label ($ramMb MB · ${hzMode.label})"
            }
        }
    }

    fun createCustomProfile(
        name: String,
        deviceModel: String,
        socName: String,
        ramMb: Int,
        executionMode: ExecutionMode,
        gpuBackend: GpuBackend,
        refreshRate: RefreshRateMode,
        isKirin: Boolean
    ) {
        viewModelScope.launch {
            val cleanName = name.trim().ifBlank { "Profil użytkownika" }
            val entity = VmProfileEntity(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                deviceModel = deviceModel.trim().ifBlank { "Konfiguracja niestandardowa" },
                socName = socName.trim().ifBlank { "ARM64 SoC" },
                architectureNote = "ARMv8-A · profil użytkownika",
                processNode = if (isKirin) "Kirin 5/7 nm" else "Niestandardowy",
                gpuName = if (isKirin) "ARM Mali Vulkan" else "Vulkan GPU",
                npuName = if (isKirin) "Da Vinci NPU" else "—",
                clusterTopology = "Konfiguracja ręczna big.LITTLE",
                primeCoreCount = 1,
                perfCoreCount = 3,
                effCoreCount = 4,
                recommendedRamMb = ramMb,
                allocatedRamMb = ramMb,
                coreMask = "Auto",
                executionMode = executionMode.name,
                gpuBackend = gpuBackend.name,
                refreshRateMode = refreshRate.name,
                renderScaleMode = RenderScaleMode.AUTO.name,
                thermalProfile = ThermalProfile.BALANCED.name,
                enableEl2Stage2 = executionMode != ExecutionMode.NATIVE_SECCOMP,
                enableAfbcCompression = isKirin,
                enableVulkanAsync = true,
                enableAudioBridge = true,
                enableSensorBridge = true,
                isBuiltIn = false,
                isKirinOptimized = isKirin,
                modelCodes = deviceModel,
                driverNotes = "Profil utworzony przez użytkownika dla środowiska SjivoOS v0.1 beta."
            )
            repository.upsertProfile(entity)
            activateProfile(entity)
        }
    }

    fun deleteCustomProfile(profile: VmProfileEntity) {
        if (profile.isBuiltIn) return
        viewModelScope.launch {
            repository.deleteCustomProfile(profile.id)
            if (uiState.value.settings.activeProfileId == profile.id) {
                repository.saveSettings(
                    uiState.value.settings.copy(activeProfileId = HostHardwareInspector.PROFILE_P50_PRO)
                )
            }
            _snackbar.value = "Usunięto profil: ${profile.name}"
        }
    }

    fun importPackage(uri: Uri, kind: FirmwareKind) {
        viewModelScope.launch {
            _isImporting.value = true
            _downloadProgress.value = DownloadProgress(
                firmwareId = "ipa_import",
                downloadedBytes = 0L,
                totalBytes = 100L,
                bytesPerSecond = 0L,
                stageLabel = "Rozpakowywanie i kolejkowanie pakietu IPA (Payload/)…"
            )
            val result = repository.importLocalPackage(uri, kind)
            _isImporting.value = false
            _downloadProgress.value = null
            result.onSuccess { entity ->
                if (entity.kind == FirmwareKind.IPSW.name && !FwprepRunner.isCompatibleLocalImage(entity)) {
                    repository.deleteImage(entity.id)
                    repository.addLog("IMPORT", LogLevel.ERROR,
                        "Zablokowano nieobsługiwany lokalny IPSW: ${entity.displayName} (${entity.sizeBytes} B).")
                    _snackbar.value = "Zablokowano: IPSW nie pasuje do wbudowanego libfwprep.so"
                    return@onSuccess
                }
                repository.addLog("IPA", LogLevel.OK, "Zainstalowano pakiet IPA: ${entity.displayName}. Uruchamiam iOS automatycznie…")
                _snackbar.value = "Zainstalowano IPA: ${entity.displayName}. Uruchamiam iOS…"
                delay(600L)
                attemptRealIosBoot()
            }.onFailure { err ->
                repository.addLog("IMPORT", LogLevel.ERROR, "Błąd importu ${kind.name}: ${err.message}")
                _snackbar.value = "Nie udało się odczytać pliku: ${err.localizedMessage ?: "nieznany błąd"}"
            }
        }
    }

    fun prepareImage(image: FirmwareImageEntity) {
        viewModelScope.launch {
            if (image.kind == FirmwareKind.IPSW.name) {
                val res = repository.inspectImageReal(image)
                res.onSuccess { report ->
                    _inspectionReport.value = report
                }.onFailure { err ->
                    _snackbar.value = "Błąd inspekcji ZIP: ${err.localizedMessage ?: "nieznany błąd"}"
                }
            } else {
                val currentEngine = uiState.value.settings.engineType
                if (currentEngine == com.example.data.EngineType.ASOFT.name) {
                    val result = com.example.data.asoft.AsoftRuntimeManager.installIpaToAsoftEngine(
                        getApplication(),
                        android.net.Uri.parse(image.sourceUri),
                        image.displayName,
                        onLog = { level, msg ->
                            viewModelScope.launch { repository.addLog("ASOFT", level, msg) }
                        }
                    )
                    result.onSuccess { appId ->
                        _snackbar.value = "IPA zainstalowane w silniku ASoft Subsystem ($appId)."
                    }.onFailure { err ->
                        _snackbar.value = "Błąd instalacji IPA w ASoft: ${err.localizedMessage}"
                    }
                } else {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            dev.idroid.panel.IpaInstaller.queue(
                                getApplication(),
                                File(getApplication<Application>().filesDir, "sjivoos"),
                                android.net.Uri.parse(image.sourceUri),
                                image.displayName
                            )
                        }
                    }.onSuccess {
                        repository.addLog("IPA", LogLevel.OK, "${image.displayName} w kolejce instalacji iDroid.")
                        _snackbar.value = "IPA dodane do kolejki iDroid. Uruchom iOS."
                    }.onFailure {
                        repository.addLog("IPA", LogLevel.ERROR, "IPA: ${it.message}")
                        _snackbar.value = "Nie zainstalowano IPA: ${it.message}"
                    }
                }
            }
        }
    }

    fun extractRootfsFromImage(image: FirmwareImageEntity) {
        if (extractJob?.isActive == true) {
            _snackbar.value = "Trwa już wypakowywanie innego obrazu IPSW"
            return
        }
        if (image.kind != FirmwareKind.IPSW.name) {
            _snackbar.value = "Rozpakowanie rootfs dotyczy wyłącznie plików .ipsw"
            return
        }
        ExtractionService.start(getApplication())
        val app = getApplication<Application>()
        extractJob = extractScope.launch {
            val runtime = NativeRuntimeManager.inspect(getApplication())
            _runtimeReport.value = runtime
            if (!runtime.allBinariesPresent) {
                repository.addLog("FWPREP", LogLevel.WARN, runtime.blockerSummary)
                _showMissingRuntimeDialog.value = true
                return@launch
            }
            val model = FwprepRunner.detectDeviceModel(image)
            _extractProgress.value = FwprepProgress(
                imageId = image.id,
                stepKey = "init",
                stepLabel = "Przygotowanie libfwprep.so ($model)…",
                stepIndex = 0,
                totalSteps = 5,
                fraction = 0.02f,
                detail = "Otwieranie deskryptora pliku IPSW…"
            )
            val result = FwprepRunner.extractAndPrepareRootfs(
                context = getApplication(),
                image = image,
                onProgress = { progress -> _extractProgress.value = progress },
                onLog = { level, msg ->
                    extractScope.launch { repository.addLog("FWPREP", level, msg) }
                }
            )
            _extractProgress.value = null
            result.onSuccess { rootfsDir ->
                repository.markRootfsReady(image.id, image.displayName, rootfsDir.absolutePath)
                _runtimeReport.value = NativeRuntimeManager.inspect(getApplication())
                _snackbar.value = "Rootfs gotowy! Możesz uruchomić iOS."
            }.onFailure { err ->
                if (err is CancellationException) return@onFailure
                repository.addLog("FWPREP", LogLevel.ERROR, "Błąd fwprep: ${err.message}")
                _snackbar.value = "Błąd rozpakowywania: ${err.localizedMessage ?: "przerwano"}"
            }
        }.also { job ->
            job.invokeOnCompletion { ExtractionService.stop(app) }
        }
    }

    fun cancelExtraction() {
        FwprepRunner.cancelCurrent()
        extractJob?.cancel()
        _extractProgress.value = null
        viewModelScope.launch {
            repository.addLog("FWPREP", LogLevel.WARN, "Anulowano rozpakowywanie rootfs z obrazu IPSW.")
        }
        _snackbar.value = "Anulowano rozpakowywanie IPSW"
    }

    fun deleteImage(image: FirmwareImageEntity) {
        viewModelScope.launch {
            repository.deleteImage(image.id)
            _snackbar.value = "Usunięto: ${image.displayName}"
        }
    }

    fun updateSettings(transform: (SjivoSettingsEntity) -> SjivoSettingsEntity) {
        viewModelScope.launch {
            val updated = transform(uiState.value.settings)
            repository.saveSettings(updated)
            if (updated.refreshRateMode != uiState.value.settings.refreshRateMode ||
                updated.renderScaleMode != uiState.value.settings.renderScaleMode
            ) {
                uiState.value.activeProfile?.let { profile ->
                    repository.upsertProfile(
                        profile.copy(
                            refreshRateMode = updated.refreshRateMode,
                            renderScaleMode = updated.renderScaleMode
                        )
                    )
                }
            }
        }
    }

    fun updateThemePreference(pref: ThemePreference) {
        updateSettings { it.copy(themePreference = pref.name) }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            _snackbar.value = "Wyczyszczono dziennik sjikernel"
        }
    }

    fun logScreenshotEvent() {
        viewModelScope.launch {
            repository.addLog("CAPTURE", LogLevel.OK, "Zapisano zdarzenie zrzutu ekranu sesji SjivoOS.")
            _snackbar.value = "Zapisano zrzut sesji w dzienniku"
        }
    }

    /**
     * Strictly real iOS boot attempt: checks actual native libikernel.so, libfwprep.so,
     * libreims_vgpu.so, and unpacked iOS /sbin/launchd rootfs. Never fakes running real iOS.
     */
    private var realBootJob: kotlinx.coroutines.Job? = null

    fun attemptRealIosBoot() {
        // Tylko jeden start naraz: drugi zabijał procesy pierwszego
        if (realBootJob?.isActive == true) return
        realBootJob = viewModelScope.launch {
            val runtime = NativeRuntimeManager.inspect(getApplication())
            _runtimeReport.value = runtime
            if (!runtime.canBootRealIos) {
                repository.addLog("BOOT-REAL", LogLevel.WARN, runtime.blockerSummary)
                _showMissingRuntimeDialog.value = true
                return@launch
            }
            _snackbar.value = "Uruchamianie iOS…"
            stopNativeProcesses()
            val result = withContext(Dispatchers.IO) {
                NativeRuntimeManager.tryStartRealKernelProcess(
                    context = getApplication(),
                    profile = uiState.value.activeProfile,
                    onLog = { level, msg ->
                        viewModelScope.launch { repository.addLog("IKERNEL", level, msg) }
                    },
                    settings = uiState.value.settings
                )
            }
            result.onSuccess { handles ->
                activeGpuProcess = handles.gpuHostProcess
                activeKernelProcess = handles.kernelProcess
                _realSession.value = RealSessionInfo(
                    kind = SessionKind.REAL_IOS,
                    panelSocket = handles.panelSocket,
                    useGpuDisplayLink = handles.useGpuDisplayLink,
                    panelWidth = handles.panelWidth,
                    panelHeight = handles.panelHeight,
                    refreshHz = handles.refreshHz,
                    driverLabel = handles.driverLabel
                )
                _sessionPhase.value = SessionPhase.RUNNING
                repository.addLog(
                    "IKERNEL",
                    LogLevel.OK,
                    "Uruchomiono realny iOS: ${handles.driverLabel}, GPU DisplayLink=${handles.useGpuDisplayLink}, panel=${handles.panelWidth}x${handles.panelHeight}@${handles.refreshHz}Hz (${handles.panelSocket})."
                )
                _snackbar.value = "Uruchomiono prawdziwy iOS (${handles.driverLabel})"
                startKernelLogPump(handles.kernelProcess)
            }.onFailure { err ->
                repository.addLog("BOOT-REAL", LogLevel.ERROR, "Nie można uruchomić iOS: ${err.message}")
                _showMissingRuntimeDialog.value = true
            }
        }
    }

    private fun startKernelLogPump(process: Process) {
        kernelLogJob?.cancel()
        kernelLogJob = viewModelScope.launch(Dispatchers.IO) {
            val logFile = File(getApplication<Application>().filesDir, "sjivoos/ikernel.log")
            runCatching { logFile.parentFile?.mkdirs() }
            var lastLine = ""
            runCatching {
                FileOutputStream(logFile, false).bufferedWriter().use { fileOut ->
                    BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                        while (isActive) {
                            val line = reader.readLine() ?: break
                            val trimmed = line.trim()
                            if (trimmed.isNotEmpty()) {
                                lastLine = trimmed.take(240)
                                fileOut.write(trimmed)
                                fileOut.newLine()
                                fileOut.flush()
                                repository.addLog("IKERNEL", LogLevel.INFO, trimmed.take(300))
                            }
                        }
                    }
                }
            }
            val code = runCatching { process.waitFor() }.getOrNull()
            if (code != null && activeKernelProcess === process) {
                val detail = if (lastLine.isNotEmpty()) " Ostatnia linia: $lastLine" else ""
                repository.addLog(
                    "IKERNEL",
                    if (code == 0) LogLevel.OK else LogLevel.ERROR,
                    "Proces libikernel.so zakończył się kodem $code.$detail"
                )
                if (code != 0) {
                    activeGpuProcess?.let { proc ->
                        runCatching { if (proc.isAlive) proc.destroy() }
                    }
                    activeGpuProcess = null
                }
                stopSession()
            }
        }
    }

    private fun stopNativeProcesses() {
        kernelLogJob?.cancel()
        kernelLogJob = null
        activeKernelProcess?.let { proc ->
            runCatching { if (proc.isAlive) proc.destroy() }
        }
        activeKernelProcess = null
        activeGpuProcess?.let { proc ->
            runCatching { if (proc.isAlive) proc.destroy() }
        }
        activeGpuProcess = null
    }

    /**
     * Explicit interactive UI preview session (clearly marked as preview, never disguised as real iOS).
     */
    fun startSession() {
        bootJob?.cancel()
        val tel = _telemetry.value ?: HostHardwareInspector.inspect(getApplication()).also { _telemetry.value = it }
        val runtime = _runtimeReport.value ?: NativeRuntimeManager.inspect(getApplication()).also { _runtimeReport.value = it }
        val profile = uiState.value.activeProfile
        val hasIpsw = uiState.value.images.any { it.kind == FirmwareKind.IPSW.name }
        val mode = runCatching { ExecutionMode.valueOf(profile?.executionMode ?: ExecutionMode.NATIVE_SECCOMP.name) }
            .getOrDefault(ExecutionMode.NATIVE_SECCOMP)
        val gpu = runCatching { GpuBackend.valueOf(profile?.gpuBackend ?: GpuBackend.MALI_VULKAN_DIRECT.name) }
            .getOrDefault(GpuBackend.MALI_VULKAN_DIRECT)

        val initialSteps = listOf(
            BootStep(
                id = "cpu",
                title = "Weryfikacja CPU & ABI ARM64",
                detail = "${tel.socLabel} · ${tel.primaryAbi} (${tel.cpuCores} rdzeni)",
                completed = false,
                status = if (tel.isArm64) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            BootStep(
                id = "native_bins",
                title = "Binaria natywne (libikernel.so / fwprep)",
                detail = if (runtime.allBinariesPresent) "Obecne w APK" else "Brak w APK — otwieram podgląd UI",
                completed = false,
                status = if (runtime.allBinariesPresent) ProbeStatus.PASS else ProbeStatus.WARN
            ),
            BootStep(
                id = "gpu",
                title = "Sonda potoku ${gpu.shortLabel}",
                detail = "${tel.vulkanVersionLabel} · ${profile?.gpuName ?: "Vulkan GPU"}",
                completed = false,
                status = if (tel.vulkanSupported) ProbeStatus.PASS else ProbeStatus.FAIL
            ),
            BootStep(
                id = "ipsw",
                title = "Stan obrazu IPSW / rootfs",
                detail = if (runtime.hasPreparedRootfs) "Znaleziono /sbin/launchd" else if (hasIpsw) "IPSW obecny (wymaga fwprep)" else "Brak pliku IPSW",
                completed = false,
                status = if (runtime.hasPreparedRootfs) ProbeStatus.PASS else ProbeStatus.WARN
            )
        )

        _bootSteps.value = initialSteps
        _realSession.value = RealSessionInfo(kind = SessionKind.UI_PREVIEW)
        _sessionPhase.value = SessionPhase.BOOTING

        bootJob = viewModelScope.launch {
            repository.addLog("PREVIEW", LogLevel.INFO, "Uruchamianie podglądu interfejsu SjivoOS [${profile?.name ?: "Default"} / ${mode.shortLabel}]")
            for (i in initialSteps.indices) {
                delay(320)
                val updated = _bootSteps.value.toMutableList()
                updated[i] = updated[i].copy(completed = true)
                _bootSteps.value = updated
            }
            delay(280)
            _sessionPhase.value = SessionPhase.RUNNING
        }
    }

    fun stopSession() {
        bootJob?.cancel()
        stopNativeProcesses()
        _realSession.value = RealSessionInfo(kind = SessionKind.NONE)
        _sessionPhase.value = SessionPhase.IDLE
        viewModelScope.launch {
            repository.addLog("SESSION", LogLevel.INFO, "Zakończono sesję SjivoOS — powrót do panelu hosta.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopNativeProcesses()
        downloadJob?.cancel()
    }

    private data class RealSessionInfo(
        val kind: SessionKind = SessionKind.NONE,
        val panelSocket: String = "",
        val useGpuDisplayLink: Boolean = false,
        val panelWidth: Int = 1170,
        val panelHeight: Int = 2532,
        val refreshHz: Int = 60,
        val driverLabel: String = "CPU Fallback"
    )

    private data class NavPack(
        val tab: NavTab,
        val telemetry: HostTelemetry?,
        val runtimeReport: NativeRuntimeReport?,
        val sessionPhase: SessionPhase,
        val realSession: RealSessionInfo
    )

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
