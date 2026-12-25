package com.habittracker.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.CompletionTally
import com.habittracker.app.domain.DayStatus
import com.habittracker.app.domain.HabitHistory
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TrackSurface
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.EmptyState
import com.habittracker.app.ui.components.HabitIconTile
import com.habittracker.app.ui.components.PeriodStepper
import com.habittracker.app.ui.components.ProgressRing
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.ScreenHeader
import com.habittracker.app.ui.components.ScreenPadding
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.StatCell
import com.habittracker.app.ui.components.dayCount
import com.habittracker.app.ui.components.percent
import com.habittracker.app.ui.components.weekdayInitials
import com.habittracker.app.ui.today.FormChip
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.filter

private enum class CalendarScope(val label: String) { ALL("All"), BUILD("Build"), QUIT("Quit") }

@Composable
fun CalendarScreen(
    history: HabitHistory,
    onOpenAdd: () -> Unit = {}
) {
    val today = history.today
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDay by remember { mutableStateOf(today) }
    var selectedHabitId by remember { mutableStateOf<String?>(null) }
    var scopeFilter by remember { mutableStateOf(CalendarScope.ALL) }

    val habits = history.habits
    val locale = Locale.getDefault()
    val daysInMonth = currentMonth.lengthOfMonth()
    val selectedHabit = habits.find { it.id == selectedHabitId }

    val filteredHabits = remember(habits, selectedHabit, scopeFilter) {
        habits.filter { habit ->
            if (selectedHabit != null) return@filter habit.id == selectedHabit.id
            when (scopeFilter) {
                CalendarScope.ALL -> true
                CalendarScope.BUILD -> habit.habitType == HabitType.BUILD
                CalendarScope.QUIT -> habit.habitType == HabitType.QUIT
            }
        }
    }

    val evaluators = remember(filteredHabits, history) { filteredHabits.map(history::daysOf) }

    val stats = remember(evaluators, currentMonth) {
        val monthDates = (1..daysInMonth).map { currentMonth.atDay(it) }
        val dailyTallies = monthDates.map { CompletionTally.of(evaluators, listOf(it)) }
        val monthDone = dailyTallies.sumOf { it.done }
        val monthScheduled = dailyTallies.sumOf { it.scheduled }

        val firstTracked = evaluators.minOfOrNull { it.trackingStart } ?: today
        val allDates = generateSequence(firstTracked) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()

        // Average over the days of this month that were actually tracked, not the ones still ahead
        val trackedDays = monthDates.count { !it.isAfter(today) && !it.isBefore(firstTracked) }

        CalendarComputedStats(
            monthlyRate = CompletionTally(monthDone, monthScheduled).rate,
            overallRate = CompletionTally.of(evaluators, allDates).rate,
            bestStreak = evaluators.maxOfOrNull { StreakCalculator.calculateBestStreak(it, today) } ?: 0,
            perfectDays = dailyTallies.count { it.scheduled > 0 && it.done == it.scheduled },
            habitsDone = monthDone,
            dailyAverage = monthDone.toDouble() / maxOf(1, trackedDays)
        )
    }

    val accent = selectedHabit?.color?.color ?: CobaltBlue

    Column(modifier = Modifier.fillMaxSize().background(PageGround)) {
        ScreenHeader("Calendar") {
            if (YearMonth.from(today) != currentMonth || selectedDay != today) {
                AppIconButton(Icons.Rounded.Today, "Back to today", tint = CobaltBlue, onClick = {
                    currentMonth = YearMonth.from(today)
                    selectedDay = today
                })
            }
        }

        if (habits.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Your history starts here",
                    message = "Every day you check in is marked on this calendar.",
                    actionLabel = "Add a habit",
                    onAction = onOpenAdd
                )
            }
            return@Column
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalendarScope.entries.forEach { option ->
                    FormChip(
                        label = option.label,
                        selected = selectedHabit == null && scopeFilter == option,
                        background = CardSurface,
                        onClick = {
                            scopeFilter = option
                            selectedHabitId = null
                        }
                    )
                }
                habits.forEach { habit ->
                    FormChip(
                        label = habit.title,
                        selected = selectedHabit?.id == habit.id,
                        background = CardSurface,
                        selectedColor = habit.color.color,
                        onClick = { selectedHabitId = habit.id }
                    )
                }
            }

            AppCard(modifier = Modifier.padding(horizontal = ScreenPadding), padding = 10.dp) {
                PeriodStepper(
                    label = currentMonth.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                    onPrevious = { currentMonth = currentMonth.minusMonths(1) },
                    onNext = { currentMonth = currentMonth.plusMonths(1) },
                    canGoNext = currentMonth < YearMonth.from(today)
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
                    weekdayInitials().forEach {
                        Text(it, style = AppType.Caption, color = MutedText, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                val leadingEmptyDays = currentMonth.atDay(1).dayOfWeek.value - 1
                val cells = List(leadingEmptyDays) { null } + (1..daysInMonth).map { currentMonth.atDay(it) }
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { date ->
                            if (date == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                MonthDay(
                                    date = date,
                                    tally = CompletionTally.of(evaluators, listOf(date)),
                                    isSelected = date == selectedDay,
                                    isToday = date == today,
                                    isFuture = date.isAfter(today),
                                    color = accent,
                                    onClick = { selectedDay = date },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (week.size < 7) Spacer(Modifier.weight((7 - week.size).toFloat()))
                    }
                }
            }

            DayList(
                title = if (selectedDay == today) "Today" else selectedDay.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", locale)),
                days = evaluators.map { it.habit to it.statusOn(selectedDay) }.filter { it.second != DayStatus.NOT_SCHEDULED },
                isFuture = selectedDay.isAfter(today),
                modifier = Modifier.padding(horizontal = ScreenPadding)
            )

            AppCard(modifier = Modifier.padding(horizontal = ScreenPadding), spacing = 16.dp) {
                SectionTitle(currentMonth.format(DateTimeFormatter.ofPattern("LLLL", locale)))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCell(percent(stats.monthlyRate), "Completed", Modifier.weight(1f))
                    StatCell("${stats.habitsDone}", "Check-ins", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCell("${stats.perfectDays}", "Perfect days", Modifier.weight(1f))
                    StatCell(String.format(locale, "%.1f", stats.dailyAverage), "A day on average", Modifier.weight(1f))
                }
                RowDivider(startInset = 0.dp)
                SectionTitle("All time")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCell(percent(stats.overallRate), "Completed", Modifier.weight(1f))
                    StatCell(dayCount(stats.bestStreak), "Best streak", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MonthDay(
    date: LocalDate,
    tally: CompletionTally,
    isSelected: Boolean,
    isToday: Boolean,
    isFuture: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val rate = tally.rate.toFloat()
    val isPerfect = tally.scheduled > 0 && tally.done == tally.scheduled
    val spoken = date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())) +
        if (tally.scheduled > 0) ", ${tally.done} of ${tally.scheduled} done" else ""
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) color.copy(alpha = 0.14f) else Color.Transparent)
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center
    ) {
        ProgressRing(
            progress = if (isPerfect) 0f else rate,
            color = color,
            track = if (tally.scheduled > 0 && !isPerfect) TrackSurface else Color.Transparent,
            size = 38.dp,
            strokeWidth = 3.dp
        ) {
            if (isPerfect) Box(Modifier.size(36.dp).clip(CircleShape).background(color))
            Text(
                text = "${date.dayOfMonth}",
                style = AppType.LabelStrong,
                color = when {
                    isPerfect -> Color.White
                    isToday -> color
                    isFuture -> MutedText
                    else -> PrimaryText
                },
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun DayList(title: String, days: List<Pair<Habit, DayStatus>>, isFuture: Boolean, modifier: Modifier) {
    AppCard(modifier = modifier, padding = 0.dp) {
        SectionTitle(title, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)) {
            if (days.isNotEmpty()) {
                Text(
                    "${days.count { it.second == DayStatus.COMPLETED }} of ${days.count { it.second.isCounted }}",
                    style = AppType.Label,
                    color = MutedText
                )
            }
        }
        if (days.isEmpty()) {
            Text(
                text = if (isFuture) "This day hasn't started yet." else "No habits were due on this day.",
                style = AppType.Label,
                color = SecondaryText,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            )
        }
        days.forEach { (habit, status) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HabitIconTile(habit, size = 36.dp)
                Text(
                    habit.title,
                    style = AppType.BodyStrong,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val (label, icon, tint) = when (status) {
                    DayStatus.COMPLETED -> Triple(if (habit.habitType == HabitType.QUIT) "On track" else "Done", Icons.Rounded.CheckCircle, habit.color.color)
                    DayStatus.SLIPPED -> Triple("Slipped", Icons.Rounded.Cancel, NegativeRed)
                    DayStatus.SKIPPED -> Triple("Skipped", Icons.Rounded.RemoveCircle, MutedText)
                    else -> Triple("Not done", Icons.Rounded.RadioButtonUnchecked, MutedText)
                }
                Text(label, style = AppType.Label, color = if (status == DayStatus.SLIPPED) NegativeRed else SecondaryText)
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        if (days.isNotEmpty()) Spacer(Modifier.height(8.dp))
    }
}

private data class CalendarComputedStats(
    val monthlyRate: Double,
    val overallRate: Double,
    val bestStreak: Int,
    val perfectDays: Int,
    val habitsDone: Int,
    val dailyAverage: Double
)
