package com.example.e2e

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CheckInRecordEntity
import com.example.data.EmergencyDuration
import com.example.data.FocusSessionEntity
import com.example.data.GatekeeperDecision
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.todayDateKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * E2E Tier 1, Tier 2 & Tier 3 coverage for Room persistence, Emergency Pass logs,
 * history clearing (regression B14), unbounded Insights queries (regression B11),
 * and pass-minute accounting on offer vs claim (regression B4).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class E2eDatabaseAndHistoryTest {

    private lateinit var db: ThresholdDatabase
    private lateinit var repo: ThresholdLocalRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ThresholdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ThresholdLocalRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- Tier 1: Feature Coverage ---

    @Test
    fun `addApp, findApp, setDailyLimit, and removeApp persist correctly`() = runTest {
        repo.addApp(
            packageName = "com.example.reader",
            displayName = "My Reader App",
            dailyLimitMinutes = 45,
        )
        val inserted = repo.findApp("com.example.reader")
        assertNotNull(inserted)
        assertEquals("My Reader App", inserted!!.displayName)
        assertEquals("MR", inserted.monogram)
        assertEquals(45, inserted.dailyLimitMinutes)
        assertTrue(inserted.isGuarded)

        repo.setDailyLimit("com.example.reader", 90)
        assertEquals(90, repo.findApp("com.example.reader")!!.dailyLimitMinutes)

        repo.removeApp("com.example.reader")
        assertEquals(null, repo.findApp("com.example.reader"))
    }

    @Test
    fun `recordFocusSession stores and retrieves sessions ordered newest first`() = runTest {
        val now = System.currentTimeMillis()
        repo.recordFocusSession(
            FocusSessionEntity(
                label = "Morning Deep Work",
                durationMinutes = 25,
                completedMinutes = 25,
                isPomodoro = true,
                completed = true,
                timestampMs = now - 60_000L,
            )
        )
        repo.recordFocusSession(
            FocusSessionEntity(
                label = "Afternoon Review",
                durationMinutes = 50,
                completedMinutes = 50,
                isPomodoro = false,
                completed = true,
                timestampMs = now,
            )
        )

        val sessions = repo.recentFocusSessions.first()
        assertEquals(2, sessions.size)
        assertEquals("Afternoon Review", sessions[0].label)
        assertEquals("Morning Deep Work", sessions[1].label)
    }

    @Test
    fun `recordEmergencyPass and markEmergencyPassEndedEarly update active log`() = runTest {
        val start = 1_700_000_000_000L
        val end = start + 60 * 60_000L
        repo.recordEmergencyPass(EmergencyDuration.ONE_HOUR, start, end)

        val active = repo.recentEmergencyLogs.first().single()
        assertEquals(60, active.durationMinutes)
        assertEquals(false, active.endedEarly)

        repo.markEmergencyPassEndedEarly(start + 10 * 60_000L)
        val ended = repo.recentEmergencyLogs.first().single()
        assertTrue(ended.endedEarly)
    }

    // --- Tier 2: Boundary & Corner Cases ---

    @Test
    fun `addApp with blank package name generates sanitized custom package id`() = runTest {
        repo.addApp(packageName = "  ", displayName = "Focus & Read!!", dailyLimitMinutes = 30)
        val app = repo.findApp("custom.focus_read")
        assertNotNull(app)
        assertEquals("Focus & Read!!", app!!.displayName)
    }

    @Test
    fun `addApp with blank display name is ignored`() = runTest {
        repo.addApp(packageName = "com.ignored", displayName = "   ")
        assertEquals(null, repo.findApp("com.ignored"))
    }

    @Test
    fun `setDailyLimit clamps negative to 0 and over 360 to 360`() = runTest {
        repo.addApp("com.clamp.test", "Clamp", dailyLimitMinutes = 30)
        repo.setDailyLimit("com.clamp.test", -5)
        assertEquals(0, repo.findApp("com.clamp.test")!!.dailyLimitMinutes)

        repo.setDailyLimit("com.clamp.test", 500)
        assertEquals(360, repo.findApp("com.clamp.test")!!.dailyLimitMinutes)
    }

    @Test
    fun `addPassMinutes resets counter when dateKey changes`() = runTest {
        repo.addApp("com.date.roll", "Roll", dailyLimitMinutes = 60)
        db.guardedAppDao().addPassMinutes("com.date.roll", 15, "2026-01-01")
        assertEquals(15, repo.findApp("com.date.roll")!!.passMinutesToday)

        db.guardedAppDao().addPassMinutes("com.date.roll", 10, "2026-01-01")
        assertEquals(25, repo.findApp("com.date.roll")!!.passMinutesToday)

        // New day resets instead of accumulating
        db.guardedAppDao().addPassMinutes("com.date.roll", 5, "2026-01-02")
        assertEquals(5, repo.findApp("com.date.roll")!!.passMinutesToday)
        assertEquals("2026-01-02", repo.findApp("com.date.roll")!!.passDateKey)
    }

    // --- Tier 3: Cross-Feature Regression Tests (B4, B11, B14) ---

    @Test
    fun `clearLocalHistory deletes all history tables AND resets passMinutesToday (regression B14)`() = runTest {
        val today = todayDateKey()
        repo.addApp("com.social.clear", "Social", dailyLimitMinutes = 30)
        db.guardedAppDao().addPassMinutes("com.social.clear", 20, today)
        repo.recordCheckIn(
            CheckInRecordEntity(
                packageName = "com.social.clear",
                appName = "Social",
                reason = "check reply",
                specificNeed = "",
                decision = GatekeeperDecision.PASS.name,
                passMinutes = 10,
                waitSeconds = 0,
                aiMessage = "Sure.",
                alternativeSuggestion = "",
                gatekeeperName = "Future Me",
                personality = "GENTLE",
                strictness = 3,
                dateKey = today,
            )
        )
        repo.recordFocusSession(
            FocusSessionEntity(
                label = "Focus",
                durationMinutes = 25,
                completedMinutes = 25,
                isPomodoro = false,
                completed = true,
                dateKey = today,
            )
        )
        repo.recordEmergencyPass(EmergencyDuration.THIRTY_MIN, 1000L, 2000L)

        repo.clearLocalHistory()

        assertTrue(repo.recentCheckIns.first().isEmpty())
        assertTrue(repo.recentFocusSessions.first().isEmpty())
        assertTrue(repo.recentEmergencyLogs.first().isEmpty())
        assertEquals(
            "clearLocalHistory must reset passMinutesToday to 0 (B14)",
            0,
            repo.findApp("com.social.clear")!!.passMinutesToday,
        )
    }

    @Test
    fun `check-in and focus session queries preserve more than 50 rows for Insights (regression B11)`() = runTest {
        val baseTime = 1_700_000_000_000L
        repeat(65) { idx ->
            repo.recordCheckIn(
                CheckInRecordEntity(
                    packageName = "com.test.app",
                    appName = "Test",
                    reason = "Reason #$idx",
                    specificNeed = "",
                    decision = GatekeeperDecision.HOLD.name,
                    passMinutes = 0,
                    waitSeconds = 0,
                    aiMessage = "Hold.",
                    alternativeSuggestion = "",
                    gatekeeperName = "Future Me",
                    personality = "GENTLE",
                    strictness = 3,
                    timestampMs = baseTime + idx * 1000L,
                )
            )
            repo.recordFocusSession(
                FocusSessionEntity(
                    label = "Session #$idx",
                    durationMinutes = 10,
                    completedMinutes = 10,
                    isPomodoro = false,
                    completed = true,
                    timestampMs = baseTime + idx * 1000L,
                )
            )
        }

        // Spec B11: Insights must not silently truncate history at LIMIT 50
        assertEquals(65, repo.recentCheckIns.first().size)
        assertEquals(65, repo.recentFocusSessions.first().size)
    }

    @Test
    fun `recording an offered PASS does not prematurely inflate passMinutesToday (regression B4)`() = runTest {
        val today = todayDateKey()
        repo.addApp("com.social.b4", "Social", dailyLimitMinutes = 30)

        repo.recordCheckIn(
            CheckInRecordEntity(
                packageName = "com.social.b4",
                appName = "Social",
                reason = "reply to dm",
                specificNeed = "",
                decision = GatekeeperDecision.PASS.name,
                passMinutes = 15,
                waitSeconds = 0,
                aiMessage = "Here is 15 minutes.",
                alternativeSuggestion = "",
                gatekeeperName = "Future Me",
                personality = "GENTLE",
                strictness = 3,
                dateKey = today,
            )
        )

        // Spec B4: Offering a pass alone must NOT increment passMinutesToday until claimed/torn.
        assertEquals(
            "Unclaimed PASS offer must not inflate passMinutesToday (B4)",
            0,
            repo.findApp("com.social.b4")!!.passMinutesToday,
        )
    }

    @Test
    fun `disabling or deleting a schedule clears isGuarded for ungrouped app (no orphan block)`() = runTest {
        val ungrouped = com.example.data.InstalledAppInfo(
            packageName = "com.example.ungrouped",
            displayName = "Ungrouped",
            monogram = "UG",
            accentHex = 0xFF1F5E58,
        )
        repo.saveSchedule(
            name = "Evening Wind Down",
            startMinutes = 22 * 60,
            endMinutes = 23 * 60,
            daysMask = com.example.data.DaysMask.EVERY_DAY,
            selectedApps = listOf(ungrouped),
            isEnabled = true,
        )
        assertEquals(true, repo.findApp(ungrouped.packageName)?.isGuarded)

        val scheduleId = db.scheduleDao().observeAll().first().single().id
        repo.setScheduleEnabled(scheduleId, false)
        assertEquals(
            "Disabling the sole schedule must clear isGuarded",
            false,
            repo.findApp(ungrouped.packageName)?.isGuarded,
        )

        repo.setScheduleEnabled(scheduleId, true)
        assertEquals(true, repo.findApp(ungrouped.packageName)?.isGuarded)

        repo.deleteSchedule(scheduleId)
        assertEquals(
            "Deleting the sole schedule must clear isGuarded",
            false,
            repo.findApp(ungrouped.packageName)?.isGuarded,
        )
    }

    @Test
    fun `editing a schedule to remove an app clears isGuarded on removed app`() = runTest {
        val appA = com.example.data.InstalledAppInfo(
            packageName = "com.example.sched_a",
            displayName = "Sched A",
            monogram = "SA",
            accentHex = 0xFF1F5E58,
        )
        val appB = com.example.data.InstalledAppInfo(
            packageName = "com.example.sched_b",
            displayName = "Sched B",
            monogram = "SB",
            accentHex = 0xFF1F5E58,
        )
        repo.saveSchedule(
            name = "Work Block",
            startMinutes = 9 * 60,
            endMinutes = 12 * 60,
            daysMask = com.example.data.DaysMask.EVERY_DAY,
            selectedApps = listOf(appA, appB),
            isEnabled = true,
        )
        assertEquals(true, repo.findApp(appA.packageName)?.isGuarded)
        assertEquals(true, repo.findApp(appB.packageName)?.isGuarded)

        val scheduleId = db.scheduleDao().observeAll().first().single().id
        repo.saveSchedule(
            id = scheduleId,
            name = "Work Block",
            startMinutes = 9 * 60,
            endMinutes = 12 * 60,
            daysMask = com.example.data.DaysMask.EVERY_DAY,
            selectedApps = listOf(appA),
            isEnabled = true,
        )
        assertEquals(true, repo.findApp(appA.packageName)?.isGuarded)
        assertEquals(
            "Removed app must have isGuarded cleared",
            false,
            repo.findApp(appB.packageName)?.isGuarded,
        )
    }

    @Test
    fun `enabled all-apps schedule keeps app guarded when its limit group is disabled`() = runTest {
        val app = com.example.data.InstalledAppInfo(
            packageName = "com.example.all_sched",
            displayName = "All Sched",
            monogram = "AS",
            accentHex = 0xFF1F5E58,
        )
        repo.saveSchedule(
            name = "Night Lock",
            startMinutes = 23 * 60,
            endMinutes = 6 * 60,
            daysMask = com.example.data.DaysMask.EVERY_DAY,
            selectedApps = emptyList(),
            isEnabled = true,
        )
        repo.saveLimitGroup(
            label = "Single Group",
            selectedApps = listOf(app),
            limitMinutes = 30,
            isShared = false,
            daysMask = com.example.data.DaysMask.EVERY_DAY,
            isEnabled = true,
        )
        assertEquals(true, repo.findApp(app.packageName)?.isGuarded)

        val groupId = db.limitGroupDao().observeAll().first().single().id
        repo.setLimitGroupEnabled(groupId, false)
        assertEquals(
            "Enabled all-apps schedule must keep app eligible (isGuarded = true)",
            true,
            repo.findApp(app.packageName)?.isGuarded,
        )
    }
}
