package com.habittracker.app.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.habittracker.app.domain.HabitAmount
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppMotion
import com.habittracker.app.ui.components.CardShape
import com.habittracker.app.ui.components.ControlShape
import com.habittracker.app.ui.components.IconTile
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.rememberReducedMotion
import java.text.NumberFormat
import kotlinx.coroutines.flow.filter

/** One panel holding related settings; rows inside are separated by [FormDivider]. */
@Composable
internal fun FormPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier.fillMaxWidth().clip(CardShape).background(CardSurface), content = content)
}

@Composable
internal fun FormDivider(startInset: Dp = 66.dp) {
    RowDivider(startInset)
}

@Composable
internal fun FormChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = FieldSurface,
    selectedColor: Color = CobaltBlue
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (selected) selectedColor else background)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 38.dp)
            .widthIn(min = 48.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AppType.LabelStrong,
            color = if (selected) CobaltLabel else PrimaryText,
            maxLines = 1
        )
    }
}

/** A single line of chips that scrolls sideways, aligned with the panel's edge. */
@Composable
internal fun ChipStrip(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/** A setting that shows its current value and opens in place. */
@Composable
internal fun ExpandingRow(
    icon: ImageVector,
    label: String,
    value: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    tint: Color = CobaltBlue,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
        label = "chevron"
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (expanded) "Close" else "Change", role = Role.Button, onClick = onToggle)
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconTile(icon, tint, 36.dp)
            Text(label, style = AppType.BodyStrong, color = PrimaryText)
            Text(
                text = value,
                style = AppType.Label,
                color = if (expanded) CobaltBlue else MutedText,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MutedText,
                modifier = Modifier.size(20.dp).rotate(rotation)
            )
        }
        Reveal(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), content = content)
        }
    }
}

@Composable
internal fun SwitchRow(
    icon: ImageVector,
    label: String,
    hint: String? = null,
    checked: Boolean,
    tint: Color = CobaltBlue,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        IconTile(icon, tint, 36.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = AppType.BodyStrong, color = PrimaryText)
            if (hint != null) Text(hint, style = AppType.Label, color = MutedText)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = CobaltBlue,
                checkedThumbColor = CobaltLabel,
                checkedBorderColor = CobaltBlue,
                uncheckedTrackColor = Color(0xFFCAD2E0),
                uncheckedThumbColor = Color.White,
                uncheckedBorderColor = Color(0xFFCAD2E0)
            )
        )
    }
}

@Composable
internal fun ColumnScope.Reveal(visible: Boolean, content: @Composable () -> Unit) {
    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(AppMotion.STANDARD_MS)) +
            expandVertically(tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut)),
        exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(AppMotion.FAST_MS)) +
            shrinkVertically(tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut))
    ) { content() }
}

/** Plain text input; the panel around it is the visible field. */
@Composable
internal fun PanelTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = AppType.Body,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 3,
        textStyle = textStyle.copy(color = PrimaryText),
        cursorBrush = SolidColor(CobaltBlue),
        keyboardOptions = keyboardOptions,
        modifier = modifier.semantics { contentDescription = placeholder },
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.heightIn(min = 48.dp)) {
                if (value.isEmpty()) Text(placeholder, style = textStyle, color = MutedText)
                field()
            }
        }
    )
}

/** A filled field for use inside an open row. */
@Composable
internal fun InlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    PanelTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        keyboardOptions = keyboardOptions,
        modifier = modifier
            .clip(ControlShape)
            .background(FieldSurface)
            .padding(horizontal = 14.dp)
    )
}

/**
 * How much: a number that can be typed, stepped or picked, and the unit it is measured in.
 * [periodLabel] reads after the unit, e.g. "a day".
 */
