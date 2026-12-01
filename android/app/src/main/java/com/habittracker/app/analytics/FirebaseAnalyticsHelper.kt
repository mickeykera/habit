package com.habittracker.app.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics

object FirebaseAnalyticsHelper {
    /**
     * Logs a custom Analytics event: logEvent("habit_completed") with parameter "habit_type".
     * No-ops safely if google-services.json is not bundled.
     */
    fun logHabitCompleted(context: Context, habitType: String) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) return
            val bundle = Bundle().apply {
                putString("habit_type", habitType)
            }
            FirebaseAnalytics.getInstance(context).logEvent("habit_completed", bundle)
        } catch (_: Exception) {
        }
    }
}
