package com.example.timer

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FocusPhase
import com.example.data.FocusSessionEntity
import com.example.data.PreferencesRepository
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.TimerStateSnapshot
import com.example.service.FocusTimerController
import com.example.service.FocusTimerReceiver
import com.example.service.FocusTimerService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TimerPersistenceAndServiceTest {
    private lateinit var context: Application
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var db: ThresholdDatabase
    private lateinit var localRepo: ThresholdLocalRepository

    @Before
    fun setUp() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            prefsRepo = PreferencesRepository(context)
            db = ThresholdDatabase.getInstance(context)
            localRepo = ThresholdLocalRepository(db)
            db.focusSessionDao().clearAll()
            prefsRepo.saveTimerState(TimerStateSnapshot(), System.currentTimeMillis())
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            FocusTimerService.cancelCompletionAlarm(context)
            FocusTimerService.cancelCompletionNotification(context)
            db.focusSessionDao().clearAll()
            prefsRepo.saveTimerState(TimerStateSnapshot(), System.currentTimeMillis())
        }
    }

    @Test
    fun fullTimerStateRoundTrip_andFocusBlockSync() = runBlocking {
        val now = System.currentTimeMillis()
        val snapshot = TimerStateSnapshot(
            phase = FocusPhase.RUNNING,
            startedAtMs = now,
            endsAtMs = now + 25 * 60_000L,
            totalSeconds = 25 * 60L,
            selectedDurationSeconds = 25 * 60L,
            label = "Writing spec",
            isPomodoro = true,
            pomodoroWorkSeconds = 30 * 60L,
            pomodoroShortBreakSeconds = 7 * 60L,
            pomodoroLongBreakSeconds = 20 * 60L,
            pomodoroRoundsBeforeLongBreak = 3,
            pomodoroRound = 2,
            autoAdvancePomodoro = false,
            activeSessionId = "roundtrip-1",
        )

        prefsRepo.saveTimerState(snapshot, now)
        val restored = prefsRepo.getTimerState()
        val prefs = prefsRepo.preferencesFlow.first()

        assertEquals(FocusPhase.RUNNING, restored.phase)
        assertEquals("Writing spec", restored.label)
        assertEquals(30 * 60L, restored.pomodoroWorkSeconds)
        assertEquals(7 * 60L, restored.pomodoroShortBreakSeconds)
        assertEquals(20 * 60L, restored.pomodoroLongBreakSeconds)
        assertEquals(3, restored.pomodoroRoundsBeforeLongBreak)
        assertEquals(2, restored.pomodoroRound)
        assertFalse(restored.autoAdvancePomodoro)
        assertEquals("roundtrip-1", restored.activeSessionId)
        assertTrue(prefs.focusBlockActive)
        assertEquals(snapshot.endsAtMs, prefs.focusEndsAtMs)
    }

    @Test
    fun pauseAndResume_disablesFocusBlockWhilePausedAndPreservesRemaining() = runBlocking {
        val start = System.currentTimeMillis()
        val started = FocusTimerController.startFocus(
            context = context,
            durationSecondsOverride = 10 * 60L,
            labelOverride = "Deep work",
            nowMs = start,
        )
        assertEquals(FocusPhase.RUNNING, started.phase)
        assertTrue(prefsRepo.preferencesFlow.first().focusBlockActive)

        val pauseAt = start + 3 * 60_000L
        val paused = FocusTimerController.pause(context, nowMs = pauseAt)
        assertEquals(FocusPhase.PAUSED, paused.phase)
        assertEquals(7 * 60L, paused.pausedRemainingSeconds)
        assertFalse(paused.pausedFromBreak)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)

        val resumeAt = pauseAt + 2 * 60_000L
        val resumed = FocusTimerController.resume(context, nowMs = resumeAt)
        assertEquals(FocusPhase.RUNNING, resumed.phase)
        assertEquals(resumeAt + 7 * 60_000L, resumed.endsAtMs)
        assertTrue(prefsRepo.preferencesFlow.first().focusBlockActive)
    }

    @Test
    fun pauseAndResumeDuringBreak_returnsToBreakWithoutFocusBlock() = runBlocking {
        val start = System.currentTimeMillis()
        val breakState = FocusTimerController.startBreak(context, forceLong = false, nowMs = start)
        assertEquals(FocusPhase.BREAK_RUNNING, breakState.phase)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)

        val paused = FocusTimerController.pause(context, nowMs = start + 60_000L)
        assertEquals(FocusPhase.PAUSED, paused.phase)
        assertTrue(paused.pausedFromBreak)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)

        val resumed = FocusTimerController.resume(context, nowMs = start + 120_000L)
        assertEquals(FocusPhase.BREAK_RUNNING, resumed.phase)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)
    }

    @Test
    fun reconcileExpiredTimer_recordsSessionExactlyOnceIdempotently() = runBlocking {
        val start = System.currentTimeMillis() - 30 * 60_000L
        val endsAt = start + 25 * 60_000L
        prefsRepo.saveTimerState(
            TimerStateSnapshot(
                phase = FocusPhase.RUNNING,
                startedAtMs = start,
                endsAtMs = endsAt,
                totalSeconds = 25 * 60L,
                selectedDurationSeconds = 25 * 60L,
                label = "Algorithm study",
                isPomodoro = true,
                autoAdvancePomodoro = true,
                pomodoroRound = 1,
                activeSessionId = "idempotent-session-1",
            ),
            nowMs = start,
        )

        val first = FocusTimerController.reconcile(context, nowMs = endsAt + 5_000L, postNotification = false)
        assertEquals(FocusPhase.BREAK_RUNNING, first.phase)

        // Second reconcile after expiry must NOT double-insert the finished focus session
        FocusTimerController.reconcile(context, nowMs = endsAt + 10_000L, postNotification = false)
        // Even calling repository directly with same sessionId must be rejected
        val insertedAgain = localRepo.recordFocusSessionIdempotent(
            FocusSessionEntity(
                label = "Algorithm study",
                durationMinutes = 25,
                completedMinutes = 25,
                isPomodoro = true,
                completed = true,
                sessionId = "idempotent-session-1",
            )
        )
        assertFalse(insertedAgain)

        val sessions = db.focusSessionDao().observeRecent().first()
        assertEquals(1, sessions.size)
        assertEquals("idempotent-session-1", sessions.first().sessionId)
        assertEquals(25, sessions.first().completedMinutes)
    }

    @Test
    fun clearExpiredFocusBlock_removesGhostBlockFlag() = runBlocking {
        val past = System.currentTimeMillis() - 60_000L
        prefsRepo.saveTimerState(
            TimerStateSnapshot(
                phase = FocusPhase.RUNNING,
                startedAtMs = past - 300_000L,
                endsAtMs = past,
                totalSeconds = 300L,
            ),
            nowMs = past - 10_000L,
        )
        assertTrue(prefsRepo.preferencesFlow.first().focusBlockActive)

        val cleared = prefsRepo.clearExpiredFocusBlock(System.currentTimeMillis())
        assertTrue(cleared)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)
        assertEquals(0L, prefsRepo.preferencesFlow.first().focusEndsAtMs)
    }

    @Test
    fun rapidStartStopStart_serializedWithoutGhostBlock() = runBlocking {
        val now = System.currentTimeMillis()
        // Run concurrent start/stop cycles and finish with an explicit stop
        listOf(
            async { FocusTimerController.startFocus(context, 300L, "A", now) },
            async { FocusTimerController.endEarly(context, now + 10) },
            async { FocusTimerController.startFocus(context, 600L, "B", now + 20) },
        ).awaitAll()
        val finalStopped = FocusTimerController.endEarly(context, now + 30)

        assertEquals(FocusPhase.SETUP, finalStopped.phase)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)
    }

    @Test
    fun notificationChannelsAndOngoingActions_areConfiguredProperly() = runBlocking {
        FocusTimerService.createNotificationChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java)!!
        val ongoing = nm.getNotificationChannel(FocusTimerService.CHANNEL_ONGOING)
        val complete = nm.getNotificationChannel(FocusTimerService.CHANNEL_COMPLETE)

        assertNotNull(ongoing)
        assertEquals(NotificationManager.IMPORTANCE_LOW, ongoing!!.importance)
        assertNotNull(complete)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, complete!!.importance)

        val now = System.currentTimeMillis()
        val running = TimerStateSnapshot(
            phase = FocusPhase.RUNNING,
            startedAtMs = now,
            endsAtMs = now + 25 * 60_000L,
            totalSeconds = 25 * 60L,
            isPomodoro = true,
            pomodoroRound = 1,
            pomodoroRoundsBeforeLongBreak = 4,
            label = "Build M1",
        )
        val notif = FocusTimerService.buildOngoingNotification(context, running, now)
        assertEquals("Focus · 1/4", notif.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notif.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(notif.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(2, notif.actions.size)
        assertEquals("Pause", notif.actions[0].title.toString())
        assertEquals("Stop", notif.actions[1].title.toString())
    }

    @Test
    fun receiverActions_driveFullPauseResumeSkipAndStartCycle() = runBlocking {
        val now = System.currentTimeMillis()
        FocusTimerController.startFocus(context, 15 * 60L, "Focus test", now)

        FocusTimerReceiver.handleAction(context, FocusTimerService.ACTION_PAUSE, now + 60_000L)
        assertEquals(FocusPhase.PAUSED, prefsRepo.getTimerState().phase)

        FocusTimerReceiver.handleAction(context, FocusTimerService.ACTION_RESUME, now + 120_000L)
        assertEquals(FocusPhase.RUNNING, prefsRepo.getTimerState().phase)

        FocusTimerReceiver.handleAction(context, FocusTimerService.ACTION_START_BREAK, now + 180_000L)
        assertEquals(FocusPhase.BREAK_RUNNING, prefsRepo.getTimerState().phase)

        FocusTimerReceiver.handleAction(context, FocusTimerService.ACTION_SKIP_BREAK, now + 240_000L)
        val afterSkip = prefsRepo.getTimerState()
        assertEquals(FocusPhase.SETUP, afterSkip.phase)
        assertEquals(2, afterSkip.pomodoroRound)

        FocusTimerReceiver.handleAction(context, FocusTimerService.ACTION_START_NEXT_ROUND, now + 250_000L)
        assertEquals(FocusPhase.RUNNING, prefsRepo.getTimerState().phase)

        FocusTimerReceiver.handleAction(context, FocusTimerService.ACTION_STOP, now + 260_000L)
        assertEquals(FocusPhase.SETUP, prefsRepo.getTimerState().phase)
    }

    @Test
    fun onStartCommandActionSync_inActiveAndPausedStates_doesNotRestartServiceLoop() = runBlocking {
        val now = System.currentTimeMillis()
        val states = listOf(
            TimerStateSnapshot(
                phase = FocusPhase.RUNNING,
                startedAtMs = now,
                endsAtMs = now + 10 * 60_000L,
                totalSeconds = 10 * 60L,
                selectedDurationSeconds = 10 * 60L,
                activeSessionId = "loop-check-running",
            ),
            TimerStateSnapshot(
                phase = FocusPhase.BREAK_RUNNING,
                startedAtMs = now,
                endsAtMs = now + 5 * 60_000L,
                totalSeconds = 5 * 60L,
                selectedDurationSeconds = 25 * 60L,
                activeSessionId = "loop-check-break",
            ),
            TimerStateSnapshot(
                phase = FocusPhase.PAUSED,
                totalSeconds = 10 * 60L,
                selectedDurationSeconds = 10 * 60L,
                pausedRemainingSeconds = 5 * 60L,
                pausedFromBreak = false,
                activeSessionId = "loop-check-paused",
            ),
        )

        val shadowApp = org.robolectric.Shadows.shadowOf(context)
        for (snapshot in states) {
            prefsRepo.saveTimerState(snapshot, now)
            shadowApp.clearStartedServices()

            val controller = org.robolectric.Robolectric.buildService(FocusTimerService::class.java).create()
            val syncIntent = android.content.Intent(context, FocusTimerService::class.java).apply {
                action = FocusTimerService.ACTION_SYNC
            }
            controller.get().onStartCommand(syncIntent, 0, 1)

            // Wait briefly for the service coroutine (Dispatchers.Default) to run reconcile(...)
            kotlinx.coroutines.delay(250L)

            val restarted = shadowApp.nextStartedService
            assertEquals(
                "FocusTimerService.onStartCommand(ACTION_SYNC) must not re-start itself in phase=${snapshot.phase}",
                null,
                restarted,
            )
            controller.destroy()
        }
    }

    @Test
    fun pauseWhenDeadlineExpired_reconcilesInsteadOfResurrectingOneSecond() = runBlocking {
        val now = System.currentTimeMillis()
        val start = now - 30 * 60_000L
        val endsAt = start + 25 * 60_000L
        prefsRepo.saveTimerState(
            TimerStateSnapshot(
                phase = FocusPhase.RUNNING,
                startedAtMs = start,
                endsAtMs = endsAt,
                totalSeconds = 25 * 60L,
                selectedDurationSeconds = 25 * 60L,
                label = "Expired before pause",
                isPomodoro = false,
                activeSessionId = "expired-pause-1",
            ),
            nowMs = start,
        )

        val result = FocusTimerController.pause(context, nowMs = now)
        assertEquals(FocusPhase.COMPLETED, result.phase)
        assertEquals(0L, result.pausedRemainingSeconds)
        assertFalse(prefsRepo.preferencesFlow.first().focusBlockActive)
        val sessions = db.focusSessionDao().observeRecent().first()
        assertEquals(1, sessions.size)
        assertTrue(sessions.first().completed)
        assertEquals("expired-pause-1", sessions.first().sessionId)
    }

    @Test
    fun reconcileAndEndEarlyRace_neverRecordsConflictingCompletedState() = runBlocking {
        val now = System.currentTimeMillis()
        val start = now - 30 * 60_000L
        val endsAt = start + 25 * 60_000L
        prefsRepo.saveTimerState(
            TimerStateSnapshot(
                phase = FocusPhase.RUNNING,
                startedAtMs = start,
                endsAtMs = endsAt,
                totalSeconds = 25 * 60L,
                selectedDurationSeconds = 25 * 60L,
                label = "Race test",
                isPomodoro = false,
                activeSessionId = "race-session-1",
            ),
            nowMs = start,
        )

        // End early first, simulating endEarly winning the CAS before reconcile executes
        val afterEndEarly = FocusTimerController.endEarly(context, nowMs = now)
        assertEquals(FocusPhase.SETUP, afterEndEarly.phase)

        // Reconcile afterward must NOT insert a completed = true row
        val afterReconcile = FocusTimerController.reconcile(
            context = context,
            nowMs = now + 1_000L,
            postNotification = false,
            syncService = false,
        )
        assertEquals(FocusPhase.SETUP, afterReconcile.phase)

        val sessions = db.focusSessionDao().observeRecent().first()
        assertTrue(
            "No completed=true row should exist when endEarly won before reconcile",
            sessions.none { it.completed },
        )
    }
}
