package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GatekeeperPersonality(
    val displayName: String,
    val subtitle: String,
    val sampleQuote: String,
    val promptGuidance: String,
) {
    GENTLE(
        displayName = "Gentle",
        subtitle = "Warm and calm",
        sampleQuote = "Take one breath. What do you need here?",
        promptGuidance = "Be warm, empathetic, calm, and supportive. Never scold or shame. Gently reflect the user's real goal back to them."
    ),
    BLUNT(
        displayName = "Blunt",
        subtitle = "Direct and honest",
        sampleQuote = "Worth the detour right now?",
        promptGuidance = "Be concise, direct, honest, and grounded. Skip filler and sugarcoating without being cruel. Cut straight to whether this aligns with their intention."
    ),
    PLAYFUL(
        displayName = "Playful",
        subtitle = "Light and encouraging",
        sampleQuote = "Quick mission or rabbit hole?",
        promptGuidance = "Be upbeat, light, warm, and playfully encouraging. Use subtle humor to break automatic muscle memory without mocking the user."
    ),
    WITTY(
        displayName = "Witty",
        subtitle = "Sharp and clever",
        sampleQuote = "Another 'five-minute' check?",
        promptGuidance = "Be clever, dryly observant, and crisp. Offer a memorable, lightly ironic observation that snaps the user out of autopilot while staying helpful."
    );

    companion object {
        fun fromName(value: String?): GatekeeperPersonality =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GENTLE
    }
}

enum class GatekeeperDecision(val label: String) {
    PASS("Pass granted"),
    WAIT("Wait"),
    HOLD("On hold");

    companion object {
        fun fromName(value: String?): GatekeeperDecision =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WAIT
    }
}

enum class EmergencyDuration(val minutes: Int, val label: String, val caption: String) {
    THIRTY_MIN(30, "30 min", "Short pause"),
    ONE_HOUR(60, "1 hour", "Handle what matters"),
    TWENTY_FOUR_HOURS(24 * 60, "24 hours", "Full day");
}

enum class FocusSkyMode(val label: String, val subtitle: String) {
    SESSION_PROGRESS("Session timer", "Sunrise at start, sunset near end"),
    DEVICE_CLOCK("Device clock", "Follows real time of day");

    companion object {
        fun fromName(value: String?): FocusSkyMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SESSION_PROGRESS
    }
}

fun strictnessLabel(level: Int): String = when (level.coerceIn(1, 5)) {
    1 -> "Lenient"
    2 -> "Easy"
    3 -> "Balanced"
    4 -> "Guarded"
    else -> "Firm"
}

fun strictnessDescription(level: Int): String = when (level.coerceIn(1, 5)) {
    1 -> "Grants passes easily."
    2 -> "Light nudge before opening."
    3 -> "Short passes for clear reasons, brief waits for vague urges."
    4 -> "Pushes back on boredom scrolling."
    else -> "Only purposeful tasks pass."
}

data class GatekeeperPreferences(
    val gatekeeperName: String = "Future Me",
    val personality: GatekeeperPersonality = GatekeeperPersonality.GENTLE,
    val strictness: Int = 3,
    val emergencyExpiresAtMs: Long = 0L,
    val emergencyDurationLabel: String = "",
    val activePassPackage: String = "",
    val activePassAppName: String = "",
    val activePassExpiresAtMs: Long = 0L,
    val activePassTotalMinutes: Int = 0,
    val shareAppLimitContext: Boolean = true,
    val protectionEnabled: Boolean = false,
    val focusBlockActive: Boolean = false,
    val focusEndsAtMs: Long = 0L,
    val focusSkyMode: FocusSkyMode = FocusSkyMode.SESSION_PROGRESS,
) {
    fun isEmergencyActive(nowMs: Long): Boolean = emergencyExpiresAtMs > nowMs
    fun isPassActive(nowMs: Long): Boolean = activePassExpiresAtMs > nowMs && activePassAppName.isNotBlank()
    fun isPassActiveFor(packageName: String, nowMs: Long): Boolean =
        activePassExpiresAtMs > nowMs && activePassPackage == packageName
    fun isFocusBlockActive(nowMs: Long): Boolean = focusBlockActive && focusEndsAtMs > nowMs
}

data class GatekeeperAiResult(
    val decision: GatekeeperDecision,
    val message: String,
    val passMinutes: Int,
    val waitSeconds: Int,
    val alternativeSuggestion: String,
    val followUpQuestion: String,
)

