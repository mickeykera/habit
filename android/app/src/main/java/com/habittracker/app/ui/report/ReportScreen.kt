package com.habittracker.app.ui.report

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.HabitIconResolver
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class ReportTab {
    WEEKLY, MONTHLY, YEARLY
}

private enum class ReportCellState {
    COMPLETED, MISSED, NOT_SCHEDULED
}

@Composable
fun ReportScreen(habitDao: HabitDao) {
    var selectedTab by remember { mutableStateOf(ReportTab.WEEKLY) }
    var selectedWeekStart by remember {
        val today = LocalDate.now()
        val monday = today.minusDays(((today.dayOfWeek.value + 6) % 7).toLong())
        mutableStateOf(monday)
    }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedYear by remember { mutableIntStateOf(LocalDate.now().year) }

    val habits by habitDao.getActiveHabits().collectAsState(initial = emptyList())
    val allLogs by habitDao.getAllLogs().collectAsState(initial = emptyList())
    val logsByHabit = remember(allLogs) { allLogs.groupBy { it.habitId } }
    val completedKeys = remember(allLogs) {
        allLogs.filter { it.isCompleted }.map { it.habitId to it.dateString }.toSet()
    }
    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
    val dayFullNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
    ) {
        // Top Pill Segmented Control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(CircleShape)
                .background(CardSurface)
                .border(1.dp, Hairline, CircleShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            ReportTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.background(CobaltBlue) else Modifier
                        )
                        .clickable { selectedTab = tab }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) CobaltLabel else PrimaryText
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            when (selectedTab) {
                ReportTab.WEEKLY -> {
                    val weekEnd = selectedWeekStart.plusDays(6)
                    val weekDates = (0..6).map { selectedWeekStart.plusDays(it.toLong()) }
                    val fmt = DateTimeFormatter.ofPattern("dd/MM")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedWeekStart = selectedWeekStart.minusWeeks(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = PrimaryText)
                        }
                        Text(
                            text = "< ${selectedWeekStart.format(fmt)} ~ ${weekEnd.format(fmt)} >",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            color = PrimaryText
                        )
                        IconButton(onClick = { selectedWeekStart = selectedWeekStart.plusWeeks(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = PrimaryText)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    var totalScheduled = 0
                    var totalDone = 0
                    var bestDayName = "Monday"
                    var bestDayRate = -1.0

                    weekDates.forEachIndexed { idx, date ->
                        val wk = date.dayOfWeek.value % 7
                        val sched = habits.filter { it.isScheduledOn(wk) }
                        if (sched.isNotEmpty()) {
                            val dateStr = date.toString()
                            val done = sched.count { (it.id to dateStr) in completedKeys }
                            totalScheduled += sched.size
                            totalDone += done
                            val r = done.toDouble() / sched.size
                            if (r > bestDayRate) {
                                bestDayRate = r
                                bestDayName = dayFullNames[idx]
                            }
                        }
                    }
                    val metPercent = if (totalScheduled > 0) ((totalDone.toDouble() / totalScheduled) * 100).roundToInt() else 0
                    val bestDayPercent = (maxOf(0.0, bestDayRate) * 100).roundToInt()
                    val bestStreak = habits.maxOfOrNull { h ->
                        StreakCalculator.calculateStreak(h, weekEnd, logsByHabit[h.id].orEmpty())
                    } ?: 0

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardSurface)
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Habit", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MutedText, modifier = Modifier.weight(1f))
                            dayLabels.forEach { d ->
                                Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                                    Text(d, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MutedText)
                                }
                            }
                            Box(modifier = Modifier.width(38.dp), contentAlignment = Alignment.CenterEnd) {
                                Text("Total", fontSize = 11.sp, color = MutedText)
                            }
                        }

                        if (habits.isEmpty()) {
                            Text("No habits found", fontSize = 13.sp, color = MutedText, modifier = Modifier.padding(vertical = 12.dp))
                        } else {
                            habits.forEach { habit ->
                                var schedCount = 0
                                var doneCount = 0
                                val states = weekDates.map { date ->
                                    val wk = date.dayOfWeek.value % 7
                                    if (!habit.isScheduledOn(wk)) {
                                        ReportCellState.NOT_SCHEDULED
                                    } else {
                                        schedCount++
                                        if ((habit.id to date.toString()) in completedKeys) {
                                            doneCount++
                                            ReportCellState.COMPLETED
                                        } else {
                                            ReportCellState.MISSED
                                        }
                                    }
                                }
                                val rate = if (schedCount > 0) doneCount.toDouble() / schedCount else 0.0

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(habit.title, fontSize = 13.sp, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    states.forEach { state ->
                                        Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                                            when (state) {
                                                ReportCellState.COMPLETED -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(CobaltBlue),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(10.dp))
                                                    }
                                                }
                                                ReportCellState.MISSED -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(PageGround)
                                                            .border(1.dp, Hairline, RoundedCornerShape(4.dp))
                                                    )
                                                }
                                                ReportCellState.NOT_SCHEDULED -> {
                                                    Text("—", fontSize = 12.sp, color = MutedText.copy(alpha = 0.6f))
                                                }
                                            }
                                        }
                                    }

                                    Box(modifier = Modifier.width(38.dp), contentAlignment = Alignment.CenterEnd) {
                                        Text(
                                            text = "${(rate * 100).roundToInt()}%",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (rate >= 0.999 && schedCount > 0) CobaltBlue else SecondaryText
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(CobaltBlue.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("★", fontSize = 10.sp, color = CobaltBlue)
                                }
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Best Day: $bestDayName", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                            }
                            Text("$bestDayPercent% completed", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = CobaltBlue)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Met (%)", value = "$metPercent%")
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Best Day", value = bestDayName.take(2))
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Total Done", value = "$totalDone")
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Best Streak", value = "${bestStreak}d")
                    }
                }

                ReportTab.MONTHLY -> {
                    val monthTitleFmt = remember { DateTimeFormatter.ofPattern("yyyy MMM") }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedMonth = selectedMonth.minusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = PrimaryText)
                        }
                        Text("< ${selectedMonth.format(monthTitleFmt)} >", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                        IconButton(onClick = { selectedMonth = selectedMonth.plusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = PrimaryText)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (habits.isEmpty()) {
                        Text("No active habits", fontSize = 13.sp, color = MutedText)
                    } else {
                        habits.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { habit ->
                                    MiniMonthlyCard(
                                        modifier = Modifier.weight(1f),
                                        habit = habit,
                                        month = selectedMonth,
                                        completedKeys = completedKeys
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }

                ReportTab.YEARLY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedYear -= 1 }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = PrimaryText)
                        }
                        Text("< $selectedYear >", fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = PrimaryText)
                        IconButton(onClick = { selectedYear += 1 }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = PrimaryText)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (habits.isEmpty()) {
                        Text("No active habits", fontSize = 13.sp, color = MutedText)
                    } else {
                        habits.forEach { habit ->
                            YearlyHeatmapCard(
                                habit = habit,
                                year = selectedYear,
                                completedKeys = completedKeys
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiBox(modifier: Modifier = Modifier, title: String, value: String) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CardSurface)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = CobaltBlue)
            Spacer(modifier = Modifier.height(2.dp))
            Text(title, fontSize = 10.sp, color = MutedText)
        }
    }
}

