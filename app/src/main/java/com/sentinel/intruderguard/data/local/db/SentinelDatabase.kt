package com.sentinel.intruderguard.data.local.db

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
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "security_incidents")
data class IncidentEntity(
    @PrimaryKey
    val id: String,
    val occurredAtEpochMillis: Long,
    val failedAttemptCount: Int,
    val photoFilePath: String?,
    val captureStatus: CaptureStatus,
    val captureDetail: String,
    val incidentStatus: IncidentStatus,
    val isEncrypted: Boolean,
    val triggerSource: String,
    val androidApiLevel: Int,
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.LOCAL_ONLY,
    val cloudStoragePath: String? = null,
    val cloudSyncDetail: String? = null
) {
    fun toDomain(): SecurityIncident = SecurityIncident(
        id = id,
        occurredAtEpochMillis = occurredAtEpochMillis,
        failedAttemptCount = failedAttemptCount,
        photoFilePath = photoFilePath,
        captureStatus = captureStatus,
        captureDetail = captureDetail,
        incidentStatus = incidentStatus,
        isEncrypted = isEncrypted,
        triggerSource = triggerSource,
        androidApiLevel = androidApiLevel,
        cloudSyncStatus = cloudSyncStatus,
        cloudStoragePath = cloudStoragePath,
        cloudSyncDetail = cloudSyncDetail
    )

    companion object {
        fun fromDomain(incident: SecurityIncident): IncidentEntity = IncidentEntity(
            id = incident.id,
            occurredAtEpochMillis = incident.occurredAtEpochMillis,
            failedAttemptCount = incident.failedAttemptCount,
            photoFilePath = incident.photoFilePath,
            captureStatus = incident.captureStatus,
            captureDetail = incident.captureDetail,
            incidentStatus = incident.incidentStatus,
            isEncrypted = incident.isEncrypted,
            triggerSource = incident.triggerSource,
            androidApiLevel = incident.androidApiLevel,
            cloudSyncStatus = incident.cloudSyncStatus,
            cloudStoragePath = incident.cloudStoragePath,
            cloudSyncDetail = incident.cloudSyncDetail
        )
    }
}

class IncidentTypeConverters {
    @TypeConverter
    fun fromCaptureStatus(value: CaptureStatus): String = value.name

    @TypeConverter
    fun toCaptureStatus(value: String): CaptureStatus =
        CaptureStatus.entries.firstOrNull { it.name == value } ?: CaptureStatus.CAPTURE_FAILED

    @TypeConverter
    fun fromIncidentStatus(value: IncidentStatus): String = value.name

    @TypeConverter
    fun toIncidentStatus(value: String): IncidentStatus =
        IncidentStatus.entries.firstOrNull { it.name == value } ?: IncidentStatus.PENDING_NOTIFICATION

    @TypeConverter
    fun fromCloudSyncStatus(value: CloudSyncStatus): String = value.name

    @TypeConverter
    fun toCloudSyncStatus(value: String): CloudSyncStatus =
        CloudSyncStatus.entries.firstOrNull { it.name == value } ?: CloudSyncStatus.LOCAL_ONLY
}

@Dao
interface IncidentDao {
    @Query("SELECT * FROM security_incidents ORDER BY occurredAtEpochMillis DESC")
    fun observeAll(): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM security_incidents WHERE photoFilePath IS NOT NULL AND captureStatus = 'CAPTURED_ENCRYPTED' ORDER BY occurredAtEpochMillis DESC")
    fun observeCaptured(): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM security_incidents WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<IncidentEntity?>

    @Query("SELECT COUNT(*) FROM security_incidents")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM security_incidents ORDER BY occurredAtEpochMillis DESC LIMIT 1")
    fun observeLatest(): Flow<IncidentEntity?>

    @Query("SELECT * FROM security_incidents WHERE incidentStatus = 'PENDING_NOTIFICATION' ORDER BY occurredAtEpochMillis DESC")
    suspend fun getPendingNotificationIncidents(): List<IncidentEntity>

    @Query("SELECT * FROM security_incidents WHERE cloudSyncStatus != 'SYNCED' ORDER BY occurredAtEpochMillis ASC")
    suspend fun getPendingCloudSyncIncidents(): List<IncidentEntity>

    @Query("SELECT * FROM security_incidents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): IncidentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: IncidentEntity)

    @Query(
        "UPDATE security_incidents SET photoFilePath = :photoFilePath, captureStatus = :captureStatus, " +
            "captureDetail = :captureDetail, isEncrypted = :isEncrypted WHERE id = :id"
    )
    suspend fun updateCaptureResult(
        id: String,
        photoFilePath: String?,
        captureStatus: CaptureStatus,
        captureDetail: String,
        isEncrypted: Boolean
    )

    @Query(
        "UPDATE security_incidents SET cloudSyncStatus = :cloudSyncStatus, " +
            "cloudStoragePath = :cloudStoragePath, cloudSyncDetail = :cloudSyncDetail WHERE id = :id"
    )
    suspend fun updateCloudSyncResult(
        id: String,
        cloudSyncStatus: CloudSyncStatus,
        cloudStoragePath: String?,
        cloudSyncDetail: String?
    )

    @Query("UPDATE security_incidents SET incidentStatus = :status WHERE id = :id")
    suspend fun updateIncidentStatus(id: String, status: IncidentStatus)

    @Query("UPDATE security_incidents SET incidentStatus = 'NOTIFIED' WHERE id IN (:ids)")
    suspend fun markNotified(ids: List<String>)

    @Query("DELETE FROM security_incidents WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM security_incidents WHERE occurredAtEpochMillis < :cutoffEpochMillis")
    suspend fun getOlderThan(cutoffEpochMillis: Long): List<IncidentEntity>

    @Query("DELETE FROM security_incidents WHERE occurredAtEpochMillis < :cutoffEpochMillis")
    suspend fun deleteOlderThan(cutoffEpochMillis: Long): Int

    @Query("DELETE FROM security_incidents")
    suspend fun deleteAll()
}

@Database(
    entities = [IncidentEntity::class],
    version = 2,
    exportSchema = true
)
@TypeConverters(IncidentTypeConverters::class)
abstract class SentinelDatabase : RoomDatabase() {
    abstract fun incidentDao(): IncidentDao

    companion object {
        @Volatile
        private var instance: SentinelDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE security_incidents ADD COLUMN cloudSyncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY'"
                )
                db.execSQL(
                    "ALTER TABLE security_incidents ADD COLUMN cloudStoragePath TEXT"
                )
                db.execSQL(
                    "ALTER TABLE security_incidents ADD COLUMN cloudSyncDetail TEXT"
                )
            }
        }

        fun getInstance(context: Context): SentinelDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SentinelDatabase::class.java,
                    "sentinel_lock.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
