package com.habittracker.app.ui.today

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.analytics.FirebaseAnalyticsHelper
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.InverseText
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NavySurface
import com.habittracker.app.theme.NavyTrack
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.ReverseBevel
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.WellBrush
import com.habittracker.app.ui.components.AllDoneCelebrationIllustration
import com.habittracker.app.ui.components.AppMotion
import com.habittracker.app.ui.components.CompletionCircle
import com.habittracker.app.ui.components.EmptyHabitsIllustration
import com.habittracker.app.ui.components.HabitIconResolver
import com.habittracker.app.ui.components.HairlineDivider
import com.habittracker.app.ui.components.InverseBadge
import com.habittracker.app.ui.components.pressScaleClickable
import com.habittracker.app.ui.components.rememberReducedMotion
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

enum class StatusFilter(val label: String) {
    ALL("All"),
    MET("Met"),
    UNMET("Unmet")
}

enum class TimeFilter(val key: String, val label: String) {
    ALL("all", "All"),
    ANYTIME("anytime", "Anytime"),
    MORNING("morning", "Morning"),
    AFTERNOON("afternoon", "Afternoon"),
    EVENING("evening", "Evening")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    habitDao: HabitDao,
    syncService: com.habittracker.app.service.SupabaseSyncService? = null,
    isSubscribed: Boolean = false,
    onOpenPaywall: () -> Unit = {},
    onOpenAdd: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
    }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var selectedStatus by remember { mutableStateOf(StatusFilter.ALL) }
    var selectedTime by remember { mutableStateOf(TimeFilter.ALL) }
    var selectedGroup by remember { mutableStateOf("All") }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showFocusTimer by remember { mutableStateOf(false) }
    var focusTimerHabit by remember { mutableStateOf<Habit?>(null) }
    var inspectingHabit by remember { mutableStateOf<Habit?>(null) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var memoPromptTarget by remember { mutableStateOf<Pair<Habit, HabitLog>?>(null) }
    var memoText by remember { mutableStateOf("") }

    val activeHabits by habitDao.getActiveHabits().collectAsState(initial = emptyList())
    val allLogs by habitDao.getAllLogs().collectAsState(initial = emptyList())
    val selectedDateString = selectedDate.toString()
    val dailyLogs = remember(allLogs, selectedDateString) {
        allLogs.filter { it.dateString == selectedDateString }
    }
    val logsByHabit = remember(allLogs) {
        allLogs.groupBy { it.habitId }
    }

    fun isHabitMet(habit: Habit, log: HabitLog?): Boolean {
        return if (habit.habitType == HabitType.QUIT) {
            log?.isSlip != true
        } else {
            log?.isCompleted == true
        }
    }

    val availableGroups = remember(activeHabits) {
        val groups = activeHabits.map { it.groupName.ifBlank { "General" } }.distinct()
        if (groups.size > 1) listOf("All") + groups else emptyList()
    }
    if (selectedGroup != "All" && !availableGroups.contains(selectedGroup)) {
        selectedGroup = "All"
    }

    val dateScheduledHabits = activeHabits.filter { habit ->
        habit.isScheduledOnDate(selectedDate)
    }

    val scheduledHabits = dateScheduledHabits.filter { habit ->
        if (selectedGroup != "All" && habit.groupName.ifBlank { "General" } != selectedGroup) {
            return@filter false
        }
        if (selectedTime != TimeFilter.ALL && habit.timeRange.lowercase() != selectedTime.key) {
            return@filter false
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            val matchesText = habit.title.lowercase().contains(q) ||
                habit.description.lowercase().contains(q) ||
                habit.groupName.lowercase().contains(q) ||
                habit.tags.lowercase().contains(q)
            if (!matchesText) return@filter false
        }
        val log = dailyLogs.find { it.habitId == habit.id }
        val met = isHabitMet(habit, log)
        when (selectedStatus) {
            StatusFilter.ALL -> true
            StatusFilter.MET -> met
            StatusFilter.UNMET -> !met
        }
    }

    val completedCount = dateScheduledHabits.count { habit ->
        val log = dailyLogs.find { it.habitId == habit.id }
        isHabitMet(habit, log)
    }

    val checkInMethod = prefs.getString("check_in_method", "tap") ?: "tap"

    fun toggleHabitCompletion(
        habit: Habit,
        log: HabitLog?,
        isDone: Boolean,
        isSlip: Boolean,
        completeWhole: Boolean = false
    ) {
        scope.launch {
            val isQuit = habit.habitType == HabitType.QUIT
            val target = maxOf(1, habit.targetValue)
            val currentProgress = log?.progressValue ?: if (isDone) target else 0

            val wasMet = isHabitMet(habit, log)
            val willComplete: Boolean
            val newProgress: Int
            val willSlip: Boolean

            if (isQuit) {
                willSlip = !isSlip
                willComplete = false
                newProgress = 0
            } else if (target > 1) {
                if (isDone) {
                    newProgress = 0
                    willComplete = false
                } else {
                    newProgress = if (completeWhole) target else minOf(target, currentProgress + 1)
                    willComplete = newProgress >= target
                }
                willSlip = false
            } else {
                willComplete = !isDone
                newProgress = if (willComplete) 1 else 0
                willSlip = false
            }

            val newLog = HabitLog(
                id = log?.id ?: java.util.UUID.randomUUID().toString(),
                habitId = habit.id,
                dateString = selectedDateString,
                isCompleted = willComplete,
                isSlip = willSlip,
                isSkipped = false,
                progressValue = newProgress,
                memo = log?.memo ?: ""
            )
            habitDao.insertOrUpdateLog(newLog)
            LocalJsonStore.save(context, habitDao)
            if (willComplete) {
                FirebaseAnalyticsHelper.logHabitCompleted(context, habit.habitType.name)
            }
            if (habit.memoAfterCompletion && (willComplete || willSlip)) {
                memoText = newLog.memo
                memoPromptTarget = habit to newLog
            }

            syncService?.let { service ->
                if (service.isConfigured) {
                    service.syncHabitLog(newLog)
                    val isNowMet = isHabitMet(habit, newLog)
                    val delta = when {
                        !wasMet && isNowMet -> 1
                        wasMet && !isNowMet -> -1
                        else -> 0
                    }
                    val newlyDone = maxOf(0, completedCount + delta)
                    val sched = maxOf(1, dateScheduledHabits.size)
                    val updatedHabitLogs = logsByHabit[habit.id].orEmpty()
                        .filterNot { it.dateString == selectedDateString } + newLog
                    val maxStreak = activeHabits.maxOfOrNull { h ->
                        val hLogs = if (h.id == habit.id) updatedHabitLogs else logsByHabit[h.id].orEmpty()
                        StreakCalculator.calculateStreak(h, selectedDate, hLogs)
                    } ?: 0
                    service.syncDailyStats(
                        completedCount = newlyDone,
                        scheduledCount = sched,
                        completionRate = newlyDone.toDouble() / sched,
                        activeStreak = maxStreak
                    )
                }
            }
        }
    }

    fun toggleSkipHabit(habit: Habit, log: HabitLog?) {
        if (!isSubscribed) {
            onOpenPaywall()
            return
        }
        scope.launch {
            val nextSkip = !(log?.isSkipped == true)
            val newLog = HabitLog(
                id = log?.id ?: java.util.UUID.randomUUID().toString(),
                habitId = habit.id,
                dateString = selectedDateString,
                isCompleted = false,
                isSlip = false,
                isSkipped = nextSkip,
                progressValue = 0,
                memo = log?.memo ?: ""
            )
            habitDao.insertOrUpdateLog(newLog)
            LocalJsonStore.save(context, habitDao)
            syncService?.let { service ->
                if (service.isConfigured) service.syncHabitLog(newLog)
            }
        }
    }

    val filterSummary = buildString {
        if (selectedStatus == StatusFilter.ALL && selectedTime == TimeFilter.ALL) {
            append("All")
        } else {
            val parts = mutableListOf<String>()
            if (selectedStatus != StatusFilter.ALL) parts.add(selectedStatus.label)
            if (selectedTime != TimeFilter.ALL) parts.add(selectedTime.label)
            append(parts.joinToString(" · "))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Horizontal Filter Button & Popover (Status above Time, horizontal rows)
            Box {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selectedStatus != StatusFilter.ALL || selectedTime != TimeFilter.ALL) CobaltBlue.copy(alpha = 0.12f) else CardSurface)
                        .border(
                            1.dp,
                            if (selectedStatus != StatusFilter.ALL || selectedTime != TimeFilter.ALL) CobaltBlue.copy(alpha = 0.4f) else Hairline,
                            CircleShape
                        )
                        .clickable { showFilterMenu = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filter",
                        tint = CobaltBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = filterSummary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = PrimaryText,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(14.dp)
                    )
                }

                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false },
                    modifier = Modifier.background(PageGround)
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 260.dp, max = 330.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Status Filters (ABOVE, Horizontal)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Status",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MutedText
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(StatusFilter.MET, StatusFilter.UNMET, StatusFilter.ALL).forEach { status ->
                                    val isSel = selectedStatus == status
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (isSel) CobaltBlue else CardSurface)
                                            .border(1.dp, if (isSel) CobaltBlue else Hairline, CircleShape)
                                            .clickable { selectedStatus = status }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = status.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSel) CobaltLabel else PrimaryText
                                        )
                                    }
                                }
                            }
                        }

                        HairlineDivider()

                        // Time Filters (BELOW, Horizontal)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Time",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MutedText
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TimeFilter.entries.forEach { tf ->
                                    val isSel = selectedTime == tf
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (isSel) CobaltBlue else CardSurface)
                                            .border(1.dp, if (isSel) CobaltBlue else Hairline, CircleShape)
                                            .clickable { selectedTime = tf }
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = tf.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSel) CobaltLabel else PrimaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Center: Today Title + Selected Date + Count
            val isTodaySelected = selectedDate == LocalDate.now()
            val selectedDateLabel = remember(selectedDate) {
                selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM dd", Locale.getDefault()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isTodaySelected) "Today" else selectedDateLabel,
                    fontSize = if (isTodaySelected) 20.sp else 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = PrimaryText
                )
                Text(
                    text = if (isTodaySelected) "$selectedDateLabel · $completedCount / ${dateScheduledHabits.size}" else "$completedCount / ${dateScheduledHabits.size}",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = CobaltBlue
                )
            }

            // Right: Search, Focus Timer & Add Habit Buttons
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (showSearchBar || searchQuery.isNotBlank()) CobaltBlue.copy(alpha = 0.14f) else CardSurface)
                        .clickable {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Habits",
                        tint = CobaltBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CardSurface)
                        .clickable {
                            focusTimerHabit = null
                            showFocusTimer = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Focus Timer",
                        tint = CobaltBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CardSurface)
                        .clickable { onOpenAdd() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add",
                        tint = CobaltBlue,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search habits, groups or #tags...", fontSize = 13.sp, color = MutedText) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = MutedText,
                            modifier = Modifier.size(16.dp).clickable { searchQuery = "" }
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // 7-day Horizontal Week Strip
        WeekStrip(
            selectedDate = selectedDate,
            onDateSelected = { selectedDate = it }
        )

        // Group Filter Bar (shown when multiple groups exist)
        if (availableGroups.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableGroups.forEach { grp ->
                    val isSel = selectedGroup == grp
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSel) CobaltBlue else CardSurface)
                            .border(1.dp, if (isSel) CobaltBlue else Hairline, CircleShape)
                            .clickable { selectedGroup = grp }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = grp,
                            fontSize = 12.sp,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSel) CobaltLabel else PrimaryText
                        )
                    }
                }
            }
        }

        if (checkInMethod == "swipe" && scheduledHabits.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.SwipeRight, contentDescription = null, tint = MutedText, modifier = Modifier.size(13.dp))
                Text(
                    text = "Swipe a habit card to check in · Tap to edit",
                    fontSize = 11.sp,
                    color = MutedText
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val isAllClear = dateScheduledHabits.isNotEmpty() && completedCount == dateScheduledHabits.size
        val reducedMotion = rememberReducedMotion()
        AnimatedVisibility(
            visible = isAllClear && scheduledHabits.isNotEmpty(),
            enter = if (reducedMotion) fadeIn(tween(150)) else (fadeIn(tween(220, easing = AppMotion.UiEaseOut)) + scaleIn(initialScale = 0.95f, animationSpec = tween(220, easing = AppMotion.UiEaseOut))),
            exit = if (reducedMotion) fadeOut(tween(150)) else (fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160)))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NavySurface)
                    .border(1.dp, NavyTrack, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AllDoneCelebrationIllustration(size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "All clear for today!",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InverseText
                    )
                    Text(
                        text = "$completedCount of ${dateScheduledHabits.size} habits completed cleanly.",
                        fontSize = 12.sp,
                        color = InverseText.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Habit List
        if (scheduledHabits.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyHabitsIllustration(size = 116.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("No habits matching filter", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = SecondaryText)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tap + to add or adjust your filters", fontSize = 13.sp, color = MutedText)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(scheduledHabits, key = { it.id }) { habit ->
                    val log = dailyLogs.find { it.habitId == habit.id }
                    val isQuit = habit.habitType == HabitType.QUIT
                    val isDone = !isQuit && log?.isCompleted == true
                    val isSlip = isQuit && log?.isSlip == true
                    val isSkipped = !isQuit && log?.isSkipped == true
                    val isCleanQuit = isQuit && !isSlip
                    val habitLogs = logsByHabit[habit.id].orEmpty()
                    val streak = StreakCalculator.calculateStreak(habit, selectedDate, habitLogs)
                    val target = maxOf(1, habit.targetValue)
                    val currentProgress = log?.progressValue ?: if (isDone) target else 0

                    var dragOffsetX by remember(habit.id, selectedDateString) { mutableFloatStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        if (dragOffsetX != 0f) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(if (isQuit) NegativeRed else CobaltBlue)
                                    .padding(horizontal = 16.dp),
                                contentAlignment = if (dragOffsetX >= 0f) Alignment.CenterStart else Alignment.CenterEnd
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isQuit) Icons.Default.Close else Icons.Default.Check,
                                        contentDescription = null,
                                        tint = CobaltLabel,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when {
                                            isQuit && isSlip -> "Clear Slip"
                                            isQuit -> "Log Slip"
                                            isDone -> "Undo"
                                            else -> "Check In"
                                        },
                                        color = CobaltLabel,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        val rowBg by animateColorAsState(
                            targetValue = when {
                                isSlip -> NegativeRed.copy(alpha = 0.08f)
                                isDone || isCleanQuit -> CobaltBlue.copy(alpha = 0.07f)
                                else -> CardSurface
                            },
                            animationSpec = tween(durationMillis = AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
                            label = "rowBg"
                        )

                        Row(
                            modifier = Modifier
                                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(rowBg)
                                .animateContentSize(animationSpec = tween(durationMillis = AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut))
                                .pointerInput(habit.id, selectedDateString, isDone, isSlip, log?.progressValue) {
                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { _, dragAmount ->
                                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-160f, 160f)
                                        },
                                        onDragEnd = {
                                            if (kotlin.math.abs(dragOffsetX) >= 80f) {
                                                toggleHabitCompletion(habit, log, isDone, isSlip, completeWhole = true)
                                            }
                                            dragOffsetX = 0f
                                        },
                                        onDragCancel = { dragOffsetX = 0f }
                                    )
                                }
                                .then(
                                    if (checkInMethod == "swipe") {
                                        Modifier.pressScaleClickable(pressedScale = 0.985f) { editingHabit = habit }
                                    } else {
                                        Modifier.pressScaleClickable(pressedScale = 0.985f) {
                                            toggleHabitCompletion(habit, log, isDone, isSlip)
                                        }
                                    }
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Icon / Emoji Badge
                            val emojiStr = HabitIconResolver.customEmoji(habit.customIcon)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        when {
                                            isSlip -> Modifier
                                                .background(NegativeRed.copy(alpha = 0.12f))
                                                .border(1.dp, NegativeRed.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                            isDone || isCleanQuit -> Modifier
                                                .background(CobaltBlue.copy(alpha = 0.12f))
                                                .border(1.dp, CobaltBlue.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                            else -> Modifier
                                                .background(WellBrush)
                                                .border(1.dp, ReverseBevel, RoundedCornerShape(10.dp))
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (emojiStr != null) {
                                    Text(emojiStr, fontSize = 19.sp)
                                } else {
                                    Icon(
                                        imageVector = HabitIconResolver.iconFor(habit),
                                        contentDescription = null,
                                        tint = when {
                                            isSlip -> NegativeRed
                                            isDone || isCleanQuit -> CobaltBlue
                                            else -> SecondaryText
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Center: Title + Optional Description + Metadata Pills
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = habit.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (habit.description.isNotBlank()) {
                                    Text(
                                        text = habit.description,
                                        fontSize = 11.sp,
                                        color = MutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                FlowRow(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isQuit) {
                                        InverseBadge("QUIT")
                                        if (isSlip) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(NegativeRed.copy(alpha = 0.12f))
                                                    .border(1.dp, NegativeRed.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "Slipped",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NegativeRed
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(CobaltBlue.copy(alpha = 0.1f))
                                                    .border(1.dp, CobaltBlue.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "Clean · 1/1",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = CobaltBlue
                                                )
                                            }
                                        }
                                    } else if (isSkipped) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PageGround)
                                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("Skipped", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = MutedText)
                                        }
                                    } else {
                                        val progressLabel = if (target > 1) {
                                            "$currentProgress/$target ${habit.unit}"
                                        } else {
                                            if (isDone) "1/1" else "0/1"
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isDone) CobaltBlue.copy(alpha = 0.1f) else PageGround)
                                                .border(1.dp, if (isDone) CobaltBlue.copy(alpha = 0.3f) else Hairline, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = progressLabel,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = if (isDone) CobaltBlue else MutedText
                                            )
                                        }
                                    }

                                    if (habit.groupName.isNotBlank() && habit.groupName != "General") {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PageGround)
                                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(habit.groupName, fontSize = 10.sp, color = SecondaryText)
                                        }
                                    }

                                    habit.getTagList().forEach { tag ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(CobaltBlue.copy(alpha = 0.08f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("#$tag", fontSize = 10.sp, color = CobaltBlue, fontWeight = FontWeight.Medium)
                                        }
                                    }

                                    if (habit.timeRange != "anytime" && habit.timeRange.isNotBlank()) {
                                        val trLabel = habit.timeRange.replaceFirstChar { it.uppercase() }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PageGround)
                                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(trLabel, fontSize = 10.sp, color = MutedText)
                                        }
                                    }

                                    val reminderSlots = habit.getReminderSlots()
                                    if (reminderSlots.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PageGround)
                                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                                .clickable { editingHabit = habit }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (reminderSlots.size > 1) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                                contentDescription = "Reminder",
                                                tint = CobaltBlue,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.size(3.dp))
                                            val firstSlot = reminderSlots.first()
                                            val label = String.format(
                                                Locale.getDefault(),
                                                "%02d:%02d",
                                                firstSlot.hour,
                                                firstSlot.minute
                                            ) + if (reminderSlots.size > 1) " · ${reminderSlots.size}×" else ""
                                            Text(
                                                text = label,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SecondaryText
                                            )
                                        }
                                    }

                                    if (!isQuit && !isDone) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PageGround)
                                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                                .clickable { toggleSkipHabit(habit, log) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(Icons.Default.SkipNext, contentDescription = null, tint = MutedText, modifier = Modifier.size(11.dp))
                                            Text(
                                                text = if (isSkipped) "Unskip" else if (isSubscribed) "Skip" else "Skip · Pro",
                                                fontSize = 10.sp,
                                                color = MutedText
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(PageGround)
                                            .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                            .clickable { inspectingHabit = habit }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.BarChart, contentDescription = "Insights", tint = CobaltBlue, modifier = Modifier.size(11.dp))
                                        Text("Insights", fontSize = 10.sp, color = SecondaryText)
                                    }

                                    if (!log?.memo.isNullOrBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PageGround)
                                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Default.EditNote, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(11.dp))
                                            Text(log!!.memo, fontSize = 10.sp, color = SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            // Right: Streak + Completion Circle
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (streak > 0) "${streak}d" else " ",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = when {
                                        isSlip -> NegativeRed
                                        isDone || isCleanQuit -> CobaltBlue
                                        else -> MutedText
                                    }
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                CompletionCircle(
                                    isCompleted = isDone,
                                    isQuit = isQuit,
                                    isSlip = isSlip,
                                    onClick = {
                                        if (checkInMethod != "swipe") {
                                            toggleHabitCompletion(habit, log, isDone, isSlip)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingHabit?.let { habitToEdit ->
        AddHabitDialog(
            existingHabit = habitToEdit,
            existingGroups = activeHabits.map { it.groupName }.distinct(),
            isSubscribed = isSubscribed,
            onOpenPaywall = onOpenPaywall,
            onDismiss = { editingHabit = null },
            onSave = { updated ->
                scope.launch {
                    habitDao.updateHabit(updated)
                    ReminderScheduler.scheduleHabitReminder(context, updated)
                    LocalJsonStore.save(context, habitDao)
                    syncService?.let { service ->
                        if (service.isConfigured) service.syncHabit(updated)
                    }
                }
                editingHabit = null
            }
        )
    }

    memoPromptTarget?.let { (habit, log) ->
        AlertDialog(
            onDismissRequest = { memoPromptTarget = null },
            containerColor = PageGround,
            title = {
                Text("Memo · ${habit.title}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
            },
            text = {
                OutlinedTextField(
                    value = memoText,
                    onValueChange = { memoText = it },
                    label = { Text("Note after completion (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val note = memoText.trim()
                        scope.launch {
                            val updatedLog = log.copy(memo = note)
                            habitDao.insertOrUpdateLog(updatedLog)
                            LocalJsonStore.save(context, habitDao)
                        }
                        memoPromptTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = CircleShape
                ) {
                    Text("Save Note", color = CobaltLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { memoPromptTarget = null }) {
                    Text("Skip", color = MutedText)
                }
            }
        )
    }

    if (showFocusTimer) {
        FocusTimerDialog(
            habits = activeHabits,
            initialHabit = focusTimerHabit,
            onCompleteSession = { targetHabit, focusMinutes ->
                scope.launch {
                    val existing = habitDao.getLog(targetHabit.id, selectedDateString)
                    val target = maxOf(1, targetHabit.targetValue)
                    val newLog = HabitLog(
                        id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                        habitId = targetHabit.id,
                        dateString = selectedDateString,
                        isCompleted = true,
                        isSlip = false,
                        isSkipped = false,
                        progressValue = target,
                        memo = existing?.memo?.takeIf { it.isNotBlank() } ?: "Focused ${focusMinutes}m session"
                    )
                    habitDao.insertOrUpdateLog(newLog)
                    LocalJsonStore.save(context, habitDao)
                    syncService?.let { service ->
                        if (service.isConfigured) service.syncHabitLog(newLog)
                    }
                }
            },
            onDismiss = {
                showFocusTimer = false
                focusTimerHabit = null
            }
        )
    }

    inspectingHabit?.let { detailHabit ->
        HabitDetailDialog(
            habit = detailHabit,
            logs = logsByHabit[detailHabit.id].orEmpty(),
            selectedDate = selectedDate,
            onSaveMemo = { noteText ->
                scope.launch {
                    val existing = habitDao.getLog(detailHabit.id, selectedDateString)
                    val newLog = HabitLog(
                        id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                        habitId = detailHabit.id,
                        dateString = selectedDateString,
                        isCompleted = existing?.isCompleted ?: false,
                        isSlip = existing?.isSlip ?: false,
                        isSkipped = existing?.isSkipped ?: false,
                        progressValue = existing?.progressValue ?: 0,
                        memo = noteText
                    )
                    habitDao.insertOrUpdateLog(newLog)
                    LocalJsonStore.save(context, habitDao)
                    syncService?.let { service ->
                        if (service.isConfigured) service.syncHabitLog(newLog)
                    }
                }
            },
            onStartTimer = {
                focusTimerHabit = detailHabit
                showFocusTimer = true
            },
            onEditHabit = {
                editingHabit = detailHabit
            },
            onDismiss = { inspectingHabit = null }
        )
    }
}
