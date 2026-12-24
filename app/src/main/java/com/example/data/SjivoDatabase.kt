package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vm_profiles")
data class VmProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val deviceModel: String,
    val socName: String,
    val architectureNote: String,
    val processNode: String,
    val gpuName: String,
    val npuName: String,
    val clusterTopology: String,
    val primeCoreCount: Int,
    val perfCoreCount: Int,
    val effCoreCount: Int,
    val recommendedRamMb: Int,
    val allocatedRamMb: Int,
    val coreMask: String,
    val executionMode: String,
    val gpuBackend: String,
    val refreshRateMode: String,
    val renderScaleMode: String,
    val thermalProfile: String,
    val enableEl2Stage2: Boolean,
    val enableAfbcCompression: Boolean,
    val enableVulkanAsync: Boolean,
    val enableAudioBridge: Boolean,
    val enableSensorBridge: Boolean,
    val isBuiltIn: Boolean,
    val isKirinOptimized: Boolean,
    val modelCodes: String,
    val driverNotes: String
)

@Entity(tableName = "firmware_images")
data class FirmwareImageEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val kind: String,
    val sizeBytes: Long,
    val sha256: String,
    val bundleOrIosVersion: String,
    val sourceUri: String,
    val prepStatus: String,
    val importedAtMs: Long,
    val detailSummary: String
)

@Entity(tableName = "sjivo_settings")
data class SjivoSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val activeProfileId: String = "kirin_9000_p50_pro",
    val themePreference: String = ThemePreference.DARK.name,
    val refreshRateMode: String = RefreshRateMode.AUTO.name,
    val renderScaleMode: String = RenderScaleMode.AUTO.name,
    val showAndroidNavBar: Boolean = false,
    val syncSystemTheme: Boolean = true,
    val syncClockFormat: Boolean = true,
    val volumeButtonsScreenshot: Boolean = true,
    val sensorBridgeEnabled: Boolean = true,
    val audioBridgeEnabled: Boolean = true,
    val networkBridgeEnabled: Boolean = true,
    val verboseKernelLog: Boolean = false,
    val dynamicIslandEnabled: Boolean = true,
    val jailbreakEnabled: Boolean = true,
    val engineType: String = EngineType.IDROID.name,
    val autoSendLogsEmail: Boolean = false,
    val notificationEmail: String = "sjivo2006@gmail.com",
    val bootTargetId: String = BootTarget.IOS_14.id,
    val dynamicIslandMode: String = "off",
    val hideMenuInIos: Boolean = true,
    val fullscreenPinnedIos: Boolean = true,
    val sileoEnabled: Boolean = false,
    val jailbreakTweaksEnabled: Boolean = false,
    val m2vTracePasses: Boolean = false,
    val m2vDumpSpirv: Boolean = false,
    val reimsPrecompile: Boolean = true,
    val phoneDisplayWidth: Int = 390,
    val phoneDisplayScale: Int = 3,
    val macTouchMode: String = "TOUCHSCREEN",
    val iconCacheRepair: Boolean = false,
    val safeModeBoot: Boolean = false,
    val audioEffectsEnabled: Boolean = false,
    val gpuDriverMode: String = "AUTO",
    val appleSerialNumber: String = "F17C12345678",
    val showPerformancePill: Boolean = true,
    val showQuickActions: Boolean = true,
    val microphoneBridgeEnabled: Boolean = true,
    val guestLockScreenEnabled: Boolean = false,
    val ipswStorageLocation: String = "INTERNAL",
    val forceSoftwareCpu: Boolean = false
)

@Entity(tableName = "kernel_logs")
data class KernelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val tag: String,
    val level: String,
    val message: String
)

@Dao
interface VmProfileDao {
    @Query("SELECT * FROM vm_profiles ORDER BY isBuiltIn DESC, isKirinOptimized DESC, name ASC")
    fun observeAll(): Flow<List<VmProfileEntity>>

    @Query("SELECT COUNT(*) FROM vm_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: VmProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(profiles: List<VmProfileEntity>)

    @Query("DELETE FROM vm_profiles WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface FirmwareImageDao {
    @Query("SELECT * FROM firmware_images ORDER BY importedAtMs DESC")
    fun observeAll(): Flow<List<FirmwareImageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(image: FirmwareImageEntity)

    @Query("UPDATE firmware_images SET prepStatus = :status, detailSummary = :detail WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, detail: String)

    @Query("DELETE FROM firmware_images WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SjivoSettingsDao {
    @Query("SELECT * FROM sjivo_settings WHERE id = 1")
    fun observe(): Flow<SjivoSettingsEntity?>

    @Query("SELECT * FROM sjivo_settings WHERE id = 1")
    suspend fun get(): SjivoSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SjivoSettingsEntity)
}

@Dao
interface KernelLogDao {
    @Query("SELECT * FROM kernel_logs ORDER BY id DESC LIMIT 180")
    fun observeLatest(): Flow<List<KernelLogEntity>>

    @Query("SELECT * FROM kernel_logs ORDER BY id DESC LIMIT :limit")
    suspend fun getLatest(limit: Int): List<KernelLogEntity>

    @Insert
    suspend fun insert(entry: KernelLogEntity)

    @Query("DELETE FROM kernel_logs")
    suspend fun clearAll()
}

@Database(
    entities = [
        VmProfileEntity::class,
        FirmwareImageEntity::class,
        SjivoSettingsEntity::class,
        KernelLogEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class SjivoDatabase : RoomDatabase() {
    abstract fun profileDao(): VmProfileDao
    abstract fun firmwareDao(): FirmwareImageDao
    abstract fun settingsDao(): SjivoSettingsDao
    abstract fun logDao(): KernelLogDao

    companion object {
        @Volatile
        private var INSTANCE: SjivoDatabase? = null

        fun getInstance(context: Context): SjivoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SjivoDatabase::class.java,
                    "sjivoos_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
