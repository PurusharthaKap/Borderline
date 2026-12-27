package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgBottom
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperBgTop
import com.example.ui.theme.GatekeeperDoorGlyph
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.GatekeeperTicketAccentBar
import com.example.ui.theme.GatekeeperTicketCream
import com.example.ui.theme.GatekeeperTicketInk
import com.example.ui.theme.GatekeeperTicketMuted
import com.example.ui.theme.GatekeeperTicketStubBg
import com.example.ui.theme.GatekeeperTicketStubCircle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.hypot

/**
 * Minimal thin line-art doorway/threshold glyph matching the serene gate screen.
 */
@Composable
fun ThresholdDoorwayGlyph(
    modifier: Modifier = Modifier,
    color: Color = GatekeeperDoorGlyph,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.9.dp.toPx()
        val doorWidth = size.width * 0.56f
        val doorHeight = size.height * 0.72f
        val left = (size.width - doorWidth) / 2f
        val top = size.height * 0.14f
        val baseY = top + doorHeight

        val framePath = Path().apply {
            moveTo(left, baseY)
            lineTo(left, top)
            lineTo(left + doorWidth, top)
            lineTo(left + doorWidth, baseY)
        }
        drawPath(
            path = framePath,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.08f, baseY),
            end = Offset(size.width * 0.92f, baseY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Calm dark forest-moss "You've reached your Borderline." gate screen shown when
 * a guarded app hits its daily limit or during an active Focus Session.
 */
@Composable
fun ThresholdReachedGate(
    appName: String,
    reasonLabel: String,
    onCheckIn: () -> Unit,
    onNotNow: () -> Unit,
    gatekeeperName: String = "",
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val pulse = rememberInfiniteTransition(label = "gate_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_scale",
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.36f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        GatekeeperBgMid,
                        GatekeeperBgBottom,
                        GatekeeperBgBottom,
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
    ) {
        // Gentle upper moss glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            GatekeeperBgTop.copy(alpha = 0.42f),
                            Color.Transparent,
                        )
                    )
                )
        )

        // Centered doorway + calm copy
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-24).dp)
                .widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ThresholdSplitLogo(
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = if (reasonLabel.contains("expired", ignoreCase = true)) {
                    "$appName is past its\nBorderline."
                } else {
                    "You\u2019ve reached your\nBorderline."
                },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 31.sp,
                    lineHeight = 37.sp,
                    letterSpacing = (-0.5).sp,
                ),
                color = GatekeeperAiText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "$appName \u00B7 $reasonLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = GatekeeperMutedText,
                textAlign = TextAlign.Center,
            )
        }

        // Bottom sage pill "Check In" + quiet "Not now"
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 230.dp, height = 58.dp)
                        .scale(ringScale)
                        .alpha(ringAlpha)
                        .border(1.5.dp, GatekeeperSageBubble, RoundedCornerShape(999.dp))
                )
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckIn()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("borderline_gate_checkin_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = GatekeeperSageBubble,
                    contentColor = GatekeeperSageInk,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (gatekeeperName.isNotBlank()) "Check In with $gatekeeperName" else "Check In",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNotNow()
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("borderline_gate_not_now_button"),
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GatekeeperMutedText,
                )
            }
        }
    }
}

/**
 * Custom rounded ticket shape with a crisp semicircular notch on the left edge,
 * inspired by classic transit passes.
 */
