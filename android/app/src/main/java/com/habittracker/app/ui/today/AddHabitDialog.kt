package com.habittracker.app.ui.today

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitPreset
import com.habittracker.app.data.HabitPresetCategory
import com.habittracker.app.data.HabitPresets
import com.habittracker.app.data.HabitType
import com.habittracker.app.data.ReminderSlot
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.HabitIconCode
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppDialog
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.ControlShape
import com.habittracker.app.ui.components.FullScreenDialog
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.HabitIconResolver
import com.habittracker.app.ui.components.HabitIconTile
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.QuietButton
import com.habittracker.app.ui.components.ScreenPadding
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.SegmentedControl
import com.habittracker.app.ui.components.TimePickerDialog
import com.habittracker.app.ui.components.formatTime
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private data class EditableReminderSlot(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int,
    val minute: Int
) {
    fun toReminderSlot(): ReminderSlot = ReminderSlot(hour, minute)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddHabitDialog(
    existingHabit: Habit? = null,
    existingGroups: List<String> = emptyList(),
    isSubscribed: Boolean = false,
    onOpenPaywall: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (Habit) -> Unit
) {
    val context = LocalContext.current
    val formScrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    var openRow by remember { mutableStateOf<String?>(null) }
    val defaultHabitType = remember(context) {
        HabitType.fromString(
            context.getSharedPreferences("habit_tracker_prefs", android.content.Context.MODE_PRIVATE)
                .getString("default_habit_type", "build") ?: "build"
        )
    }

    var showCustomForm by remember(existingHabit) { mutableStateOf(existingHabit != null) }
    var selectedPresetCategory by remember { mutableStateOf(HabitPresetCategory.POPULAR) }

    // Form state
    var title by remember(existingHabit) { mutableStateOf(existingHabit?.title ?: "") }
    var description by remember(existingHabit) { mutableStateOf(existingHabit?.description ?: "") }
    var customIcon by remember(existingHabit) { mutableStateOf(HabitIconCode.icon(existingHabit?.customIcon.orEmpty())) }
    // Null until the user picks one; the habit then takes the colour that suits its icon or name
    var pickedColor by remember(existingHabit) { mutableStateOf(HabitIconCode.color(existingHabit?.customIcon.orEmpty())) }
    var showIconPicker by remember { mutableStateOf(false) }

    var groupName by remember(existingHabit) {
        mutableStateOf(existingHabit?.groupName?.ifBlank { "General" } ?: "General")
    }
    var customGroupList by remember(existingHabit, existingGroups) {
        val base = listOf("General", "Morning", "Health & Fitness", "Mind & Faith", "Work & Study", "Evening")
        mutableStateOf((base + existingGroups + listOfNotNull(existingHabit?.groupName)).filter { it.isNotBlank() }.distinct())
    }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var newGroupInput by remember { mutableStateOf("") }

    var selectedTags by remember(existingHabit) {
        mutableStateOf(existingHabit?.getTagList()?.toSet() ?: emptySet())
    }
    var customTagInput by remember { mutableStateOf("") }

    var habitType by remember(existingHabit) { mutableStateOf(existingHabit?.habitType ?: defaultHabitType) }

    val previewHabit = Habit(title = title, customIcon = HabitIconCode.combine(customIcon, pickedColor), type = habitType.value)

    var goalPeriodType by remember(existingHabit) { mutableStateOf(existingHabit?.goalPeriodType ?: "day") }
    var goalPeriodDaysText by remember(existingHabit) {
        mutableStateOf((existingHabit?.goalPeriodDays ?: 1).toString())
    }

    var targetValue by remember(existingHabit) { mutableIntStateOf(maxOf(1, existingHabit?.targetValue ?: 1)) }
    var unit by remember(existingHabit) { mutableStateOf(existingHabit?.unit?.ifBlank { "times" } ?: "times") }

    var taskDaysMode by remember(existingHabit) {
        val mode = existingHabit?.taskDaysMode?.takeIf { it.isNotBlank() }
            ?: if (existingHabit?.getScheduleDayList()?.isNotEmpty() == true) "weekdays" else "everyday"
        mutableStateOf(mode)
    }
    var selectedDays by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.toSet() ?: emptySet())
    }
    var taskFrequencyCount by remember(existingHabit) {
        mutableIntStateOf(maxOf(1, existingHabit?.taskFrequencyCount ?: 3))
    }
    var selectedMonthDays by remember(existingHabit) {
        mutableStateOf(existingHabit?.getMonthDayList()?.toSet() ?: setOf(1, 15))
    }

    var timeRange by remember(existingHabit) { mutableStateOf(existingHabit?.timeRange ?: "anytime") }

    val initialSlots = remember(existingHabit) {
        val loaded = existingHabit?.getReminderSlots().orEmpty()
        if (loaded.isEmpty()) {
            listOf(EditableReminderSlot(hour = 9, minute = 0))
        } else {
            loaded.map { EditableReminderSlot(hour = it.hour, minute = it.minute) }
        }
    }
    var hasReminder by remember(existingHabit) {
        mutableStateOf(existingHabit?.getReminderSlots()?.isNotEmpty() == true)
    }
    var editableSlots by remember(existingHabit) { mutableStateOf(initialSlots) }
    // The reminder whose time is being picked, as a slot that may not be in the list yet
    var slotBeingSet by remember(existingHabit) { mutableStateOf<EditableReminderSlot?>(null) }
    var reminderRingtoneUri by remember(existingHabit) { mutableStateOf(existingHabit?.reminderRingtoneUri ?: "") }
    var reminderRingtoneName by remember(existingHabit) {
        mutableStateOf(existingHabit?.reminderRingtoneName?.ifBlank { "Default" } ?: "Default")
    }
    var permissionDeniedHint by remember { mutableStateOf(false) }

    var memoAfterCompletion by remember(existingHabit) { mutableStateOf(existingHabit?.memoAfterCompletion == true) }
    var chartType by remember(existingHabit) { mutableStateOf(existingHabit?.chartType ?: "bar") }
    var termDays by remember(existingHabit) { mutableIntStateOf(existingHabit?.termDays ?: 0) }
    var customTermDaysText by remember(existingHabit) {
        mutableStateOf(if ((existingHabit?.termDays ?: 0) > 0) existingHabit!!.termDays.toString() else "60")
    }
    var useCustomTerm by remember(existingHabit) {
        val t = existingHabit?.termDays ?: 0
        mutableStateOf(t > 0 && t !in listOf(21, 30, 90))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDeniedHint = !granted
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri == null) {
                reminderRingtoneUri = "silent"
                reminderRingtoneName = "Silent"
            } else {
                reminderRingtoneUri = uri.toString()
                reminderRingtoneName = RingtoneManager.getRingtone(context, uri)?.getTitle(context)
                    ?.takeIf { it.isNotBlank() } ?: "Custom Ringtone"
            }
        }
    }

    fun applyPreset(preset: HabitPreset) {
        title = preset.title
        description = preset.description
        customIcon = preset.customIcon
        pickedColor = null
        groupName = preset.groupName
        if (!customGroupList.contains(preset.groupName)) {
            customGroupList = customGroupList + preset.groupName
        }
        habitType = preset.type
        goalPeriodType = preset.goalPeriodType
        goalPeriodDaysText = preset.goalPeriodDays.toString()
        targetValue = preset.targetValue
        unit = preset.unit
        timeRange = preset.timeRange
        taskDaysMode = "everyday"
        showCustomForm = true
    }

    fun resetToBlankCustom() {
        title = ""
        description = ""
        customIcon = ""
        pickedColor = null
        groupName = "General"
        selectedTags = emptySet()
        habitType = defaultHabitType
        goalPeriodType = "day"
        goalPeriodDaysText = "1"
        targetValue = 1
        unit = "times"
        taskDaysMode = "everyday"
        selectedDays = emptySet()
        timeRange = "anytime"
        hasReminder = false
        memoAfterCompletion = false
        chartType = "bar"
        termDays = 0
        useCustomTerm = false
        showCustomForm = true
    }

    fun saveHabit() {
        if (title.isBlank()) return
        val finalSlots = if (hasReminder) {
            editableSlots.map { it.toReminderSlot() }.distinct().sorted()
        } else {
            emptyList()
        }
        val resolvedGoalDays = when (goalPeriodType) {
            "day" -> 1
            "week" -> 7
            "month" -> 30
            else -> maxOf(1, goalPeriodDaysText.toIntOrNull() ?: 1)
        }
        val resolvedTermDays = if (useCustomTerm) {
            maxOf(1, customTermDaysText.toIntOrNull() ?: 30)
        } else {
            termDays
        }
        val today = LocalDate.now()
        // Keep an existing habit's (possibly open) start date so its history still counts
        val startStr = existingHabit?.startDateString ?: today.toString()
        val endStr = when {
            resolvedTermDays <= 0 -> ""
            existingHabit != null &&
                existingHabit.termDays == resolvedTermDays &&
                existingHabit.endDateString.isNotBlank() -> existingHabit.endDateString
            else -> {
                val length = resolvedTermDays.toLong() - 1
                val fromStart = runCatching { LocalDate.parse(startStr) }.getOrDefault(today).plusDays(length)
                // A new term that would already be over runs from today instead
                (if (fromStart.isBefore(today)) today.plusDays(length) else fromStart).toString()
            }
        }

        val resultHabit = (existingHabit ?: Habit(title = title.trim())).copy(
            title = title.trim(),
            description = description.trim(),
            customIcon = HabitIconCode.combine(customIcon, pickedColor),
            groupName = groupName.trim().ifBlank { "General" },
            tags = selectedTags.toList().sorted().joinToString(","),
            type = habitType.value,
            goalPeriodType = goalPeriodType,
            goalPeriodDays = resolvedGoalDays,
            targetValue = maxOf(1, targetValue),
            unit = unit.trim().ifBlank { "times" },
            taskDaysMode = taskDaysMode,
            scheduleDays = if (taskDaysMode == "weekdays") selectedDays.toList().sorted().joinToString(",") else "",
            taskFrequencyCount = maxOf(1, taskFrequencyCount),
            monthDays = if (taskDaysMode == "month_days") selectedMonthDays.toList().sorted().joinToString(",") else "",
            timeRange = timeRange,
            reminderHour = finalSlots.firstOrNull()?.hour,
            reminderMinute = finalSlots.firstOrNull()?.minute,
            reminderTimes = Habit.serializeReminderSlots(finalSlots),
            reminderRingtoneUri = reminderRingtoneUri,
            reminderRingtoneName = reminderRingtoneName,
            memoAfterCompletion = memoAfterCompletion,
            chartType = chartType,
            termDays = resolvedTermDays,
            startDateString = startStr,
            endDateString = endStr
        )
        onSave(resultHabit)
    }

    fun toggleRow(row: String) {
        focusManager.clearFocus()
        openRow = if (openRow == row) null else row
    }

    val showPresets = !showCustomForm
    val goBack = { if (existingHabit == null && showCustomForm) showCustomForm = false else onDismiss() }

    FullScreenDialog(onBack = goBack) {
        Box(Modifier.fillMaxSize().background(PageGround)) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val leavesForm = showPresets || existingHabit != null
                    AppIconButton(
                        icon = if (leavesForm) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        label = if (leavesForm) "Close" else "Back to ideas",
                        onClick = goBack
                    )
                    Text(
                        text = if (existingHabit == null) "New habit" else "Edit habit",
                        style = AppType.Heading,
                        color = PrimaryText,
                        modifier = Modifier.padding(start = 4.dp).semantics { heading() }
                    )
                }

                if (showPresets) {
                    PresetBrowser(
                        category = selectedPresetCategory,
                        onCategoryChange = { selectedPresetCategory = it },
                        onCreateOwn = { resetToBlankCustom() },
                        onPick = { applyPreset(it) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(formScrollState)
                            .padding(horizontal = ScreenPadding, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Name and icon
                        FormPanel {
                            Row(
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                EditableIcon(previewHabit, onClick = { showIconPicker = true })
                                Column(modifier = Modifier.weight(1f)) {
                                    PanelTextField(
                                        value = title,
                                        onValueChange = { title = it },
                                        placeholder = "Habit name",
                                        textStyle = AppType.Heading,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    HorizontalDivider(thickness = 1.dp, color = Hairline)
                                    PanelTextField(
                                        value = description,
                                        onValueChange = { description = it },
                                        placeholder = "Description (optional)",
                                        singleLine = false,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            FormDivider(0.dp)
                            ColorRow(selected = previewHabit.color, onSelect = { pickedColor = it })
                        }

                        // Build or quit
                        SegmentedControl(
                            options = HabitType.entries,
                            selected = habitType,
                            label = { if (it == HabitType.BUILD) "Build a habit" else "Quit a habit" },
                            onSelect = { habitType = it }
                        )

                        AmountControl(
                            title = if (habitType == HabitType.QUIT) "Limit" else "Goal",
                            amount = targetValue,
                            unit = unit,
                            periodLabel = when (goalPeriodType) {
                                "week" -> "a week"
                                "month" -> "a month"
                                "custom" -> "every ${goalPeriodDaysText.ifBlank { "1" }} days"
                                else -> "a day"
                            },
                            onAmountChange = { targetValue = it },
                            onUnitChange = { newUnit, newAmount ->
                                unit = newUnit
                                targetValue = newAmount
                            }
                        )

                        // When
                        FormPanel {
                            ExpandingRow(
                                icon = Icons.Rounded.Repeat,
                                tint = HabitColor.BLUE.color,
                                label = "Repeat",
                                value = repeatSummary(taskDaysMode, selectedDays, taskFrequencyCount, selectedMonthDays),
                                expanded = openRow == "repeat",
                                onToggle = { toggleRow("repeat") }
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "everyday" to "Every day",
                                        "weekdays" to "Certain days",
                                        "times_per_week" to "Times a week",
                                        "month_days" to "Days of the month"
                                    ).forEach { (key, label) ->
                                        FormChip(label, selected = taskDaysMode == key, onClick = {
                                            taskDaysMode = key
                                            if (key == "weekdays" && selectedDays.isEmpty()) selectedDays = setOf(1, 2, 3, 4, 5)
                                        })
                                    }
                                }
                                when (taskDaysMode) {
                                    "weekdays" -> Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        weekOrder.forEach { day ->
                                            DayToggle(
                                                label = shortDayNames[day].take(1),
                                                description = shortDayNames[day],
                                                selected = day in selectedDays,
                                                modifier = Modifier.weight(1f).padding(horizontal = 1.dp)
                                            ) {
                                                val next = if (day in selectedDays) selectedDays - day else selectedDays + day
                                                if (next.isNotEmpty()) selectedDays = next
                                            }
                                        }
                                    }
                                    "times_per_week" -> Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        (1..7).forEach { count ->
                                            DayToggle(
                                                label = "$count×",
                                                description = "$count times a week",
                                                selected = taskFrequencyCount == count,
                                                modifier = Modifier.weight(1f).padding(horizontal = 1.dp)
                                            ) { taskFrequencyCount = count }
                                        }
                                    }
                                    "month_days" -> Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        (1..31).chunked(7).forEach { week ->
                                            Row(modifier = Modifier.fillMaxWidth()) {
                                                week.forEach { day ->
                                                    DayToggle(
                                                        label = "$day",
                                                        description = "Day $day",
                                                        selected = day in selectedMonthDays,
                                                        modifier = Modifier.weight(1f).padding(1.dp)
                                                    ) {
                                                        val next = if (day in selectedMonthDays) selectedMonthDays - day else selectedMonthDays + day
                                                        if (next.isNotEmpty()) selectedMonthDays = next
                                                    }
                                                }
                                                if (week.size < 7) Spacer(Modifier.weight((7 - week.size).toFloat()))
                                            }
                                        }
                                    }
                                }
                            }
                            FormDivider()
                            ExpandingRow(
                                icon = Icons.Rounded.WbSunny,
                                tint = HabitColor.AMBER.color,
                                label = "Time of day",
                                value = timeRange.ifBlank { "anytime" }.replaceFirstChar { it.uppercase() },
                                expanded = openRow == "time",
                                onToggle = { toggleRow("time") }
                            ) {
                                ChipStrip {
                                    listOf("anytime", "morning", "afternoon", "evening").forEach { key ->
                                        FormChip(key.replaceFirstChar { it.uppercase() }, selected = timeRange == key, onClick = { timeRange = key })
                                    }
                                }
                            }
                            FormDivider()
                            SwitchRow(
                                icon = Icons.Rounded.Notifications,
                                tint = HabitColor.CORAL.color,
                                label = "Reminder",
                                checked = hasReminder,
                                onCheckedChange = { enabled ->
                                    focusManager.clearFocus()
                                    hasReminder = enabled
                                    if (enabled) {
                                        if (editableSlots.isEmpty()) editableSlots = listOf(EditableReminderSlot(hour = 9, minute = 0))
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (!granted) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                }
                            )
                            Reveal(visible = hasReminder) {
                                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                                    if (permissionDeniedHint) {
                                        Text(
                                            text = "Notifications are off for HabitTracker. Tap to turn them on.",
                                            style = AppType.Label,
                                            color = CobaltBlue,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                    )
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                        )
                                    }
                                    editableSlots.forEach { slot ->
                                        key(slot.id) {
                                            ReminderTimeRow(
                                                label = formatTime(context, slot.hour, slot.minute),
                                                canRemove = editableSlots.size > 1,
                                                onClick = { slotBeingSet = slot },
                                                onRemove = { editableSlots = editableSlots.filterNot { it.id == slot.id } }
                                            )
                                        }
                                    }
                                    ChipStrip {
                                        FormChip("Add a time", selected = false, onClick = {
                                            val last = editableSlots.lastOrNull()
                                            var nextHour = ((last?.hour ?: 6) + 3) % 24
                                            val nextMinute = last?.minute ?: 0
                                            var tries = 0
                                            while (editableSlots.any { it.hour == nextHour && it.minute == nextMinute } && tries < 24) {
                                                nextHour = (nextHour + 1) % 24
                                                tries++
                                            }
                                            slotBeingSet = EditableReminderSlot(hour = nextHour, minute = nextMinute)
                                        })
                                        FormChip("5 times a day", selected = false, onClick = {
                                            editableSlots = listOf(8, 11, 14, 17, 20).map { EditableReminderSlot(hour = it, minute = 0) }
                                        })
                                    }
                                    Text(
                                        "Sound",
                                        style = AppType.LabelStrong,
                                        color = SecondaryText,
                                        modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                                    )
                                    ChipStrip {
                                        listOf(
                                            Triple("Default", "", "Default"),
                                            Triple("Alarm", "alarm", "Alarm Sound"),
                                            Triple("Silent", "silent", "Silent")
                                        ).forEach { (label, uri, name) ->
                                            FormChip(label, selected = reminderRingtoneUri == uri, onClick = {
                                                reminderRingtoneUri = uri
                                                reminderRingtoneName = name
                                            })
                                        }
                                        val isCustom = reminderRingtoneUri !in listOf("", "alarm", "silent")
                                        FormChip(if (isCustom) reminderRingtoneName else "Choose…", selected = isCustom, onClick = {
                                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Reminder sound")
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                                if (reminderRingtoneUri.startsWith("content://")) {
                                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(reminderRingtoneUri))
                                                }
                                            }
                                            ringtonePickerLauncher.launch(intent)
                                        })
                                    }
                                }
                            }
                        }

                        // Everything optional
                        FormPanel {
                            ExpandingRow(
                                icon = Icons.Rounded.Folder,
                                tint = HabitColor.SKY.color,
                                label = "Group",
                                value = groupName,
                                expanded = openRow == "group",
                                onToggle = { toggleRow("group") }
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    customGroupList.forEach { group ->
                                        FormChip(group, selected = groupName == group, onClick = { groupName = group })
                                    }
                                    FormChip("New group…", selected = false, onClick = {
                                        newGroupInput = ""
                                        showNewGroupDialog = true
                                    })
                                }
                            }
                            FormDivider()
                            ExpandingRow(
                                icon = Icons.AutoMirrored.Rounded.Label,
                                tint = HabitColor.VIOLET.color,
                                label = "Tags",
                                value = when {
                                    !isSubscribed && selectedTags.isEmpty() -> "Pro"
                                    selectedTags.isEmpty() -> "None"
                                    else -> selectedTags.sorted().joinToString(", ")
                                },
                                expanded = openRow == "tags",
                                onToggle = { if (isSubscribed) toggleRow("tags") else onOpenPaywall() }
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (listOf("Essential", "Focus", "Energy", "Wellness", "Career") + selectedTags).distinct().forEach { tag ->
                                        FormChip(tag, selected = tag in selectedTags, onClick = {
                                            selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                                        })
                                    }
                                }
                                val addTag = {
                                    val tag = customTagInput.trim().removePrefix("#").replace(",", " ").trim()
                                    if (tag.isNotEmpty()) selectedTags = selectedTags + tag
                                    customTagInput = ""
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    InlineField(
                                        value = customTagInput,
                                        onValueChange = { customTagInput = it },
                                        placeholder = "New tag",
                                        modifier = Modifier.weight(1f)
                                    )
                                    QuietButton("Add", onClick = addTag, enabled = customTagInput.isNotBlank(), fillWidth = false)
                                }
                            }
                            FormDivider()
                            ExpandingRow(
                                icon = Icons.Rounded.Flag,
                                tint = HabitColor.GREEN.color,
                                label = "Ends",
                                value = when {
                                    useCustomTerm -> "After ${customTermDaysText.ifBlank { "…" }} days"
                                    termDays > 0 -> "After $termDays days"
                                    else -> "Never"
                                },
                                expanded = openRow == "ends",
                                onToggle = { toggleRow("ends") }
                            ) {
                                ChipStrip {
                                    listOf(0 to "Never", 21 to "21 days", 30 to "30 days", 90 to "90 days").forEach { (days, label) ->
                                        FormChip(label, selected = !useCustomTerm && termDays == days, onClick = {
                                            useCustomTerm = false
                                            termDays = days
                                        })
                                    }
                                    FormChip("Other", selected = useCustomTerm, onClick = { useCustomTerm = true })
                                }
                                if (useCustomTerm) {
                                    InlineField(
                                        value = customTermDaysText,
                                        onValueChange = { v -> customTermDaysText = v.filter { it.isDigit() }.take(4) },
                                        placeholder = "Number of days",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                    )
                                }
                            }
                            FormDivider()
                            ExpandingRow(
                                icon = Icons.Rounded.DateRange,
                                tint = HabitColor.TEAL.color,
                                label = "Goal period",
                                value = when (goalPeriodType) {
                                    "week" -> "Week"
                                    "month" -> "Month"
                                    "custom" -> "${goalPeriodDaysText.ifBlank { "…" }} days"
                                    else -> "Day"
                                },
                                expanded = openRow == "period",
                                onToggle = { toggleRow("period") }
                            ) {
                                ChipStrip {
                                    listOf("day" to "Day", "week" to "Week", "month" to "Month", "custom" to "Other").forEach { (key, label) ->
                                        FormChip(label, selected = goalPeriodType == key, onClick = {
                                            goalPeriodType = key
                                            goalPeriodDaysText = when (key) {
                                                "day" -> "1"
                                                "week" -> "7"
                                                "month" -> "30"
                                                else -> goalPeriodDaysText.ifBlank { "14" }
                                            }
                                        })
                                    }
                                }
                                if (goalPeriodType == "custom") {
                                    InlineField(
                                        value = goalPeriodDaysText,
                                        onValueChange = { v -> goalPeriodDaysText = v.filter { it.isDigit() }.take(4) },
                                        placeholder = "Number of days",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                    )
                                }
                            }
                            FormDivider()
                            SwitchRow(
                                icon = Icons.Rounded.EditNote,
                                tint = HabitColor.PINK.color,
                                label = "Ask for a note",
                                hint = "After each check-in",
                                checked = memoAfterCompletion,
                                onCheckedChange = { memoAfterCompletion = it }
                            )
                        }
                    }

                    PrimaryButton(
                        label = when {
                            title.isBlank() -> "Add a name to save"
                            existingHabit == null -> "Save habit"
                            else -> "Save changes"
                        },
                        onClick = { saveHabit() },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp)
                    )
                }
            }
        }
    }

    slotBeingSet?.let { slot ->
        val isNew = editableSlots.none { it.id == slot.id }
        TimePickerDialog(
            title = if (isNew) "Add a reminder" else "Reminder time",
            initialHour = slot.hour,
            initialMinute = slot.minute,
            onConfirm = { hour, minute ->
                val updated = slot.copy(hour = hour, minute = minute)
                editableSlots = (editableSlots.filterNot { it.id == slot.id } + updated).sortedBy { it.hour * 60 + it.minute }
                slotBeingSet = null
            },
            onDismiss = { slotBeingSet = null }
        )
    }

    if (showIconPicker) {
        HabitIconPickerDialog(
            currentCustomIcon = customIcon,
            habit = previewHabit,
            onSelect = { chosen ->
                customIcon = chosen
                showIconPicker = false
            },
            onDismiss = { showIconPicker = false }
        )
    }

    if (showNewGroupDialog) {
        val addGroup = {
            val trimmed = newGroupInput.trim()
            if (trimmed.isNotEmpty()) {
                if (trimmed !in customGroupList) customGroupList = customGroupList + trimmed
                groupName = trimmed
            }
            showNewGroupDialog = false
        }
        AppDialog(
            title = "New group",
            onDismiss = { showNewGroupDialog = false },
            buttons = {
                PrimaryButton("Add group", onClick = addGroup, enabled = newGroupInput.isNotBlank())
                QuietButton("Cancel", onClick = { showNewGroupDialog = false }, color = SecondaryText)
            }
        ) {
            AppTextField(
                value = newGroupInput,
                onValueChange = { newGroupInput = it },
                label = "Group name",
                showsLabel = false,
                placeholder = "For example, Garden",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
        }
    }
}

