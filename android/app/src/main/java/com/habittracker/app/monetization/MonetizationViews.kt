package com.habittracker.app.monetization

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.habittracker.app.config.AppConfig
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.color
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.FieldSurface
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppDialog
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.CardShape
import com.habittracker.app.ui.components.FullScreenDialog
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.IconTile
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.ProgressRing
import com.habittracker.app.ui.components.QuietButton
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.ScreenPadding
import com.habittracker.app.ui.components.SecondaryButton
import com.habittracker.app.ui.components.SectionTitle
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
            .background(FieldSurface),
        contentAlignment = Alignment.Center
    ) {
        if (!adFilled) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(role = Role.Button, onClick = onUpgradeClick)
                    .padding(horizontal = ScreenPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Remove all ads", style = AppType.Label, color = SecondaryText, maxLines = 1, modifier = Modifier.weight(1f))
                Text("See Pro", style = AppType.LabelStrong, color = CobaltBlue)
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

    AppDialog(
        title = "Save this habit",
        message = "The free version is paid for by ads. Watch one to add this habit, or go Pro and never see them.",
        onDismiss = onDismiss,
        buttons = {
            PrimaryButton("Watch a short ad", icon = Icons.Rounded.PlayArrow, onClick = {
                val shown = adManager.showInterstitialIfLoaded(activity) {
                    onUnlockSingleHabit()
                }
                if (!shown) {
                    activeAdMode = HabitAdMode.ONE_HABIT_SKIPPABLE
                }
            })
            SecondaryButton("Watch 30 seconds, add 3 habits", onClick = {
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
            })
            QuietButton("See Pro", onClick = onOpenSubscription)
            QuietButton("Don't save", onClick = onDismiss, color = SecondaryText)
        }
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

    FullScreenDialog(onBack = { if (canSkipOrClose) onCancel() }) {
        Column(
            modifier = Modifier.fillMaxSize().background(PageGround).safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            ProgressRing(
                progress = (mode.durationSeconds - secondsLeft).toFloat() / mode.durationSeconds,
                color = CobaltBlue,
                size = 144.dp,
                strokeWidth = 10.dp
            ) {
                if (canSkipOrClose) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(52.dp))
                } else {
                    Text("$secondsLeft", style = AppType.Figure, color = PrimaryText)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (canSkipOrClose) "Thanks for waiting" else "No ad available right now",
                style = AppType.Heading,
                color = PrimaryText
            )
            Text(
                text = when {
                    !canSkipOrClose -> "Your habit is ready in a moment."
                    mode == HabitAdMode.ONE_HABIT_SKIPPABLE -> "You can save your habit now."
                    else -> "You can save this habit and two more without ads."
                },
                style = AppType.Label,
                color = SecondaryText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Save habit", onClick = onCompleted, enabled = canSkipOrClose)
        }
    }
}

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

    val perks = remember {
        listOf(
            Triple(Icons.Rounded.Block, "No ads", "Add as many habits as you like"),
            Triple(Icons.Rounded.CalendarMonth, "Yearly report", "Your whole year on one page"),
            Triple(Icons.AutoMirrored.Rounded.TrendingUp, "Trends", "Eight weeks of every habit"),
            Triple(Icons.Rounded.SkipNext, "Skip days", "Rest without losing your streak"),
            Triple(Icons.AutoMirrored.Rounded.Label, "Tags", "Sort and find habits your way"),
            Triple(Icons.Rounded.MonitorHeart, "Mood and stress charts", "With heart rate variability"),
            Triple(Icons.Rounded.Lock, "PIN lock", "Keep your habits private"),
            Triple(Icons.Rounded.Palette, "Backgrounds", "Four more colours")
        )
    }
    var yearly by remember { mutableStateOf(true) }

    FullScreenPage(
        title = "HabitTracker Pro",
        onBack = onDismiss,
        closes = true,
        footer = {
            statusMessage?.let { Text(it, style = AppType.Label, color = SecondaryText) }
            if (isSubscribed) {
                SecondaryButton("Check my subscription", onClick = { subscriptionManager.restorePurchases() })
            } else {
                PrimaryButton(if (yearly) "Get Pro for a year" else "Get Pro monthly", onClick = {
                    if (activity != null) {
                        subscriptionManager.launchSubscription(
                            activity,
                            if (yearly) AppConfig.PRO_YEARLY_PRODUCT_ID else AppConfig.PRO_MONTHLY_PRODUCT_ID
                        )
                    }
                })
                QuietButton("Restore a purchase", onClick = { subscriptionManager.restorePurchases() })
            }
        }
    ) {
        Text(
            text = if (isSubscribed) "Pro is active. Everything below is yours." else "Everything in the app, without ads.",
            style = AppType.Body,
            color = SecondaryText
        )
        if (!isSubscribed) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlanOption("Yearly", yearlyPrice, "Best value", yearly, Modifier.weight(1f).fillMaxHeight()) { yearly = true }
                PlanOption("Monthly", monthlyPrice, "Cancel anytime", !yearly, Modifier.weight(1f).fillMaxHeight()) { yearly = false }
            }
        }
        AppCard(spacing = 14.dp) {
            perks.forEachIndexed { index, (icon, title, hint) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconTile(icon, HabitColor.entries[index % HabitColor.entries.size].color, 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = AppType.BodyStrong, color = PrimaryText)
                        Text(hint, style = AppType.Label, color = SecondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanOption(name: String, price: String, hint: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(CardSurface)
            .border(2.dp, if (selected) CobaltBlue else Color.Transparent, CardShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(name, style = AppType.LabelStrong, color = if (selected) CobaltBlue else SecondaryText)
        Text(price, style = AppType.Section, color = PrimaryText)
        Text(hint, style = AppType.Label, color = MutedText)
    }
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

    /** Runs one change to the list and reports how it went. */
    fun run(done: String, action: suspend () -> Result<Unit>) {
        isBusy = true
        feedback = null
        scope.launch {
            action().onSuccess {
                subscriptionManager?.connectAndRefresh()
                feedback = done
            }.onFailure { err ->
                feedback = err.message ?: "That didn't work. Check your connection and try again."
            }
            isBusy = false
        }
    }

    FullScreenPage(title = "Give someone Pro", onBack = onDismiss) {
        AppCard(spacing = 14.dp) {
            AppTextField(
                value = emailInput,
                onValueChange = { emailInput = it },
                label = "Account email",
                placeholder = "name@example.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrect = false)
            )
            AppTextField(value = noteInput, onValueChange = { noteInput = it }, label = "Note (optional)", placeholder = "Friend")
            PrimaryButton(
                label = if (isBusy) "Saving…" else "Give lifetime Pro",
                enabled = !isBusy && emailInput.isNotBlank(),
                onClick = {
                    val target = emailInput.trim()
                    val note = noteInput
                    run("${target.lowercase()} now has Pro.") {
                        syncService.grantPro(target, note).onSuccess {
                            emailInput = ""
                            noteInput = ""
                        }
                    }
                }
            )
            if (syncService.currentUserEmail.isNotBlank()) {
                val mine = syncService.currentUserEmail
                QuietButton("Give it to my own account", enabled = !isBusy, onClick = {
                    run("$mine now has Pro.") { syncService.grantPro(mine, "Owner") }
                })
            }
            feedback?.let { Text(it, style = AppType.Label, color = SecondaryText) }
        }

        SectionTitle("People with Pro") { Text("${grants.size}", style = AppType.Label, color = MutedText) }
        if (grants.isEmpty()) {
            Text("Nobody yet.", style = AppType.Label, color = SecondaryText)
        } else {
            AppCard(padding = 0.dp) {
                grants.forEachIndexed { index, grant ->
                    if (index > 0) RowDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(grant.email, style = AppType.BodyStrong, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (grant.grantAdmin) "Admin" else grant.note?.takeIf { it.isNotBlank() } ?: "Lifetime Pro",
                                style = AppType.Label,
                                color = MutedText
                            )
                        }
                        if (!grant.grantAdmin) {
                            AppIconButton(
                                Icons.Rounded.Delete,
                                "Take Pro away from ${grant.email}",
                                enabled = !isBusy,
                                tint = MutedText,
                                onClick = { run("${grant.email} no longer has Pro.") { syncService.revokePro(grant.email) } }
                            )
                        }
                    }
                }
            }
        }
    }
}
