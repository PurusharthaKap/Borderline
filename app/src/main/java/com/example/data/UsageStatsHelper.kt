package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

private val APP_ACCENT_PALETTE = listOf(
    0xFF1A544E,
    0xFFB84C65,
    0xFF35638B,
    0xFFC25E2E,
    0xFF4A5699,
    0xFF2E7855,
    0xFF8C3B3B,
    0xFF25303B,
)

object UsageStatsHelper {
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasNotificationPermission(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun createUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun createOverlaySettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )

    fun createRequestIgnoreBatteryOptimizationsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )

    fun createBatteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun createAppDetailsSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )

    /**
     * Opens OEM background/autostart/pop-up permission settings where supported
     * (Xiaomi/HyperOS/Redmi/POCO, Oppo, Vivo, OnePlus, Huawei), falling back cleanly
     * to the standard Android App Info page.
     */
    fun createOemBackgroundSettingsIntent(context: Context): Intent {
        val pm = context.packageManager
        val pkg = context.packageName
        val candidates = listOf(
            // Xiaomi / HyperOS / MIUI: Other permissions (includes "Display pop-up windows in background")
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity",
                )
                putExtra("extra_pkgname", pkg)
            },
            // Xiaomi / HyperOS / MIUI: Autostart
            Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                )
            },
            // Oppo / Realme / OnePlus ColorOS
            Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                )
            },
            // Vivo / iQOO
            Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                )
            },
            // Huawei / Honor
            Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
            },
        )
        for (candidate in candidates) {
            if (pm.resolveActivity(candidate, 0) != null) {
                return candidate
            }
        }
        return createAppDetailsSettingsIntent(context)
    }

    data class ForegroundPollResult(
        val activePackage: String?,
        val lastEventTimeMs: Long,
        val sawTransition: Boolean,
    )

    fun isScreenInteractive(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return true
        return pm.isInteractive
    }

    /**
     * Incrementally tracks the currently active foreground package from UsageEvents.
     * Unlike a short fixed lookback, passing [sinceMs] and [previousPackage] preserves
     * awareness of an app that has stayed open for minutes or hours (so Gatekeeper can
     * re-prompt the exact moment a pass timer expires).
     */
    fun queryForegroundPackageSince(
        context: Context,
        sinceMs: Long,
        previousPackage: String?,
        initialLookbackMs: Long = 30 * 60_000L,
    ): ForegroundPollResult {
        if (!hasUsageAccess(context)) {
            return ForegroundPollResult(previousPackage, sinceMs, sawTransition = false)
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return ForegroundPollResult(previousPackage, sinceMs, sawTransition = false)

        val endMs = System.currentTimeMillis()
        val startMs = if (sinceMs > 0L) {
            // Small overlap prevents missing boundary events between polls.
            (sinceMs - 500L).coerceAtLeast(endMs - 60_000L)
        } else {
            endMs - initialLookbackMs
        }
        if (endMs <= startMs) {
            return ForegroundPollResult(previousPackage, sinceMs, sawTransition = false)
        }

        return try {
            val events = usm.queryEvents(startMs, endMs)
            val event = UsageEvents.Event()
            var latestPkg = previousPackage
            var latestStateTime = if (sinceMs > 0L) sinceMs else 0L
            var maxEventTime = sinceMs
            var sawTransition = false

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.timeStamp > maxEventTime) {
                    maxEventTime = event.timeStamp
                }
                val pkg = event.packageName
                if (pkg.isNullOrBlank()) continue
                val isForeground = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    @Suppress("DEPRECATION")
                    (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
                val isBackground = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                    event.eventType == UsageEvents.Event.ACTIVITY_STOPPED ||
                    @Suppress("DEPRECATION")
                    (event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND)

                if (isForeground && event.timeStamp >= latestStateTime) {
                    latestStateTime = event.timeStamp
                    latestPkg = pkg
                    sawTransition = true
                } else if (isBackground && pkg == latestPkg && event.timeStamp > latestStateTime) {
                    // User navigated away (e.g. Home / Recents) even if the launcher didn't emit ACTIVITY_RESUMED.
                    // Clearing latestPkg guarantees reopening the app always re-prompts Gatekeeper.
                    latestStateTime = event.timeStamp
                    latestPkg = null
                    sawTransition = true
                }
            }

            // Fallback when the service just woke up and no resume event fell inside the lookback window
            if (latestPkg == null && previousPackage == null && sinceMs == 0L) {
                val stats = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    endMs - 10 * 60_000L,
                    endMs,
                )
                val recent = stats
                    ?.filter { it.lastTimeUsed >= endMs - 30_000L && !it.packageName.isNullOrBlank() }
                    ?.maxByOrNull { it.lastTimeUsed }
                if (recent != null) {
                    latestPkg = recent.packageName
                }
            }

            ForegroundPollResult(
                activePackage = latestPkg,
                lastEventTimeMs = maxEventTime,
                sawTransition = sawTransition,
            )
        } catch (_: SecurityException) {
            ForegroundPollResult(previousPackage, sinceMs, sawTransition = false)
        }
    }

    /**
     * Returns the most recent package that transitioned to foreground within [lookbackMs].
     */
    fun queryLatestForegroundPackage(context: Context, lookbackMs: Long = 10_000L): String? =
        queryForegroundPackageSince(
            context = context,
            sinceMs = 0L,
            previousPackage = null,
            initialLookbackMs = lookbackMs,
        ).activePackage

    /**
     * Lists user-installed launchable apps via the manifest <queries> intent filter.
     * Avoids QUERY_ALL_PACKAGES.
     */
    fun queryInstalledLauncherApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val selfPkg = context.packageName
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) return@mapNotNull null
                val accent = APP_ACCENT_PALETTE[kotlin.math.abs(pkg.hashCode()) % APP_ACCENT_PALETTE.size]
                InstalledAppInfo(
                    packageName = pkg,
                    displayName = label,
                    monogram = buildMonogram(label),
                    accentHex = accent,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.displayName.lowercase() }
    }

    /**
     * Reads today's foreground minutes per package strictly on-device.
     */
    fun queryTodayUsageMinutes(context: Context): Map<String, Int> {
        if (!hasUsageAccess(context)) return emptyMap()
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyMap()

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val endMs = System.currentTimeMillis()
        if (endMs <= startMs) return emptyMap()

        return try {
            val totalsMs = mutableMapOf<String, Long>()

            // Source 1: system daily aggregated buckets
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startMs,
                endMs,
            )
            if (stats != null) {
                for (entry in stats) {
                    if (entry.totalTimeInForeground > 0L) {
                        totalsMs[entry.packageName] =
                            (totalsMs[entry.packageName] ?: 0L) + entry.totalTimeInForeground
                    }
                }
            }

            // Source 2: accurate UsageEvents sum since local midnight (prevents stale daily bucket lag)
            val events = usageStatsManager.queryEvents(startMs, endMs)
            val event = UsageEvents.Event()
            val activeStart = mutableMapOf<String, Long>()
            val eventTotals = mutableMapOf<String, Long>()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val isResume = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    @Suppress("DEPRECATION")
                    (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
                val isPause = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                    event.eventType == UsageEvents.Event.ACTIVITY_STOPPED ||
                    @Suppress("DEPRECATION")
                    (event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND)
                if (isResume) {
                    activeStart.putIfAbsent(pkg, event.timeStamp)
                } else if (isPause) {
                    val started = activeStart.remove(pkg)
                    if (started != null && event.timeStamp > started) {
                        eventTotals[pkg] = (eventTotals[pkg] ?: 0L) + (event.timeStamp - started)
                    }
                }
            }
            for ((pkg, started) in activeStart) {
                if (endMs > started) {
                    eventTotals[pkg] = (eventTotals[pkg] ?: 0L) + (endMs - started)
                }
            }

            val merged = mutableMapOf<String, Int>()
            val allKeys = totalsMs.keys + eventTotals.keys
            for (pkg in allKeys) {
                val bestMs = maxOf(totalsMs[pkg] ?: 0L, eventTotals[pkg] ?: 0L)
                if (bestMs >= 60_000L) {
                    merged[pkg] = (bestMs / 60_000L).toInt()
                }
            }
            merged
        } catch (_: SecurityException) {
            emptyMap()
        }
    }
}
