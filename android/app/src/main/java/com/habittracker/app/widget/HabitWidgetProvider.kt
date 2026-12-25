package com.habittracker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.habittracker.app.MainActivity
import com.habittracker.app.R
import com.habittracker.app.data.AppDatabase
import com.habittracker.app.data.HabitType
import com.habittracker.app.domain.CompletionTally
import com.habittracker.app.domain.HabitHistory
import com.habittracker.app.domain.color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) = onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))

    private class Row(val title: String, val icon: Int, val color: Int, val isOpen: Boolean)

    companion object {
        private const val HEADER_DP = 72
        private const val ROW_DP = 28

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
            val dateTitle = today.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))

            val dao = AppDatabase.getInstance(context).habitDao()
            val allActive = dao.getAllHabits().filter { !it.isArchived }
            val activeHabits = allActive.filter { it.isScheduledOnDate(today) }
            // Counted like in the app, which needs the days before today for "times a week" habits
            val history = HabitHistory(allActive, dao.getLogsInRange("0000-01-01", todayStr), today)
            val tally = CompletionTally.of(history.days, listOf(today))

            val rows = activeHabits.map { habit ->
                val log = history.log(habit, todayStr)
                val color = habit.color.color.toArgb()
                val muted = context.getColor(R.color.muted_text)
                when {
                    log?.isSkipped == true -> Row(habit.title, R.drawable.widget_skipped, muted, isOpen = false)
                    habit.habitType == HabitType.QUIT && log?.isSlip == true ->
                        Row(habit.title, R.drawable.widget_slipped, context.getColor(R.color.negative_red), isOpen = false)
                    habit.habitType == HabitType.QUIT || log?.isCompleted == true -> Row(habit.title, R.drawable.widget_done, color, isOpen = false)
                    else -> Row(habit.title, R.drawable.widget_open, color, isOpen = true)
                }
            }.sortedByDescending { it.isOpen } // What is left to do comes first

            val message = when {
                allActive.isEmpty() -> "Tap to add your first habit"
                rows.isEmpty() -> "Nothing planned for today"
                else -> null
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

            // Launchers report the widget's height in landscape as its minimum and in portrait as its maximum
            val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val heightKey = if (isLandscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT

            for (appWidgetId in appWidgetIds) {
                val height = manager.getAppWidgetOptions(appWidgetId).getInt(heightKey, 0)
                val fitting = ((height - HEADER_DP) / ROW_DP).coerceIn(2, 12)
                val views = RemoteViews(context.packageName, R.layout.habit_widget).apply {
                    setTextViewText(R.id.widget_date, dateTitle)
                    setTextViewText(R.id.widget_summary, if (tally.scheduled > 0) "${tally.done} of ${tally.scheduled}" else "")
                    setProgressBar(R.id.widget_progress, maxOf(1, tally.scheduled), tally.done, false)
                    setViewVisibility(R.id.widget_progress, if (message == null) View.VISIBLE else View.GONE)
                    setTextViewText(R.id.widget_message, message.orEmpty())
                    setViewVisibility(R.id.widget_message, if (message == null) View.GONE else View.VISIBLE)
                    removeAllViews(R.id.widget_rows)
                    rows.take(fitting).forEach { row ->
                        addView(R.id.widget_rows, RemoteViews(context.packageName, R.layout.habit_widget_row).apply {
                            setImageViewResource(R.id.widget_row_icon, row.icon)
                            setInt(R.id.widget_row_icon, "setColorFilter", row.color)
                            setTextViewText(R.id.widget_row_title, row.title)
                        })
                    }
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
