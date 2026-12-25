package com.habittracker.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.habittracker.app.domain.DayStatus
import com.habittracker.app.domain.HabitDayEvaluator
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.TrackSurface
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** How one day of a habit is painted in every calendar and heat map. */
fun dayColor(status: DayStatus?, color: Color): Color = when (status) {
    DayStatus.COMPLETED -> color
    DayStatus.SLIPPED -> NegativeRed
    DayStatus.SKIPPED -> color.copy(alpha = 0.28f)
    DayStatus.MISSED -> TrackSurface
    DayStatus.NOT_SCHEDULED -> FieldSurface
    null -> Color.Transparent
}

/**
 * Weeks as columns, Monday on top, always as wide as its container. Cells grow or shrink to fit,
 * so nothing has to be scrolled sideways.
 */
@Composable
fun HeatGrid(
    weeks: List<List<DayStatus?>>,
    color: Color,
    description: String,
    modifier: Modifier = Modifier
) {
    if (weeks.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        val step = maxWidth / weeks.size
        Canvas(Modifier.fillMaxWidth().height(step * 7)) {
            val pitch = size.width / weeks.size
            val cell = pitch * 0.82f
            weeks.forEachIndexed { column, week ->
                week.forEachIndexed { row, status ->
                    if (status != null) {
                        drawRoundRect(
                            color = dayColor(status, color),
                            topLeft = Offset(column * pitch, row * pitch),
                            size = Size(cell, cell),
                            cornerRadius = CornerRadius(cell * 0.28f)
                        )
                    }
                }
            }
        }
    }
}

/** Whole Monday-based weeks from [from] to [to]; days outside that range stay empty. */
fun statusWeeks(days: HabitDayEvaluator, from: LocalDate, to: LocalDate): List<List<DayStatus?>> {
    val firstMonday = from.minusDays((from.dayOfWeek.value - 1).toLong())
    return generateSequence(firstMonday) { it.plusWeeks(1) }
        .takeWhile { !it.isAfter(to) }
        .map { monday ->
            (0L..6L).map { monday.plusDays(it) }.map { if (it.isBefore(from) || it.isAfter(to)) null else days.statusOn(it) }
        }
        .toList()
}

/** Completion per day, week or month as bars on a shared 0-100% scale. */
@Composable
fun RateBars(
    rates: List<Float>,
    labels: List<String>,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
    highlighted: Int? = null
) {
    val reducedMotion = rememberReducedMotion()
    Row(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(if (rates.size > 8) 6.dp else 10.dp)
    ) {
        rates.forEachIndexed { index, rate ->
            val filled by animateFloatAsState(
                targetValue = rate.coerceIn(0f, 1f),
                animationSpec = if (reducedMotion) snap() else tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
                label = "bar"
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(8.dp)).background(FieldSurface),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (filled > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(filled.coerceAtLeast(0.05f))
                                .clip(RoundedCornerShape(8.dp))
                                .background(color)
                        )
                    }
                }
                if (labels.isNotEmpty()) {
                    Text(
                        text = labels.getOrElse(index) { "" },
                        style = AppType.Caption,
                        color = if (index == highlighted) color else MutedText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Steps through weeks, months or years. */
@Composable
fun PeriodStepper(label: String, onPrevious: () -> Unit, onNext: () -> Unit, canGoNext: Boolean, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous", onClick = onPrevious)
        Text(
            text = label,
            style = AppType.Section,
            color = PrimaryText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        )
        AppIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next", onClick = onNext, enabled = canGoNext)
    }
}

fun percent(rate: Double): String = "${(rate * 100).roundToInt()}%"

fun dayCount(days: Int): String = if (days == 1) "1 day" else "$days days"

/** Narrow weekday names, Monday first, in the phone's language. */
fun weekdayInitials(): List<String> =
    DayOfWeek.entries.map { it.getDisplayName(JavaTextStyle.NARROW_STANDALONE, Locale.getDefault()) }
