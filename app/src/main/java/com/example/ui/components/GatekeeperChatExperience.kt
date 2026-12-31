package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyChatMessageEntity
import com.example.data.GatekeeperDecision
import com.example.data.GuardedAppEntity
import com.example.data.formatClock
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgBottom
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperBgTop
import com.example.ui.theme.GatekeeperCloseBg
import com.example.ui.theme.GatekeeperHeaderPill
import com.example.ui.theme.GatekeeperHoldAccent
import com.example.ui.theme.GatekeeperHoldCardBg
import com.example.ui.theme.GatekeeperHoldGlowTop
import com.example.ui.theme.GatekeeperInputBg
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.GatekeeperSendIdleBg
import com.example.ui.theme.GatekeeperTicketInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

sealed interface GatekeeperChatItem {
    val id: String

    data class UserMessage(
        override val id: String,
        val text: String,
    ) : GatekeeperChatItem

    data class AiMessage(
        override val id: String,
        val text: String,
        val decision: GatekeeperDecision? = null,
        val passMinutes: Int = 0,
        val waitSeconds: Int = 0,
        val alternativeSuggestion: String = "",
        val isClaimed: Boolean = false,
        val claimedExpiresAtMs: Long = 0L,
    ) : GatekeeperChatItem

    data class ErrorNotice(
        override val id: String,
        val message: String,
        val retryMessage: String,
    ) : GatekeeperChatItem
}

fun DailyChatMessageEntity.toChatItem(): GatekeeperChatItem = if (isUser) {
    GatekeeperChatItem.UserMessage(
        id = id,
        text = text,
    )
} else {
    GatekeeperChatItem.AiMessage(
        id = id,
        text = text,
        decision = decision.takeIf { it.isNotBlank() }?.let { GatekeeperDecision.fromName(it) },
        passMinutes = passMinutes,
        waitSeconds = waitSeconds,
        alternativeSuggestion = alternativeSuggestion,
        isClaimed = isClaimed,
        claimedExpiresAtMs = claimedExpiresAtMs,
    )
}

fun GatekeeperChatItem.UserMessage.toDailyEntity(
    packageName: String,
    dateKey: String,
    timestampMs: Long = System.currentTimeMillis(),
): DailyChatMessageEntity = DailyChatMessageEntity(
    id = id,
    packageName = packageName,
    dateKey = dateKey,
    isUser = true,
    text = text,
    timestampMs = timestampMs,
)

fun GatekeeperChatItem.AiMessage.toDailyEntity(
    packageName: String,
    dateKey: String,
    timestampMs: Long = System.currentTimeMillis(),
): DailyChatMessageEntity = DailyChatMessageEntity(
    id = id,
    packageName = packageName,
    dateKey = dateKey,
    isUser = false,
    text = text,
    decision = decision?.name.orEmpty(),
    passMinutes = passMinutes,
    waitSeconds = waitSeconds,
    alternativeSuggestion = alternativeSuggestion,
    isClaimed = isClaimed,
    claimedExpiresAtMs = claimedExpiresAtMs,
    timestampMs = timestampMs,
)

/**
 * Shared serene Gatekeeper experience used by both the real system Overlay popup
 * (`GatekeeperOverlayActivity`) and the in-app Check-In screen (`CheckInScreen`).
 */
@Composable
fun GatekeeperChatExperience(
    appName: String,
    gatekeeperName: String,
    reasonLabel: String,
    messages: List<GatekeeperChatItem>,
    isThinking: Boolean,
    showInitialGate: Boolean,
    waitRemainingSeconds: Int,
    onSendMessage: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onClaimPass: (Int) -> Unit,
    onAcceptPostWaitPass: () -> Unit,
    onOpenFocus: (() -> Unit)?,
    onOpenEmergency: () -> Unit,
    onClose: () -> Unit,
    onOpenWithPass: (() -> Unit)? = null,
    availableApps: List<GuardedAppEntity> = emptyList(),
    selectedAppPackage: String? = null,
    onSelectApp: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showingGate by androidx.compose.runtime.saveable.rememberSaveable(showInitialGate) { mutableStateOf(showInitialGate) }

    AnimatedContent(
        targetState = showingGate,
        transitionSpec = {
            (fadeIn(tween(340)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 16 },
            )) togetherWith fadeOut(tween(220))
        },
        label = "gate_to_chat",
        modifier = modifier.fillMaxSize(),
    ) { inGate ->
        if (inGate) {
            ThresholdReachedGate(
                appName = appName,
                reasonLabel = reasonLabel,
                gatekeeperName = gatekeeperName,
                onCheckIn = { showingGate = false },
                onNotNow = onClose,
            )
        } else {
            GatekeeperConversationSurface(
                appName = appName,
                gatekeeperName = gatekeeperName,
                reasonLabel = reasonLabel,
                messages = messages,
                isThinking = isThinking,
                waitRemainingSeconds = waitRemainingSeconds,
                onSendMessage = onSendMessage,
                onRetryMessage = onRetryMessage,
                onClaimPass = onClaimPass,
                onAcceptPostWaitPass = onAcceptPostWaitPass,
                onOpenFocus = onOpenFocus,
                onOpenEmergency = onOpenEmergency,
                onClose = onClose,
                onOpenWithPass = onOpenWithPass,
                availableApps = availableApps,
                selectedAppPackage = selectedAppPackage,
                onSelectApp = onSelectApp,
            )
        }
    }
}

