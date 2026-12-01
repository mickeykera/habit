package com.habittracker.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habittracker.app.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getInstance(appContext).habitDao()
                ReminderScheduler.rescheduleAll(appContext, dao)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
