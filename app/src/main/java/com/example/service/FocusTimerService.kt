package com.example.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FocusPhase
import com.example.data.FocusSessionEntity
import com.example.data.MAX_FOCUS_SECONDS
import com.example.data.PreferencesRepository
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.TimerStateSnapshot
import com.example.data.computeCompletedTransition
import com.example.data.formatClock
import com.example.data.todayDateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Shared coordinator for persistent Focus & Pomodoro timer state transitions,
 * Room idempotent session logging, AlarmManager completion scheduling, and
 * [FocusTimerService] lifecycle synchronization.
 */
object FocusTimerController {
    private const val TAG = "FocusTimerController"
    private val reconcileMutex = Mutex()

    suspend fun startFocus(
        context: Context,
        durationSecondsOverride: Long? = null,
        labelOverride: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val chosenSeconds = (durationSecondsOverride ?: current.selectedDurationSeconds)
                .coerceIn(0L, MAX_FOCUS_SECONDS)
            if (chosenSeconds <= 0L) return@updateTimerState current
            val chosenLabel = (labelOverride ?: current.label).take(60)
            val isFreshCycle = current.phase == FocusPhase.SETUP ||
                (current.phase == FocusPhase.COMPLETED && !current.pendingNextRound)
            val round = if (isFreshCycle && durationSecondsOverride != null) 1 else current.pomodoroRound.coerceAtLeast(1)
            current.copy(
                phase = FocusPhase.RUNNING,
                startedAtMs = nowMs,
                endsAtMs = nowMs + chosenSeconds * 1000L,
                totalSeconds = chosenSeconds,
                selectedDurationSeconds = chosenSeconds,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                label = chosenLabel,
                pomodoroRound = round,
                isLongBreak = false,
                activeSessionId = UUID.randomUUID().toString(),
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }
        FocusTimerService.cancelCompletionNotification(context)
        FocusTimerService.syncFromState(context, updated, nowMs)
        return updated
    }