@Composable
private fun GatekeeperConversationSurface(
    appName: String,
    gatekeeperName: String,
    reasonLabel: String,
    messages: List<GatekeeperChatItem>,
    isThinking: Boolean,
    waitRemainingSeconds: Int,
    onSendMessage: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onClaimPass: (Int) -> Unit,
    onAcceptPostWaitPass: () -> Unit,
    onOpenFocus: (() -> Unit)?,
    onOpenEmergency: () -> Unit,
    onClose: () -> Unit,
    onOpenWithPass: (() -> Unit)?,
    availableApps: List<GuardedAppEntity>,
    selectedAppPackage: String?,
    onSelectApp: ((String) -> Unit)?,
) {
    val haptic = LocalHapticFeedback.current
    var draft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Identify the latest PASS ticket so older negotiated tickets gently dim.
    // Read directly (not remember(messages)) so in-place SnapshotStateList mutations always re-evaluate.
    val latestPassMessageId = messages.lastOrNull {
        it is GatekeeperChatItem.AiMessage && it.decision == GatekeeperDecision.PASS && it.passMinutes > 0
    }?.id
    val latestWaitMessageId = messages.lastOrNull {
        it is GatekeeperChatItem.AiMessage && it.decision == GatekeeperDecision.WAIT && it.waitSeconds > 0
    }?.id
    val latestAiDecision = (messages.lastOrNull { it is GatekeeperChatItem.AiMessage } as? GatekeeperChatItem.AiMessage)?.decision
    val isHoldAmbience = latestAiDecision == GatekeeperDecision.HOLD

    val topGlowColor by animateColorAsState(
        targetValue = if (isHoldAmbience) GatekeeperHoldGlowTop else GatekeeperBgTop,
        animationSpec = tween(durationMillis = 520),
        label = "hold_glow_top",
    )
    val midGlowColor by animateColorAsState(
        targetValue = if (isHoldAmbience) Color(0xFF1A1210) else GatekeeperBgMid,
        animationSpec = tween(durationMillis = 520),
        label = "hold_glow_mid",
    )

    // Smooth auto-scroll to newest bubble or ticket
    LaunchedEffect(messages.size, isThinking) {
        val totalItems = messages.size + if (isThinking) 1 else 0
        if (totalItems > 0) {
            delay(60L)
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val sendCurrent: () -> Unit = {
        val clean = draft.trim()
        if (clean.isNotEmpty() && !isThinking) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            draft = ""
            onSendMessage(clean)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to topGlowColor,
                        0.34f to midGlowColor,
                        0.72f to GatekeeperBgBottom,
                        1.0f to GatekeeperBgBottom,
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center),
        ) {
            // Serene Top Header: × close, centered pill "Gatekeeper · Check In", muted subtitle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("gatekeeper_close_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GatekeeperCloseBg.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = GatekeeperAiText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(999.dp),
                        color = GatekeeperHeaderPill.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = gatekeeperName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    lineHeight = 16.sp,
                                ),
                                color = GatekeeperAiText,
                                maxLines = 1,
                            )
                            Text(
                                text = "Check In \u00B7 $appName",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                ),
                                color = GatekeeperMutedText,
                                maxLines = 1,
                            )
                        }
                    }

                    // Subtle SOS link on the right for urgent access without clutter
                    TextButton(
                        onClick = onOpenEmergency,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .height(48.dp)
                            .testTag("gatekeeper_sos_button"),
                    ) {
                        Text(
                            text = "SOS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = GatekeeperMutedText,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                val openedClock = remember {
                    java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(java.util.Date())
                }
                Text(
                    text = "$reasonLabel \u00B7 $openedClock",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Normal,
                    ),
                    color = GatekeeperMutedText,
                    textAlign = TextAlign.Center,
                )

                // Optional calm app picker chips when used in-app with multiple guarded apps
                if (availableApps.size > 1 && onSelectApp != null && messages.isEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableApps.forEach { app ->
                            val selected = app.packageName == selectedAppPackage
                            Surface(
                                onClick = { onSelectApp(app.packageName) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) GatekeeperSageBubble else GatekeeperAiBubble,
                            ) {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (selected) GatekeeperSageInk else GatekeeperMutedText,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Conversational Thread
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (messages.isEmpty() && !isThinking) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 20.dp,
                                topEnd = 20.dp,
                                bottomStart = 8.dp,
                                bottomEnd = 20.dp,
                            ),
                            color = GatekeeperAiBubble,
                            modifier = Modifier.widthIn(max = 300.dp),
                        ) {
                            Text(
                                text = "You\u2019ve hit your $appName Borderline. What do you need it for?",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.5.sp,
                                    lineHeight = 21.sp,
                                ),
                                color = GatekeeperAiText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 18.dp,
                            end = 18.dp,
                            top = 12.dp,
                            bottom = 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            items = messages,
                            key = { _, item -> item.id },
                        ) { _, item ->
                            androidx.compose.animation.AnimatedVisibility(
                                visible = true,
                                modifier = Modifier.animateItem(),
                                enter = fadeIn(tween(240)) + slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                    initialOffsetY = { it / 4 },
                                ),
                            ) {
                                when (item) {
                                    is GatekeeperChatItem.UserMessage -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(
                                                    topStart = 20.dp,
                                                    topEnd = 20.dp,
                                                    bottomStart = 20.dp,
                                                    bottomEnd = 8.dp,
                                                ),
                                                color = GatekeeperSageBubble,
                                                modifier = Modifier.widthIn(max = 285.dp),
                                            ) {
                                                Text(
                                                    text = item.text,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontSize = 15.5.sp,
                                                        lineHeight = 21.sp,
                                                    ),
                                                    color = GatekeeperSageInk,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                                )
                                            }
                                        }
                                    }

                                    is GatekeeperChatItem.AiMessage -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            horizontalAlignment = Alignment.Start,
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(
                                                    topStart = 20.dp,
                                                    topEnd = 20.dp,
                                                    bottomStart = 8.dp,
                                                    bottomEnd = 20.dp,
                                                ),
                                                color = GatekeeperAiBubble,
                                                modifier = Modifier.widthIn(max = 300.dp),
                                            ) {
                                                Text(
                                                    text = item.text,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontSize = 15.5.sp,
                                                        lineHeight = 21.sp,
                                                    ),
                                                    color = GatekeeperAiText,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                                )
                                            }

                                            // Perforated Cream Pass Ticket when AI grants or negotiates a pass
                                            if (item.decision == GatekeeperDecision.PASS && item.passMinutes > 0) {
                                                val isSuperseded = item.id != latestPassMessageId
                                                PerforatedPassTicket(
                                                    appName = appName,
                                                    minutes = item.passMinutes,
                                                    isClaimed = item.isClaimed,
                                                    claimedExpiresAtMs = item.claimedExpiresAtMs,
                                                    isSuperseded = isSuperseded,
                                                    onClaim = { onClaimPass(item.passMinutes) },
                                                )
                                                AnimatedVisibility(
                                                    visible = item.isClaimed && item.id == latestPassMessageId && onOpenWithPass != null,
                                                    enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 },
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End,
                                                    ) {
                                                        Button(
                                                            onClick = { onOpenWithPass?.invoke() },
                                                            shape = RoundedCornerShape(999.dp),
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = GatekeeperSageBubble,
                                                                contentColor = GatekeeperSageInk,
                                                            ),
                                                            modifier = Modifier
                                                                .height(48.dp)
                                                                .testTag("open_app_with_pass_button"),
                                                        ) {
                                                            Text(
                                                                text = "Open $appName",
                                                                style = MaterialTheme.typography.labelLarge.copy(
                                                                    fontWeight = FontWeight.SemiBold,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Calm Wait breathing pause card
                                            if (item.decision == GatekeeperDecision.WAIT && item.id == latestWaitMessageId) {
                                                SereneWaitCard(
                                                    totalSeconds = item.waitSeconds.coerceAtLeast(1),
                                                    remainingSeconds = waitRemainingSeconds,
                                                    alternative = item.alternativeSuggestion,
                                                    onContinueAfterWait = onAcceptPostWaitPass,
                                                )
                                            }

                                            // Warm cream Hold card matching "That's a Hold." reference
                                            if (item.decision == GatekeeperDecision.HOLD) {
                                                SereneHoldCard(
                                                    appName = appName,
                                                    onGoBack = onClose,
                                                )
                                            }
                                        }
                                    }

                                    is GatekeeperChatItem.ErrorNotice -> {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = Color(0xFF2B1C19),
                                            border = BorderStroke(1.dp, Color(0xFF6B3C33)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = Color(0xFFE99B8D),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = item.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFF3DDD8),
                                                    modifier = Modifier.weight(1f),
                                                )
                                                TextButton(
                                                    onClick = { onRetryMessage(item.retryMessage) },
                                                    modifier = Modifier.height(48.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = null,
                                                        tint = GatekeeperSageBubble,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Retry", color = GatekeeperSageBubble)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isThinking) {
                            item(key = "typing_indicator") {
                                TypingDotsBubble()
                            }
                        }
                    }
                }
            }

            // Bottom rounded dark pill input bar ("Reply to Gatekeeper") + circular ↑ button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(GatekeeperInputBg)
                        .border(1.dp, GatekeeperInputBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(GatekeeperSageBubble),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = GatekeeperAiText,
                            fontSize = 15.sp,
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(onSend = { sendCurrent() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gatekeeper_reply_input"),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = "Reply to $gatekeeperName",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                        color = GatekeeperMutedText.copy(alpha = 0.7f),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }

                val canSend = draft.trim().isNotEmpty() && !isThinking
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (canSend) GatekeeperSageBubble else GatekeeperSendIdleBg)
                        .clickable(enabled = canSend) { sendCurrent() }
                        .testTag("gatekeeper_send_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Send reply",
                        tint = if (canSend) GatekeeperSageInk else GatekeeperMutedText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TypingDotsBubble() {
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050),
            repeatMode = RepeatMode.Restart,
        ),
        label = "typing_phase",
    )
    Surface(
        shape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = 8.dp,
            bottomEnd = 20.dp,
        ),
        color = GatekeeperAiBubble,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                val active = ((phase - index).let { if (it < 0f) it + 3f else it }).coerceIn(0f, 1f)
                val dotAlpha = 0.35f + 0.65f * (1f - active)
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(GatekeeperSageBubble)
                )
            }
        }
    }
}

