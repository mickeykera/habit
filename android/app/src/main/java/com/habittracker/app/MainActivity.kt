package com.habittracker.app

import androidx.compose.ui.platform.LocalDensity
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.firebase.FirebaseApp
import com.habittracker.app.data.AppDatabase
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import com.habittracker.app.data.LocalJsonStore
import com.habittracker.app.monetization.AdManager
import com.habittracker.app.monetization.BannerAdBar
import com.habittracker.app.monetization.HabitAdGateDialog
import com.habittracker.app.monetization.SubscriptionManager
import com.habittracker.app.monetization.SubscriptionPaywallDialog
import com.habittracker.app.notifications.ReminderScheduler
import com.habittracker.app.security.SecurityHelper
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.HabitTrackerTheme
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NegativeRed
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.theme.applyWallpaperTheme
import com.habittracker.app.ui.calendar.CalendarScreen
import com.habittracker.app.ui.components.AppMotion
import com.habittracker.app.ui.components.CheckInMethodDialog
import com.habittracker.app.ui.components.FullScreenDialog
import com.habittracker.app.ui.components.IconTile
import com.habittracker.app.ui.components.rememberHabitHistory
import com.habittracker.app.ui.friends.FriendsScreen
import com.habittracker.app.ui.report.ReportScreen
import com.habittracker.app.ui.security.PinPad
import com.habittracker.app.ui.settings.SettingsScreen
import com.habittracker.app.ui.today.AddHabitDialog
import com.habittracker.app.ui.today.TodayScreen
import kotlinx.coroutines.delay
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

private enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    TODAY("Today", Icons.Outlined.CheckCircle, Icons.Rounded.CheckCircle),
    CALENDAR("Calendar", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    FRIENDS("Friends", Icons.Outlined.People, Icons.Rounded.People),
    REPORT("Report", Icons.Outlined.BarChart, Icons.Rounded.BarChart),
    SETTINGS("Settings", Icons.Outlined.Settings, Icons.Rounded.Settings)
}

@Composable
private fun TabBar(selectedIndex: Int, onSelect: (Int) -> Unit) {
    // Five labels share one row, so they only grow a little with the phone's text size
    val fontScale = LocalDensity.current.fontScale
    val labelStyle = AppType.Caption.copy(fontSize = AppType.Caption.fontSize * (minOf(fontScale, 1.1f) / fontScale))
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).selectableGroup()) {
        Tab.entries.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 60.dp)
                    .selectable(
                        selected = selected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(index) }
                    )
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.icon,
                    contentDescription = null,
                    tint = if (selected) CobaltBlue else MutedText,
                    modifier = Modifier.size(25.dp)
                )
                Text(
                    text = tab.label,
                    style = labelStyle,
                    color = if (selected) CobaltBlue else MutedText,
                    maxLines = 1
                )
            }
        }
    }
}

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
    val history = rememberHabitHistory(habitDao)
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

    val isLocked = !isSafeLockUnlocked && SecurityHelper.isLockActive(prefs)

    Scaffold(
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(CardSurface).navigationBarsPadding()) {
                HorizontalDivider(thickness = 1.dp, color = Hairline)
                TabBar(selectedIndex = selectedIndex, onSelect = { selectedIndex = it })
                if (!isSubscribed) {
                    BannerAdBar(
                        isSubscribed = false,
                        onUpgradeClick = { showPaywallDialog = true }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedIndex == 0) {
                FloatingActionButton(
                    onClick = { showAddHabitDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = CobaltBlue,
                    contentColor = CobaltLabel,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp, pressedElevation = 1.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add habit", modifier = Modifier.size(28.dp))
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
                animationSpec = tween(durationMillis = AppMotion.FAST_MS),
                label = "tabCrossfade"
            ) { targetIndex ->
                // Settings works without it; the others stay blank for the moment it takes to load
                val loaded = history
                if (loaded == null && targetIndex != 4) return@Crossfade
                when (targetIndex) {
                    0 -> TodayScreen(
                        history = loaded!!,
                        habitDao = habitDao,
                        syncService = syncService,
                        isSubscribed = isSubscribed,
                        onOpenPaywall = { showPaywallDialog = true },
                        onOpenAdd = { showAddHabitDialog = true }
                    )
                    1 -> CalendarScreen(loaded!!, onOpenAdd = { showAddHabitDialog = true })
                    2 -> FriendsScreen(syncService, loaded!!)
                    3 -> ReportScreen(
                        history = loaded!!,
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
                existingGroups = history?.habits.orEmpty().map { it.groupName }.distinct(),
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
        FullScreenDialog(onBack = { (context as? android.app.Activity)?.moveTaskToBack(true) }) {
            SafeLockScreen(prefs = prefs, onUnlocked = { isSafeLockUnlocked = true })
        }
    }
}

@Composable
private fun SafeLockScreen(prefs: SharedPreferences, onUnlocked: () -> Unit) {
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

    fun submit(attempt: String) {
        if (System.currentTimeMillis() < cooldownUntilMs) return
        if (SecurityHelper.verifyPin(prefs, attempt)) {
            prefs.edit().remove("safe_lock_failures").remove("safe_lock_cooldown_until").apply()
            onUnlocked()
            return
        }
        failures += 1
        showError = true
        if (failures >= 5) {
            failures = 0
            cooldownUntilMs = System.currentTimeMillis() + 30_000L
        }
        prefs.edit()
            .putInt("safe_lock_failures", failures)
            .putLong("safe_lock_cooldown_until", cooldownUntilMs)
            .apply()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        IconTile(Icons.Rounded.Lock, CobaltBlue, 64.dp)
        Spacer(Modifier.height(8.dp))
        Text("Enter your PIN", style = AppType.Heading, color = PrimaryText)
        val secondsLeft = (cooldownUntilMs - nowMs + 999L) / 1000L
        Text(
            text = when {
                isCoolingDown -> "Too many wrong tries. Try again in $secondsLeft s."
                showError -> "That PIN is wrong. Try again."
                else -> "HabitTracker is locked"
            },
            style = AppType.Label,
            color = if (isCoolingDown || showError) NegativeRed else SecondaryText,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        Spacer(Modifier.height(20.dp))
        PinPad(onComplete = { submit(it) }, enabled = !isCoolingDown, onDigit = { showError = false })
    }
}
