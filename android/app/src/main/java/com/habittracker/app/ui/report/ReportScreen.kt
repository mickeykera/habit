package com.habittracker.app.ui.report

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.ElectricBlueBright
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.InverseText
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NavyElevated
import com.habittracker.app.theme.NavySurface
import com.habittracker.app.theme.NavyTrack
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppMotion
import com.habittracker.app.ui.components.rememberReducedMotion
import com.habittracker.app.ui.components.HabitIconResolver
import com.habittracker.app.ui.components.HairlineDivider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class ReportTab {
    WEEKLY, MONTHLY, YEARLY
}

private enum class ReportCellState {
    COMPLETED, SLIPPED, MISSED, NOT_SCHEDULED
}

private fun evaluateDayState(
    habit: Habit,
    date: LocalDate,
    logsByHabitDate: Map<Pair<String, String>, HabitLog>
): ReportCellState {
    if (!habit.isScheduledOnDate(date)) return ReportCellState.NOT_SCHEDULED
    val createdDate = Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
    val log = logsByHabitDate[habit.id to date.toString()]
    return if (habit.habitType == HabitType.QUIT) {
        when {
            log?.isSlip == true -> ReportCellState.SLIPPED
            date.isBefore(createdDate) && log == null -> ReportCellState.NOT_SCHEDULED
            date.isAfter(LocalDate.now()) -> ReportCellState.NOT_SCHEDULED
            else -> ReportCellState.COMPLETED
        }
    } else {
        if (log?.isCompleted == true) ReportCellState.COMPLETED else ReportCellState.MISSED
    }
}

