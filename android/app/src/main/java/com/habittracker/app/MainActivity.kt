package com.habittracker.app

import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import android.content.SharedPreferences
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.habittracker.app.security.SecurityHelper
import com.habittracker.app.data.AppDatabase
import com.habittracker.app.data.Habit
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.monetization.AdManager
import com.habittracker.app.monetization.BannerAdBar
import com.habittracker.app.monetization.HabitAdGateDialog
import com.habittracker.app.monetization.SubscriptionManager
import com.habittracker.app.monetization.SubscriptionPaywallDialog
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.CardBrush
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltEnamelBrush
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.ElectricBlueBright
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.HabitTrackerTheme
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NavySurface
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.ReverseBevel
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.TopLightBevel
import com.habittracker.app.theme.WellBrush
import com.habittracker.app.theme.applyWallpaperTheme
import com.habittracker.app.ui.auth.AuthScreen
import com.habittracker.app.ui.calendar.CalendarScreen
import com.habittracker.app.ui.components.CheckInMethodDialog
import com.habittracker.app.ui.components.pressScaleClickable
import com.habittracker.app.ui.friends.FriendsScreen
import com.habittracker.app.ui.report.ReportScreen
import com.habittracker.app.ui.settings.SettingsScreen
import com.habittracker.app.ui.today.AddHabitDialog
import com.habittracker.app.ui.today.TodayScreen
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var subscriptionManagerRef: SubscriptionManager? = null
    private var syncServiceRef: SupabaseSyncService? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Firebase SDK if google-services.json is present, and set up notification channel
        try {
            FirebaseApp.initializeApp(this)
        } catch (_: Exception) {
        }
        ReminderScheduler.createNotificationChannel(this)

        val database = AppDatabase.getInstance(this)
        val habitDao = database.habitDao()
        val syncService = SupabaseSyncService(this)
        syncServiceRef = syncService
        val adManager = AdManager(this)
        val subscriptionManager = SubscriptionManager(this, syncService)
        subscriptionManagerRef = subscriptionManager

        handleDeepLink(intent)

        setContent {
            HabitTrackerTheme {
                MainScreen(
                    habitDao = habitDao,
                    syncService = syncService,
                    adManager = adManager,
                    subscriptionManager = subscriptionManager
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        lifecycleScope.launch {
            if (syncServiceRef?.handleAuthCallback(uri) == true) {
                subscriptionManagerRef?.connectAndRefresh()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        subscriptionManagerRef?.connectAndRefresh()
    }
}

data class NavItem(val label: String, val icon: ImageVector)

@Composable
fun MainScreen(
    habitDao: com.habittracker.app.data.HabitDao,
    syncService: SupabaseSyncService,
    adManager: AdManager,
    subscriptionManager: SubscriptionManager,
    onSignOut: () -> Unit = {}
) {
    var selectedIndex by remember { mutableIntStateOf(0) }
    var showAddHabitDialog by remember { mutableStateOf(false) }
    var pendingNewHabit by remember { mutableStateOf<Habit?>(null) }
    var showPaywallDialog by remember { mutableStateOf(false) }
    val isSubscribed by subscriptionManager.isSubscribed.collectAsState()
    val isAuthState by syncService.isAuthenticatedFlow.collectAsState()
    val allHabits by habitDao.getActiveHabits().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("habit_tracker_prefs", android.content.Context.MODE_PRIVATE)
    }
    var showCheckInMethodPrompt by remember {
        mutableStateOf(!prefs.getBoolean("has_chosen_check_in_method", false))
    }
    var isSafeLockUnlocked by remember {
        mutableStateOf(!SecurityHelper.isLockActive(prefs))
    }

    DisposableEffect(context) {
        val owner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && SecurityHelper.isLockActive(prefs)) {
                isSafeLockUnlocked = false
            }
            if (event == Lifecycle.Event.ON_START && syncService.isConfigured && syncService.isAuthenticated) {
                scope.launch {
                    syncService.syncOnReturn(habitDao)
                    ReminderScheduler.rescheduleAll(context, habitDao)
                }
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        applyWallpaperTheme(prefs.getString("wallpaper_theme", "default") ?: "default")
    }

    fun commitNewHabit(newHabit: Habit) {
        scope.launch {
            // New habits go to the end of the list
            val nextOrder = (habitDao.getAllHabits().maxOfOrNull { it.sortOrder } ?: -1) + 1
            val habit = newHabit.copy(sortOrder = nextOrder)
            habitDao.insertHabit(habit)
            ReminderScheduler.scheduleHabitReminder(context, habit)
            LocalJsonStore.save(context, habitDao)
            if (syncService.isConfigured) {
                syncService.syncHabit(habit)
                syncService.syncTodayStats(habitDao)
            }
        }
    }

    LaunchedEffect(isAuthState, syncService.isConfigured) {
        subscriptionManager.connectAndRefresh()
        LocalJsonStore.restoreIfNeeded(context, habitDao)
        if (syncService.isConfigured && isAuthState) {
            syncService.syncWithLocalDb(habitDao)
        }
        LocalJsonStore.save(context, habitDao)
        ReminderScheduler.rescheduleAll(context, habitDao)
    }

    val navItems = listOf(
        NavItem("Today", Icons.Default.Home),
        NavItem("Calendar", Icons.Default.CalendarMonth),
        NavItem("Friends", Icons.Default.People),
        NavItem("Report", Icons.Default.BarChart),
        NavItem("Settings", Icons.Default.Settings)
    )

    val isLocked = !isSafeLockUnlocked && SecurityHelper.isLockActive(prefs)

    Scaffold(
        topBar = {
            if (!isSubscribed) {
                Box(modifier = Modifier.statusBarsPadding()) {
                    BannerAdBar(
                        isSubscribed = false,
                        onUpgradeClick = { showPaywallDialog = true }
                    )
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .clip(CircleShape)
                        .background(CardSurface)
                        .border(1.dp, Hairline, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        navItems.forEachIndexed { index, item ->
                            val isSelected = selectedIndex == index

                            if (index == 0 && selectedIndex == 0) {
                                // Smart + shortcut on Tab 1: Solid Royal Blue circular button
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(CobaltBlue)
                                        .pressScaleClickable(pressedScale = 0.95f) { showAddHabitDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add Habit",
                                        tint = CobaltLabel,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .height(38.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (isSelected) {
                                                Modifier.background(CobaltBlue.copy(alpha = 0.12f))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { selectedIndex = index }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = if (isSelected) CobaltBlue else SecondaryText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isSubscribed) {
                    BannerAdBar(
                        isSubscribed = false,
                        onUpgradeClick = { showPaywallDialog = true }
                    )
                }
            }
        },
        containerColor = PageGround
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Crossfade(
                targetState = selectedIndex,
                animationSpec = tween(durationMillis = 220),
                label = "tabCrossfade"
            ) { targetIndex ->
                when (targetIndex) {
                    0 -> TodayScreen(
                        habitDao = habitDao,
                        syncService = syncService,
                        isSubscribed = isSubscribed,
                        onOpenPaywall = { showPaywallDialog = true },
                        onOpenAdd = { showAddHabitDialog = true }
                    )
                    1 -> CalendarScreen(habitDao, onOpenAdd = { showAddHabitDialog = true })
                    2 -> FriendsScreen(syncService, habitDao)
                    3 -> ReportScreen(
                        habitDao = habitDao,
                        isSubscribed = isSubscribed,
                        onOpenPaywall = { showPaywallDialog = true }
                    )
                    4 -> SettingsScreen(
                        habitDao = habitDao,
                        syncService = syncService,
                        subscriptionManager = subscriptionManager,
                        adManager = adManager,
                        onOpenPaywall = { showPaywallDialog = true },
                        onSignOut = onSignOut
                    )
                }
            }
        }

        if (showAddHabitDialog) {
            AddHabitDialog(
                existingGroups = allHabits.map { it.groupName }.distinct(),
                isSubscribed = isSubscribed,
                onOpenPaywall = { showPaywallDialog = true },
                onDismiss = { showAddHabitDialog = false },
                onSave = { newHabit ->
                    showAddHabitDialog = false
                    if (isSubscribed || adManager.consumeHabitCreditIfAvailable()) {
                        commitNewHabit(newHabit)
                    } else {
                        pendingNewHabit = newHabit
                    }
                }
            )
        }

        if (showCheckInMethodPrompt && !isLocked) {
            CheckInMethodDialog(
                initialMethod = prefs.getString("check_in_method", "tap") ?: "tap",
                onSelect = { chosen ->
                    prefs.edit()
                        .putString("check_in_method", chosen)
                        .putBoolean("has_chosen_check_in_method", true)
                        .apply()
                    showCheckInMethodPrompt = false
                    scope.launch { LocalJsonStore.save(context, habitDao) }
                }
            )
        }

        pendingNewHabit?.let { habitToUnlock ->
            HabitAdGateDialog(
                adManager = adManager,
                onUnlockSingleHabit = {
                    pendingNewHabit = null
                    commitNewHabit(habitToUnlock)
                },
                onUnlockThreeHabits = {
                    pendingNewHabit = null
                    commitNewHabit(habitToUnlock)
                },
                onOpenSubscription = {
                    pendingNewHabit = null
                    showPaywallDialog = true
                },
                onDismiss = {
                    pendingNewHabit = null
                }
            )
        }

        if (showPaywallDialog) {
            SubscriptionPaywallDialog(
                subscriptionManager = subscriptionManager,
                onDismiss = { showPaywallDialog = false }
            )
        }
    }

    if (isLocked) {
        // A window of its own covers the bars and any open dialog, while the screens underneath
        // keep their state (a picked file or a half-written habit survives locking).
        Dialog(
            onDismissRequest = { (context as? android.app.Activity)?.moveTaskToBack(true) },
            properties = DialogProperties(
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            SafeLockScreen(prefs = prefs, onUnlocked = { isSafeLockUnlocked = true })
        }
    }
}

@Composable
private fun SafeLockScreen(prefs: SharedPreferences, onUnlocked: () -> Unit) {
    var attempt by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    // Persisted, so restarting the app doesn't reset the attempt limit
    var failures by remember { mutableIntStateOf(prefs.getInt("safe_lock_failures", 0)) }
    var cooldownUntilMs by remember { mutableLongStateOf(prefs.getLong("safe_lock_cooldown_until", 0L)) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val isCoolingDown = nowMs < cooldownUntilMs

    LaunchedEffect(cooldownUntilMs) {
        while (System.currentTimeMillis() < cooldownUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(250L)
        }
        nowMs = System.currentTimeMillis()
    }

    fun submit() {
        if (System.currentTimeMillis() < cooldownUntilMs) return
        if (SecurityHelper.verifyPin(prefs, attempt)) {
            prefs.edit().remove("safe_lock_failures").remove("safe_lock_cooldown_until").apply()
            onUnlocked()
            return
        }
        failures += 1
        showError = true
        attempt = ""
        if (failures >= 5) {
            failures = 0
            cooldownUntilMs = System.currentTimeMillis() + 30_000L
        }
        prefs.edit()
            .putInt("safe_lock_failures", failures)
            .putLong("safe_lock_cooldown_until", cooldownUntilMs)
            .apply()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(NavySurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(32.dp))
            }
            Text("SafeLock", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = com.habittracker.app.theme.PrimaryText)
            Text("Enter your 4-digit PIN to unlock HabitTracker", fontSize = 13.sp, color = MutedText)
            OutlinedTextField(
                value = attempt,
                onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) attempt = it },
                label = { Text("4-digit PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.width(180.dp)
            )
            if (isCoolingDown) {
                val secs = (cooldownUntilMs - nowMs + 999L) / 1000L
                Text("Too many attempts. Try again in ${secs}s", fontSize = 12.sp, color = com.habittracker.app.theme.NegativeRed)
            } else if (showError) {
                Text("Incorrect PIN", fontSize = 12.sp, color = com.habittracker.app.theme.NegativeRed)
            }
            Button(
                onClick = { submit() },
                enabled = !isCoolingDown && attempt.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                shape = CircleShape
            ) {
                Text("Unlock", color = CobaltLabel)
            }
        }
    }
}
