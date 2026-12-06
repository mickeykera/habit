package com.habittracker.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habittracker.app.health.DeviceHealthProfile
import com.habittracker.app.health.HealthDataManager
import com.habittracker.app.health.HealthProvider
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CobaltBlue.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.MonitorHeart,
                            contentDescription = null,
                            tint = CobaltBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Connect ${profile.provider.displayName}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryText
                        )
                        Text(
                            text = "${profile.deviceDisplayName} · ${profile.osLabel}",
                            fontSize = 11.sp,
                            color = MutedText
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryText)
                }
            }

            // Detected Device & Provider Pill Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.Smartphone,
                    contentDescription = null,
                    tint = CobaltBlue,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when (profile.provider) {
                            HealthProvider.HUAWEI_HEALTH ->
                                "Huawei / HarmonyOS detected (${profile.deviceDisplayName}). Google Health Connect is unsupported here, so HabitTracker uses Huawei Health."
                            HealthProvider.HONOR_HEALTH ->
                                "Honor / MagicOS detected (${profile.deviceDisplayName}). HabitTracker uses Honor Health to sync your wellness metrics."
                            HealthProvider.SAMSUNG_HEALTH ->
                                "Samsung device detected (${profile.deviceDisplayName}). Connect Samsung Health to track stress & resting HR."
                            HealthProvider.XIAOMI_FITNESS ->
                                "Xiaomi / Redmi / POCO (${profile.osLabel}) detected. HabitTracker uses ${profile.provider.displayName} (Mi Fitness / Zepp)."
                            HealthProvider.OPPO_HEALTH ->
                                "OPPO / OnePlus / Realme (${profile.osLabel}) detected. HabitTracker uses ${profile.provider.displayName}."
                            HealthProvider.VIVO_HEALTH ->
                                "vivo / iQOO (${profile.osLabel}) detected. HabitTracker uses vivo Health."
                            HealthProvider.HEALTH_CONNECT ->
                                "Standard Android detected (${profile.deviceDisplayName}). Install or open Health Connect to grant vitals access."
                            HealthProvider.GOOGLE_FIT ->
                                "Google Fit detected on ${profile.deviceDisplayName}. Open Google Fit or sync your vitals below."
                            else ->
                                "Detected ${profile.deviceDisplayName}. Link ${profile.provider.displayName} or record today's vitals below."
                        },
                        fontSize = 11.sp,
                        color = SecondaryText,
                        lineHeight = 15.sp
                    )
                }
            }

            // Switch health app if multiple providers are installed
            if (profile.installedAlternatives.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Installed Health Apps on Device",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MutedText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profile.installedAlternatives.forEach { alt ->
                            val isSelected = alt.provider == profile.provider
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) CobaltBlue else CardSurface)
                                    .clickable {
                                        HealthDataManager.setPreferredProviderOverride(context, alt.provider)
                                        onLinkedAndSynced()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = alt.provider.displayName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else SecondaryText
                                )
                            }
                        }
                    }
                }
            }

            // Primary Health App Launch / Install Action
            if (profile.providerPackage != null) {
                Button(
                    onClick = {
                        HealthDataManager.markPartnerProviderLinked(context, profile.provider)
                        val launched = HealthDataManager.openHealthProviderApp(context, profile)
                        if (!launched) {
                            Toast.makeText(
                                context,
                                "Unable to open ${profile.provider.displayName} store page.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        onLinkedAndSynced()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CobaltBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = if (profile.isProviderInstalled) {
                            "Open ${profile.provider.displayName}"
                        } else {
                            "Install ${profile.provider.displayName}"
                        },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
            }

            // Quick Vitals Import from Device Health App
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Favorite, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Sync Vitals from ${profile.provider.displayName}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryText
                    )
                }
                Text(
                    text = "Optional: enter your latest readings from ${profile.provider.displayName} to update Stress Meter & Moods immediately.",
                    fontSize = 11.sp,
                    color = MutedText
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rhrText,
                        onValueChange = { rhrText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Resting HR", fontSize = 11.sp) },
                        placeholder = { Text("62", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stressText,
                        onValueChange = { stressText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Stress", fontSize = 11.sp) },
                        placeholder = { Text("34", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sleepText,
                        onValueChange = { chs -> sleepText = chs.filter { it.isDigit() || it == '.' }.take(4) },
                        label = { Text("Sleep h", fontSize = 11.sp) },
                        placeholder = { Text("7.5", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Text("Cancel", color = SecondaryText)
                }
                Button(
                    onClick = {
                        HealthDataManager.savePartnerHealthReading(
                            context = context,
                            provider = profile.provider,
                            restingHeartRateBpm = rhrText.toIntOrNull(),
                            stressScore = stressText.toIntOrNull(),
                            sleepHours = sleepText.toDoubleOrNull()
                        )
                        onLinkedAndSynced()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryText,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save & Link", fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}
