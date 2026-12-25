package com.habittracker.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PrimaryText
import kotlin.math.PI
import kotlin.math.sin

object AppMotion {
    val UiEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val UiEaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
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
