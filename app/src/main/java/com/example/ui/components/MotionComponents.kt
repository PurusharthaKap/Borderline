package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgBottom
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperBgTop
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThresholdThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified serene dark forest-moss gradient matching the Threshold gate and
 * Gatekeeper check-in conversation across Apps, Activity, and Gatekeeper tabs.
 */
fun Modifier.sereneForestBackdrop(): Modifier = this
    .background(
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to GatekeeperBgTop,
                0.28f to GatekeeperBgMid,
                0.68f to GatekeeperBgBottom,
                1.0f to GatekeeperBgBottom,
            )
        )
    )
    .drawBehind {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(GatekeeperSageBubble.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.84f, size.height * 0.05f),
                radius = size.width * 0.9f,
            ),
            radius = size.width * 0.9f,
            center = Offset(size.width * 0.84f, size.height * 0.05f),
        )
    }

/**
 * Subtle ambient radial wash behind screens so the UI feels calm, luminous, and spatial
 * instead of a flat single-color sheet.
 */
@Composable
fun Modifier.ambientThresholdBackdrop(
    primaryGlow: Color = MaterialTheme.colorScheme.primary,
    secondaryGlow: Color = MaterialTheme.colorScheme.secondary,
): Modifier {
    val bg = MaterialTheme.colorScheme.background
    return this
        .background(bg)
        .drawBehind {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = 0.09f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = size.width * 0.95f,
                ),
                radius = size.width * 0.95f,
                center = Offset(size.width * 0.85f, size.height * 0.08f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.42f),
                    radius = size.width * 0.78f,
                ),
                radius = size.width * 0.78f,
                center = Offset(size.width * 0.12f, size.height * 0.42f),
            )
        }
}

/**
 * Gentle staggered fade + upward spring settle for editorial screen entries.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(8) * 45L))
        visible = true
    }
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 26f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "stagger_y_$index",
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "stagger_alpha_$index",
    )
    Box(
        modifier = modifier.graphicsLayer {
            translationY = offsetY
            this.alpha = alpha
        }
    ) {
        content()
    }
}

/**
 * Modern tactile horizontal swipe-to-confirm track ("Swipe to cross →").
 * Also supports single tap for accessibility and quick interaction.
 */
