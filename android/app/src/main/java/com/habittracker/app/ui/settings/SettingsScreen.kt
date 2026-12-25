package com.habittracker.app.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.health.connect.client.PermissionController
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.color
import com.habittracker.app.health.HealthDataManager
import com.habittracker.app.health.HealthMetricsSnapshot
import com.habittracker.app.monetization.AdManager
import com.habittracker.app.monetization.AdminProGrantsDialog
import com.habittracker.app.monetization.SubscriptionManager
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.security.SecurityHelper
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.WallpaperTheme
import com.habittracker.app.theme.applyWallpaperTheme
import com.habittracker.app.ui.auth.AuthScreen
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppDialog
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.Avatar
import com.habittracker.app.ui.components.ConfirmDialog
import com.habittracker.app.ui.components.IconTile
import com.habittracker.app.ui.components.NavRow
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.ProTag
import com.habittracker.app.ui.components.QuietButton
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.ScreenHeader
import com.habittracker.app.ui.components.ScreenPadding
import com.habittracker.app.ui.components.SecondaryButton
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.SegmentedControl
import com.habittracker.app.ui.components.TimePickerDialog
import com.habittracker.app.ui.components.formatTime
import com.habittracker.app.ui.today.AddHabitDialog
import com.habittracker.app.ui.today.FormPanel
import com.habittracker.app.ui.today.Reveal
import com.habittracker.app.ui.today.SwitchRow
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsPage { HABITS, WELLBEING, BACKGROUND, LOCK, QUOTE, ADMIN }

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
    var openPage by remember { mutableStateOf<SettingsPage?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var habitToDelete by remember { mutableStateOf<Habit?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var newDisplayName by remember { mutableStateOf(syncService.displayName) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showHealthConnectDialog by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE) }
    var hapticsEnabled by remember { mutableStateOf(prefs.getBoolean("haptics_enabled", true)) }
    var checkInMethod by remember { mutableStateOf(prefs.getString("check_in_method", "tap") ?: "tap") }
    var dailyReminderEnabled by remember { mutableStateOf(prefs.getBoolean("daily_reminder_enabled", false)) }
    var dailyReminderHour by remember { mutableIntStateOf(prefs.getInt("daily_reminder_hour", 9)) }
    var dailyReminderMinute by remember { mutableIntStateOf(prefs.getInt("daily_reminder_minute", 0)) }
    var wallpaperTheme by remember { mutableStateOf(prefs.getString("wallpaper_theme", "default") ?: "default") }
    var safeLockEnabled by remember { mutableStateOf(SecurityHelper.isLockActive(prefs)) }
    var healthSnapshot by remember { mutableStateOf(HealthMetricsSnapshot()) }
    var isHealthSyncing by remember { mutableStateOf(false) }
    val weekStartKey = remember {
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    }
    val weekStartDate = remember(weekStartKey) { LocalDate.parse(weekStartKey) }
    val allHabits by habitDao.getAllHabitsFlow().collectAsState(initial = emptyList())
    val allLogs by habitDao.getAllLogs().collectAsState(initial = emptyList())

    val moods = remember {
        mutableStateMapOf<Int, String>().apply {
            for (i in 0..6) {
                prefs.getString("mood_${weekStartKey}_$i", null)?.let { put(i, it) }
            }
        }
    }

    suspend fun refreshHealthData() {
        isHealthSyncing = true
        val snapshot = HealthDataManager.fetchMetrics(context)
        healthSnapshot = snapshot
        if (snapshot.syncedMoodsByDate.isNotEmpty()) {
            snapshot.syncedMoodsByDate.forEach { (date, emoji) ->
                for (i in 0..6) {
                    if (weekStartDate.plusDays(i.toLong()) == date && moods[i] == null) {
                        moods[i] = emoji
                        prefs.edit().putString("mood_${weekStartKey}_$i", emoji).apply()
                    }
                }
            }
        }
        isHealthSyncing = false
    }

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        scope.launch {
            refreshHealthData()
            if (granted.isEmpty()) {
                Toast.makeText(context, "Health Connect permission required to read mood & stress metrics.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshHealthData()
    }

    fun requestOrSyncHealth() {
        scope.launch {
            val profile = HealthDataManager.detectDeviceProfile(context)
            if (profile.supportsDirectHealthConnect) {
                val alreadyGranted = HealthDataManager.hasPermissions(context)
                if (!alreadyGranted) {
                    try {
                        healthPermissionLauncher.launch(HealthDataManager.permissions)
                    } catch (_: Throwable) {
                        Toast.makeText(context, "Unable to open Health Connect permissions.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    refreshHealthData()
                }
            } else {
                showHealthConnectDialog = true
            }
        }
    }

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
                        if (count > 0) syncService.markAllHabitsEdited(habitDao)
                        syncService.syncWithLocalDb(habitDao)
                    }
                    val message = if (count > 0) "Imported $count habits" else "No habits found in that file"
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not read JSON file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun savePreferences() {
        scope.launch {
            LocalJsonStore.save(context, habitDao)
            if (syncService.isConfigured) syncService.syncPreferences()
        }
    }

    fun setMood(day: Int, mood: String?) {
        val key = "mood_${weekStartKey}_$day"
        if (mood != null) {
            moods[day] = mood
            prefs.edit().putString(key, mood).apply()
        } else {
            moods.remove(day)
            prefs.edit().remove(key).apply()
        }
        scope.launch {
            LocalJsonStore.save(context, habitDao)
            if (syncService.isConfigured) syncService.syncMood(weekStartDate.plusDays(day.toLong()).toString(), mood)
        }
    }

    fun setDailyReminder(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        dailyReminderEnabled = enabled
        prefs.edit().putBoolean("daily_reminder_enabled", enabled).apply()
        if (enabled) {
            ReminderScheduler.scheduleDailyReminder(context, dailyReminderHour, dailyReminderMinute)
        } else {
            ReminderScheduler.cancelDailyReminder(context)
        }
        savePreferences()
    }

    fun setArchived(habit: Habit, archived: Boolean) {
        scope.launch {
            val updated = habit.copy(isArchived = archived)
            habitDao.updateHabit(updated)
            if (archived) {
                ReminderScheduler.cancelHabitReminder(context, updated.id)
            } else {
                ReminderScheduler.scheduleHabitReminder(context, updated)
            }
            LocalJsonStore.save(context, habitDao)
            if (syncService.isConfigured) syncService.syncHabit(updated)
        }
    }

    fun deleteHabit(habit: Habit) {
        scope.launch {
            ReminderScheduler.cancelHabitReminder(context, habit.id)
            habitDao.deleteHabit(habit)
            LocalJsonStore.save(context, habitDao)
            if (syncService.isConfigured) syncService.deleteHabit(habit.id)
        }
    }

    fun exportCsv() {
        val csv = StringBuilder("Habit,Date,Completed,Slip\n")
        val logsByHabit = allLogs.groupBy { it.habitId }
        allHabits.forEach { habit ->
            val escaped = habit.title.replace("\"", "\"\"")
            logsByHabit[habit.id].orEmpty().forEach { log ->
                csv.append("\"$escaped\",${log.dateString},${log.isCompleted},${log.isSlip}\n")
            }
        }
        scope.launch { shareExportFile(context, "HabitTracker_Logs.csv", "text/csv", csv.toString(), "Export check-ins") }
    }

    Column(modifier = Modifier.fillMaxSize().background(PageGround)) {
        ScreenHeader("Settings")
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            AccountCard(
                isSignedIn = isAuthenticated,
                name = syncService.displayName,
                email = syncService.currentUserEmail,
                onEditName = {
                    newDisplayName = syncService.displayName
                    showNameDialog = true
                },
                onSignIn = { showAuthDialog = true }
            )

            FormPanel {
                NavRow(
                    icon = Icons.Rounded.WorkspacePremium,
                    tint = HabitColor.AMBER.color,
                    title = "HabitTracker Pro",
                    hint = when {
                        isSubscribed -> "Active, thank you"
                        adFreeCredits == 1 -> "1 ad-free habit left"
                        adFreeCredits > 0 -> "$adFreeCredits ad-free habits left"
                        else -> "No ads, yearly report, trends and more"
                    },
                    onClick = onOpenPaywall
                )
                if (isAuthenticated && isAdmin && syncService.canGivePro) {
                    RowDivider(66.dp)
                    NavRow(Icons.Rounded.PersonAdd, "Give someone Pro", onClick = { openPage = SettingsPage.ADMIN }, tint = HabitColor.VIOLET.color)
                }
            }

            SettingsGroup("Habits") {
                NavRow(
                    Icons.Rounded.Checklist, "Manage habits",
                    onClick = { openPage = SettingsPage.HABITS },
                    value = "${allHabits.count { !it.isArchived }}",
                    tint = HabitColor.GREEN.color
                )
                RowDivider(66.dp)
                NavRow(
                    Icons.Rounded.Mood, "Mood and stress",
                    onClick = { openPage = SettingsPage.WELLBEING },
                    tint = HabitColor.PINK.color
                )
                RowDivider(66.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 16.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconTile(Icons.Rounded.TouchApp, HabitColor.BLUE.color, 36.dp)
                    Text("Check in by", style = AppType.BodyStrong, color = PrimaryText, modifier = Modifier.weight(1f))
                    SegmentedControl(
                        options = listOf("tap", "swipe"),
                        selected = checkInMethod,
                        label = { if (it == "tap") "Tap" else "Swipe" },
                        onSelect = { method ->
                            checkInMethod = method
                            prefs.edit()
                                .putString("check_in_method", method)
                                .putBoolean("has_chosen_check_in_method", true)
                                .apply()
                            scope.launch { LocalJsonStore.save(context, habitDao) }
                        },
                        modifier = Modifier.width(148.dp).padding(vertical = 8.dp)
                    )
                }
                RowDivider(66.dp)
                SwitchRow(
                    icon = Icons.Rounded.Vibration,
                    tint = HabitColor.TEAL.color,
                    label = "Vibrate on check-in",
                    checked = hapticsEnabled,
                    onCheckedChange = { enabled ->
                        hapticsEnabled = enabled
                        prefs.edit().putBoolean("haptics_enabled", enabled).apply()
                        savePreferences()
                    }
                )
            }

            SettingsGroup("Reminders") {
                SwitchRow(
                    icon = Icons.Rounded.Notifications,
                    tint = HabitColor.CORAL.color,
                    label = "Daily reminder",
                    hint = "Only when habits are still open",
                    checked = dailyReminderEnabled,
                    onCheckedChange = { setDailyReminder(it) }
                )
                Reveal(visible = dailyReminderEnabled) {
                    Column {
                        RowDivider(66.dp)
                        NavRow(
                            Icons.Rounded.Schedule, "Time",
                            onClick = { showTimePicker = true },
                            value = formatTime(context, dailyReminderHour, dailyReminderMinute),
                            tint = HabitColor.CORAL.color
                        )
                    }
                }
            }

            SettingsGroup("App") {
                NavRow(
                    Icons.Rounded.Palette, "Background",
                    onClick = { openPage = SettingsPage.BACKGROUND },
                    value = WallpaperTheme.options.firstOrNull { it.id == wallpaperTheme }?.label,
                    tint = HabitColor.VIOLET.color
                )
                RowDivider(66.dp)
                NavRow(
                    Icons.Rounded.Lock, "PIN lock",
                    onClick = {
                        // An existing lock stays reachable after Pro ends, so it can be turned off
                        if (isSubscribed || safeLockEnabled) openPage = SettingsPage.LOCK else onOpenPaywall()
                    },
                    value = if (safeLockEnabled) "On" else if (isSubscribed) "Off" else null,
                    trailing = if (!isSubscribed && !safeLockEnabled) ({ ProTag() }) else null,
                    tint = HabitColor.SKY.color
                )
                RowDivider(66.dp)
                NavRow(Icons.Rounded.FormatQuote, "Quote of the day", onClick = { openPage = SettingsPage.QUOTE }, tint = HabitColor.AMBER.color)
            }

            SettingsGroup("Your data") {
                NavRow(
                    Icons.Rounded.FileUpload, "Save a backup",
                    hint = "Habits, check-ins and settings",
                    showsChevron = false,
                    onClick = {
                        scope.launch {
                            val json = LocalJsonStore.exportJsonString(context, habitDao)
                            shareExportFile(context, LocalJsonStore.FILE_NAME, "application/json", json, "Save a backup")
                        }
                    }
                )
                RowDivider(66.dp)
                NavRow(
                    Icons.Rounded.FileDownload, "Restore a backup",
                    showsChevron = false,
                    onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                )
                RowDivider(66.dp)
                NavRow(
                    Icons.Rounded.TableChart, "Export check-ins",
                    hint = "A CSV file for spreadsheets",
                    showsChevron = false,
                    onClick = { exportCsv() }
                )
                RowDivider(66.dp)
                NavRow(
                    Icons.Rounded.DeleteForever, "Delete everything",
                    showsChevron = false,
                    tint = NegativeRed,
                    titleColor = NegativeRed,
                    onClick = { showResetDialog = true }
                )
            }

            if (isAuthenticated) {
                SecondaryButton("Sign out", onClick = { showSignOutDialog = true }, color = NegativeRed)
            }

            val version = remember(context) {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            }
            Text(
                "HabitTracker $version",
                style = AppType.Label,
                color = MutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    when (openPage) {
        SettingsPage.HABITS -> HabitManagerPage(
            habits = allHabits,
            onEdit = { editingHabit = it },
            onArchive = { habit, archived -> setArchived(habit, archived) },
            onDelete = { habitToDelete = it },
            onDismiss = { openPage = null }
        )
        SettingsPage.WELLBEING -> WellbeingPage(
            health = healthSnapshot,
            isSyncing = isHealthSyncing,
            moods = moods,
            weekStart = weekStartDate,
            isSubscribed = isSubscribed,
            onMood = { day, mood -> setMood(day, mood) },
            onConnect = { requestOrSyncHealth() },
            onOpenPaywall = onOpenPaywall,
            onDismiss = { openPage = null }
        )
        SettingsPage.BACKGROUND -> BackgroundPage(
            selected = wallpaperTheme,
            isSubscribed = isSubscribed,
            onSelect = { id ->
                wallpaperTheme = id
                prefs.edit().putString("wallpaper_theme", id).apply()
                applyWallpaperTheme(id)
            },
            onOpenPaywall = onOpenPaywall,
            onDismiss = { openPage = null }
        )
        SettingsPage.LOCK -> LockPage(
            isEnabled = safeLockEnabled,
            onSave = { pin ->
                SecurityHelper.savePin(prefs, pin)
                safeLockEnabled = true
                openPage = null
                Toast.makeText(context, "PIN lock is on", Toast.LENGTH_SHORT).show()
            },
            onTurnOff = {
                SecurityHelper.clearPin(prefs)
                safeLockEnabled = false
                openPage = null
            },
            onDismiss = { openPage = null }
        )
        SettingsPage.QUOTE -> QuotePage(onDismiss = { openPage = null })
        SettingsPage.ADMIN -> AdminProGrantsDialog(
            syncService = syncService,
            subscriptionManager = subscriptionManager,
            onDismiss = { openPage = null }
        )
        null -> Unit
    }

    if (showTimePicker) {
        TimePickerDialog(
            title = "Daily reminder",
            initialHour = dailyReminderHour,
            initialMinute = dailyReminderMinute,
            onConfirm = { hour, minute ->
                dailyReminderHour = hour
                dailyReminderMinute = minute
                prefs.edit()
                    .putInt("daily_reminder_hour", hour)
                    .putInt("daily_reminder_minute", minute)
                    .apply()
                ReminderScheduler.scheduleDailyReminder(context, hour, minute)
                savePreferences()
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showNameDialog) {
        AppDialog(
            title = "Your name",
            message = "Your friends see this name.",
            onDismiss = { showNameDialog = false },
            buttons = {
                PrimaryButton("Save", enabled = newDisplayName.isNotBlank(), onClick = {
                    val trimmed = newDisplayName.trim()
                    scope.launch {
                        syncService.updateDisplayName(trimmed)
                        LocalJsonStore.save(context, habitDao)
                    }
                    showNameDialog = false
                })
                QuietButton("Cancel", onClick = { showNameDialog = false }, color = SecondaryText)
            }
        ) {
            AppTextField(
                value = newDisplayName,
                onValueChange = { newDisplayName = it },
                label = "Name",
                showsLabel = false,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )
        }
    }

    habitToDelete?.let { habit ->
        ConfirmDialog(
            title = "Delete ${habit.title}?",
            message = "Its whole history is deleted too. To keep the history, archive the habit instead.",
            confirmLabel = "Delete habit",
            onConfirm = {
                deleteHabit(habit)
                habitToDelete = null
            },
            onDismiss = { habitToDelete = null }
        )
    }

    if (showSignOutDialog) {
        ConfirmDialog(
            title = "Sign out?",
            message = "Your habits stay on this phone. They stop syncing until you sign in again.",
            confirmLabel = "Sign out",
            onConfirm = {
                showSignOutDialog = false
                syncService.signOut()
                subscriptionManager?.connectAndRefresh()
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }

    if (showResetDialog) {
        ConfirmDialog(
            title = "Delete everything?",
            message = if (isAuthenticated) {
                "All habits and check-ins are permanently deleted from this phone, your account and your other signed-in devices."
            } else {
                "All habits and check-ins are permanently deleted from this phone."
            },
            confirmLabel = "Delete everything",
            onConfirm = {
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
                Toast.makeText(context, "Everything was deleted", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showAuthDialog) {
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

    if (showHealthConnectDialog) {
        val profile = healthSnapshot.deviceProfile ?: HealthDataManager.detectDeviceProfile(context)
        HealthConnectionDialog(
            context = context,
            profile = profile,
            initialRestingHr = healthSnapshot.restingHeartRateBpm,
            initialStressScore = healthSnapshot.todayStressAverage,
            onLinkedAndSynced = {
                scope.launch {
                    refreshHealthData()
                }
            },
            onDismiss = { showHealthConnectDialog = false }
        )
    }

    editingHabit?.let { habitToEdit ->
        AddHabitDialog(
            existingHabit = habitToEdit,
            existingGroups = allHabits.map { it.groupName }.distinct(),
            isSubscribed = isSubscribed,
            onOpenPaywall = onOpenPaywall,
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
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        FormPanel(content = content)
    }
}

@Composable
private fun AccountCard(isSignedIn: Boolean, name: String, email: String, onEditName: () -> Unit, onSignIn: () -> Unit) {
    if (isSignedIn) {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Avatar(name.trim().take(2).uppercase().ifBlank { "ME" }, CobaltBlue, 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = AppType.Heading, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (email.isNotBlank()) {
                        Text(email, style = AppType.Label, color = SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                AppIconButton(Icons.Rounded.Edit, "Change your name", onClick = onEditName, tint = MutedText)
            }
        }
    } else {
        AppCard(spacing = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconTile(Icons.Rounded.CloudUpload, CobaltBlue, 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Keep your habits safe", style = AppType.Section, color = PrimaryText)
                    Text("Back them up and use them on all your devices", style = AppType.Label, color = SecondaryText)
                }
            }
            PrimaryButton("Sign in or create an account", onClick = onSignIn)
        }
    }
}

/** Shares [content] as an attached file; long histories don't fit in an intent's text extra. */
private suspend fun shareExportFile(
    context: Context,
    fileName: String,
    mimeType: String,
    content: String,
    chooserTitle: String
) {
    try {
        val uri = withContext(Dispatchers.IO) {
            val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, fileName)
            file.writeText(content)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    } catch (_: IOException) {
        Toast.makeText(context, "Could not create the export file", Toast.LENGTH_SHORT).show()
    }
}
