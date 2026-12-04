package com.habittracker.app.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habittracker.app.theme.CardSurface
import com.habittracker.app.theme.CobaltBlue
import com.habittracker.app.theme.CobaltLabel
import com.habittracker.app.theme.Hairline
import com.habittracker.app.theme.MutedText
import com.habittracker.app.theme.PageGround
import com.habittracker.app.theme.PrimaryText
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * iPhone-style rotating scroll-wheel time picker (hour, minute, and AM/PM for 12-hour locales).
 */
@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    onTimeChanged: (hour24: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val currentHour by rememberUpdatedState(hour.coerceIn(0, 23))
    val currentMinute by rememberUpdatedState(minute.coerceIn(0, 59))
    val currentOnTimeChanged by rememberUpdatedState(onTimeChanged)

    val itemHeight = 38.dp
    val totalHeight = itemHeight * 3

    // Consume residual vertical drag/fling so parent scrollable dialogs don't steal wheel gestures
    val wheelScrollBlocker = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                Velocity(0f, available.y)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurface)
            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
            .nestedScroll(wheelScrollBlocker),
        contentAlignment = Alignment.Center
    ) {
        // Center selection lens band matching iPhone rotating dial highlight
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(itemHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(CobaltBlue.copy(alpha = 0.10f))
                .border(1.dp, CobaltBlue.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (is24Hour) {
                val hours24 = remember { (0..23).map { String.format(Locale.getDefault(), "%02d", it) } }
                val minutes = remember { (0..59).map { String.format(Locale.getDefault(), "%02d", it) } }

                WheelColumn(
                    items = hours24,
                    selectedIndex = currentHour,
                    itemHeight = itemHeight,
                    onIndexSelected = { newH ->
                        if (newH != currentHour) currentOnTimeChanged(newH, currentMinute)
                    },
                    modifier = Modifier.width(68.dp)
                )

                Text(
                    text = ":",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = CobaltBlue,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                WheelColumn(
                    items = minutes,
                    selectedIndex = currentMinute,
                    itemHeight = itemHeight,
                    onIndexSelected = { newM ->
                        if (newM != currentMinute) currentOnTimeChanged(currentHour, newM)
                    },
                    modifier = Modifier.width(68.dp)
                )
            } else {
                val hours12 = remember { (1..12).map { it.toString() } }
                val minutes = remember { (0..59).map { String.format(Locale.getDefault(), "%02d", it) } }
                val amPmLabels = remember { listOf("AM", "PM") }

                val hour12Index = ((currentHour % 12).let { if (it == 0) 12 else it }) - 1
                val amPmIndex = if (currentHour < 12) 0 else 1

                WheelColumn(
                    items = hours12,
                    selectedIndex = hour12Index,
                    itemHeight = itemHeight,
                    onIndexSelected = { idx12 ->
                        val h12 = idx12 + 1
                        val isPm = currentHour >= 12
                        val newHour24 = when {
                            h12 == 12 && !isPm -> 0
                            h12 == 12 && isPm -> 12
                            isPm -> h12 + 12
                            else -> h12
                        }
                        if (newHour24 != currentHour) currentOnTimeChanged(newHour24, currentMinute)
                    },
                    modifier = Modifier.width(60.dp)
                )

                Text(
                    text = ":",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = CobaltBlue,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                WheelColumn(
                    items = minutes,
                    selectedIndex = currentMinute,
                    itemHeight = itemHeight,
                    onIndexSelected = { newM ->
                        if (newM != currentMinute) currentOnTimeChanged(currentHour, newM)
                    },
                    modifier = Modifier.width(60.dp)
                )

                WheelColumn(
                    items = amPmLabels,
                    selectedIndex = amPmIndex,
                    itemHeight = itemHeight,
                    onIndexSelected = { newAmPm ->
                        val isPmNow = currentHour >= 12
                        val wantPm = newAmPm == 1
                        if (isPmNow != wantPm) {
                            val newHour24 = if (wantPm) (currentHour % 12) + 12 else currentHour % 12
                            currentOnTimeChanged(newHour24, currentMinute)
                        }
                    },
                    modifier = Modifier.width(56.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelColumn(
    items: List<String>,
    selectedIndex: Int,
    itemHeight: Dp,
    onIndexSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val currentOnSelect by rememberUpdatedState(onIndexSelected)

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                safeIndex
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }?.index ?: safeIndex
            }
        }
    }

    LaunchedEffect(safeIndex) {
        if (!listState.isScrollInProgress &&
            (listState.firstVisibleItemIndex != safeIndex || listState.firstVisibleItemScrollOffset != 0)
        ) {
            listState.scrollToItem(safeIndex)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .drop(1)
            .filter { !it }
            .collect {
                val target = centerIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                currentOnSelect(target)
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = itemHeight),
        modifier = modifier.height(itemHeight * 3)
    ) {
        items(items.size) { index ->
            val isCentered = index == centerIndex
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable {
                        scope.launch {
                            listState.animateScrollToItem(index)
                            currentOnSelect(index)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = items[index],
                    fontSize = if (isCentered) 18.sp else 14.sp,
                    fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Normal,
                    fontFamily = FontFamily.Monospace,
                    color = if (isCentered) CobaltBlue else MutedText.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun WheelTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    title: String = "Select Reminder Time",
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    var hour by remember(initialHour) { mutableIntStateOf(initialHour) }
    var minute by remember(initialMinute) { mutableIntStateOf(initialMinute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageGround,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = PrimaryText)
        },
        text = {
            WheelTimePicker(
                hour = hour,
                minute = minute,
                onTimeChanged = { h, m ->
                    hour = h
                    minute = m
                }
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(hour, minute) },
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                shape = CircleShape
            ) {
                Text("Set Time", color = CobaltLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedText)
            }
        }
    )
}
