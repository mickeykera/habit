package com.habittracker.app.ui.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.HabitAmount
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppMenu
import com.habittracker.app.ui.components.AppMenuItem
import com.habittracker.app.ui.components.AppMotion
import com.habittracker.app.ui.components.CardShape
import com.habittracker.app.ui.components.CheckButton
import com.habittracker.app.ui.components.CheckState
import com.habittracker.app.ui.components.HabitIconTile
import com.habittracker.app.ui.components.dayCount
import com.habittracker.app.ui.components.pressScaleClickable
import com.habittracker.app.ui.components.rememberReducedMotion
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** What a habit card can do besides checking in. */
class HabitCardActions(
    val onCheckIn: () -> Unit,
    val onCompleteAll: () -> Unit,
    val onToggleSkip: () -> Unit,
    val onOpenDetails: () -> Unit,
    val onEdit: () -> Unit
)

@Composable
fun HabitCard(
    habit: Habit,
    log: HabitLog?,
    streak: Int,
    dateKey: String,
    swipeMode: Boolean,
    canSkip: Boolean,
    actions: HabitCardActions,
    modifier: Modifier = Modifier
) {
    val isQuit = habit.habitType == HabitType.QUIT
    val target = maxOf(1, habit.targetValue)
    val state = when {
        isQuit && log?.isSlip == true -> CheckState.SLIPPED
        isQuit -> CheckState.CLEAN
        log?.isCompleted == true -> CheckState.DONE
        log?.isSkipped == true -> CheckState.SKIPPED
        else -> CheckState.OPEN
    }
    val amount = if (state == CheckState.DONE) target else (log?.progressValue ?: 0)
    val color = habit.color.color

    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val drag = remember(habit.id, dateKey) { Animatable(0f) }
    val onSwipe by rememberUpdatedState(actions.onCompleteAll)

    Box(modifier = modifier.fillMaxWidth().clip(CardShape)) {
        if (drag.value != 0f) {
            SwipeBackdrop(
                label = when (state) {
                    CheckState.SLIPPED -> "Clear slip"
                    CheckState.CLEAN -> "Log slip"
                    CheckState.DONE -> "Undo"
                    else -> "Done"
                },
                icon = when (state) {
                    CheckState.CLEAN -> Icons.Rounded.Close
                    CheckState.DONE, CheckState.SLIPPED -> Icons.AutoMirrored.Rounded.Undo
                    else -> Icons.Rounded.Check
                },
                color = if (state == CheckState.CLEAN) NegativeRed else color,
                fromStart = drag.value > 0f,
                modifier = Modifier.matchParentSize()
            )
        }
        Row(
            modifier = Modifier
                .offset { IntOffset(drag.value.roundToInt(), 0) }
                .fillMaxWidth()
                .clip(CardShape)
                .background(CardSurface)
                .pointerInput(habit.id, dateKey) {
                    val furthest = 120.dp.toPx()
                    val threshold = 56.dp.toPx()
                    fun settle() {
                        scope.launch {
                            if (reducedMotion) drag.snapTo(0f) else drag.animateTo(0f, tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut))
                        }
                    }
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            scope.launch { drag.snapTo((drag.value + delta).coerceIn(-furthest, furthest)) }
                        },
                        onDragEnd = {
                            if (abs(drag.value) >= threshold) onSwipe()
                            settle()
                        },
                        onDragCancel = { settle() }
                    )
                }
                .pressScaleClickable(
                    pressedScale = 0.985f,
                    onClickLabel = if (swipeMode) "Edit habit" else "Check in",
                    onClick = if (swipeMode) actions.onEdit else actions.onCheckIn
                )
                .heightIn(min = 76.dp)
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HabitIconTile(habit, size = 46.dp)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = habit.title,
                    style = AppType.BodyStrong,
                    color = if (state == CheckState.SKIPPED) MutedText else PrimaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                CardDetails(habit, state, amount, target, streak)
                val note = log?.memo.orEmpty()
                if (note.isNotBlank()) {
                    Text(note, style = AppType.Label, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            CardMenu(habit, state, target, canSkip, actions)
            CheckButton(
                state = state,
                progress = amount.toFloat() / target,
                color = color,
                label = habit.title,
                onClick = actions.onCheckIn
            )
        }
    }
}

/** How far along today is, then the streak; on two lines when they don't fit on one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardDetails(habit: Habit, state: CheckState, amount: Int, target: Int, streak: Int) {
    val number = NumberFormat.getIntegerInstance()
    val status = when (state) {
        CheckState.SLIPPED -> "Slipped"
        CheckState.CLEAN -> "On track"
        CheckState.SKIPPED -> "Skipped"
        else -> if (target > 1) {
            "${number.format(amount)} of ${number.format(target)} ${habit.unit}".trim()
        } else {
            habit.description.takeIf { streak == 0 }.orEmpty()
        }
    }
    if (status.isBlank() && streak == 0) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (status.isNotBlank()) {
            Text(
                text = status,
                style = AppType.Label,
                color = if (state == CheckState.SLIPPED) NegativeRed else SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (streak > 0) {
            Row(
                modifier = Modifier.clearAndSetSemantics { contentDescription = "Streak: ${dayCount(streak)}" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = HabitColor.AMBER.color,
                    modifier = Modifier.size(16.dp)
                )
                Text(dayCount(streak), style = AppType.Label, color = SecondaryText, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CardMenu(habit: Habit, state: CheckState, target: Int, canSkip: Boolean, actions: HabitCardActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        AppIconButton(Icons.Rounded.MoreVert, "Options for ${habit.title}", onClick = { open = true }, tint = MutedText)
        AppMenu(expanded = open, onDismiss = { open = false }) {
            if (target > 1 && !HabitAmount.completesInOneTap(habit.unit) && (state == CheckState.OPEN || state == CheckState.SKIPPED)) {
                AppMenuItem("Mark as done", Icons.Rounded.DoneAll) { open = false; actions.onCompleteAll() }
            }
            AppMenuItem("Details and notes", Icons.Rounded.BarChart) { open = false; actions.onOpenDetails() }
            AppMenuItem("Edit habit", Icons.Rounded.Edit) { open = false; actions.onEdit() }
            if (state == CheckState.OPEN || state == CheckState.SKIPPED) {
                AppMenuItem(
                    label = if (state == CheckState.SKIPPED) "Don't skip" else "Skip this day",
                    icon = Icons.Rounded.SkipNext,
                    showsPro = !canSkip
                ) { open = false; actions.onToggleSkip() }
            }
        }
    }
}

@Composable
private fun SwipeBackdrop(label: String, icon: ImageVector, color: Color, fromStart: Boolean, modifier: Modifier) {
    Row(
        modifier = modifier.background(color).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (fromStart) Alignment.Start else Alignment.End)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(label, style = AppType.LabelStrong, color = Color.White)
    }
}
