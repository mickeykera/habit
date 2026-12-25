package com.habittracker.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.habittracker.app.health.DeviceHealthProfile
import com.habittracker.app.health.HealthDataManager
import com.habittracker.app.health.HealthProvider
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.SecondaryButton
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.today.FormChip
import kotlinx.coroutines.flow.filter

@Composable
fun HealthConnectionDialog(
    context: Context,
    profile: DeviceHealthProfile,
    initialRestingHr: Int?,
    initialStressScore: Int?,
    onLinkedAndSynced: () -> Unit,
    onDismiss: () -> Unit
) {
    var rhrText by remember { mutableStateOf(initialRestingHr?.toString() ?: "") }
    var stressText by remember { mutableStateOf(initialStressScore?.toString() ?: "") }
    var sleepText by remember { mutableStateOf("") }

    val provider = profile.provider.displayName

    FullScreenPage(
        title = "Set up $provider",
        onBack = onDismiss,
        footer = {
            PrimaryButton("Save", onClick = {
                HealthDataManager.savePartnerHealthReading(
                    context = context,
                    provider = profile.provider,
                    restingHeartRateBpm = rhrText.toIntOrNull(),
                    stressScore = stressText.toIntOrNull(),
                    sleepHours = sleepText.toDoubleOrNull()
                )
                onLinkedAndSynced()
                onDismiss()
            })
        }
    ) {
        Text(
            text = when (profile.provider) {
                HealthProvider.HEALTH_CONNECT -> "Install or open Health Connect, then allow HabitTracker to read your heart rate and sleep."
                HealthProvider.HUAWEI_HEALTH -> "Health Connect isn't available on this phone, so HabitTracker works with Huawei Health."
                else -> "HabitTracker works with $provider on this phone (${profile.deviceDisplayName})."
            },
            style = AppType.Body,
            color = SecondaryText
        )

        // Switch health app if multiple providers are installed
        if (profile.installedAlternatives.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionTitle("Health app")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profile.installedAlternatives.forEach { alternative ->
                        FormChip(
                            label = alternative.provider.displayName,
                            selected = alternative.provider == profile.provider,
                            background = CardSurface,
                            onClick = {
                                HealthDataManager.setPreferredProviderOverride(context, alternative.provider)
                                onLinkedAndSynced()
                            }
                        )
                    }
                }
            }
        }

        if (profile.providerPackage != null) {
            SecondaryButton(
                label = if (profile.isProviderInstalled) "Open $provider" else "Install $provider",
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                onClick = {
                    HealthDataManager.markPartnerProviderLinked(context, profile.provider)
                    val launched = HealthDataManager.openHealthProviderApp(context, profile)
                    if (!launched) {
                        Toast.makeText(context, "Couldn't open $provider. Install it from your app store.", Toast.LENGTH_SHORT).show()
                    }
                    onLinkedAndSynced()
                }
            )
        }

        AppCard(spacing = 14.dp) {
            Column {
                SectionTitle("Today's readings")
                Text("Optional. Copy them from $provider if they don't arrive by themselves.", style = AppType.Label, color = SecondaryText)
            }
            AppTextField(
                value = rhrText,
                onValueChange = { rhrText = it.filter { ch -> ch.isDigit() }.take(3) },
                label = "Resting heart rate, beats a minute",
                placeholder = "62",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            )
            AppTextField(
                value = stressText,
                onValueChange = { stressText = it.filter { ch -> ch.isDigit() }.take(2) },
                label = "Stress, 0 to 99",
                placeholder = "34",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            )
            AppTextField(
                value = sleepText,
                onValueChange = { typed -> sleepText = typed.filter { it.isDigit() || it == '.' }.take(4) },
                label = "Sleep, hours",
                placeholder = "7.5",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
            )
        }
    }
}