@Composable
private fun MiniMonthlyCard(
    modifier: Modifier = Modifier,
    habit: Habit,
    month: YearMonth,
    completedKeys: Set<Pair<String, String>>
) {
    val daysInMonth = month.lengthOfMonth()
    var scheduledCount = 0
    var completedCount = 0
    val cells = (1..daysInMonth).map { day ->
        val date = month.atDay(day)
        val wk = date.dayOfWeek.value % 7
        val isSched = habit.isScheduledOn(wk)
        val isDone = (habit.id to date.toString()) in completedKeys
        if (isSched) {
            scheduledCount++
            if (isDone) completedCount++
        }
        Triple(isDone, isSched, day)
    }
    val rate = if (scheduledCount > 0) completedCount.toDouble() / scheduledCount else 0.0
    val isPerfect = scheduledCount > 0 && rate >= 0.999

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CardSurface)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(habit.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (isPerfect) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CobaltBlue)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("PERFECT", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = CobaltLabel)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Column {
            cells.chunked(7).forEach { weekRow ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    weekRow.forEach { (isDone, isSched, _) ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        isDone -> CobaltBlue
                                        isSched -> PageGround
                                        else -> Color.Transparent
                                    }
                                )
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${(rate * 100).roundToInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = CobaltBlue)
            Text("${completedCount}d done", fontSize = 11.sp, color = SecondaryText)
        }
    }
}

@Composable
private fun YearlyHeatmapCard(
    habit: Habit,
    year: Int,
    completedKeys: Set<Pair<String, String>>
) {
    val gridStart = remember(year) {
        LocalDate.of(year, 1, 1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    var totalScheduled = 0
    var totalDone = 0
    val grid = (0 until 364).map { offset ->
        val date = gridStart.plusDays(offset.toLong())
        val wk = date.dayOfWeek.value % 7
        val isSched = habit.isScheduledOn(wk)
        val isDone = (habit.id to date.toString()) in completedKeys
        if (isSched) {
            totalScheduled++
            if (isDone) totalDone++
        }
        isSched && isDone
    }
    val rate = if (totalScheduled > 0) totalDone.toDouble() / totalScheduled else 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardSurface)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Star, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(habit.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
            }
            Text(
                text = "${String.format("%.1f", rate * 100)}% · ${totalDone}D",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = CobaltBlue
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            for (w in 0 until 52) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (d in 0 until 7) {
                        val filled = grid[w * 7 + d]
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(if (filled) CobaltBlue else PageGround)
                        )
                    }
                }
            }
        }
    }
}
