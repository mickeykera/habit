package com.habittracker.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habittracker.app.data.Habit
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.color
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.BlueTint
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.RedTint
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TrackSurface

/** Distance from the screen's edge to its content. */
val ScreenPadding = 20.dp
val CardShape = RoundedCornerShape(18.dp)
val ControlShape = RoundedCornerShape(14.dp)

// Structure

/** A screen's own title, large and left-aligned, with its actions on the right. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = ScreenPadding, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(title, style = AppType.Title, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = AppType.Label, color = SecondaryText, maxLines = 1)
        }
        actions()
    }
}

/** A full page opened from a screen: back arrow, title, scrolling content and an optional footer. */
@Composable
fun FullScreenPage(
    title: String,
    onBack: () -> Unit,
    closes: Boolean = false,
    scrolls: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    FullScreenDialog(onBack = onBack) {
        Column(modifier = Modifier.fillMaxSize().background(PageGround).imePadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconButton(
                    icon = if (closes) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                    label = if (closes) "Close" else "Back",
                    onClick = onBack
                )
                Text(
                    text = title,
                    style = AppType.Heading,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() }
                )
                actions()
            }
            val body = Modifier.fillMaxWidth().weight(1f)
            Column(
                modifier = (if (scrolls) body.verticalScroll(rememberScrollState()) else body)
                    .padding(horizontal = ScreenPadding)
                    .padding(top = 8.dp, bottom = if (footer == null) 24.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = {
                    content()
                    if (footer == null && scrolls) Spacer(Modifier.navigationBarsPadding())
                }
            )
            if (footer != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardSurface)
                        .navigationBarsPadding()
                        .padding(horizontal = ScreenPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = footer
                )
            }
        }
    }
}

/** A short question or a small form. Longer work belongs on a [FullScreenPage]. */
@Composable
fun AppDialog(
    title: String,
    onDismiss: () -> Unit,
    message: String? = null,
    dismissible: Boolean = true,
    buttons: @Composable ColumnScope.() -> Unit,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible
        )
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(CardSurface)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = AppType.Heading, color = PrimaryText, modifier = Modifier.semantics { heading() })
                if (message != null) Text(message, style = AppType.Label, color = SecondaryText)
            }
            content?.invoke(this)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = buttons)
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true
) {
    AppDialog(title = title, message = message, onDismiss = onDismiss, buttons = {
        PrimaryButton(confirmLabel, onClick = onConfirm, color = if (destructive) NegativeRed else CobaltBlue)
        QuietButton("Cancel", onClick = onDismiss, color = SecondaryText)
    })
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(CardShape).background(CardSurface).padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content
    )
}

/** Title of a card or a group of cards, with an optional value or action opposite. */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = AppType.Section,
            color = PrimaryText,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        trailing()
    }
}

@Composable
fun RowDivider(startInset: Dp = 16.dp) {
    HorizontalDivider(modifier = Modifier.padding(start = startInset), thickness = 1.dp, color = Hairline)
}

/** Shown where a list or a chart has nothing to show yet. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(BlueTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = AppType.Heading, color = PrimaryText, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            style = AppType.Label,
            color = SecondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(20.dp))
            PrimaryButton(actionLabel, onClick = onAction, fillWidth = false)
        }
    }
}

// Buttons

@Composable
fun AppIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PrimaryText,
    active: Boolean = false,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (active) Box(Modifier.size(40.dp).clip(CircleShape).background(BlueTint))
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                !enabled -> MutedText.copy(alpha = 0.4f)
                active -> CobaltBlue
                else -> tint
            },
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = CobaltBlue,
    enabled: Boolean = true,
    fillWidth: Boolean = true
) = BaseButton(label, onClick, modifier, icon, if (enabled) color else TrackSurface, if (enabled) CobaltLabel else MutedText, enabled, fillWidth)

@Composable
fun SecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = CobaltBlue,
    enabled: Boolean = true,
    fillWidth: Boolean = true
) = BaseButton(
    label, onClick, modifier, icon,
    background = if (color == NegativeRed) RedTint else BlueTint,
    foreground = if (enabled) color else MutedText,
    enabled = enabled,
    fillWidth = fillWidth
)

/** Text only, for the way out or a minor action. */
@Composable
fun QuietButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = CobaltBlue,
    enabled: Boolean = true,
    fillWidth: Boolean = true
) = BaseButton(label, onClick, modifier, null, Color.Transparent, if (enabled) color else MutedText, enabled, fillWidth)

