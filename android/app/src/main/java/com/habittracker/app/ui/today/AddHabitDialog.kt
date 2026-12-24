package com.habittracker.app.ui.today

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitPreset
import com.habittracker.app.data.HabitPresetCategory
import com.habittracker.app.data.HabitPresets
import com.habittracker.app.data.HabitType
import com.habittracker.app.data.ReminderSlot
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.HabitIconResolver
import com.habittracker.app.ui.components.WheelTimePicker
import java.time.LocalDate
import java.util.UUID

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
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val formScrollState = rememberScrollState()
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
    var customIcon by remember(existingHabit) { mutableStateOf(existingHabit?.customIcon ?: "") }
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
    var selectedSlotId by remember(existingHabit) { mutableStateOf(initialSlots.first().id) }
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

    val activeSlot = editableSlots.firstOrNull { it.id == selectedSlotId }
        ?: editableSlots.firstOrNull()
        ?: EditableReminderSlot(hour = 9, minute = 0)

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

    LaunchedEffect(hasReminder) {
        if (hasReminder && showCustomForm) {
            formScrollState.animateScrollTo(minOf(formScrollState.maxValue, formScrollState.value + 280))
        }
    }

    val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")
    val commonUnits = listOf("times", "glasses", "min", "hr", "pages", "kcal", "km", "steps", "kg", "cups")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(18.dp),
            color = PageGround
        ) {
            if (!showCustomForm) {
                // PRESET HABIT BROWSER
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add New Habit",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryText
                        )
                        TextButton(onClick = onDismiss) {
                            Text("Close", color = MutedText)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Category Tabs Line: Popular, Health, Sports, Lifestyle, Time, Quit
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HabitPresetCategory.entries.forEach { category ->
                            val isSelected = selectedPresetCategory == category
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) CobaltBlue else CardSurface)
                                    .border(1.dp, if (isSelected) CobaltBlue else Hairline, CircleShape)
                                    .clickable { selectedPresetCategory = category }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = category.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) CobaltLabel else PrimaryText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Preset Habits List
                    val presets = remember(selectedPresetCategory) {
                        HabitPresets.forCategory(selectedPresetCategory)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val presetEmoji = HabitIconResolver.customEmoji(preset.customIcon)
                            val presetIcon = HabitIconResolver.iconForCustomString(preset.customIcon)
                                ?: Icons.Default.AddCircle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CardSurface)
                                    .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                                    .clickable { applyPreset(preset) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PageGround),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (presetEmoji != null) {
                                        Text(presetEmoji, fontSize = 19.sp)
                                    } else {
                                        Icon(
                                            imageVector = presetIcon,
                                            contentDescription = null,
                                            tint = CobaltBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PrimaryText
                                    )
                                    Text(
                                        text = "${preset.targetValue} ${preset.unit} · ${preset.type.displayName}",
                                        fontSize = 12.sp,
                                        color = SecondaryText
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Custom Habit Button at Bottom
                    Button(
                        onClick = { resetToBlankCustom() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = CobaltLabel,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Custom Habit",
                            color = CobaltLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            } else {
                // FULL CUSTOM HABIT FORM
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (existingHabit == null) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(CardSurface)
                                        .clickable { showCustomForm = false },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to presets",
                                        tint = PrimaryText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (existingHabit == null) "Custom Habit" else "Edit Habit",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryText
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = MutedText)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(formScrollState),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Module 1: Left Customizable Icon/Emoji + Name & Description (optional)
                        FormSectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val emojiStr = HabitIconResolver.customEmoji(customIcon)
                                val previewHabit = Habit(title = title.ifBlank { "Habit" }, customIcon = customIcon, type = habitType.value)
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CobaltBlue.copy(alpha = 0.12f))
                                        .border(1.dp, CobaltBlue.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                        .clickable { showIconPicker = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (emojiStr != null) {
                                        Text(emojiStr, fontSize = 26.sp)
                                    } else {
                                        Icon(
                                            imageVector = HabitIconResolver.iconFor(previewHabit),
                                            contentDescription = "Choose Icon or Emoji",
                                            tint = CobaltBlue,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(CobaltBlue),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            tint = CobaltLabel,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = title,
                                        onValueChange = { title = it },
                                        label = { Text("Habit Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = CobaltBlue,
                                            unfocusedBorderColor = Hairline
                                        )
                                    )
                                    OutlinedTextField(
                                        value = description,
                                        onValueChange = { description = it },
                                        label = { Text("Description (optional)") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = CobaltBlue,
                                            unfocusedBorderColor = Hairline
                                        )
                                    )
                                }
                            }
                        }

                        // Module 2: Group System & Habit Tags (Pro)
                        FormSectionCard(title = "Group") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                customGroupList.forEach { grp ->
                                    val isSel = groupName == grp
                                    SelectPill(
                                        label = grp,
                                        selected = isSel,
                                        onClick = { groupName = grp }
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(PageGround)
                                        .border(1.dp, CobaltBlue.copy(alpha = 0.4f), CircleShape)
                                        .clickable {
                                            newGroupInput = ""
                                            showNewGroupDialog = true
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(13.dp))
                                    Text("+ Group", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CobaltBlue)
                                }
                            }
                        }

                        FormSectionCard(title = if (isSubscribed) "Habit Tags" else "Habit Tags · PRO") {
                            val presetTags = listOf("Essential", "Focus", "Energy", "Wellness", "Career")
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (presetTags + selectedTags).distinct().forEach { tag ->
                                    val isSel = selectedTags.contains(tag)
                                    SelectPill(
                                        label = "#$tag",
                                        selected = isSel,
                                        onClick = {
                                            if (!isSubscribed) {
                                                onOpenPaywall()
                                            } else {
                                                selectedTags = if (isSel) selectedTags - tag else selectedTags + tag
                                            }
                                        }
                                    )
                                }
                            }
                            if (isSubscribed) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = customTagInput,
                                        onValueChange = { customTagInput = it },
                                        label = { Text("Add custom tag") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    Button(
                                        onClick = {
                                            val t = customTagInput.trim().removePrefix("#")
                                            if (t.isNotEmpty()) {
                                                selectedTags = selectedTags + t
                                                customTagInput = ""
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                                        shape = CircleShape,
                                        enabled = customTagInput.isNotBlank()
                                    ) {
                                        Text("Add", color = CobaltLabel, fontSize = 12.sp)
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Upgrade to Pro to tag and organize habits.",
                                    fontSize = 11.sp,
                                    color = MutedText,
                                    modifier = Modifier.clickable { onOpenPaywall() }
                                )
                            }
                        }

                        // Module 3: Habit Type (Build or Quit)
                        FormSectionCard(title = "Habit Type") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(PageGround)
                                    .padding(4.dp)
                            ) {
                                HabitType.entries.forEach { type ->
                                    val isSelected = habitType == type
                                    val icon = if (type == HabitType.BUILD) Icons.Default.AddCircle else Icons.Default.Block
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(if (isSelected) CobaltBlue else Color.Transparent)
                                            .clickable { habitType = type }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isSelected) CobaltLabel else PrimaryText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = type.displayName,
                                                color = if (isSelected) CobaltLabel else PrimaryText,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Module 4: Goal Period (Day, Week, Month, Custom)
                        FormSectionCard(title = "Goal Period") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "day" to "Day Long",
                                    "week" to "Week Long",
                                    "month" to "Month Long",
                                    "custom" to "Custom"
                                ).forEach { (key, label) ->
                                    SelectPill(
                                        label = label,
                                        selected = goalPeriodType == key,
                                        onClick = {
                                            goalPeriodType = key
                                            goalPeriodDaysText = when (key) {
                                                "day" -> "1"
                                                "week" -> "7"
                                                "month" -> "30"
                                                else -> goalPeriodDaysText.ifBlank { "14" }
                                            }
                                        }
                                    )
                                }
                            }
                            if (goalPeriodType == "custom") {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = goalPeriodDaysText,
                                    onValueChange = { v -> goalPeriodDaysText = v.filter { it.isDigit() }.take(4) },
                                    label = { Text("Custom Period (Days)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }

                        // Module 5: Allowable Value & Units
                        FormSectionCard(title = "Allowable Value & Units") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Target Value", fontSize = 13.sp, color = SecondaryText)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircleIconStepButton(
                                        icon = Icons.Default.Remove,
                                        onClick = { if (targetValue > 1) targetValue-- }
                                    )
                                    Text(
                                        text = targetValue.toString(),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = PrimaryText,
                                        modifier = Modifier.width(44.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    CircleIconStepButton(
                                        icon = Icons.Default.Add,
                                        onClick = { targetValue++ }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                commonUnits.forEach { u ->
                                    SelectPill(
                                        label = u,
                                        selected = unit.equals(u, ignoreCase = true),
                                        onClick = { unit = u }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = unit,
                                onValueChange = { unit = it },
                                label = { Text("Unit") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CobaltBlue,
                                    unfocusedBorderColor = Hairline
                                )
                            )
                        }

                        // Module 6: Task Days (Everyday first, then weekdays, times/week, month day numbers)
                        FormSectionCard(title = "Task Days") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "everyday" to "Everyday",
                                    "weekdays" to "Days of Week",
                                    "times_per_week" to "Times / Week",
                                    "month_days" to "Month Days"
                                ).forEach { (key, label) ->
                                    SelectPill(
                                        label = label,
                                        selected = taskDaysMode == key,
                                        onClick = { taskDaysMode = key }
                                    )
                                }
                            }

                            when (taskDaysMode) {
                                "weekdays" -> {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        dayNames.forEachIndexed { index, name ->
                                            val isSel = selectedDays.contains(index)
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSel) CobaltBlue else PageGround)
                                                    .border(1.dp, if (isSel) CobaltBlue else Hairline, CircleShape)
                                                    .clickable {
                                                        selectedDays = if (isSel) selectedDays - index else selectedDays + index
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = name,
                                                    fontSize = 12.sp,
                                                    color = if (isSel) CobaltLabel else PrimaryText
                                                )
                                            }
                                        }
                                    }
                                }
                                "times_per_week" -> {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Days per week", fontSize = 13.sp, color = SecondaryText)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircleIconStepButton(
                                                icon = Icons.Default.Remove,
                                                onClick = { if (taskFrequencyCount > 1) taskFrequencyCount-- }
                                            )
                                            Text(
                                                text = "${taskFrequencyCount}× / wk",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = PrimaryText
                                            )
                                            CircleIconStepButton(
                                                icon = Icons.Default.Add,
                                                onClick = { if (taskFrequencyCount < 7) taskFrequencyCount++ }
                                            )
                                        }
                                    }
                                }
                                "month_days" -> {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Select day numbers of the month:", fontSize = 12.sp, color = MutedText)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        (1..31).forEach { dayNum ->
                                            val isSel = selectedMonthDays.contains(dayNum)
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSel) CobaltBlue else PageGround)
                                                    .border(1.dp, if (isSel) CobaltBlue else Hairline, CircleShape)
                                                    .clickable {
                                                        selectedMonthDays = if (isSel) {
                                                            if (selectedMonthDays.size > 1) selectedMonthDays - dayNum else selectedMonthDays
                                                        } else {
                                                            selectedMonthDays + dayNum
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = if (isSel) CobaltLabel else PrimaryText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Module 7: Time Range (Anytime, Morning, Afternoon, Evening)
                        FormSectionCard(title = "Time Range") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "anytime" to "Anytime",
                                    "morning" to "Morning",
                                    "afternoon" to "Afternoon",
                                    "evening" to "Evening"
                                ).forEach { (key, label) ->
                                    SelectPill(
                                        label = label,
                                        selected = timeRange == key,
                                        onClick = { timeRange = key }
                                    )
                                }
                            }
                        }

                        // Module 8: Reminders (Times + Ringtone)
                        FormSectionCard {
                            val toggleReminders = {
                                val enabled = !hasReminder
                                hasReminder = enabled
                                if (enabled) {
                                    if (editableSlots.isEmpty()) {
                                        val def = EditableReminderSlot(hour = 9, minute = 0)
                                        editableSlots = listOf(def)
                                        selectedSlotId = def.id
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        permissionDeniedHint = !granted
                                        if (!granted) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { toggleReminders() }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = null,
                                        tint = CobaltBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Reminders", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (hasReminder) {
                                                Modifier.background(CobaltBlue)
                                            } else {
                                                Modifier
                                                    .background(PageGround)
                                                    .border(1.5.dp, Hairline, CircleShape)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (hasReminder) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                        contentDescription = "Toggle Reminders",
                                        tint = if (hasReminder) CobaltLabel else MutedText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            if (hasReminder) {
                                Spacer(modifier = Modifier.height(10.dp))

                                if (permissionDeniedHint) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(PageGround)
                                            .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                            .clickable {
                                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                                context.startActivity(intent)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Notifications are disabled for HabitTracker. Tap here to allow alerts in Settings.",
                                            fontSize = 11.sp,
                                            color = SecondaryText
                                        )
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Times (${editableSlots.size})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MutedText,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(CobaltBlue)
                                                .clickable {
                                                    val last = editableSlots.lastOrNull()
                                                    var nextHour = ((last?.hour ?: 8) + 3) % 24
                                                    val nextMin = last?.minute ?: 0
                                                    var tries = 0
                                                    while (editableSlots.any { it.hour == nextHour && it.minute == nextMin } && tries < 24) {
                                                        nextHour = (nextHour + 1) % 24
                                                        tries++
                                                    }
                                                    val candidate = EditableReminderSlot(hour = nextHour, minute = nextMin)
                                                    editableSlots = editableSlots + candidate
                                                    selectedSlotId = candidate.id
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.AddAlarm, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(13.dp))
                                            Text("Add Time", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CobaltLabel)
                                        }

                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(PageGround)
                                                .border(1.dp, Hairline, CircleShape)
                                                .clickable {
                                                    val preset = listOf(8, 11, 14, 17, 20).map {
                                                        EditableReminderSlot(hour = it, minute = 0)
                                                    }
                                                    editableSlots = preset
                                                    selectedSlotId = preset.first().id
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(12.dp))
                                            Text("5× Day", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CobaltBlue)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    editableSlots.forEach { slot ->
                                        val isSelected = slot.id == activeSlot.id
                                        val displayLabel = slot.toReminderSlot().formatted(is24Hour)
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (isSelected) CobaltBlue else PageGround)
                                                .border(1.dp, if (isSelected) CobaltBlue else Hairline, CircleShape)
                                                .clickable { selectedSlotId = slot.id }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = if (isSelected) CobaltLabel else CobaltBlue,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = displayLabel,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = FontFamily.Monospace,
                                                color = if (isSelected) CobaltLabel else PrimaryText
                                            )
                                            if (editableSlots.size > 1) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove reminder",
                                                    tint = if (isSelected) CobaltLabel else MutedText,
                                                    modifier = Modifier
                                                        .size(15.dp)
                                                        .clickable {
                                                            val remaining = editableSlots.filterNot { it.id == slot.id }
                                                            editableSlots = remaining
                                                            if (selectedSlotId == slot.id) {
                                                                selectedSlotId = remaining.firstOrNull()?.id ?: ""
                                                            }
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                WheelTimePicker(
                                    hour = activeSlot.hour,
                                    minute = activeSlot.minute,
                                    onTimeChanged = { newH, newM ->
                                        editableSlots = editableSlots.map {
                                            if (it.id == activeSlot.id) it.copy(hour = newH, minute = newM) else it
                                        }
                                    }
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // Ringtone selection
                                Text("Ringtone / Sound", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = SecondaryText)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SelectPill(
                                        label = "Default",
                                        selected = reminderRingtoneUri.isEmpty(),
                                        onClick = {
                                            reminderRingtoneUri = ""
                                            reminderRingtoneName = "Default"
                                        }
                                    )
                                    SelectPill(
                                        label = "Alarm Sound",
                                        selected = reminderRingtoneUri == "alarm",
                                        onClick = {
                                            reminderRingtoneUri = "alarm"
                                            reminderRingtoneName = "Alarm Sound"
                                        }
                                    )
                                    SelectPill(
                                        label = "Silent",
                                        selected = reminderRingtoneUri == "silent",
                                        onClick = {
                                            reminderRingtoneUri = "silent"
                                            reminderRingtoneName = "Silent"
                                        }
                                    )
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(PageGround)
                                            .border(1.dp, CobaltBlue.copy(alpha = 0.45f), CircleShape)
                                            .clickable {
                                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Reminder Ringtone")
                                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                                    if (reminderRingtoneUri.startsWith("content://")) {
                                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(reminderRingtoneUri))
                                                    }
                                                }
                                                ringtonePickerLauncher.launch(intent)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = if (reminderRingtoneUri.startsWith("content://")) reminderRingtoneName else "Pick Ringtone",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CobaltBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Module 9: Memo After Completion & Chart Type
                        FormSectionCard(title = "Post-Completion & Analytics") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { memoAfterCompletion = !memoAfterCompletion }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Memo After Completion", fontSize = 14.sp, color = PrimaryText)
                                    Text("Ask for a short note when checked in.", fontSize = 11.sp, color = MutedText)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (memoAfterCompletion) {
                                                Modifier.background(CobaltBlue)
                                            } else {
                                                Modifier
                                                    .background(PageGround)
                                                    .border(1.5.dp, Hairline, CircleShape)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (memoAfterCompletion) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.BarChart, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                                Text("Chart Type", fontSize = 13.sp, color = PrimaryText, fontWeight = FontWeight.Medium)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "bar" to "Bar",
                                    "line" to "Line",
                                    "calendar" to "Calendar",
                                    "ring" to "Ring"
                                ).forEach { (key, label) ->
                                    SelectPill(
                                        label = label,
                                        selected = chartType == key,
                                        onClick = { chartType = key }
                                    )
                                }
                            }
                        }

                        // Module 10: Habit Term
                        FormSectionCard(title = "Habit Term") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0 to "Ongoing", 21 to "21 Days", 30 to "30 Days", 90 to "90 Days").forEach { (days, label) ->
                                    SelectPill(
                                        label = label,
                                        selected = !useCustomTerm && termDays == days,
                                        onClick = {
                                            useCustomTerm = false
                                            termDays = days
                                        }
                                    )
                                }
                                SelectPill(
                                    label = "Custom",
                                    selected = useCustomTerm,
                                    onClick = { useCustomTerm = true }
                                )
                            }
                            if (useCustomTerm) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customTermDaysText,
                                    onValueChange = { v -> customTermDaysText = v.filter { it.isDigit() }.take(4) },
                                    label = { Text("Term Duration (Days)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Save Button at Bottom of Page
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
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
                                    customIcon = customIcon,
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
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        shape = CircleShape,
                        enabled = title.isNotBlank()
                    ) {
                        Text(
                            text = if (existingHabit == null) "Save Habit" else "Update Habit",
                            color = CobaltLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (showIconPicker) {
        HabitIconPickerDialog(
            currentCustomIcon = customIcon,
            onSelect = { chosen ->
                customIcon = chosen
                showIconPicker = false
            },
            onDismiss = { showIconPicker = false }
        )
    }

    if (showNewGroupDialog) {
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            containerColor = PageGround,
            title = { Text("New Group", fontWeight = FontWeight.SemiBold, color = PrimaryText) },
            text = {
                OutlinedTextField(
                    value = newGroupInput,
                    onValueChange = { newGroupInput = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newGroupInput.trim()
                        if (trimmed.isNotEmpty()) {
                            if (!customGroupList.contains(trimmed)) {
                                customGroupList = customGroupList + trimmed
                            }
                            groupName = trimmed
                        }
                        showNewGroupDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = CircleShape
                ) {
                    Text("Add", color = CobaltLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) {
                    Text("Cancel", color = MutedText)
                }
            }
        )
    }
}

@Composable
private fun FormSectionCard(
    title: String? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        if (title != null) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SecondaryText
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        content()
    }
}

@Composable
private fun SelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) CobaltBlue else PageGround)
            .border(1.dp, if (selected) CobaltBlue else Hairline, CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) CobaltLabel else PrimaryText
        )
    }
}

