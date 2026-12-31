package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.ThresholdMeterOlive
import com.example.ui.theme.ThresholdMonogramBg
import com.example.ui.theme.ThresholdMonogramText

/**
 * Minimalistic Borderline emblem: a warm sunrise rising above calm sea horizon lines.
 */
@Composable
fun ThresholdSplitLogo(
    modifier: Modifier = Modifier,
    leftFill: Color = com.example.ui.theme.ThresholdGold,
    rightStroke: Color = com.example.ui.theme.GatekeeperAiText,
    dividerColor: Color = com.example.ui.theme.ThresholdGold,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val horizonY = h * 0.58f
        val sunRadius = minOf(w, h) * 0.24f
        val strokeThin = minOf(w, h) * 0.048f

        // Subtle warm glow behind the rising sun
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    leftFill.copy(alpha = 0.26f),
                    leftFill.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = Offset(cx, horizonY - sunRadius * 0.15f),
                radius = sunRadius * 2.1f,
            ),
            radius = sunRadius * 2.1f,
            center = Offset(cx, horizonY - sunRadius * 0.15f),
        )

        // Minimalist half-sun dome rising above the horizon
        drawArc(
            brush = Brush.verticalGradient(
                colors = listOf(leftFill, leftFill.copy(alpha = 0.78f)),
                startY = horizonY - sunRadius,
                endY = horizonY,
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - sunRadius, horizonY - sunRadius),
            size = Size(sunRadius * 2f, sunRadius * 2f),
        )

        // Five delicate radiating sun rays
        val rayInner = sunRadius * 1.28f
        val rayOuter = sunRadius * 1.56f
        val rayAnglesDeg = listOf(-150.0, -120.0, -90.0, -60.0, -30.0)
        rayAnglesDeg.forEachIndexed { idx, deg ->
            val rad = Math.toRadians(deg)
            val cosA = kotlin.math.cos(rad).toFloat()
            val sinA = kotlin.math.sin(rad).toFloat()
            val outer = if (idx == 2) rayOuter * 1.07f else rayOuter
            drawLine(
                color = leftFill.copy(alpha = 0.90f),
                start = Offset(cx + cosA * rayInner, horizonY + sinA * rayInner),
                end = Offset(cx + cosA * outer, horizonY + sinA * outer),
                strokeWidth = strokeThin * 0.85f,
                cap = StrokeCap.Round,
            )
        }

        // Crisp sea horizon line
        drawLine(
            color = rightStroke.copy(alpha = 0.92f),
            start = Offset(w * 0.12f, horizonY),
            end = Offset(w * 0.88f, horizonY),
            strokeWidth = strokeThin,
            cap = StrokeCap.Round,
        )

        // Calm sea shimmer / reflection waves tapering below the horizon
        drawLine(
            color = leftFill.copy(alpha = 0.68f),
            start = Offset(w * 0.24f, h * 0.69f),
            end = Offset(w * 0.76f, h * 0.69f),
            strokeWidth = strokeThin * 0.82f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = rightStroke.copy(alpha = 0.45f),
            start = Offset(w * 0.32f, h * 0.79f),
            end = Offset(w * 0.68f, h * 0.79f),
            strokeWidth = strokeThin * 0.72f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = leftFill.copy(alpha = 0.40f),
            start = Offset(w * 0.41f, h * 0.88f),
            end = Offset(w * 0.59f, h * 0.88f),
            strokeWidth = strokeThin * 0.64f,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Clean, intuitive, minimal circular daily meter:
 * displays real today's total (guarded-app time or focus minutes) centered inside a
 * smooth sage/gold/terracotta progress ring.
 */
@Composable
fun ThresholdHeroMeter(
    totalMinutes: Int,
    subtitle: String,
    referenceGoalMinutes: Int = 120,
    isOverLimit: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val goal = referenceGoalMinutes.coerceAtLeast(15)
    val fillTarget = (totalMinutes.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = fillTarget * 360f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow),
        label = "borderline_ring_sweep",
    )

    val ringColor by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            isOverLimit -> com.example.ui.theme.GatekeeperHoldAccent
            fillTarget >= 0.80f -> com.example.ui.theme.ThresholdGold
            else -> GatekeeperSageBubble
        },
        animationSpec = tween(durationMillis = 420),
        label = "borderline_ring_color",
    )

    val formattedTotal = when {
        totalMinutes <= 0 -> "0m"
        totalMinutes < 60 -> "${totalMinutes}m"
        totalMinutes % 60 == 0 -> "${totalMinutes / 60}h"
        else -> "${totalMinutes / 60}h ${totalMinutes % 60}m"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 10.dp.toPx()
                val inset = strokeWidth / 2f + 6.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val arcTopLeft = Offset(inset, inset)

                // Quiet circular track
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                // Smooth progress arc clockwise from 12 o'clock
                if (animatedSweep > 0.5f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep.coerceAtLeast(3f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 24.dp),
            ) {
                Text(
                    text = "TODAY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp,
                        fontSize = 10.sp,
                    ),
                    color = GatekeeperMutedText,
                )

                AnimatedContent(
                    targetState = formattedTotal,
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically { it / 5 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically { -it / 5 })
                    },
                    label = "hero_total_time",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = if (text.length >= 6) 38.sp else 46.sp,
                            lineHeight = 50.sp,
                            letterSpacing = (-1.2).sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = GatekeeperAiText,
                        maxLines = 1,
                    )
                }

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverLimit) com.example.ui.theme.GatekeeperHoldAccent else GatekeeperMutedText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

/**
 * Calm editorial reflection card shown beneath the hero meter.
 */
@Composable
fun ThresholdReflectionCard(
    headline: String = "Leave a little room for\nwhat matters.",
    body: String = "A quiet moment can be a good place to begin.",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = GatekeeperAiBubble,
        border = BorderStroke(1.dp, GatekeeperInputBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 23.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = GatekeeperAiText,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = GatekeeperMutedText,
            )
        }
    }
}

/**
 * Refined matte dark square app monogram matching Threshold's serene list aesthetic.
 */
@Composable
fun ThresholdDarkMonogram(
    monogram: String,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
    backgroundColor: Color = ThresholdMonogramBg,
    textColor: Color = ThresholdMonogramText,
    borderColor: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    val label = monogram.take(1).uppercase()
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.42f).sp,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}
