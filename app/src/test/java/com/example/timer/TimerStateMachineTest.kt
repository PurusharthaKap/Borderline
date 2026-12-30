package com.example.timer

import com.example.data.DEFAULT_POMODORO_LONG_BREAK_SECONDS
import com.example.data.DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK
import com.example.data.DEFAULT_POMODORO_SHORT_BREAK_SECONDS
import com.example.data.DEFAULT_POMODORO_WORK_SECONDS
import com.example.data.FocusPhase
import com.example.data.TimerStateSnapshot
import com.example.data.computeCompletedTransition
import com.example.data.computeRemainingSecondsFromDeadline
import com.example.data.formatSecondsCompact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateMachineTest {

    @Test
    fun deadlineRemaining_calculatesWithoutDriftAndClampsAtZero() {
        val now = 1_700_000_000_000L
        assertEquals(0L, computeRemainingSecondsFromDeadline(now, now))
        assertEquals(0L, computeRemainingSecondsFromDeadline(now - 5_000L, now))
        assertEquals(1L, computeRemainingSecondsFromDeadline(now + 1L, now))
        assertEquals(1L, computeRemainingSecondsFromDeadline(now + 1_000L, now))
        assertEquals(2L, computeRemainingSecondsFromDeadline(now + 1_001L, now))
        // Simulate 5-minute Doze sleep on a 25-minute timer
        val endsAt = now + 25 * 60_000L
        assertEquals(20 * 60L, computeRemainingSecondsFromDeadline(endsAt, now + 5 * 60_000L))
    }

    @Test
    fun isFocusBlockActive_onlyTrueDuringLiveUnexpiredWorkPhase() {
        val now = 1_000_000L
        val future = now + 60_000L
        val past = now - 1_000L

        assertTrue(TimerStateSnapshot(phase = FocusPhase.RUNNING, endsAtMs = future).isFocusBlockActive(now))
        assertFalse(TimerStateSnapshot(phase = FocusPhase.RUNNING, endsAtMs = past).isFocusBlockActive(now))
        assertFalse(TimerStateSnapshot(phase = FocusPhase.RUNNING, endsAtMs = now).isFocusBlockActive(now))
        assertFalse(TimerStateSnapshot(phase = FocusPhase.PAUSED, endsAtMs = future).isFocusBlockActive(now))
        assertFalse(TimerStateSnapshot(phase = FocusPhase.BREAK_RUNNING, endsAtMs = future).isFocusBlockActive(now))
        assertFalse(TimerStateSnapshot(phase = FocusPhase.SETUP, endsAtMs = future).isFocusBlockActive(now))
        assertFalse(TimerStateSnapshot(phase = FocusPhase.COMPLETED, endsAtMs = future).isFocusBlockActive(now))
    }

    @Test
    fun pomodoroAutoAdvance_cyclesWorkShortBreaksLongBreakAndResetsToRoundOne() {
        var nextId = 0
        val idGen = { "session-${++nextId}" }
        var now = 1_700_000_000_000L

        var state = TimerStateSnapshot(
            phase = FocusPhase.RUNNING,
            startedAtMs = now,
            endsAtMs = now + DEFAULT_POMODORO_WORK_SECONDS * 1000L,
            totalSeconds = DEFAULT_POMODORO_WORK_SECONDS,
            selectedDurationSeconds = DEFAULT_POMODORO_WORK_SECONDS,
            isPomodoro = true,
            pomodoroWorkSeconds = DEFAULT_POMODORO_WORK_SECONDS,
            pomodoroShortBreakSeconds = DEFAULT_POMODORO_SHORT_BREAK_SECONDS,
            pomodoroLongBreakSeconds = DEFAULT_POMODORO_LONG_BREAK_SECONDS,
            pomodoroRoundsBeforeLongBreak = DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK,
            pomodoroRound = 1,
            autoAdvancePomodoro = true,
            activeSessionId = "work-1",
        )

        // Rounds 1, 2, 3 -> short breaks -> next work round
        for (round in 1..3) {
            assertEquals("Focus · $round/4", state.phaseDisplayTitle())
            assertNull(computeCompletedTransition(state, state.endsAtMs - 1L, idGen))

            now = state.endsAtMs
            val workDone = computeCompletedTransition(state, now, idGen)
            assertNotNull(workDone)
            assertTrue(workDone!!.shouldRecordFocusSession)
            assertEquals(25, workDone.sessionMinutes)
            assertEquals(FocusPhase.BREAK_RUNNING, workDone.nextState.phase)
            assertFalse(workDone.nextState.isLongBreak)
            assertEquals(DEFAULT_POMODORO_SHORT_BREAK_SECONDS, workDone.nextState.totalSeconds)
            assertEquals("Short break", workDone.nextState.phaseDisplayTitle())

            state = workDone.nextState
            now = state.endsAtMs
            val breakDone = computeCompletedTransition(state, now, idGen)
            assertNotNull(breakDone)
            assertFalse(breakDone!!.shouldRecordFocusSession)
            assertEquals(FocusPhase.RUNNING, breakDone.nextState.phase)
            assertEquals(round + 1, breakDone.nextState.pomodoroRound)
            assertEquals(DEFAULT_POMODORO_WORK_SECONDS, breakDone.nextState.totalSeconds)
            state = breakDone.nextState
        }

        // Round 4 -> long break -> wraps back to round 1
        assertEquals("Focus · 4/4", state.phaseDisplayTitle())
        now = state.endsAtMs
        val round4Done = computeCompletedTransition(state, now, idGen)!!
        assertTrue(round4Done.shouldRecordFocusSession)
        assertEquals(FocusPhase.BREAK_RUNNING, round4Done.nextState.phase)
        assertTrue(round4Done.nextState.isLongBreak)
        assertEquals(DEFAULT_POMODORO_LONG_BREAK_SECONDS, round4Done.nextState.totalSeconds)
        assertEquals("Long break", round4Done.nextState.phaseDisplayTitle())

        now = round4Done.nextState.endsAtMs
        val longBreakDone = computeCompletedTransition(round4Done.nextState, now, idGen)!!
        assertFalse(longBreakDone.shouldRecordFocusSession)
        assertEquals(FocusPhase.RUNNING, longBreakDone.nextState.phase)
        assertEquals(1, longBreakDone.nextState.pomodoroRound)
        assertFalse(longBreakDone.nextState.isLongBreak)
    }

    @Test
    fun pomodoroManualAdvance_entersCompletedWithPendingBreakAndNextRound() {
        val now = 1_700_000_000_000L
        val work = TimerStateSnapshot(
            phase = FocusPhase.RUNNING,
            startedAtMs = now,
            endsAtMs = now + 1500_000L,
            totalSeconds = 1500L,
            isPomodoro = true,
            pomodoroRoundsBeforeLongBreak = 2,
            pomodoroRound = 2,
            autoAdvancePomodoro = false,
            activeSessionId = "manual-work-2",
        )

        val workDone = computeCompletedTransition(work, work.endsAtMs)!!
        assertEquals(FocusPhase.COMPLETED, workDone.nextState.phase)
        assertTrue(workDone.nextState.pendingLongBreak)
        assertEquals("START_BREAK", workDone.nextAction)
        assertEquals("Start long break", workDone.nextActionLabel)

        val breakRunning = workDone.nextState.copy(
            phase = FocusPhase.BREAK_RUNNING,
            startedAtMs = work.endsAtMs,
            endsAtMs = work.endsAtMs + 900_000L,
            totalSeconds = 900L,
            isLongBreak = true,
            pendingLongBreak = false,
        )
        val breakDone = computeCompletedTransition(breakRunning, breakRunning.endsAtMs)!!
        assertEquals(FocusPhase.COMPLETED, breakDone.nextState.phase)
        assertTrue(breakDone.nextState.completedBreak)
        assertTrue(breakDone.nextState.pendingNextRound)
        assertEquals(1, breakDone.nextState.pomodoroRound)
        assertEquals("START_NEXT_ROUND", breakDone.nextAction)
    }

    @Test
    fun regularTimerCompletion_doesNotStartBreak() {
        val now = 1_700_000_000_000L
        val regular = TimerStateSnapshot(
            phase = FocusPhase.RUNNING,
            startedAtMs = now,
            endsAtMs = now + 90 * 60_000L,
            totalSeconds = 90 * 60L,
            isPomodoro = false,
            label = "Deep writing",
            activeSessionId = "reg-1",
        )
        val done = computeCompletedTransition(regular, regular.endsAtMs)!!
        assertEquals(FocusPhase.COMPLETED, done.nextState.phase)
        assertEquals(90, done.sessionMinutes)
        assertFalse(done.sessionIsPomodoro)
        assertNull(done.nextAction)
        assertEquals("1h 30m", formatSecondsCompact(90 * 60L))
        assertEquals("0s", formatSecondsCompact(0L))
        assertEquals("45s", formatSecondsCompact(45L))
        assertEquals("2h", formatSecondsCompact(2 * 3600L))
    }

    @Test
    fun pausedPhaseDisplayTitle_distinguishesFocusFromBreak() {
        assertEquals("Focus paused", TimerStateSnapshot(phase = FocusPhase.PAUSED, pausedFromBreak = false).phaseDisplayTitle())
        assertEquals("Break paused", TimerStateSnapshot(phase = FocusPhase.PAUSED, pausedFromBreak = true).phaseDisplayTitle())
    }

    @Test
    fun backwardClockSkew_capsRemainingSecondsAtTotalSeconds() {
        val startedAt = 1_700_000_000_000L
        val totalSeconds = 25L * 60L
        val endsAt = startedAt + totalSeconds * 1000L
        val skewedBackNow = startedAt - 10 * 60_000L

        assertEquals(
            totalSeconds,
            computeRemainingSecondsFromDeadline(endsAt, skewedBackNow, maxSeconds = totalSeconds),
        )
        val running = TimerStateSnapshot(
            phase = FocusPhase.RUNNING,
            startedAtMs = startedAt,
            endsAtMs = endsAt,
            totalSeconds = totalSeconds,
            selectedDurationSeconds = totalSeconds,
        )
        assertEquals(totalSeconds, running.remainingSeconds(skewedBackNow))
    }
}
