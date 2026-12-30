package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.thresholdDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "threshold_preferences"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val GATEKEEPER_NAME = stringPreferencesKey("gatekeeper_name")
        val PERSONALITY = stringPreferencesKey("gatekeeper_personality")
        val STRICTNESS = intPreferencesKey("gatekeeper_strictness")
        val EMERGENCY_EXPIRES_MS = longPreferencesKey("emergency_expires_ms")
        val EMERGENCY_LABEL = stringPreferencesKey("emergency_label")
        val ACTIVE_PASS_PACKAGE = stringPreferencesKey("active_pass_package")
        val ACTIVE_PASS_NAME = stringPreferencesKey("active_pass_name")
        val ACTIVE_PASS_EXPIRES_MS = longPreferencesKey("active_pass_expires_ms")
        val ACTIVE_PASS_MINUTES = intPreferencesKey("active_pass_minutes")
        val SHARE_SINGLE_APP_LIMIT = booleanPreferencesKey("share_single_app_limit")
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val PROTECTION_USER_PAUSED = booleanPreferencesKey("protection_user_paused")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val FOCUS_BLOCK_ACTIVE = booleanPreferencesKey("focus_block_active")
        val FOCUS_ENDS_MS = longPreferencesKey("focus_ends_ms")
        val FOCUS_SKY_MODE = stringPreferencesKey("focus_sky_mode")

        // Full Focus / Pomodoro timer snapshot keys
        val TIMER_PHASE = stringPreferencesKey("timer_phase")
        val TIMER_STARTED_AT_MS = longPreferencesKey("timer_started_at_ms")
        val TIMER_ENDS_AT_MS = longPreferencesKey("timer_ends_at_ms")
        val TIMER_TOTAL_SECONDS = longPreferencesKey("timer_total_seconds")
        val TIMER_SELECTED_DURATION_SECONDS = longPreferencesKey("timer_selected_duration_seconds")
        val TIMER_PAUSED_REMAINING_SECONDS = longPreferencesKey("timer_paused_remaining_seconds")
        val TIMER_PAUSED_FROM_BREAK = booleanPreferencesKey("timer_paused_from_break")
        val TIMER_LABEL = stringPreferencesKey("timer_label")
        val TIMER_IS_POMODORO = booleanPreferencesKey("timer_is_pomodoro")
        val TIMER_POMODORO_WORK_SECONDS = longPreferencesKey("timer_pomodoro_work_seconds")
        val TIMER_POMODORO_SHORT_BREAK_SECONDS = longPreferencesKey("timer_pomodoro_short_break_seconds")
        val TIMER_POMODORO_LONG_BREAK_SECONDS = longPreferencesKey("timer_pomodoro_long_break_seconds")
        val TIMER_POMODORO_ROUNDS_BEFORE_LONG_BREAK = intPreferencesKey("timer_pomodoro_rounds_before_long_break")
        val TIMER_POMODORO_ROUND = intPreferencesKey("timer_pomodoro_round")
        val TIMER_IS_LONG_BREAK = booleanPreferencesKey("timer_is_long_break")
        val TIMER_AUTO_ADVANCE_POMODORO = booleanPreferencesKey("timer_auto_advance_pomodoro")
        val TIMER_ACTIVE_SESSION_ID = stringPreferencesKey("timer_active_session_id")
        val TIMER_COMPLETED_FOCUS_MINUTES = intPreferencesKey("timer_completed_focus_minutes")
        val TIMER_COMPLETED_BREAK = booleanPreferencesKey("timer_completed_break")
        val TIMER_PENDING_LONG_BREAK = booleanPreferencesKey("timer_pending_long_break")
        val TIMER_PENDING_NEXT_ROUND = booleanPreferencesKey("timer_pending_next_round")
    }

    val preferencesFlow: Flow<GatekeeperPreferences> = context.thresholdDataStore.data.map { prefs ->
        GatekeeperPreferences(
            gatekeeperName = prefs[Keys.GATEKEEPER_NAME]?.takeIf { it.isNotBlank() } ?: "Future Me",
            personality = GatekeeperPersonality.fromName(prefs[Keys.PERSONALITY]),
            strictness = (prefs[Keys.STRICTNESS] ?: 3).coerceIn(1, 5),
            emergencyExpiresAtMs = prefs[Keys.EMERGENCY_EXPIRES_MS] ?: 0L,
            emergencyDurationLabel = prefs[Keys.EMERGENCY_LABEL] ?: "",
            activePassPackage = prefs[Keys.ACTIVE_PASS_PACKAGE] ?: "",
            activePassAppName = prefs[Keys.ACTIVE_PASS_NAME] ?: "",
            activePassExpiresAtMs = prefs[Keys.ACTIVE_PASS_EXPIRES_MS] ?: 0L,
            activePassTotalMinutes = prefs[Keys.ACTIVE_PASS_MINUTES] ?: 0,
            shareAppLimitContext = prefs[Keys.SHARE_SINGLE_APP_LIMIT] ?: true,
            protectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: false,
            focusBlockActive = prefs[Keys.FOCUS_BLOCK_ACTIVE] ?: false,
            focusEndsAtMs = prefs[Keys.FOCUS_ENDS_MS] ?: 0L,
            focusSkyMode = FocusSkyMode.fromName(prefs[Keys.FOCUS_SKY_MODE]),
        )
    }

    val timerStateFlow: Flow<TimerStateSnapshot> = context.thresholdDataStore.data.map { prefs ->
        readTimerSnapshot(prefs)
    }

    suspend fun getTimerState(): TimerStateSnapshot = timerStateFlow.first()

    suspend fun saveTimerState(
        snapshot: TimerStateSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot = timerMutex.withLock {
        context.thresholdDataStore.edit { prefs ->
            writeTimerSnapshot(prefs, snapshot, nowMs)
        }
        snapshot
    }

    suspend fun updateTimerState(
        nowMs: Long = System.currentTimeMillis(),
        transform: (TimerStateSnapshot) -> TimerStateSnapshot,
    ): TimerStateSnapshot = timerMutex.withLock {
        var updated = TimerStateSnapshot()
        context.thresholdDataStore.edit { prefs ->
            val current = readTimerSnapshot(prefs)
            updated = transform(current)
            writeTimerSnapshot(prefs, updated, nowMs)
        }
        updated
    }

    suspend fun clearExpiredFocusBlock(nowMs: Long = System.currentTimeMillis()): Boolean = timerMutex.withLock {
        var cleared = false
        context.thresholdDataStore.edit { prefs ->
            val active = prefs[Keys.FOCUS_BLOCK_ACTIVE] ?: false
            val endsAt = prefs[Keys.FOCUS_ENDS_MS] ?: 0L
            if (active && endsAt <= nowMs) {
                prefs[Keys.FOCUS_BLOCK_ACTIVE] = false
                prefs[Keys.FOCUS_ENDS_MS] = 0L
                cleared = true
            }
        }
        cleared
    }

    private fun readTimerSnapshot(prefs: Preferences): TimerStateSnapshot {
        val phase = FocusPhase.fromName(prefs[Keys.TIMER_PHASE])
        val workDefault = (prefs[Keys.TIMER_POMODORO_WORK_SECONDS] ?: DEFAULT_POMODORO_WORK_SECONDS)
            .coerceIn(60L, MAX_FOCUS_SECONDS)
        val selected = (prefs[Keys.TIMER_SELECTED_DURATION_SECONDS] ?: workDefault)
            .coerceIn(0L, MAX_FOCUS_SECONDS)
        val total = (prefs[Keys.TIMER_TOTAL_SECONDS] ?: selected)
            .coerceIn(0L, MAX_FOCUS_SECONDS)
        return TimerStateSnapshot(
            phase = phase,
            startedAtMs = prefs[Keys.TIMER_STARTED_AT_MS] ?: 0L,
            endsAtMs = prefs[Keys.TIMER_ENDS_AT_MS] ?: prefs[Keys.FOCUS_ENDS_MS] ?: 0L,
            totalSeconds = total,
            selectedDurationSeconds = selected,
            pausedRemainingSeconds = (prefs[Keys.TIMER_PAUSED_REMAINING_SECONDS] ?: 0L).coerceAtLeast(0L),
            pausedFromBreak = prefs[Keys.TIMER_PAUSED_FROM_BREAK] ?: false,
            label = prefs[Keys.TIMER_LABEL] ?: "",
            isPomodoro = prefs[Keys.TIMER_IS_POMODORO] ?: true,
            pomodoroWorkSeconds = workDefault,
            pomodoroShortBreakSeconds = (prefs[Keys.TIMER_POMODORO_SHORT_BREAK_SECONDS] ?: DEFAULT_POMODORO_SHORT_BREAK_SECONDS)
                .coerceIn(60L, MAX_FOCUS_SECONDS),
            pomodoroLongBreakSeconds = (prefs[Keys.TIMER_POMODORO_LONG_BREAK_SECONDS] ?: DEFAULT_POMODORO_LONG_BREAK_SECONDS)
                .coerceIn(60L, MAX_FOCUS_SECONDS),
            pomodoroRoundsBeforeLongBreak = (prefs[Keys.TIMER_POMODORO_ROUNDS_BEFORE_LONG_BREAK] ?: DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK)
                .coerceIn(1, 12),
            pomodoroRound = (prefs[Keys.TIMER_POMODORO_ROUND] ?: 1).coerceAtLeast(1),
            isLongBreak = prefs[Keys.TIMER_IS_LONG_BREAK] ?: false,
            autoAdvancePomodoro = prefs[Keys.TIMER_AUTO_ADVANCE_POMODORO] ?: true,
            activeSessionId = prefs[Keys.TIMER_ACTIVE_SESSION_ID] ?: "",
            completedFocusMinutes = (prefs[Keys.TIMER_COMPLETED_FOCUS_MINUTES] ?: 0).coerceAtLeast(0),
            completedBreak = prefs[Keys.TIMER_COMPLETED_BREAK] ?: false,
            pendingLongBreak = prefs[Keys.TIMER_PENDING_LONG_BREAK] ?: false,
            pendingNextRound = prefs[Keys.TIMER_PENDING_NEXT_ROUND] ?: false,
        )
    }

    private fun writeTimerSnapshot(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        snapshot: TimerStateSnapshot,
        nowMs: Long,
    ) {
        prefs[Keys.TIMER_PHASE] = snapshot.phase.name
        prefs[Keys.TIMER_STARTED_AT_MS] = snapshot.startedAtMs
        prefs[Keys.TIMER_ENDS_AT_MS] = snapshot.endsAtMs
        prefs[Keys.TIMER_TOTAL_SECONDS] = snapshot.totalSeconds.coerceIn(0L, MAX_FOCUS_SECONDS)
        prefs[Keys.TIMER_SELECTED_DURATION_SECONDS] = snapshot.selectedDurationSeconds.coerceIn(0L, MAX_FOCUS_SECONDS)
        prefs[Keys.TIMER_PAUSED_REMAINING_SECONDS] = snapshot.pausedRemainingSeconds.coerceAtLeast(0L)
        prefs[Keys.TIMER_PAUSED_FROM_BREAK] = snapshot.pausedFromBreak
        prefs[Keys.TIMER_LABEL] = snapshot.label.take(60)
        prefs[Keys.TIMER_IS_POMODORO] = snapshot.isPomodoro
        prefs[Keys.TIMER_POMODORO_WORK_SECONDS] = snapshot.pomodoroWorkSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
        prefs[Keys.TIMER_POMODORO_SHORT_BREAK_SECONDS] = snapshot.pomodoroShortBreakSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
        prefs[Keys.TIMER_POMODORO_LONG_BREAK_SECONDS] = snapshot.pomodoroLongBreakSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
        prefs[Keys.TIMER_POMODORO_ROUNDS_BEFORE_LONG_BREAK] = snapshot.pomodoroRoundsBeforeLongBreak.coerceIn(1, 12)
        prefs[Keys.TIMER_POMODORO_ROUND] = snapshot.pomodoroRound.coerceAtLeast(1)
        prefs[Keys.TIMER_IS_LONG_BREAK] = snapshot.isLongBreak
        prefs[Keys.TIMER_AUTO_ADVANCE_POMODORO] = snapshot.autoAdvancePomodoro
        prefs[Keys.TIMER_ACTIVE_SESSION_ID] = snapshot.activeSessionId
        prefs[Keys.TIMER_COMPLETED_FOCUS_MINUTES] = snapshot.completedFocusMinutes.coerceAtLeast(0)
        prefs[Keys.TIMER_COMPLETED_BREAK] = snapshot.completedBreak
        prefs[Keys.TIMER_PENDING_LONG_BREAK] = snapshot.pendingLongBreak
        prefs[Keys.TIMER_PENDING_NEXT_ROUND] = snapshot.pendingNextRound

        // Strictly synchronize legacy focus block flags used by GatekeeperMonitorService & CheckInScreen
        val focusActive = snapshot.isFocusBlockActive(nowMs)
        prefs[Keys.FOCUS_BLOCK_ACTIVE] = focusActive
        prefs[Keys.FOCUS_ENDS_MS] = if (focusActive) snapshot.endsAtMs else 0L
    }

    suspend fun setGatekeeperName(name: String) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.GATEKEEPER_NAME] = name.trim().take(28).ifBlank { "Future Me" }
        }
    }

    suspend fun setPersonality(personality: GatekeeperPersonality) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.PERSONALITY] = personality.name
        }
    }

    suspend fun setStrictness(level: Int) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.STRICTNESS] = level.coerceIn(1, 5)
        }
    }

    suspend fun setShareSingleAppLimit(enabled: Boolean) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.SHARE_SINGLE_APP_LIMIT] = enabled
        }
    }

    val isProtectionUserPausedFlow: Flow<Boolean> = context.thresholdDataStore.data.map { prefs ->
        prefs[Keys.PROTECTION_USER_PAUSED] ?: false
    }

    val onboardingCompletedFlow: Flow<Boolean> = context.thresholdDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    suspend fun setOnboardingCompleted(completed: Boolean = true) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.PROTECTION_ENABLED] = enabled
            prefs[Keys.PROTECTION_USER_PAUSED] = !enabled
        }
    }

    suspend fun setFocusBlockState(active: Boolean, endsAtMs: Long = 0L) = timerMutex.withLock {
        val nowMs = System.currentTimeMillis()
        val effectiveActive = active && endsAtMs > nowMs
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.FOCUS_BLOCK_ACTIVE] = effectiveActive
            prefs[Keys.FOCUS_ENDS_MS] = if (effectiveActive) endsAtMs else 0L
        }
    }

    suspend fun setFocusSkyMode(mode: FocusSkyMode) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.FOCUS_SKY_MODE] = mode.name
        }
    }

    suspend fun activateEmergencyPass(duration: EmergencyDuration, expiresAtMs: Long) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_EXPIRES_MS] = expiresAtMs
            prefs[Keys.EMERGENCY_LABEL] = duration.label
        }
    }

    suspend fun clearEmergencyPass() {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_EXPIRES_MS] = 0L
            prefs[Keys.EMERGENCY_LABEL] = ""
        }
    }

    suspend fun activateAppPass(packageName: String, appName: String, totalMinutes: Int, expiresAtMs: Long) {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PASS_PACKAGE] = packageName
            prefs[Keys.ACTIVE_PASS_NAME] = appName
            prefs[Keys.ACTIVE_PASS_MINUTES] = totalMinutes
            prefs[Keys.ACTIVE_PASS_EXPIRES_MS] = expiresAtMs
        }
    }

    suspend fun clearActiveAppPass() {
        context.thresholdDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PASS_PACKAGE] = ""
            prefs[Keys.ACTIVE_PASS_NAME] = ""
            prefs[Keys.ACTIVE_PASS_MINUTES] = 0
            prefs[Keys.ACTIVE_PASS_EXPIRES_MS] = 0L
        }
    }

    companion object {
        // Shared across all PreferencesRepository instances in the same process so
        // rapid Start -> Stop -> Start mutations from UI, Service, and Receiver never race.
        private val timerMutex = Mutex()
    }
}