    suspend fun pause(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        syncService: Boolean = true,
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        var shouldReconcile = false
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            if (current.phase != FocusPhase.RUNNING && current.phase != FocusPhase.BREAK_RUNNING) {
                return@updateTimerState current
            }
            if (current.endsAtMs <= nowMs) {
                shouldReconcile = true
                return@updateTimerState current
            }
            val remaining = current.remainingSeconds(nowMs).coerceAtLeast(1L)
            current.copy(
                phase = FocusPhase.PAUSED,
                startedAtMs = 0L,
                endsAtMs = 0L,
                pausedRemainingSeconds = remaining,
                pausedFromBreak = current.phase == FocusPhase.BREAK_RUNNING,
            )
        }
        if (shouldReconcile) {
            return reconcile(
                context = context,
                nowMs = nowMs,
                postNotification = true,
                syncService = syncService,
            )
        }
        if (syncService) {
            FocusTimerService.syncFromState(context, updated, nowMs)
        }
        return updated
    }

    suspend fun resume(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            if (current.phase != FocusPhase.PAUSED) return@updateTimerState current
            val remaining = current.pausedRemainingSeconds.coerceAtLeast(1L)
            val targetPhase = if (current.pausedFromBreak) FocusPhase.BREAK_RUNNING else FocusPhase.RUNNING
            current.copy(
                phase = targetPhase,
                startedAtMs = nowMs,
                endsAtMs = nowMs + remaining * 1000L,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                activeSessionId = current.activeSessionId.ifBlank { UUID.randomUUID().toString() },
            )
        }
        FocusTimerService.syncFromState(context, updated, nowMs)
        return updated
    }

    suspend fun endEarly(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val localRepo = ThresholdLocalRepository(ThresholdDatabase.getInstance(appCtx))
        val previous = prefsRepo.getTimerState()

        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val resetDuration = if (current.isPomodoro) {
                current.pomodoroWorkSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
            } else {
                current.selectedDurationSeconds.coerceIn(0L, MAX_FOCUS_SECONDS)
            }
            current.copy(
                phase = FocusPhase.SETUP,
                startedAtMs = 0L,
                endsAtMs = 0L,
                totalSeconds = resetDuration,
                selectedDurationSeconds = resetDuration,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = 1,
                isLongBreak = false,
                activeSessionId = "",
                completedFocusMinutes = 0,
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }

        val wasBreak = previous.phase == FocusPhase.BREAK_RUNNING ||
            (previous.phase == FocusPhase.PAUSED && previous.pausedFromBreak)
        if (!wasBreak && (previous.phase == FocusPhase.RUNNING || previous.phase == FocusPhase.PAUSED)) {
            val remaining = previous.remainingSeconds(nowMs)
            val elapsedSeconds = (previous.totalSeconds - remaining).coerceAtLeast(0L)
            val elapsedMinutes = (elapsedSeconds / 60L).toInt()
            if (elapsedMinutes >= 1) {
                val sessionId = previous.activeSessionId.ifBlank {
                    "early_${previous.startedAtMs}_${previous.totalSeconds}"
                }
                runCatching {
                    localRepo.recordFocusSessionIdempotent(
                        FocusSessionEntity(
                            label = previous.label.ifBlank { "Focus" },
                            durationMinutes = (previous.totalSeconds / 60L).toInt().coerceAtLeast(1),
                            completedMinutes = elapsedMinutes,
                            isPomodoro = previous.isPomodoro,
                            completed = false,
                            timestampMs = nowMs,
                            dateKey = todayDateKey(nowMs),
                            sessionId = sessionId,
                        )
                    )
                }.onFailure { e ->
                    Log.w(TAG, "Failed to record early-ended focus session", e)
                }
            }
        }

        FocusTimerService.cancelCompletionNotification(appCtx)
        FocusTimerService.syncFromState(appCtx, updated, nowMs)
        return updated
    }

    suspend fun skipBreak(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val workSeconds = current.pomodoroWorkSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
            val nextRound = if (current.isLongBreak) 1 else (current.pomodoroRound + 1).coerceAtLeast(1)
            current.copy(
                phase = FocusPhase.SETUP,
                startedAtMs = 0L,
                endsAtMs = 0L,
                totalSeconds = workSeconds,
                selectedDurationSeconds = workSeconds,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = nextRound,
                isLongBreak = false,
                activeSessionId = "",
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }
        FocusTimerService.cancelCompletionNotification(appCtx)
        FocusTimerService.syncFromState(appCtx, updated, nowMs)
        return updated
    }

    suspend fun startBreak(
        context: Context,
        forceLong: Boolean? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val useLong = forceLong ?: current.pendingLongBreak || current.isBreakLongForCurrentRound()
            val breakSeconds = current.nextBreakDurationSeconds(useLong)
            current.copy(
                phase = FocusPhase.BREAK_RUNNING,
                startedAtMs = nowMs,
                endsAtMs = nowMs + breakSeconds * 1000L,
                totalSeconds = breakSeconds,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                isLongBreak = useLong,
                activeSessionId = UUID.randomUUID().toString(),
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }
        FocusTimerService.cancelCompletionNotification(appCtx)
        FocusTimerService.syncFromState(appCtx, updated, nowMs)
        return updated
    }

    suspend fun startNextRound(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val workSeconds = current.pomodoroWorkSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
            current.copy(
                phase = FocusPhase.RUNNING,
                startedAtMs = nowMs,
                endsAtMs = nowMs + workSeconds * 1000L,
                totalSeconds = workSeconds,
                selectedDurationSeconds = workSeconds,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = current.pomodoroRound.coerceAtLeast(1),
                isLongBreak = false,
                activeSessionId = UUID.randomUUID().toString(),
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }
        FocusTimerService.cancelCompletionNotification(appCtx)
        FocusTimerService.syncFromState(appCtx, updated, nowMs)
        return updated
    }

    suspend fun dismissCompleted(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val resetDuration = if (current.isPomodoro) {
                current.pomodoroWorkSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
            } else {
                current.selectedDurationSeconds.coerceIn(0L, MAX_FOCUS_SECONDS)
            }
            val nextRound = if (current.isPomodoro && current.pendingLongBreak) {
                1
            } else if (current.isPomodoro && current.phase == FocusPhase.COMPLETED && !current.completedBreak) {
                (current.pomodoroRound + 1).coerceAtLeast(1)
            } else if (current.isPomodoro && current.pendingNextRound) {
                current.pomodoroRound.coerceAtLeast(1)
            } else {
                1
            }
            current.copy(
                phase = FocusPhase.SETUP,
                startedAtMs = 0L,
                endsAtMs = 0L,
                totalSeconds = resetDuration,
                selectedDurationSeconds = resetDuration,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = nextRound,
                isLongBreak = false,
                activeSessionId = "",
                completedFocusMinutes = 0,
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }
        FocusTimerService.cancelCompletionNotification(appCtx)
        FocusTimerService.syncFromState(appCtx, updated, nowMs)
        return updated
    }

    suspend fun resetSetup(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val updated = prefsRepo.updateTimerState(nowMs) { current ->
            val selected = current.selectedDurationSeconds.coerceIn(0L, MAX_FOCUS_SECONDS)
            current.copy(
                phase = FocusPhase.SETUP,
                startedAtMs = 0L,
                endsAtMs = 0L,
                totalSeconds = selected,
                selectedDurationSeconds = selected,
                pausedRemainingSeconds = 0L,
                pausedFromBreak = false,
                pomodoroRound = 1,
                isLongBreak = false,
                activeSessionId = "",
                completedFocusMinutes = 0,
                completedBreak = false,
                pendingLongBreak = false,
                pendingNextRound = false,
            )
        }
        FocusTimerService.cancelCompletionNotification(appCtx)
        FocusTimerService.syncFromState(appCtx, updated, nowMs)
        return updated
    }

    suspend fun updatePomodoroConfig(
        context: Context,
        workSeconds: Long,
        shortBreakSeconds: Long,
        longBreakSeconds: Long,
        roundsBeforeLongBreak: Int,
        autoAdvance: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        val safeWork = workSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
        val safeShort = shortBreakSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
        val safeLong = longBreakSeconds.coerceIn(60L, MAX_FOCUS_SECONDS)
        val safeRounds = roundsBeforeLongBreak.coerceIn(1, 12)
        return prefsRepo.updateTimerState(nowMs) { current ->
            val isSetup = current.phase == FocusPhase.SETUP
            current.copy(
                pomodoroWorkSeconds = safeWork,
                pomodoroShortBreakSeconds = safeShort,
                pomodoroLongBreakSeconds = safeLong,
                pomodoroRoundsBeforeLongBreak = safeRounds,
                autoAdvancePomodoro = autoAdvance,
                selectedDurationSeconds = if (isSetup && current.isPomodoro) safeWork else current.selectedDurationSeconds,
                totalSeconds = if (isSetup && current.isPomodoro) safeWork else current.totalSeconds,
            )
        }
    }

    suspend fun setSelectedDurationSeconds(
        context: Context,
        seconds: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        val safe = seconds.coerceIn(0L, MAX_FOCUS_SECONDS)
        return prefsRepo.updateTimerState(nowMs) { current ->
            if (current.phase != FocusPhase.SETUP) return@updateTimerState current
            current.copy(
                selectedDurationSeconds = safe,
                totalSeconds = safe,
            )
        }
    }

    suspend fun togglePomodoroMode(
        context: Context,
        enabled: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        return prefsRepo.updateTimerState(nowMs) { current ->
            current.copy(
                isPomodoro = enabled,
                pomodoroRound = if (current.phase == FocusPhase.SETUP) 1 else current.pomodoroRound,
            )
        }
    }

    suspend fun updateLabel(
        context: Context,
        label: String,
        nowMs: Long = System.currentTimeMillis(),
    ): TimerStateSnapshot {
        val prefsRepo = PreferencesRepository(context.applicationContext)
        return prefsRepo.updateTimerState(nowMs) { current ->
            current.copy(label = label.take(60))
        }
    }

    /**
     * Reconciles persisted timer state against [nowMs]. Safe to call concurrently from
     * AlarmManager receiver, FocusTimerService, BootAndRestartReceiver, and ViewModel.init.
     * Guarantees idempotent Room session recording and single completion notification.
     */
    suspend fun reconcile(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        postNotification: Boolean = true,
        syncService: Boolean = true,
    ): TimerStateSnapshot = reconcileMutex.withLock {
        val appCtx = context.applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        val localRepo = ThresholdLocalRepository(ThresholdDatabase.getInstance(appCtx))

        val current = prefsRepo.getTimerState()
        val outcome = computeCompletedTransition(current, nowMs)

        if (outcome != null) {
            var appliedTransition = false
            val updated = prefsRepo.updateTimerState(nowMs) { latest ->
                if (
                    latest.phase == current.phase &&
                    latest.endsAtMs == current.endsAtMs &&
                    latest.activeSessionId == current.activeSessionId &&
                    latest.endsAtMs <= nowMs
                ) {
                    appliedTransition = true
                    outcome.nextState
                } else {
                    latest
                }
            }

            if (appliedTransition && outcome.shouldRecordFocusSession) {
                runCatching {
                    localRepo.recordFocusSessionIdempotent(
                        FocusSessionEntity(
                            label = outcome.sessionLabel,
                            durationMinutes = outcome.sessionMinutes,
                            completedMinutes = outcome.sessionMinutes,
                            isPomodoro = outcome.sessionIsPomodoro,
                            completed = true,
                            timestampMs = outcome.sessionTimestampMs,
                            dateKey = todayDateKey(outcome.sessionTimestampMs),
                            sessionId = outcome.sessionIdToRecord,
                        )
                    )
                }.onFailure { e ->
                    Log.w(TAG, "Failed to record completed focus session", e)
                }
            }

            if (appliedTransition && postNotification) {
                FocusTimerService.postCompletionNotification(
                    context = appCtx,
                    title = outcome.notificationTitle,
                    body = outcome.notificationBody,
                    nextAction = outcome.nextAction,
                    nextActionLabel = outcome.nextActionLabel,
                )
            }

            if (syncService) {
                FocusTimerService.syncFromState(appCtx, updated, nowMs)
            }
            return@withLock updated
        }

        // Not expired — still ensure stale focus block flags are cleaned up & service matches state
        prefsRepo.clearExpiredFocusBlock(nowMs)
        if (
            syncService &&
            (current.phase == FocusPhase.RUNNING || current.phase == FocusPhase.BREAK_RUNNING || current.phase == FocusPhase.PAUSED)
        ) {
            FocusTimerService.syncFromState(appCtx, current, nowMs)
        }
        return@withLock current
    }
}