data class InstalledAppInfo(
    val packageName: String,
    val displayName: String,
    val monogram: String,
    val accentHex: Long,
)

val LIMIT_PRESETS_MINUTES = listOf(15, 30, 45, 60, 90, 120, 180)

fun buildMonogram(name: String): String {
    val clean = name.trim()
    if (clean.isBlank()) return "AP"
    return clean.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { clean.take(2).uppercase() }
        .take(2)
}

fun formatMinutesCompact(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

fun formatDurationLong(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "$h hr $m min"
        h == 1 -> "1 hour"
        h > 1 -> "$h hours"
        else -> "$m min"
    }
}

fun formatClock(remainingSeconds: Long): String {
    val safe = remainingSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date(nowMs))
}

enum class FocusPhase {
    SETUP,
    RUNNING,
    PAUSED,
    BREAK_RUNNING,
    COMPLETED;

    companion object {
        fun fromName(value: String?): FocusPhase =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SETUP
    }
}

const val MAX_FOCUS_SECONDS = 24L * 3600L
const val DEFAULT_POMODORO_WORK_SECONDS = 25L * 60L
const val DEFAULT_POMODORO_SHORT_BREAK_SECONDS = 5L * 60L
const val DEFAULT_POMODORO_LONG_BREAK_SECONDS = 15L * 60L
const val DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK = 4

fun computeRemainingSecondsFromDeadline(
    endsAtMs: Long,
    nowMs: Long,
    maxSeconds: Long? = null,
): Long {
    if (endsAtMs <= nowMs) return 0L
    val raw = ((endsAtMs - nowMs) + 999L) / 1000L
    return if (maxSeconds != null && maxSeconds > 0L) raw.coerceAtMost(maxSeconds) else raw
}

fun formatSecondsCompact(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    if (safe == 0L) return "0s"
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        m > 0 -> "${m}m"
        else -> "${s}s"
    }
}

data class TimerStateSnapshot(
    val phase: FocusPhase = FocusPhase.SETUP,
    val startedAtMs: Long = 0L,
    val endsAtMs: Long = 0L,
    val totalSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val selectedDurationSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val pausedRemainingSeconds: Long = 0L,
    val pausedFromBreak: Boolean = false,
    val label: String = "",
    val isPomodoro: Boolean = true,
    val pomodoroWorkSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val pomodoroShortBreakSeconds: Long = DEFAULT_POMODORO_SHORT_BREAK_SECONDS,
    val pomodoroLongBreakSeconds: Long = DEFAULT_POMODORO_LONG_BREAK_SECONDS,
    val pomodoroRoundsBeforeLongBreak: Int = DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK,
    val pomodoroRound: Int = 1,
    val isLongBreak: Boolean = false,
    val autoAdvancePomodoro: Boolean = true,
    val activeSessionId: String = "",
    val completedFocusMinutes: Int = 0,
    val completedBreak: Boolean = false,
    val pendingLongBreak: Boolean = false,
    val pendingNextRound: Boolean = false,
) {
    /**
     * Gatekeeper Focus blocking is strictly active ONLY during a live, unexpired work phase.
     * Never true while PAUSED, BREAK_RUNNING, SETUP, COMPLETED, or after endsAtMs.
     */
    fun isFocusBlockActive(nowMs: Long): Boolean =
        phase == FocusPhase.RUNNING && endsAtMs > nowMs

    fun remainingSeconds(nowMs: Long): Long = when (phase) {
        FocusPhase.RUNNING, FocusPhase.BREAK_RUNNING -> computeRemainingSecondsFromDeadline(
            endsAtMs = endsAtMs,
            nowMs = nowMs,
            maxSeconds = totalSeconds.takeIf { it > 0L },
        )
        FocusPhase.PAUSED -> pausedRemainingSeconds.coerceAtLeast(0L)
        FocusPhase.SETUP -> selectedDurationSeconds.coerceAtLeast(0L)
        FocusPhase.COMPLETED -> 0L
    }

    fun isBreakLongForCurrentRound(): Boolean {
        val cycle = pomodoroRoundsBeforeLongBreak.coerceAtLeast(1)
        return pomodoroRound.coerceAtLeast(1) % cycle == 0
    }

    fun nextBreakDurationSeconds(forceLong: Boolean? = null): Long {
        val longBreak = forceLong ?: isBreakLongForCurrentRound()
        return (if (longBreak) pomodoroLongBreakSeconds else pomodoroShortBreakSeconds).coerceAtLeast(60L)
    }

    fun phaseDisplayTitle(): String {
        val totalRounds = pomodoroRoundsBeforeLongBreak.coerceAtLeast(1)
        val round = pomodoroRound.coerceAtLeast(1)
        return when (phase) {
            FocusPhase.RUNNING -> if (isPomodoro) "Focus · $round/$totalRounds" else label.ifBlank { "Focus" }
            FocusPhase.BREAK_RUNNING -> if (isLongBreak) "Long break" else "Short break"
            FocusPhase.PAUSED -> if (pausedFromBreak) "Break paused" else "Focus paused"
            FocusPhase.COMPLETED -> when {
                completedBreak -> "Break complete"
                isPomodoro -> "Focus complete · $round/$totalRounds"
                else -> "Focus complete"
            }
            FocusPhase.SETUP -> if (isPomodoro) "Pomodoro" else "Focus"
        }
    }
}

