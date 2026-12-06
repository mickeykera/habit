package com.habittracker.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.StreakCalculator
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.HabitIconResolver
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HabitDetailDialog(
    habit: Habit,
    logs: List<HabitLog>,
    selectedDate: LocalDate,
    onSaveMemo: (String) -> Unit,
    onStartTimer: () -> Unit,
    onEditHabit: () -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val logsByDate = remember(logs) { logs.associateBy { it.dateString } }
    val strength = remember(habit, logs, selectedDate) {
        StreakCalculator.calculateStrength(habit, selectedDate, logs)
    }
    val currentStreak = remember(habit, logs, selectedDate) {
        StreakCalculator.calculateStreak(habit, selectedDate, logs)
    }
    val bestStreak = remember(habit, logs, selectedDate) {
        StreakCalculator.calculateBestStreak(habit, today, logs)
    }

    val selectedDateStr = selectedDate.toString()
    var noteDraft by remember(habit.id, selectedDateStr) {
        mutableStateOf(logsByDate[selectedDateStr]?.memo ?: "")
    }
    val recentNotes = remember(logs) {
        logs.filter { it.memo.isNotBlank() }.sortedByDescending { it.dateString }.take(5)
    }
    val createdDate = remember(habit.createdAt) {
        Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(16.dp),
            color = PageGround
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        val emoji = HabitIconResolver.customEmoji(habit.customIcon)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CobaltBlue.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (emoji != null) {
                                Text(emoji, fontSize = 18.sp)
                            } else {
                                Icon(HabitIconResolver.iconFor(habit), contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column {
                            Text(habit.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
                            val meta = "${habit.habitType.displayName} · ${habit.groupName} · ${habit.timeRange.replaceFirstChar { it.uppercase() }}"
                            Text(meta, fontSize = 11.sp, color = MutedText)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedText, modifier = Modifier.size(18.dp))
                    }
                }

                // 3 KPI Tiles
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailMetricCard(modifier = Modifier.weight(1f), label = "Strength", value = "$strength%")
                    DetailMetricCard(modifier = Modifier.weight(1f), label = "Current", value = "${currentStreak}d")
                    DetailMetricCard(modifier = Modifier.weight(1f), label = "Best", value = "${bestStreak}d")
                }

                // 30-Day Mini Heatmap Grid (10 columns x 3 rows)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardSurface)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Last 30 Days", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                    val days = (29 downTo 0).map { today.minusDays(it.toLong()) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        days.chunked(10).forEach { rowDays ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowDays.forEach { d ->
                                    val log = logsByDate[d.toString()]
                                    val scheduled = habit.isScheduledOnDate(d)
                                    val color = when {
                                        !scheduled -> PageGround
                                        habit.habitType == HabitType.QUIT -> when {
                                            log?.isSlip == true -> NegativeRed
                                            d.isBefore(createdDate) && log == null -> PageGround
                                            else -> CobaltBlue
                                        }
                                        log?.isCompleted == true -> CobaltBlue
                                        log?.isSkipped == true -> Color(0xFFF59E0B)
                                        else -> Hairline.copy(alpha = 0.7f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(18.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(color),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = d.dayOfMonth.toString(),
                                            fontSize = 8.sp,
                                            color = if (color == CobaltBlue || color == NegativeRed) Color.White else MutedText,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Note Editor + Recent Journal Memos
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Journal & Notes", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Note for ${selectedDate}") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onSaveMemo(noteDraft.trim()) },
                        shape = CircleShape
                    ) {
                        Text("Save Note", fontSize = 12.sp, color = CobaltBlue)
                    }

                    if (recentNotes.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentNotes.forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CardSurface)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(entry.memo, fontSize = 12.sp, color = PrimaryText, modifier = Modifier.weight(1f))
                                    Text(entry.dateString, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MutedText)
                                }
                            }
                        }
                    }
                }

                // Bottom Actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (habit.habitType == HabitType.BUILD) {
                        Button(
                            onClick = {
                                onDismiss()
                                onStartTimer()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Focus Timer", color = CobaltLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEditHabit()
                        },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = SecondaryText, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Edit Habit", color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetricCard(modifier: Modifier = Modifier, label: String, value: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CardSurface)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = CobaltBlue)
        Text(label, fontSize = 10.sp, color = MutedText)
    }
}
