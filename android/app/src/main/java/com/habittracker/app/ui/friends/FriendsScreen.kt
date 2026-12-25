package com.habittracker.app.ui.friends

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.habittracker.app.domain.CompletionTally
import com.habittracker.app.domain.HabitColor
import com.habittracker.app.domain.HabitHistory
import com.habittracker.app.domain.color
import com.habittracker.app.service.FriendStats
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.AppType
import com.habittracker.app.theme.BlueTint
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import com.habittracker.app.ui.components.AppCard
import com.habittracker.app.ui.components.AppIconButton
import com.habittracker.app.ui.components.AppTextField
import com.habittracker.app.ui.components.Avatar
import com.habittracker.app.ui.components.EmptyState
import com.habittracker.app.ui.components.FullScreenPage
import com.habittracker.app.ui.components.PrimaryButton
import com.habittracker.app.ui.components.RowDivider
import com.habittracker.app.ui.components.ScreenHeader
import com.habittracker.app.ui.components.ScreenPadding
import com.habittracker.app.ui.components.SecondaryButton
import com.habittracker.app.ui.components.SectionTitle
import com.habittracker.app.ui.components.SegmentedControl
import com.habittracker.app.ui.components.dayCount
import com.habittracker.app.ui.components.percent
import com.habittracker.app.ui.today.FormPanel
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** The values the friends service expects, with the short names shown on screen. */
private val timeframes = listOf("Today" to "Today", "This Week" to "Week", "This Month" to "Month")

private data class Standing(val id: String, val name: String, val initials: String, val rate: Double, val detail: String, val isMe: Boolean)

@Composable
fun FriendsScreen(
    syncService: SupabaseSyncService,
    history: HabitHistory
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val today = history.today
    val isAuthenticated by syncService.isAuthenticatedFlow.collectAsState()
    var timeframe by remember { mutableStateOf("This Week") }
    var showAddPage by remember { mutableStateOf(false) }
    var friends by remember { mutableStateOf<List<FriendStats>>(emptyList()) }
    var loadFailed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    val myRate = remember(history, timeframe) {
        val startDate = when (timeframe) {
            "Today" -> today
            "This Month" -> today.withDayOfMonth(1)
            else -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        val dates = generateSequence(startDate) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()
        CompletionTally.of(history.days, dates).rate
    }

    LaunchedEffect(timeframe, isAuthenticated, attempt) {
        if (syncService.isConfigured && isAuthenticated) {
            syncService.fetchFriends(timeframe)
                .onSuccess { friends = it; loadFailed = false }
                .onFailure { loadFailed = true }
        } else {
            friends = emptyList()
            loadFailed = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(PageGround)) {
        ScreenHeader("Friends") {
            AppIconButton(Icons.Rounded.PersonAdd, "Add a friend", onClick = { showAddPage = true }, tint = CobaltBlue)
        }
        SegmentedControl(
            options = timeframes,
            selected = timeframes.first { it.first == timeframe },
            label = { it.second },
            onSelect = { timeframe = it.first },
            modifier = Modifier.padding(horizontal = ScreenPadding)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = ScreenPadding, end = ScreenPadding, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val standings = remember(friends, myRate, syncService.displayName) {
                val me = Standing("me", "You", initialsOf(syncService.displayName), myRate, syncService.displayName, true)
                (friends.map {
                    Standing(it.id, it.displayName, it.avatarInitials, it.completionRate, "${it.totalCompletions} done, ${dayCount(it.currentStreak)} streak", false)
                } + me).sortedByDescending { it.rate }
            }
            FormPanel {
                standings.forEachIndexed { index, standing ->
                    if (index > 0) RowDivider(startInset = 100.dp)
                    StandingRow(rank = standings.count { it.rate > standing.rate } + 1, standing = standing)
                }
            }

            when {
                loadFailed -> AppCard(spacing = 12.dp) {
                    Text("Couldn't load your friends. Check your connection and try again.", style = AppType.Label, color = SecondaryText)
                    SecondaryButton("Try again", onClick = { attempt++ })
                }
                friends.isEmpty() -> AppCard(padding = 0.dp) {
                    EmptyState(
                        icon = Icons.Rounded.People,
                        title = "Better together",
                        message = if (isAuthenticated) {
                            "Swap codes with a friend and see who keeps going."
                        } else {
                            "Sign in under Settings, then swap codes with a friend and see who keeps going."
                        },
                        actionLabel = "Add a friend",
                        onAction = { showAddPage = true }
                    )
                }
            }
        }
    }

    if (showAddPage) {
        AddFriendPage(
            myCode = syncService.friendCode,
            isSignedIn = isAuthenticated,
            onCopy = {
                clipboard.setText(AnnotatedString(syncService.friendCode))
                Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Add me on HabitTracker with my friend code ${syncService.friendCode}")
                }
                context.startActivity(Intent.createChooser(send, "Share your code"))
            },
            onAdd = { code, onResult ->
                scope.launch {
                    val result = syncService.addFriend(code)
                    result.onSuccess {
                        showAddPage = false
                        attempt++
                        Toast.makeText(context, "Friend added", Toast.LENGTH_SHORT).show()
                    }
                    onResult(result.exceptionOrNull())
                }
            },
            onDismiss = { showAddPage = false }
        )
    }
}

private fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (parts.size >= 2) "${parts[0].first()}${parts[1].first()}".uppercase() else name.trim().take(2).uppercase().ifBlank { "ME" }
}