/**
 * Foreground service hosting the persistent Focus / Pomodoro countdown notification.
 * Uses `stopWithTask="false"` and deadline-based AlarmManager wake-ups so timers survive
 * swiping the app away from recents, process death, and Doze.
 */
class FocusTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var watcherJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SYNC
        val appCtx = applicationContext

        // Promote to foreground promptly on every startForegroundService invocation.
        val initialNotif = buildFallbackNotification(appCtx)
        promoteToForeground(initialNotif)

        scope.launch {
            val nowMs = System.currentTimeMillis()
            val state = when (action) {
                ACTION_PAUSE -> FocusTimerController.pause(appCtx, nowMs, syncService = false)
                ACTION_RESUME -> FocusTimerController.resume(appCtx, nowMs)
                ACTION_STOP -> FocusTimerController.endEarly(appCtx, nowMs)
                ACTION_SKIP_BREAK -> FocusTimerController.skipBreak(appCtx, nowMs)
                ACTION_START_BREAK -> FocusTimerController.startBreak(appCtx, nowMs = nowMs)
                ACTION_START_NEXT_ROUND -> FocusTimerController.startNextRound(appCtx, nowMs)
                else -> FocusTimerController.reconcile(
                    appCtx,
                    nowMs,
                    postNotification = true,
                    syncService = false,
                )
            }

            updateServicePresentation(state, System.currentTimeMillis())
        }

        return START_STICKY
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID_ONGOING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID_ONGOING, notification)
            }
        }.onFailure { e ->
            Log.w(TAG, "Unable to promote FocusTimerService to foreground", e)
        }
    }

    private fun updateServicePresentation(state: TimerStateSnapshot, nowMs: Long) {
        watcherJob?.cancel()
        when (state.phase) {
            FocusPhase.RUNNING, FocusPhase.BREAK_RUNNING -> {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(
                    NOTIFICATION_ID_ONGOING,
                    buildOngoingNotification(applicationContext, state, nowMs),
                )
                scheduleCompletionAlarm(applicationContext, state.endsAtMs, state.activeSessionId)
                val waitMs = (state.endsAtMs - nowMs).coerceAtLeast(0L)
                watcherJob = scope.launch {
                    delay(waitMs)
                    val reconciled = FocusTimerController.reconcile(
                        context = applicationContext,
                        nowMs = System.currentTimeMillis(),
                        postNotification = true,
                        syncService = false,
                    )
                    updateServicePresentation(reconciled, System.currentTimeMillis())
                }
            }
            FocusPhase.PAUSED -> {
                cancelCompletionAlarm(applicationContext)
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(
                    NOTIFICATION_ID_ONGOING,
                    buildOngoingNotification(applicationContext, state, nowMs),
                )
            }
            FocusPhase.SETUP, FocusPhase.COMPLETED -> {
                cancelCompletionAlarm(applicationContext)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        watcherJob?.cancel()
        watcherJob = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "FocusTimerService"

        const val CHANNEL_ONGOING = "focus_timer_ongoing"
        const val CHANNEL_COMPLETE = "focus_timer_complete"
        const val NOTIFICATION_ID_ONGOING = 4095
        const val NOTIFICATION_ID_COMPLETE = 4096
        const val ALARM_REQUEST_CODE = 4097

        const val ACTION_SYNC = "com.example.action.TIMER_SYNC"
        const val ACTION_PAUSE = "com.example.action.TIMER_PAUSE"
        const val ACTION_RESUME = "com.example.action.TIMER_RESUME"
        const val ACTION_STOP = "com.example.action.TIMER_STOP"
        const val ACTION_SKIP_BREAK = "com.example.action.TIMER_SKIP_BREAK"
        const val ACTION_START_BREAK = "com.example.action.TIMER_START_BREAK"
        const val ACTION_START_NEXT_ROUND = "com.example.action.TIMER_START_NEXT_ROUND"
        const val ACTION_ALARM_COMPLETE = "com.example.action.TIMER_ALARM_COMPLETE"
        const val EXTRA_SESSION_ID = "extra_session_id"

        fun createNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return

            val ongoingChannel = NotificationChannel(
                CHANNEL_ONGOING,
                "Focus Timer",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows the active Focus or Pomodoro countdown."
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }

            val completeChannel = NotificationChannel(
                CHANNEL_COMPLETE,
                "Focus Timer Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts you when a focus session or break finishes."
                enableVibration(true)
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(soundUri, attrs)
            }

            nm.createNotificationChannel(ongoingChannel)
            nm.createNotificationChannel(completeChannel)
        }

        fun syncFromState(
            context: Context,
            snapshot: TimerStateSnapshot,
            nowMs: Long = System.currentTimeMillis(),
        ) {
            val appCtx = context.applicationContext
            createNotificationChannels(appCtx)
            when (snapshot.phase) {
                FocusPhase.RUNNING, FocusPhase.BREAK_RUNNING -> {
                    if (snapshot.endsAtMs > nowMs) {
                        scheduleCompletionAlarm(appCtx, snapshot.endsAtMs, snapshot.activeSessionId)
                    }
                    startServiceSafe(appCtx, ACTION_SYNC)
                }
                FocusPhase.PAUSED -> {
                    cancelCompletionAlarm(appCtx)
                    startServiceSafe(appCtx, ACTION_SYNC)
                }
                FocusPhase.SETUP, FocusPhase.COMPLETED -> {
                    cancelCompletionAlarm(appCtx)
                    runCatching {
                        val nm = appCtx.getSystemService(NotificationManager::class.java)
                        nm?.cancel(NOTIFICATION_ID_ONGOING)
                        appCtx.stopService(Intent(appCtx, FocusTimerService::class.java))
                    }
                }
            }
        }

        private fun startServiceSafe(context: Context, action: String) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                this.action = action
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { e ->
                Log.w(TAG, "Unable to start FocusTimerService ($action)", e)
            }
        }

        fun scheduleCompletionAlarm(context: Context, endsAtMs: Long, sessionId: String) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = createAlarmPendingIntent(context, sessionId)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    try {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAtMs, pi)
                        return
                    } catch (e: SecurityException) {
                        Log.w(TAG, "Exact alarm permission denied; falling back to inexact alarm", e)
                    }
                }
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAtMs, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAtMs, pi)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, endsAtMs, pi)
            }
        }

        fun cancelCompletionAlarm(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, FocusTimerReceiver::class.java).apply {
                action = ACTION_ALARM_COMPLETE
            }
            val pi = PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }

        private fun createAlarmPendingIntent(context: Context, sessionId: String): PendingIntent {
            val intent = Intent(context, FocusTimerReceiver::class.java).apply {
                action = ACTION_ALARM_COMPLETE
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            return PendingIntent.getBroadcast(
                context,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun createActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, FocusTimerReceiver::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun createOpenAppPendingIntent(context: Context): PendingIntent {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                ALARM_REQUEST_CODE + 10,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun buildOngoingNotification(
            context: Context,
            snapshot: TimerStateSnapshot,
            nowMs: Long = System.currentTimeMillis(),
        ): Notification {
            createNotificationChannels(context)
            val title = snapshot.phaseDisplayTitle()
            val contentPi = createOpenAppPendingIntent(context)

            val builder = NotificationCompat.Builder(context, CHANNEL_ONGOING)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(contentPi)

            when (snapshot.phase) {
                FocusPhase.RUNNING -> {
                    builder
                        .setContentText(
                            if (snapshot.label.isNotBlank()) snapshot.label else "Distractions paused"
                        )
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setShowWhen(true)
                        .setWhen(snapshot.endsAtMs.coerceAtLeast(nowMs))
                        .addAction(
                            0,
                            "Pause",
                            createActionPendingIntent(context, ACTION_PAUSE, 4101),
                        )
                        .addAction(
                            0,
                            "Stop",
                            createActionPendingIntent(context, ACTION_STOP, 4102),
                        )
                }
                FocusPhase.BREAK_RUNNING -> {
                    builder
                        .setContentText("Rest your eyes")
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setShowWhen(true)
                        .setWhen(snapshot.endsAtMs.coerceAtLeast(nowMs))
                        .addAction(
                            0,
                            "Pause",
                            createActionPendingIntent(context, ACTION_PAUSE, 4101),
                        )
                        .addAction(
                            0,
                            "Skip break",
                            createActionPendingIntent(context, ACTION_SKIP_BREAK, 4103),
                        )
                }
                FocusPhase.PAUSED -> {
                    builder
                        .setContentText("${formatClock(snapshot.pausedRemainingSeconds)} remaining")
                        .setUsesChronometer(false)
                        .setShowWhen(false)
                        .addAction(
                            0,
                            "Resume",
                            createActionPendingIntent(context, ACTION_RESUME, 4104),
                        )
                        .addAction(
                            0,
                            if (snapshot.pausedFromBreak) "Skip break" else "Stop",
                            createActionPendingIntent(
                                context,
                                if (snapshot.pausedFromBreak) ACTION_SKIP_BREAK else ACTION_STOP,
                                4105,
                            ),
                        )
                }
                else -> {
                    builder.setContentText("Timer ready")
                }
            }
            return builder.build()
        }

        private fun buildFallbackNotification(context: Context): Notification {
            createNotificationChannels(context)
            return NotificationCompat.Builder(context, CHANNEL_ONGOING)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Focus timer")
                .setContentText("Syncing session...")
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(createOpenAppPendingIntent(context))
                .build()
        }

        fun postCompletionNotification(
            context: Context,
            title: String,
            body: String,
            nextAction: String? = null,
            nextActionLabel: String? = null,
        ) {
            createNotificationChannels(context)
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            val builder = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setSound(soundUri)
                .setDefaults(Notification.DEFAULT_VIBRATE or Notification.DEFAULT_SOUND)
                .setContentIntent(createOpenAppPendingIntent(context))

            if (!nextAction.isNullOrBlank() && !nextActionLabel.isNullOrBlank()) {
                val receiverAction = when (nextAction) {
                    "START_BREAK" -> ACTION_START_BREAK
                    "START_NEXT_ROUND" -> ACTION_START_NEXT_ROUND
                    "SKIP_BREAK" -> ACTION_SKIP_BREAK
                    "PAUSE" -> ACTION_PAUSE
                    else -> null
                }
                if (receiverAction != null) {
                    builder.addAction(
                        0,
                        nextActionLabel,
                        createActionPendingIntent(context, receiverAction, 4110),
                    )
                }
            }

            runCatching {
                nm.notify(NOTIFICATION_ID_COMPLETE, builder.build())
            }.onFailure { e ->
                Log.w(TAG, "Unable to post completion notification", e)
            }
        }

        fun cancelCompletionNotification(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.cancel(NOTIFICATION_ID_COMPLETE)
        }
    }
}