@Composable
internal fun AmountControl(
    title: String,
    amount: Int,
    unit: String,
    periodLabel: String,
    onAmountChange: (Int) -> Unit,
    onUnitChange: (unit: String, amount: Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    // A typed number is the user's own choice and survives a change of unit
    var wasTyped by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(amount.toString())) }
    var showOtherUnit by remember { mutableStateOf(HabitAmount.units.none { it.equals(unit, ignoreCase = true) }) }

    LaunchedEffect(amount, isFocused) {
        if (!isFocused || (field.text.toIntOrNull() ?: 0) != amount && field.text.isNotEmpty()) {
            field = TextFieldValue(amount.toString(), TextRange(amount.toString().length))
        }
    }

    // Typing replaces the old number; leaving it empty brings that number back. Done in an
    // effect because the tap that gives focus still reports the old text afterwards
    LaunchedEffect(isFocused) {
        if (isFocused) field = TextFieldValue("")
    }

    fun pick(value: Int) {
        wasTyped = false
        focusManager.clearFocus()
        onAmountChange(value)
    }

    fun pickUnit(newUnit: String) {
        focusManager.clearFocus()
        onUnitChange(newUnit, if (wasTyped) amount else HabitAmount.default(newUnit))
    }

    FormPanel {
        Text(
            text = title,
            style = AppType.Section,
            color = PrimaryText,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StepButton(Icons.Rounded.Remove, "Less", enabled = amount > 1) { pick(HabitAmount.decrease(amount, unit)) }
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BasicTextField(
                    value = field,
                    onValueChange = { new ->
                        val digits = new.text.filter { it.isDigit() }.take(5)
                        val changed = digits != field.text
                        field = new.copy(text = digits)
                        digits.toIntOrNull()?.takeIf { changed && it > 0 }?.let {
                            wasTyped = true
                            onAmountChange(it)
                        }
                    },
                    singleLine = true,
                    textStyle = AppType.Figure.copy(color = PrimaryText, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(CobaltBlue),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .width(IntrinsicSize.Min)
                        .widthIn(min = 72.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .semantics { contentDescription = "$title amount" },
                    decorationBox = { input ->
                        Box(contentAlignment = Alignment.Center) {
                            if (field.text.isEmpty()) {
                                Text(
                                    text = amount.toString(),
                                    style = AppType.Figure,
                                    color = MutedText.copy(alpha = 0.5f)
                                )
                            }
                            input()
                        }
                    }
                )
                Text(
                    text = "${unit.ifBlank { "times" }.let { if (amount == 1 && it == "times") "time" else it }} $periodLabel",
                    style = AppType.Label,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StepButton(Icons.Rounded.Add, "More", enabled = amount < HabitAmount.MAX) { pick(HabitAmount.increase(amount, unit)) }
        }
        ChipStrip {
            HabitAmount.quickPicks(unit).forEach { value ->
                FormChip(NumberFormat.getIntegerInstance().format(value), selected = amount == value, onClick = { pick(value) })
            }
        }
        Text(
            text = "Measured in",
            style = AppType.LabelStrong,
            color = SecondaryText,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)
        )
        ChipStrip {
            HabitAmount.units.forEach { option ->
                FormChip(option, selected = !showOtherUnit && unit.equals(option, ignoreCase = true), onClick = {
                    showOtherUnit = false
                    pickUnit(option)
                })
            }
            FormChip("Other", selected = showOtherUnit, onClick = {
                if (!showOtherUnit) {
                    showOtherUnit = true
                    onUnitChange("", amount)
                }
            })
        }
        Reveal(visible = showOtherUnit) {
            InlineField(
                value = unit,
                onValueChange = { onUnitChange(it.take(16), amount) },
                placeholder = "Unit, e.g. laps",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
        Box(Modifier.height(12.dp))
    }
}

@Composable
internal fun StepButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(FieldSurface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) CobaltBlue else MutedText.copy(alpha = 0.45f),
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
internal fun DayToggle(label: String, description: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(if (selected) CobaltBlue else Color.Transparent)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AppType.LabelStrong,
            color = if (selected) CobaltLabel else PrimaryText
        )
    }
}
