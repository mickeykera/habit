package com.habittracker.app.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Button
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText

const val PIN_LENGTH = 4

/** Four dots and a number pad. [onComplete] gets the PIN as soon as its last digit is in. */
@Composable
fun PinPad(
    onComplete: (String) -> Unit,
    enabled: Boolean = true,
    onDigit: () -> Unit = {}
) {
    var pin by remember { mutableStateOf("") }

    fun press(digit: String) {
        if (!enabled || pin.length >= PIN_LENGTH) return
        onDigit()
        pin += digit
        if (pin.length == PIN_LENGTH) {
            val entered = pin
            pin = ""
            onComplete(entered)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.clearAndSetSemantics { contentDescription = "${pin.length} of $PIN_LENGTH digits entered" }
        ) {
            repeat(PIN_LENGTH) { index ->
                Box(Modifier.size(16.dp).clip(CircleShape).background(if (index < pin.length) CobaltBlue else Color(0xFFCAD2E0)))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "del")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(Modifier.size(72.dp))
                            "del" -> PadKey(enabled = pin.isNotEmpty(), filled = false, onClick = { pin = pin.dropLast(1) }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Delete digit",
                                    tint = if (pin.isEmpty()) MutedText.copy(alpha = 0.4f) else SecondaryText,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            else -> PadKey(enabled = enabled, onClick = { press(key) }) {
                                Text(key, style = AppType.Title, color = if (enabled) PrimaryText else MutedText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PadKey(enabled: Boolean, filled: Boolean = true, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(if (filled) CardSurface else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}
