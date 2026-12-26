package com.example.service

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
import androidx.core.app.NotificationCompat
import com.example.GatekeeperOverlayActivity
import com.example.MainActivity
import com.example.R
import com.example.data.PreferencesRepository
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.UsageStatsHelper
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

    override fun onCreate() {
        super.onCreate()
        localRepo = ThresholdLocalRepository(ThresholdDatabase.getInstance(applicationContext))
        prefsRepo = PreferencesRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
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

        ensureMonitoringLoop()
        return START_STICKY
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

                        // Any switch to a different app (including Home launcher or Recents)
                        // immediately resets the short dismiss transition and launch debounce so
                        // reopening a guarded app ALWAYS prompts Gatekeeper right away.
                        if (fgPkg != null && fgPkg != packageName && fgPkg != prevPkg) {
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
                                if (guardedApp != null) {
                                    val isFocusBlock = prefs.isFocusBlockActive(now)
                                    val justExpiredPass = livePassExpiredForPkg || persistedPassExpiredForPkg
                                    val deviceMinutes = UsageStatsHelper
                                        .queryTodayUsageMinutes(applicationContext)[fgPkg] ?: 0
                                    val passMinutes = if (guardedApp.passDateKey == todayDateKey(now)) {
                                        guardedApp.passMinutesToday
                                    } else {
                                        0
                                    }
                                    val usedMinutes = maxOf(deviceMinutes, passMinutes)
                                    val limitMinutes = guardedApp.dailyLimitMinutes
                                    val limitReached = limitMinutes <= 0 || deviceMinutes >= limitMinutes

                                    if (isFocusBlock || limitReached || justExpiredPass) {
                                        lastLaunchAttemptPkg = fgPkg
                                        lastLaunchAttemptMs = now
                                        val reasonLabel = when {
                                            isFocusBlock -> "Focus session active"
                                            justExpiredPass -> "Pass expired"
                                            limitMinutes > 0 -> "Daily limit reached (${limitMinutes}m)"
                                            else -> "Permission required"
                                        }
                                        val overlayIntent = Intent(
                                            applicationContext,
                                            GatekeeperOverlayActivity::class.java,
                                        ).apply {
                                            addFlags(
                                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                                            )
                                            putExtra(GatekeeperOverlayActivity.EXTRA_PACKAGE_NAME, guardedApp.packageName)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_APP_NAME, guardedApp.displayName)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_IS_FOCUS_BLOCK, isFocusBlock)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_REASON_LABEL, reasonLabel)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_USED_MINUTES, usedMinutes)
                                            putExtra(GatekeeperOverlayActivity.EXTRA_LIMIT_MINUTES, limitMinutes)
                                        }
                                        startActivity(overlayIntent)
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Keep monitoring resilient without crashing the foreground service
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
                description = "Active while Threshold guards selected apps."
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
            .setContentTitle("Threshold is guarding")
            .setContentText("Checking selected apps before they open.")
            .setOngoing(true)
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
        private const val CHANNEL_ID = "threshold_guard"
        private const val NOTIFICATION_ID = 4091
        private const val ACTIVE_POLL_INTERVAL_MS = 600L
        private const val IDLE_POLL_INTERVAL_MS = 1_500L
        private const val LAUNCH_IN_FLIGHT_DEBOUNCE_MS = 1_500L
        private const val DISMISS_TRANSITION_MS = 2_000L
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
            dismissTransitionUntilMs = System.currentTimeMillis() + durationMs.coerceAtMost(DISMISS_TRANSITION_MS)
        }

        fun start(context: Context) {
            val intent = Intent(context, GatekeeperMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GatekeeperMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
