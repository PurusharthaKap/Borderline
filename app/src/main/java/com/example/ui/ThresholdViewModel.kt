package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppLimitGroupEntity
import com.example.data.ChatTurn
import com.example.data.CheckInRecordEntity
import com.example.data.DEFAULT_POMODORO_LONG_BREAK_SECONDS
import com.example.data.DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK
import com.example.data.DEFAULT_POMODORO_SHORT_BREAK_SECONDS
import com.example.data.DEFAULT_POMODORO_WORK_SECONDS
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
import com.example.data.TimerStateSnapshot
import com.example.data.UsageStatsHelper
import com.example.data.todayDateKey
import com.example.service.FocusTimerController
import com.example.service.GatekeeperMonitorService
import com.example.ui.components.GatekeeperChatItem
import com.example.ui.components.toChatItem
import com.example.ui.components.toDailyEntity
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

typealias FocusPhase = com.example.data.FocusPhase

const val MAX_FOCUS_SECONDS = com.example.data.MAX_FOCUS_SECONDS

data class FocusUiState(
    val phase: FocusPhase = FocusPhase.SETUP,
    val selectedDurationSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val isPomodoro: Boolean = true,
    val label: String = "",
    val totalSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val remainingSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val completedFocusMinutes: Int = 0,
    val startedAtMs: Long = 0L,
    val endsAtMs: Long = 0L,
    val pausedFromBreak: Boolean = false,
    val pomodoroWorkSeconds: Long = DEFAULT_POMODORO_WORK_SECONDS,
    val pomodoroShortBreakSeconds: Long = DEFAULT_POMODORO_SHORT_BREAK_SECONDS,
    val pomodoroLongBreakSeconds: Long = DEFAULT_POMODORO_LONG_BREAK_SECONDS,
    val pomodoroRoundsBeforeLongBreak: Int = DEFAULT_POMODORO_ROUNDS_BEFORE_LONG_BREAK,
    val pomodoroRound: Int = 1,
    val isLongBreak: Boolean = false,
    val autoAdvancePomodoro: Boolean = true,
    val completedBreak: Boolean = false,
    val pendingLongBreak: Boolean = false,
    val pendingNextRound: Boolean = false,
    val phaseLabel: String = "Pomodoro",
) {
    val selectedDurationMinutes: Int
        get() = (selectedDurationSeconds / 60L).toInt()
}

