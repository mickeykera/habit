package com.habittracker.app.ui.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.habittracker.app.data.Habit
import com.habittracker.app.domain.CompletionTally
import com.habittracker.app.domain.DayStatus
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.HabitDayEvaluator
import com.habittracker.app.domain.HabitHistory
import com.habittracker.app.domain.HabitMilestone
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PositiveGreen
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.EmptyState
import com.habittracker.app.ui.components.HabitIconTile
import com.habittracker.app.ui.components.HeatGrid
import com.habittracker.app.ui.components.IconTile
import com.habittracker.app.ui.components.NavRow
import com.habittracker.app.ui.components.PeriodStepper
import com.habittracker.app.ui.components.ProTag
import com.habittracker.app.ui.components.ProgressBar
import com.habittracker.app.ui.components.RateBars
import com.habittracker.app.ui.components.ScreenHeader
import com.habittracker.app.ui.components.ScreenPadding
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.SegmentedControl
import com.habittracker.app.ui.components.dayColor
import com.habittracker.app.ui.components.dayCount
import com.habittracker.app.ui.components.percent
import com.habittracker.app.ui.components.statusWeeks
import com.habittracker.app.ui.components.weekdayInitials
import com.habittracker.app.ui.today.FormPanel
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlinx.coroutines.flow.filter

enum class ReportTab(val label: String) { WEEKLY("Week"), MONTHLY("Month"), YEARLY("Year") }

/** How many weeks the trend card looks back. */
private const val TREND_WEEKS = 8L

