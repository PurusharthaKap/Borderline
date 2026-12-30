package com.example.e2e

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChatTurn
import com.example.data.DaysMask
import com.example.data.EmergencyDuration
import com.example.data.FocusSessionEntity
import com.example.data.GatekeeperDecision
import com.example.data.GatekeeperPersonality
import com.example.data.GatekeeperPreferences
import com.example.data.InstalledAppInfo
import com.example.data.LocalGatekeeperEngine
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.isScheduleActiveNow
import com.example.data.todayDateKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * E2E Tier 4: Real-world multi-feature end-user application scenarios combining
 * limits, schedules, Gatekeeper preferences, LocalGatekeeperEngine negotiations,
 * emergency passes, and Room database persistence.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class E2eUserWorkflowsTest {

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

    @Test
    fun `workflow 1 - student sets weekday social pool and studies during focus block`() = runTest {
        val ig = InstalledAppInfo("com.instagram.android", "Instagram", "I", 0xFFD96F56)
        val yt = InstalledAppInfo("com.google.android.youtube", "YouTube", "Y", 0xFFD96F56)

        repo.saveLimitGroup(
            label = "Study Distractions",
            selectedApps = listOf(ig, yt),
            limitMinutes = 30,
            isShared = true,
            daysMask = DaysMask.WEEKDAYS,
            isEnabled = true,
        )

        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 5, 10, 0, 0) // Monday 10:00 AM
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val prefs = GatekeeperPreferences(
            personality = GatekeeperPersonality.BLUNT,
            strictness = 4,
            focusBlockActive = true,
            focusEndsAtMs = now + 25 * 60_000L,
        )
        assertTrue(prefs.isFocusBlockActive(now))

        // Mid-focus mindless attempt on Instagram -> HOLD
        val mindless = LocalGatekeeperEngine.evaluate(
            appName = ig.displayName,
            latestUserMessage = "just scrolling reels",
            history = emptyList(),
            personality = prefs.personality,
            strictness = prefs.strictness,
            usedMinutesToday = 10,
            isFocusBlockActive = prefs.isFocusBlockActive(now),
            dailyLimitMinutes = 30,
        )
        assertEquals(GatekeeperDecision.HOLD, mindless.decision)

        // Mid-focus lecture request on YouTube -> PASS capped at 30m
        val study = LocalGatekeeperEngine.evaluate(
            appName = yt.displayName,
            latestUserMessage = "Watching a 90 min calculus lecture",
            history = emptyList(),
            personality = prefs.personality,
            strictness = prefs.strictness,
            usedMinutesToday = 10,
            isFocusBlockActive = prefs.isFocusBlockActive(now),
            dailyLimitMinutes = 30,
        )
        assertEquals(GatekeeperDecision.PASS, study.decision)
        assertEquals(30, study.passMinutes)

        // Complete focus session and persist in Room
        repo.recordFocusSession(
            FocusSessionEntity(
                label = "Calculus",
                durationMinutes = 25,
                completedMinutes = 25,
                isPomodoro = true,
                completed = true,
                timestampMs = now + 25 * 60_000L,
                dateKey = todayDateKey(now),
            )
        )
        assertEquals(1, repo.recentFocusSessions.first().size)
    }

    @Test
    fun `workflow 2 - multi-turn negotiation settles on shorter practical pass`() {
        val turn1 = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "Need to reply to a friend's message",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 5,
            isFocusBlockActive = false,
            dailyLimitMinutes = 45,
        )
        assertEquals(GatekeeperDecision.PASS, turn1.decision)
        assertEquals(15, turn1.passMinutes)

        val history = listOf(
            ChatTurn(isUser = true, text = "Need to reply to a friend's message"),
            ChatTurn(isUser = false, text = turn1.message, offeredPassMinutes = turn1.passMinutes),
        )
        val turn2 = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "Can you make it 35 minutes?",
            history = history,
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 5,
            isFocusBlockActive = false,
            dailyLimitMinutes = 45,
        )
        assertEquals(GatekeeperDecision.PASS, turn2.decision)
        assertEquals(25, turn2.passMinutes)
    }

    @Test
    fun `workflow 3 - emergency pass activation and early termination lifecycle`() = runTest {
        val start = 1_700_000_000_000L
        val end = start + EmergencyDuration.ONE_HOUR.minutes * 60_000L
        var prefs = GatekeeperPreferences(
            emergencyExpiresAtMs = end,
            emergencyDurationLabel = EmergencyDuration.ONE_HOUR.label,
        )
        repo.recordEmergencyPass(EmergencyDuration.ONE_HOUR, start, end)

        assertTrue(prefs.isEmergencyActive(start + 1000L))
        assertFalse(prefs.isEmergencyActive(end))

        // User ends emergency pass early after 5 minutes
        val endedAt = start + 5 * 60_000L
        repo.markEmergencyPassEndedEarly(endedAt)
        prefs = prefs.copy(emergencyExpiresAtMs = 0L, emergencyDurationLabel = "")

        assertFalse(prefs.isEmergencyActive(endedAt))
        assertTrue(repo.recentEmergencyLogs.first().single().endedEarly)
    }

    @Test
    fun `workflow 4 - overnight wind-down schedule activates past midnight and deactivates at 7am`() = runTest {
        val yt = InstalledAppInfo("com.google.android.youtube", "YouTube", "Y", 0xFFD96F56)
        repo.saveSchedule(
            name = "Winding down",
            startMinutes = 22 * 60,
            endMinutes = 7 * 60,
            daysMask = DaysMask.EVERY_DAY,
            selectedApps = listOf(yt),
            isEnabled = true,
            templateKey = "wind_down",
        )

        val schedule = repo.schedules.first().single()
        val at11pm = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 5, 23, 0, 0)
        }.timeInMillis
        val at2am = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 6, 2, 0, 0)
        }.timeInMillis
        val at7am = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 6, 7, 0, 0)
        }.timeInMillis

        assertTrue(isScheduleActiveNow(schedule.isEnabled, schedule.startMinutes, schedule.endMinutes, schedule.daysMask, at11pm))
        assertTrue(isScheduleActiveNow(schedule.isEnabled, schedule.startMinutes, schedule.endMinutes, schedule.daysMask, at2am))
        assertFalse(isScheduleActiveNow(schedule.isEnabled, schedule.startMinutes, schedule.endMinutes, schedule.daysMask, at7am))

        // Disabling the schedule immediately stops enforcement
        repo.setScheduleEnabled(schedule.id, false)
        val disabled = repo.schedules.first().single()
        assertFalse(isScheduleActiveNow(disabled.isEnabled, disabled.startMinutes, disabled.endMinutes, disabled.daysMask, at2am))
    }

    @Test
    fun `workflow 5 - user hits daily limit, gets held, then pushes back and receives firm hold`() {
        val initialHold = LocalGatekeeperEngine.evaluate(
            appName = "TikTok",
            latestUserMessage = "just want to scroll for a bit",
            history = emptyList(),
            personality = GatekeeperPersonality.WITTY,
            strictness = 3,
            usedMinutesToday = 60,
            isFocusBlockActive = false,
            dailyLimitMinutes = 60,
        )
        assertEquals(GatekeeperDecision.HOLD, initialHold.decision)

        val history = listOf(
            ChatTurn(isUser = true, text = "just want to scroll for a bit"),
            ChatTurn(isUser = false, text = initialHold.message, offeredPassMinutes = 0),
        )
        val pushback = LocalGatekeeperEngine.evaluate(
            appName = "TikTok",
            latestUserMessage = "pls just 10 minutes I promise",
            history = history,
            personality = GatekeeperPersonality.WITTY,
            strictness = 3,
            usedMinutesToday = 60,
            isFocusBlockActive = false,
            dailyLimitMinutes = 60,
        )
        assertEquals(GatekeeperDecision.HOLD, pushback.decision)
        assertEquals(0, pushback.passMinutes)
    }
}
