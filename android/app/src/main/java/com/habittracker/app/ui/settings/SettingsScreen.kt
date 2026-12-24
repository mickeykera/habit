package com.habittracker.app.ui.settings

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.IOException
import java.io.File
import androidx.core.content.FileProvider
import android.content.ClipData
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.health.HealthDataManager
import com.habittracker.app.health.HealthMetricsSnapshot
import com.habittracker.app.monetization.AdManager
import com.habittracker.app.monetization.AdminProGrantsDialog
import com.habittracker.app.monetization.SubscriptionManager
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.security.SecurityHelper
import com.habittracker.app.service.DailyQuote
import com.habittracker.app.service.DailyQuotesService
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.ui.components.DailyQuoteIllustration
import com.habittracker.app.ui.components.StressPulseGraphic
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
import com.habittracker.app.theme.WallpaperTheme
import com.habittracker.app.theme.applyWallpaperTheme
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
    var showDailyQuotesDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showSafeLockDialog by remember { mutableStateOf(false) }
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
            // 1. TOP MODULE: Moods (Health Connect + Weekly Strip + Pro Mood Chart)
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
                    val providerLabel = healthSnapshot.deviceProfile?.provider?.displayName ?: "Health"
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Moods", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                        Text(
                            text = if (healthSnapshot.hasPermission) "$providerLabel synced · Tap day to log" else "Sync moods via $providerLabel or tap day",
                            fontSize = 11.sp,
                            color = MutedText
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CobaltBlue)
                            .clickable(enabled = !isHealthSyncing) { requestOrSyncHealth() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(12.dp))
                            Text(
                                text = when {
                                    isHealthSyncing -> "Syncing..."
                                    healthSnapshot.hasPermission -> "Sync $providerLabel"
                                    else -> "Connect $providerLabel"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CobaltLabel
                            )
                        }
                    }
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
                                val moodDate = weekStartDate.plusDays(i.toLong()).toString()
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
                                            Modifier.background(Color.White)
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

                Spacer(modifier = Modifier.height(10.dp))

                if (isSubscribed) {
                    val moodCounts = moodList.map { emoji -> emoji to moods.values.count { it == emoji } }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Mood Chart (Weekly Breakdown)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SecondaryText)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            moodCounts.forEach { (emoji, count) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height((8 + count * 8).dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (count > 0) CobaltBlue else Hairline)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(emoji, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                            .clickable { onOpenPaywall() }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(13.dp))
                            Text("Mood Chart · Unlock with Pro", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                        }
                        Text("PRO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CobaltBlue)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. SECOND MODULE: Stress Meter (Free Averages & Resting HR + Pro Calendar Summary & HRV Chart)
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MonitorHeart, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                        Text("Stress Meter", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                        StressPulseGraphic()
                    }
                    val providerLabel = healthSnapshot.deviceProfile?.provider?.displayName ?: "Health"
                    Text(
                        text = if (healthSnapshot.hasPermission) "$providerLabel Linked" else "Connect $providerLabel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CobaltBlue,
                        modifier = Modifier.clickable { requestOrSyncHealth() }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                healthSnapshot.deviceProfile?.let { prof ->
                    Text(
                        text = "Detected: ${prof.deviceDisplayName} (${prof.osLabel}) · ${prof.provider.displayName}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = SecondaryText
                    )
                }
                Text(healthSnapshot.statusMessage, fontSize = 11.sp, color = MutedText)

                Spacer(modifier = Modifier.height(10.dp))

                // Free Metrics Row: Today's Average, Yesterday's Average, Resting Heart Rate
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StressMetricTile(
                        modifier = Modifier.weight(1f),
                        label = "Today's Avg",
                        value = healthSnapshot.todayStressAverage?.toString() ?: "--"
                    )
                    StressMetricTile(
                        modifier = Modifier.weight(1f),
                        label = "Yesterday's Avg",
                        value = healthSnapshot.yesterdayStressAverage?.toString() ?: "--"
                    )
                    StressMetricTile(
                        modifier = Modifier.weight(1f),
                        label = "Resting HR",
                        value = healthSnapshot.restingHeartRateBpm?.let { "$it bpm" } ?: "--"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (isSubscribed) {
                    // Pro Unlocked: Stress Calendar Summary & HRV Chart
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Calendar Summary (30 Days)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                            Text("PRO ACTIVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CobaltBlue)
                        }

                        val today = LocalDate.now()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (offset in 29 downTo 0) {
                                val d = today.minusDays(offset.toLong())
                                val score = healthSnapshot.stressCalendarByDate[d]
                                val cellColor = when {
                                    score == null -> CardSurface
                                    score >= 70 -> Color(0xFFDC2626).copy(alpha = 0.78f)
                                    score >= 45 -> Color(0xFFF59E0B).copy(alpha = 0.78f)
                                    else -> Color(0xFF10B981).copy(alpha = 0.78f)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(cellColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = score?.toString() ?: d.dayOfMonth.toString(),
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (score != null) Color.White else MutedText
                                        )
                                    }
                                }
                            }
                        }

                        // HRV Chart (Pro)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("HRV Chart (ms)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                            val hrvPts = healthSnapshot.hrvTrendPoints
                            if (hrvPts.isEmpty()) {
                                val providerLabel = healthSnapshot.deviceProfile?.provider?.displayName ?: "Health"
                                Text("No HRV samples recorded in $providerLabel yet.", fontSize = 11.sp, color = MutedText)
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    val maxHrv = hrvPts.maxOf { it.second }.coerceAtLeast(1.0)
                                    hrvPts.takeLast(14).forEach { (_, ms) ->
                                        val h = ((ms / maxHrv) * 44.0).toFloat().coerceAtLeast(6f)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(h.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(CobaltBlue)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Pro Locked Calendar Summary & HRV Chart
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                            .clickable { onOpenPaywall() }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(14.dp))
                                Text("Calendar Summary & HRV Chart", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                            }
                            Text("UNLOCK PRO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CobaltBlue)
                        }
                        Text(
                            "Upgrade to Pro to unlock your 30-day Stress Calendar Summary and HRV Chart.",
                            fontSize = 11.sp,
                            color = MutedText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Account (if signed in) or Sign Up (if not signed in)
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
                SettingsChevronRow(
                    title = "Daily Quotes",
                    subtitle = "Live internet inspiration",
                    icon = Icons.Default.FormatQuote
                ) {
                    showDailyQuotesDialog = true
                }
                HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsChevronRow(
                    title = "Wallpapers",
                    subtitle = WallpaperTheme.options.firstOrNull { it.id == wallpaperTheme }?.label ?: "Clean White",
                    icon = Icons.Default.Palette
                ) {
                    showWallpaperDialog = true
                }
                HairlineDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsChevronRow(
                    title = "SafeLock",
                    subtitle = if (safeLockEnabled) "PIN Protected" else if (isSubscribed) "Off" else "Pro",
                    icon = Icons.Default.Security
                ) {
                    // An existing lock stays reachable after Pro ends, so it can be turned off
                    if (isSubscribed || safeLockEnabled) {
                        showSafeLockDialog = true
                    } else {
                        onOpenPaywall()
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
                    Text("v1.1", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = SecondaryText)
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
                                shareExportFile(context, LocalJsonStore.FILE_NAME, "application/json", jsonString, "Export JSON")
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
                            scope.launch {
                                shareExportFile(context, "HabitTracker_Logs.csv", "text/csv", sb.toString(), "Export CSV")
                            }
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
            text = { Text(if (isAuthenticated) {
                "This will permanently delete all habits and logs from this device, your cloud account and your other signed-in devices."
            } else {
                "This will permanently delete all habits and logs from this device."
            }) },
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

    if (showDailyQuotesDialog) {
        var currentQuote by remember { mutableStateOf<DailyQuote?>(null) }
        var isLoadingQuote by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            isLoadingQuote = true
            currentQuote = DailyQuotesService.getDailyQuote(context, forceRefresh = false)
            isLoadingQuote = false
        }

        AlertDialog(
            onDismissRequest = { showDailyQuotesDialog = false },
            containerColor = PageGround,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FormatQuote, contentDescription = null, tint = CobaltBlue)
                    Text("Daily Quotes", fontWeight = FontWeight.Bold, color = PrimaryText)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        DailyQuoteIllustration(size = 64.dp)
                    }
                    if (isLoadingQuote) {
                        Text("Searching the internet for today's quote...", fontSize = 13.sp, color = MutedText)
                    } else if (currentQuote != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardSurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "\"${currentQuote!!.text}\"",
                                fontSize = 16.sp,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Medium,
                                color = PrimaryText,
                                lineHeight = 22.sp
                            )
                            Text(
                                text = "— ${currentQuote!!.author}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CobaltBlue
                            )
                            Text(
                                text = if (currentQuote!!.isLiveFromInternet) "Fetched from online quotes feed" else "Daily offline selection",
                                fontSize = 10.sp,
                                color = MutedText
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isLoadingQuote = true
                                currentQuote = DailyQuotesService.getDailyQuote(context, forceRefresh = true)
                                isLoadingQuote = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Find Another Quote Online", color = CobaltBlue)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDailyQuotesDialog = false }) {
                    Text("Done", color = CobaltBlue)
                }
            }
        )
    }

    if (showWallpaperDialog) {
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            containerColor = PageGround,
            title = { Text("Wallpapers", fontWeight = FontWeight.Bold, color = PrimaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WallpaperTheme.options.forEach { option ->
                        val locked = option.isPro && !isSubscribed
                        val selected = wallpaperTheme == option.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CardSurface)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) CobaltBlue else Hairline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (locked) {
                                        showWallpaperDialog = false
                                        onOpenPaywall()
                                    } else {
                                        wallpaperTheme = option.id
                                        prefs.edit().putString("wallpaper_theme", option.id).apply()
                                        applyWallpaperTheme(option.id)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(option.groundColor)
                                        .border(1.dp, Hairline, CircleShape)
                                )
                                Text(option.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                            }
                            if (locked) {
                                Text("PRO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CobaltBlue)
                            } else if (selected) {
                                Text("Active", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CobaltBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWallpaperDialog = false }) {
                    Text("Done", color = CobaltBlue)
                }
            }
        )
    }

    if (showSafeLockDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSafeLockDialog = false },
            containerColor = PageGround,
            title = { Text("SafeLock PIN", fontWeight = FontWeight.Bold, color = PrimaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (safeLockEnabled) "Enter a new 4-digit PIN to update SafeLock, or disable it."
                        else "Protect HabitTracker with a salted, hashed 4-digit privacy PIN.",
                        fontSize = 13.sp,
                        color = MutedText
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) pinInput = it },
                        label = { Text("4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.length == 4) {
                            SecurityHelper.savePin(prefs, pinInput)
                            safeLockEnabled = true
                            showSafeLockDialog = false
                            Toast.makeText(context, "SafeLock PIN enabled", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Enter a 4-digit PIN", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
                ) {
                    Text("Enable Lock", color = CobaltLabel)
                }
            },
            dismissButton = {
                if (safeLockEnabled) {
                    TextButton(onClick = {
                        SecurityHelper.clearPin(prefs)
                        safeLockEnabled = false
                        showSafeLockDialog = false
                    }) {
                        Text("Disable", color = Color(0xFFDC2626))
                    }
                } else {
                    TextButton(onClick = { showSafeLockDialog = false }) {
                        Text("Cancel", color = MutedText)
                    }
                }
            }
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

@Composable
private fun StressMetricTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 10.sp, color = MutedText, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = PrimaryText)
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

        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PrimaryText, maxLines = 1)

        Spacer(modifier = Modifier.size(10.dp))

        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = MutedText,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.size(6.dp))

        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MutedText, modifier = Modifier.size(16.dp))
    }
}
