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

@Entity(tableName = "guarded_apps")
data class GuardedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val category: String,
    val monogram: String,
    val accentHex: Long,
    val dailyLimitMinutes: Int,
    val isGuarded: Boolean,
    val passMinutesToday: Int = 0,
    val passDateKey: String = todayDateKey(),
)

@Entity(tableName = "check_in_records")
data class CheckInRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val reason: String,
    val specificNeed: String,
    val decision: String,
    val passMinutes: Int,
    val waitSeconds: Int,
    val aiMessage: String,
    val alternativeSuggestion: String,
    val gatekeeperName: String,
    val personality: String,
    val strictness: Int,
    val timestampMs: Long = System.currentTimeMillis(),
    val dateKey: String = todayDateKey(),
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val durationMinutes: Int,
    val completedMinutes: Int,
    val isPomodoro: Boolean,
    val completed: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
    val dateKey: String = todayDateKey(),
)

@Entity(tableName = "emergency_pass_logs")
data class EmergencyPassLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val durationMinutes: Int,
    val label: String,
    val startedAtMs: Long,
    val expiresAtMs: Long,
    val endedEarly: Boolean = false,
)

@Dao
interface GuardedAppDao {
    @Query("SELECT * FROM guarded_apps ORDER BY isGuarded DESC, displayName ASC")
    fun observeAll(): Flow<List<GuardedAppEntity>>

    @Query("SELECT * FROM guarded_apps WHERE isGuarded = 1")
    suspend fun getGuardedSnapshot(): List<GuardedAppEntity>

    @Query("SELECT * FROM guarded_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun findByPackage(packageName: String): GuardedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: GuardedAppEntity)

    @Query("UPDATE guarded_apps SET isGuarded = :guarded WHERE packageName = :packageName")
    suspend fun setGuarded(packageName: String, guarded: Boolean)

    @Query("UPDATE guarded_apps SET dailyLimitMinutes = :limitMinutes WHERE packageName = :packageName")
    suspend fun setDailyLimit(packageName: String, limitMinutes: Int)

    @Query(
        """
        UPDATE guarded_apps
        SET passMinutesToday = CASE WHEN passDateKey = :dateKey THEN passMinutesToday + :minutes ELSE :minutes END,
            passDateKey = :dateKey
        WHERE packageName = :packageName
        """
    )
    suspend fun addPassMinutes(packageName: String, minutes: Int, dateKey: String)

    @Query("DELETE FROM guarded_apps WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_in_records ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<CheckInRecordEntity>>

    @Insert
    suspend fun insert(record: CheckInRecordEntity)

    @Query("DELETE FROM check_in_records")
    suspend fun clearAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insert(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface EmergencyPassDao {
    @Query("SELECT * FROM emergency_pass_logs ORDER BY startedAtMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<EmergencyPassLogEntity>>

    @Insert
    suspend fun insert(log: EmergencyPassLogEntity): Long

    @Query("UPDATE emergency_pass_logs SET endedEarly = 1 WHERE expiresAtMs > :nowMs AND endedEarly = 0")
    suspend fun markActiveEndedEarly(nowMs: Long)

    @Query("DELETE FROM emergency_pass_logs")
    suspend fun clearAll()
}

@Database(
    entities = [
        GuardedAppEntity::class,
        CheckInRecordEntity::class,
        FocusSessionEntity::class,
        EmergencyPassLogEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ThresholdDatabase : RoomDatabase() {
    abstract fun guardedAppDao(): GuardedAppDao
    abstract fun checkInDao(): CheckInDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun emergencyPassDao(): EmergencyPassDao

    companion object {
        @Volatile
        private var instance: ThresholdDatabase? = null

        fun getInstance(context: Context): ThresholdDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThresholdDatabase::class.java,
                    "threshold_on_device.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class ThresholdLocalRepository(private val db: ThresholdDatabase) {
    val guardedApps: Flow<List<GuardedAppEntity>> = db.guardedAppDao().observeAll()
    val recentCheckIns: Flow<List<CheckInRecordEntity>> = db.checkInDao().observeRecent()
    val recentFocusSessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeRecent()
    val recentEmergencyLogs: Flow<List<EmergencyPassLogEntity>> = db.emergencyPassDao().observeRecent()

    suspend fun getGuardedAppsSnapshot(): List<GuardedAppEntity> =
        db.guardedAppDao().getGuardedSnapshot()

    suspend fun findApp(packageName: String): GuardedAppEntity? =
        db.guardedAppDao().findByPackage(packageName)

    suspend fun setAppGuarded(packageName: String, guarded: Boolean) {
        db.guardedAppDao().setGuarded(packageName, guarded)
    }

    suspend fun setDailyLimit(packageName: String, limitMinutes: Int) {
        val sanitized = if (limitMinutes <= 0) 0 else limitMinutes.coerceIn(1, 360)
        db.guardedAppDao().setDailyLimit(packageName, sanitized)
    }

    suspend fun addApp(
        packageName: String,
        displayName: String,
        dailyLimitMinutes: Int = 0,
        category: String = "App",
        accentHex: Long = 0xFF1F5E58,
    ) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return
        val pkg = packageName.trim().ifBlank {
            val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            "custom.$slug"
        }
        val entity = GuardedAppEntity(
            packageName = pkg,
            displayName = cleanName,
            category = category,
            monogram = buildMonogram(cleanName),
            accentHex = accentHex,
            dailyLimitMinutes = dailyLimitMinutes.coerceAtLeast(0),
            isGuarded = true,
            passMinutesToday = 0,
            passDateKey = todayDateKey(),
        )
        db.guardedAppDao().upsert(entity)
    }

    suspend fun removeApp(packageName: String) {
        db.guardedAppDao().delete(packageName)
    }

    suspend fun recordCheckIn(record: CheckInRecordEntity) {
        db.checkInDao().insert(record)
        if (record.decision == GatekeeperDecision.PASS.name && record.passMinutes > 0) {
            db.guardedAppDao().addPassMinutes(
                packageName = record.packageName,
                minutes = record.passMinutes,
                dateKey = record.dateKey
            )
        }
    }

    suspend fun recordFocusSession(session: FocusSessionEntity) {
        db.focusSessionDao().insert(session)
    }

    suspend fun recordEmergencyPass(duration: EmergencyDuration, startedAtMs: Long, expiresAtMs: Long) {
        db.emergencyPassDao().insert(
            EmergencyPassLogEntity(
                durationMinutes = duration.minutes,
                label = duration.label,
                startedAtMs = startedAtMs,
                expiresAtMs = expiresAtMs,
                endedEarly = false,
            )
        )
    }

    suspend fun markEmergencyPassEndedEarly(nowMs: Long) {
        db.emergencyPassDao().markActiveEndedEarly(nowMs)
    }

    suspend fun clearLocalHistory() {
        db.checkInDao().clearAll()
        db.focusSessionDao().clearAll()
        db.emergencyPassDao().clearAll()
    }
}