private fun TimerStateSnapshot.toFocusUiState(nowMs: Long): FocusUiState = FocusUiState(
    phase = phase,
    selectedDurationSeconds = selectedDurationSeconds,
    isPomodoro = isPomodoro,
    label = label,
    totalSeconds = totalSeconds,
    remainingSeconds = remainingSeconds(nowMs),
    completedFocusMinutes = completedFocusMinutes,
    startedAtMs = startedAtMs,
    endsAtMs = endsAtMs,
    pausedFromBreak = pausedFromBreak,
    pomodoroWorkSeconds = pomodoroWorkSeconds,
    pomodoroShortBreakSeconds = pomodoroShortBreakSeconds,
    pomodoroLongBreakSeconds = pomodoroLongBreakSeconds,
    pomodoroRoundsBeforeLongBreak = pomodoroRoundsBeforeLongBreak,
    pomodoroRound = pomodoroRound,
    isLongBreak = isLongBreak,
    autoAdvancePomodoro = autoAdvancePomodoro,
    completedBreak = completedBreak,
    pendingLongBreak = pendingLongBreak,
    pendingNextRound = pendingNextRound,
    phaseLabel = phaseDisplayTitle(),
)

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

    private var latestTimerSnapshot: TimerStateSnapshot = TimerStateSnapshot()
    private var waitTimerJob: Job? = null

    init {
        refreshSystemState()
        loadInstalledApps()
        observePersistedTimer()
        reconcileTimerState()
        startClockTicker()
    }

    private fun observePersistedTimer() {
        viewModelScope.launch {
            prefsRepo.timerStateFlow.collect { snapshot ->
                val now = System.currentTimeMillis()
                latestTimerSnapshot = snapshot
                _focusState.value = snapshot.toFocusUiState(now)
            }
        }
    }

    fun reconcileTimerState() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val reconciled = FocusTimerController.reconcile(ctx, now, postNotification = true)
            latestTimerSnapshot = reconciled
            _focusState.value = reconciled.toFocusUiState(now)
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = System.currentTimeMillis()
                _nowMs.value = now
                val snap = latestTimerSnapshot
                if (snap.phase == FocusPhase.RUNNING || snap.phase == FocusPhase.BREAK_RUNNING) {
                    if (snap.endsAtMs > 0L && now >= snap.endsAtMs) {
                        reconcileTimerState()
                    } else {
                        _focusState.update { it.copy(remainingSeconds = snap.remainingSeconds(now)) }
                    }
                }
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
            if (enabled) {
                val startResult = GatekeeperMonitorService.start(ctx)
                if (startResult.isSuccess) {
                    prefsRepo.setProtectionEnabled(true)
                    _statusMessage.value = "Gatekeeper protection active."
                } else {
                    val error = startResult.exceptionOrNull()
                    Log.e(TAG, "Failed to start monitor service", error)
                    prefsRepo.setProtectionEnabled(false)
                    _statusMessage.value = error?.localizedMessage ?: "Couldn't start guard service."
                }
            } else {
                prefsRepo.setProtectionEnabled(false)
                GatekeeperMonitorService.stop(ctx)
                _statusMessage.value = "Gatekeeper protection paused."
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
            _chatState.value = GatekeeperChatUiState()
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
        _selectedCheckInAppPkg.value = packageName
        waitTimerJob?.cancel()
        loadTodayChatForApp(packageName)
    }

    fun loadTodayChatForApp(packageName: String) {
        val dateKey = todayDateKey()
        _chatState.value = GatekeeperChatUiState()
        viewModelScope.launch {
            val saved = localRepo.getDailyChatMessages(packageName, dateKey)
            if (_selectedCheckInAppPkg.value == packageName) {
                val restoredItems = saved.map { it.toChatItem() }
                val hasClaimedPass = restoredItems.any {
                    it is GatekeeperChatItem.AiMessage && it.isClaimed && it.claimedExpiresAtMs > System.currentTimeMillis()
                }
                _chatState.value = GatekeeperChatUiState(
                    messages = restoredItems,
                    passClaimed = hasClaimedPass,
                )
            }
        }
    }

    fun stopCheckInTimer() {
        waitTimerJob?.cancel()
        _chatState.update { it.copy(waitRemainingSeconds = 0, isThinking = false) }
    }

    fun resetCheckIn() {
        waitTimerJob?.cancel()
        _chatState.value = GatekeeperChatUiState()
    }

    fun clearTodayChat(packageName: String) {
        waitTimerJob?.cancel()
        _chatState.value = GatekeeperChatUiState()
        viewModelScope.launch {
            localRepo.clearDailyChatForApp(packageName, todayDateKey())
        }
    }

    fun sendCheckInMessage(app: GuardedAppEntity, message: String) {
        val currentPrefs = preferences.value
        val trimmed = message.trim()
        if (trimmed.isBlank() || _chatState.value.isThinking) return

        val dateKey = todayDateKey()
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

        val userItem = GatekeeperChatItem.UserMessage(
            id = UUID.randomUUID().toString(),
            text = trimmed,
        )
        val userTimestamp = System.currentTimeMillis()

        waitTimerJob?.cancel()
        _chatState.update { state ->
            state.copy(
                messages = state.messages + userItem,
                isThinking = true,
                waitRemainingSeconds = 0,
            )
        }

        viewModelScope.launch {
            localRepo.saveChatMessage(userItem.toDailyEntity(app.packageName, dateKey, userTimestamp))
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

                localRepo.recordCheckInOffer(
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
                localRepo.saveChatMessage(aiItem.toDailyEntity(app.packageName, dateKey, System.currentTimeMillis()))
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
            localRepo.claimPassMinutes(app.packageName, minutes)
            val latestPassId = _chatState.value.messages.lastOrNull {
                it is GatekeeperChatItem.AiMessage && it.decision == GatekeeperDecision.PASS && it.passMinutes > 0
            }?.id
            if (latestPassId != null) {
                localRepo.markChatMessageClaimed(latestPassId, expires)
            }
            _chatState.update { state ->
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
            localRepo.recordCheckInOffer(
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
            localRepo.claimPassMinutes(app.packageName, minutes)
            val aiMsg = GatekeeperChatItem.AiMessage(
                id = UUID.randomUUID().toString(),
                text = "Pause finished. Granted $minutes minutes.",
                decision = GatekeeperDecision.PASS,
                passMinutes = minutes,
                isClaimed = true,
                claimedExpiresAtMs = expires,
            )
            localRepo.saveChatMessage(aiMsg.toDailyEntity(app.packageName, todayDateKey(), System.currentTimeMillis()))
            _chatState.update { it.copy(messages = it.messages + aiMsg, passClaimed = true) }
            _statusMessage.value = "${minutes}m pass active for ${app.displayName}."
        }
    }

    // --- Focus & Pomodoro Timer (persistent, deadline-based, 0..24h) ---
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
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            FocusTimerController.setSelectedDurationSeconds(ctx, safe)
        }
    }

    fun selectFocusDuration(minutes: Int) {
        setFocusDurationSeconds((minutes.coerceIn(0, 24 * 60)) * 60L)
    }

    fun togglePomodoroMode(enabled: Boolean) {
        val ctx = getApplication<Application>()
        _focusState.update { it.copy(isPomodoro = enabled) }
        viewModelScope.launch {
            FocusTimerController.togglePomodoroMode(ctx, enabled)
        }
    }

    fun updateFocusLabel(label: String) {
        val clean = label.take(60)
        val ctx = getApplication<Application>()
        _focusState.update { it.copy(label = clean) }
        viewModelScope.launch {
            FocusTimerController.updateLabel(ctx, clean)
        }
    }

    fun updatePomodoroConfig(
        workSeconds: Long,
        shortBreakSeconds: Long,
        longBreakSeconds: Long,
        roundsBeforeLongBreak: Int,
        autoAdvance: Boolean,
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val updated = FocusTimerController.updatePomodoroConfig(
                context = ctx,
                workSeconds = workSeconds,
                shortBreakSeconds = shortBreakSeconds,
                longBreakSeconds = longBreakSeconds,
                roundsBeforeLongBreak = roundsBeforeLongBreak,
                autoAdvance = autoAdvance,
            )
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(System.currentTimeMillis())
        }
    }

    fun startFocusSession(durationOverrideMinutes: Int? = null, labelOverride: String? = null) {
        val chosenSeconds = (durationOverrideMinutes?.let { it * 60L } ?: _focusState.value.selectedDurationSeconds)
            .coerceIn(0L, MAX_FOCUS_SECONDS)
        if (chosenSeconds <= 0L) return

        val ctx = getApplication<Application>()
        val chosenLabel = labelOverride ?: _focusState.value.label
        val now = System.currentTimeMillis()

        // Persist atomically via Mutex-serialized controller, then update UI state
        viewModelScope.launch {
            val updated = FocusTimerController.startFocus(
                context = ctx,
                durationSecondsOverride = chosenSeconds,
                labelOverride = chosenLabel,
                nowMs = now,
            )
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun pauseFocusSession() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.pause(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun resumeFocusSession() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.resume(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun endFocusSessionEarly() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.endEarly(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun skipBreak() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.skipBreak(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun startPomodoroBreak() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.startBreak(ctx, nowMs = now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun startNextPomodoroRound() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.startNextRound(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun dismissCompletedFocus() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.dismissCompleted(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    fun resetFocusSetup() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = FocusTimerController.resetSetup(ctx, now)
            latestTimerSnapshot = updated
            _focusState.value = updated.toFocusUiState(now)
        }
    }

    override fun onCleared() {
        super.onCleared()
        waitTimerJob?.cancel()
    }
}
