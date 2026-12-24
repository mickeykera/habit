package com.habittracker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.habittracker.app.MainActivity
import com.habittracker.app.R
import com.habittracker.app.data.AppDatabase
import com.habittracker.app.data.HabitType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class HabitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsInternal(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, HabitWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            CoroutineScope(Dispatchers.IO).launch {
                updateWidgetsInternal(appContext, manager, ids)
            }
        }

        private suspend fun updateWidgetsInternal(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val today = LocalDate.now()
            val todayStr = today.toString()
            val dateTitle = today.format(DateTimeFormatter.ofPattern("EEE, MMM dd", Locale.getDefault()))

            val dao = AppDatabase.getInstance(context).habitDao()
            val allActive = dao.getAllHabits().filter { !it.isArchived }
            val activeHabits = allActive.filter { it.isScheduledOnDate(today) }
            val logs = dao.getLogsInRange(todayStr, todayStr).associateBy { it.habitId }

            var completedCount = 0
            val lines = mutableListOf<String>()

            for (habit in activeHabits) {
                val log = logs[habit.id]
                val isSkipped = log?.isSkipped == true
                val isDone = !isSkipped && if (habit.habitType == HabitType.QUIT) {
                    log?.isSlip != true
                } else {
                    log?.isCompleted == true
                }
                if (isDone) completedCount++

                if (lines.size < 4) {
                    val mark = if (habit.habitType == HabitType.QUIT && log?.isSlip == true) {
                        "✕"
                    } else if (isDone) {
                        "✓"
                    } else if (isSkipped) {
                        "»"
                    } else {
                        "○"
                    }
                    lines.add("$mark ${habit.title}")
                }
            }

            // Skipped habits don't count for or against the day
            val countedHabits = activeHabits.count { logs[it.id]?.isSkipped != true }
            val summaryText = "$completedCount/$countedHabits today"
            val listText = when {
                allActive.isEmpty() -> "Tap to add your first habit"
                lines.isEmpty() -> "Nothing scheduled today"
                else -> lines.joinToString("\n")
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                910,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.habit_widget).apply {
                    setTextViewText(R.id.widget_date, dateTitle)
                    setTextViewText(R.id.widget_progress, summaryText)
                    setTextViewText(R.id.widget_habits_list, listText)
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
