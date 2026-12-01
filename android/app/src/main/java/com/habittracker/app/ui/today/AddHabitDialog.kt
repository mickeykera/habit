package com.habittracker.app.ui.today

import android.Manifest
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import java.util.Locale

@Composable
fun AddHabitDialog(
    existingHabit: Habit? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, type: HabitType, days: List<Int>, reminderHour: Int?, reminderMinute: Int?) -> Unit
) {
    val context = LocalContext.current
    var title by remember(existingHabit) { mutableStateOf(existingHabit?.title ?: "") }
    var habitType by remember(existingHabit) { mutableStateOf(existingHabit?.habitType ?: HabitType.BUILD) }
    var isDaily by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.isEmpty() ?: true)
    }
    var selectedDays by remember(existingHabit) {
        mutableStateOf(existingHabit?.getScheduleDayList()?.toSet() ?: emptySet())
    }
    var hasReminder by remember(existingHabit) {
        mutableStateOf(existingHabit?.reminderHour != null && existingHabit.reminderMinute != null)
    }
    var reminderHour by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.reminderHour ?: 9)
    }
    var reminderMinute by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.reminderMinute ?: 0)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            hasReminder = false
        }
    }

    val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")

    fun openTimePicker() {
        TimePickerDialog(
            context,
            { _, selectedHour, selectedMinute ->
                reminderHour = selectedHour
                reminderMinute = selectedMinute
            },
            reminderHour,
            reminderMinute,
            DateFormat.is24HourFormat(context)
        ).show()
    }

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
            Column(modifier = Modifier.fillMaxWidth()) {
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

                Spacer(modifier = Modifier.height(16.dp))

                // Type picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(CardSurface)
                        .padding(4.dp)
                ) {
                    HabitType.entries.forEach { type ->
                        val isSelected = habitType == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (isSelected) CobaltBlue else Color.Transparent)
                                .clickable { habitType = type }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = type.displayName,
                                color = if (isSelected) CobaltLabel else PrimaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily Schedule", fontSize = 14.sp, color = PrimaryText)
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

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reminder", fontSize = 14.sp, color = PrimaryText)
                    Switch(
                        checked = hasReminder,
                        onCheckedChange = { enabled ->
                            hasReminder = enabled
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CobaltBlue)
                    )
                }

                if (hasReminder) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardSurface)
                            .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                            .clickable { openTimePicker() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = CobaltBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Reminder Time", fontSize = 13.sp, color = PrimaryText)
                        }
                        Text(
                            text = String.format(Locale.getDefault(), "%02d:%02d", reminderHour, reminderMinute),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = CobaltBlue
                        )
                    }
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
                            if (hasReminder) reminderHour else null,
                            if (hasReminder) reminderMinute else null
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
