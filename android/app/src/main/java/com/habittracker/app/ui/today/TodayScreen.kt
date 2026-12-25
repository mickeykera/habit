package com.habittracker.app.ui.today

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.habittracker.app.analytics.FirebaseAnalyticsHelper
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.domain.CompletionTally
import com.habittracker.app.domain.HabitAmount
import com.habittracker.app.domain.HabitHistory
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PositiveGreen
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppDialog
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.ControlShape
import com.habittracker.app.ui.components.EmptyState
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.ProgressBar
import com.habittracker.app.ui.components.QuietButton
import com.habittracker.app.ui.components.ScreenHeader
import com.habittracker.app.ui.components.ScreenPadding
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class StatusFilter(val label: String) {
    ALL("All"),
    MET("Done"),
    UNMET("To do")
}

enum class TimeFilter(val key: String, val label: String) {
    ALL("all", "All"),
    ANYTIME("anytime", "Anytime"),
    MORNING("morning", "Morning"),
    AFTERNOON("afternoon", "Afternoon"),
    EVENING("evening", "Evening")
}


@Composable
fun TodayScreen(
    history: HabitHistory,
    habitDao: HabitDao,
    syncService: com.habittracker.app.service.SupabaseSyncService? = null,
    isSubscribed: Boolean = false,
    onOpenPaywall: () -> Unit = {},
    onOpenAdd: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val logMutex = remember { Mutex() }
    val prefs = remember(context) {
        context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
    }

    val today = history.today
    var selectedDate by remember { mutableStateOf(today) }
    var lastToday by remember { mutableStateOf(today) }
    // A new day has started: follow it, unless the user is looking at another day
    LaunchedEffect(today) {
        if (selectedDate == lastToday) selectedDate = today
        lastToday = today
    }
    var selectedStatus by remember { mutableStateOf(StatusFilter.ALL) }
    var selectedTime by remember { mutableStateOf(TimeFilter.ALL) }
    var selectedGroup by remember { mutableStateOf("All") }
    var showFilters by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showFocusTimer by remember { mutableStateOf(false) }
    var focusTimerHabit by remember { mutableStateOf<Habit?>(null) }
    var inspectingHabit by remember { mutableStateOf<Habit?>(null) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var memoPromptTarget by remember { mutableStateOf<Pair<Habit, HabitLog>?>(null) }
    var memoText by remember { mutableStateOf("") }

    val activeHabits = history.habits
    val selectedDateString = selectedDate.toString()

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
        val log = history.log(habit, selectedDateString)
        val met = isHabitMet(habit, log)
        when (selectedStatus) {
            StatusFilter.ALL -> true
            StatusFilter.MET -> met
            StatusFilter.UNMET -> !met
        }
    }

    // Counted like everywhere else: skipped habits and spare "times a week" days are left out.
    // Nothing is due yet on a future day, so there the planned habits are counted.
    val dayTally = remember(history, selectedDate) {
        if (selectedDate.isAfter(today)) CompletionTally(0, dateScheduledHabits.size)
        else CompletionTally.of(history.days, listOf(selectedDate))
    }

    // Observed, because the first-run prompt changes it while this screen is already showing
    var checkInMethod by remember { mutableStateOf(prefs.getString("check_in_method", "tap") ?: "tap") }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == "check_in_method") checkInMethod = changed.getString(key, "tap") ?: "tap"
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /**
     * Applies [change] to the stored log for [habit] on [dateString], then saves and syncs it.
     * Reads the current row first so quick taps never build on a stale one, and finishes even if
     * the user leaves this tab.
     */
    fun updateLog(
        habit: Habit,
        dateString: String,
        onSaved: (HabitLog) -> Unit = {},
        change: (HabitLog) -> HabitLog
    ) {
        scope.launch {
            withContext(NonCancellable) {
                val updated = logMutex.withLock {
                    syncService?.markLogEdited(habit.id, dateString)
                    val current = habitDao.getLog(habit.id, dateString)
                        ?: HabitLog(habitId = habit.id, dateString = dateString)
                    change(current).also { habitDao.insertOrUpdateLog(it) }
                }
                onSaved(updated)
                LocalJsonStore.save(context, habitDao)
                syncService?.takeIf { it.isConfigured }?.let { service ->
                    service.syncHabitLog(updated)
                    service.syncTodayStats(habitDao)
                }
            }
        }
    }

    fun toggleHabitCompletion(habit: Habit, completeWhole: Boolean = false) {
        val isQuit = habit.habitType == HabitType.QUIT
        val target = maxOf(1, habit.targetValue)
        if (prefs.getBoolean("haptics_enabled", true)) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        updateLog(
            habit = habit,
            dateString = selectedDateString,
            onSaved = { saved ->
                if (saved.isCompleted) {
                    FirebaseAnalyticsHelper.logHabitCompleted(context, habit.habitType.name)
                }
                if (habit.memoAfterCompletion && (saved.isCompleted || saved.isSlip)) {
                    memoText = saved.memo
                    memoPromptTarget = habit to saved
                }
            }
        ) { log ->
            if (isQuit) {
                log.copy(isCompleted = false, isSlip = !log.isSlip, isSkipped = false, progressValue = 0)
            } else {
                val progress = when {
                    log.isCompleted -> 0
                    completeWhole -> target
                    else -> minOf(target, log.progressValue + HabitAmount.step(habit.unit))
                }
                log.copy(
                    isCompleted = progress >= target,
                    isSlip = false,
                    isSkipped = false,
                    progressValue = progress
                )
            }
        }
    }

    fun toggleSkipHabit(habit: Habit) {
        if (!isSubscribed) {
            onOpenPaywall()
            return
        }
        updateLog(habit, selectedDateString) { log ->
            log.copy(isCompleted = false, isSlip = false, isSkipped = !log.isSkipped, progressValue = 0)
        }
    }

    fun progressOn(date: LocalDate): Float = CompletionTally.of(history.days, listOf(date)).rate.toFloat()

    val hasFilters = selectedStatus != StatusFilter.ALL || selectedTime != TimeFilter.ALL || selectedGroup != "All"
    fun clearFilters() {
        selectedStatus = StatusFilter.ALL
        selectedTime = TimeFilter.ALL
        selectedGroup = "All"
        searchQuery = ""
        showSearchBar = false
    }

    Column(modifier = Modifier.fillMaxSize().background(PageGround)) {
        ScreenHeader(
            title = when (selectedDate) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                today.plusDays(1) -> "Tomorrow"
                else -> selectedDate.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
            },
            subtitle = selectedDate.format(
                DateTimeFormatter.ofPattern(if (selectedDate.year == today.year) "MMMM d" else "MMMM d, yyyy", Locale.getDefault())
            )
        ) {
            if (selectedDate != today) {
                AppIconButton(Icons.Rounded.Today, "Back to today", onClick = { selectedDate = today }, tint = CobaltBlue)
            }
            AppIconButton(Icons.Outlined.Timer, "Focus timer", onClick = {
                focusTimerHabit = null
                showFocusTimer = true
            })
            AppIconButton(Icons.Rounded.Search, "Search habits", active = showSearchBar, onClick = {
                showSearchBar = !showSearchBar
                if (!showSearchBar) searchQuery = ""
            })
            AppIconButton(Icons.Rounded.Tune, "Filter habits", active = showFilters || hasFilters, onClick = {
                showFilters = !showFilters
            })
        }

        WeekStrip(
            selectedDate = selectedDate,
            today = today,
            progressOn = ::progressOn,
            onDateSelected = { selectedDate = it }
        )

        Reveal(visible = showSearchBar) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            Box(
                Modifier
                    .padding(horizontal = ScreenPadding)
                    .padding(top = 10.dp)
                    .clip(ControlShape)
                    .background(CardSurface)
            ) {
                AppTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search habits",
                    showsLabel = false,
                    placeholder = "Name, group or tag",
                    leadingIcon = Icons.Rounded.Search,
                    background = CardSurface,
                    modifier = Modifier.focusRequester(focus),
                    trailing = if (searchQuery.isEmpty()) null else {
                        { AppIconButton(Icons.Rounded.Close, "Clear search", { searchQuery = "" }, tint = MutedText) }
                    }
                )
            }
        }

        Reveal(visible = showFilters) {
            FilterPanel(
                status = selectedStatus,
                onStatus = { selectedStatus = it },
                time = selectedTime,
                onTime = { selectedTime = it },
                groups = availableGroups,
                group = selectedGroup,
                onGroup = { selectedGroup = it },
                hasFilters = hasFilters,
                onClear = { clearFilters() }
            )
        }

        if (scheduledHabits.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 72.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    activeHabits.isEmpty() -> EmptyState(
                        icon = Icons.Rounded.CheckCircle,
                        title = "Start your first habit",
                        message = "Pick one from the list or make your own. Small and daily works best.",
                        actionLabel = "Add a habit",
                        onAction = onOpenAdd
                    )
                    dateScheduledHabits.isEmpty() -> EmptyState(
                        icon = Icons.Rounded.EventAvailable,
                        title = "Nothing planned",
                        message = "None of your habits are due on this day."
                    )
                    else -> EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        title = "No matching habits",
                        message = "No habit on this day fits your search or filters.",
                        actionLabel = "Clear filters",
                        onAction = { clearFilters() }
                    )
                }
            }
        } else {
            val sections = TimeFilter.entries
                .filter { it != TimeFilter.ALL }
                .map { slot -> slot to scheduledHabits.filter { it.timeSlot() == slot } }
                .filter { it.second.isNotEmpty() }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Room at the end, so the add button never covers the last habit
                contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "progress") {
                    DayProgress(dayTally.done, dayTally.scheduled, isToday = selectedDate == today, isFuture = selectedDate.isAfter(today))
                }
                if (checkInMethod == "swipe" && history.logs.size < 3) {
                    item(key = "hint") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.SwipeRight, contentDescription = null, tint = MutedText, modifier = Modifier.size(18.dp))
                            Text("Swipe a habit to check it in, tap it to edit", style = AppType.Label, color = SecondaryText)
                        }
                    }
                }
                sections.forEach { (slot, habits) ->
                    if (sections.size > 1) {
                        item(key = "section-${slot.key}") {
                            Text(
                                text = slot.label,
                                style = AppType.Section,
                                color = PrimaryText,
                                modifier = Modifier.padding(top = 8.dp).semantics { heading() }
                            )
                        }
                    }
                    items(habits, key = { it.id }) { habit ->
                        HabitCard(
                            habit = habit,
                            log = history.log(habit, selectedDateString),
                            streak = remember(history, habit, selectedDate) { StreakCalculator.calculateStreak(history.daysOf(habit), selectedDate) },
                            dateKey = selectedDateString,
                            swipeMode = checkInMethod == "swipe",
                            canSkip = isSubscribed,
                            actions = HabitCardActions(
                                onCheckIn = { toggleHabitCompletion(habit) },
                                onCompleteAll = { toggleHabitCompletion(habit, completeWhole = true) },
                                onToggleSkip = { toggleSkipHabit(habit) },
                                onOpenDetails = { inspectingHabit = habit },
                                onEdit = { editingHabit = habit }
                            )
                        )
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
        AppDialog(
            title = "Add a note?",
            message = habit.title,
            onDismiss = { memoPromptTarget = null },
            buttons = {
                PrimaryButton("Save note", onClick = {
                    val note = memoText.trim()
                    updateLog(habit, log.dateString) { it.copy(memo = note) }
                    memoPromptTarget = null
                })
                QuietButton("Not now", onClick = { memoPromptTarget = null }, color = SecondaryText)
            }
        ) {
            AppTextField(
                value = memoText,
                onValueChange = { memoText = it },
                label = "Note",
                showsLabel = false,
                placeholder = "How did it go?",
                singleLine = false,
                minHeight = 96.dp
            )
        }
    }

    if (showFocusTimer) {
        FocusTimerDialog(
            habits = activeHabits,
            initialHabit = focusTimerHabit,
            onCompleteSession = { targetHabit, focusMinutes ->
                updateLog(targetHabit, selectedDateString) { log ->
                    log.copy(
                        isCompleted = true,
                        isSlip = false,
                        isSkipped = false,
                        progressValue = maxOf(1, targetHabit.targetValue),
                        memo = log.memo.ifBlank { "Focused ${focusMinutes}m session" }
                    )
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
            logs = history.logsOf(detailHabit),
            selectedDate = selectedDate,
            onSaveMemo = { noteText ->
                // Nothing to store: don't leave an empty log behind
                val hasLog = history.log(detailHabit, selectedDateString) != null
                if (noteText.isNotEmpty() || hasLog) {
                    updateLog(detailHabit, selectedDateString) { it.copy(memo = noteText) }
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

private fun Habit.timeSlot(): TimeFilter =
    TimeFilter.entries.firstOrNull { it != TimeFilter.ALL && it.key == timeRange.lowercase() } ?: TimeFilter.ANYTIME

@Composable
private fun DayProgress(done: Int, total: Int, isToday: Boolean, isFuture: Boolean) {
    val allDone = total > 0 && done == total && !isFuture
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (allDone) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PositiveGreen, modifier = Modifier.size(20.dp))
            }
            Text(
                text = when {
                    total == 0 -> if (isToday) "Nothing due today" else "Nothing due"
                    allDone -> if (isToday) "All done for today" else "All done"
                    else -> "$done of $total done"
                },
                style = AppType.LabelStrong,
                color = if (allDone) PositiveGreen else SecondaryText
            )
        }
        ProgressBar(
            progress = if (total == 0) 0f else done.toFloat() / total,
            color = if (allDone) PositiveGreen else CobaltBlue
        )
    }
}

@Composable
private fun FilterPanel(
    status: StatusFilter,
    onStatus: (StatusFilter) -> Unit,
    time: TimeFilter,
    onTime: (TimeFilter) -> Unit,
    groups: List<String>,
    group: String,
    onGroup: (String) -> Unit,
    hasFilters: Boolean,
    onClear: () -> Unit
) {
    AppCard(
        modifier = Modifier.padding(horizontal = ScreenPadding).padding(top = 10.dp),
        padding = 0.dp
    ) {
        Spacer(Modifier.height(8.dp))
        FilterRow("Status", StatusFilter.entries, status, { it.label }, onStatus)
        FilterRow("Time of day", TimeFilter.entries, time, { it.label }, onTime)
        if (groups.isNotEmpty()) FilterRow("Group", groups, group, { it }, onGroup)
        if (hasFilters) QuietButton("Clear filters", onClick = onClear) else Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun <T> FilterRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Text(
        text = title,
        style = AppType.LabelStrong,
        color = SecondaryText,
        modifier = Modifier.padding(start = 16.dp, top = 6.dp)
    )
    ChipStrip {
        options.forEach { option ->
            FormChip(label(option), selected = option == selected, onClick = { onSelect(option) })
        }
    }
}