private val shortDayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

/** Weeks start on Monday across the app; days are stored as 0 = Sunday. */
private val weekOrder = listOf(1, 2, 3, 4, 5, 6, 0)

private fun repeatSummary(mode: String, days: Set<Int>, timesPerWeek: Int, monthDays: Set<Int>): String = when (mode) {
    "weekdays" -> when {
        days.isEmpty() || days.size == 7 -> "Every day"
        days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
        days == setOf(0, 6) -> "Weekends"
        else -> weekOrder.filter { it in days }.joinToString(", ") { shortDayNames[it] }
    }
    "times_per_week" -> if (timesPerWeek == 1) "Once a week" else "$timesPerWeek times a week"
    "month_days" -> "Monthly on " + monthDays.sorted().joinToString(", ")
    else -> "Every day"
}

@Composable
private fun EditableIcon(habit: Habit, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClickLabel = "Change icon", onClick = onClick)
            .semantics { contentDescription = "Icon" }
    ) {
        HabitIconTile(habit, size = 62.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(24.dp)
                .clip(CircleShape)
                .background(CardSurface)
                .padding(2.dp)
                .clip(CircleShape)
                .background(habit.color.color),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
private fun ColorRow(selected: HabitColor, onSelect: (HabitColor) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).selectableGroup()) {
        HabitColor.entries.forEach { option ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option) }
                    .semantics { contentDescription = option.label },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(option.color))
                if (option == selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** One reminder time; tapping it opens the time picker. */
@Composable
private fun ReminderTimeRow(label: String, canRemove: Boolean, onClick: () -> Unit, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Change time", onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(start = 66.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = AppType.Heading, color = CobaltBlue, modifier = Modifier.weight(1f))
        if (canRemove) AppIconButton(Icons.Rounded.Close, "Remove $label", onClick = onRemove, tint = MutedText)
    }
}