@Composable
fun ReportScreen(
    habitDao: HabitDao,
    isSubscribed: Boolean = false,
    onOpenPaywall: () -> Unit = {}
) {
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
    val logsByHabitDate = remember(allLogs) {
        allLogs.associateBy { it.habitId to it.dateString }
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
                val label = when {
                    tab == ReportTab.YEARLY && !isSubscribed -> "Yearly · Pro"
                    else -> tab.name.lowercase().replaceFirstChar { it.uppercase() }
                }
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
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) CobaltLabel else PrimaryText,
                        maxLines = 1
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                ReportTab.WEEKLY -> {
                    val weekEnd = selectedWeekStart.plusDays(6)
                    val weekDates = (0..6).map { selectedWeekStart.plusDays(it.toLong()) }
                    val fmt = DateTimeFormatter.ofPattern("dd/MM")

                    DateRangeNavHeader(
                        label = "${selectedWeekStart.format(fmt)}  –  ${weekEnd.format(fmt)}",
                        onPrev = { selectedWeekStart = selectedWeekStart.minusWeeks(1) },
                        onNext = { selectedWeekStart = selectedWeekStart.plusWeeks(1) }
                    )

                    var totalScheduled = 0
                    var totalDone = 0
                    var bestDayName = "Monday"
                    var bestDayRate = -1.0
                    val dailyRates = weekDates.mapIndexed { idx, date ->
                        var daySched = 0
                        var dayDone = 0
                        habits.forEach { habit ->
                            when (evaluateDayState(habit, date, logsByHabitDate)) {
                                ReportCellState.COMPLETED -> {
                                    daySched++
                                    dayDone++
                                }
                                ReportCellState.SLIPPED, ReportCellState.MISSED -> {
                                    daySched++
                                }
                                ReportCellState.NOT_SCHEDULED -> {}
                            }
                        }
                        totalScheduled += daySched
                        totalDone += dayDone
                        val r = if (daySched > 0) dayDone.toDouble() / daySched else 0.0
                        if (daySched > 0 && r > bestDayRate) {
                            bestDayRate = r
                            bestDayName = dayFullNames[idx]
                        }
                        r.toFloat()
                    }
                    val metPercent = if (totalScheduled > 0) ((totalDone.toDouble() / totalScheduled) * 100).roundToInt() else 0
                    val bestDayPercent = (maxOf(0.0, bestDayRate) * 100).roundToInt()
                    val bestStreak = habits.maxOfOrNull { h ->
                        StreakCalculator.calculateStreak(h, weekEnd, logsByHabit[h.id].orEmpty())
                    } ?: 0

                    SummaryHeroCard(
                        eyebrow = "WEEKLY SUMMARY",
                        percent = metPercent,
                        subtitle = "$totalDone of $totalScheduled check-ins completed",
                        dailyBars = dailyRates,
                        barLabels = dayLabels
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardSurface)
                            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Habit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MutedText, modifier = Modifier.weight(1f))
                            dayLabels.forEach { d ->
                                Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                                    Text(d, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MutedText)
                                }
                            }
                            Box(modifier = Modifier.width(40.dp), contentAlignment = Alignment.CenterEnd) {
                                Text("Rate", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MutedText)
                            }
                        }

                        if (habits.isEmpty()) {
                            Text("No habits found", fontSize = 13.sp, color = MutedText, modifier = Modifier.padding(vertical = 12.dp))
                        } else {
                            habits.forEachIndexed { idx, habit ->
                                if (idx > 0) HairlineDivider()
                                var schedCount = 0
                                var doneCount = 0
                                val states = weekDates.map { date ->
                                    val st = evaluateDayState(habit, date, logsByHabitDate)
                                    if (st != ReportCellState.NOT_SCHEDULED) {
                                        schedCount++
                                        if (st == ReportCellState.COMPLETED) doneCount++
                                    }
                                    st
                                }
                                val rate = if (schedCount > 0) doneCount.toDouble() / schedCount else 0.0

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        val emoji = HabitIconResolver.customEmoji(habit.customIcon)
                                        if (emoji != null) {
                                            Text(emoji, fontSize = 13.sp)
                                        } else {
                                            Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(13.dp))
                                        }
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(habit.title, fontSize = 13.sp, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    states.forEach { state ->
                                        Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                                            when (state) {
                                                ReportCellState.COMPLETED -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(17.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(CobaltBlue),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(10.dp))
                                                    }
                                                }
                                                ReportCellState.SLIPPED -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(17.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(NegativeRed),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(10.dp))
                                                    }
                                                }
                                                ReportCellState.MISSED -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(17.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(PageGround)
                                                            .border(1.dp, Hairline, RoundedCornerShape(4.dp))
                                                    )
                                                }
                                                ReportCellState.NOT_SCHEDULED -> {
                                                    Text("—", fontSize = 12.sp, color = MutedText.copy(alpha = 0.55f))
                                                }
                                            }
                                        }
                                    }

                                    Box(modifier = Modifier.width(40.dp), contentAlignment = Alignment.CenterEnd) {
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
                                .background(PageGround)
                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Best Day · $bestDayName", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                            Text("$bestDayPercent% completed", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = CobaltBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Met (%)", value = "$metPercent%")
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Best Day", value = bestDayName.take(3))
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Total Done", value = "$totalDone")
                        ReportKpiBox(modifier = Modifier.weight(1f), title = "Best Streak", value = "${bestStreak}d")
                    }

                    // Pro More Habit Charts & Habit Reports preview/section
                    HabitReportsBreakdownCard(
                        habits = habits,
                        dates = weekDates,
                        logsByHabitDate = logsByHabitDate,
                        logsByHabit = logsByHabit,
                        isSubscribed = isSubscribed,
                        onOpenPaywall = onOpenPaywall
                    )

                    MilestonesAndStrengthSection(
                        habits = habits,
                        allLogs = allLogs,
                        logsByHabit = logsByHabit
                    )
                }

                ReportTab.MONTHLY -> {
                    val monthTitleFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
                    DateRangeNavHeader(
                        label = selectedMonth.format(monthTitleFmt),
                        onPrev = { selectedMonth = selectedMonth.minusMonths(1) },
                        onNext = { selectedMonth = selectedMonth.plusMonths(1) }
                    )

                    val daysInMonth = selectedMonth.lengthOfMonth()
                    val monthDates = (1..daysInMonth).map { selectedMonth.atDay(it) }
                    var mSched = 0
                    var mDone = 0
                    monthDates.forEach { d ->
                        habits.forEach { h ->
                            when (evaluateDayState(h, d, logsByHabitDate)) {
                                ReportCellState.COMPLETED -> {
                                    mSched++
                                    mDone++
                                }
                                ReportCellState.SLIPPED, ReportCellState.MISSED -> mSched++
                                ReportCellState.NOT_SCHEDULED -> {}
                            }
                        }
                    }
                    val mPct = if (mSched > 0) ((mDone.toDouble() / mSched) * 100).roundToInt() else 0

                    SummaryHeroCard(
                        eyebrow = "MONTHLY OVERVIEW",
                        percent = mPct,
                        subtitle = "$mDone completed check-ins across $daysInMonth days",
                        dailyBars = (0..3).map { weekIdx ->
                            val slice = monthDates.drop(weekIdx * 7).take(7)
                            var ws = 0
                            var wd = 0
                            slice.forEach { d ->
                                habits.forEach { h ->
                                    when (evaluateDayState(h, d, logsByHabitDate)) {
                                        ReportCellState.COMPLETED -> { ws++; wd++ }
                                        ReportCellState.SLIPPED, ReportCellState.MISSED -> ws++
                                        ReportCellState.NOT_SCHEDULED -> {}
                                    }
                                }
                            }
                            if (ws > 0) wd.toFloat() / ws else 0f
                        },
                        barLabels = listOf("W1", "W2", "W3", "W4")
                    )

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
                                        logsByHabitDate = logsByHabitDate
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                ReportTab.YEARLY -> {
                    if (!isSubscribed) {
                        ProLockedFeatureCard(
                            title = "Yearly Chart & Habit Reports",
                            description = "Unlock 52-week contribution heatmaps, annual habit reports, trend line & ring charts, and full-year consistency metrics with HabitTracker Pro.",
                            onUnlock = onOpenPaywall
                        )
                    } else {
                        DateRangeNavHeader(
                            label = "$selectedYear",
                            onPrev = { selectedYear -= 1 },
                            onNext = { selectedYear += 1 }
                        )

                        val yearStart = LocalDate.of(selectedYear, 1, 1)
                        val yearEnd = minOf(LocalDate.of(selectedYear, 12, 31), LocalDate.now())
                        var ySched = 0
                        var yDone = 0
                        val monthlyBars = (1..12).map { m ->
                            val ym = YearMonth.of(selectedYear, m)
                            var ms = 0
                            var md = 0
                            for (d in 1..ym.lengthOfMonth()) {
                                val dt = ym.atDay(d)
                                if (!dt.isAfter(yearEnd)) {
                                    habits.forEach { h ->
                                        when (evaluateDayState(h, dt, logsByHabitDate)) {
                                            ReportCellState.COMPLETED -> { ms++; md++ }
                                            ReportCellState.SLIPPED, ReportCellState.MISSED -> ms++
                                            ReportCellState.NOT_SCHEDULED -> {}
                                        }
                                    }
                                }
                            }
                            ySched += ms
                            yDone += md
                            if (ms > 0) md.toFloat() / ms else 0f
                        }
                        val yPct = if (ySched > 0) ((yDone.toDouble() / ySched) * 100).roundToInt() else 0

                        SummaryHeroCard(
                            eyebrow = "$selectedYear YEAR IN REVIEW",
                            percent = yPct,
                            subtitle = "$yDone total completions across ${habits.size} active habits",
                            dailyBars = monthlyBars,
                            barLabels = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
                        )

                        if (habits.isEmpty()) {
                            Text("No active habits", fontSize = 13.sp, color = MutedText)
                        } else {
                            habits.forEach { habit ->
                                YearlyHeatmapCard(
                                    habit = habit,
                                    year = selectedYear,
                                    logsByHabitDate = logsByHabitDate
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DateRangeNavHeader(
    label: String,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPrev,
            modifier = Modifier.size(34.dp).clip(CircleShape).background(CardSurface)
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = PrimaryText)
        }
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            color = PrimaryText
        )
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(34.dp).clip(CircleShape).background(CardSurface)
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = PrimaryText)
        }
    }
}

