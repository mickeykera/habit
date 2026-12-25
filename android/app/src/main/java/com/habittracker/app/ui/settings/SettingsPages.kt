package com.habittracker.app.ui.settings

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.habittracker.app.data.Habit
import com.habittracker.app.service.DailyQuote
import com.habittracker.app.service.DailyQuotesService
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TrackSurface
import com.habittracker.app.theme.WallpaperTheme
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppMenu
import com.habittracker.app.ui.components.AppMenuItem
import com.habittracker.app.ui.components.ControlShape
import com.habittracker.app.ui.components.EmptyState
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.HabitIconTile
import com.habittracker.app.ui.components.ProTag
import com.habittracker.app.ui.components.QuietButton
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.SecondaryButton
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.formatTime
import com.habittracker.app.ui.security.PinPad
import com.habittracker.app.ui.today.FormPanel

@Composable
internal fun HabitManagerPage(
    habits: List<Habit>,
    onEdit: (Habit) -> Unit,
    onArchive: (Habit, Boolean) -> Unit,
    onDelete: (Habit) -> Unit,
    onDismiss: () -> Unit
) {
    val (archived, active) = habits.partition { it.isArchived }
    FullScreenPage(title = "Manage habits", onBack = onDismiss) {
        if (habits.isEmpty()) {
            EmptyState(Icons.Rounded.Checklist, "No habits yet", "Add your first one with the + button on Today.")
        }
        if (active.isNotEmpty()) {
            FormPanel {
                active.forEachIndexed { index, habit ->
                    if (index > 0) RowDivider(74.dp)
                    ManagedHabitRow(habit, onEdit = { onEdit(habit) }, onArchive = { onArchive(habit, true) }, onDelete = { onDelete(habit) })
                }
            }
        }
        if (archived.isNotEmpty()) {
            SectionTitle("Archived", Modifier.padding(top = 8.dp))
            FormPanel {
                archived.forEachIndexed { index, habit ->
                    if (index > 0) RowDivider(74.dp)
                    ManagedHabitRow(habit, onEdit = null, onArchive = { onArchive(habit, false) }, onDelete = { onDelete(habit) })
                }
            }
        }
    }
}

@Composable
private fun ManagedHabitRow(habit: Habit, onEdit: (() -> Unit)?, onArchive: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onEdit != null, role = Role.Button, onClickLabel = "Edit") { onEdit?.invoke() }
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HabitIconTile(habit)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                habit.title,
                style = AppType.BodyStrong,
                color = if (habit.isArchived) SecondaryText else PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val reminders = habit.getReminderSlots().joinToString(", ") { formatTime(context, it.hour, it.minute) }
            if (reminders.isNotEmpty() && !habit.isArchived) {
                Text(reminders, style = AppType.Label, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box {
            AppIconButton(Icons.Rounded.MoreVert, "Options for ${habit.title}", onClick = { menuOpen = true }, tint = MutedText)
            AppMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                if (onEdit != null) AppMenuItem("Edit habit", Icons.Rounded.Edit) { menuOpen = false; onEdit() }
                AppMenuItem(
                    if (habit.isArchived) "Bring back" else "Archive",
                    if (habit.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive
                ) { menuOpen = false; onArchive() }
                AppMenuItem("Delete", Icons.Rounded.Delete, color = NegativeRed) { menuOpen = false; onDelete() }
            }
        }
    }
}

@Composable
internal fun BackgroundPage(
    selected: String,
    isSubscribed: Boolean,
    onSelect: (String) -> Unit,
    onOpenPaywall: () -> Unit,
    onDismiss: () -> Unit
) {
    FullScreenPage(title = "Background", onBack = onDismiss) {
        FormPanel(Modifier.selectableGroup()) {
            WallpaperTheme.options.forEachIndexed { index, option ->
                val locked = option.isPro && !isSubscribed
                val isSelected = option.id == selected
                if (index > 0) RowDivider(74.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = isSelected, role = Role.RadioButton) {
                            if (locked) onOpenPaywall() else onSelect(option.id)
                        }
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(ControlShape)
                            .background(option.groundColor)
                            .border(1.dp, TrackSurface, ControlShape)
                    )
                    Text(option.label, style = AppType.BodyStrong, color = PrimaryText, modifier = Modifier.weight(1f))
                    if (locked) ProTag()
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/** Asks for the new PIN twice, because a mistyped one would lock the user out. */
@Composable
internal fun LockPage(isEnabled: Boolean, onSave: (String) -> Unit, onTurnOff: () -> Unit, onDismiss: () -> Unit) {
    var firstPin by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }

    FullScreenPage(title = "PIN lock", onBack = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = when {
                    firstPin != null -> "Enter it once more"
                    isEnabled -> "Choose a new PIN"
                    else -> "Choose a PIN"
                },
                style = AppType.Heading,
                color = PrimaryText
            )
            Text(
                text = if (mismatch) "Those PINs were different. Start again." else "HabitTracker asks for it each time you open the app.",
                style = AppType.Label,
                color = if (mismatch) NegativeRed else SecondaryText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            PinPad(
                onDigit = { mismatch = false },
                onComplete = { pin ->
                    val first = firstPin
                    when {
                        first == null -> firstPin = pin
                        first == pin -> onSave(pin)
                        else -> {
                            firstPin = null
                            mismatch = true
                        }
                    }
                }
            )
            if (isEnabled) {
                Spacer(Modifier.height(16.dp))
                QuietButton("Turn off PIN lock", onClick = onTurnOff, color = NegativeRed, fillWidth = false)
            }
        }
    }
}

@Composable
internal fun QuotePage(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var quote by remember { mutableStateOf<DailyQuote?>(null) }
    var refreshes by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(refreshes) {
        isLoading = true
        quote = DailyQuotesService.getDailyQuote(context, forceRefresh = refreshes > 0)
        isLoading = false
    }

    FullScreenPage(
        title = "Quote of the day",
        onBack = onDismiss,
        footer = { SecondaryButton(if (isLoading) "Loading…" else "Show another", onClick = { refreshes++ }, enabled = !isLoading) }
    ) {
        quote?.let {
            Column(modifier = Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("\u201C${it.text}\u201D", style = AppType.Title.copy(fontWeight = FontWeight.Medium), color = PrimaryText)
                Text(it.author, style = AppType.Body, color = SecondaryText)
            }
        }
    }
}
