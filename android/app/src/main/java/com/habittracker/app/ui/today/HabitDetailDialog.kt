package com.habittracker.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.DayStatus
import com.habittracker.app.domain.HabitDayEvaluator
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TrackSurface
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.HabitIconTile
import com.habittracker.app.ui.components.HeatGrid
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.StatCell
import com.habittracker.app.ui.components.dayColor
import com.habittracker.app.ui.components.dayCount
import com.habittracker.app.ui.components.rememberCurrentDate
import com.habittracker.app.ui.components.statusWeeks
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.filter

/** Weeks of history shown; with seven days each they make cells big enough to read. */
private const val HISTORY_WEEKS = 17L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitDetailDialog(
    habit: Habit,
    logs: List<HabitLog>,
    selectedDate: LocalDate,
    onSaveMemo: (String) -> Unit,
    onStartTimer: () -> Unit,
    onEditHabit: () -> Unit,
    onDismiss: () -> Unit
) {
    val today = rememberCurrentDate()
    val logsByDate = remember(logs) { logs.associateBy { it.dateString } }
    val days = remember(habit, logs, today) { HabitDayEvaluator(habit, logs, today) }
    val strength = remember(days, selectedDate) { StreakCalculator.calculateStrength(days, selectedDate) }
    val currentStreak = remember(days, selectedDate) { StreakCalculator.calculateStreak(days, selectedDate) }
    val bestStreak = remember(days) { StreakCalculator.calculateBestStreak(days, today) }

    val selectedDateStr = selectedDate.toString()
    var noteDraft by remember(habit.id, selectedDateStr) {
        mutableStateOf(logsByDate[selectedDateStr]?.memo ?: "")
    }
    val recentNotes = remember(logs) {
        logs.filter { it.memo.isNotBlank() }.sortedByDescending { it.dateString }.take(5)
    }
    val color = habit.color.color
    val locale = Locale.getDefault()

    FullScreenPage(
        title = "",
        onBack = onDismiss,
        actions = {
            if (habit.habitType == HabitType.BUILD) {
                AppIconButton(Icons.Outlined.Timer, "Start focus timer", onClick = {
                    onDismiss()
                    onStartTimer()
                })
            }
            AppIconButton(Icons.Rounded.Edit, "Edit habit", onClick = {
                onDismiss()
                onEditHabit()
            })
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            HabitIconTile(habit, size = 64.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(habit.title, style = AppType.Title, color = PrimaryText, modifier = Modifier.semantics { heading() })
                val meta = listOfNotNull(
                    goalLabel(habit),
                    habit.groupName.takeIf { it.isNotBlank() && it != "General" }
                ).joinToString(" · ")
                Text(meta, style = AppType.Label, color = SecondaryText)
            }
        }
        if (habit.description.isNotBlank()) Text(habit.description, style = AppType.Body, color = SecondaryText)
        val tags = habit.getTagList()
        if (tags.isNotEmpty()) Text(tags.joinToString("  ") { "#$it" }, style = AppType.Label, color = SecondaryText)

        AppCard {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCell(dayCount(currentStreak), "Streak", Modifier.weight(1f))
                StatCell(dayCount(bestStreak), "Best streak", Modifier.weight(1f))
                StatCell("$strength%", "Strength", Modifier.weight(1f))
            }
        }

        AppCard(spacing = 12.dp) {
            val from = today.minusDays((today.dayOfWeek.value - 1).toLong()).minusWeeks(HISTORY_WEEKS - 1)
            SectionTitle("History")
            HeatGrid(
                weeks = statusWeeks(days, from, today),
                color = color,
                description = "Check-ins since ${from.format(DateTimeFormatter.ofPattern("MMMM d", locale))}"
            )
            Row {
                Text(from.format(DateTimeFormatter.ofPattern("MMM d", locale)), style = AppType.Caption, color = MutedText)
                Spacer(Modifier.weight(1f))
                Text("Today", style = AppType.Caption, color = MutedText)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LegendItem("Done", color)
                LegendItem(if (habit.habitType == HabitType.QUIT) "Slipped" else "Missed", if (habit.habitType == HabitType.QUIT) NegativeRed else TrackSurface)
                LegendItem("Skipped", dayColor(DayStatus.SKIPPED, color))
            }
        }

        AppCard(spacing = 12.dp) {
            val dayName = if (selectedDate == today) "today" else selectedDate.format(DateTimeFormatter.ofPattern("MMMM d", locale))
            SectionTitle("Notes")
            val saved = logsByDate[selectedDateStr]?.memo.orEmpty()
            AppTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = "Note for $dayName",
                singleLine = false,
                minHeight = 88.dp,
                placeholder = "How did it go?"
            )
            if (noteDraft.trim() != saved) {
                PrimaryButton("Save note", onClick = { onSaveMemo(noteDraft.trim()) })
            }
            recentNotes.forEach { entry ->
                RowDivider(startInset = 0.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val date = runCatching { LocalDate.parse(entry.dateString) }.getOrNull()
                    Text(
                        date?.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale)) ?: entry.dateString,
                        style = AppType.Caption,
                        color = MutedText
                    )
                    Text(entry.memo, style = AppType.Body, color = PrimaryText)
                }
            }
        }
    }
}

private fun goalLabel(habit: Habit): String {
    if (habit.habitType == HabitType.QUIT) return "Quit habit"
    val period = when (habit.goalPeriodType) {
        "week" -> "a week"
        "month" -> "a month"
        "custom" -> "every ${dayCount(habit.goalPeriodDays)}"
        else -> "a day"
    }
    return if (habit.targetValue <= 1) "Once $period" else "${habit.targetValue} ${habit.unit} $period"
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(label, style = AppType.Caption, color = SecondaryText)
    }
}
