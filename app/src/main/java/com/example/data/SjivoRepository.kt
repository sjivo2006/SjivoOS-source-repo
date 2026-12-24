package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

class SjivoRepository(
    private val context: Context,
    private val db: SjivoDatabase
) {
    val profilesFlow: Flow<List<VmProfileEntity>> = db.profileDao().observeAll()
    val imagesFlow: Flow<List<FirmwareImageEntity>> = db.firmwareDao().observeAll()
    val settingsFlow: Flow<SjivoSettingsEntity?> = db.settingsDao().observe()
    val logsFlow: Flow<List<KernelLogEntity>> = db.logDao().observeLatest()

    val referenceCatalog: List<CatalogFirmware> = listOf(
        CatalogFirmware(
            id = "ios_27_2_1",
            name = "iOS 27.2.1 (Domyślny · najbardziej kompletny)",
            iosVersion = "iOS 27.2.1",
            buildId = "24B156",
            targetDevice = "iPhone 14 (iPhone14,7)",
            sizeLabel = "11 GB · wym. 50 GB",
            recommendedFor = "Huawei P50 Pro (Kirin 9000) / P40 Pro (Kirin 990 5G)",
            officialUrlHint = "Apple CDN / api.ipsw.me"
        ),
        CatalogFirmware(
            id = "ios_26_6_2",
            name = "iOS 26.6.2 (vphone600 · Metal2Vulkan Preview)",
            iosVersion = "iOS 26.6.2",
            buildId = "23G112",
            targetDevice = "iPhone 14 Pro (iPhone15,2)",
            sizeLabel = "9.8 GB · wym. 45 GB",
            recommendedFor = "Kody GPU Adreno/Mali · Liquid Glass UI · 2×/3×",
            officialUrlHint = "Apple CDN / api.ipsw.me"
        ),
        CatalogFirmware(
            id = "ios_16_7",
            name = "iOS 16.7 (Lekki tryb EL0 · wysoka wydajność)",
            iosVersion = "iOS 16.7",
            buildId = "20H392",
            targetDevice = "iPhone 13 (iPhone14,5)",
            sizeLabel = "6.2 GB · wym. 30 GB",
            recommendedFor = "Słabsze smartfony ARM64 · szybki start bez narzutu GPU",
            officialUrlHint = "Apple CDN / api.ipsw.me"
        ),
        CatalogFirmware(
            id = "ipados_27_2_1",
            name = "iPadOS 27.2.1 (Wspierany)",
            iosVersion = "iPadOS 27.2.1",
            buildId = "—",
            targetDevice = "iPad mini (6. gen)",
            sizeLabel = "10.5 GB · wym. 50 GB",
            recommendedFor = "Tablety / szerokie ekrany ARM64",
            officialUrlHint = "Apple CDN"
        ),
        CatalogFirmware(
            id = "macos_27_2_1",
            name = "macOS 27.2.1 (Eksperymentalny)",
            iosVersion = "macOS 27.2.1",
            buildId = "—",
            targetDevice = "MacBook Air (M1)",
            sizeLabel = "14 GB · wym. 65 GB",
            recommendedFor = "Logowanie: darwin / darwin · brak mostka Bluetooth",
            officialUrlHint = "Apple CDN"
        ),
        CatalogFirmware(
            id = "watchos_27_2",
            name = "watchOS 27.2 (Eksperymentalny)",
            iosVersion = "watchOS 27.2",
            buildId = "—",
            targetDevice = "Apple Watch Series 9",
            sizeLabel = "5 GB · wym. 24 GB",
            recommendedFor = "Testy ARM64",
            officialUrlHint = "Apple CDN"
        ),
        CatalogFirmware(
            id = "tvos_27_3",
            name = "tvOS 27.3 (Eksperymentalny)",
            iosVersion = "tvOS 27.3",
            buildId = "—",
            targetDevice = "Apple TV 4K",
            sizeLabel = "5 GB · wym. 26 GB",
            recommendedFor = "Testy ARM64 / HDMI",
            officialUrlHint = "Apple CDN"
        ),
        CatalogFirmware(
            id = "homeview_27_3",
            name = "HomeView Software 27.3 (Eksperymentalny)",
            iosVersion = "HomeView 27.3",
            buildId = "—",
            targetDevice = "Apple HomeView",
            sizeLabel = "7.4 GB · wym. 29 GB",
            recommendedFor = "Testy ARM64",
            officialUrlHint = "Apple CDN"
        )
    )

    suspend fun ensureSeeded(detectedProfileId: String?) {
        db.profileDao().insertAllIgnore(defaultProfiles())
        val compat = DeviceCompatibilityChecker.analyzeDevice()
        addLog("PREFLIGHT", if (compat.isSupported) LogLevel.OK else LogLevel.ERROR,
            "Analiza urządzenia: ${compat.deviceModelName} · ${compat.architecture} · API ${compat.androidVersion} · " +
                if (compat.isSupported) "WSPIERANE (ARM64)" else compat.warningMessage.orEmpty())
        val protected = SystemPermissionManager.missingProtectedPermissions(context)
        if (protected.isNotEmpty()) {
            addLog("PERMISSIONS", LogLevel.WARN,
                "Uprawnienia systemowe wymagające ADB/root: ${protected.joinToString(", ")}.\n" +
                    SystemPermissionManager.adbGrantCommands(context))
        }
        val scannedFiles = IpswStorageManager.scanAllIpswFiles(context)
        scannedFiles.forEach { file ->
            val size = file.length()
            val matched = FwprepRunner.matchTargetBySize(size)
            if (matched != null) {
                val entity = FirmwareImageEntity(
                    id = "ipsw_public_${matched.model}_${matched.buildId}",
                    displayName = file.name,
                    kind = FirmwareKind.IPSW.name,
                    sizeBytes = size,
                    sha256 = "public_storage",
                    bundleOrIosVersion = "${matched.displayName} (${matched.version} ${matched.buildId})",
                    sourceUri = file.absolutePath,
                    prepStatus = "Znaleziono w folderze publicznym",
                    importedAtMs = file.lastModified(),
                    detailSummary = "Plik przechowywany w widocznym folderze (Pamięć telefonu lub MicroSD)"
                )
                db.firmwareDao().upsert(entity)
            }
        }
        val existingSettings = db.settingsDao().get()
        if (existingSettings == null) {
            val initialProfile = detectedProfileId ?: HostHardwareInspector.PROFILE_P50_PRO
            val optimalGpu = HostHardwareInspector.detectOptimalGpuMode()
            db.settingsDao().upsert(SjivoSettingsEntity(activeProfileId = initialProfile, gpuDriverMode = optimalGpu))
            addLog("BOOT", LogLevel.OK, "Automatycznie dostosowano ustawienia do urządzenia: GPU=$optimalGpu")
        }
    }

    suspend fun addLog(tag: String, level: LogLevel, message: String) {
        db.logDao().insert(
            KernelLogEntity(
                timestampMs = System.currentTimeMillis(),
                tag = tag,
                level = level.name,
                message = message
            )
        )
        if (level == LogLevel.ERROR) {
            runCatching {
                val settings = db.settingsDao().get()
                if (settings?.autoSendLogsEmail == true) {
                    val diagnostics = ErrorAnalyzer.analyzeLatestErrors(context)
                    val diagSummary = diagnostics.joinToString("\n\n") { "Typ: ${it.errorType}\nOpis: ${it.description}\nSugerowane rozwiązanie: ${it.suggestedFix}" }
                    val logs = db.logDao().getLatest(50).reversed().joinToString("\n") { "[${it.tag}/${it.level}] ${it.message}" }
                    val fullBody = "=== AUTOMATYCZNA DIAGNOZA BŁĘDU ===\n$diagSummary\n\n=== PEŁNE LOGI ===\n$logs"
                    EmailLogReporter.sendEmail(context, settings.notificationEmail, message, fullBody)
                }
            }
        }
    }

    suspend fun clearLogs() {
        db.logDao().clearAll()
        addLog("SYS", LogLevel.INFO, "Dziennik zdarzeń sjikernel został wyczyszczony.")
    }

    suspend fun saveSettings(settings: SjivoSettingsEntity) {
        db.settingsDao().upsert(settings)
    }

    suspend fun upsertProfile(profile: VmProfileEntity) {
        db.profileDao().upsert(profile)
        addLog("PROFILE", LogLevel.OK, "Zapisano konfigurację profilu: ${profile.name}")
    }

    suspend fun deleteCustomProfile(id: String) {
        db.profileDao().deleteCustom(id)
        addLog("PROFILE", LogLevel.WARN, "Usunięto własny profil wirtualizacji ($id).")
    }

    suspend fun deleteImage(id: String) {
        db.firmwareDao().delete(id)
        addLog("FWPREP", LogLevel.WARN, "Usunięto obraz z lokalnej biblioteki.")
    }

    suspend fun markImagePrepared(id: String, name: String) {
        db.firmwareDao().updateStatus(
            id = id,
            status = "Zweryfikowany (gotowy do fwprep)",
            detail = "Struktura pakietu sprawdzona. Użyj przycisku „Wypakuj i przygotuj rootfs (fwprep)”, aby utworzyć rootfs iOS."
        )
        addLog("FWPREP", LogLevel.OK, "Zakończono weryfikację metadanych obrazu: $name")
    }

    suspend fun markRootfsReady(id: String, name: String, rootfsPath: String) {
        db.firmwareDao().updateStatus(
            id = id,
            status = "Gotowy rootfs (/sbin/launchd)",
            detail = "Rozpakowano przez libfwprep.so do $rootfsPath — gotowy do uruchomienia libikernel.so."
        )
        addLog("FWPREP", LogLevel.OK, "Rootfs z $name jest gotowy do uruchomienia ($rootfsPath).")
    }

    /**
     * Imports a real user-selected .ipsw or .ipa via Android SAF (zero broad storage permissions).
     * Computes real SHA-256 checksum (bounded safely to first 64 MB for huge multi-GB IPSW files
     * so UI remains responsive, clearly noted in summary) and scans IPA ZIP entries.
     */
    suspend fun importLocalPackage(uri: Uri, kind: FirmwareKind): Result<FirmwareImageEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var displayName = if (kind == FirmwareKind.IPSW) "firmware.ipsw" else "app.ipa"
                var sizeBytes = 0L

                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                                displayName = cursor.getString(nameIdx)
                            }
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                sizeBytes = cursor.getLong(sizeIdx)
                            }
                        }
                    }

                // Persist read permission if supported by document provider
                runCatching {
                    resolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }

                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var totalRead = 0L
                val maxHashBytes = 64L * 1024L * 1024L // 64 MB cap for large IPSWs

                resolver.openInputStream(uri)?.use { stream ->
                    while (totalRead < maxHashBytes) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        totalRead += read
                    }
                } ?: error("Nie można otworzyć strumienia pliku.")

                if (sizeBytes == 0L) sizeBytes = totalRead
                val hashHex = digest.digest().joinToString("") { "%02x".format(it) }
                val isPartialHash = sizeBytes > maxHashBytes

                var detectedBundle = if (kind == FirmwareKind.IPSW) "Obraz ARM64 IPSW" else "Niezaszyfrowane IPA"
                var zipSummary = if (isPartialHash) {
                    "SHA-256 (pierwsze 64 MB) obliczone lokalnie"
                } else {
                    "Pełna suma SHA-256 obliczona lokalnie"
                }

                if (kind == FirmwareKind.IPA) {
                    var appDirName: String? = null
                    var hasInfoPlist = false
                    var hasBuildManifest = false
                    runCatching {
                        resolver.openInputStream(uri)?.use { stream ->
                            ZipInputStream(stream).use { zis ->
                                var count = 0
                                while (count < 250) {
                                    val entry = zis.nextEntry ?: break
                                    val name = entry.name
                                    if (appDirName == null && name.startsWith("Payload/") && name.contains(".app/")) {
                                        appDirName = name.substringAfter("Payload/").substringBefore(".app/")
                                    }
                                    if (name.endsWith("Info.plist")) hasInfoPlist = true
                                    if (name.endsWith("BuildManifest.plist")) hasBuildManifest = true
                                    zis.closeEntry()
                                    count++
                                }
                            }
                        }
                    }
                    if (appDirName != null) {
                        detectedBundle = "$appDirName.app"
                    }
                    zipSummary += if (hasInfoPlist) {
                        " · Znaleziono Info.plist"
                    } else if (hasBuildManifest) {
                        " · Wykryto BuildManifest.plist"
                    } else {
                        " · Brak Info.plist w pierwszych 250 wpisach"
                    }
                }

                val entity = FirmwareImageEntity(
                    id = UUID.randomUUID().toString(),
                    displayName = displayName,
                    kind = kind.name,
                    sizeBytes = sizeBytes,
                    sha256 = hashHex,
                    bundleOrIosVersion = detectedBundle,
                    sourceUri = uri.toString(),
                    prepStatus = if (kind == FirmwareKind.IPSW) "Zaimportowano (czeka na fwprep)" else "Gotowy do inspekcji SpringBoard",
                    importedAtMs = System.currentTimeMillis(),
                    detailSummary = zipSummary
                )
                db.firmwareDao().upsert(entity)
                addLog("IMPORT", LogLevel.OK, "Zaimportowano ${kind.name}: $displayName (${hashHex.take(12)}…)")
                entity
            }
        }

    suspend fun registerDownloadedIpsw(
        file: java.io.File,
        firmware: RemoteIpswFirmware
    ): FirmwareImageEntity {
        val inspection = IpswInspector.inspectSource(context, file.absolutePath).getOrNull()
        val entity = FirmwareImageEntity(
            id = "ipsw_${firmware.deviceIdentifier}_${firmware.buildId}",
            displayName = file.name,
            kind = FirmwareKind.IPSW.name,
            sizeBytes = file.length(),
            sha256 = firmware.sha256Sum.ifBlank { firmware.sha1Sum },
            bundleOrIosVersion = "iOS ${firmware.version} (${firmware.buildId})",
            sourceUri = file.absolutePath,
            prepStatus = "Pobrano z Apple CDN (czeka na fwprep)",
            importedAtMs = System.currentTimeMillis(),
            detailSummary = inspection?.summary ?: "Zweryfikowano sumę SHA-1 z api.ipsw.me"
        )
        db.firmwareDao().upsert(entity)
        addLog("APPLE-CDN", LogLevel.OK, "Pobrano i zweryfikowano ${file.name} (${firmware.deviceIdentifier})")
        return entity
    }

    suspend fun inspectImageReal(image: FirmwareImageEntity): Result<IpswInspectionReport> {
        val result = IpswInspector.inspectSource(context, image.sourceUri)
        result.onSuccess { report ->
            db.firmwareDao().updateStatus(
                id = image.id,
                status = if (report.hasBuildManifest) "Zbadano (BuildManifest.plist OK)" else "Zbadano (brak BuildManifest)",
                detail = report.summary
            )
            addLog("FWPREP", LogLevel.OK, "Inspekcja ${image.displayName}: ${report.summary}")
        }.onFailure { err ->
            addLog("FWPREP", LogLevel.ERROR, "Błąd inspekcji ${image.displayName}: ${err.message}")
        }
        return result
    }

    private fun defaultProfiles(): List<VmProfileEntity> = listOf(
        VmProfileEntity(
            id = HostHardwareInspector.PROFILE_P50_PRO,
            name = "Huawei P50 Pro",
            deviceModel = "JAD-LX9 / JAD-AL00 / JAD-AL50",
            socName = "HiSilicon Kirin 9000",
            architectureNote = "ARMv8.2-A · EL2 sprzętowe · 64-bit",
            processNode = "5 nm EUV",
            gpuName = "ARM Mali-G78 MP24",
            npuName = "Da Vinci 2.0 (2 Big + 1 Tiny)",
            clusterTopology = "1× Cortex-A77 @ 3.13 GHz + 3× Cortex-A77 @ 2.54 GHz + 4× Cortex-A55 @ 2.05 GHz",
            primeCoreCount = 1,
            perfCoreCount = 3,
            effCoreCount = 4,
            recommendedRamMb = 4096,
            allocatedRamMb = 4096,
            coreMask = "0xFF (8 rdzeni)",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.MALI_VULKAN_DIRECT.name,
            refreshRateMode = RefreshRateMode.HZ_120.name,
            renderScaleMode = RenderScaleMode.AUTO.name,
            thermalProfile = ThermalProfile.BALANCED.name,
            enableEl2Stage2 = true,
            enableAfbcCompression = true,
            enableVulkanAsync = true,
            enableAudioBridge = true,
            enableSensorBridge = true,
            isBuiltIn = true,
            isKirinOptimized = true,
            modelCodes = "JAD-LX9, JAD-AL00, JAD-AL50, HI36A0",
            driverNotes = "Pełny profil Huawei P50 Pro (Kirin 9000 / Mali-G78 MP24, ARMv8.2-A LSE). Zgodnie z KNOWN-ISSUES.md na Mali sterownik może wymagać obejść dla VK_EXT_robustness2::nullDescriptor, logicOp oraz dualSrcBlend (np. backboardd fixed_frag_lph_cph). W razie problemów użyj Mesa PanVK (JimVulkan/mali-panvk) i wyłącz limit procesów potomnych (Phantom Process)."
        ),
        VmProfileEntity(
            id = HostHardwareInspector.PROFILE_P40_PRO,
            name = "Huawei P40 Pro",
            deviceModel = "ELS-NX9 / ELS-N04 / ELS-AN00",
            socName = "HiSilicon Kirin 990 5G",
            architectureNote = "ARMv8.2-A · EL2 sprzętowe · 64-bit",
            processNode = "7 nm+ EUV",
            gpuName = "ARM Mali-G76 MP16",
            npuName = "Da Vinci (2 Big + 1 Tiny)",
            clusterTopology = "2× Cortex-A76 @ 2.86 GHz + 2× Cortex-A76 @ 2.36 GHz + 4× Cortex-A55 @ 1.95 GHz",
            primeCoreCount = 2,
            perfCoreCount = 2,
            effCoreCount = 4,
            recommendedRamMb = 3584,
            allocatedRamMb = 3584,
            coreMask = "0xFF (8 rdzeni)",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.MALI_VULKAN_DIRECT.name,
            refreshRateMode = RefreshRateMode.HZ_90.name,
            renderScaleMode = RenderScaleMode.SCALE_2X.name,
            thermalProfile = ThermalProfile.BALANCED.name,
            enableEl2Stage2 = true,
            enableAfbcCompression = true,
            enableVulkanAsync = true,
            enableAudioBridge = true,
            enableSensorBridge = true,
            isBuiltIn = true,
            isKirinOptimized = true,
            modelCodes = "ELS-NX9, ELS-N04, ELS-AN00, ELS-TN00, HI3690",
            driverNotes = "Profil Huawei P40 Pro (Kirin 990 5G / Mali-G76 MP16, ARMv8.2-A LSE). Zalecana skala 2× i 90 Hz dla kontroli temperatur. Wymaga Android 11+ (Vulkan host) oraz jądra Linux 4.19+ (bez PAuth) lub 5.13+. Gdy sterownik Mali nie spełnia wymagań, przełącz na PanVK (JimVulkan/mali-panvk)."
        ),
        VmProfileEntity(
            id = HostHardwareInspector.PROFILE_UNIVERSAL,
            name = "Uniwersalny ARM64",
            deviceModel = "Snapdragon / Dimensity / Exynos",
            socName = "Generic AArch64 Host",
            architectureNote = "ARMv8-A / ARMv9-A · 64-bit",
            processNode = "Zmienny",
            gpuName = "Vulkan 1.1+ GPU",
            npuName = "Opcjonalne",
            clusterTopology = "Automatyczny podział klastrów big.LITTLE",
            primeCoreCount = 1,
            perfCoreCount = 3,
            effCoreCount = 4,
            recommendedRamMb = 3072,
            allocatedRamMb = 3072,
            coreMask = "Auto",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.METAL_TO_VULKAN.name,
            refreshRateMode = RefreshRateMode.AUTO.name,
            renderScaleMode = RenderScaleMode.AUTO.name,
            thermalProfile = ThermalProfile.BALANCED.name,
            enableEl2Stage2 = false,
            enableAfbcCompression = false,
            enableVulkanAsync = true,
            enableAudioBridge = true,
            enableSensorBridge = true,
            isBuiltIn = true,
            isKirinOptimized = false,
            modelCodes = "arm64-v8a",
            driverNotes = "Bezpieczny profil bazowy kompatybilny z większością smartfonów Android ARM64. Korzysta z warstwy translacji Metal2Vulkan oraz automatycznego limitu pamięci RAM."
        ),
        VmProfileEntity(
            id = PROFILE_FLAGSHIP_ANDROID,
            name = "Android Flagship (Performance)",
            deviceModel = "Snapdragon 8 Gen / Dimensity 9000+ / Exynos",
            socName = "Flagowy ARM64 (8–16 GB RAM)",
            architectureNote = "ARMv9-A / ARMv8.2-A · 64-bit · High-Perf",
            processNode = "3–4 nm",
            gpuName = "Adreno / Immortalis / Xclipse (Vulkan 1.2+)",
            npuName = "Opcjonalne",
            clusterTopology = "Pełna moc klastrów Prime + Performance (big.LITTLE)",
            primeCoreCount = 1,
            perfCoreCount = 4,
            effCoreCount = 3,
            recommendedRamMb = 5120,
            allocatedRamMb = 5120,
            coreMask = "0xFF (All Perf)",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.METAL_TO_VULKAN.name,
            refreshRateMode = RefreshRateMode.HZ_120.name,
            renderScaleMode = RenderScaleMode.SCALE_3X.name,
            thermalProfile = ThermalProfile.PERFORMANCE.name,
            enableEl2Stage2 = true,
            enableAfbcCompression = false,
            enableVulkanAsync = true,
            enableAudioBridge = true,
            enableSensorBridge = true,
            isBuiltIn = true,
            isKirinOptimized = false,
            modelCodes = "SM8550, SM8650, SM8750, MT6989, S5E9945, arm64-v8a",
            driverNotes = "Profil wydajnościowy dla zwykłych mocnych smartfonów z Androidem (bez Kirin). Ustawia 120 Hz, skalę Retina 3×, asynchroniczną kompilację shaderów Vulkan, tryb Hybrydowy EL2 + Metal2Vulkan i większą arenę RAM (bezpiecznie ograniczoną do 55% RAM hosta). Na Adreno możesz dodatkowo przetestować Turnip."
        ),
        VmProfileEntity(
            id = PROFILE_LOW_END_ANDROID,
            name = "Android Lite (Słabsze / Low-End)",
            deviceModel = "Starsze lub budżetowe Android ARM64",
            socName = "Ekonomiczny ARM64 (4–6 GB RAM)",
            architectureNote = "ARMv8-A · 64-bit · Low-Overhead",
            processNode = "6–12 nm",
            gpuName = "Vulkan 1.1 GPU / CPU Fallback",
            npuName = "Wyłączone",
            clusterTopology = "Priorytet stabilności i niskich temperatur (Eco)",
            primeCoreCount = 0,
            perfCoreCount = 2,
            effCoreCount = 6,
            recommendedRamMb = 2048,
            allocatedRamMb = 2048,
            coreMask = "Eco Auto",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.METAL_TO_VULKAN.name,
            refreshRateMode = RefreshRateMode.HZ_60.name,
            renderScaleMode = RenderScaleMode.SCALE_2X.name,
            thermalProfile = ThermalProfile.ECO.name,
            enableEl2Stage2 = false,
            enableAfbcCompression = false,
            enableVulkanAsync = true,
            enableAudioBridge = true,
            enableSensorBridge = false,
            isBuiltIn = true,
            isKirinOptimized = false,
            modelCodes = "4GB-6GB RAM, Mid/Low-Range ARM64",
            driverNotes = "Lekki profil dla słabszych urządzeń z Androidem (4–6 GB RAM lub starsze SoC). Ogranicza arenę RAM (35% RAM hosta, 1536–2560 MB), ustawia skalę 2× i 60 Hz, wyłącza mostek czujników oraz EL2 Stage-2, aby zminimalizować zużycie baterii, narzut CPU i ryzyko zabicia procesu przez LMK."
        ),
        VmProfileEntity(
            id = "p50_pro_snapdragon_special",
            name = "Huawei P50 Pro (Snapdragon Special)",
            deviceModel = "JAD-AL80 / Snapdragon 888 4G",
            socName = "Qualcomm Snapdragon 888 4G",
            architectureNote = "ARMv8.4-A · Adreno 660 · Specjalny tryb",
            processNode = "5 nm Samsung",
            gpuName = "Qualcomm Adreno 660",
            npuName = "Hexagon 780",
            clusterTopology = "1× Kryo 680 Prime @ 2.84 GHz + 3× Kryo 680 @ 2.42 GHz + 4× Kryo 680 @ 1.80 GHz",
            primeCoreCount = 1,
            perfCoreCount = 3,
            effCoreCount = 4,
            recommendedRamMb = 4096,
            allocatedRamMb = 4096,
            coreMask = "0xFF (8 rdzeni)",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.METAL_TO_VULKAN.name,
            refreshRateMode = RefreshRateMode.HZ_120.name,
            renderScaleMode = RenderScaleMode.AUTO.name,
            thermalProfile = ThermalProfile.PERFORMANCE.name,
            enableEl2Stage2 = true,
            enableAfbcCompression = false,
            enableVulkanAsync = true,
            enableAudioBridge = true,
            enableSensorBridge = true,
            isBuiltIn = true,
            isKirinOptimized = false,
            modelCodes = "JAD-AL80, SM8350, Snapdragon 888",
            driverNotes = "Specjalny tryb dla wariantu P50 Pro ze Snapdragonem 888 (Adreno 660). Wykorzystuje zaawansowany sterownik Mesa Turnip (libvulkan_freedreno.so) z buforowaniem potoków i optymalizacjami dla GPU Adreno."
        ),
        VmProfileEntity(
            id = "e_waste_profile",
            name = "E-Waste / Starsze urządzenie (Eco)",
            deviceModel = "E-Waste / Low-End Retro",
            socName = "Stare SoC / 2–3 GB RAM",
            architectureNote = "ARMv8-A · Ograniczone zasoby",
            processNode = "14–28 nm",
            gpuName = "Renderowanie CPU (SwiftShader)",
            npuName = "Brak",
            clusterTopology = "2× Cortex-A53 / A7",
            primeCoreCount = 0,
            perfCoreCount = 1,
            effCoreCount = 3,
            recommendedRamMb = 1536,
            allocatedRamMb = 1536,
            coreMask = "Eco",
            executionMode = ExecutionMode.NATIVE_SECCOMP.name,
            gpuBackend = GpuBackend.SOFTWARE_CPU.name,
            refreshRateMode = RefreshRateMode.HZ_30.name,
            renderScaleMode = RenderScaleMode.SCALE_2X.name,
            thermalProfile = ThermalProfile.ECO.name,
            enableEl2Stage2 = false,
            enableAfbcCompression = false,
            enableVulkanAsync = false,
            enableAudioBridge = true,
            enableSensorBridge = false,
            isBuiltIn = true,
            isKirinOptimized = false,
            modelCodes = "e_waste, old_device, 2gb_ram",
            driverNotes = "Profil e-waste (odzyskiwanie starych smartfonów). Wymusza renderowanie programowe CPU, 30 Hz i małą arenę RAM."
        )
    )
}
