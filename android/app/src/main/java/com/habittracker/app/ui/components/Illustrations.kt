package com.habittracker.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PrimaryText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object AppMotion {
    val UiEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val UiEaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val SnappySpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    const val FAST_MS = 150
    const val STANDARD_MS = 220
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Rising sprout + horizon arcs for empty or filtered habit lists.
 */
@Composable
fun EmptyHabitsIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp
) {
    val reducedMotion = rememberReducedMotion()
    val phase = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "emptySprout")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = AppMotion.UiEaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sproutBreath"
        )
        anim
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val floatDy = (phase - 0.5f) * h * 0.03f

        // Soft backdrop circle
        drawCircle(
            color = CobaltBlue.copy(alpha = 0.08f),
            radius = w * 0.40f,
            center = Offset(w * 0.50f, h * 0.50f)
        )
        drawCircle(
            color = CobaltBlue.copy(alpha = 0.16f),
            radius = w * 0.32f + phase * w * 0.015f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = w * 0.014f)
        )

        // Subtle orbiting dots
        drawCircle(
            color = CobaltBlue.copy(alpha = 0.45f),
            radius = w * 0.025f,
            center = Offset(w * 0.22f, h * 0.33f - floatDy)
        )
        drawCircle(
            color = CobaltBlue.copy(alpha = 0.28f),
            radius = w * 0.018f,
            center = Offset(w * 0.78f, h * 0.28f + floatDy)
        )

        // Ground soil hill
        val groundPath = Path().apply {
            moveTo(w * 0.24f, h * 0.72f)
            quadraticBezierTo(w * 0.50f, h * 0.64f, w * 0.76f, h * 0.72f)
        }
        drawPath(
            path = groundPath,
            color = PrimaryText.copy(alpha = 0.72f),
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
        )

        // Central stem
        val stemPath = Path().apply {
            moveTo(w * 0.50f, h * 0.67f)
            quadraticBezierTo(w * 0.50f, h * 0.48f, w * 0.50f, h * 0.35f + floatDy)
        }
        drawPath(
            path = stemPath,
            color = CobaltBlue,
            style = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
        )

        // Left leaf
        val leftLeaf = Path().apply {
            moveTo(w * 0.50f, h * 0.50f + floatDy * 0.6f)
            cubicTo(
                w * 0.36f, h * 0.48f,
                w * 0.30f, h * 0.37f + floatDy,
                w * 0.37f, h * 0.33f + floatDy
            )
            cubicTo(
                w * 0.45f, h * 0.30f + floatDy,
                w * 0.50f, h * 0.40f + floatDy,
                w * 0.50f, h * 0.50f + floatDy * 0.6f
            )
        }
        drawPath(leftLeaf, color = CobaltBlue.copy(alpha = 0.22f))
        drawPath(
            leftLeaf,
            color = CobaltBlue,
            style = Stroke(width = w * 0.026f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Right leaf
        val rightLeaf = Path().apply {
            moveTo(w * 0.50f, h * 0.44f + floatDy * 0.8f)
            cubicTo(
                w * 0.63f, h * 0.42f,
                w * 0.70f, h * 0.30f + floatDy,
                w * 0.63f, h * 0.25f + floatDy
            )
            cubicTo(
                w * 0.55f, h * 0.22f + floatDy,
                w * 0.50f, h * 0.33f + floatDy,
                w * 0.50f, h * 0.44f + floatDy * 0.8f
            )
        }
        drawPath(rightLeaf, color = CobaltBlue.copy(alpha = 0.85f))
    }
}

/**
 * All-clear celebration wreath when every habit scheduled today is met.
 */