@Composable
private fun PresetBrowser(
    category: HabitPresetCategory,
    onCategoryChange: (HabitPresetCategory) -> Unit,
    onCreateOwn: () -> Unit,
    onPick: (HabitPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = remember(category) { HabitPresets.forCategory(category) }
    Column(modifier = modifier.fillMaxWidth()) {
        PrimaryButton(
            "Create your own",
            onClick = onCreateOwn,
            icon = Icons.Rounded.Add,
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp)
        )
        SectionTitle("Or start from an idea", Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 16.dp, bottom = 6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HabitPresetCategory.entries.forEach { option ->
                FormChip(option.label, selected = category == option, onClick = { onCategoryChange(option) }, background = CardSurface)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(remember(category) { ScrollState(0) })
                .padding(horizontal = ScreenPadding, vertical = 10.dp)
        ) {
            FormPanel {
                presets.forEachIndexed { index, preset ->
                    if (index > 0) FormDivider(74.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onPick(preset) }
                            .heightIn(min = 68.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HabitIconTile(Habit(title = preset.title, customIcon = preset.customIcon, type = preset.type.value))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.title, style = AppType.BodyStrong, color = PrimaryText)
                            Text(presetSummary(preset), style = AppType.Label, color = MutedText)
                        }
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

private fun presetSummary(preset: HabitPreset): String {
    val amount = if (preset.targetValue == 1 && preset.unit == "times") "Once" else "${preset.targetValue} ${preset.unit}"
    return if (preset.type == HabitType.QUIT) "Quit · limit ${preset.targetValue} ${preset.unit} a day" else "$amount a day"
}

@Composable
private fun HabitIconPickerDialog(
    currentCustomIcon: String,
    habit: Habit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showsEmoji by remember { mutableStateOf(currentCustomIcon.startsWith("emoji:")) }
    var customEmoji by remember { mutableStateOf("") }
    val color = habit.color

    FullScreenPage(
        title = "Choose an icon",
        onBack = onDismiss,
        closes = true,
        actions = { QuietButton("Automatic", onClick = { onSelect("") }, fillWidth = false) }
    ) {
        SegmentedControl(
            options = listOf(false, true),
            selected = showsEmoji,
            label = { if (it) "Emoji" else "Icons" },
            onSelect = { showsEmoji = it }
        )
        AppCard(padding = 10.dp, spacing = 4.dp) {
            if (showsEmoji) {
                HabitIconResolver.selectableEmojis.chunked(5).forEach { row ->
                    IconRow(row, { "emoji:$it" == currentCustomIcon }, { onSelect("emoji:$it") }, { "Emoji $it" }, color) {
                        Text(it, fontSize = 26.sp, lineHeight = 34.sp)
                    }
                }
            } else {
                HabitIconResolver.selectableIcons.chunked(5).forEach { row ->
                    IconRow(row, { "icon:${it.key}" == currentCustomIcon }, { onSelect("icon:${it.key}") }, { it.label }, color) {
                        Icon(it.icon, contentDescription = null, tint = color.color, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
        if (showsEmoji) {
            AppTextField(
                value = customEmoji,
                onValueChange = { customEmoji = it.take(16) },
                label = "Any other emoji",
                background = CardSurface,
                trailing = {
                    QuietButton(
                        "Use",
                        onClick = { onSelect("emoji:${customEmoji.trim()}") },
                        enabled = customEmoji.isNotBlank(),
                        fillWidth = false
                    )
                }
            )
        }
    }
}

@Composable
private fun <T> IconRow(
    items: List<T>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    color: HabitColor,
    content: @Composable (T) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { item ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .clip(ControlShape)
                    .background(if (isSelected(item)) color.tint else Color.Transparent)
                    .then(if (isSelected(item)) Modifier.border(2.dp, color.color, ControlShape) else Modifier)
                    .selectable(selected = isSelected(item), role = Role.RadioButton) { onSelect(item) }
                    .semantics { contentDescription = label(item) },
                contentAlignment = Alignment.Center
            ) { content(item) }
        }
        repeat(5 - items.size) { Spacer(Modifier.weight(1f)) }
    }
}
