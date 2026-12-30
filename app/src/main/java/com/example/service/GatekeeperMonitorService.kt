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
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.GatekeeperOverlayActivity
import com.example.MainActivity
import com.example.R
import com.example.data.DaysMask
import com.example.data.PreferencesRepository
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.UsageStatsHelper
import com.example.data.formatMinutesCompact
import com.example.data.isScheduleActiveNow
import com.example.data.todayDateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GatekeeperMonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var localRepo: ThresholdLocalRepository
    private lateinit var prefsRepo: PreferencesRepository

    private var monitorJob: Job? = null
    private var trackedForegroundPkg: String? = null
    private var lastEventTimestampMs: Long = 0L
    private var lastLaunchAttemptPkg: String? = null
    private var lastLaunchAttemptMs: Long = 0L
    private var cachedTodayUsageMap: Map<String, Int> = emptyMap()
    private var cachedTodayUsageAtMs: Long = 0L
    private var cachedTodayDateKey: String = ""

    override fun onCreate() {
        super.onCreate()
        localRepo = ThresholdLocalRepository(ThresholdDatabase.getInstance(applicationContext))
        prefsRepo = PreferencesRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            cancelWatchdog(applicationContext)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        scheduleWatchdog(applicationContext, WATCHDOG_INTERVAL_MS)
        ensureMonitoringLoop()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // When user swipes Borderline away from Recents, immediately schedule a 1s restart
        // so the Gatekeeper stays alive 24/7 while protection is enabled.
        scheduleWatchdog(applicationContext, TASK_REMOVED_RESTART_DELAY_MS)
        super.onTaskRemoved(rootIntent)
    }

    private fun ensureMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            while (isActive) {
                var nextDelayMs = ACTIVE_POLL_INTERVAL_MS
                try {
                    val interactive = UsageStatsHelper.isScreenInteractive(applicationContext)
                    if (!interactive) {
                        nextDelayMs = IDLE_POLL_INTERVAL_MS
                    } else if (
                        UsageStatsHelper.hasUsageAccess(applicationContext) &&
                        UsageStatsHelper.hasOverlayPermission(applicationContext)
                    ) {
                        val poll = UsageStatsHelper.queryForegroundPackageSince(
                            context = applicationContext,
                            sinceMs = lastEventTimestampMs,
                            previousPackage = trackedForegroundPkg,
                        )
                        val prevPkg = trackedForegroundPkg
                        trackedForegroundPkg = poll.activePackage
                        lastEventTimestampMs = poll.lastEventTimeMs

                        val fgPkg = trackedForegroundPkg
                        val now = System.currentTimeMillis()

                        // Any switch to a different app OR leaving a guarded app (Home / Recents)
                        // immediately resets the dismiss transition and launch debounce so
                        // reopening a guarded app ALWAYS prompts Gatekeeper right away.
                        if (fgPkg != packageName && fgPkg != prevPkg) {
                            cachedTodayUsageAtMs = 0L
                            if (fgPkg != dismissTransitionPackage) {
                                dismissTransitionPackage = null
                                dismissTransitionUntilMs = 0L
                            }
                            if (fgPkg != lastLaunchAttemptPkg) {
                                lastLaunchAttemptPkg = null
                                lastLaunchAttemptMs = 0L
                            }
                        }

                        if (fgPkg != null && fgPkg != packageName) {
                            val prefs = prefsRepo.preferencesFlow.first()
                            if (prefs.focusBlockActive && prefs.focusEndsAtMs <= now) {
                                scope.launch { prefsRepo.clearExpiredFocusBlock(now) }
                            }

                            // Check both persisted DataStore state AND live in-memory pass cache
                            // (eliminates any DataStore write latency right after claiming/clearing a pass).
                            val emergencyActive = prefs.isEmergencyActive(now) || liveEmergencyExpiresAtMs > now
                            val livePassMatches = livePassPackage == fgPkg && livePassExpiresAtMs > now
                            val passActiveForPkg = prefs.isPassActiveFor(fgPkg, now) || livePassMatches

                            // Clear stale live cache once expired so we don't keep comparing against it.
                            val livePassExpiredForPkg = livePassPackage == fgPkg && livePassExpiresAtMs in 1..now
                            val persistedPassExpiredForPkg =
                                prefs.activePassPackage == fgPkg && prefs.activePassExpiresAtMs in 1..now

                            val overlayOpenForPkg = overlayVisibleForPackage == fgPkg
                            val dismissTransitionActive =
                                dismissTransitionPackage == fgPkg && now < dismissTransitionUntilMs
                            val launchInFlight =
                                lastLaunchAttemptPkg == fgPkg && (now - lastLaunchAttemptMs) < LAUNCH_IN_FLIGHT_DEBOUNCE_MS

                            if (passActiveForPkg || emergencyActive) {
                                // While permission is granted, allow free entry and reset launch debounce
                                // so the exact moment the pass ends, Gatekeeper pops right back up.
                                lastLaunchAttemptPkg = null
                                lastLaunchAttemptMs = 0L
                                dismissTransitionPackage = null
                                dismissTransitionUntilMs = 0L
                            } else if (!overlayOpenForPkg && !dismissTransitionActive && !launchInFlight) {
                                val guardedApp = localRepo.getGuardedAppsSnapshot()
                                    .firstOrNull { it.packageName == fgPkg && it.isGuarded }
                                val activeSchedule = localRepo.getEnabledSchedulesSnapshot()
                                    .firstOrNull { schedule ->
                                        val applies = schedule.packages().isEmpty() && guardedApp != null ||
                                            fgPkg in schedule.packages()
                                        applies && isScheduleActiveNow(
                                            enabled = schedule.isEnabled,
                                            startMinutes = schedule.startMinutes,
                                            endMinutes = schedule.endMinutes,
                                            daysMask = schedule.daysMask,
                                            nowMs = now,
                                        )
                                    }
                                // B1: Inspect ALL limit groups (enabled + disabled) so a package governed by
                                // a disabled limit group does NOT fall through to the guardedApp fallback.
                                val allMatchingGroups = localRepo.getAllLimitGroupsSnapshot()
                                    .filter { fgPkg in it.packages() }
                                val matchingGroups = allMatchingGroups.filter { it.isEnabled }
                                val hasAnyGroupRule = allMatchingGroups.isNotEmpty()

                                if (guardedApp != null || activeSchedule != null || matchingGroups.isNotEmpty()) {
                                    val isFocusBlock = prefs.isFocusBlockActive(now)
                                    val justExpiredPass = livePassExpiredForPkg || persistedPassExpiredForPkg
                                    val todayKey = todayDateKey(now)
                                    val todayUsageMap = if (
                                        cachedTodayUsageAtMs > 0L &&
                                        cachedTodayDateKey == todayKey &&
                                        (now - cachedTodayUsageAtMs) < USAGE_CACHE_TTL_MS
                                    ) {
                                        cachedTodayUsageMap
                                    } else {
                                        UsageStatsHelper.queryTodayUsageMinutes(applicationContext).also { fresh ->
                                            cachedTodayUsageMap = fresh
                                            cachedTodayUsageAtMs = now
                                            cachedTodayDateKey = todayKey
                                        }
                                    }
                                    val deviceMinutes = todayUsageMap[fgPkg] ?: 0
                                    val passMinutes = if (guardedApp != null && guardedApp.passDateKey == todayKey) {
                                        guardedApp.passMinutesToday
                                    } else {
                                        0
                                    }
                                    var usedMinutes = maxOf(deviceMinutes, passMinutes)
                                    var effectiveLimitMinutes = guardedApp?.dailyLimitMinutes ?: 0
                                    var groupOrLimitReason: String? = null
                                    var shouldTrigger = isFocusBlock || justExpiredPass

                                    if (activeSchedule != null) {
                                        shouldTrigger = true
                                        groupOrLimitReason = "Schedule active · ${activeSchedule.name}"
                                    }

                                    if (matchingGroups.isNotEmpty()) {
                                        for (group in matchingGroups) {
                                            if (!DaysMask.includesToday(group.daysMask, now)) continue
                                            val pkgs = group.packages()
                                            val groupUsed = if (group.isShared && pkgs.size > 1) {
                                                pkgs.sumOf { todayUsageMap[it] ?: 0 }
                                            } else {
                                                deviceMinutes
                                            }
                                            if (group.limitMinutes <= 0) {
                                                shouldTrigger = true
                                                effectiveLimitMinutes = 0
                                                if (groupOrLimitReason == null) {
                                                    groupOrLimitReason = "Permission required"
                                                }
                                            } else if (groupUsed >= group.limitMinutes) {
                                                shouldTrigger = true
                                                usedMinutes = maxOf(usedMinutes, groupUsed)
                                                effectiveLimitMinutes = group.limitMinutes
                                                if (groupOrLimitReason == null) {
                                                    val tag = if (group.isShared && pkgs.size > 1) "Shared limit" else "Daily limit"
                                                    groupOrLimitReason = "$tag reached (${formatMinutesCompact(group.limitMinutes)})"
                                                }
                                            }
                                        }
                                    } else if (!hasAnyGroupRule && guardedApp != null) {
                                        val limitMinutes = guardedApp.dailyLimitMinutes
                                        val limitReached = limitMinutes <= 0 || deviceMinutes >= limitMinutes
                                        if (limitReached) {
                                            shouldTrigger = true
                                            effectiveLimitMinutes = limitMinutes
                                            if (groupOrLimitReason == null) {
                                                groupOrLimitReason = if (limitMinutes > 0) {
                                                    "Daily limit reached (${formatMinutesCompact(limitMinutes)})"
                                                } else {
                                                    "Permission required"
                                                }
                                            }
                                        }
                                    }

                                    if (shouldTrigger) {
                                        lastLaunchAttemptPkg = fgPkg
                                        lastLaunchAttemptMs = now
                                        val reasonLabel = when {
                                            isFocusBlock -> "Focus session active"
                                            justExpiredPass -> "Pass expired"
                                            groupOrLimitReason != null -> groupOrLimitReason
                                            else -> "Permission required"
                                        }
                                        val appDisplayName = guardedApp?.displayName ?: fgPkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                                        val overlayIntent = Intent(
                                            applicationContext,
                                            GatekeeperOverlayActivity::class.java,
                                        ).apply {
                                            addFlags(
                                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                                            )
                                            putExtra(GatekeeperOverlayActivity.EXTRA_PACKAGE_NAME, fgPkg)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_APP_NAME, appDisplayName)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_IS_FOCUS_BLOCK, isFocusBlock)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_REASON_LABEL, reasonLabel)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_USED_MINUTES, usedMinutes)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_LIMIT_MINUTES, effectiveLimitMinutes)
                                        }
                                        try {
                                            startActivity(overlayIntent)
                                        } catch (e: Exception) {
                                            Log.e(TAG, "Failed to launch Gatekeeper overlay for $fgPkg", e)
                                            lastLaunchAttemptPkg = null
                                            lastLaunchAttemptMs = 0L
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Monitor loop tick error", e)
                }
                delay(nextDelayMs)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Gatekeeper Protection",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active while Borderline guards selected apps."
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Borderline is guarding 24/7")
            .setContentText("Checking selected apps before they open.")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPi)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        monitorJob = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "GatekeeperMonitor"
        private const val CHANNEL_ID = "borderline_guard"
        private const val NOTIFICATION_ID = 4091
        private const val WATCHDOG_REQUEST_CODE = 4092
        private const val ACTIVE_POLL_INTERVAL_MS = 450L
        private const val IDLE_POLL_INTERVAL_MS = 1_500L
        private const val LAUNCH_IN_FLIGHT_DEBOUNCE_MS = 1_200L
        private const val DISMISS_TRANSITION_MS = 1_500L
        private const val MAX_SUPPRESS_DURATION_MS = 10_000L
        private const val USAGE_CACHE_TTL_MS = 8_000L
        private const val TASK_REMOVED_RESTART_DELAY_MS = 1_000L
        private const val WATCHDOG_INTERVAL_MS = 5 * 60_000L
        const val ACTION_STOP = "com.example.action.STOP_GUARD"

        @Volatile
        private var overlayVisibleForPackage: String? = null

        @Volatile
        private var dismissTransitionPackage: String? = null

        @Volatile
        private var dismissTransitionUntilMs: Long = 0L

        @Volatile
        private var livePassPackage: String? = null

        @Volatile
        private var livePassExpiresAtMs: Long = 0L

        @Volatile
        private var liveEmergencyExpiresAtMs: Long = 0L

        fun setOverlayVisible(packageName: String) {
            overlayVisibleForPackage = packageName
        }

        fun clearOverlayVisible(packageName: String) {
            if (overlayVisibleForPackage == packageName) {
                overlayVisibleForPackage = null
            }
        }

        fun onUserDismissedOverlay(packageName: String) {
            dismissTransitionPackage = packageName
            dismissTransitionUntilMs = System.currentTimeMillis() + DISMISS_TRANSITION_MS
            clearOverlayVisible(packageName)
        }

        fun onPassGranted(packageName: String, expiresAtMs: Long) {
            livePassPackage = packageName
            livePassExpiresAtMs = expiresAtMs
            if (dismissTransitionPackage == packageName) {
                dismissTransitionPackage = null
                dismissTransitionUntilMs = 0L
            }
        }

        fun onPassCleared() {
            livePassPackage = null
            livePassExpiresAtMs = 0L
        }

        fun onEmergencyGranted(expiresAtMs: Long) {
            liveEmergencyExpiresAtMs = expiresAtMs
            dismissTransitionPackage = null
            dismissTransitionUntilMs = 0L
        }

        fun onEmergencyCleared() {
            liveEmergencyExpiresAtMs = 0L
        }

        fun suppressTemporarily(packageName: String, durationMs: Long = DISMISS_TRANSITION_MS) {
            dismissTransitionPackage = packageName
            dismissTransitionUntilMs = System.currentTimeMillis() + durationMs.coerceIn(0L, MAX_SUPPRESS_DURATION_MS)
        }

        fun scheduleWatchdog(context: Context, delayMs: Long) {
            runCatching {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val restartIntent = Intent(context, BootAndRestartReceiver::class.java).apply {
                    action = BootAndRestartReceiver.ACTION_RESTART_GUARD
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    WATCHDOG_REQUEST_CODE,
                    restartIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val triggerAt = SystemClock.elapsedRealtime() + delayMs
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi,
                )
            }
        }

        fun cancelWatchdog(context: Context) {
            runCatching {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val restartIntent = Intent(context, BootAndRestartReceiver::class.java).apply {
                    action = BootAndRestartReceiver.ACTION_RESTART_GUARD
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    WATCHDOG_REQUEST_CODE,
                    restartIntent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }

        fun start(context: Context): Result<Unit> {
            val intent = Intent(context, GatekeeperMonitorService::class.java)
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                Unit
            }.onFailure { e ->
                Log.w(TAG, "Unable to start GatekeeperMonitorService directly", e)
            }
        }

        fun stop(context: Context) {
            cancelWatchdog(context)
            val intent = Intent(context, GatekeeperMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
