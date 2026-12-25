package com.habittracker.app.ui.today

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.ProgressRing
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter

@Composable
fun FocusTimerDialog(
    habits: List<Habit>,
    initialHabit: Habit? = null,
    onCompleteSession: (Habit, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val buildHabits = remember(habits) { habits.filter { !it.isArchived && it.habitType == HabitType.BUILD } }
    var selectedHabitId by remember(initialHabit, buildHabits) {
        mutableStateOf(initialHabit?.id ?: buildHabits.firstOrNull()?.id)
    }
    val selectedHabit = buildHabits.firstOrNull { it.id == selectedHabitId }

    val presets = listOf(5, 10, 15, 25, 45)
    var selectedMinutes by remember { mutableIntStateOf(15) }
    var remainingSeconds by remember { mutableIntStateOf(15 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    // Counts down to a fixed end time, so the timer stays right while the app is in the background
    var endsAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isRunning, endsAtMs) {
        while (isRunning) {
            val leftMs = endsAtMs - SystemClock.elapsedRealtime()
            remainingSeconds = ((leftMs + 999L) / 1000L).toInt().coerceAtLeast(0)
            if (remainingSeconds == 0) isRunning = false else delay(200L)
        }
    }

    val totalSeconds = maxOf(60, selectedMinutes * 60)
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formattedClock = String.format(Locale.US, "%02d:%02d", mins, secs)

    val color = selectedHabit?.color?.color ?: CobaltBlue
    val isFinished = remainingSeconds == 0

    FullScreenPage(
        title = "Focus timer",
        onBack = onDismiss,
        closes = true,
        footer = {
            if (selectedHabit != null) {
                PrimaryButton(
                    label = if (isFinished) "Finish and check in" else "Check in now",
                    icon = Icons.Rounded.Check,
                    onClick = {
                        val elapsedMins = maxOf(1, ((totalSeconds - remainingSeconds) + 59) / 60).let {
                            if (remainingSeconds == totalSeconds) selectedMinutes else it
                        }
                        onCompleteSession(selectedHabit, elapsedMins)
                        onDismiss()
                    }
                )
            } else {
                Text(
                    "Add a habit to log your focus time against it.",
                    style = AppType.Label,
                    color = SecondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        if (buildHabits.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                buildHabits.forEach { habit ->
                    FormChip(
                        label = habit.title,
                        selected = habit.id == selectedHabitId,
                        background = CardSurface,
                        selectedColor = habit.color.color,
                        onClick = { selectedHabitId = habit.id }
                    )
                }
            }
        }

        ProgressRing(
            progress = remainingSeconds.toFloat() / totalSeconds,
            color = color,
            size = 264.dp,
            strokeWidth = 14.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formattedClock, style = AppType.Figure.copy(fontSize = 56.sp, lineHeight = 64.sp), color = PrimaryText, maxLines = 1)
                Text(
                    text = when {
                        isFinished -> "Time's up"
                        isRunning -> "Focusing"
                        remainingSeconds < totalSeconds -> "Paused"
                        else -> "Ready"
                    },
                    style = AppType.Body,
                    color = if (isFinished) color else SecondaryText
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimerButton(Icons.Rounded.Replay, "Start over", 56.dp, CardSurface, PrimaryText) {
                isRunning = false
                remainingSeconds = selectedMinutes * 60
            }
            TimerButton(
                icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = if (isRunning) "Pause" else "Start",
                size = 80.dp,
                background = color,
                tint = Color.White
            ) {
                if (remainingSeconds == 0) {
                    remainingSeconds = selectedMinutes * 60
                }
                endsAtMs = SystemClock.elapsedRealtime() + remainingSeconds * 1000L
                isRunning = !isRunning
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CardSurface)
                    .clickable(role = Role.Button) {
                        selectedMinutes += 5
                        remainingSeconds += 5 * 60
                        endsAtMs += 5 * 60 * 1000L
                    }
                    .semantics { contentDescription = "Add 5 minutes" },
                contentAlignment = Alignment.Center
            ) {
                Text("+5", style = AppType.Section, color = PrimaryText, modifier = Modifier.clearAndSetSemantics {})
            }
        }

        AppCard(spacing = 4.dp, padding = 14.dp) {
            Text("Minutes", style = AppType.LabelStrong, color = SecondaryText)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { minutes ->
                    FormChip("$minutes", selected = selectedMinutes == minutes, modifier = Modifier.weight(1f), onClick = {
                        isRunning = false
                        selectedMinutes = minutes
                        remainingSeconds = minutes * 60
                    })
                }
            }
        }
    }
}

@Composable
private fun TimerButton(icon: ImageVector, label: String, size: Dp, background: Color, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}
