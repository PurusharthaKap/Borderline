package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.ui.components.EmergencyPassSheet
import com.example.ui.components.GatekeeperChatExperience
import com.example.ui.components.GatekeeperChatItem
import com.example.ui.theme.ThresholdTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private const val OVERLAY_TAG = "GatekeeperOverlay"

class GatekeeperOverlayActivity : ComponentActivity() {
    private var targetPackageForLifecycle: String = ""
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)
        enableEdgeToEdge()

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val messages = remember { mutableStateListOf<GatekeeperChatItem>() }
    var isThinking by remember { mutableStateOf(false) }
    var waitRemaining by remember { mutableIntStateOf(0) }
    var activeWaitSeconds by remember { mutableIntStateOf(0) }
    var showEmergency by remember { mutableStateOf(false) }

    LaunchedEffect(activeWaitSeconds) {
        if (activeWaitSeconds > 0) {
            waitRemaining = activeWaitSeconds
            while (waitRemaining > 0) {
                delay(1000L)
                waitRemaining -= 1
            }
        }
    }

    val sendMessage: (String) -> Unit = { userText ->
        val trimmed = userText.trim()
        if (trimmed.isNotEmpty() && !isThinking) {
            val historySnapshot = messages.mapNotNull { item ->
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

            messages.add(GatekeeperChatItem.UserMessage(id = UUID.randomUUID().toString(), text = trimmed))
            isThinking = true
            activeWaitSeconds = 0
            waitRemaining = 0

            scope.launch {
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

                    localRepo.recordCheckIn(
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

                    messages.add(
                        GatekeeperChatItem.AiMessage(
                            id = UUID.randomUUID().toString(),
                            text = aiResult.message,
                            decision = aiResult.decision,
                            passMinutes = aiResult.passMinutes,
                            waitSeconds = aiResult.waitSeconds,
                            alternativeSuggestion = aiResult.alternativeSuggestion,
                        )
                    )

                    if (aiResult.decision == GatekeeperDecision.WAIT && aiResult.waitSeconds > 0) {
                        activeWaitSeconds = aiResult.waitSeconds
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e(OVERLAY_TAG, "Overlay AI timeout", e)
                    messages.add(
                        GatekeeperChatItem.ErrorNotice(
                            id = UUID.randomUUID().toString(),
                            message = "Timed out. Check your connection and retry.",
                            retryMessage = trimmed,
                        )
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(OVERLAY_TAG, "Overlay AI error", e)
                    messages.add(
                        GatekeeperChatItem.ErrorNotice(
                            id = UUID.randomUUID().toString(),
                            message = e.localizedMessage ?: "Couldn't reach Gatekeeper.",
                            retryMessage = trimmed,
                        )
                    )
                } finally {
                    isThinking = false
                }
            }
        }
    }

    val claimPass: (Int) -> Unit = { minutes ->
        val expires = System.currentTimeMillis() + minutes * 60_000L
        GatekeeperMonitorService.onPassGranted(packageName, expires)
        val latestPassIdx = messages.indexOfLast {
            it is GatekeeperChatItem.AiMessage && it.decision == GatekeeperDecision.PASS && it.passMinutes > 0
        }
        if (latestPassIdx >= 0) {
            val current = messages[latestPassIdx] as GatekeeperChatItem.AiMessage
            messages[latestPassIdx] = current.copy(isClaimed = true, claimedExpiresAtMs = expires)
        }
        persistScope.launch {
            prefsRepo.activateAppPass(packageName, appName, minutes, expires)
        }
    }

    GatekeeperChatExperience(
        appName = appName,
        gatekeeperName = prefs.gatekeeperName,
        reasonLabel = reasonLabel,
        messages = messages.toList(),
        isThinking = isThinking,
        showInitialGate = true,
        waitRemainingSeconds = waitRemaining,
        onSendMessage = sendMessage,
        onRetryMessage = { retryText ->
            messages.removeAll { it is GatekeeperChatItem.ErrorNotice && it.retryMessage == retryText }
            sendMessage(retryText)
        },
        onClaimPass = claimPass,
        onAcceptPostWaitPass = {
            val expires = System.currentTimeMillis() + 5 * 60_000L
            GatekeeperMonitorService.onPassGranted(packageName, expires)
            persistScope.launch {
                prefsRepo.activateAppPass(packageName, appName, 5, expires)
            }
            onAllowEnter()
        },
        onOpenFocus = onOpenFocus,
        onOpenEmergency = { showEmergency = true },
        onClose = onGoHome,
        onOpenWithPass = onAllowEnter,
    )

    if (showEmergency) {
        EmergencyPassSheet(
            onDismiss = { showEmergency = false },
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