@Composable
private fun StandingRow(rank: Int, standing: Standing) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (standing.isMe) BlueTint.copy(alpha = 0.5f) else Color.Transparent)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "$rank",
            style = AppType.Section,
            color = if (rank == 1) HabitColor.AMBER.color else MutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 24.dp)
        )
        Avatar(standing.initials, if (standing.isMe) CobaltBlue else HabitColor.entries[abs(standing.id.hashCode() % HabitColor.entries.size)].color)
        Column(modifier = Modifier.weight(1f)) {
            Text(standing.name, style = AppType.BodyStrong, color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(standing.detail, style = AppType.Label, color = SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(percent(standing.rate), style = AppType.Heading, color = PrimaryText)
    }
}

@Composable
private fun AddFriendPage(
    myCode: String,
    isSignedIn: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onAdd: (code: String, onResult: (Throwable?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isAdding by remember { mutableStateOf(false) }

    FullScreenPage(title = "Add a friend", onBack = onDismiss, closes = true) {
        AppCard(spacing = 12.dp) {
            SectionTitle("Your code")
            Text(myCode, style = AppType.Figure.copy(letterSpacing = 0.12.em), color = CobaltBlue)
            Text("Send it to a friend so they can add you.", style = AppType.Label, color = SecondaryText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Copy", onClick = onCopy, icon = Icons.Rounded.ContentCopy, modifier = Modifier.weight(1f))
                SecondaryButton("Share", onClick = onShare, icon = Icons.Rounded.Share, modifier = Modifier.weight(1f))
            }
        }
        AppCard(spacing = 12.dp) {
            SectionTitle("Your friend's code")
            AppTextField(
                value = code,
                onValueChange = { typed ->
                    code = typed.filter { it.isLetterOrDigit() }.take(6).uppercase()
                    error = null
                },
                label = "Friend code",
                showsLabel = false,
                placeholder = "6 letters or numbers",
                error = error,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrect = false)
            )
            PrimaryButton(
                label = if (isAdding) "Adding…" else "Add friend",
                enabled = isSignedIn && !isAdding && code.length == 6,
                onClick = {
                    isAdding = true
                    onAdd(code) { failure ->
                        isAdding = false
                        error = failure?.let { it.message ?: "Couldn't add this friend. Try again." }
                    }
                }
            )
            if (!isSignedIn) Text("Sign in under Settings to add friends.", style = AppType.Label, color = SecondaryText)
        }
    }
}
