package com.habittracker.app.ui.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.RedTint
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.ControlShape
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.SegmentedControl
import kotlinx.coroutines.launch

/** Sign in or create an account. A page of its own, so the keyboard never hides the fields. */
@Composable
fun AuthScreen(
    syncService: SupabaseSyncService,
    onAuthSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun submit() {
        if (isLoading || email.isBlank() || password.isBlank()) return
        errorMessage = null
        isLoading = true
        scope.launch {
            val result = if (isSignUp) {
                syncService.signUp(email, password, displayName.ifBlank { "Habit Tracker" })
            } else {
                syncService.signIn(email, password)
            }
            isLoading = false
            result.onSuccess {
                onAuthSuccess()
            }.onFailure { err ->
                errorMessage = err.message ?: "Couldn't sign in. Check your connection and try again."
            }
        }
    }

    FullScreenPage(title = if (isSignUp) "Create an account" else "Sign in", onBack = onDismiss, closes = true) {
        Text(
            "Your habits stay backed up and in step on every device you sign in to.",
            style = AppType.Body,
            color = SecondaryText
        )
        SegmentedControl(
            options = listOf(false, true),
            selected = isSignUp,
            label = { if (it) "Sign up" else "Sign in" },
            onSelect = {
                isSignUp = it
                errorMessage = null
            }
        )

        AppCard(spacing = 14.dp) {
            if (isSignUp) {
                AppTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Your name",
                    placeholder = "Shown to your friends",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
                )
            }
            AppTextField(
                value = email,
                onValueChange = { email = it },
                label = "Email",
                placeholder = "name@example.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrect = false)
            )
            AppTextField(
                value = password,
                onValueChange = { password = it },
                label = "Password",
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailing = {
                    AppIconButton(
                        icon = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        label = if (showPassword) "Hide password" else "Show password",
                        onClick = { showPassword = !showPassword },
                        tint = MutedText
                    )
                }
            )
            errorMessage?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .background(RedTint)
                        .padding(14.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NegativeRed, modifier = Modifier.size(20.dp))
                    Text(message, style = AppType.Label, color = PrimaryText)
                }
            }
            PrimaryButton(
                label = when {
                    isLoading -> "One moment…"
                    isSignUp -> "Create account"
                    else -> "Sign in"
                },
                onClick = { submit() },
                enabled = !isLoading && email.isNotBlank() && password.isNotBlank()
            )
        }

        Text("Or continue with", style = AppType.Label, color = SecondaryText, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Google" to "google", "Apple" to "apple", "GitHub" to "github").forEach { (name, provider) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(ControlShape)
                        .background(CardSurface)
                        .clickable(role = Role.Button, onClickLabel = "Continue with $name") {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(syncService.getOAuthUrl(provider))))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(name, style = AppType.Button, color = PrimaryText)
                }
            }
        }
    }
}