@Composable
private fun BaseButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: ImageVector?,
    background: Color,
    foreground: Color,
    enabled: Boolean,
    fillWidth: Boolean
) {
    Row(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = 50.dp)
            .clip(ControlShape)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(20.dp))
        Text(label, style = AppType.Button, color = foreground, textAlign = TextAlign.Center)
    }
}

// Choices

/** Two to four equal choices in one bar. */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    locked: (T) -> Boolean = { false }
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(TrackSurface)
            .padding(3.dp)
            .selectableGroup()
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val background by animateColorAsState(
                targetValue = if (isSelected) CardSurface else CardSurface.copy(alpha = 0f),
                animationSpec = if (rememberReducedMotion()) snap() else tween(AppMotion.FAST_MS),
                label = "segment"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(background)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label(option),
                    style = AppType.LabelStrong,
                    color = if (isSelected) PrimaryText else SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (locked(option)) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Pro", tint = MutedText, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

/** A row that opens something. The value on the right says how it is set now. */
@Composable
fun NavRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    hint: String? = null,
    tint: Color = CobaltBlue,
    titleColor: Color = PrimaryText,
    showsChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        IconTile(icon, tint, 36.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = AppType.BodyStrong, color = titleColor)
            if (hint != null) Text(hint, style = AppType.Label, color = MutedText)
        }
        if (value != null) {
            Text(
                text = value,
                style = AppType.Label,
                color = MutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 130.dp)
            )
        }
        trailing?.invoke()
        if (showsChevron) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun IconTile(icon: ImageVector, tint: Color, size: Dp = 44.dp) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

/** Marks something only Pro members get. */
@Composable
fun ProTag(modifier: Modifier = Modifier) {
    Text(
        text = "Pro",
        style = AppType.Caption,
        color = CobaltBlue,
        modifier = modifier.clip(CircleShape).background(BlueTint).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    error: String? = null,
    singleLine: Boolean = true,
    minHeight: Dp = 50.dp,
    leadingIcon: ImageVector? = null,
    showsLabel: Boolean = true,
    background: Color = FieldSurface,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showsLabel) Text(label, style = AppType.LabelStrong, color = SecondaryText)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = AppType.Body.copy(color = PrimaryText),
            cursorBrush = SolidColor(CobaltBlue),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { field ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minHeight)
                        .clip(ControlShape)
                        .background(background)
                        .then(if (error != null) Modifier.border(1.5.dp, NegativeRed, ControlShape) else Modifier)
                        .padding(start = 14.dp, end = if (trailing == null) 14.dp else 0.dp),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (leadingIcon != null) {
                        Icon(leadingIcon, contentDescription = null, tint = MutedText, modifier = Modifier.size(20.dp))
                    }
                    Box(modifier = Modifier.weight(1f).padding(vertical = 13.dp)) {
                        if (value.isEmpty()) Text(placeholder, style = AppType.Body, color = MutedText)
                        field()
                    }
                    trailing?.invoke()
                }
            }
        )
        if (error != null) Text(error, style = AppType.Label, color = NegativeRed)
    }
}

// Habits

/** The habit's icon or emoji on its own colour. */
@Composable
fun HabitIconTile(habit: Habit, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    HabitIconTile(
        icon = HabitIconResolver.iconFor(habit),
        emoji = HabitIconResolver.customEmoji(habit.customIcon),
        color = habit.color,
        size = size,
        modifier = modifier
    )
}

@Composable
fun HabitIconTile(icon: ImageVector, emoji: String?, color: HabitColor, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(color.tint),
        contentAlignment = Alignment.Center
    ) {
        if (emoji != null) {
            Text(emoji, fontSize = (size.value * 0.46f).sp, lineHeight = (size.value * 0.6f).sp, maxLines = 1)
        } else {
            Icon(icon, contentDescription = null, tint = color.color, modifier = Modifier.size(size * 0.54f))
        }
    }
}

enum class CheckState { OPEN, DONE, CLEAN, SLIPPED, SKIPPED }

