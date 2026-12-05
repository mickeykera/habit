package com.habittracker.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.InverseSurface
import com.habittracker.app.theme.InverseText
import com.habittracker.app.theme.NegativeRed

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = Hairline
    )
}

@Composable
fun EngravedDivider(modifier: Modifier = Modifier) {
    // Flat design uses generous whitespace instead of engraved lines
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = Color.Transparent
    )
}

@Composable
fun InverseBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(InverseSurface)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = InverseText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

fun Modifier.pressScaleClickable(
    pressedScale: Float = 0.97f,
    onClick: () -> Unit
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = AppMotion.FAST_MS, easing = AppMotion.UiEaseOut),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

@Composable
fun CompletionCircle(
    isCompleted: Boolean,
    isQuit: Boolean = false,
    isSlip: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showNegative = isQuit && isSlip
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) 0.93f else 1f,
        animationSpec = tween(durationMillis = 120, easing = AppMotion.UiEaseOut),
        label = "circlePress"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            showNegative -> NegativeRed
            isCompleted -> CobaltBlue
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
        label = "circleColor"
    )

    val stateKey = when {
        showNegative -> 2
        isCompleted -> 1
        else -> 0
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .size(28.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .background(bgColor)
            .then(
                if (stateKey == 0) Modifier.border(1.5.dp, Hairline, CircleShape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = stateKey,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                } else {
                    (fadeIn(tween(180, easing = AppMotion.UiEaseOut)) + scaleIn(initialScale = 0.90f, animationSpec = tween(180, easing = AppMotion.UiEaseOut)))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.92f, animationSpec = tween(120)))
                }
            },
            label = "circleIcon"
        ) { state ->
            when (state) {
                2 -> Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Slipped",
                    tint = CobaltLabel,
                    modifier = Modifier.size(16.dp)
                )
                1 -> Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Completed",
                    tint = CobaltLabel,
                    modifier = Modifier.size(16.dp)
                )
                else -> Box(modifier = Modifier.size(16.dp))
            }
        }
    }
}