@Composable
private fun SereneWaitCard(
    totalSeconds: Int,
    remainingSeconds: Int,
    alternative: String,
    onContinueAfterWait: () -> Unit,
) {
    val progress = (remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GatekeeperAiBubble,
        border = BorderStroke(1.dp, GatekeeperInputBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier.size(58.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = GatekeeperSageBubble.copy(alpha = 0.18f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = GatekeeperSageBubble,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = if (remainingSeconds > 0) formatClock(remainingSeconds.toLong()) else "00:00",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                    ),
                    color = GatekeeperAiText,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (remainingSeconds > 0) "Pause for a breath" else "Pause complete",
                    style = MaterialTheme.typography.titleSmall,
                    color = GatekeeperAiText,
                )
                if (alternative.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = alternative,
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }
                if (remainingSeconds == 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onContinueAfterWait,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GatekeeperSageBubble,
                            contentColor = GatekeeperSageInk,
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Take 5 min pass")
                    }
                }
            }
        }
    }
}

@Composable
private fun SereneHoldCard(
    appName: String,
    onGoBack: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GatekeeperHoldCardBg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gatekeeper_hold_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            // Top row: coral HOLD label on left, AppName + Lock icon on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "HOLD",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                        fontSize = 11.5.sp,
                    ),
                    color = GatekeeperHoldAccent,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                        ),
                        color = Color(0xFF7D6960),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "$appName locked",
                        tint = GatekeeperHoldAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Not right now",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 31.sp,
                    letterSpacing = (-0.6).sp,
                ),
                color = GatekeeperTicketInk,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(GatekeeperTicketInk.copy(alpha = 0.14f)),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Closed for now",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 18.sp,
                    ),
                    color = GatekeeperTicketInk,
                )

                Button(
                    onClick = onGoBack,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperTicketInk,
                        contentColor = GatekeeperHoldCardBg,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("gatekeeper_hold_done_button"),
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        ),
                    )
                }
            }
        }
    }
}
