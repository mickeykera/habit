package com.habittracker.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.monetization.AdManager
import com.habittracker.app.monetization.AdminProGrantsDialog
import com.habittracker.app.monetization.SubscriptionManager
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.ui.today.AddHabitDialog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import com.habittracker.app.ui.auth.AuthScreen
import com.habittracker.app.theme.CardBrush
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltEnamelBrush
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.ReverseBevel
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TopLightBevel
import com.habittracker.app.theme.WellBrush
import com.habittracker.app.ui.components.HairlineDivider
import com.habittracker.app.ui.components.WheelTimePickerDialog
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    habitDao: HabitDao,
    syncService: SupabaseSyncService,
    subscriptionManager: SubscriptionManager? = null,
    adManager: AdManager? = null,
    onOpenPaywall: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSubscribed by (subscriptionManager?.isSubscribed?.collectAsState()
        ?: remember { mutableStateOf(false) })
    val adFreeCredits by (adManager?.adFreeHabitCredits?.collectAsState()
        ?: remember { mutableIntStateOf(0) })

    var showAuthDialog by remember { mutableStateOf(false) }
    val isAuthenticated by syncService.isAuthenticatedFlow.collectAsState()
    val isAdmin by syncService.isAdminFlow.collectAsState()
    var showAdminGrantsDialog by remember { mutableStateOf(false) }
    var showPreferencesDialog by remember { mutableStateOf(false) }
    var showDailyWheelPicker by remember { mutableStateOf(false) }
    var showHabitManagerDialog by remember { mutableStateOf(false) }
    var showDataBackupDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var newDisplayName by remember { mutableStateOf(syncService.displayName) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }

    val prefs = remember { context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE) }
    var hapticsEnabled by remember { mutableStateOf(prefs.getBoolean("haptics_enabled", true)) }
    var checkInMethod by remember { mutableStateOf(prefs.getString("check_in_method", "tap") ?: "tap") }
    var dailyReminderEnabled by remember { mutableStateOf(prefs.getBoolean("daily_reminder_enabled", false)) }
    var dailyReminderHour by remember { mutableIntStateOf(prefs.getInt("daily_reminder_hour", 9)) }
    var dailyReminderMinute by remember { mutableIntStateOf(prefs.getInt("daily_reminder_minute", 0)) }
    val weekStartKey = remember {
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    }
    val allHabits by habitDao.getAllHabitsFlow().collectAsState(initial = emptyList())
    val allLogs by habitDao.getAllLogs().collectAsState(initial = emptyList())

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            dailyReminderEnabled = true
            prefs.edit().putBoolean("daily_reminder_enabled", true).apply()
            ReminderScheduler.scheduleDailyReminder(context, dailyReminderHour, dailyReminderMinute)
            scope.launch {
                LocalJsonStore.save(context, habitDao)
                if (syncService.isConfigured) syncService.syncPreferences()
            }
        } else {
            dailyReminderEnabled = false
            prefs.edit().putBoolean("daily_reminder_enabled", false).apply()
            ReminderScheduler.cancelDailyReminder(context)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
                if (text != null) {
                    val count = LocalJsonStore.importJson(context, habitDao, text)
                    ReminderScheduler.rescheduleAll(context, habitDao)
                    if (syncService.isConfigured) {
                        syncService.syncWithLocalDb(habitDao)
                    }
                    Toast.makeText(context, "Imported $count habits", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not read JSON file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val moods = remember {
        mutableStateMapOf<Int, String>().apply {
            for (i in 0..6) {
                prefs.getString("mood_${weekStartKey}_$i", null)?.let { put(i, it) }
            }
        }
    }
    val moodList = listOf("😊", "🙂", "😐", "😔", "😴")
    val dayLabels = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryText
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Account (if signed in) or Sign Up (if not signed in) above all settings
            if (isAuthenticated) {
                // Account Card (When Signed In)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardSurface)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Account",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CobaltBlue
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text(
                                text = "Synced",
                                fontSize = 11.sp,
                                color = MutedText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CobaltBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = syncService.displayName.take(2).uppercase(),
                                color = CobaltLabel,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp
                            )
                        }

                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = syncService.displayName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrimaryText
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Name",
                                    tint = MutedText,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clickable {
                                            newDisplayName = syncService.displayName
                                            showNameDialog = true
                                        }
                                )
                            }
                            if (syncService.currentUserEmail.isNotBlank()) {
                                Text(
                                    text = syncService.currentUserEmail,
                                    fontSize = 12.sp,
                                    color = MutedText
                                )
                            }
                        }
                    }
                }
            } else {
                // Sign Up Card (When Not Signed In)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardSurface)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sign Up",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CobaltBlue
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MutedText.copy(alpha = 0.5f))
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text(
                                text = "Local Only",
                                fontSize = 11.sp,
                                color = MutedText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CobaltBlue.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = CobaltBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.size(12.dp))

                        Column {
                            Text(
                                text = "Save Habits Permanently",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryText
                            )
                            Text(
                                text = "Sign up to store habits in the cloud and sync across devices.",
                                fontSize = 12.sp,
                                color = MutedText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Solid Royal Blue Pill Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(CobaltBlue)
                            .clickable { showAuthDialog = true }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = CobaltLabel,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Sign Up / Sign In",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CobaltLabel
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Daily Mood Strip Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSurface)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily Moods", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                    Text("Tap day to log", fontSize = 11.sp, color = MutedText)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { i, day ->
                        val currentMood = moods[i]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                val currentIdx = moodList.indexOf(currentMood)
                                val nextMood: String? = if (currentIdx == -1) {
                                    moodList[0]
                                } else if (currentIdx + 1 < moodList.size) {
                                    moodList[currentIdx + 1]
                                } else {
                                    null
                                }
                                if (nextMood != null) {
                                    moods[i] = nextMood
                                    prefs.edit().putString("mood_${weekStartKey}_$i", nextMood).apply()
                                } else {
                                    moods.remove(i)
                                    prefs.edit().remove("mood_${weekStartKey}_$i").apply()
                                }
                                val moodDate = LocalDate.parse(weekStartKey).plusDays(i.toLong()).toString()
                                scope.launch {
                                    LocalJsonStore.save(context, habitDao)
                                    if (syncService.isConfigured) {
                                        syncService.syncMood(moodDate, nextMood)
                                    }
                                }
                            }
                        ) {
                            Text(day, fontSize = 11.sp, color = MutedText, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (currentMood != null) {
                                            Modifier
                                                .background(Color.White)
                                                .border(1.dp, Hairline, CircleShape)
                                        } else {
                                            Modifier
                                                .background(Color.White)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (currentMood != null) {
                                    Text(currentMood, fontSize = 16.sp)
                                } else {
                                    Text("+", fontSize = 12.sp, color = MutedText)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Settings Grouped Inset Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSurface)
            ) {
                SettingsChevronRow(
                    title = "HabitTracker Pro",
                    subtitle = if (isSubscribed) {
                        "Active · Ad-Free"
                    } else if (adFreeCredits > 0) {
                        "Remove Ads · $adFreeCredits passes"
                    } else {
                        "Remove Ads"
                    },
                    icon = Icons.Default.WorkspacePremium
                ) {
                    onOpenPaywall()
                }
                if (isAuthenticated && isAdmin) {
                    HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))
                    SettingsChevronRow(
                        title = "Admin · Grant Premium",
                        subtitle = "Manage Pro emails",
                        icon = Icons.Default.PersonAdd
                    ) {
                        showAdminGrantsDialog = true
                    }
                }
                HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsChevronRow(title = "Habit Manager", subtitle = "${allHabits.size} habits", icon = Icons.Default.Tune) {
                    showHabitManagerDialog = true
                }
                HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsChevronRow(
                    title = "Preferences",
                    subtitle = if (hapticsEnabled) "Monday start · Haptics" else "Monday start",
                    icon = Icons.Default.Settings
                ) {
                    showPreferencesDialog = true
                }
                HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsChevronRow(title = "Data & Backup", subtitle = "JSON / CSV / Reset", icon = Icons.Default.Storage) {
                    showDataBackupDialog = true
                }

                if (isAuthenticated) {
                    HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))

                    SettingsChevronRow(
                        title = "Sign Out",
                        subtitle = syncService.currentUserEmail.ifBlank { "Account" },
                        icon = Icons.AutoMirrored.Filled.ExitToApp
                    ) {
                        syncService.signOut()
                        subscriptionManager?.connectAndRefresh()
                        onSignOut()
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // About Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSurface)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("About HabitTracker", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                    Text("v1.0.0", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = SecondaryText)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Built with native Kotlin, Room database, local JSON backup, and automatic Supabase cloud sync when signed in.",
                    fontSize = 12.sp,
                    color = MutedText,
                    lineHeight = 18.sp
                )
            }
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Display Name", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = newDisplayName,
                    onValueChange = { newDisplayName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newDisplayName.isNotBlank()) {
                            val trimmed = newDisplayName.trim()
                            scope.launch {
                                syncService.updateDisplayName(trimmed)
                                LocalJsonStore.save(context, habitDao)
                            }
                        }
                        showNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = CircleShape
                ) {
                    Text("Save", color = CobaltLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel", color = MutedText)
                }
            }
        )
    }

    if (showPreferencesDialog) {
        AlertDialog(
            onDismissRequest = { showPreferencesDialog = false },
            title = { Text("Preferences", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Haptic Feedback", fontSize = 14.sp, color = PrimaryText)
                            Text("Tap and completion feedback.", fontSize = 12.sp, color = MutedText)
                        }
                        Switch(
                            checked = hapticsEnabled,
                            onCheckedChange = { enabled ->
                                hapticsEnabled = enabled
                                prefs.edit().putBoolean("haptics_enabled", enabled).apply()
                                scope.launch {
                                    LocalJsonStore.save(context, habitDao)
                                    if (syncService.isConfigured) {
                                        syncService.syncPreferences()
                                    }
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Check-In Method", fontSize = 14.sp, color = PrimaryText)
                    Text("Choose how habits check in on the Today screen.", fontSize = 12.sp, color = MutedText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(CardSurface)
                            .padding(4.dp)
                    ) {
                        listOf("tap" to "Tap", "swipe" to "Swipe").forEach { (key, label) ->
                            val isSelected = checkInMethod == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (isSelected) CobaltBlue else Color.Transparent)
                                    .clickable {
                                        checkInMethod = key
                                        prefs.edit()
                                            .putString("check_in_method", key)
                                            .putBoolean("has_chosen_check_in_method", true)
                                            .apply()
                                        scope.launch { LocalJsonStore.save(context, habitDao) }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) CobaltLabel else PrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Reminder", fontSize = 14.sp, color = PrimaryText)
                            Text("Remind me about incomplete habits.", fontSize = 12.sp, color = MutedText)
                        }
                        Switch(
                            checked = dailyReminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    dailyReminderEnabled = enabled
                                    prefs.edit().putBoolean("daily_reminder_enabled", enabled).apply()
                                    if (enabled) {
                                        ReminderScheduler.scheduleDailyReminder(context, dailyReminderHour, dailyReminderMinute)
                                    } else {
                                        ReminderScheduler.cancelDailyReminder(context)
                                    }
                                    scope.launch {
                                        LocalJsonStore.save(context, habitDao)
                                        if (syncService.isConfigured) {
                                            syncService.syncPreferences()
                                        }
                                    }
                                }
                            }
                        )
                    }
                    if (dailyReminderEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CardSurface)
                                .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                                .clickable { showDailyWheelPicker = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Reminder Time", fontSize = 13.sp, color = PrimaryText)
                            }
                            Text(
                                text = String.format(Locale.getDefault(), "%02d:%02d", dailyReminderHour, dailyReminderMinute),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                color = CobaltBlue
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Week Start Day", fontSize = 14.sp, color = PrimaryText)
                    Text("Monday (ISO 8601)", fontSize = 12.sp, color = MutedText)
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPreferencesDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = CircleShape
                ) {
                    Text("Done", color = CobaltLabel)
                }
            }
        )
    }

    if (showHabitManagerDialog) {
        val activeHabits = allHabits.filter { !it.isArchived }
        val archivedHabits = allHabits.filter { it.isArchived }
        AlertDialog(
            onDismissRequest = { showHabitManagerDialog = false },
            title = { Text("Habit Manager", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (allHabits.isEmpty()) {
                        Text("No habits created yet.", fontSize = 13.sp, color = MutedText)
                    }
                    if (activeHabits.isNotEmpty()) {
                        Text("ACTIVE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MutedText)
                        Spacer(modifier = Modifier.height(6.dp))
                        activeHabits.forEach { habit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(habit.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                                    val slots = habit.getReminderSlots()
                                    val reminderLabel = if (slots.isNotEmpty()) {
                                        " · " + slots.joinToString(", ") {
                                            String.format(Locale.getDefault(), "%02d:%02d", it.hour, it.minute)
                                        }
                                    } else {
                                        ""
                                    }
                                    Text("${habit.habitType.displayName}$reminderLabel", fontSize = 11.sp, color = MutedText)
                                }
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Habit",
                                    tint = CobaltBlue,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            editingHabit = habit
                                        }
                                )
                                Spacer(modifier = Modifier.size(12.dp))
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = "Archive",
                                    tint = MutedText,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            scope.launch {
                                                val updated = habit.copy(isArchived = true)
                                                habitDao.updateHabit(updated)
                                                ReminderScheduler.cancelHabitReminder(context, updated.id)
                                                LocalJsonStore.save(context, habitDao)
                                                if (syncService.isConfigured) syncService.syncHabit(updated)
                                            }
                                        }
                                )
                                Spacer(modifier = Modifier.size(12.dp))
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = Color.Red,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            scope.launch {
                                                ReminderScheduler.cancelHabitReminder(context, habit.id)
                                                habitDao.deleteHabit(habit)
                                                LocalJsonStore.save(context, habitDao)
                                                if (syncService.isConfigured) syncService.deleteHabit(habit.id)
                                            }
                                        }
                                )
                            }
                        }
                    }
                    if (archivedHabits.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("ARCHIVED", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MutedText)
                        Spacer(modifier = Modifier.height(6.dp))
                        archivedHabits.forEach { habit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(habit.title, fontSize = 14.sp, color = MutedText, modifier = Modifier.weight(1f))
                                Icon(
                                    imageVector = Icons.Default.Unarchive,
                                    contentDescription = "Unarchive",
                                    tint = CobaltBlue,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            scope.launch {
                                                val updated = habit.copy(isArchived = false)
                                                habitDao.updateHabit(updated)
                                                ReminderScheduler.scheduleHabitReminder(context, updated)
                                                LocalJsonStore.save(context, habitDao)
                                                if (syncService.isConfigured) syncService.syncHabit(updated)
                                            }
                                        }
                                )
                                Spacer(modifier = Modifier.size(12.dp))
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = Color.Red,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            scope.launch {
                                                ReminderScheduler.cancelHabitReminder(context, habit.id)
                                                habitDao.deleteHabit(habit)
                                                LocalJsonStore.save(context, habitDao)
                                                if (syncService.isConfigured) syncService.deleteHabit(habit.id)
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHabitManagerDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = CircleShape
                ) {
                    Text("Done", color = CobaltLabel)
                }
            }
        )
    }

    if (showDataBackupDialog) {
        AlertDialog(
            onDismissRequest = { showDataBackupDialog = false },
            title = { Text("Data & Backup", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Auto-saved on phone as ${LocalJsonStore.FILE_NAME}",
                        fontSize = 12.sp,
                        color = SecondaryText
                    )
                    Text(
                        text = if (syncService.isConfigured) "Supabase Cloud: Connected" else "Supabase Cloud: Not Configured (set keys in AppConfig.kt)",
                        fontSize = 12.sp,
                        color = if (syncService.isConfigured) CobaltBlue else MutedText
                    )

                    TextButton(
                        onClick = {
                            scope.launch {
                                val jsonString = LocalJsonStore.exportJsonString(context, habitDao)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, LocalJsonStore.FILE_NAME)
                                    putExtra(Intent.EXTRA_TEXT, jsonString)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Export JSON"))
                                showDataBackupDialog = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Data as JSON", color = CobaltBlue, modifier = Modifier.fillMaxWidth())
                    }

                    TextButton(
                        onClick = {
                            showDataBackupDialog = false
                            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import JSON Backup", color = CobaltBlue, modifier = Modifier.fillMaxWidth())
                    }

                    TextButton(
                        onClick = {
                            val sb = StringBuilder("Habit,Date,Completed,Slip\n")
                            val logsGrouped = allLogs.groupBy { it.habitId }
                            allHabits.forEach { habit ->
                                val escaped = habit.title.replace("\"", "\"\"")
                                logsGrouped[habit.id].orEmpty().forEach { log ->
                                    sb.append("\"$escaped\",${log.dateString},${log.isCompleted},${log.isSlip}\n")
                                }
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "HabitTracker_Logs.csv")
                                putExtra(Intent.EXTRA_TEXT, sb.toString())
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export CSV"))
                            showDataBackupDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Logs as CSV", color = CobaltBlue, modifier = Modifier.fillMaxWidth())
                    }

                    TextButton(
                        onClick = {
                            showDataBackupDialog = false
                            showResetDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset All Data", color = Color.Red, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDataBackupDialog = false }) {
                    Text("Close", color = MutedText)
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset All Data", fontWeight = FontWeight.SemiBold) },
            text = { Text("This will permanently delete all habits and logs from your device.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            ReminderScheduler.cancelAll(context, habitDao)
                            habitDao.deleteAllLogs()
                            habitDao.deleteAllHabits()
                            LocalJsonStore.clear(context, habitDao)
                            if (syncService.isConfigured) {
                                syncService.resetCloudData()
                            }
                        }
                        showResetDialog = false
                        Toast.makeText(context, "All data reset", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                    shape = CircleShape
                ) {
                    Text("Delete Everything", color = CobaltLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = MutedText)
                }
            }
        )
    }

    if (showAuthDialog) {
        Dialog(
            onDismissRequest = { showAuthDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AuthScreen(
                syncService = syncService,
                onAuthSuccess = {
                    showAuthDialog = false
                    subscriptionManager?.connectAndRefresh()
                    scope.launch {
                        if (syncService.isConfigured) {
                            syncService.syncWithLocalDb(habitDao)
                        }
                        ReminderScheduler.rescheduleAll(context, habitDao)
                    }
                },
                onDismiss = { showAuthDialog = false }
            )
        }
    }

    if (showAdminGrantsDialog) {
        AdminProGrantsDialog(
            syncService = syncService,
            subscriptionManager = subscriptionManager,
            onDismiss = { showAdminGrantsDialog = false }
        )
    }

    if (showDailyWheelPicker) {
        WheelTimePickerDialog(
            initialHour = dailyReminderHour,
            initialMinute = dailyReminderMinute,
            title = "Daily Reminder Time",
            onDismiss = { showDailyWheelPicker = false },
            onConfirm = { h, m ->
                dailyReminderHour = h
                dailyReminderMinute = m
                prefs.edit()
                    .putInt("daily_reminder_hour", h)
                    .putInt("daily_reminder_minute", m)
                    .apply()
                ReminderScheduler.scheduleDailyReminder(context, h, m)
                scope.launch {
                    LocalJsonStore.save(context, habitDao)
                    if (syncService.isConfigured) {
                        syncService.syncPreferences()
                    }
                }
                showDailyWheelPicker = false
            }
        )
    }

    editingHabit?.let { habitToEdit ->
        AddHabitDialog(
            existingHabit = habitToEdit,
            existingGroups = allHabits.map { it.groupName }.distinct(),
            onDismiss = { editingHabit = null },
            onSave = { updated ->
                scope.launch {
                    habitDao.updateHabit(updated)
                    ReminderScheduler.scheduleHabitReminder(context, updated)
                    LocalJsonStore.save(context, habitDao)
                    if (syncService.isConfigured) syncService.syncHabit(updated)
                }
                editingHabit = null
            }
        )
    }
}

@Composable
private fun SettingsChevronRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(15.dp))
        }

        Spacer(modifier = Modifier.size(12.dp))

        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PrimaryText)

        Spacer(modifier = Modifier.weight(1f))

        Text(subtitle, fontSize = 12.sp, color = MutedText)

        Spacer(modifier = Modifier.size(6.dp))

        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MutedText, modifier = Modifier.size(16.dp))
    }
}
