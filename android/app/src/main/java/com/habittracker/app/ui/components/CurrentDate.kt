package com.habittracker.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.habittracker.app.data.HabitDao
import com.habittracker.app.domain.HabitHistory
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn

/** Today's date, kept right when the app stays open past midnight or comes back the next day. */
@Composable
fun rememberCurrentDate(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    val owner = LocalContext.current as? LifecycleOwner

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) today = LocalDate.now()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            // Checked every minute, so a changed clock or time zone is picked up as well
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            today = LocalDate.now()
        }
    }
    return today
}

/** Null until the habits are read. Prepared in the background, because years of check-ins take a while to go through. */
@Composable
fun rememberHabitHistory(habitDao: HabitDao): HabitHistory? {
    val today = rememberCurrentDate()
    val flow = remember(habitDao, today) {
        combine(habitDao.getActiveHabits(), habitDao.getAllLogs()) { habits, logs -> HabitHistory(habits, logs, today) }
            .conflate()
            .flowOn(Dispatchers.Default)
    }
    // Keeps the previous day's history on screen while a new one loads
    var history by remember { mutableStateOf<HabitHistory?>(null) }
    LaunchedEffect(flow) { flow.collect { history = it } }
    return history
}
