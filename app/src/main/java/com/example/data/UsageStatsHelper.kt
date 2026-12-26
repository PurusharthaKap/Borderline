package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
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

    fun createUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun createOverlaySettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )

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
            var latestResumedTime = if (sinceMs > 0L) sinceMs else 0L
            var maxEventTime = sinceMs
            var sawTransition = false

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.timeStamp > maxEventTime) {
                    maxEventTime = event.timeStamp
                }
                val isForeground = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    @Suppress("DEPRECATION")
                    (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
                if (isForeground && event.timeStamp >= latestResumedTime && !event.packageName.isNullOrBlank()) {
                    latestResumedTime = event.timeStamp
                    latestPkg = event.packageName
                    sawTransition = true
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
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startMs,
                endMs
            ) ?: return emptyMap()
            val result = mutableMapOf<String, Long>()
            for (entry in stats) {
                if (entry.totalTimeInForeground > 0L) {
                    result[entry.packageName] =
                        (result[entry.packageName] ?: 0L) + entry.totalTimeInForeground
                }
            }
            result.mapValues { (_, ms) -> (ms / 60_000L).toInt() }
        } catch (_: SecurityException) {
            emptyMap()
        }
    }
}
