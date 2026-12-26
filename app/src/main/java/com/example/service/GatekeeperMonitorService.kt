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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    private var lastHandledPackage: String? = null
    private var lastHandledAtMs: Long = 0L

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

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        scope.launch {
            while (isActive) {
                try {
                    val now = System.currentTimeMillis()
                    if (UsageStatsHelper.hasUsageAccess(applicationContext) &&
                        UsageStatsHelper.hasOverlayPermission(applicationContext)
                    ) {
                        val fgPkg = UsageStatsHelper.queryLatestForegroundPackage(applicationContext)
                        if (fgPkg != null && fgPkg != packageName) {
                            val prefs = prefsRepo.preferencesFlow.first()
                            val emergencyActive = prefs.isEmergencyActive(now)
                            val passActiveForPkg = prefs.isPassActiveFor(fgPkg, now)
                            val cooldownActive = suppressedPackage == fgPkg && now < suppressedUntilMs
                            val recentlyHandled = lastHandledPackage == fgPkg && (now - lastHandledAtMs) < 4_000L

                            if (!emergencyActive && !passActiveForPkg && !cooldownActive && !recentlyHandled) {
                                val guardedApp = localRepo.getGuardedAppsSnapshot()
                                    .firstOrNull { it.packageName == fgPkg && it.isGuarded }
                                if (guardedApp != null) {
                                    val isFocusBlock = prefs.isFocusBlockActive(now)
                                    val deviceMinutes = UsageStatsHelper
                                        .queryTodayUsageMinutes(applicationContext)[fgPkg] ?: 0
                                    val passMinutes = if (guardedApp.passDateKey == com.example.data.todayDateKey(now)) {
                                        guardedApp.passMinutesToday
                                    } else {
                                        0
                                    }
                                    val usedMinutes = maxOf(deviceMinutes, passMinutes)

                                    lastHandledPackage = fgPkg
                                    lastHandledAtMs = now
                                    val reasonLabel = if (isFocusBlock) {
                                        "Focus session active"
                                    } else {
                                        "Permission required"
                                    }
                                    val overlayIntent = Intent(
                                        applicationContext,
                                        GatekeeperOverlayActivity::class.java
                                    ).apply {
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                                        )
                                        putExtra(GatekeeperOverlayActivity.EXTRA_PACKAGE_NAME, guardedApp.packageName)
                                        putExtra(GatekeeperOverlayActivity.EXTRA_APP_NAME, guardedApp.displayName)
                                        putExtra(GatekeeperOverlayActivity.EXTRA_IS_FOCUS_BLOCK, isFocusBlock)
                                        putExtra(GatekeeperOverlayActivity.EXTRA_REASON_LABEL, reasonLabel)
                                        putExtra(GatekeeperOverlayActivity.EXTRA_USED_MINUTES, usedMinutes)
                                        putExtra(GatekeeperOverlayActivity.EXTRA_LIMIT_MINUTES, 0)
                                    }
                                    startActivity(overlayIntent)
                                }
                            } else if (fgPkg != lastHandledPackage && !cooldownActive) {
                                lastHandledPackage = null
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Keep monitoring resilient without crashing the foreground service
                }
                delay(1200L)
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
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "threshold_guard"
        private const val NOTIFICATION_ID = 4091
        const val ACTION_STOP = "com.example.action.STOP_GUARD"

        @Volatile
        private var suppressedPackage: String? = null

        @Volatile
        private var suppressedUntilMs: Long = 0L

        fun suppressTemporarily(packageName: String, durationMs: Long = 10_000L) {
            suppressedPackage = packageName
            suppressedUntilMs = System.currentTimeMillis() + durationMs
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
