package com.habittracker.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.color
import com.habittracker.app.health.HealthMetricsSnapshot
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.BlueTint
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PositiveGreen
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TrackSurface
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.ControlShape
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.NavRow
import com.habittracker.app.ui.components.ProTag
import com.habittracker.app.ui.components.ProgressBar
import com.habittracker.app.ui.components.QuietButton
import com.habittracker.app.ui.components.RateBars
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.SecondaryButton
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.StatCell
import com.habittracker.app.ui.components.dayCount
import com.habittracker.app.ui.components.rememberCurrentDate
import com.habittracker.app.ui.components.weekdayInitials
import com.habittracker.app.ui.today.FormPanel
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filter

/** Moods are stored as these emoji; the words are for people who can't see them. */
private val moodScale = listOf("\uD83D\uDE0A" to "Great", "\uD83D\uDE42" to "Good", "\uD83D\uDE10" to "Okay", "\uD83D\uDE14" to "Low", "\uD83D\uDE34" to "Tired")

@Composable
internal fun WellbeingPage(
    health: HealthMetricsSnapshot,
    isSyncing: Boolean,
    moods: Map<Int, String>,
    weekStart: LocalDate,
    isSubscribed: Boolean,
    onMood: (day: Int, mood: String?) -> Unit,
    onConnect: () -> Unit,
    onOpenPaywall: () -> Unit,
    onDismiss: () -> Unit
) {
    val today = rememberCurrentDate()
    val provider = health.deviceProfile?.provider?.displayName ?: "your health app"
    FullScreenPage(title = "Mood and stress", onBack = onDismiss) {
        MoodCard(moods, weekStart, today, isSubscribed, onMood, onOpenPaywall)

        AppCard(spacing = 14.dp) {
            SectionTitle("Stress")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCell(health.todayStressAverage?.toString() ?: "–", "Today", Modifier.weight(1f))
                StatCell(health.yesterdayStressAverage?.toString() ?: "–", "Yesterday", Modifier.weight(1f))
                StatCell(health.restingHeartRateBpm?.let { "$it bpm" } ?: "–", "Resting heart", Modifier.weight(1f))
            }
            Text(
                text = if (health.hasPermission) health.statusMessage else "Set up $provider to fill this in from your watch or phone.",
                style = AppType.Label,
                color = SecondaryText
            )
            SecondaryButton(
                label = when {
                    isSyncing -> "Updating…"
                    health.hasPermission -> "Update from $provider"
                    else -> "Set up $provider"
                },
                onClick = onConnect,
                enabled = !isSyncing
            )
        }

        if (isSubscribed) {
            StressHistoryCard(health, today)
            HeartVariabilityCard(health)
        } else {
            FormPanel {
                NavRow(
                    icon = Icons.Rounded.MonitorHeart,
                    title = "Stress history",
                    hint = "30 days of stress and heart rate variability",
                    onClick = onOpenPaywall,
                    trailing = { ProTag() }
                )
            }
        }
    }
}

