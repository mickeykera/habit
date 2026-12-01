package com.habittracker.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.absoluteValue

object ReminderScheduler {
    const val CHANNEL_ID = "habit_reminders"
    private const val CHANNEL_NAME = "Habit & Task Reminders"
    private const val CHANNEL_DESC = "Scheduled reminders to complete your daily habits and tasks"

    const val ACTION_HABIT_REMINDER = "com.habittracker.app.ACTION_HABIT_REMINDER"
    const val ACTION_DAILY_REMINDER = "com.habittracker.app.ACTION_DAILY_REMINDER"

    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_HABIT_TITLE = "extra_habit_title"

    private const val DAILY_REQUEST_CODE = 900_001
    private const val PREFS_NAME = "habit_tracker_prefs"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun scheduleHabitReminder(context: Context, habit: Habit) {
        val appContext = context.applicationContext
        createNotificationChannel(appContext)

        if (habit.isArchived || habit.reminderHour == null || habit.reminderMinute == null) {
            cancelHabitReminder(appContext, habit.id)
            return
        }

        val triggerMillis = nextTriggerMillis(
            hour = habit.reminderHour,
            minute = habit.reminderMinute,
            allowedWeekdays = habit.getScheduleDayList()
        ) ?: return

        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_HABIT_REMINDER
            putExtra(EXTRA_HABIT_ID, habit.id)
            putExtra(EXTRA_HABIT_TITLE, habit.title)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            habitRequestCode(habit.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleAlarm(appContext, triggerMillis, pendingIntent)
    }

    fun cancelHabitReminder(context: Context, habitId: String) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_HABIT_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            habitRequestCode(habitId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        createNotificationChannel(appContext)

        val triggerMillis = nextTriggerMillis(
            hour = hour,
            minute = minute,
            allowedWeekdays = emptyList()
        ) ?: return

        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_DAILY_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            DAILY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleAlarm(appContext, triggerMillis, pendingIntent)
    }

    fun cancelDailyReminder(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_DAILY_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            DAILY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    suspend fun rescheduleAll(context: Context, habitDao: HabitDao) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        createNotificationChannel(appContext)

        val habits = habitDao.getAllHabits()
        for (habit in habits) {
            scheduleHabitReminder(appContext, habit)
        }

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean("daily_reminder_enabled", false)) {
            val hour = prefs.getInt("daily_reminder_hour", 9)
            val minute = prefs.getInt("daily_reminder_minute", 0)
            scheduleDailyReminder(appContext, hour, minute)
        } else {
            cancelDailyReminder(appContext)
        }
    }

    suspend fun cancelAll(context: Context, habitDao: HabitDao) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        for (habit in habitDao.getAllHabits()) {
            cancelHabitReminder(appContext, habit.id)
        }
        cancelDailyReminder(appContext)
    }

    private fun scheduleAlarm(context: Context, triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun nextTriggerMillis(hour: Int, minute: Int, allowedWeekdays: List<Int>): Long? {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        var candidate = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1)
        }

        if (allowedWeekdays.isEmpty()) {
            return candidate.toInstant().toEpochMilli()
        }

        for (offset in 0..7) {
            val check = candidate.plusDays(offset.toLong())
            val zeroBasedWeekday = check.dayOfWeek.value % 7 // 0=Sun..6=Sat
            if (allowedWeekdays.contains(zeroBasedWeekday)) {
                return check.toInstant().toEpochMilli()
            }
        }
        return candidate.toInstant().toEpochMilli()
    }

    private fun habitRequestCode(habitId: String): Int =
        (habitId.hashCode().absoluteValue % 800_000) + 1_000
}
