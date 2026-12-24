package com.habittracker.app.notifications

import com.habittracker.app.data.HabitType
import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.habittracker.app.MainActivity
import com.habittracker.app.R
import com.habittracker.app.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.absoluteValue

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.createNotificationChannel(appContext)
                val dao = AppDatabase.getInstance(appContext).habitDao()
                val today = LocalDate.now()
                val todayString = today.toString()

                when (intent.action) {
                    ReminderScheduler.ACTION_HABIT_REMINDER -> {
                        val habitId = intent.getStringExtra(ReminderScheduler.EXTRA_HABIT_ID) ?: return@launch
                        val slotHour = intent.getIntExtra(ReminderScheduler.EXTRA_REMINDER_HOUR, -1)
                        val slotMinute = intent.getIntExtra(ReminderScheduler.EXTRA_REMINDER_MINUTE, -1)
                        val habit = dao.getHabitById(habitId) ?: return@launch
                        val slots = habit.getReminderSlots()
                        if (habit.isArchived || slots.isEmpty()) {
                            return@launch
                        }
                        if (slotHour >= 0 && slotMinute >= 0 &&
                            slots.none { it.hour == slotHour && it.minute == slotMinute }
                        ) {
                            ReminderScheduler.scheduleHabitReminder(appContext, habit)
                            return@launch
                        }

                        if (habit.isScheduledOnDate(today)) {
                            val log = dao.getLog(habit.id, todayString)
                            // Nothing left to remind about once it's done, skipped or slipped
                            if (log == null || !(log.isCompleted || log.isSkipped || log.isSlip)) {
                                val notifKey = "${habit.id}_${slotHour}_${slotMinute}"
                                val channelId = ReminderScheduler.resolveChannelId(appContext, habit.reminderRingtoneUri)
                                postNotification(
                                    context = appContext,
                                    notificationId = (notifKey.hashCode().absoluteValue % 800_000) + 100,
                                    channelId = channelId,
                                    title = "HabitTracker",
                                    body = "Time for: ${habit.title}"
                                )
                            }
                        }

                        ReminderScheduler.scheduleHabitReminder(appContext, habit)
                    }

                    ReminderScheduler.ACTION_DAILY_REMINDER -> {
                        val prefs = appContext.getSharedPreferences("habit_tracker_prefs", Context.MODE_PRIVATE)
                        if (!prefs.getBoolean("daily_reminder_enabled", false)) return@launch

                        // Quit habits have nothing to check off, and skipped ones are settled for today
                        val scheduledToday = dao.getAllHabits().filter {
                            !it.isArchived && it.habitType == HabitType.BUILD && it.isScheduledOnDate(today)
                        }
                        val incompleteCount = scheduledToday.count { habit ->
                            val log = dao.getLog(habit.id, todayString)
                            log == null || !(log.isCompleted || log.isSkipped)
                        }

                        if (scheduledToday.isEmpty() || incompleteCount > 0) {
                            val body = when {
                                scheduledToday.isEmpty() -> "Don't forget to check your habits today!"
                                incompleteCount == 1 -> "1 habit left to complete today."
                                else -> "$incompleteCount habits left to complete today."
                            }
                            postNotification(
                                context = appContext,
                                notificationId = 99_001,
                                channelId = ReminderScheduler.CHANNEL_ID,
                                title = "HabitTracker",
                                body = body
                            )
                        }

                        val hour = prefs.getInt("daily_reminder_hour", 9)
                        val minute = prefs.getInt("daily_reminder_minute", 0)
                        ReminderScheduler.scheduleDailyReminder(appContext, hour, minute)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        channelId: String = ReminderScheduler.CHANNEL_ID,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
