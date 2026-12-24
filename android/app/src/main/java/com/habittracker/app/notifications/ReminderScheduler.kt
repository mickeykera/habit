package com.habittracker.app.notifications

import android.media.RingtoneManager
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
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
    const val SILENT_CHANNEL_ID = "habit_reminders_silent"
    private const val CHANNEL_NAME = "Habit & Task Reminders"
    private const val CHANNEL_DESC = "Scheduled reminders to complete your daily habits and tasks"

    const val ACTION_HABIT_REMINDER = "com.habittracker.app.ACTION_HABIT_REMINDER"
    const val ACTION_DAILY_REMINDER = "com.habittracker.app.ACTION_DAILY_REMINDER"

    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_HABIT_TITLE = "extra_habit_title"
    const val EXTRA_REMINDER_HOUR = "extra_reminder_hour"
    const val EXTRA_REMINDER_MINUTE = "extra_reminder_minute"

    private const val DAILY_REQUEST_CODE = 900_001
    private const val PREFS_NAME = "habit_tracker_prefs"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
            }
            manager.createNotificationChannel(channel)

            val silentChannel = NotificationChannel(
                SILENT_CHANNEL_ID,
                "$CHANNEL_NAME (Silent)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = CHANNEL_DESC
                setSound(null, null)
            }
            manager.createNotificationChannel(silentChannel)
        }
    }

    fun resolveChannelId(context: Context, ringtoneUri: String): String {
        createNotificationChannel(context)
        if (ringtoneUri == "silent") return SILENT_CHANNEL_ID
        if (ringtoneUri.isBlank()) return CHANNEL_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = "habit_reminders_sound_${ringtoneUri.hashCode().absoluteValue}"
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager != null && manager.getNotificationChannel(channelId) == null) {
                val uri = if (ringtoneUri == "alarm") {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                } else {
                    runCatching { Uri.parse(ringtoneUri) }.getOrNull()
                }
                if (uri != null) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    val customChannel = NotificationChannel(
                        channelId,
                        "$CHANNEL_NAME (Custom Sound)",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_DESC
                        setSound(uri, attrs)
                    }
                    manager.createNotificationChannel(customChannel)
                    return channelId
                }
            } else if (manager?.getNotificationChannel(channelId) != null) {
                return channelId
            }
        }
        return CHANNEL_ID
    }

    fun scheduleHabitReminder(context: Context, habit: Habit) {
        val appContext = context.applicationContext
        createNotificationChannel(appContext)
        cancelHabitReminder(appContext, habit.id)

        val slots = habit.getReminderSlots()
        if (habit.isArchived || slots.isEmpty()) {
            return
        }

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(
            "scheduled_slots_${habit.id}",
            slots.map { it.storageKey }.toSet()
        ).apply()

        val allowedWeekdays = habit.getScheduleDayList()
        for (slot in slots) {
            val triggerMillis = nextTriggerMillis(
                hour = slot.hour,
                minute = slot.minute,
                allowedWeekdays = allowedWeekdays
            ) ?: continue

            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                action = ACTION_HABIT_REMINDER
                putExtra(EXTRA_HABIT_ID, habit.id)
                putExtra(EXTRA_HABIT_TITLE, habit.title)
                putExtra(EXTRA_REMINDER_HOUR, slot.hour)
                putExtra(EXTRA_REMINDER_MINUTE, slot.minute)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                habitSlotRequestCode(habit.id, slot.hour, slot.minute),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            scheduleAlarm(appContext, triggerMillis, pendingIntent)
        }
    }

    fun cancelHabitReminder(context: Context, habitId: String) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_HABIT_REMINDER
        }

        // Cancel legacy single request code if any
        PendingIntent.getBroadcast(
            appContext,
            habitRequestCode(habitId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { pi ->
            alarmManager?.cancel(pi)
            pi.cancel()
        }

        // Cancel all multi-slot alarms previously registered for this habit
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val slotKeys = prefs.getStringSet("scheduled_slots_$habitId", emptySet()).orEmpty()
        for (key in slotKeys) {
            val parts = key.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: continue
            val m = parts.getOrNull(1)?.toIntOrNull() ?: continue
            PendingIntent.getBroadcast(
                appContext,
                habitSlotRequestCode(habitId, h, m),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )?.let { pi ->
                alarmManager?.cancel(pi)
                pi.cancel()
            }
        }
        prefs.edit().remove("scheduled_slots_$habitId").apply()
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

    private fun habitSlotRequestCode(habitId: String, hour: Int, minute: Int): Int =
        ("${habitId}_${hour}_${minute}".hashCode().absoluteValue % 800_000) + 10_000
}
