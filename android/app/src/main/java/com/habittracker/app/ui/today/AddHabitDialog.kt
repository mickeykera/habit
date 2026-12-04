package com.habittracker.app.ui.today

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.habittracker.app.ui.components.WheelTimePicker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddHabitDialog(
    existingHabit: Habit? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, type: HabitType, days: List<Int>, reminderSlots: List<ReminderSlot>) -> Unit
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    var title by remember(existingHabit) { mutableStateOf(existingHabit?.title ?: "") }
    var habitType by remember(existingHabit) { mutableStateOf(existingHabit?.habitType ?: HabitType.BUILD) }
    var isDaily by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.isEmpty() ?: true)
    }
    var selectedDays by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.toSet() ?: emptySet())
    }

    val initialSlots = remember(existingHabit) {
        existingHabit?.getReminderSlots().orEmpty().ifEmpty { listOf(ReminderSlot(9, 0)) }
    }
    var hasReminder by remember(existingHabit) {
        mutableStateOf(existingHabit?.getReminderSlots()?.isNotEmpty() == true)
    }
    var reminderSlots by remember(existingHabit) { mutableStateOf(initialSlots) }
    var selectedSlotKey by remember(existingHabit) { mutableStateOf(initialSlots.first().storageKey) }

    val activeSlot = reminderSlots.firstOrNull { it.storageKey == selectedSlotKey }
        ?: reminderSlots.firstOrNull()
        ?: ReminderSlot(9, 0)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            hasReminder = false
        }
    }

    val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageGround,
        shape = RoundedCornerShape(12.dp),
        title = {
            Text(
                text = if (existingHabit == null) "New Habit" else "Edit Habit",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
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

                // Daily schedule toggle with icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    Switch(
                        checked = isDaily,
                        onCheckedChange = { isDaily = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = CobaltBlue)
                    )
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
                                    .size(32.dp)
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

                // Multiple reminders toggle with icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    Switch(
                        checked = hasReminder,
                        onCheckedChange = { enabled ->
                            hasReminder = enabled
                            if (enabled) {
                                if (reminderSlots.isEmpty()) {
                                    val def = ReminderSlot(9, 0)
                                    reminderSlots = listOf(def)
                                    selectedSlotKey = def.storageKey
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CobaltBlue)
                    )
                }

                if (hasReminder) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Times (${reminderSlots.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MutedText
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(CobaltBlue)
                                    .clickable {
                                        var nextHour = ((reminderSlots.lastOrNull()?.hour ?: 8) + 3) % 24
                                        val nextMin = reminderSlots.lastOrNull()?.minute ?: 0
                                        var candidate = ReminderSlot(nextHour, nextMin)
                                        var tries = 0
                                        while (reminderSlots.contains(candidate) && tries < 24) {
                                            nextHour = (nextHour + 1) % 24
                                            candidate = ReminderSlot(nextHour, nextMin)
                                            tries++
                                        }
                                        reminderSlots = (reminderSlots + candidate).distinct().sorted()
                                        selectedSlotKey = candidate.storageKey
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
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
                                        val preset = listOf(8, 11, 14, 17, 20).map { ReminderSlot(it, 0) }
                                        reminderSlots = preset
                                        selectedSlotKey = preset.first().storageKey
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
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
                        reminderSlots.forEach { slot ->
                            val isSelected = slot.storageKey == activeSlot.storageKey
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) CobaltBlue else CardSurface)
                                    .border(1.dp, if (isSelected) CobaltBlue else Hairline, CircleShape)
                                    .clickable { selectedSlotKey = slot.storageKey }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = if (isSelected) CobaltLabel else CobaltBlue,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = slot.formatted(is24Hour),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isSelected) CobaltLabel else PrimaryText
                                )
                                if (reminderSlots.size > 1) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove reminder",
                                        tint = if (isSelected) CobaltLabel else MutedText,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable {
                                                val remaining = reminderSlots.filterNot { it.storageKey == slot.storageKey }
                                                reminderSlots = remaining
                                                if (selectedSlotKey == slot.storageKey) {
                                                    selectedSlotKey = remaining.firstOrNull()?.storageKey ?: ""
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // iPhone-style rotating dial for the selected reminder time
                    WheelTimePicker(
                        hour = activeSlot.hour,
                        minute = activeSlot.minute,
                        onTimeChanged = { newH, newM ->
                            val updated = ReminderSlot(newH, newM)
                            val updatedList = reminderSlots.map {
                                if (it.storageKey == activeSlot.storageKey) updated else it
                            }.distinct().sorted()
                            reminderSlots = updatedList
                            selectedSlotKey = updated.storageKey
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            habitType,
                            if (isDaily) emptyList() else selectedDays.toList().sorted(),
                            if (hasReminder) reminderSlots.distinct().sorted() else emptyList()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                shape = CircleShape,
                enabled = title.isNotBlank()
            ) {
                Text(if (existingHabit == null) "Save" else "Update", color = CobaltLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedText)
            }
        }
    )
}
