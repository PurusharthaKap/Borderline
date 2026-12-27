package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppLimitGroupEntity
import com.example.data.ChatTurn
import com.example.data.CheckInRecordEntity
import com.example.data.DaysMask
import com.example.data.EmergencyDuration
import com.example.data.EmergencyPassLogEntity
import com.example.data.FocusSessionEntity
import com.example.data.FocusSkyMode
import com.example.data.GatekeeperAiService
import com.example.data.GatekeeperDecision
import com.example.data.GatekeeperPersonality
import com.example.data.GatekeeperPreferences
import com.example.data.GuardedAppEntity
import com.example.data.InstalledAppInfo
import com.example.data.PreferencesRepository
import com.example.data.ScheduleEntity
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.UsageStatsHelper
import com.example.data.todayDateKey
import com.example.service.GatekeeperMonitorService
import com.example.ui.components.GatekeeperChatItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "ThresholdViewModel"

data class GatekeeperChatUiState(
    val messages: List<GatekeeperChatItem> = emptyList(),
    val isThinking: Boolean = false,
    val waitRemainingSeconds: Int = 0,
    val passClaimed: Boolean = false,
)

enum class FocusPhase { SETUP, RUNNING, PAUSED, BREAK_RUNNING, COMPLETED }

const val MAX_FOCUS_SECONDS = 24L * 3600L

data class FocusUiState(
    val phase: FocusPhase = FocusPhase.SETUP,
    val selectedDurationSeconds: Long = 25 * 60L,
    val isPomodoro: Boolean = true,
    val label: String = "",
    val totalSeconds: Long = 25 * 60L,
    val remainingSeconds: Long = 25 * 60L,
    val completedFocusMinutes: Int = 0,
) {
    val selectedDurationMinutes: Int
        get() = (selectedDurationSeconds / 60L).toInt()
}

class ThresholdViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ThresholdDatabase.getInstance(application)
    private val localRepo = ThresholdLocalRepository(db)
    private val prefsRepo = PreferencesRepository(application)
    private val aiService = GatekeeperAiService()

    val preferences: StateFlow<GatekeeperPreferences> = prefsRepo.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GatekeeperPreferences()
        )

    val apps: StateFlow<List<GuardedAppEntity>> = localRepo.guardedApps
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val limitGroups: StateFlow<List<AppLimitGroupEntity>> = localRepo.limitGroups
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val schedules: StateFlow<List<ScheduleEntity>> = localRepo.schedules
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recentCheckIns: StateFlow<List<CheckInRecordEntity>> = localRepo.recentCheckIns
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recentFocusSessions: StateFlow<List<FocusSessionEntity>> = localRepo.recentFocusSessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recentEmergencyLogs: StateFlow<List<EmergencyPassLogEntity>> = localRepo.recentEmergencyLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _hasUsageAccess = MutableStateFlow(UsageStatsHelper.hasUsageAccess(application))
    val hasUsageAccess: StateFlow<Boolean> = _hasUsageAccess.asStateFlow()

    private val _hasOverlayPermission = MutableStateFlow(UsageStatsHelper.hasOverlayPermission(application))
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _hasIgnoringBatteryOptimizations =
        MutableStateFlow(UsageStatsHelper.isIgnoringBatteryOptimizations(application))
    val hasIgnoringBatteryOptimizations: StateFlow<Boolean> = _hasIgnoringBatteryOptimizations.asStateFlow()

    private val _hasNotificationPermission =
        MutableStateFlow(UsageStatsHelper.hasNotificationPermission(application))
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    val onboardingCompleted: StateFlow<Boolean?> = prefsRepo.onboardingCompletedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null,
        )

    private val _deviceUsageMinutes = MutableStateFlow<Map<String, Int>>(emptyMap())
    val deviceUsageMinutes: StateFlow<Map<String, Int>> = _deviceUsageMinutes.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _chatState = MutableStateFlow(GatekeeperChatUiState())
    val chatState: StateFlow<GatekeeperChatUiState> = _chatState.asStateFlow()

    private val _selectedCheckInAppPkg = MutableStateFlow<String?>(null)
    val selectedCheckInAppPkg: StateFlow<String?> = _selectedCheckInAppPkg.asStateFlow()

    private val _focusState = MutableStateFlow(FocusUiState())
    val focusState: StateFlow<FocusUiState> = _focusState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var focusTimerJob: Job? = null
    private var waitTimerJob: Job? = null

    init {
        refreshSystemState()
        loadInstalledApps()
        startClockTicker()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _nowMs.value = System.currentTimeMillis()
            }
        }
    }

    fun refreshSystemState() {
        val ctx = getApplication<Application>()
        val usageGranted = UsageStatsHelper.hasUsageAccess(ctx)
        val overlayGranted = UsageStatsHelper.hasOverlayPermission(ctx)
        val batteryUnrestricted = UsageStatsHelper.isIgnoringBatteryOptimizations(ctx)
        val notifGranted = UsageStatsHelper.hasNotificationPermission(ctx)
        _hasUsageAccess.value = usageGranted
        _hasOverlayPermission.value = overlayGranted
        _hasIgnoringBatteryOptimizations.value = batteryUnrestricted
        _hasNotificationPermission.value = notifGranted

        if (usageGranted) {
            viewModelScope.launch(Dispatchers.IO) {
                _deviceUsageMinutes.value = UsageStatsHelper.queryTodayUsageMinutes(ctx)
            }
        } else {
            _deviceUsageMinutes.value = emptyMap()
        }

        if (usageGranted && overlayGranted) {
            viewModelScope.launch {
                val enabled = prefsRepo.preferencesFlow.first().protectionEnabled
                val userPaused = prefsRepo.isProtectionUserPausedFlow.first()
                if (!enabled && !userPaused) {
                    prefsRepo.setProtectionEnabled(true)
                    runCatching { GatekeeperMonitorService.start(ctx) }
                } else if (enabled) {
                    runCatching { GatekeeperMonitorService.start(ctx) }
                }
            }
        }
    }

    fun loadInstalledApps() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) {
                UsageStatsHelper.queryInstalledLauncherApps(ctx)
            }
            _installedApps.value = found
        }
    }

    fun usedMinutesForApp(app: GuardedAppEntity): Int {
        val deviceMins = _deviceUsageMinutes.value[app.packageName] ?: 0
        val loggedPassMins = if (app.passDateKey == todayDateKey()) app.passMinutesToday else 0
        return maxOf(deviceMins, loggedPassMins)
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun completeOnboarding() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
            val usageReady = UsageStatsHelper.hasUsageAccess(ctx)
            val overlayReady = UsageStatsHelper.hasOverlayPermission(ctx)
            if (usageReady && overlayReady) {
                prefsRepo.setProtectionEnabled(true)
                runCatching { GatekeeperMonitorService.start(ctx) }
            }
        }
    }

    // --- Real-Time Overlay Guard Service ---
    fun setProtectionEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        if (enabled && (!UsageStatsHelper.hasOverlayPermission(ctx) || !UsageStatsHelper.hasUsageAccess(ctx))) {
            _statusMessage.value = "Grant Display over apps and Usage Access first."
            return
        }
        viewModelScope.launch {
            prefsRepo.setProtectionEnabled(enabled)
            runCatching {
                if (enabled) {
                    GatekeeperMonitorService.start(ctx)
                    _statusMessage.value = "Gatekeeper protection active."
                } else {
                    GatekeeperMonitorService.stop(ctx)
                    _statusMessage.value = "Gatekeeper protection paused."
                }
            }.onFailure { e ->
                Log.e(TAG, "Failed to toggle monitor service", e)
                _statusMessage.value = e.localizedMessage ?: "Couldn't start guard service."
            }
        }
    }

    // --- User-Authored App Limits ---
    fun toggleAppGuarded(packageName: String, guarded: Boolean) {
        viewModelScope.launch {
            localRepo.setAppGuarded(packageName, guarded)
        }
    }

    fun updateAppDailyLimit(packageName: String, limitMinutes: Int) {
        viewModelScope.launch {
            localRepo.setDailyLimit(packageName, limitMinutes)
        }
    }

    fun addInstalledApp(info: InstalledAppInfo) {
        viewModelScope.launch {
            localRepo.addApp(
                packageName = info.packageName,
                displayName = info.displayName,
                dailyLimitMinutes = 0,
                category = "App",
                accentHex = info.accentHex,
            )
            _statusMessage.value = "Guarding ${info.displayName}."
        }
    }

    fun addCustomApp(name: String, packageName: String) {
        viewModelScope.launch {
            localRepo.addApp(
                packageName = packageName,
                displayName = name,
                dailyLimitMinutes = 0,
                category = "Custom",
                accentHex = 0xFF1A544E,
            )
            _statusMessage.value = "Added $name."
        }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch {
            localRepo.removeApp(packageName)
        }
    }

    // --- Grouped Limits & Schedules ---
    fun saveLimitGroup(
        id: Long = 0L,
        label: String,
        selectedApps: List<InstalledAppInfo>,
        limitMinutes: Int,
        isShared: Boolean,
        daysMask: Int,
        isEnabled: Boolean = true,
    ) {
        viewModelScope.launch {
            localRepo.saveLimitGroup(
                id = id,
                label = label,
                selectedApps = selectedApps,
                limitMinutes = limitMinutes,
                isShared = isShared,
                daysMask = daysMask.takeIf { it != 0 } ?: DaysMask.EVERY_DAY,
                isEnabled = isEnabled,
            )
            _statusMessage.value = if (id == 0L) "Limit saved." else "Limit updated."
        }
    }

    fun toggleLimitGroupEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            localRepo.setLimitGroupEnabled(id, enabled)
        }
    }

    fun deleteLimitGroup(id: Long) {
        viewModelScope.launch {
            localRepo.deleteLimitGroup(id)
            _statusMessage.value = "Limit removed."
        }
    }

    fun saveSchedule(
        id: Long = 0L,
        name: String,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
        selectedApps: List<InstalledAppInfo>,
        isEnabled: Boolean = true,
        templateKey: String = "",
    ) {
        viewModelScope.launch {
            localRepo.saveSchedule(
                id = id,
                name = name,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                daysMask = daysMask.takeIf { it != 0 } ?: DaysMask.EVERY_DAY,
                selectedApps = selectedApps,
                isEnabled = isEnabled,
                templateKey = templateKey,
            )
            _statusMessage.value = if (id == 0L) "Schedule saved." else "Schedule updated."
        }
    }

    fun toggleScheduleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            localRepo.setScheduleEnabled(id, enabled)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            localRepo.deleteSchedule(id)
            _statusMessage.value = "Schedule removed."
        }
    }

    // --- Gatekeeper Configuration ---
    fun setGatekeeperName(name: String) {
        viewModelScope.launch { prefsRepo.setGatekeeperName(name) }
    }

    fun setPersonality(personality: GatekeeperPersonality) {
        viewModelScope.launch { prefsRepo.setPersonality(personality) }
    }

    fun setStrictness(level: Int) {
        viewModelScope.launch { prefsRepo.setStrictness(level) }
    }

    fun setShareSingleAppLimit(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShareSingleAppLimit(enabled) }
    }

    fun clearLocalHistory() {
        viewModelScope.launch {
            localRepo.clearLocalHistory()
            GatekeeperMonitorService.onPassCleared()
            prefsRepo.clearActiveAppPass()
            _statusMessage.value = "History cleared."
        }
    }

    // --- Emergency Pass ---
    fun activateEmergencyPass(duration: EmergencyDuration) {
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val expires = start + duration.minutes * 60_000L
            GatekeeperMonitorService.onEmergencyGranted(expires)
            prefsRepo.activateEmergencyPass(duration, expires)
            localRepo.recordEmergencyPass(duration, start, expires)
            _nowMs.value = start
            _statusMessage.value = "Emergency pass active (${duration.label})."
        }
    }

    fun endEmergencyPassEarly() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            GatekeeperMonitorService.onEmergencyCleared()
            prefsRepo.clearEmergencyPass()
            localRepo.markEmergencyPassEndedEarly(now)
            _statusMessage.value = "Emergency pass ended."
        }
    }

    fun endActiveAppPassEarly() {
        viewModelScope.launch {
            GatekeeperMonitorService.onPassCleared()
            prefsRepo.clearActiveAppPass()
            _statusMessage.value = "App pass ended."
        }
    }

    // --- In-App AI Gatekeeper Check-In & Negotiation ---
    fun selectCheckInApp(packageName: String) {
        if (_selectedCheckInAppPkg.value != packageName) {
            _selectedCheckInAppPkg.value = packageName
            resetCheckIn()
        }
    }

    fun resetCheckIn() {
        waitTimerJob?.cancel()
        _chatState.value = GatekeeperChatUiState()
    }

    fun sendCheckInMessage(app: GuardedAppEntity, message: String) {
        val currentPrefs = preferences.value
        val trimmed = message.trim()
        if (trimmed.isBlank() || _chatState.value.isThinking) return

        val historySnapshot = _chatState.value.messages.mapNotNull { item ->
            when (item) {
                is GatekeeperChatItem.UserMessage -> ChatTurn(isUser = true, text = item.text)
                is GatekeeperChatItem.AiMessage -> ChatTurn(
                    isUser = false,
                    text = item.text,
                    offeredPassMinutes = if (item.decision == GatekeeperDecision.PASS) item.passMinutes else null,
                )
                is GatekeeperChatItem.ErrorNotice -> null
            }
        }

        waitTimerJob?.cancel()
        _chatState.update { state ->
            state.copy(
                messages = state.messages + GatekeeperChatItem.UserMessage(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                ),
                isThinking = true,
                waitRemainingSeconds = 0,
            )
        }

        viewModelScope.launch {
            try {
                val usedMins = usedMinutesForApp(app)
                val shareLimit = currentPrefs.shareAppLimitContext

                val aiResult = aiService.negotiateCheckIn(
                    appName = app.displayName,
                    latestUserMessage = trimmed,
                    history = historySnapshot,
                    gatekeeperName = currentPrefs.gatekeeperName,
                    personality = currentPrefs.personality,
                    strictness = currentPrefs.strictness,
                    usedMinutesToday = if (shareLimit) usedMins else null,
                    dailyLimitMinutes = app.dailyLimitMinutes.takeIf { it > 0 },
                    isFocusBlockActive = currentPrefs.isFocusBlockActive(System.currentTimeMillis()),
                )

                localRepo.recordCheckIn(
                    CheckInRecordEntity(
                        packageName = app.packageName,
                        appName = app.displayName,
                        reason = trimmed,
                        specificNeed = "",
                        decision = aiResult.decision.name,
                        passMinutes = aiResult.passMinutes,
                        waitSeconds = aiResult.waitSeconds,
                        aiMessage = aiResult.message,
                        alternativeSuggestion = aiResult.alternativeSuggestion,
                        gatekeeperName = currentPrefs.gatekeeperName,
                        personality = currentPrefs.personality.name,
                        strictness = currentPrefs.strictness,
                    )
                )

                val aiItem = GatekeeperChatItem.AiMessage(
                    id = UUID.randomUUID().toString(),
                    text = aiResult.message,
                    decision = aiResult.decision,
                    passMinutes = aiResult.passMinutes,
                    waitSeconds = aiResult.waitSeconds,
                    alternativeSuggestion = aiResult.alternativeSuggestion,
                )
                _chatState.update { state ->
                    state.copy(
                        messages = state.messages + aiItem,
                        isThinking = false,
                        waitRemainingSeconds = if (aiResult.decision == GatekeeperDecision.WAIT) aiResult.waitSeconds else 0,
                    )
                }

                if (aiResult.decision == GatekeeperDecision.WAIT && aiResult.waitSeconds > 0) {
                    startWaitCountdown(aiResult.waitSeconds)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gatekeeper AI timed out", e)
                _chatState.update { state ->
                    state.copy(
                        isThinking = false,
                        messages = state.messages + GatekeeperChatItem.ErrorNotice(
                            id = UUID.randomUUID().toString(),
                            message = "${currentPrefs.gatekeeperName} timed out. Try again.",
                            retryMessage = trimmed,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gatekeeper AI failed", e)
                _chatState.update { state ->
                    state.copy(
                        isThinking = false,
                        messages = state.messages + GatekeeperChatItem.ErrorNotice(
                            id = UUID.randomUUID().toString(),
                            message = e.localizedMessage ?: "Couldn't reach Gatekeeper.",
                            retryMessage = trimmed,
                        ),
                    )
                }
            }
        }
    }

    fun retryCheckInMessage(app: GuardedAppEntity, retryText: String) {
        _chatState.update { state ->
            state.copy(
                messages = state.messages.filterNot {
                    it is GatekeeperChatItem.ErrorNotice && it.retryMessage == retryText
                }
            )
        }
        sendCheckInMessage(app, retryText)
    }

    fun claimPassTicket(app: GuardedAppEntity, minutes: Int) {
        viewModelScope.launch {
            val expires = System.currentTimeMillis() + minutes * 60_000L
            GatekeeperMonitorService.onPassGranted(app.packageName, expires)
            prefsRepo.activateAppPass(app.packageName, app.displayName, minutes, expires)
            _chatState.update { state ->
                val latestPassId = state.messages.lastOrNull {
                    it is GatekeeperChatItem.AiMessage && it.decision == GatekeeperDecision.PASS && it.passMinutes > 0
                }?.id
                state.copy(
                    passClaimed = true,
                    messages = state.messages.map { item ->
                        if (item is GatekeeperChatItem.AiMessage && item.id == latestPassId) {
                            item.copy(isClaimed = true, claimedExpiresAtMs = expires)
                        } else {
                            item
                        }
                    },
                )
            }
        }
    }

    private fun startWaitCountdown(seconds: Int) {
        waitTimerJob?.cancel()
        waitTimerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _chatState.update { state -> state.copy(waitRemainingSeconds = remaining) }
            }
        }
    }

    fun grantShortMindfulPassAfterWait(app: GuardedAppEntity, minutes: Int = 5) {
        viewModelScope.launch {
            val expires = System.currentTimeMillis() + minutes * 60_000L
            GatekeeperMonitorService.onPassGranted(app.packageName, expires)
            prefsRepo.activateAppPass(app.packageName, app.displayName, minutes, expires)
            localRepo.recordCheckIn(
                CheckInRecordEntity(
                    packageName = app.packageName,
                    appName = app.displayName,
                    reason = "Post-pause pass",
                    specificNeed = "",
                    decision = GatekeeperDecision.PASS.name,
                    passMinutes = minutes,
                    waitSeconds = 0,
                    aiMessage = "Pause finished. Granted $minutes minutes.",
                    alternativeSuggestion = "",
                    gatekeeperName = preferences.value.gatekeeperName,
                    personality = preferences.value.personality.name,
                    strictness = preferences.value.strictness,
                )
            )
            _chatState.update { it.copy(passClaimed = true) }
            _statusMessage.value = "${minutes}m pass active for ${app.displayName}."
        }
    }

    // --- Focus Timer (0..24h with second precision) ---
    fun setFocusSkyMode(mode: FocusSkyMode) {
        viewModelScope.launch { prefsRepo.setFocusSkyMode(mode) }
    }

    fun setFocusDurationSeconds(seconds: Long) {
        val safe = seconds.coerceIn(0L, MAX_FOCUS_SECONDS)
        _focusState.update {
            it.copy(
                selectedDurationSeconds = safe,
                totalSeconds = safe,
                remainingSeconds = safe,
            )
        }
    }

    fun selectFocusDuration(minutes: Int) {
        setFocusDurationSeconds((minutes.coerceIn(0, 24 * 60)) * 60L)
    }

    fun togglePomodoroMode(enabled: Boolean) {
        _focusState.update { it.copy(isPomodoro = enabled) }
    }

    fun updateFocusLabel(label: String) {
        _focusState.update { it.copy(label = label.take(60)) }
    }

    fun startFocusSession(durationOverrideMinutes: Int? = null, labelOverride: String? = null) {
        val chosenSeconds = (durationOverrideMinutes?.let { it * 60L } ?: _focusState.value.selectedDurationSeconds)
            .coerceIn(0L, MAX_FOCUS_SECONDS)
        if (chosenSeconds <= 0L) return

        focusTimerJob?.cancel()
        val chosenLabel = labelOverride ?: _focusState.value.label
        val endsAt = System.currentTimeMillis() + chosenSeconds * 1000L

        viewModelScope.launch { prefsRepo.setFocusBlockState(true, endsAt) }

        _focusState.update {
            it.copy(
                phase = FocusPhase.RUNNING,
                selectedDurationSeconds = chosenSeconds,
                label = chosenLabel,
                totalSeconds = chosenSeconds,
                remainingSeconds = chosenSeconds,
            )
        }
        runFocusCountdown()
    }

    fun pauseFocusSession() {
        focusTimerJob?.cancel()
        viewModelScope.launch { prefsRepo.setFocusBlockState(false) }
        _focusState.update { it.copy(phase = FocusPhase.PAUSED) }
    }

    fun resumeFocusSession() {
        if (_focusState.value.phase == FocusPhase.PAUSED) {
            val endsAt = System.currentTimeMillis() + _focusState.value.remainingSeconds * 1000L
            viewModelScope.launch { prefsRepo.setFocusBlockState(true, endsAt) }
            _focusState.update { it.copy(phase = FocusPhase.RUNNING) }
            runFocusCountdown()
        }
    }

    fun endFocusSessionEarly() {
        focusTimerJob?.cancel()
        viewModelScope.launch { prefsRepo.setFocusBlockState(false) }
        val current = _focusState.value
        val elapsedMinutes = ((current.totalSeconds - current.remainingSeconds) / 60L).toInt()
        if (elapsedMinutes >= 1 && current.phase != FocusPhase.BREAK_RUNNING) {
            viewModelScope.launch {
                localRepo.recordFocusSession(
                    FocusSessionEntity(
                        label = current.label.ifBlank { "Focus" },
                        durationMinutes = (current.totalSeconds / 60L).toInt().coerceAtLeast(1),
                        completedMinutes = elapsedMinutes,
                        isPomodoro = current.isPomodoro,
                        completed = false,
                    )
                )
            }
        }
        _focusState.value = FocusUiState(
            selectedDurationSeconds = current.selectedDurationSeconds,
            isPomodoro = current.isPomodoro,
            totalSeconds = current.selectedDurationSeconds,
            remainingSeconds = current.selectedDurationSeconds,
        )
    }

    fun startPomodoroBreak() {
        focusTimerJob?.cancel()
        viewModelScope.launch { prefsRepo.setFocusBlockState(false) }
        val breakSeconds = 5 * 60L
        _focusState.update {
            it.copy(
                phase = FocusPhase.BREAK_RUNNING,
                totalSeconds = breakSeconds,
                remainingSeconds = breakSeconds,
            )
        }
        runFocusCountdown()
    }

    fun resetFocusSetup() {
        focusTimerJob?.cancel()
        viewModelScope.launch { prefsRepo.setFocusBlockState(false) }
        val current = _focusState.value
        _focusState.value = FocusUiState(
            selectedDurationSeconds = current.selectedDurationSeconds,
            isPomodoro = current.isPomodoro,
            totalSeconds = current.selectedDurationSeconds,
            remainingSeconds = current.selectedDurationSeconds,
        )
    }

    private fun runFocusCountdown() {
        focusTimerJob?.cancel()
        focusTimerJob = viewModelScope.launch {
            while (_focusState.value.remainingSeconds > 0) {
                delay(1000L)
                _focusState.update { it.copy(remainingSeconds = (it.remainingSeconds - 1).coerceAtLeast(0)) }
            }
            val finished = _focusState.value
            prefsRepo.setFocusBlockState(false)
            if (finished.phase == FocusPhase.RUNNING) {
                val completedMins = ((finished.totalSeconds + 59L) / 60L).toInt().coerceAtLeast(1)
                localRepo.recordFocusSession(
                    FocusSessionEntity(
                        label = finished.label.ifBlank { "Focus" },
                        durationMinutes = completedMins,
                        completedMinutes = completedMins,
                        isPomodoro = finished.isPomodoro,
                        completed = true,
                    )
                )
                _focusState.update {
                    it.copy(
                        phase = FocusPhase.COMPLETED,
                        completedFocusMinutes = completedMins,
                    )
                }
            } else {
                _focusState.value = FocusUiState(
                    selectedDurationSeconds = finished.selectedDurationSeconds,
                    isPomodoro = finished.isPomodoro,
                    totalSeconds = finished.selectedDurationSeconds,
                    remainingSeconds = finished.selectedDurationSeconds,
                )
                _statusMessage.value = "Break finished."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        focusTimerJob?.cancel()
        waitTimerJob?.cancel()
    }
}