private fun leftNotchTicketShape(notchRadiusPx: Float, cornerRadiusPx: Float) = GenericShape { size, _ ->
    val r = cornerRadiusPx.coerceAtMost(size.minDimension / 2f)
    val nr = notchRadiusPx.coerceAtMost(size.height * 0.25f)
    val midY = size.height / 2f

    // Start at top-left after corner arc
    moveTo(r, 0f)
    lineTo(size.width - r, 0f)
    arcTo(
        rect = Rect(size.width - 2 * r, 0f, size.width, 2 * r),
        startAngleDegrees = -90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    lineTo(size.width, size.height - r)
    arcTo(
        rect = Rect(size.width - 2 * r, size.height - 2 * r, size.width, size.height),
        startAngleDegrees = 0f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    lineTo(r, size.height)
    arcTo(
        rect = Rect(0f, size.height - 2 * r, 2 * r, size.height),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    lineTo(0f, midY + nr)
    // Semicircular inward notch on the left edge
    arcTo(
        rect = Rect(-nr, midY - nr, nr, midY + nr),
        startAngleDegrees = 90f,
        sweepAngleDegrees = -180f,
        forceMoveTo = false,
    )
    lineTo(0f, r)
    arcTo(
        rect = Rect(0f, 0f, 2 * r, 2 * r),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    close()
}

/**
 * Bright minimal porcelain-white perforated PASS ticket with simple tap-to-tear:
 * - Tapping the right tear-off button cuts it cleanly along the perforation,
 *   tilts it, and drops it downward with gravity acceleration while fading out.
 * - Immediately calls `onClaim()` to start the real pass timer, smoothly expands
 *   the ticket to full width, and morphs `15 min` into a live ticking countdown
 *   (`14:59` → `14:58`…) with a shrinking sage progress bar.
 */
@Composable
fun PerforatedPassTicket(
    appName: String,
    minutes: Int,
    isClaimed: Boolean,
    claimedExpiresAtMs: Long = 0L,
    isSuperseded: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val onClaimRef by rememberUpdatedState(onClaim)

    val notchRadiusPx = with(density) { 10.dp.toPx() }
    val cornerRadiusPx = with(density) { 18.dp.toPx() }

    val stubFallY = remember { Animatable(0f) }
    val stubDriftX = remember { Animatable(0f) }
    val stubRotateDeg = remember { Animatable(0f) }
    val stubAlphaAnim = remember { Animatable(if (isClaimed) 0f else 1f) }
    val stubWidthFraction = remember { Animatable(if (isClaimed) 0f else 1f) }
    val bodyRecoilY = remember { Animatable(0f) }

    var tornOff by remember { mutableStateOf(isClaimed) }
    var tearAnimating by remember { mutableStateOf(false) }
    var localClaimStartMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(isClaimed) {
        if (isClaimed && !tornOff && !tearAnimating) {
            tornOff = true
            stubAlphaAnim.snapTo(0f)
            stubWidthFraction.snapTo(0f)
        }
    }

    val totalSeconds = (minutes.coerceAtLeast(1)) * 60L
    val activeExpiryMs = when {
        claimedExpiresAtMs > 0L -> claimedExpiresAtMs
        localClaimStartMs > 0L -> localClaimStartMs + totalSeconds * 1000L
        else -> 0L
    }

    LaunchedEffect(tornOff, activeExpiryMs) {
        if (!tornOff) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        while (activeExpiryMs <= 0L || System.currentTimeMillis() < activeExpiryMs + 1000L) {
            delay(250L)
            nowMs = System.currentTimeMillis()
        }
    }

    val remainingSeconds = if (tornOff && activeExpiryMs > 0L) {
        ((activeExpiryMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    } else {
        totalSeconds
    }
    val remainingFraction = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedBarFraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (tornOff) remainingFraction else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "ticket_progress_bar",
    )

    val mainShape = remember(notchRadiusPx, cornerRadiusPx) {
        leftNotchTicketShape(notchRadiusPx, cornerRadiusPx)
    }
    val stubShape = remember { RoundedCornerShape(18.dp) }

    val interactive = !tornOff && !tearAnimating && !isSuperseded
    val visualAlpha = if (isSuperseded && !tornOff) 0.42f else 1f

    val triggerCutAndFall: () -> Unit = {
        if (!tornOff && !tearAnimating && !isSuperseded) {
            tearAnimating = true
            tornOff = true
            localClaimStartMs = System.currentTimeMillis()
            nowMs = localClaimStartMs
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            // Start the real pass timer immediately on tap
            onClaimRef()

            scope.launch {
                // Crisp subtle snip bump on main ticket body
                launch {
                    bodyRecoilY.animateTo(
                        targetValue = with(density) { (-3).dp.toPx() },
                        animationSpec = tween(80),
                    )
                    bodyRecoilY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                    )
                }
                // Stub cleanly detaches, tilts, and falls downward with gravity-like acceleration
                launch {
                    stubDriftX.animateTo(
                        targetValue = with(density) { 18.dp.toPx() },
                        animationSpec = tween(460, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    stubRotateDeg.animateTo(
                        targetValue = 26f,
                        animationSpec = tween(460, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    stubFallY.animateTo(
                        targetValue = with(density) { 190.dp.toPx() },
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = androidx.compose.animation.core.CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.25f),
                        ),
                    )
                }
                launch {
                    delay(140L)
                    stubAlphaAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(320),
                    )
                }
                // Expand ticket smoothly to full width after stub drops clear
                delay(360L)
                stubWidthFraction.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                )
                tearAnimating = false
            }
        }
    }

    val formattedUnclaimed = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} hr"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
    val formattedCountdown = remember(remainingSeconds, tornOff, formattedUnclaimed) {
        if (!tornOff) {
            formattedUnclaimed
        } else {
            val hrs = remainingSeconds / 3600L
            val mins = (remainingSeconds % 3600L) / 60L
            val secs = remainingSeconds % 60L
            if (hrs > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }
    }
    val ticketFinished = tornOff && remainingSeconds <= 0L

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(134.dp)
            .alpha(visualAlpha)
            .testTag("pass_ticket_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = bodyRecoilY.value },
        ) {
            // Bright minimal porcelain-white main ticket body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(mainShape)
                    .background(GatekeeperTicketCream)
                    .padding(start = 26.dp, end = 22.dp, top = 16.dp, bottom = 16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                isSuperseded && !tornOff -> "UPDATED"
                                ticketFinished -> "EXPIRED"
                                else -> "PASS"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.6.sp,
                                fontSize = 10.5.sp,
                            ),
                            color = GatekeeperTicketMuted,
                        )
                        val endsAtLabel = remember(tornOff, activeExpiryMs) {
                            if (tornOff && activeExpiryMs > 0L) {
                                "Ends " + java.text.SimpleDateFormat("h:mm a", Locale.US).format(java.util.Date(activeExpiryMs))
                            } else {
                                appName
                            }
                        }
                        Text(
                            text = endsAtLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = GatekeeperTicketMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedContent(
                            targetState = formattedCountdown,
                            transitionSpec = {
                                if (tornOff) {
                                    (fadeIn(tween(140)) + slideInVertically(tween(140)) { it / 5 }) togetherWith
                                        (fadeOut(tween(110)) + slideOutVertically(tween(110)) { -it / 5 })
                                } else {
                                    (fadeIn(tween(220)) + slideInVertically { it / 3 }) togetherWith
                                        (fadeOut(tween(150)) + slideOutVertically { -it / 3 })
                                }
                            },
                            label = "ticket_countdown",
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = if (text.length >= 7) 38.sp else 46.sp,
                                    letterSpacing = (-1.2).sp,
                                    lineHeight = 48.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (ticketFinished) GatekeeperTicketMuted else GatekeeperTicketInk,
                                maxLines = 1,
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = tornOff,
                            enter = fadeIn(tween(240)),
                            exit = fadeOut(tween(160)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(GatekeeperTicketInk.copy(alpha = 0.09f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedBarFraction)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(GatekeeperTicketAccentBar),
                                )
                            }
                        }
                    }
                }

                // Vertical dashed perforation along tear edge
                if (stubWidthFraction.value > 0.05f) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 22.dp)
                            .fillMaxHeight()
                            .width(2.dp)
                            .alpha(stubWidthFraction.value),
                    ) {
                        drawLine(
                            color = GatekeeperTicketMuted.copy(alpha = 0.36f),
                            start = Offset(0f, 12.dp.toPx()),
                            end = Offset(0f, size.height - 12.dp.toPx()),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 7f)),
                        )
                    }
                }
            }

            // Tap-to-tear falling stub button
            if (stubWidthFraction.value > 0.01f) {
                Spacer(modifier = Modifier.width(6.dp * stubWidthFraction.value))

                Surface(
                    onClick = triggerCutAndFall,
                    enabled = interactive,
                    shape = stubShape,
                    color = GatekeeperTicketStubBg,
                    modifier = Modifier
                        .zIndex(2f)
                        .width(96.dp * stubWidthFraction.value)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = stubDriftX.value
                            translationY = stubFallY.value
                            rotationZ = stubRotateDeg.value
                            alpha = stubAlphaAnim.value
                        }
                        .semantics {
                            role = Role.Button
                            contentDescription = "Tap to tear off pass for $appName"
                        }
                        .testTag("pass_ticket_pull_stub"),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "TEAR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.5.sp,
                                fontSize = 10.sp,
                            ),
                            color = GatekeeperTicketMuted,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GatekeeperTicketStubCircle)
                                .border(
                                    width = 1.dp,
                                    color = GatekeeperTicketAccentBar.copy(alpha = 0.28f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = GatekeeperTicketInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