@Composable
private fun CircleIconStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(PageGround)
            .border(1.dp, Hairline, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = PrimaryText, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitIconPickerDialog(
    currentCustomIcon: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(if (currentCustomIcon.startsWith("emoji:")) 1 else 0) }
    var customEmojiText by remember {
        mutableStateOf(HabitIconResolver.customEmoji(currentCustomIcon) ?: "")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(16.dp),
            color = PageGround
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Choose Icon or Emoji", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
                    TextButton(onClick = { onSelect("") }) {
                        Text("Auto", color = CobaltBlue)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(CardSurface)
                        .padding(4.dp)
                ) {
                    listOf("Icons", "Emoji").forEachIndexed { idx, label ->
                        val sel = tabIndex == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (sel) CobaltBlue else Color.Transparent)
                                .clickable { tabIndex = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sel) CobaltLabel else PrimaryText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (tabIndex == 0) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HabitIconResolver.selectableIcons.forEach { option ->
                                val isSel = currentCustomIcon == "icon:${option.key}"
                                Column(
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) CobaltBlue.copy(alpha = 0.12f) else CardSurface)
                                        .border(1.dp, if (isSel) CobaltBlue else Hairline, RoundedCornerShape(10.dp))
                                        .clickable { onSelect("icon:${option.key}") }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(option.icon, contentDescription = option.label, tint = CobaltBlue, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(option.label, fontSize = 10.sp, color = SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customEmojiText,
                                onValueChange = { customEmojiText = it.take(16) },
                                label = { Text("Any Emoji") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val trimmed = customEmojiText.trim()
                                    if (trimmed.isNotEmpty()) onSelect("emoji:$trimmed")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                                shape = CircleShape,
                                enabled = customEmojiText.trim().isNotEmpty()
                            ) {
                                Text("Use", color = CobaltLabel)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HabitIconResolver.selectableEmojis.forEach { emoji ->
                                val isSel = currentCustomIcon == "emoji:$emoji"
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) CobaltBlue.copy(alpha = 0.15f) else CardSurface)
                                        .border(1.dp, if (isSel) CobaltBlue else Hairline, RoundedCornerShape(10.dp))
                                        .clickable { onSelect("emoji:$emoji") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = MutedText)
                    }
                }
            }
        }
    }
}