@Composable
private fun SummaryHeroCard(
    eyebrow: String,
    percent: Int,
    subtitle: String,
    dailyBars: List<Float>,
    barLabels: List<String>
) {
    val reducedMotion = rememberReducedMotion()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NavySurface)
            .border(1.dp, NavyTrack, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(eyebrow, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElectricBlueBright, letterSpacing = 0.8.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$percent%",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = InverseText
                )
                Text(subtitle, fontSize = 12.sp, color = InverseText.copy(alpha = 0.78f))
            }

            val animatedSweep by animateFloatAsState(
                targetValue = (percent.coerceIn(0, 100) / 100f) * 360f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 120 else 360,
                    easing = AppMotion.UiEaseOut
                ),
                label = "summaryRingSweep"
            )

            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = NavyTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ElectricBlueBright,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "$percent%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = InverseText
                )
            }
        }

        if (dailyBars.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                dailyBars.forEachIndexed { idx, ratio ->
                    val targetHeight = if (ratio > 0f) ratio.coerceIn(0.06f, 1f) else 0.05f
                    val animatedHeight by animateFloatAsState(
                        targetValue = targetHeight,
                        animationSpec = tween(
                            durationMillis = if (reducedMotion) 120 else 340,
                            easing = AppMotion.UiEaseOut
                        ),
                        label = "bar_$idx"
                    )
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(NavyElevated),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animatedHeight)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (ratio > 0f) ElectricBlueBright else NavyTrack)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = barLabels.getOrElse(idx) { "" },
                            fontSize = 10.sp,
                            color = InverseText.copy(alpha = 0.75f),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitReportsBreakdownCard(
    habits: List<Habit>,
    dates: List<LocalDate>,
    logsByHabitDate: Map<Pair<String, String>, HabitLog>,
    logsByHabit: Map<String, List<HabitLog>>,
    isSubscribed: Boolean,
    onOpenPaywall: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.BarChart, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isSubscribed) "Habit Reports & Charts" else "Habit Reports & More Charts · PRO",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryText
                )
            }
            if (!isSubscribed) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!isSubscribed) {
            Text(
                text = "Upgrade to Pro to unlock per-habit trend lines, ring charts, and detailed completion reports.",
                fontSize = 12.sp,
                color = SecondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenPaywall,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                shape = CircleShape
            ) {
                Text("Unlock Habit Reports", color = CobaltLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (habits.isEmpty()) {
            Text("Create habits to generate per-habit reports.", fontSize = 12.sp, color = MutedText)
        } else {
            habits.forEachIndexed { idx, habit ->
                if (idx > 0) HairlineDivider(modifier = Modifier.padding(vertical = 8.dp))
                val points = dates.map { d ->
                    when (evaluateDayState(habit, d, logsByHabitDate)) {
                        ReportCellState.COMPLETED -> 1f
                        ReportCellState.SLIPPED, ReportCellState.MISSED -> 0f
                        ReportCellState.NOT_SCHEDULED -> 0.3f
                    }
                }
                val doneCount = dates.count { evaluateDayState(habit, it, logsByHabitDate) == ReportCellState.COMPLETED }
                val streak = StreakCalculator.calculateStreak(habit, dates.lastOrNull() ?: LocalDate.now(), logsByHabit[habit.id].orEmpty())
                val chartLabel = habit.chartType.replaceFirstChar { it.uppercase() }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(habit.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "$doneCount/${dates.size} days · ${streak}d streak · $chartLabel chart",
                            fontSize = 11.sp,
                            color = MutedText
                        )
                    }

                    // Mini trend line spark chart
                    Canvas(modifier = Modifier.width(72.dp).height(26.dp)) {
                        val path = Path()
                        val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
                        points.forEachIndexed { pIdx, valY ->
                            val x = pIdx * stepX
                            val y = size.height - (valY.coerceIn(0f, 1f) * (size.height - 6.dp.toPx())) - 3.dp.toPx()
                            if (pIdx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path = path, color = CobaltBlue, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProLockedFeatureCard(
    title: String,
    description: String,
    onUnlock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(14.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(CobaltBlue.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            fontSize = 13.sp,
            color = SecondaryText,
            lineHeight = 18.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onUnlock,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
            shape = CircleShape
        ) {
            Text("Unlock with HabitTracker Pro", color = CobaltLabel, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}

@Composable
private fun ReportKpiBox(modifier: Modifier = Modifier, title: String, value: String) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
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
    logsByHabitDate: Map<Pair<String, String>, HabitLog>
) {
    val daysInMonth = month.lengthOfMonth()
    var scheduledCount = 0
    var completedCount = 0
    val cells = (1..daysInMonth).map { day ->
        val date = month.atDay(day)
        val state = evaluateDayState(habit, date, logsByHabitDate)
        if (state != ReportCellState.NOT_SCHEDULED) {
            scheduledCount++
            if (state == ReportCellState.COMPLETED) completedCount++
        }
        state
    }
    val rate = if (scheduledCount > 0) completedCount.toDouble() / scheduledCount else 0.0
    val isPerfect = scheduledCount > 0 && rate >= 0.999

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                val emoji = HabitIconResolver.customEmoji(habit.customIcon)
                if (emoji != null) {
                    Text(emoji, fontSize = 12.sp)
                } else {
                    Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(12.dp))
                }
                Spacer(modifier = Modifier.size(4.dp))
                Text(habit.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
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
                    weekRow.forEach { state ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when (state) {
                                        ReportCellState.COMPLETED -> CobaltBlue
                                        ReportCellState.SLIPPED -> NegativeRed
                                        ReportCellState.MISSED -> PageGround
                                        ReportCellState.NOT_SCHEDULED -> Color.Transparent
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
    logsByHabitDate: Map<Pair<String, String>, HabitLog>
) {
    val gridStart = remember(year) {
        LocalDate.of(year, 1, 1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    var totalScheduled = 0
    var totalDone = 0
    val grid = (0 until 364).map { offset ->
        val date = gridStart.plusDays(offset.toLong())
        val state = evaluateDayState(habit, date, logsByHabitDate)
        if (state != ReportCellState.NOT_SCHEDULED) {
            totalScheduled++
            if (state == ReportCellState.COMPLETED) totalDone++
        }
        state
    }
    val rate = if (totalScheduled > 0) totalDone.toDouble() / totalScheduled else 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val emoji = HabitIconResolver.customEmoji(habit.customIcon)
                if (emoji != null) {
                    Text(emoji, fontSize = 14.sp)
                } else {
                    Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(14.dp))
                }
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
                        val cellState = grid[w * 7 + d]
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(
                                    when (cellState) {
                                        ReportCellState.COMPLETED -> CobaltBlue
                                        ReportCellState.SLIPPED -> NegativeRed
                                        ReportCellState.MISSED, ReportCellState.NOT_SCHEDULED -> PageGround
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestonesAndStrengthSection(
    habits: List<Habit>,
    allLogs: List<HabitLog>,
    logsByHabit: Map<String, List<HabitLog>>
) {
    val today = remember { LocalDate.now() }
    val milestones = remember(habits, allLogs) {
        StreakCalculator.computeMilestones(habits, allLogs, today)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
            Text("Habit Strength & Milestones", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            milestones.forEach { badge ->
                Column(
                    modifier = Modifier
                        .width(122.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (badge.isUnlocked) CobaltBlue.copy(alpha = 0.10f) else PageGround)
                        .border(
                            1.dp,
                            if (badge.isUnlocked) CobaltBlue.copy(alpha = 0.35f) else Hairline,
                            RoundedCornerShape(10.dp)
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (badge.isUnlocked) "★ ${badge.title}" else badge.title,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (badge.isUnlocked) CobaltBlue else MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = badge.subtitle,
                        fontSize = 10.sp,
                        color = SecondaryText,
                        maxLines = 2
                    )
                }
            }
        }

        if (habits.isNotEmpty()) {
            HairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                habits.forEach { habit ->
                    val strength = StreakCalculator.calculateStrength(habit, today, logsByHabit[habit.id].orEmpty())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = habit.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(110.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(PageGround)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((strength / 100f).coerceIn(0.02f, 1f))
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(if (strength >= 70) CobaltBlue else CobaltBlue.copy(alpha = 0.55f))
                            )
                        }
                        Text(
                            text = "$strength%",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = CobaltBlue
                        )
                    }
                }
            }
        }
    }
}