@Composable
fun SwipeToCrossSlider(
    label: String,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White.copy(alpha = 0.14f),
    fillColor: Color = Color.White.copy(alpha = 0.24f),
    thumbColor: Color = Color(0xFFF6F3EC),
    thumbIconTint: Color = Color(0xFF143C38),
    textColor: Color = Color.White,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thumbSizeDp = 50.dp
    val trackPaddingDp = 5.dp

    val offsetPx = remember { Animatable(0f) }
    var triggered by remember { mutableStateOf(false) }

    val shimmerTransition = rememberInfiniteTransition(label = "swipe_hint")
    val shimmerAlpha by shimmerTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer_alpha",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .semantics { contentDescription = "$label. Swipe right or tap." }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!triggered) {
                    triggered = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCompleted()
                    triggered = false
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSizeDp.toPx() }
        val padPx = with(density) { trackPaddingDp.toPx() }
        val maxDragPx = (maxWidthPx - thumbPx - padPx * 2f).coerceAtLeast(1f)
        val progress = (offsetPx.value / maxDragPx).coerceIn(0f, 1f)

        // Progressive track fill
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction = ((offsetPx.value + thumbPx + padPx) / maxWidthPx).coerceIn(0.16f, 1f))
                .clip(RoundedCornerShape(999.dp))
                .background(fillColor)
        )

        // Centered fading label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = thumbSizeDp + 12.dp, end = 20.dp)
                .alpha(((1f - progress * 1.45f) * shimmerAlpha).coerceIn(0f, 1f)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "› ›",
                style = MaterialTheme.typography.labelLarge,
                color = textColor.copy(alpha = 0.72f),
            )
        }

        // Draggable luminous thumb
        Surface(
            modifier = Modifier
                .offset { IntOffset((padPx + offsetPx.value).roundToInt(), 0) }
                .size(thumbSizeDp)
                .graphicsLayer {
                    scaleX = 1f + (progress * 0.06f)
                    scaleY = 1f + (progress * 0.06f)
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        if (!triggered) {
                            scope.launch {
                                val next = (offsetPx.value + delta).coerceIn(0f, maxDragPx)
                                offsetPx.snapTo(next)
                            }
                        }
                    },
                    onDragStopped = {
                        if (offsetPx.value >= maxDragPx * 0.68f && !triggered) {
                            triggered = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            offsetPx.animateTo(
                                targetValue = maxDragPx,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            )
                            onCompleted()
                            offsetPx.snapTo(0f)
                            triggered = false
                        } else {
                            offsetPx.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.68f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                ),
            shape = CircleShape,
            color = thumbColor,
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = thumbIconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Clean, modern Daily Calm & Intent Ring combining Focus minutes, Pauses taken,
 * and Passes granted in one serene visual centerpiece.
 */
@Composable
fun DailyCalmRingCard(
    focusMinutesToday: Int,
    pausesToday: Int,
    passesToday: Int,
    guardedCount: Int,
    modifier: Modifier = Modifier,
) {
    val ext = ThresholdThemeTokens.colors
    val focusGoal = 50f
    val focusProgressTarget = (focusMinutesToday / focusGoal).coerceIn(0.06f, 1f)
    val totalCheckIns = (pausesToday + passesToday).coerceAtLeast(1)
    val mindfulRatioTarget = if (pausesToday + passesToday == 0) {
        0.18f
    } else {
        (pausesToday.toFloat() / totalCheckIns.toFloat()).coerceIn(0.08f, 1f)
    }

    val focusSweep by animateFloatAsState(
        targetValue = focusProgressTarget * 360f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "focus_sweep",
    )
    val pauseSweep by animateFloatAsState(
        targetValue = mindfulRatioTarget * 360f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "pause_sweep",
    )
    val primaryColor = GatekeeperSageBubble
    val pauseColor = Color(0xFFD9C79E)
    val trackColor = Color.White.copy(alpha = 0.08f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = GatekeeperAiBubble.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, GatekeeperInputBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier.size(102.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerStroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    val innerStroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    val insetOuter = 4.dp.toPx()
                    val insetInner = 15.dp.toPx()

                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(insetOuter, insetOuter),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - insetOuter * 2f,
                            size.height - insetOuter * 2f,
                        ),
                        style = outerStroke,
                    )
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = focusSweep,
                        useCenter = false,
                        topLeft = Offset(insetOuter, insetOuter),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - insetOuter * 2f,
                            size.height - insetOuter * 2f,
                        ),
                        style = outerStroke,
                    )

                    drawArc(
                        color = trackColor.copy(alpha = 0.65f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(insetInner, insetInner),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - insetInner * 2f,
                            size.height - insetInner * 2f,
                        ),
                        style = innerStroke,
                    )
                    drawArc(
                        color = pauseColor,
                        startAngle = -90f,
                        sweepAngle = pauseSweep,
                        useCenter = false,
                        topLeft = Offset(insetInner, insetInner),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - insetInner * 2f,
                            size.height - insetInner * 2f,
                        ),
                        style = innerStroke,
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(
                        targetState = focusMinutesToday,
                        transitionSpec = {
                            (fadeIn() + slideInVertically { it / 2 }) togetherWith
                                (fadeOut() + slideOutVertically { -it / 2 })
                        },
                        label = "focus_mins_roll",
                    ) { mins ->
                        Text(
                            text = "${mins}m",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FrauncesFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                            ),
                            color = GatekeeperAiText,
                        )
                    }
                    Text(
                        text = "focused",
                        style = MaterialTheme.typography.labelSmall,
                        color = GatekeeperMutedText,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Today\u2019s Rhythm",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = GatekeeperAiText,
                )
                MetricLegendRow(
                    dotColor = primaryColor,
                    label = "Focus time",
                    value = "$focusMinutesToday / 50m",
                )
                MetricLegendRow(
                    dotColor = pauseColor,
                    label = "Pauses & holds",
                    value = pausesToday.toString(),
                )
                MetricLegendRow(
                    dotColor = Color(0xFF8AA890),
                    label = "Passes \u00B7 Guarded",
                    value = "$passesToday \u00B7 $guardedCount",
                )
            }
        }
    }
}

@Composable
private fun MetricLegendRow(
    dotColor: Color,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = GatekeeperMutedText,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
            ),
            color = GatekeeperAiText,
        )
    }
}

data class FloatingNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Modern floating translucent pill navigation bar with a silky spring-sliding
 * active capsule that tracks horizontal pager swipes smoothly.
 */
@Composable
fun FloatingPillNavBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    darkGlass: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val ext = ThresholdThemeTokens.colors
    val barBg by animateColorAsState(
        targetValue = if (darkGlass) {
            Color(0xD8202A24)
        } else {
            Color(0xEB18201A)
        },
        animationSpec = tween(280),
        label = "nav_bar_bg",
    )
    val barBorder by animateColorAsState(
        targetValue = if (darkGlass) {
            Color.White.copy(alpha = 0.16f)
        } else {
            GatekeeperInputBorder.copy(alpha = 0.95f)
        },
        animationSpec = tween(280),
        label = "nav_bar_border",
    )
    val capsuleBg by animateColorAsState(
        targetValue = if (darkGlass) {
            GatekeeperSageBubble.copy(alpha = 0.28f)
        } else {
            GatekeeperSageBubble.copy(alpha = 0.20f)
        },
        animationSpec = tween(280),
        label = "nav_capsule_bg",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(999.dp),
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                ),
            shape = RoundedCornerShape(999.dp),
            color = barBg,
            border = BorderStroke(1.dp, barBorder),
            tonalElevation = if (darkGlass) 0.dp else 6.dp,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
            ) {
                val tabWidth = maxWidth / items.size.coerceAtLeast(1)
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "pill_indicator_offset",
                )

                // Gliding active capsule
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(capsuleBg)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val iconTint by animateColorAsState(
                            targetValue = if (selected) {
                                GatekeeperSageBubble
                            } else {
                                GatekeeperMutedText.copy(alpha = if (darkGlass) 0.88f else 0.82f)
                            },
                            animationSpec = tween(220),
                            label = "nav_tint_$index",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "nav_scale_$index",
                        )

                        Box(
                            modifier = Modifier
                                .width(tabWidth)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("nav_${item.route}")
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(index)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = iconTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