/** The round button that checks a habit in. Its rim fills up as an amount is logged. */
@Composable
fun CheckButton(
    state: CheckState,
    progress: Float,
    color: Color,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.9f else 1f,
        animationSpec = tween(120, easing = AppMotion.UiEaseOut),
        label = "checkPress"
    )
    val isFilled = state == CheckState.DONE || state == CheckState.SLIPPED
    val fill by animateFloatAsState(
        targetValue = if (isFilled) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
        label = "checkFill"
    )
    val sweep by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
        label = "checkSweep"
    )
    val base = if (state == CheckState.SLIPPED) NegativeRed else color

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = when (state) {
                    CheckState.OPEN -> "Not done"
                    CheckState.DONE -> "Done"
                    CheckState.CLEAN -> "On track"
                    CheckState.SLIPPED -> "Slipped"
                    CheckState.SKIPPED -> "Skipped"
                }
            }
            .graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(34.dp)) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2
            when (state) {
                CheckState.SKIPPED -> drawCircle(TrackSurface)
                CheckState.CLEAN -> drawCircle(base.copy(alpha = 0.16f))
                else -> {
                    drawCircle(base.copy(alpha = 0.10f))
                    drawCircle(base.copy(alpha = 0.32f), radius = size.minDimension / 2 - inset, style = Stroke(stroke))
                    if (sweep > 0f) {
                        drawArc(
                            color = base,
                            startAngle = -90f,
                            sweepAngle = 360f * sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    }
                    if (fill > 0f) drawCircle(base, radius = size.minDimension / 2 * (0.6f + 0.4f * fill), alpha = fill)
                }
            }
        }
        val glyph = when (state) {
            CheckState.OPEN -> null
            CheckState.DONE, CheckState.CLEAN -> Icons.Rounded.Check
            CheckState.SLIPPED -> Icons.Rounded.Close
            CheckState.SKIPPED -> Icons.Rounded.Remove
        }
        if (glyph != null) {
            Icon(
                imageVector = glyph,
                contentDescription = null,
                tint = when (state) {
                    CheckState.CLEAN -> base
                    CheckState.SKIPPED -> SecondaryText
                    else -> Color.White
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// Figures

@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    size: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    track: Color = TrackSurface,
    content: @Composable () -> Unit = {}
) {
    val sweep by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (rememberReducedMotion()) snap() else tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
        label = "ring"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (sweep > 0f) {
                drawArc(color, -90f, 360f * sweep, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

@Composable
fun ProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val width by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (rememberReducedMotion()) snap() else tween(AppMotion.STANDARD_MS, easing = AppMotion.UiEaseOut),
        label = "bar"
    )
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(TrackSurface)) {
        Box(Modifier.fillMaxWidth(width).height(height).clip(CircleShape).background(color))
    }
}

/** A number with what it means under it. Used side by side, so all of them carry equal weight. */
@Composable
fun StatCell(value: String, label: String, modifier: Modifier = Modifier, color: Color = PrimaryText) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(value, style = AppType.Heading, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = AppType.Label, color = MutedText)
    }
}

// Menus

@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // The menu takes its corners from the theme, which has no size of its own for menus
    MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(16.dp))) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.background(CardSurface).widthIn(min = 200.dp),
            content = content
        )
    }
}

@Composable
fun AppMenuItem(
    label: String,
    icon: ImageVector? = null,
    color: Color = PrimaryText,
    checked: Boolean = false,
    showsPro: Boolean = false,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, style = AppType.Body, color = color) },
        onClick = onClick,
        leadingIcon = icon?.let {
            { Icon(it, contentDescription = null, tint = if (color == PrimaryText) SecondaryText else color, modifier = Modifier.size(22.dp)) }
        },
        trailingIcon = when {
            showsPro -> ({ ProTag() })
            checked -> ({ Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = CobaltBlue, modifier = Modifier.size(20.dp)) })
            else -> null
        }
    )
}

/** A person, by their initials. */
@Composable
fun Avatar(initials: String, color: Color, size: Dp = 44.dp) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(color).clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(initials, style = if (size > 50.dp) AppType.Heading else AppType.LabelStrong, color = Color.White, maxLines = 1)
    }
}
