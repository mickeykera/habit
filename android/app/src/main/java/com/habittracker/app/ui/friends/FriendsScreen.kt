package com.habittracker.app.ui.friends

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.data.HabitDao
import com.habittracker.app.service.FriendStats
import com.habittracker.app.service.SupabaseSyncService
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.InverseSurface
import com.habittracker.app.theme.InverseText
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import com.habittracker.app.theme.SecondaryText
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

@Composable
fun FriendsScreen(
    syncService: SupabaseSyncService,
    habitDao: HabitDao? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var timeframe by remember { mutableStateOf("This Week") }
    var showAddDialog by remember { mutableStateOf(false) }
    var friendCodeInput by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf<List<FriendStats>>(emptyList()) }
    var isAdding by remember { mutableStateOf(false) }

    val habits by (habitDao?.getActiveHabits()?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val allLogs by (habitDao?.getAllLogs()?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })

    val myRate = remember(habits, allLogs, timeframe) {
        val today = LocalDate.now()
        val startDate = when (timeframe) {
            "Today" -> today
            "This Month" -> today.withDayOfMonth(1)
            else -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        val completedKeys = allLogs.filter { it.isCompleted }.map { it.habitId to it.dateString }.toSet()
        var scheduledCount = 0
        var completedCount = 0
        var d = startDate
        while (!d.isAfter(today)) {
            val weekday = d.dayOfWeek.value % 7
            val scheduled = habits.filter { it.isScheduledOn(weekday) }
            scheduledCount += scheduled.size
            val dateStr = d.toString()
            completedCount += scheduled.count { (it.id to dateStr) in completedKeys }
            d = d.plusDays(1)
        }
        if (scheduledCount > 0) completedCount.toDouble() / scheduledCount else 0.0
    }
    val myRank = remember(friends, myRate) {
        friends.count { it.completionRate > myRate } + 1
    }

    LaunchedEffect(timeframe, syncService.isAuthenticated, syncService.isConfigured) {
        if (syncService.isConfigured) {
            syncService.fetchFriends(timeframe).onSuccess { friends = it }
        } else {
            friends = emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageGround)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(36.dp))

            Text(
                text = "Friends",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryText
            )

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CardSurface)
                    .border(1.dp, Hairline, CircleShape)
                    .clickable { showAddDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Friend", tint = CobaltBlue, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // User Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CardSurface)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(CobaltBlue),
                contentAlignment = Alignment.Center
            ) {
                val initials = syncService.displayName
                    .trim()
                    .split(Regex("\\s+"))
                    .filter { it.isNotEmpty() }
                    .let { parts ->
                        if (parts.size >= 2) "${parts[0].first()}${parts[1].first()}".uppercase()
                        else syncService.displayName.take(2).uppercase().ifBlank { "ME" }
                    }
                Text(initials, color = CobaltLabel, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }

            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(syncService.displayName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Code: ${syncService.friendCode}",
                        fontSize = 12.sp,
                        color = MutedText,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy",
                        tint = CobaltBlue,
                        modifier = Modifier
                            .size(12.dp)
                            .clickable {
                                clipboardManager.setText(AnnotatedString(syncService.friendCode))
                                Toast.makeText(context, "Copied friend code", Toast.LENGTH_SHORT).show()
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${(myRate * 100).roundToInt()}%",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = CobaltBlue
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(CobaltBlue)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Rank #$myRank", fontSize = 11.sp, color = SecondaryText)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Timeframe Selector Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(CardSurface)
                .border(1.dp, Hairline, CircleShape)
                .padding(3.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            listOf("Today", "This Week", "This Month").forEach { tf ->
                val isSel = timeframe == tf
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .then(
                            if (isSel) Modifier.background(CobaltBlue) else Modifier
                        )
                        .clickable { timeframe = tf }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tf,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSel) CobaltLabel else PrimaryText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (friends.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSurface)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(CobaltBlue.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            tint = CobaltBlue,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "It's always nice to have someone by your side. Tap + to invite a friend.",
                        fontSize = 14.sp,
                        color = SecondaryText,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CobaltBlue)
                            .clickable { showAddDialog = true }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = CobaltLabel, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Add Friend", color = CobaltLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSurface)
            ) {
                itemsIndexed(friends, key = { _, f -> f.id }) { index, friend ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (index == 0) CobaltBlue.copy(alpha = 0.15f) else Color.Transparent)
                                .border(1.dp, Hairline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (index == 0) CobaltBlue else PrimaryText
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(InverseSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(friend.avatarInitials, color = InverseText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(friend.displayName, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PrimaryText)
                            Text("${friend.totalCompletions} done · ${friend.currentStreak}d streak", fontSize = 11.sp, color = MutedText)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${(friend.completionRate * 100).roundToInt()}%",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CobaltBlue
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Friend", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text("Enter your friend's 6-character code:", fontSize = 13.sp, color = SecondaryText)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = friendCodeInput,
                        onValueChange = { if (it.length <= 6) friendCodeInput = it.uppercase() },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isAdding = true
                        scope.launch {
                            val result = syncService.addFriend(friendCodeInput)
                            isAdding = false
                            result.onSuccess {
                                friendCodeInput = ""
                                showAddDialog = false
                                syncService.fetchFriends(timeframe).onSuccess { friends = it }
                                Toast.makeText(context, "Friend added", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Could not add friend", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                    shape = CircleShape,
                    enabled = !isAdding && friendCodeInput.trim().length == 6
                ) {
                    Text(if (isAdding) "Adding..." else "Add", color = CobaltLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = MutedText)
                }
            }
        )
    }
}
