package com.habittracker.app.ui.components

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.BlueTint
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import java.util.Calendar

/** "9:00 AM" or "09:00", whichever the phone is set to. */
fun formatTime(context: Context, hour: Int, minute: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return DateFormat.getTimeFormat(context).format(time.time)
}

/** Pick an hour, then a minute: two taps for most times, without scrolling or a keyboard. */
@Composable
fun TimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    var hour by rememberSaveable { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by rememberSaveable { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    var pickingHour by rememberSaveable { mutableStateOf(true) }

    AppDialog(
        title = title,
        onDismiss = onDismiss,
        buttons = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                PrimaryButton("Set time", onClick = { onConfirm(hour, minute) }, modifier = Modifier.weight(1f))
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val shownHour = if (is24Hour) hour.toString().padStart(2, '0') else (((hour + 11) % 12) + 1).toString()
            TimePart(shownHour, "Hour", pickingHour, Modifier.weight(1f)) { pickingHour = true }
            Text(":", style = AppType.Figure, color = PrimaryText, modifier = Modifier.padding(horizontal = 8.dp))
            TimePart(minute.toString().padStart(2, '0'), "Minute", !pickingHour, Modifier.weight(1f)) { pickingHour = false }
            if (!is24Hour) {
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.width(60.dp).clip(ControlShape).background(FieldSurface).selectableGroup()
                ) {
                    listOf("AM" to 0, "PM" to 12).forEach { (label, offset) ->
                        Choice(label, selected = hour / 12 * 12 == offset, minHeight = 36) { hour = hour % 12 + offset }
                    }
                }
            }
        }

        if (pickingHour) {
            val hours = if (is24Hour) (0..23).toList() else listOf(0) + (1..11)
            ChoiceGrid(
                options = hours,
                label = { value ->
                    if (is24Hour) value.toString().padStart(2, '0') else (if (value == 0) 12 else value).toString()
                },
                selected = if (is24Hour) hour else hour % 12,
                onSelect = { value ->
                    hour = if (is24Hour) value else value + hour / 12 * 12
                    pickingHour = false
                }
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceGrid(
                    options = (0..55 step 5).toList(),
                    label = { it.toString().padStart(2, '0') },
                    selected = minute,
                    onSelect = { minute = it }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "One minute at a time",
                        style = AppType.Label,
                        color = SecondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    AppIconButton(Icons.Rounded.Remove, "One minute earlier", { minute = (minute + 59) % 60 }, tint = CobaltBlue)
                    AppIconButton(Icons.Rounded.Add, "One minute later", { minute = (minute + 1) % 60 }, tint = CobaltBlue)
                }
            }
        }
    }
}

@Composable
private fun TimePart(text: String, name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(ControlShape)
            .background(if (selected) BlueTint else FieldSurface)
            .then(if (selected) Modifier.border(2.dp, CobaltBlue, ControlShape) else Modifier)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = "$name, $text" },
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = AppType.Figure, color = if (selected) CobaltBlue else PrimaryText, maxLines = 1)
    }
}

@Composable
private fun ChoiceGrid(options: List<Int>, label: (Int) -> String, selected: Int, onSelect: (Int) -> Unit) {
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { value ->
                    Choice(label(value), value == selected, Modifier.weight(1f)) { onSelect(value) }
                }
            }
        }
    }
}

@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    minHeight: Int = 48,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CobaltBlue else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = AppType.BodyStrong, color = if (selected) CobaltLabel else PrimaryText, maxLines = 1)
    }
}
