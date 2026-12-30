package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.GatekeeperPreferences
import com.example.data.GuardedAppEntity
import com.example.ui.GatekeeperChatUiState
import com.example.ui.components.GatekeeperChatExperience

@Composable
fun CheckInScreen(
    preferences: GatekeeperPreferences,
    apps: List<GuardedAppEntity>,
    selectedPackageName: String?,
    chatState: GatekeeperChatUiState,
    usedMinutesProvider: (GuardedAppEntity) -> Int,
    onSelectApp: (String) -> Unit,
    onSendMessage: (GuardedAppEntity, String) -> Unit,
    onRetryMessage: (GuardedAppEntity, String) -> Unit,
    onClaimPass: (GuardedAppEntity, Int) -> Unit,
    onAcceptMindfulPassAfterWait: (GuardedAppEntity) -> Unit,
    onStartQuickFocus: (String) -> Unit,
    onOpenEmergencySheet: () -> Unit,
    onOpenWithPass: (GuardedAppEntity) -> Unit,
    onBack: () -> Unit,
    nowMs: Long = System.currentTimeMillis(),
) {
    BackHandler { onBack() }

    val availableApps = remember(apps) {
        apps.filter { it.isGuarded }.ifEmpty { apps }
    }
    val selectedApp = remember(availableApps, selectedPackageName) {
        availableApps.firstOrNull { it.packageName == selectedPackageName }
            ?: availableApps.firstOrNull()
    }

    val reasonLabel = remember(
        selectedApp,
        preferences.focusBlockActive,
        preferences.focusEndsAtMs,
        preferences.activePassPackage,
        preferences.activePassExpiresAtMs,
        nowMs,
    ) {
        if (selectedApp == null) {
            "Ask Gatekeeper"
        } else {
            val remainingMins = if (preferences.isPassActiveFor(selectedApp.packageName, nowMs)) {
                (((preferences.activePassExpiresAtMs - nowMs) + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
            } else {
                0
            }
            when {
                preferences.isFocusBlockActive(nowMs) -> "Focus session active"
                remainingMins > 0 -> "Pass active \u00B7 ${com.example.data.formatMinutesCompact(remainingMins)} left"
                else -> "Permission required"
            }
        }
    }

    GatekeeperChatExperience(
        appName = selectedApp?.displayName ?: "App",
        gatekeeperName = preferences.gatekeeperName,
        reasonLabel = reasonLabel,
        messages = chatState.messages,
        isThinking = chatState.isThinking,
        showInitialGate = false,
        waitRemainingSeconds = chatState.waitRemainingSeconds,
        onSendMessage = { text ->
            if (selectedApp != null) onSendMessage(selectedApp, text)
        },
        onRetryMessage = { text ->
            if (selectedApp != null) onRetryMessage(selectedApp, text)
        },
        onClaimPass = { mins ->
            if (selectedApp != null) onClaimPass(selectedApp, mins)
        },
        onAcceptPostWaitPass = {
            if (selectedApp != null) onAcceptMindfulPassAfterWait(selectedApp)
        },
        onOpenFocus = {
            onStartQuickFocus("Mindful pause after ${selectedApp?.displayName ?: "app"}")
        },
        onOpenEmergency = onOpenEmergencySheet,
        onClose = onBack,
        onOpenWithPass = {
            if (selectedApp != null) onOpenWithPass(selectedApp) else onBack()
        },
        availableApps = availableApps,
        selectedAppPackage = selectedApp?.packageName,
        onSelectApp = onSelectApp,
    )
}
