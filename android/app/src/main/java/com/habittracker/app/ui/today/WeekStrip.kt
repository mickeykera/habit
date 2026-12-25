package com.habittracker.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.TrackSurface
import com.habittracker.app.ui.components.ProgressRing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The selected week, Monday first. Each day's ring shows how much of it is done; swiping moves a
 * week at a time and keeps the weekday.
 */
@Composable
fun WeekStrip(
    selectedDate: LocalDate,
    today: LocalDate,
    progressOn: (LocalDate) -> Float,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val monday = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())
    val onSwipeWeeks by rememberUpdatedState { weeks: Long -> onDateSelected(selectedDate.plusWeeks(weeks)) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                val threshold = 40.dp.toPx()
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragged += amount
                    },
                    onDragEnd = {
                        if (dragged <= -threshold) onSwipeWeeks(1L) else if (dragged >= threshold) onSwipeWeeks(-1L)
                    }
                )
            }
            .padding(horizontal = 12.dp)
    ) {
        (0L..6L).forEach { offset ->
            val date = monday.plusDays(offset)
            DayButton(
                date = date,
                isSelected = date == selectedDate,
                isToday = date == today,
                isFuture = date.isAfter(today),
                progress = progressOn(date),
                onClick = { onDateSelected(date) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DayButton(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    isFuture: Boolean,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val locale = Locale.getDefault()
    val spoken = remember(date, progress, isFuture) {
        date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)) +
            if (isFuture) "" else ", ${(progress * 100).roundToInt()} percent done"
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .clearAndSetSemantics {
                contentDescription = spoken
                selected = isSelected
                onClick { onClick(); true }
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, locale),
            style = AppType.Caption,
            color = if (isToday || isSelected) CobaltBlue else MutedText,
            maxLines = 1
        )
        ProgressRing(
            progress = if (isFuture) 0f else progress,
            color = CobaltBlue,
            track = if (isFuture) Color.Transparent else TrackSurface,
            size = 42.dp,
            strokeWidth = 3.dp
        ) {
            if (isSelected) Box(Modifier.size(32.dp).clip(CircleShape).background(CobaltBlue))
            Text(
                text = date.dayOfMonth.toString(),
                style = AppType.LabelStrong,
                color = when {
                    isSelected -> CobaltLabel
                    isToday -> CobaltBlue
                    isFuture -> MutedText
                    else -> PrimaryText
                },
                maxLines = 1
            )
        }
    }
}