@Composable
fun ReportScreen(
    history: HabitHistory,
    isSubscribed: Boolean = false,
    onOpenPaywall: () -> Unit = {}
) {
    val today = history.today
    val thisWeek = today.minusDays((today.dayOfWeek.value - 1).toLong())
    var selectedTab by remember { mutableStateOf(ReportTab.WEEKLY) }
    var weekStart by remember { mutableStateOf(thisWeek) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var year by remember { mutableIntStateOf(today.year) }

    val habits = history.habits
    val evaluators = history.days
    val locale = Locale.getDefault()

    Column(modifier = Modifier.fillMaxSize().background(PageGround)) {
        ScreenHeader("Report")
        SegmentedControl(
            options = ReportTab.entries,
            selected = selectedTab,
            label = { it.label },
            onSelect = { selectedTab = it },
            locked = { it == ReportTab.YEARLY && !isSubscribed },
            modifier = Modifier.padding(horizontal = ScreenPadding)
        )

        if (habits.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Rounded.BarChart,
                    title = "Nothing to report yet",
                    message = "Add a habit and check in for a few days to see how you are doing."
                )
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = ScreenPadding, end = ScreenPadding, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (selectedTab) {
                ReportTab.WEEKLY -> {
                    val dates = (0L..6L).map { weekStart.plusDays(it) }
                    val weekEnd = dates.last()
                    val dayMonth = DateTimeFormatter.ofPattern("MMM d", locale)
                    PeriodStepper(
                        label = if (weekStart == thisWeek) "This week" else "${weekStart.format(dayMonth)} – ${weekEnd.format(dayMonth)}",
                        onPrevious = { weekStart = weekStart.minusWeeks(1) },
                        onNext = { weekStart = weekStart.plusWeeks(1) },
                        canGoNext = weekStart < thisWeek
                    )

                    val tallies = dates.map { CompletionTally.of(evaluators, listOf(it)) }
                    // A day with nothing completed is never the "best" one
                    val bestIndex = tallies.indices.filter { tallies[it].done > 0 }.maxByOrNull { tallies[it].rate }
                    SummaryCard(
                        tally = CompletionTally(tallies.sumOf { it.done }, tallies.sumOf { it.scheduled }),
                        rates = tallies.map { it.rate.toFloat() },
                        labels = weekdayInitials(),
                        best = bestIndex,
                        bestText = bestIndex?.let {
                            "Best day: ${dates[it].dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale)}, ${percent(tallies[it].rate)}"
                        }
                    )

                    WeekByHabit(evaluators, dates)

                    TrendsCard(evaluators, weekStart, isSubscribed, onOpenPaywall)
                    StrengthCard(evaluators, today)
                    MilestonesCard(remember(history) { StreakCalculator.computeMilestones(history) })
                }

                ReportTab.MONTHLY -> {
                    PeriodStepper(
                        label = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                        onPrevious = { month = month.minusMonths(1) },
                        onNext = { month = month.plusMonths(1) },
                        canGoNext = month < YearMonth.from(today)
                    )
                    val dates = (1..month.lengthOfMonth()).map { month.atDay(it) }
                    // Days 29-31 get their own bar instead of being dropped
                    val parts = dates.chunked(7)
                    SummaryCard(
                        tally = CompletionTally.of(evaluators, dates),
                        rates = parts.map { CompletionTally.of(evaluators, it).rate.toFloat() },
                        labels = parts.map {
                            if (it.size == 1) "${it.first().dayOfMonth}" else "${it.first().dayOfMonth}–${it.last().dayOfMonth}"
                        }
                    )
                    evaluators.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { MonthCard(it, dates, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                ReportTab.YEARLY -> if (!isSubscribed) {
                    AppCard(modifier = Modifier.padding(top = 10.dp), padding = 0.dp) {
                        EmptyState(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "See your whole year",
                            message = "Every check-in of the year on one page, month by month and habit by habit. Part of HabitTracker Pro.",
                            actionLabel = "See Pro",
                            onAction = onOpenPaywall
                        )
                    }
                } else {
                    PeriodStepper(
                        label = "$year",
                        onPrevious = { year -= 1 },
                        onNext = { year += 1 },
                        canGoNext = year < today.year
                    )
                    val tallies = remember(evaluators, year) {
                        (1..12).map { number ->
                            val ym = YearMonth.of(year, number)
                            CompletionTally.of(evaluators, (1..ym.lengthOfMonth()).map { ym.atDay(it) })
                        }
                    }
                    SummaryCard(
                        tally = CompletionTally(tallies.sumOf { it.done }, tallies.sumOf { it.scheduled }),
                        rates = tallies.map { it.rate.toFloat() },
                        labels = Month.entries.map { it.getDisplayName(JavaTextStyle.NARROW_STANDALONE, locale) }
                    )
                    evaluators.forEach { YearCard(it, year) }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(tally: CompletionTally, rates: List<Float>, labels: List<String>, best: Int? = null, bestText: String? = null) {
    AppCard(spacing = 16.dp) {
        Column {
            Text(percent(tally.rate), style = AppType.Figure, color = PrimaryText)
            Text(
                text = if (tally.scheduled == 0) "No check-ins were due" else "${tally.done} of ${tally.scheduled} check-ins done",
                style = AppType.Label,
                color = SecondaryText
            )
        }
        RateBars(
            rates = rates,
            labels = labels,
            color = CobaltBlue,
            highlighted = best,
            description = labels.zip(rates).joinToString { (label, rate) -> "$label ${percent(rate.toDouble())}" }
        )
        if (bestText != null) Text(bestText, style = AppType.Label, color = SecondaryText)
    }
}

@Composable
private fun HabitHeading(habit: Habit, trailing: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HabitIconTile(habit, size = 30.dp)
        Text(
            habit.title,
            style = AppType.BodyStrong,
            color = PrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(trailing, style = AppType.LabelStrong, color = SecondaryText)
    }
}

@Composable
private fun WeekByHabit(evaluators: List<HabitDayEvaluator>, dates: List<LocalDate>) {
    AppCard(spacing = 16.dp) {
        SectionTitle("By habit")
        evaluators.forEach { days ->
            val tally = CompletionTally.of(listOf(days), dates)
            val color = days.habit.color.color
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HabitHeading(days.habit, if (tally.scheduled > 0) percent(tally.rate) else "Not due")
                Row(
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "${tally.done} of ${tally.scheduled} days done" },
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dates.zip(weekdayInitials()).forEach { (date, initial) ->
                        val status = days.statusOn(date)
                        val isStrong = status == DayStatus.COMPLETED || status == DayStatus.SLIPPED
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(dayColor(status, color)),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isStrong -> Icon(
                                    if (status == DayStatus.COMPLETED) Icons.Rounded.Check else Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                else -> Text(initial, style = AppType.Caption, color = MutedText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendsCard(
    evaluators: List<HabitDayEvaluator>,
    weekStart: LocalDate,
    isSubscribed: Boolean,
    onOpenPaywall: () -> Unit
) {
    if (!isSubscribed) {
        FormPanel {
            NavRow(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                title = "Trends",
                hint = "How each habit changed over $TREND_WEEKS weeks",
                onClick = onOpenPaywall,
                trailing = { ProTag() }
            )
        }
        return
    }
    AppCard(spacing = 18.dp) {
        SectionTitle("Last $TREND_WEEKS weeks")
        evaluators.forEach { days ->
            val rates = (TREND_WEEKS - 1 downTo 0L).map { back ->
                val monday = weekStart.minusWeeks(back)
                CompletionTally.of(listOf(days), (0L..6L).map { monday.plusDays(it) }).rate.toFloat()
            }
            val streak = StreakCalculator.calculateStreak(days, weekStart.plusDays(6))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HabitHeading(days.habit, if (streak > 0) "$streak-day streak" else "No streak")
                RateBars(
                    rates = rates,
                    labels = emptyList(),
                    color = days.habit.color.color,
                    height = 44.dp,
                    description = "Weekly completion: " + rates.joinToString { percent(it.toDouble()) }
                )
            }
        }
    }
}

@Composable
private fun StrengthCard(evaluators: List<HabitDayEvaluator>, today: LocalDate) {
    AppCard(spacing = 16.dp) {
        Column {
            SectionTitle("Habit strength")
            Text("Grows with every check-in, drops slowly when you miss one", style = AppType.Label, color = SecondaryText)
        }
        evaluators.forEach { days ->
            val habit = days.habit
            val strength = remember(days, today) { StreakCalculator.calculateStrength(days, today) }
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HabitHeading(habit, "$strength%")
                ProgressBar(strength / 100f, habit.color.color)
            }
        }
    }
}

@Composable
private fun MilestonesCard(milestones: List<HabitMilestone>) {
    AppCard(spacing = 14.dp) {
        SectionTitle("Milestones") {
            Text("${milestones.count { it.isUnlocked }} of ${milestones.size}", style = AppType.Label, color = MutedText)
        }
        milestones.forEach { milestone ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconTile(
                    icon = if (milestone.isUnlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                    tint = if (milestone.isUnlocked) HabitColor.AMBER.color else MutedText,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(milestone.title, style = AppType.BodyStrong, color = if (milestone.isUnlocked) PrimaryText else SecondaryText)
                    Text(milestone.subtitle, style = AppType.Label, color = MutedText)
                }
                if (milestone.isUnlocked) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Reached", tint = PositiveGreen, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun MonthCard(days: HabitDayEvaluator, dates: List<LocalDate>, modifier: Modifier) {
    val tally = CompletionTally.of(listOf(days), dates)
    val color = days.habit.color.color
    val lead = dates.first().dayOfWeek.value - 1
    AppCard(modifier = modifier, padding = 14.dp, spacing = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HabitIconTile(days.habit, size = 28.dp)
            Text(days.habit.title, style = AppType.LabelStrong, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val cells: List<DayStatus?> = List(lead) { null } + dates.map { days.statusOn(it) }
        Column(
            modifier = Modifier.clearAndSetSemantics { contentDescription = "${tally.done} of ${tally.scheduled} days done" },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Always six rows, so cards next to each other are equally tall
            (0 until 6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until 7).forEach { column ->
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(dayColor(cells.getOrNull(row * 7 + column), color))
                        )
                    }
                }
            }
        }
        Text(
            text = if (tally.scheduled > 0) "${percent(tally.rate)}, ${dayCount(tally.done)}" else "Not due",
            style = AppType.Label,
            color = SecondaryText,
            maxLines = 1
        )
    }
}

@Composable
private fun YearCard(days: HabitDayEvaluator, year: Int) {
    val halves = remember(days, year) {
        listOf(
            LocalDate.of(year, 1, 1) to LocalDate.of(year, 6, 30),
            LocalDate.of(year, 7, 1) to LocalDate.of(year, 12, 31)
        ).map { (from, to) -> Triple(from, to, statusWeeks(days, from, to)) }
    }
    val statuses = halves.flatMap { it.third }.flatten().filterNotNull()
    val tally = CompletionTally(done = statuses.count { it == DayStatus.COMPLETED }, scheduled = statuses.count { it.isCounted })
    val locale = Locale.getDefault()

    AppCard(spacing = 12.dp) {
        HabitHeading(days.habit, "${percent(tally.rate)}, ${dayCount(tally.done)}")
        halves.forEach { (from, _, weeks) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    (0L..5L).forEach { offset ->
                        Text(
                            from.plusMonths(offset).month.getDisplayName(JavaTextStyle.SHORT_STANDALONE, locale),
                            style = AppType.Caption,
                            color = MutedText,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HeatGrid(weeks, days.habit.color.color, "Check-ins from ${from.month.getDisplayName(JavaTextStyle.FULL, locale)}")
            }
        }
    }
}
