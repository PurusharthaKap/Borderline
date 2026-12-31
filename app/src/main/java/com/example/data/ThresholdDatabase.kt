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
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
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

@Entity(
    tableName = "focus_sessions",
    indices = [androidx.room.Index(value = ["sessionId"])],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val durationMinutes: Int,
    val completedMinutes: Int,
    val isPomodoro: Boolean,
    val completed: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
    val dateKey: String = todayDateKey(),
    val sessionId: String = "",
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

@Entity(
    tableName = "daily_chat_messages",
    indices = [androidx.room.Index(value = ["packageName", "dateKey"])],
)
data class DailyChatMessageEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val dateKey: String,
    val isUser: Boolean,
    val text: String,
    val decision: String = "",
    val passMinutes: Int = 0,
    val waitSeconds: Int = 0,
    val alternativeSuggestion: String = "",
    val isClaimed: Boolean = false,
    val claimedExpiresAtMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis(),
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

    @Query("UPDATE guarded_apps SET passMinutesToday = 0")
    suspend fun resetAllPassMinutes()

    @Query("DELETE FROM guarded_apps WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_in_records ORDER BY timestampMs DESC")
    fun observeRecent(): Flow<List<CheckInRecordEntity>>

    @Query("SELECT * FROM check_in_records WHERE timestampMs >= :fromMs ORDER BY timestampMs DESC")
    fun observeSince(fromMs: Long): Flow<List<CheckInRecordEntity>>

    @Query("SELECT * FROM check_in_records ORDER BY timestampMs DESC")
    suspend fun getAllSnapshot(): List<CheckInRecordEntity>

    @Insert
    suspend fun insert(record: CheckInRecordEntity)

    @Query("DELETE FROM check_in_records")
    suspend fun clearAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY timestampMs DESC")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE timestampMs >= :fromMs ORDER BY timestampMs DESC")
    fun observeSince(fromMs: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY timestampMs DESC")
    suspend fun getAllSnapshot(): List<FocusSessionEntity>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE sessionId = :sessionId")
    suspend fun countBySessionId(sessionId: String): Int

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

@Dao
interface DailyChatDao {
    @Query(
        """
        SELECT * FROM daily_chat_messages
        WHERE packageName = :packageName AND dateKey = :dateKey
        ORDER BY timestampMs ASC
        """
    )
    suspend fun getForAppAndDate(packageName: String, dateKey: String): List<DailyChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: DailyChatMessageEntity)

    @Query("UPDATE daily_chat_messages SET isClaimed = 1, claimedExpiresAtMs = :expiresAtMs WHERE id = :messageId")
    suspend fun markClaimed(messageId: String, expiresAtMs: Long)

    @Query("DELETE FROM daily_chat_messages WHERE packageName = :packageName AND dateKey = :dateKey")
    suspend fun clearForAppAndDate(packageName: String, dateKey: String)

    @Query("DELETE FROM daily_chat_messages WHERE dateKey < :todayKey")
    suspend fun deleteOlderThan(todayKey: String)

    @Query("DELETE FROM daily_chat_messages")
    suspend fun clearAll()
}

@Entity(tableName = "app_limit_groups")
data class AppLimitGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String = "",
    val packageNamesCsv: String,
    val limitMinutes: Int, // 0 = Always ask
    val isShared: Boolean = false, // false = per app, true = shared pool across group
    val daysMask: Int = DaysMask.EVERY_DAY,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    fun packages(): List<String> = decodePackageList(packageNamesCsv)
}

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startMinutes: Int, // 0..1439 from midnight
    val endMinutes: Int,   // 0..1439 from midnight (supports overnight when end < start)
    val daysMask: Int = DaysMask.EVERY_DAY,
    val packageNamesCsv: String = "", // empty = applies to all guarded apps
    val isEnabled: Boolean = true,
    val templateKey: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    fun packages(): List<String> = decodePackageList(packageNamesCsv)
}

@Dao
interface LimitGroupDao {
    @Query("SELECT * FROM app_limit_groups ORDER BY sortOrder ASC, createdAtMs ASC")
    fun observeAll(): Flow<List<AppLimitGroupEntity>>