data class TimerCompletionOutcome(
    val nextState: TimerStateSnapshot,
    val shouldRecordFocusSession: Boolean,
    val sessionIdToRecord: String,
    val sessionLabel: String,
    val sessionMinutes: Int,
    val sessionIsPomodoro: Boolean,
    val sessionTimestampMs: Long,
    val notificationTitle: String,
    val notificationBody: String,
    val nextAction: String?,
    val nextActionLabel: String?,
)

/**
 * Pure Pomodoro / Focus completion transition. Returns null if the timer is not currently expired.
 */
fun computeCompletedTransition(
    snapshot: TimerStateSnapshot,
    nowMs: Long,
    nextSessionIdGenerator: () -> String = { java.util.UUID.randomUUID().toString() },
): TimerCompletionOutcome? {
    if (snapshot.phase != FocusPhase.RUNNING && snapshot.phase != FocusPhase.BREAK_RUNNING) return null
    if (snapshot.endsAtMs <= 0L || nowMs < snapshot.endsAtMs) return null

    val completedAtMs = snapshot.endsAtMs
    val totalRounds = snapshot.pomodoroRoundsBeforeLongBreak.coerceAtLeast(1)
    val round = snapshot.pomodoroRound.coerceAtLeast(1)

    return if (snapshot.phase == FocusPhase.RUNNING) {
        val completedMins = ((snapshot.totalSeconds + 59L) / 60L).toInt().coerceAtLeast(1)
        val dedupeId = snapshot.activeSessionId.ifBlank {
            "focus_${snapshot.startedAtMs}_${snapshot.endsAtMs}_${snapshot.totalSeconds}"
        }
        val sessionLabel = snapshot.label.ifBlank { "Focus" }

        if (snapshot.isPomodoro) {
            val longBreak = snapshot.isBreakLongForCurrentRound()
            val breakSeconds = (if (longBreak) snapshot.pomodoroLongBreakSeconds else snapshot.pomodoroShortBreakSeconds)
                .coerceAtLeast(60L)
            val breakLabel = if (longBreak) "Long break" else "Short break"

            if (snapshot.autoAdvancePomodoro) {
                val next = snapshot.copy(
                    phase = FocusPhase.BREAK_RUNNING,
                    startedAtMs = nowMs,
                    endsAtMs = nowMs + breakSeconds * 1000L,
                    totalSeconds = breakSeconds,
                    pausedRemainingSeconds = 0L,
                    pausedFromBreak = false,
                    isLongBreak = longBreak,
                    activeSessionId = nextSessionIdGenerator(),
                    completedFocusMinutes = completedMins,
                    completedBreak = false,
                    pendingLongBreak = false,
                    pendingNextRound = false,
                )
                TimerCompletionOutcome(
                    nextState = next,
                    shouldRecordFocusSession = true,
                    sessionIdToRecord = dedupeId,
                    sessionLabel = sessionLabel,
                    sessionMinutes = completedMins,
                    sessionIsPomodoro = true,
                    sessionTimestampMs = completedAtMs,
                    notificationTitle = "Round $round/$totalRounds complete",
                    notificationBody = "$breakLabel started (${formatSecondsCompact(breakSeconds)}).",
                    nextAction = "SKIP_BREAK",
                    nextActionLabel = "Skip break",
                )
            } else {
                val next = snapshot.copy(
                    phase = FocusPhase.COMPLETED,
                    startedAtMs = 0L,
                    endsAtMs = 0L,
                    pausedRemainingSeconds = 0L,
                    pausedFromBreak = false,
                    isLongBreak = longBreak,
                    activeSessionId = "",
                    completedFocusMinutes = completedMins,
                    completedBreak = false,
                    pendingLongBreak = longBreak,
                    pendingNextRound = false,
                )
                TimerCompletionOutcome(
                    nextState = next,
                    shouldRecordFocusSession = true,
                    sessionIdToRecord = dedupeId,
                    sessionLabel = sessionLabel,
                    sessionMinutes = completedMins,
                    sessionIsPomodoro = true,
                    sessionTimestampMs = completedAtMs,
                    notificationTitle = "Round $round/$totalRounds complete",
                    notificationBody = "Great work. Ready for a ${formatSecondsCompact(breakSeconds)} ${breakLabel.lowercase(Locale.US)}?",
                    nextAction = "START_BREAK",
                    nextActionLabel = "Start ${breakLabel.lowercase(Locale.US)}",
                )
            }
        } else {
            val next = snapshot.copy(
                phase = FocusPhase.COMPLETED,
                startedAtMs = 0L,
                endsAtMs = 0L,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                isLongBreak = false,
                activeSessionId = "",
                completedFocusMinutes = completedMins,
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
            TimerCompletionOutcome(
                nextState = next,
                shouldRecordFocusSession = true,
                sessionIdToRecord = dedupeId,
                sessionLabel = sessionLabel,
                sessionMinutes = completedMins,
                sessionIsPomodoro = false,
                sessionTimestampMs = completedAtMs,
                notificationTitle = "Focus session complete",
                notificationBody = "$sessionLabel finished (${formatMinutesCompact(completedMins)}).",
                nextAction = null,
                nextActionLabel = null,
            )
        }
    } else {
        // BREAK_RUNNING completed
        val nextRound = if (snapshot.isLongBreak) 1 else round + 1
        val workSeconds = snapshot.pomodoroWorkSeconds.coerceAtLeast(60L)
        val finishedBreakLabel = if (snapshot.isLongBreak) "Long break" else "Short break"

        if (snapshot.isPomodoro && snapshot.autoAdvancePomodoro) {
            val next = snapshot.copy(
                phase = FocusPhase.RUNNING,
                startedAtMs = nowMs,
                endsAtMs = nowMs + workSeconds * 1000L,
                totalSeconds = workSeconds,
                selectedDurationSeconds = workSeconds,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = nextRound,
                isLongBreak = false,
                activeSessionId = nextSessionIdGenerator(),
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
            TimerCompletionOutcome(
                nextState = next,
                shouldRecordFocusSession = false,
                sessionIdToRecord = "",
                sessionLabel = snapshot.label.ifBlank { "Focus" },
                sessionMinutes = 0,
                sessionIsPomodoro = true,
                sessionTimestampMs = completedAtMs,
                notificationTitle = "$finishedBreakLabel finished",
                notificationBody = "Focus round $nextRound/$totalRounds started (${formatSecondsCompact(workSeconds)}).",
                nextAction = "PAUSE",
                nextActionLabel = "Pause",
            )
        } else {
            val next = snapshot.copy(
                phase = FocusPhase.COMPLETED,
                startedAtMs = 0L,
                endsAtMs = 0L,
                totalSeconds = workSeconds,
                selectedDurationSeconds = workSeconds,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = nextRound,
                isLongBreak = false,
                activeSessionId = "",
                completedBreak = true,
                pendingLongBreak = false,
                pendingNextRound = true,
            )
            TimerCompletionOutcome(
                nextState = next,
                shouldRecordFocusSession = false,
                sessionIdToRecord = "",
                sessionLabel = snapshot.label.ifBlank { "Focus" },
                sessionMinutes = 0,
                sessionIsPomodoro = snapshot.isPomodoro,
                sessionTimestampMs = completedAtMs,
                notificationTitle = "$finishedBreakLabel finished",
                notificationBody = "Ready for focus round $nextRound/$totalRounds?",
                nextAction = "START_NEXT_ROUND",
                nextActionLabel = "Start focus",
            )
        }
    }
}