@Composable
fun AllDoneCelebrationIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 62.dp
) {
    val reducedMotion = rememberReducedMotion()
    val pulse = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "celebration")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = AppMotion.UiEaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "celebrationPulse"
        )
        anim
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w * 0.5f, h * 0.5f)

        drawCircle(
            color = CobaltBlue.copy(alpha = 0.10f + pulse * 0.06f),
            radius = w * (0.43f + pulse * 0.04f),
            center = center
        )
        drawCircle(
            color = CobaltBlue,
            radius = w * 0.32f,
            center = center
        )

        // Radiating sparkles
        for (i in 0 until 6) {
            val angle = (i * 60.0) * PI / 180.0
            val rInner = w * 0.39f
            val rOuter = w * (0.46f + pulse * 0.03f)
            drawLine(
                color = CobaltBlue.copy(alpha = 0.55f),
                start = Offset(
                    center.x + (rInner * cos(angle)).toFloat(),
                    center.y + (rInner * sin(angle)).toFloat()
                ),
                end = Offset(
                    center.x + (rOuter * cos(angle)).toFloat(),
                    center.y + (rOuter * sin(angle)).toFloat()
                ),
                strokeWidth = w * 0.03f,
                cap = StrokeCap.Round
            )
        }

        // Crisp check
        val check = Path().apply {
            moveTo(w * 0.37f, h * 0.51f)
            lineTo(w * 0.46f, h * 0.60f)
            lineTo(w * 0.64f, h * 0.41f)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = w * 0.068f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Interactive onboarding graphic illustrating tap vs swipe check-in.
 */
@Composable
fun CheckInOnboardingIllustration(
    method: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val progress = if (reducedMotion) {
        0.4f
    } else {
        val transition = rememberInfiniteTransition(label = "onboardingMethod")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = AppMotion.UiEaseInOut),
                repeatMode = RepeatMode.Restart
            ),
            label = "methodCue"
        )
        anim
    }

    Canvas(modifier = modifier.size(width = 240.dp, height = 76.dp)) {
        val w = this.size.width
        val h = this.size.height

        // Mini habit card track
        drawRoundRect(
            color = CardSurface,
            topLeft = Offset(w * 0.06f, h * 0.16f),
            size = Size(w * 0.88f, h * 0.68f),
            cornerRadius = CornerRadius(18f, 18f)
        )

        if (method == "swipe") {
            val swipeShift = sin(progress * PI).toFloat() * w * 0.14f
            // Revealed Cobalt stripe underneath
            drawRoundRect(
                color = CobaltBlue,
                topLeft = Offset(w * 0.06f, h * 0.16f),
                size = Size(w * 0.24f + swipeShift, h * 0.68f),
                cornerRadius = CornerRadius(18f, 18f)
            )
            // Sliding card body
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.08f + swipeShift, h * 0.18f),
                size = Size(w * 0.84f, h * 0.64f),
                cornerRadius = CornerRadius(16f, 16f)
            )
            drawRoundRect(
                color = Hairline,
                topLeft = Offset(w * 0.08f + swipeShift, h * 0.18f),
                size = Size(w * 0.84f, h * 0.64f),
                cornerRadius = CornerRadius(16f, 16f),
                style = Stroke(width = 2f)
            )
            // Skeleton lines on card
            drawRoundRect(
                color = PrimaryText.copy(alpha = 0.78f),
                topLeft = Offset(w * 0.20f + swipeShift, h * 0.37f),
                size = Size(w * 0.36f, h * 0.09f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = MutedText.copy(alpha = 0.35f),
                topLeft = Offset(w * 0.20f + swipeShift, h * 0.54f),
                size = Size(w * 0.20f, h * 0.07f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            // Touch pointer moving across
            drawCircle(
                color = CobaltBlue.copy(alpha = 0.25f),
                radius = 16f,
                center = Offset(w * 0.35f + swipeShift * 1.4f, h * 0.50f)
            )
            drawCircle(
                color = CobaltBlue,
                radius = 7f,
                center = Offset(w * 0.35f + swipeShift * 1.4f, h * 0.50f)
            )
        } else {
            // Tap card outline
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.08f, h * 0.18f),
                size = Size(w * 0.84f, h * 0.64f),
                cornerRadius = CornerRadius(16f, 16f)
            )
            drawRoundRect(
                color = Hairline,
                topLeft = Offset(w * 0.08f, h * 0.18f),
                size = Size(w * 0.84f, h * 0.64f),
                cornerRadius = CornerRadius(16f, 16f),
                style = Stroke(width = 2f)
            )
            drawRoundRect(
                color = PrimaryText.copy(alpha = 0.78f),
                topLeft = Offset(w * 0.16f, h * 0.37f),
                size = Size(w * 0.38f, h * 0.09f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = MutedText.copy(alpha = 0.35f),
                topLeft = Offset(w * 0.16f, h * 0.54f),
                size = Size(w * 0.22f, h * 0.07f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            // Pulsing completion circle on right
            val targetCenter = Offset(w * 0.80f, h * 0.50f)
            drawCircle(
                color = CobaltBlue.copy(alpha = (1f - progress) * 0.35f),
                radius = 18f + progress * 16f,
                center = targetCenter
            )
            drawCircle(
                color = CobaltBlue,
                radius = 15f,
                center = targetCenter
            )
            val check = Path().apply {
                moveTo(targetCenter.x - 6f, targetCenter.y + 1f)
                lineTo(targetCenter.x - 1f, targetCenter.y + 6f)
                lineTo(targetCenter.x + 7f, targetCenter.y - 5f)
            }
            drawPath(check, color = Color.White, style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/**
 * Dual companion silhouette illustration for Friends empty state.
 */
@Composable
fun FriendsCommunityIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 104.dp
) {
    val reducedMotion = rememberReducedMotion()
    val float = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "friendsIllo")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = AppMotion.UiEaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "friendsFloat"
        )
        anim
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val dy = (float - 0.5f) * h * 0.03f

        drawCircle(
            color = CobaltBlue.copy(alpha = 0.08f),
            radius = w * 0.42f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        // Connecting bridge arc
        val bridge = Path().apply {
            moveTo(w * 0.34f, h * 0.42f)
            quadraticBezierTo(w * 0.50f, h * 0.24f + dy, w * 0.66f, h * 0.42f)
        }
        drawPath(
            bridge,
            color = CobaltBlue.copy(alpha = 0.40f),
            style = Stroke(width = w * 0.025f, cap = StrokeCap.Round)
        )

        // Top spark
        drawCircle(
            color = CobaltBlue,
            radius = w * 0.035f,
            center = Offset(w * 0.50f, h * 0.24f + dy)
        )

        // Left friend (Primary ink outline)
        drawCircle(
            color = Color.White,
            radius = w * 0.11f,
            center = Offset(w * 0.35f, h * 0.45f)
        )
        drawCircle(
            color = PrimaryText,
            radius = w * 0.11f,
            center = Offset(w * 0.35f, h * 0.45f),
            style = Stroke(width = w * 0.024f)
        )
        val leftBody = Path().apply {
            moveTo(w * 0.21f, h * 0.72f)
            quadraticBezierTo(w * 0.35f, h * 0.56f, w * 0.49f, h * 0.72f)
        }
        drawPath(leftBody, color = PrimaryText, style = Stroke(width = w * 0.028f, cap = StrokeCap.Round))

        // Right friend (Cobalt accent)
        drawCircle(
            color = CobaltBlue.copy(alpha = 0.18f),
            radius = w * 0.11f,
            center = Offset(w * 0.65f, h * 0.45f)
        )
        drawCircle(
            color = CobaltBlue,
            radius = w * 0.11f,
            center = Offset(w * 0.65f, h * 0.45f),
            style = Stroke(width = w * 0.024f)
        )
        val rightBody = Path().apply {
            moveTo(w * 0.51f, h * 0.72f)
            quadraticBezierTo(w * 0.65f, h * 0.56f, w * 0.79f, h * 0.72f)
        }
        drawPath(rightBody, color = CobaltBlue, style = Stroke(width = w * 0.028f, cap = StrokeCap.Round))
    }
}

/**
 * Editorial open journal + rising star artwork for Daily Quotes.
 */
@Composable
fun DailyQuoteIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            color = CobaltBlue.copy(alpha = 0.10f),
            radius = w * 0.42f,
            center = Offset(w * 0.50f, h * 0.50f)
        )

        val pages = Path().apply {
            moveTo(w * 0.50f, h * 0.68f)
            quadraticBezierTo(w * 0.34f, h * 0.60f, w * 0.22f, h * 0.66f)
            lineTo(w * 0.22f, h * 0.42f)
            quadraticBezierTo(w * 0.34f, h * 0.36f, w * 0.50f, h * 0.44f)
            quadraticBezierTo(w * 0.66f, h * 0.36f, w * 0.78f, h * 0.42f)
            lineTo(w * 0.78f, h * 0.66f)
            quadraticBezierTo(w * 0.66f, h * 0.60f, w * 0.50f, h * 0.68f)
        }
        drawPath(pages, color = Color.White)
        drawPath(pages, color = CobaltBlue, style = Stroke(width = w * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(
            color = CobaltBlue.copy(alpha = 0.45f),
            start = Offset(w * 0.50f, h * 0.44f),
            end = Offset(w * 0.50f, h * 0.68f),
            strokeWidth = w * 0.024f
        )

        // Sparkle above spine
        drawCircle(
            color = CobaltBlue,
            radius = w * 0.042f,
            center = Offset(w * 0.50f, h * 0.27f)
        )
    }
}

/**
 * Serene wave + resting moon artwork for Calendar empty selection & Moods banner.
 */
@Composable
fun CalendarCalmIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            color = CobaltBlue.copy(alpha = 0.09f),
            radius = w * 0.40f,
            center = Offset(w * 0.50f, h * 0.50f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.24f, h * 0.28f),
            size = Size(w * 0.52f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            color = CobaltBlue,
            topLeft = Offset(w * 0.24f, h * 0.28f),
            size = Size(w * 0.52f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = w * 0.032f)
        )
        drawLine(
            color = CobaltBlue.copy(alpha = 0.35f),
            start = Offset(w * 0.24f, h * 0.42f),
            end = Offset(w * 0.76f, h * 0.42f),
            strokeWidth = w * 0.028f
        )
        drawCircle(color = CobaltBlue, radius = w * 0.045f, center = Offset(w * 0.40f, h * 0.57f))
        drawCircle(color = CobaltBlue.copy(alpha = 0.35f), radius = w * 0.045f, center = Offset(w * 0.60f, h * 0.57f))
    }
}

/**
 * Live subtle ECG pulse strip inside Settings Stress Meter header.
 */
@Composable
fun StressPulseGraphic(
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val shift = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "ecg")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ecgPhase"
        )
        anim
    }

    Canvas(modifier = modifier.size(width = 76.dp, height = 22.dp)) {
        val w = this.size.width
        val h = this.size.height
        val mid = h * 0.56f
        val path = Path().apply {
            moveTo(0f, mid)
            lineTo(w * 0.22f, mid)
            lineTo(w * 0.30f, mid - h * 0.16f)
            lineTo(w * 0.38f, mid + h * 0.22f)
            lineTo(w * 0.46f, h * 0.14f)
            lineTo(w * 0.54f, h * 0.86f)
            lineTo(w * 0.62f, mid - h * 0.10f)
            lineTo(w * 0.72f, mid)
            lineTo(w, mid)
        }
        drawPath(
            path = path,
            color = CobaltBlue.copy(alpha = 0.25f),
            style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val dotX = w * shift
        drawCircle(
            color = CobaltBlue,
            radius = 3.2f,
            center = Offset(dotX, mid)
        )
    }
}