    @Query("SELECT * FROM app_limit_groups ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getAllSnapshot(): List<AppLimitGroupEntity>

    @Query("SELECT * FROM app_limit_groups WHERE isEnabled = 1 ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getEnabledSnapshot(): List<AppLimitGroupEntity>

    @Query("SELECT * FROM app_limit_groups WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AppLimitGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(group: AppLimitGroupEntity): Long

    @Query("UPDATE app_limit_groups SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM app_limit_groups WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY createdAtMs ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE isEnabled = 1")
    suspend fun getEnabledSnapshot(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Query("UPDATE schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    entities = [
        GuardedAppEntity::class,
        CheckInRecordEntity::class,
        FocusSessionEntity::class,
        EmergencyPassLogEntity::class,
        AppLimitGroupEntity::class,
        ScheduleEntity::class,
        DailyChatMessageEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class ThresholdDatabase : RoomDatabase() {
    abstract fun guardedAppDao(): GuardedAppDao
    abstract fun checkInDao(): CheckInDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun emergencyPassDao(): EmergencyPassDao
    abstract fun limitGroupDao(): LimitGroupDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun dailyChatDao(): DailyChatDao

    companion object {
        @Volatile
        private var instance: ThresholdDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_limit_groups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `packageNamesCsv` TEXT NOT NULL,
                        `limitMinutes` INTEGER NOT NULL,
                        `isShared` INTEGER NOT NULL,
                        `daysMask` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `startMinutes` INTEGER NOT NULL,
                        `endMinutes` INTEGER NOT NULL,
                        `daysMask` INTEGER NOT NULL,
                        `packageNamesCsv` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `templateKey` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // Preserve any existing single-app limits by promoting them into individual limit entries
                db.execSQL(
                    """
                    INSERT INTO `app_limit_groups` (`label`, `packageNamesCsv`, `limitMinutes`, `isShared`, `daysMask`, `isEnabled`, `sortOrder`, `createdAtMs`)
                    SELECT '', `packageName`, `dailyLimitMinutes`, 0, ${DaysMask.EVERY_DAY}, `isGuarded`, 0, 0
                    FROM `guarded_apps`
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `sessionId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_sessionId` ON `focus_sessions` (`sessionId`)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_chat_messages` (
                        `id` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `decision` TEXT NOT NULL,
                        `passMinutes` INTEGER NOT NULL,
                        `waitSeconds` INTEGER NOT NULL,
                        `alternativeSuggestion` TEXT NOT NULL,
                        `isClaimed` INTEGER NOT NULL,
                        `claimedExpiresAtMs` INTEGER NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_chat_messages_packageName_dateKey` ON `daily_chat_messages` (`packageName`, `dateKey`)"
                )
            }
        }

        fun getInstance(context: Context): ThresholdDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThresholdDatabase::class.java,
                    "threshold_on_device.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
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
    val limitGroups: Flow<List<AppLimitGroupEntity>> = db.limitGroupDao().observeAll()
    val schedules: Flow<List<ScheduleEntity>> = db.scheduleDao().observeAll()

    suspend fun getGuardedAppsSnapshot(): List<GuardedAppEntity> =
        db.guardedAppDao().getGuardedSnapshot()

    suspend fun getAllLimitGroupsSnapshot(): List<AppLimitGroupEntity> =
        db.limitGroupDao().getAllSnapshot()

    suspend fun getEnabledLimitGroupsSnapshot(): List<AppLimitGroupEntity> =
        db.limitGroupDao().getEnabledSnapshot()

    suspend fun getEnabledSchedulesSnapshot(): List<ScheduleEntity> =
        db.scheduleDao().getEnabledSnapshot()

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

    private suspend fun syncGuardedFlagsForPackages(packages: Set<String>) {
        if (packages.isEmpty()) return
        val enabledGroupPackages = db.limitGroupDao().getEnabledSnapshot()
            .flatMap { it.packages() }
            .toSet()
        val enabledSchedules = db.scheduleDao().getEnabledSnapshot()
        val hasEnabledAllAppsSchedule = enabledSchedules.any { it.packages().isEmpty() }
        val enabledSchedulePackages = enabledSchedules
            .flatMap { it.packages() }
            .toSet()
        for (pkg in packages) {
            val shouldBeGuarded = pkg in enabledGroupPackages ||
                pkg in enabledSchedulePackages ||
                hasEnabledAllAppsSchedule
            db.guardedAppDao().setGuarded(pkg, shouldBeGuarded)
        }
    }

    suspend fun saveLimitGroup(
        id: Long = 0L,
        label: String,
        selectedApps: List<InstalledAppInfo>,
        limitMinutes: Int,
        isShared: Boolean,
        daysMask: Int,
        isEnabled: Boolean = true,
    ) {
        if (selectedApps.isEmpty()) return
        val sanitizedMinutes = if (limitMinutes <= 0) 0 else limitMinutes.coerceIn(1, 360)
        val effectiveShared = selectedApps.size > 1 && isShared
        val effectiveDays = if (daysMask == 0) DaysMask.EVERY_DAY else daysMask

        db.withTransaction {
            val previousPackages = if (id != 0L) {
                db.limitGroupDao().findById(id)?.packages().orEmpty().toSet()
            } else {
                emptySet()
            }

            // Ensure every app referenced by the limit is stored in guarded_apps
            selectedApps.forEach { info ->
                val existing = db.guardedAppDao().findByPackage(info.packageName)
                if (existing == null) {
                    db.guardedAppDao().upsert(
                        GuardedAppEntity(
                            packageName = info.packageName,
                            displayName = info.displayName,
                            category = "App",
                            monogram = info.monogram,
                            accentHex = info.accentHex,
                            dailyLimitMinutes = sanitizedMinutes,
                            isGuarded = isEnabled,
                            passMinutesToday = 0,
                            passDateKey = todayDateKey(),
                        )
                    )
                } else if (!existing.isGuarded && isEnabled) {
                    db.guardedAppDao().setGuarded(info.packageName, true)
                }
                // Keep single-app daily limit synced for Check-In / Insights context
                if (selectedApps.size == 1) {
                    db.guardedAppDao().setDailyLimit(info.packageName, sanitizedMinutes)
                }
            }

            db.limitGroupDao().upsert(
                AppLimitGroupEntity(
                    id = id,
                    label = label.trim(),
                    packageNamesCsv = encodePackageList(selectedApps.map { it.packageName }),
                    limitMinutes = sanitizedMinutes,
                    isShared = effectiveShared,
                    daysMask = effectiveDays,
                    isEnabled = isEnabled,
                )
            )

            val affectedPackages = previousPackages + selectedApps.map { it.packageName }.toSet()
            syncGuardedFlagsForPackages(affectedPackages)
        }
    }

    suspend fun setLimitGroupEnabled(id: Long, enabled: Boolean) {
        db.withTransaction {
            val group = db.limitGroupDao().findById(id) ?: return@withTransaction
            db.limitGroupDao().setEnabled(id, enabled)
            syncGuardedFlagsForPackages(group.packages().toSet())
        }
    }

    suspend fun deleteLimitGroup(id: Long) {
        db.withTransaction {
            val group = db.limitGroupDao().findById(id)
            db.limitGroupDao().delete(id)
            if (group != null) {
                syncGuardedFlagsForPackages(group.packages().toSet())
            }
        }
    }

    suspend fun saveSchedule(
        id: Long = 0L,
        name: String,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
        selectedApps: List<InstalledAppInfo>,
        isEnabled: Boolean = true,
        templateKey: String = "",
    ) {
        val cleanName = name.trim().ifBlank { "Schedule" }
        val effectiveDays = if (daysMask == 0) DaysMask.EVERY_DAY else daysMask

        db.withTransaction {
            val previousPackages = if (id != 0L) {
                db.scheduleDao().findById(id)?.packages().orEmpty().toSet()
            } else {
                emptySet()
            }

            // Ensure explicitly picked schedule apps are registered in guarded_apps
            selectedApps.forEach { info ->
                if (db.guardedAppDao().findByPackage(info.packageName) == null) {
                    db.guardedAppDao().upsert(
                        GuardedAppEntity(
                            packageName = info.packageName,
                            displayName = info.displayName,
                            category = "App",
                            monogram = info.monogram,
                            accentHex = info.accentHex,
                            dailyLimitMinutes = 0,
                            isGuarded = isEnabled,
                            passMinutesToday = 0,
                            passDateKey = todayDateKey(),
                        )
                    )
                }
            }

            db.scheduleDao().upsert(
                ScheduleEntity(
                    id = id,
                    name = cleanName,
                    startMinutes = ((startMinutes % 1440) + 1440) % 1440,
                    endMinutes = ((endMinutes % 1440) + 1440) % 1440,
                    daysMask = effectiveDays,
                    packageNamesCsv = encodePackageList(selectedApps.map { it.packageName }),
                    isEnabled = isEnabled,
                    templateKey = templateKey,
                )
            )

            val affectedPackages = previousPackages + selectedApps.map { it.packageName }.toSet()
            syncGuardedFlagsForPackages(affectedPackages)
        }
    }

    suspend fun setScheduleEnabled(id: Long, enabled: Boolean) {
        db.withTransaction {
            val schedule = db.scheduleDao().findById(id) ?: return@withTransaction
            db.scheduleDao().setEnabled(id, enabled)
            syncGuardedFlagsForPackages(schedule.packages().toSet())
        }
    }

    suspend fun deleteSchedule(id: Long) {
        db.withTransaction {
            val schedule = db.scheduleDao().findById(id)
            db.scheduleDao().delete(id)
            if (schedule != null) {
                syncGuardedFlagsForPackages(schedule.packages().toSet())
            }
        }
    }

    suspend fun recordCheckInOffer(record: CheckInRecordEntity) {
        db.checkInDao().insert(record)
    }

    suspend fun claimPassMinutes(
        packageName: String,
        minutes: Int,
        dateKey: String = todayDateKey(),
    ) {
        if (minutes <= 0) return
        db.guardedAppDao().addPassMinutes(
            packageName = packageName,
            minutes = minutes,
            dateKey = dateKey,
        )
    }

    suspend fun recordCheckIn(record: CheckInRecordEntity) {
        // Offering a pass logs the decision only; passMinutesToday increments only on claim.
        recordCheckInOffer(record)
    }

    suspend fun recordFocusSessionIdempotent(session: FocusSessionEntity): Boolean {
        return db.withTransaction {
            if (session.sessionId.isNotBlank() && db.focusSessionDao().countBySessionId(session.sessionId) > 0) {
                false
            } else {
                db.focusSessionDao().insert(session)
                true
            }
        }
    }

    suspend fun recordFocusSession(session: FocusSessionEntity) {
        recordFocusSessionIdempotent(session)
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

    suspend fun getDailyChatMessages(
        packageName: String,
        dateKey: String = todayDateKey(),
    ): List<DailyChatMessageEntity> {
        db.dailyChatDao().deleteOlderThan(dateKey)
        return db.dailyChatDao().getForAppAndDate(packageName, dateKey)
    }

    suspend fun saveChatMessage(message: DailyChatMessageEntity) {
        db.dailyChatDao().upsert(message)
    }

    suspend fun markChatMessageClaimed(messageId: String, expiresAtMs: Long) {
        db.dailyChatDao().markClaimed(messageId, expiresAtMs)
    }

    suspend fun clearDailyChatForApp(
        packageName: String,
        dateKey: String = todayDateKey(),
    ) {
        db.dailyChatDao().clearForAppAndDate(packageName, dateKey)
    }

    suspend fun clearLocalHistory() {
        db.withTransaction {
            db.checkInDao().clearAll()
            db.focusSessionDao().clearAll()
            db.emergencyPassDao().clearAll()
            db.dailyChatDao().clearAll()
            db.guardedAppDao().resetAllPassMinutes()
        }
    }
}
