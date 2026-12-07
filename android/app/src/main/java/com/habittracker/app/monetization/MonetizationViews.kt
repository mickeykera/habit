package com.habittracker.app.monetization

import android.app.Activity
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.habittracker.app.config.AppConfig
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.ElectricBlueBright
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.InverseSurface
import com.habittracker.app.theme.InverseText
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.NavyElevated
import com.habittracker.app.theme.NavySurface
import com.habittracker.app.theme.NavyTrack
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BannerAdBar(
    isSubscribed: Boolean,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isSubscribed) return

    var adFilled by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(CardSurface)
            .border(0.5.dp, Hairline),
        contentAlignment = Alignment.Center
    ) {
        if (!adFilled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpgradeClick() }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(InverseSurface)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text("AD", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = InverseText)
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "HabitTracker Free · Upgrade to remove ads",
                        fontSize = 12.sp,
                        color = SecondaryText
                    )
                }
                Text(
                    text = "Go Pro",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CobaltBlue
                )
            }
        }

        AndroidView(
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = AppConfig.ANDROID_BANNER_AD_UNIT_ID
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            adFilled = true
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            adFilled = false
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

enum class HabitAdMode(val durationSeconds: Int, val isSkippableAfter5s: Boolean) {
    ONE_HABIT_SKIPPABLE(durationSeconds = 5, isSkippableAfter5s = true),
    THREE_HABITS_UNSKIPPABLE(durationSeconds = 30, isSkippableAfter5s = false)
}

@Composable
fun HabitAdGateDialog(
    adManager: AdManager,
    onUnlockSingleHabit: () -> Unit,
    onUnlockThreeHabits: () -> Unit,
    onOpenSubscription: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var activeAdMode by remember { mutableStateOf<HabitAdMode?>(null) }

    if (activeAdMode != null) {
        val mode = activeAdMode!!
        TimedHabitAdOverlay(
            mode = mode,
            onCompleted = {
                activeAdMode = null
                if (mode == HabitAdMode.ONE_HABIT_SKIPPABLE) {
                    onUnlockSingleHabit()
                } else {
                    adManager.grantThreeHabitPackAfterCurrent()
                    onUnlockThreeHabits()
                }
            },
            onCancel = {
                activeAdMode = null
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageGround,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(
                text = "Watch an Ad to Add Habit",
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose how you'd like to unlock adding habits, or subscribe to remove all ads.",
                    fontSize = 13.sp,
                    color = SecondaryText
                )

                Button(
                    onClick = {
                        val shown = adManager.showInterstitialIfLoaded(activity) {
                            onUnlockSingleHabit()
                        }
                        if (!shown) {
                            activeAdMode = HabitAdMode.ONE_HABIT_SKIPPABLE
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Add 1 Habit (5s Skippable Ad)",
                        color = CobaltLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        val shown = adManager.showRewardedIfLoaded(
                            activity = activity,
                            onRewardEarned = {
                                adManager.grantThreeHabitPackAfterCurrent()
                                onUnlockThreeHabits()
                            },
                            onDismissedWithoutReward = {
                                // Require full 30s watch to unlock 3 habits
                            }
                        )
                        if (!shown) {
                            activeAdMode = HabitAdMode.THREE_HABITS_UNSKIPPABLE
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = PrimaryText, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Add 3 Habits Ad-Free (30s Unskippable)",
                        color = PrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                TextButton(
                    onClick = onOpenSubscription,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Go Ad-Free with Pro Subscription", color = CobaltBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedText)
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun TimedHabitAdOverlay(
    mode: HabitAdMode,
    onCompleted: () -> Unit,
    onCancel: () -> Unit
) {
    var secondsLeft by remember(mode) { mutableIntStateOf(mode.durationSeconds) }
    val canSkipOrClose = secondsLeft == 0

    LaunchedEffect(mode) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    Dialog(
        onDismissRequest = { if (canSkipOrClose) onCancel() },
        properties = DialogProperties(
            dismissOnBackPress = canSkipOrClose,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NavySurface)
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (mode.isSkippableAfter5s) {
                            if (canSkipOrClose) "Skippable Ad · Ready" else "Skippable in ${secondsLeft}s"
                        } else {
                            if (canSkipOrClose) "30s Ad Complete" else "Unskippable Ad · ${secondsLeft}s"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                if (canSkipOrClose) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CobaltBlue)
                            .clickable { onCompleted() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (mode.isSkippableAfter5s) "Skip & Save Habit" else "Claim 3 Habits",
                            color = CobaltLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Icon(Icons.Default.Close, contentDescription = "Continue", tint = CobaltLabel, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(NavyElevated)
                    .border(1.dp, NavyTrack, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "SPONSORED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElectricBlueBright
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (mode == HabitAdMode.ONE_HABIT_SKIPPABLE) {
                        "Unlocking 1 New Habit"
                    } else {
                        "Unlocking 3 Ad-Free Habits"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = InverseText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (mode == HabitAdMode.ONE_HABIT_SKIPPABLE) {
                        "You can skip this ad after 5 seconds to save your habit."
                    } else {
                        "Watch the full 30-second ad to add this habit plus your next 2 habits without any ads."
                    },
                    fontSize = 13.sp,
                    color = InverseText.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(20.dp))
                LinearProgressIndicator(
                    progress = { (mode.durationSeconds - secondsLeft).toFloat() / mode.durationSeconds.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = ElectricBlueBright,
                    trackColor = NavyTrack
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (canSkipOrClose) "Unlocked! Tap the button above to continue." else "${secondsLeft}s remaining",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = InverseText.copy(alpha = 0.84f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionPaywallDialog(
    subscriptionManager: SubscriptionManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isSubscribed by subscriptionManager.isSubscribed.collectAsState()
    val products by subscriptionManager.products.collectAsState()
    val statusMessage by subscriptionManager.statusMessage.collectAsState()

    val monthlyPrice = products.firstOrNull { it.productId == AppConfig.PRO_MONTHLY_PRODUCT_ID }
        ?.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        ?: "$2.99 / month"
    val yearlyPrice = products.firstOrNull { it.productId == AppConfig.PRO_YEARLY_PRODUCT_ID }
        ?.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        ?: "$19.99 / year"

    val proPerks = remember {
        listOf(
            "Yearly Chart",
            "Habit Reports",
            "HRV Chart",
            "Mood Chart",
            "Stress Calendar Summary",
            "Habit Tags",
            "Cloud Sync",
            "SafeLock",
            "More Habit Charts",
            "Wallpapers",
            "Skip Habits",
            "All Future Features",
            "Zero Ads & Unlimited Habits"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageGround,
        shape = RoundedCornerShape(14.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(NavySurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.size(10.dp))
                Text("HabitTracker Pro", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isSubscribed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("You have an active Pro subscription. All features & ad-free mode are unlocked!", fontSize = 14.sp, color = PrimaryText)
                    }
                } else {
                    Text(
                        "Unlock every analytics suite, health chart, customization & cloud backup with zero ads:",
                        fontSize = 13.sp,
                        color = SecondaryText
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    proPerks.forEach { perk ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CardSurface)
                                .border(1.dp, Hairline, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("✓ $perk", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                        }
                    }
                }

                if (isSubscribed) {
                    TextButton(
                        onClick = { subscriptionManager.restorePurchases() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Refresh Account Status", color = CobaltBlue, fontSize = 13.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            if (activity != null) {
                                subscriptionManager.launchSubscription(activity, AppConfig.PRO_YEARLY_PRODUCT_ID)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Yearly Pro · $yearlyPrice (Best Value)", color = CobaltLabel, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (activity != null) {
                                subscriptionManager.launchSubscription(activity, AppConfig.PRO_MONTHLY_PRODUCT_ID)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Monthly Pro · $monthlyPrice", color = PrimaryText, fontWeight = FontWeight.Medium)
                    }

                    TextButton(
                        onClick = { subscriptionManager.restorePurchases() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restore Purchases", color = CobaltBlue, fontSize = 13.sp)
                    }
                }

                statusMessage?.let { msg ->
                    Text(msg, fontSize = 12.sp, color = MutedText)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MutedText)
            }
        }
    )
}

@Composable
fun AdminProGrantsDialog(
    syncService: SupabaseSyncService,
    subscriptionManager: SubscriptionManager?,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val grants by syncService.proGrantsFlow.collectAsState()
    var emailInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        syncService.loadProGrants().onFailure { err ->
            feedback = err.message
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageGround,
        shape = RoundedCornerShape(14.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = CobaltBlue)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Grant Premium", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Account email") },
                    placeholder = { Text("name@example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("Friend / VIP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val target = emailInput.trim()
                        if (target.isBlank()) return@Button
                        isBusy = true
                        feedback = null
                        scope.launch {
                            val res = syncService.grantPro(target, noteInput)
                            res.onSuccess {
                                subscriptionManager?.connectAndRefresh()
                                emailInput = ""
                                noteInput = ""
                                feedback = "Granted Premium to ${target.lowercase()}."
                            }.onFailure { err ->
                                feedback = err.message ?: "Failed to grant Premium."
                            }
                            isBusy = false
                        }
                    },
                    enabled = !isBusy && emailInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isBusy) "Updating..." else "Grant Lifetime Premium", color = CobaltLabel, fontWeight = FontWeight.SemiBold)
                }

                if (syncService.currentUserEmail.isNotBlank()) {
                    TextButton(
                        onClick = {
                            val mine = syncService.currentUserEmail
                            isBusy = true
                            feedback = null
                            scope.launch {
                                syncService.grantPro(mine, "Owner").onSuccess {
                                    subscriptionManager?.connectAndRefresh()
                                    feedback = "Granted Premium to $mine."
                                }.onFailure { err ->
                                    feedback = err.message
                                }
                                isBusy = false
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant to My Email (${syncService.currentUserEmail})", color = CobaltBlue, fontSize = 12.sp)
                    }
                }

                feedback?.let { msg ->
                    Text(msg, fontSize = 12.sp, color = CobaltBlue)
                }

                Text(
                    text = "Granted Accounts (${grants.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryText
                )

                if (grants.isEmpty()) {
                    Text("No granted accounts yet.", fontSize = 12.sp, color = MutedText)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(grants, key = { it.email }) { grant ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardSurface)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(grant.email, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                                    Text(
                                        text = if (grant.grantAdmin) "Admin · Lifetime Pro" else (grant.note ?: "Complimentary Pro"),
                                        fontSize = 11.sp,
                                        color = MutedText
                                    )
                                }
                                if (!grant.grantAdmin) {
                                    IconButton(
                                        onClick = {
                                            isBusy = true
                                            feedback = null
                                            scope.launch {
                                                syncService.revokePro(grant.email).onSuccess {
                                                    subscriptionManager?.connectAndRefresh()
                                                    feedback = "Revoked Premium from ${grant.email}."
                                                }.onFailure { err ->
                                                    feedback = err.message
                                                }
                                                isBusy = false
                                            }
                                        },
                                        enabled = !isBusy
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Revoke", tint = MutedText, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = CobaltBlue)
            }
        }
    )
}
