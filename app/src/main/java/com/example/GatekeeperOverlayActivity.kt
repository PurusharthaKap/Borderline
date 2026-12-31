package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.data.ChatTurn
import com.example.data.CheckInRecordEntity
import com.example.data.GatekeeperAiService
import com.example.data.GatekeeperDecision
import com.example.data.GatekeeperPreferences
import com.example.data.PreferencesRepository
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.UsageStatsHelper
import com.example.data.configureAppCheck
import com.example.data.todayDateKey
import com.example.service.GatekeeperMonitorService
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.components.EmergencyPassSheet
import com.example.ui.components.GatekeeperChatExperience
import com.example.ui.components.GatekeeperChatItem
import com.example.ui.components.toChatItem
import com.example.ui.components.toDailyEntity
import com.example.ui.theme.ThresholdTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val OVERLAY_TAG = "GatekeeperOverlay"

data class GatekeeperOverlayUiState(
    val messages: List<GatekeeperChatItem> = emptyList(),
    val isThinking: Boolean = false,
    val waitRemaining: Int = 0,
    val activeWaitSeconds: Int = 0,
    val showEmergency: Boolean = false,
)

class GatekeeperOverlayViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GatekeeperOverlayUiState())
    val uiState: StateFlow<GatekeeperOverlayUiState> = _uiState.asStateFlow()

    private var waitJob: Job? = null
    private var loadedPackageDateKey: String? = null

    fun setShowEmergency(show: Boolean) {
        _uiState.update { it.copy(showEmergency = show) }
    }

    fun loadTodayHistory(packageName: String, localRepo: ThresholdLocalRepository) {
        if (packageName.isBlank()) return
        val key = "$packageName|${todayDateKey()}"
        if (loadedPackageDateKey == key) return
        loadedPackageDateKey = key
        viewModelScope.launch {
            val saved = localRepo.getDailyChatMessages(packageName, todayDateKey())
            if (saved.isNotEmpty()) {
                _uiState.update { state ->
                    if (state.messages.isEmpty()) {
                        state.copy(messages = saved.map { it.toChatItem() })
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun sendMessage(
        context: android.content.Context,
        packageName: String,
        appName: String,
        isFocusBlock: Boolean,
        usedMinutesExtra: Int,
        limitMinutesExtra: Int,
        prefs: GatekeeperPreferences,
        localRepo: ThresholdLocalRepository,
        aiService: GatekeeperAiService,
        userText: String,
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _uiState.value.isThinking) return

        val historySnapshot = _uiState.value.messages.mapNotNull { item ->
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

        val dateKey = todayDateKey()
        val userItem = GatekeeperChatItem.UserMessage(
            id = UUID.randomUUID().toString(),
            text = trimmed,
        )
        val userTimestamp = System.currentTimeMillis()

        waitJob?.cancel()
        _uiState.update { state ->
            state.copy(
                messages = state.messages + userItem,
                isThinking = true,
                activeWaitSeconds = 0,
                waitRemaining = 0,
            )
        }

        viewModelScope.launch {
            localRepo.saveChatMessage(userItem.toDailyEntity(packageName, dateKey, userTimestamp))
            try {
                val appRecord = localRepo.findApp(packageName)
                val usedMins: Int? = if (prefs.shareAppLimitContext && appRecord != null) {
                    val deviceMins = if (usedMinutesExtra >= 0) {
                        usedMinutesExtra
                    } else {
                        UsageStatsHelper.queryTodayUsageMinutes(context)[packageName] ?: 0
                    }
                    val passMins = if (appRecord.passDateKey == todayDateKey()) appRecord.passMinutesToday else 0
                    maxOf(deviceMins, passMins)
                } else {
                    null
                }

                val effectiveLimitMins = when {
                    limitMinutesExtra > 0 -> limitMinutesExtra
                    appRecord != null && appRecord.dailyLimitMinutes > 0 -> appRecord.dailyLimitMinutes
                    else -> null
                }
                val aiResult = aiService.negotiateCheckIn(
                    appName = appName,
                    latestUserMessage = trimmed,
                    history = historySnapshot,
                    gatekeeperName = prefs.gatekeeperName,
                    personality = prefs.personality,
                    strictness = prefs.strictness,
                    usedMinutesToday = usedMins,
                    dailyLimitMinutes = effectiveLimitMins,
                    isFocusBlockActive = isFocusBlock,
                )

                // B4: Record check-in offer only; passMinutesToday increments only when claimed.
                localRepo.recordCheckInOffer(
                    CheckInRecordEntity(
                        packageName = packageName,
                        appName = appName,
                        reason = trimmed,
                        specificNeed = "",
                        decision = aiResult.decision.name,
                        passMinutes = aiResult.passMinutes,
                        waitSeconds = aiResult.waitSeconds,
                        aiMessage = aiResult.message,
                        alternativeSuggestion = aiResult.alternativeSuggestion,
                        gatekeeperName = prefs.gatekeeperName,
                        personality = prefs.personality.name,
                        strictness = prefs.strictness,
                    )
                )

                val aiMessage = GatekeeperChatItem.AiMessage(
                    id = UUID.randomUUID().toString(),
                    text = aiResult.message,
                    decision = aiResult.decision,
                    passMinutes = aiResult.passMinutes,
                    waitSeconds = aiResult.waitSeconds,
                    alternativeSuggestion = aiResult.alternativeSuggestion,
                )
                localRepo.saveChatMessage(aiMessage.toDailyEntity(packageName, dateKey, System.currentTimeMillis()))
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + aiMessage,
                        isThinking = false,
                        activeWaitSeconds = if (aiResult.decision == GatekeeperDecision.WAIT) aiResult.waitSeconds else 0,
                        waitRemaining = if (aiResult.decision == GatekeeperDecision.WAIT) aiResult.waitSeconds else 0,
                    )
                }

                if (aiResult.decision == GatekeeperDecision.WAIT && aiResult.waitSeconds > 0) {
                    startWaitCountdown(aiResult.waitSeconds)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(OVERLAY_TAG, "Overlay AI timeout", e)
                _uiState.update { state ->
                    state.copy(
                        isThinking = false,
                        messages = state.messages + GatekeeperChatItem.ErrorNotice(
                            id = UUID.randomUUID().toString(),
                            message = "Timed out. Check your connection and retry.",
                            retryMessage = trimmed,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(OVERLAY_TAG, "Overlay AI error", e)
                _uiState.update { state ->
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

    fun removeErrorAndRetry(
        retryText: String,
        context: android.content.Context,
        packageName: String,
        appName: String,
        isFocusBlock: Boolean,
        usedMinutesExtra: Int,
        limitMinutesExtra: Int,
        prefs: GatekeeperPreferences,
        localRepo: ThresholdLocalRepository,
        aiService: GatekeeperAiService,
    ) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot {
                    it is GatekeeperChatItem.ErrorNotice && it.retryMessage == retryText
                }
            )
        }
        sendMessage(
            context = context,
            packageName = packageName,
            appName = appName,
            isFocusBlock = isFocusBlock,
            usedMinutesExtra = usedMinutesExtra,
            limitMinutesExtra = limitMinutesExtra,
            prefs = prefs,
            localRepo = localRepo,
            aiService = aiService,
            userText = retryText,
        )
    }

    fun markLatestPassClaimed(expiresAtMs: Long): String? {
        val latestPassId = _uiState.value.messages.lastOrNull {
            it is GatekeeperChatItem.AiMessage && it.decision == GatekeeperDecision.PASS && it.passMinutes > 0
        }?.id ?: return null
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { item ->
                    if (item is GatekeeperChatItem.AiMessage && item.id == latestPassId) {
                        item.copy(isClaimed = true, claimedExpiresAtMs = expiresAtMs)
                    } else {
                        item
                    }
                }
            )
        }
        return latestPassId
    }

    private fun startWaitCountdown(seconds: Int) {
        waitJob?.cancel()
        waitJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _uiState.update { it.copy(waitRemaining = remaining) }
            }
        }
    }
}

class GatekeeperOverlayActivity : ComponentActivity() {
    private val overlayViewModel: GatekeeperOverlayViewModel by viewModels()
    private var targetPackageForLifecycle: String = ""
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        targetPackageForLifecycle = targetPackage
        val targetAppName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { "this app" }
        val isFocusBlock = intent.getBooleanExtra(EXTRA_IS_FOCUS_BLOCK, false)
        val reasonLabel = intent.getStringExtra(EXTRA_REASON_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: if (isFocusBlock) "Focus session active" else "Permission required"
        val usedMinutesExtra = intent.getIntExtra(EXTRA_USED_MINUTES, -1)
        val limitMinutesExtra = intent.getIntExtra(EXTRA_LIMIT_MINUTES, -1)

        val localRepo = ThresholdLocalRepository(ThresholdDatabase.getInstance(applicationContext))
        val prefsRepo = PreferencesRepository(applicationContext)
        val aiService = GatekeeperAiService()

        setContent {
            ThresholdTheme {
                OverlayScreen(
                    viewModel = overlayViewModel,
                    packageName = targetPackage,
                    appName = targetAppName,
                    isFocusBlock = isFocusBlock,
                    reasonLabel = reasonLabel,
                    usedMinutesExtra = usedMinutesExtra,
                    limitMinutesExtra = limitMinutesExtra,
                    localRepo = localRepo,
                    prefsRepo = prefsRepo,
                    aiService = aiService,
                    persistScope = persistScope,
                    onAllowEnter = {
                        GatekeeperMonitorService.clearOverlayVisible(targetPackage)
                        finish()
                    },
                    onGoHome = {
                        GatekeeperMonitorService.onUserDismissedOverlay(targetPackage)
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                        finish()
                    },
                    onOpenFocus = {
                        GatekeeperMonitorService.onUserDismissedOverlay(targetPackage)
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                        finish()
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (targetPackageForLifecycle.isNotBlank()) {
            GatekeeperMonitorService.setOverlayVisible(targetPackageForLifecycle)
        }
    }

    override fun onStop() {
        if (targetPackageForLifecycle.isNotBlank()) {
            GatekeeperMonitorService.clearOverlayVisible(targetPackageForLifecycle)
        }
        super.onStop()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_IS_FOCUS_BLOCK = "extra_is_focus_block"
        const val EXTRA_REASON_LABEL = "extra_reason_label"
        const val EXTRA_USED_MINUTES = "extra_used_minutes"
        const val EXTRA_LIMIT_MINUTES = "extra_limit_minutes"
    }
}

@Composable
private fun OverlayScreen(
    viewModel: GatekeeperOverlayViewModel,
    packageName: String,
    appName: String,
    isFocusBlock: Boolean,
    reasonLabel: String,
    usedMinutesExtra: Int,
    limitMinutesExtra: Int,
    localRepo: ThresholdLocalRepository,
    prefsRepo: PreferencesRepository,
    aiService: GatekeeperAiService,
    persistScope: CoroutineScope,
    onAllowEnter: () -> Unit,
    onGoHome: () -> Unit,
    onOpenFocus: () -> Unit,
) {
    BackHandler { onGoHome() }

    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = GatekeeperPreferences())
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(packageName) {
        viewModel.loadTodayHistory(packageName, localRepo)
    }

    val claimPass: (Int) -> Unit = { minutes ->
        val expires = System.currentTimeMillis() + minutes * 60_000L
        GatekeeperMonitorService.onPassGranted(packageName, expires)
        val claimedId = viewModel.markLatestPassClaimed(expires)
        persistScope.launch {
            prefsRepo.activateAppPass(packageName, appName, minutes, expires)
            localRepo.claimPassMinutes(packageName, minutes)
            if (claimedId != null) {
                localRepo.markChatMessageClaimed(claimedId, expires)
            }
        }
    }

    GatekeeperChatExperience(
        appName = appName,
        gatekeeperName = prefs.gatekeeperName,
        reasonLabel = reasonLabel,
        messages = uiState.messages,
        isThinking = uiState.isThinking,
        showInitialGate = true,
        waitRemainingSeconds = uiState.waitRemaining,
        onSendMessage = { text ->
            viewModel.sendMessage(
                context = context,
                packageName = packageName,
                appName = appName,
                isFocusBlock = isFocusBlock,
                usedMinutesExtra = usedMinutesExtra,
                limitMinutesExtra = limitMinutesExtra,
                prefs = prefs,
                localRepo = localRepo,
                aiService = aiService,
                userText = text,
            )
        },
        onRetryMessage = { retryText ->
            viewModel.removeErrorAndRetry(
                retryText = retryText,
                context = context,
                packageName = packageName,
                appName = appName,
                isFocusBlock = isFocusBlock,
                usedMinutesExtra = usedMinutesExtra,
                limitMinutesExtra = limitMinutesExtra,
                prefs = prefs,
                localRepo = localRepo,
                aiService = aiService,
            )
        },
        onClaimPass = claimPass,
        onAcceptPostWaitPass = {
            val expires = System.currentTimeMillis() + 5 * 60_000L
            GatekeeperMonitorService.onPassGranted(packageName, expires)
            persistScope.launch {
                prefsRepo.activateAppPass(packageName, appName, 5, expires)
                localRepo.recordCheckInOffer(
                    CheckInRecordEntity(
                        packageName = packageName,
                        appName = appName,
                        reason = "Post-pause pass",
                        specificNeed = "",
                        decision = GatekeeperDecision.PASS.name,
                        passMinutes = 5,
                        waitSeconds = 0,
                        aiMessage = "Pause finished. Granted 5 minutes.",
                        alternativeSuggestion = "",
                        gatekeeperName = prefs.gatekeeperName,
                        personality = prefs.personality.name,
                        strictness = prefs.strictness,
                    )
                )
                localRepo.claimPassMinutes(packageName, 5)
                val postWaitMsg = GatekeeperChatItem.AiMessage(
                    id = UUID.randomUUID().toString(),
                    text = "Pause finished. Granted 5 minutes.",
                    decision = GatekeeperDecision.PASS,
                    passMinutes = 5,
                    isClaimed = true,
                    claimedExpiresAtMs = expires,
                )
                localRepo.saveChatMessage(postWaitMsg.toDailyEntity(packageName, todayDateKey(), System.currentTimeMillis()))
            }
            onAllowEnter()
        },
        onOpenFocus = onOpenFocus,
        onOpenEmergency = { viewModel.setShowEmergency(true) },
        onClose = onGoHome,
        onOpenWithPass = onAllowEnter,
    )

    if (uiState.showEmergency) {
        EmergencyPassSheet(
            onDismiss = { viewModel.setShowEmergency(false) },
            onSelectDuration = { duration ->
                val start = System.currentTimeMillis()
                val expires = start + duration.minutes * 60_000L
                GatekeeperMonitorService.onEmergencyGranted(expires)
                persistScope.launch {
                    prefsRepo.activateEmergencyPass(duration, expires)
                    localRepo.recordEmergencyPass(duration, start, expires)
                }
                onAllowEnter()
            },
        )
    }
}
