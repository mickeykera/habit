package com.habittracker.app.ui.calendar

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.StreakCalculator
import java.time.Instant
import java.time.ZoneId
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.CalendarCalmIllustration
import com.habittracker.app.ui.components.HabitIconResolver
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun CalendarScreen(
    habitDao: HabitDao,
    onOpenAdd: () -> Unit = {}
) {
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDay by remember { mutableStateOf(LocalDate.now()) }
    var selectedHabitId by remember { mutableStateOf<String?>(null) }
    var isShowingOverallRate by remember { mutableStateOf(false) }
    var showScopeMenu by remember { mutableStateOf(false) }
    var scopeFilter by remember { mutableStateOf("Overall") }

    val habits by habitDao.getActiveHabits().collectAsState(initial = emptyList())
    val allLogs by habitDao.getAllLogs().collectAsState(initial = emptyList())
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MM/yyyy") }
    val dayNames = listOf("M", "T", "W", "T", "F", "S", "S")

    val daysInMonth = currentMonth.lengthOfMonth()
    val firstDayOfMonth = currentMonth.atDay(1)
    val leadingEmptyDays = (firstDayOfMonth.dayOfWeek.value + 6) % 7 // Monday = 0

    val filteredHabits = remember(habits, selectedHabitId, scopeFilter) {
        habits.filter { habit ->
            if (selectedHabitId != null) {
                habit.id == selectedHabitId
            } else {
                when (scopeFilter) {
                    "Build Only" -> habit.habitType == HabitType.BUILD
                    "Quit Only" -> habit.habitType == HabitType.QUIT
                    else -> true
                }
            }
        }
    }

    val logsByHabit = remember(allLogs) { allLogs.groupBy { it.habitId } }
    val logsByHabitDate = remember(allLogs) {
        allLogs.associateBy { it.habitId to it.dateString }
    }
    val today = remember { LocalDate.now() }

    fun isCompletedOnDate(habit: Habit, date: LocalDate): Boolean {
        val log = logsByHabitDate[habit.id to date.toString()]
        if (habit.habitType == HabitType.QUIT) {
            if (log?.isSlip == true) return false
            val createdDate = Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
            if (date.isBefore(createdDate) && log == null) return false
            if (date.isAfter(today)) return false
            return true
        }
        return log?.isCompleted == true
    }

    fun hasSlipOnDate(habit: Habit, date: LocalDate): Boolean {
        if (habit.habitType != HabitType.QUIT) return false
        return logsByHabitDate[habit.id to date.toString()]?.isSlip == true
    }

    fun completionRateForDate(date: LocalDate): Double {
        val scheduled = filteredHabits.filter { it.isScheduledOnDate(date) }
        if (scheduled.isEmpty()) return 0.0
        val done = scheduled.count { isCompletedOnDate(it, date) }
        return done.toDouble() / scheduled.size
    }

    val stats = remember(filteredHabits, allLogs, currentMonth) {
        var totalScheduled = 0
        var totalDone = 0
        var perfectDays = 0

        for (dayNum in 1..daysInMonth) {
            val date = currentMonth.atDay(dayNum)
            val scheduled = filteredHabits.filter { it.isScheduledOnDate(date) }
            if (scheduled.isNotEmpty()) {
                totalScheduled += scheduled.size
                val done = scheduled.count { isCompletedOnDate(it, date) }
                totalDone += done
                if (done == scheduled.size) perfectDays++
            }
        }

        val monthlyRate = if (totalScheduled > 0) totalDone.toDouble() / totalScheduled else 0.0
        val filteredIds = filteredHabits.map { it.id }.toSet()
        val relevantLogs = allLogs.filter { it.habitId in filteredIds }
        val overallDone = relevantLogs.count { log ->
            val h = filteredHabits.firstOrNull { it.id == log.habitId }
            if (h?.habitType == HabitType.QUIT) !log.isSlip else log.isCompleted
        }
        val overallRate = if (relevantLogs.isEmpty()) monthlyRate else overallDone.toDouble() / relevantLogs.size
        val bestStreak = filteredHabits.maxOfOrNull { h ->
            StreakCalculator.calculateStreak(h, LocalDate.now(), logsByHabit[h.id].orEmpty())
        } ?: 0
        val dailyAverage = totalDone.toDouble() / maxOf(1, daysInMonth)

        CalendarComputedStats(
            monthlyRate = monthlyRate,
            overallRate = overallRate,
            bestStreak = bestStreak,
            perfectDays = perfectDays,
            habitsDone = totalDone,
            dailyAverage = dailyAverage
        )
    }

    val completedHabitsForSelectedDay = remember(filteredHabits, logsByHabitDate, selectedDay) {
        filteredHabits.filter { habit ->
            habit.isScheduledOnDate(selectedDay) && isCompletedOnDate(habit, selectedDay)
        }
    }
    val slippedHabitsForSelectedDay = remember(filteredHabits, logsByHabitDate, selectedDay) {
        filteredHabits.filter { habit -> hasSlipOnDate(habit, selectedDay) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CardSurface)
                    .border(1.dp, Hairline, CircleShape)
                    .clickable { showScopeMenu = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = PrimaryText, modifier = Modifier.size(16.dp))

                DropdownMenu(expanded = showScopeMenu, onDismissRequest = { showScopeMenu = false }) {
                    listOf("Overall", "Build Only", "Quit Only").forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt) },
                            onClick = {
                                scopeFilter = opt
                                selectedHabitId = null
                                showScopeMenu = false
                            }
                        )
                    }
                }
            }

            Box {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CardSurface)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable { showScopeMenu = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedHabitId != null) (habits.find { it.id == selectedHabitId }?.title ?: "Habit") else scopeFilter,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = PrimaryText
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = MutedText, modifier = Modifier.size(14.dp))
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CardSurface)
                    .border(1.dp, Hairline, CircleShape)
                    .clickable { onOpenAdd() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add", tint = CobaltBlue, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Habit Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isAllSelected = selectedHabitId == null
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (isAllSelected) {
                            Modifier.background(CobaltBlue)
                        } else {
                            Modifier
                                .background(CardSurface)
                                .border(1.dp, Hairline, CircleShape)
                        }
                    )
                    .clickable { selectedHabitId = null }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "All",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isAllSelected) CobaltLabel else PrimaryText
                )
            }

            habits.forEach { habit ->
                val isSel = selectedHabitId == habit.id
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(
                            if (isSel) {
                                Modifier.background(CobaltBlue)
                            } else {
                                Modifier
                                    .background(CardSurface)
                                    .border(1.dp, Hairline, CircleShape)
                            }
                        )
                        .clickable { selectedHabitId = habit.id }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = habit.title,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSel) CobaltLabel else PrimaryText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Monthly Calendar Card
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
                IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = PrimaryText)
                }
                Text(
                    text = currentMonth.format(monthFormatter),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = PrimaryText
                )
                IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = PrimaryText)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                dayNames.forEach {
                    Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MutedText)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val totalCells = leadingEmptyDays + daysInMonth
            val rows = (totalCells + 6) / 7

            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        if (cellIndex in leadingEmptyDays until leadingEmptyDays + daysInMonth) {
                            val dayNum = cellIndex - leadingEmptyDays + 1
                            val date = currentMonth.atDay(dayNum)
                            val isSel = selectedDay == date
                            val isToday = date == LocalDate.now()
                            val rate = completionRateForDate(date)
                            val isDone = rate >= 0.001
                            val isPerfect = rate >= 0.999

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable { selectedDay = date }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (isDone) {
                                                val fillColor = if (isPerfect) {
                                                    CobaltBlue
                                                } else {
                                                    CobaltBlue.copy(alpha = (0.20f + rate.toFloat() * 0.6f).coerceIn(0.2f, 0.85f))
                                                }
                                                Modifier.background(fillColor)
                                            } else {
                                                Modifier.background(PageGround)
                                            }
                                        )
                                        .then(
                                            when {
                                                isSel -> Modifier.border(2.dp, CobaltBlue, CircleShape)
                                                isToday -> Modifier.border(1.dp, CobaltBlue.copy(alpha = 0.5f), CircleShape)
                                                else -> Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = when {
                                            isPerfect || rate >= 0.6 -> CobaltLabel
                                            isDone -> CobaltBlue
                                            else -> PrimaryText
                                        }
                                    )
                                }
                                if (isToday) {
                                    Box(
                                        modifier = Modifier
                                            .size(3.dp)
                                            .clip(CircleShape)
                                            .background(CobaltBlue)
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.size(32.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Stats Summary Card
        val displayedRate = (if (isShowingOverallRate) stats.overallRate else stats.monthlyRate).toFloat().coerceIn(0f, 1f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CardSurface)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(110.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Hairline,
                        style = Stroke(width = 8.dp.toPx())
                    )
                    drawArc(
                        color = CobaltBlue,
                        startAngle = -90f,
                        sweepAngle = displayedRate * 360f,
                        useCenter = false,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(displayedRate * 100).roundToInt()}%",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CobaltBlue
                        )
                        Text(
                            text = if (isShowingOverallRate) "Overall Rate" else "Monthly Rate",
                            fontSize = 9.sp,
                            color = MutedText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Hairline, CircleShape)
                    .clickable { isShowingOverallRate = !isShowingOverallRate }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = SecondaryText, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = if (isShowingOverallRate) "Show Monthly" else "Show Overall",
                    fontSize = 11.sp,
                    color = SecondaryText
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(modifier = Modifier.weight(1f), title = "Best Streaks", value = "${stats.bestStreak} Day")
                KpiCard(modifier = Modifier.weight(1f), title = "Perfect Days", value = "${stats.perfectDays} Day")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(modifier = Modifier.weight(1f), title = "Habits Done", value = "${stats.habitsDone}")
                KpiCard(modifier = Modifier.weight(1f), title = "Daily Average", value = String.format("%.1f", stats.dailyAverage))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Done Today Card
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
                Text("Done Today", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                Text("${completedHabitsForSelectedDay.size} completed", fontSize = 12.sp, color = MutedText)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (completedHabitsForSelectedDay.isEmpty() && slippedHabitsForSelectedDay.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CalendarCalmIllustration(size = 52.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No habits data for this date",
                        fontSize = 13.sp,
                        color = MutedText
                    )
                }
            } else {
                completedHabitsForSelectedDay.forEach { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(PageGround),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(12.dp))
                        }
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = if (habit.habitType == HabitType.QUIT) "${habit.title} (Clean)" else habit.title,
                            fontSize = 14.sp,
                            color = PrimaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(CobaltBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(11.dp))
                        }
                    }
                }
                slippedHabitsForSelectedDay.forEach { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(12.dp))
                        }
                        Spacer(modifier = Modifier.size(10.dp))
                        Text("${habit.title} (Slipped)", fontSize = 14.sp, color = Color(0xFFDC2626), modifier = Modifier.weight(1f))
                        Text("✕", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                    }
                }
            }
        }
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

@Composable
private fun KpiCard(modifier: Modifier = Modifier, title: String, value: String) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .padding(10.dp)
    ) {
        Column {
            Text(title, fontSize = 11.sp, color = MutedText)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, color = PrimaryText)
        }
    }
}