@Composable
private fun MoodCard(
    moods: Map<Int, String>,
    weekStart: LocalDate,
    today: LocalDate,
    isSubscribed: Boolean,
    onMood: (day: Int, mood: String?) -> Unit,
    onOpenPaywall: () -> Unit
) {
    val todayIndex = ChronoUnit.DAYS.between(weekStart, today).toInt().coerceIn(0, 6)
    var selectedDay by remember(todayIndex) { mutableIntStateOf(todayIndex) }
    val locale = Locale.getDefault()

    AppCard(padding = 12.dp, spacing = 14.dp) {
        SectionTitle(
            if (selectedDay == todayIndex) {
                "How are you today?"
            } else {
                "How was ${weekStart.plusDays(selectedDay.toLong()).dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale)}?"
            },
            Modifier.padding(horizontal = 4.dp)
        )
        Row(Modifier.selectableGroup()) {
            moodScale.forEach { (emoji, label) ->
                val isSelected = moods[selectedDay] == emoji
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ControlShape)
                        .background(if (isSelected) BlueTint else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onMood(selectedDay, if (isSelected) null else emoji) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(emoji, fontSize = 28.sp, lineHeight = 36.sp, modifier = Modifier.clearAndSetSemantics {})
                    Text(label, style = AppType.Caption, color = if (isSelected) CobaltBlue else SecondaryText, maxLines = 1)
                }
            }
        }
        RowDivider(startInset = 0.dp)
        Row(Modifier.selectableGroup()) {
            weekdayInitials().forEachIndexed { day, initial ->
                val isFuture = day > todayIndex
                val isSelected = day == selectedDay
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ControlShape)
                        .background(if (isSelected) FieldSurface else Color.Transparent)
                        .selectable(selected = isSelected, enabled = !isFuture, role = Role.Tab) { selectedDay = day }
                        .semantics { contentDescription = weekStart.plusDays(day.toLong()).dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(initial, style = AppType.Caption, color = if (isSelected) CobaltBlue else MutedText)
                    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                        val mood = moods[day]
                        if (mood != null) {
                            Text(mood, fontSize = 22.sp, lineHeight = 28.sp)
                        } else {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(TrackSurface))
                        }
                    }
                }
            }
        }
        if (isSubscribed) {
            val counts = moodScale.map { (emoji, label) -> Triple(emoji, label, moods.values.count { it == emoji }) }
            val most = counts.maxOf { it.third }
            if (most > 0) {
                RowDivider(startInset = 0.dp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    counts.filter { it.third > 0 }.forEach { (emoji, label, count) ->
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = "$label: ${dayCount(count)}" },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(emoji, fontSize = 18.sp)
                            ProgressBar(count / 7f, CobaltBlue, Modifier.weight(1f))
                            Text("$count", style = AppType.LabelStrong, color = SecondaryText)
                        }
                    }
                }
            }
        } else {
            QuietButton("See your week as a chart with Pro", onClick = onOpenPaywall)
        }
    }
}

@Composable
private fun StressHistoryCard(health: HealthMetricsSnapshot, today: LocalDate) {
    AppCard(spacing = 12.dp) {
        SectionTitle("Stress, last 30 days")
        if (health.stressCalendarByDate.isEmpty()) {
            Text("No readings yet.", style = AppType.Label, color = SecondaryText)
            return@AppCard
        }
        val scores = (29L downTo 0L).map { health.stressCalendarByDate[today.minusDays(it)] }
        Row(modifier = Modifier.fillMaxWidth().height(88.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            scores.forEach { score ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(((score ?: 4) / 100f).coerceIn(0.04f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            when {
                                score == null -> TrackSurface
                                score >= 70 -> NegativeRed
                                score >= 45 -> HabitColor.AMBER.color
                                else -> PositiveGreen
                            }
                        )
                )
            }
        }
        Text("Green is calm, amber is raised, red is high.", style = AppType.Label, color = SecondaryText)
    }
}

@Composable
private fun HeartVariabilityCard(health: HealthMetricsSnapshot) {
    AppCard(spacing = 12.dp) {
        val points = health.hrvTrendPoints.takeLast(14)
        SectionTitle("Heart rate variability") {
            points.lastOrNull()?.let { Text("${it.second.roundToInt()} ms", style = AppType.LabelStrong, color = SecondaryText) }
        }
        if (points.isEmpty()) {
            Text("No readings yet.", style = AppType.Label, color = SecondaryText)
        } else {
            val highest = points.maxOf { it.second }.coerceAtLeast(1.0)
            RateBars(
                rates = points.map { (it.second / highest).toFloat() },
                labels = emptyList(),
                color = CobaltBlue,
                height = 72.dp,
                description = "Heart rate variability, latest ${points.last().second.roundToInt()} milliseconds"
            )
        }
    }
}
