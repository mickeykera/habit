package com.habittracker.app.ui.today

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.habittracker.app.data.Habit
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
import com.habittracker.app.ui.components.WheelTimePicker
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
    onDismiss: () -> Unit,
    onSave: (title: String, type: HabitType, days: List<Int>, reminderSlots: List<ReminderSlot>) -> Unit
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val scrollState = rememberScrollState()

    var title by remember(existingHabit) { mutableStateOf(existingHabit?.title ?: "") }
    var habitType by remember(existingHabit) { mutableStateOf(existingHabit?.habitType ?: HabitType.BUILD) }
    var isDaily by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.isEmpty() ?: true)
    }
    var selectedDays by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.toSet() ?: emptySet())
    }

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
    var permissionDeniedHint by remember { mutableStateOf(false) }

    val activeSlot = editableSlots.firstOrNull { it.id == selectedSlotId }
        ?: editableSlots.firstOrNull()
        ?: EditableReminderSlot(hour = 9, minute = 0)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDeniedHint = !granted
    }

    LaunchedEffect(hasReminder) {
        if (hasReminder) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(16.dp),
            color = PageGround
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Text(
                    text = if (existingHabit == null) "New Habit" else "Edit Habit",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryText
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CobaltBlue,
                            unfocusedBorderColor = Hairline
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Type toggle buttons with icons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(CardSurface)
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Daily schedule toggle (compact circle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isDaily = !isDaily }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = CobaltBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Daily Schedule", fontSize = 14.sp, color = PrimaryText)
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isDaily) {
                                        Modifier.background(CobaltBlue)
                                    } else {
                                        Modifier
                                            .background(CardSurface)
                                            .border(1.5.dp, Hairline, CircleShape)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDaily) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Daily Schedule Enabled",
                                    tint = CobaltLabel,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    if (!isDaily) {
                        Spacer(modifier = Modifier.height(8.dp))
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
                                        .background(if (isSel) CobaltBlue else CardSurface)
                                        .border(1.dp, Hairline, CircleShape)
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

                    Spacer(modifier = Modifier.height(10.dp))

                    // Multiple reminders toggle (compact circle with bell icon)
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
                            .padding(vertical = 6.dp),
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
                            Text("Reminders", fontSize = 14.sp, color = PrimaryText)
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
                                            .background(CardSurface)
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
                        Spacer(modifier = Modifier.height(8.dp))

                        if (permissionDeniedHint) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardSurface)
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
                                    Icon(
                                        imageVector = Icons.Default.AddAlarm,
                                        contentDescription = null,
                                        tint = CobaltLabel,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("Add Time", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CobaltLabel)
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(CardSurface)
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
                                    Icon(
                                        imageVector = Icons.Default.WaterDrop,
                                        contentDescription = null,
                                        tint = CobaltBlue,
                                        modifier = Modifier.size(12.dp)
                                    )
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
                                        .background(if (isSelected) CobaltBlue else CardSurface)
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

                        if (editableSlots.size > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap a time above to adjust it on the wheel",
                                fontSize = 11.sp,
                                color = MutedText
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // iPhone-style rotating dial for the selected reminder time
                        WheelTimePicker(
                            hour = activeSlot.hour,
                            minute = activeSlot.minute,
                            onTimeChanged = { newH, newM ->
                                editableSlots = editableSlots.map {
                                    if (it.id == activeSlot.id) it.copy(hour = newH, minute = newM) else it
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = MutedText)
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val finalSlots = if (hasReminder) {
                                    editableSlots.map { it.toReminderSlot() }.distinct().sorted()
                                } else {
                                    emptyList()
                                }
                                onSave(
                                    title.trim(),
                                    habitType,
                                    if (isDaily) emptyList() else selectedDays.toList().sorted(),
                                    finalSlots
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        shape = CircleShape,
                        enabled = title.isNotBlank()
                    ) {
                        Text(if (existingHabit == null) "Save" else "Update", color = CobaltLabel)
                    }
                }
            }
        }
    }
}
