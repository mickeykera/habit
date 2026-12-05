package com.habittracker.app.service

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class DailyQuote(
    val text: String,
    val author: String,
    val isLiveFromInternet: Boolean
)

object DailyQuotesService {
    private const val PREFS_NAME = "habit_tracker_prefs"

    private val fallbackQuotes = listOf(
        DailyQuote("We are what we repeatedly do. Excellence, then, is not an act, but a habit.", "Will Durant", false),
        DailyQuote("Small daily improvements over time lead to stunning results.", "Robin Sharma", false),
        DailyQuote("You do not rise to the level of your goals. You fall to the level of your systems.", "James Clear", false),
        DailyQuote("Motivation is what gets you started. Habit is what keeps you going.", "Jim Ryun", false),
        DailyQuote("Success is the sum of small efforts, repeated day in and day out.", "Robert Collier", false)
    )

    suspend fun getDailyQuote(context: Context, forceRefresh: Boolean = false): DailyQuote =
        withContext(Dispatchers.IO) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todayKey = LocalDate.now().toString()
            if (!forceRefresh) {
                val cachedDate = prefs.getString("daily_quote_date", "")
                val cachedText = prefs.getString("daily_quote_text", "")
                val cachedAuthor = prefs.getString("daily_quote_author", "")
                if (cachedDate == todayKey && !cachedText.isNullOrBlank() && !cachedAuthor.isNullOrBlank()) {
                    return@withContext DailyQuote(cachedText, cachedAuthor, true)
                }
            }

            val fetched = fetchFromZenQuotes(forceRefresh)
                ?: fetchFromDummyJson()
                ?: fallbackForToday()

            prefs.edit()
                .putString("daily_quote_date", todayKey)
                .putString("daily_quote_text", fetched.text)
                .putString("daily_quote_author", fetched.author)
                .apply()

            fetched
        }

    private fun fetchFromZenQuotes(random: Boolean): DailyQuote? {
        return try {
            val endpoint = if (random) "https://zenquotes.io/api/random" else "https://zenquotes.io/api/today"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            val obj = arr.optJSONObject(0) ?: return null
            val q = obj.optString("q", "").trim()
            val a = obj.optString("a", "").trim()
            if (q.isNotEmpty() && a.isNotEmpty()) DailyQuote(q, a, true) else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchFromDummyJson(): DailyQuote? {
        return try {
            val conn = (URL("https://dummyjson.com/quotes/random").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(body)
            val q = obj.optString("quote", "").trim()
            val a = obj.optString("author", "").trim()
            if (q.isNotEmpty() && a.isNotEmpty()) DailyQuote(q, a, true) else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun fallbackForToday(): DailyQuote {
        val index = (LocalDate.now().dayOfYear) % fallbackQuotes.size
        return fallbackQuotes[index]
    }
}
