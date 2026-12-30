package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.PreferencesRepository
import com.example.data.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps Borderline's Gatekeeper protection running 24/7 by restarting
 * [GatekeeperMonitorService] after device reboot, app update, task swipe,
 * or periodic watchdog wake-ups whenever protection is enabled.
 */
class BootAndRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val allowed = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_QUICKBOOT_POWERON ||
            (action == ACTION_RESTART_GUARD && isInternalRestartIntent(context, intent))
        if (!allowed) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(appCtx).preferencesFlow.first()
                val hasPerms = UsageStatsHelper.hasUsageAccess(appCtx) &&
                    UsageStatsHelper.hasOverlayPermission(appCtx)
                if (prefs.protectionEnabled && hasPerms) {
                    runCatching {
                        GatekeeperMonitorService.start(appCtx)
                    }.onFailure { e ->
                        Log.w(TAG, "Unable to restart guard service from $action", e)
                    }
                }
                // Reconcile any active or expired Focus/Pomodoro timer across reboot/update
                runCatching {
                    FocusTimerController.reconcile(appCtx, postNotification = true)
                }.onFailure { e ->
                    Log.w(TAG, "Unable to reconcile focus timer from $action", e)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error handling broadcast $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isInternalRestartIntent(context: Context, intent: Intent): Boolean {
        val targetPackage = context.packageName
        return intent.`package` == targetPackage || intent.component?.packageName == targetPackage
    }

    companion object {
        private const val TAG = "BootAndRestartReceiver"
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        const val ACTION_RESTART_GUARD = "com.example.action.RESTART_GUARD"
    }
}
