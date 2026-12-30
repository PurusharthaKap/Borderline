package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles AlarmManager completion wake-ups and ongoing/completion notification actions
 * for Focus & Pomodoro timers even when the UI process is dead.
 */
class FocusTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val allowed = action == FocusTimerService.ACTION_ALARM_COMPLETE ||
            action == FocusTimerService.ACTION_PAUSE ||
            action == FocusTimerService.ACTION_RESUME ||
            action == FocusTimerService.ACTION_STOP ||
            action == FocusTimerService.ACTION_SKIP_BREAK ||
            action == FocusTimerService.ACTION_START_BREAK ||
            action == FocusTimerService.ACTION_START_NEXT_ROUND
        if (!allowed) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleAction(appCtx, action, System.currentTimeMillis())
            } catch (e: Exception) {
                Log.w(TAG, "Error handling timer action $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "FocusTimerReceiver"

        suspend fun handleAction(
            context: Context,
            action: String,
            nowMs: Long = System.currentTimeMillis(),
        ) {
            val appCtx = context.applicationContext
            when (action) {
                FocusTimerService.ACTION_ALARM_COMPLETE ->
                    FocusTimerController.reconcile(appCtx, nowMs, postNotification = true)
                FocusTimerService.ACTION_PAUSE ->
                    FocusTimerController.pause(appCtx, nowMs)
                FocusTimerService.ACTION_RESUME ->
                    FocusTimerController.resume(appCtx, nowMs)
                FocusTimerService.ACTION_STOP ->
                    FocusTimerController.endEarly(appCtx, nowMs)
                FocusTimerService.ACTION_SKIP_BREAK ->
                    FocusTimerController.skipBreak(appCtx, nowMs)
                FocusTimerService.ACTION_START_BREAK ->
                    FocusTimerController.startBreak(appCtx, nowMs = nowMs)
                FocusTimerService.ACTION_START_NEXT_ROUND ->
                    FocusTimerController.startNextRound(appCtx, nowMs)
            }
        }
    }
}
