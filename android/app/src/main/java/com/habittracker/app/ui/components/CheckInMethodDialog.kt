package com.habittracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.BlueTint
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText

/** Asked once, before the first check-in. */
@Composable
fun CheckInMethodDialog(
    initialMethod: String = "tap",
    onSelect: (String) -> Unit
) {
    var method by remember(initialMethod) { mutableStateOf(if (initialMethod == "swipe") "swipe" else "tap") }

    AppDialog(
        title = "How do you want to check in?",
        message = "You can change this later in Settings.",
        onDismiss = {},
        dismissible = false,
        buttons = { PrimaryButton("Continue", onClick = { onSelect(method) }) }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().clip(CardShape).background(PageGround).padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            CheckInOnboardingIllustration(method = method)
        }
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MethodOption("Tap", "Tap a habit to mark it done", Icons.Rounded.TouchApp, method == "tap") { method = "tap" }
            MethodOption("Swipe", "Swipe a habit to mark it done, tap it to edit", Icons.Rounded.SwipeRight, method == "swipe") { method = "swipe" }
        }
    }
}

@Composable
private fun MethodOption(title: String, hint: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(if (selected) BlueTint else FieldSurface)
            .border(2.dp, if (selected) CobaltBlue else Color.Transparent, CardShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) CobaltBlue else SecondaryText, modifier = Modifier.size(26.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = AppType.BodyStrong, color = PrimaryText)
            Text(hint, style = AppType.Label, color = SecondaryText)
        }
    }
}
