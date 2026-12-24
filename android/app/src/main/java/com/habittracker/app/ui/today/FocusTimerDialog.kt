package com.habittracker.app.ui.today

import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppMotion
import com.habittracker.app.ui.components.rememberReducedMotion
import kotlinx.coroutines.delay
import java.util.Locale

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
    val progress = 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    val animatedSweep by animateFloatAsState(
        targetValue = (1f - progress) * 360f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 80 else 280,
            easing = AppMotion.UiEaseOut
        ),
        label = "focusSweep"
    )

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formattedClock = String.format(Locale.US, "%02d:%02d", mins, secs)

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
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(20.dp))
                        Text("Focus Timer", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedText, modifier = Modifier.size(18.dp))
                    }
                }

                // Target Habit Selector
                if (buildHabits.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        buildHabits.forEach { h ->
                            val isSel = h.id == selectedHabitId
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSel) CobaltBlue else CardSurface)
                                    .border(1.dp, if (isSel) CobaltBlue else Hairline, CircleShape)
                                    .clickable { selectedHabitId = h.id }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = h.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSel) CobaltLabel else PrimaryText
                                )
                            }
                        }
                    }
                }

                // Duration Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { m ->
                        val isSel = selectedMinutes == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) CobaltBlue.copy(alpha = 0.12f) else CardSurface)
                                .border(1.dp, if (isSel) CobaltBlue else Hairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    isRunning = false
                                    selectedMinutes = m
                                    remainingSeconds = m * 60
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${m}m",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSel) CobaltBlue else SecondaryText
                            )
                        }
                    }
                }

                // Circular Countdown Ring
                Box(
                    modifier = Modifier.size(176.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = Hairline,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = CobaltBlue,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formattedClock,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = PrimaryText
                        )
                        Text(
                            text = when {
                                remainingSeconds == 0 -> "Session Complete"
                                isRunning -> "Focusing..."
                                else -> "Ready"
                            },
                            fontSize = 11.sp,
                            color = if (remainingSeconds == 0) CobaltBlue else MutedText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Controls Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            isRunning = false
                            remainingSeconds = selectedMinutes * 60
                        },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = SecondaryText, modifier = Modifier.size(18.dp))
                    }

                    Button(
                        onClick = {
                            if (remainingSeconds == 0) {
                                remainingSeconds = selectedMinutes * 60
                            }
                            endsAtMs = SystemClock.elapsedRealtime() + remainingSeconds * 1000L
                            isRunning = !isRunning
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isRunning) "Pause" else "Start",
                            tint = CobaltLabel,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isRunning) " Pause" else " Start",
                            color = CobaltLabel,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            selectedMinutes += 5
                            remainingSeconds += 5 * 60
                            endsAtMs += 5 * 60 * 1000L
                        },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add 5m", tint = CobaltBlue, modifier = Modifier.size(16.dp))
                        Text("5m", fontSize = 12.sp, color = CobaltBlue, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (selectedHabit != null) {
                    Button(
                        onClick = {
                            val elapsedMins = maxOf(1, ((totalSeconds - remainingSeconds) + 59) / 60).let {
                                if (remainingSeconds == totalSeconds) selectedMinutes else it
                            }
                            onCompleteSession(selectedHabit, elapsedMins)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryText),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = PageGround, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Complete \"${selectedHabit.title}\" & Log", color = PageGround, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "Add a Build habit in Today to log timed focus sessions.",
                        fontSize = 12.sp,
                        color = MutedText
                    )
                }
            }
        }
    }
}
