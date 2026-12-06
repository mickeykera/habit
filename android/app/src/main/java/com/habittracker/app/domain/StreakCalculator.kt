package com.habittracker.app.domain

import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class HabitMilestone(
    val id: String,
    val title: String,
    val subtitle: String,
    val isUnlocked: Boolean
)

object StreakCalculator {

    fun calculateStreak(
        habit: Habit,
        asOfDate: LocalDate,
        logs: List<HabitLog>
    ): Int {
        val logsByDate = logs.associateBy { it.dateString }
        val today = LocalDate.now()
        val isEvaluatingToday = asOfDate == today
        var allowIncompleteToday = isEvaluatingToday

        val createdDate = Instant.ofEpochMilli(habit.createdAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val earliestLogDate = logs.mapNotNull {
            runCatching { LocalDate.parse(it.dateString) }.getOrNull()
        }.minOrNull()
        val quitStartDate = if (earliestLogDate != null && earliestLogDate.isBefore(createdDate)) {
            earliestLogDate
        } else {
            createdDate
        }

        var streak = 0
        var currentDate = asOfDate

        for (i in 0 until 1000) {
            if (habit.habitType == HabitType.QUIT && currentDate.isBefore(quitStartDate)) {
                return streak
            }

            if (habit.isScheduledOnDate(currentDate)) {
                val dateStr = currentDate.toString()
                val log = logsByDate[dateStr]

                when (habit.habitType) {
                    HabitType.BUILD -> {
                        if (log?.isCompleted == true) {
                            streak++
                            allowIncompleteToday = false
                        } else if (log?.isSkipped == true) {
                            // Skipped day preserves streak without counting against it
                            allowIncompleteToday = false
                        } else if (allowIncompleteToday) {
                            allowIncompleteToday = false
                        } else {
                            return streak
                        }
                    }
                    HabitType.QUIT -> {
                        if (log?.isSlip == true) {
                            return streak
                        } else {
                            streak++
                        }
                    }
                }
            }

            currentDate = currentDate.minusDays(1)
        }

        return streak
    }

    /**
     * Exponentially weighted habit strength (0..100%) over the last 30 scheduled days,
     * inspired by Loop Habit Tracker's consistency model.
     */
    fun calculateStrength(
        habit: Habit,
        asOfDate: LocalDate,
        logs: List<HabitLog>
    ): Int {
        val logsByDate = logs.associateBy { it.dateString }
        val createdDate = Instant.ofEpochMilli(habit.createdAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val earliestLogDate = logs.mapNotNull {
            runCatching { LocalDate.parse(it.dateString) }.getOrNull()
        }.minOrNull()
        val startBound = if (earliestLogDate != null && earliestLogDate.isBefore(createdDate)) earliestLogDate else createdDate

        val samples = mutableListOf<Double>()
        var cursor = asOfDate
        for (i in 0 until 60) {
            if (cursor.isBefore(startBound) && logsByDate[cursor.toString()] == null) break
            if (habit.isScheduledOnDate(cursor)) {
                val log = logsByDate[cursor.toString()]
                when (habit.habitType) {
                    HabitType.BUILD -> {
                        when {
                            log?.isCompleted == true -> samples.add(1.0)
                            log?.isSkipped == true -> Unit // Neutral
                            i == 0 && log == null -> Unit // Today in progress
                            else -> samples.add(0.0)
                        }
                    }
                    HabitType.QUIT -> {
                        samples.add(if (log?.isSlip == true) 0.0 else 1.0)
                    }
                }
            }
            if (samples.size >= 30) break
            cursor = cursor.minusDays(1)
        }

        if (samples.isEmpty()) return 0
        // Traverse oldest -> newest so recent days have strongest influence
        var score = 0.0
        val alpha = 0.16
        for (value in samples.reversed()) {
            score = score * (1.0 - alpha) + value * alpha
        }
        // Normalize so 14+ consistent scheduled days approaches ~92-100%
        val maxPossible = 1.0 - Math.pow(1.0 - alpha, samples.size.toDouble())
        val normalized = if (maxPossible > 0.0) (score / maxPossible) else 0.0
        return (normalized * 100.0).roundToInt().coerceIn(0, 100)
    }

    fun calculateBestStreak(
        habit: Habit,
        asOfDate: LocalDate,
        logs: List<HabitLog>
    ): Int {
        val logsByDate = logs.associateBy { it.dateString }
        val createdDate = Instant.ofEpochMilli(habit.createdAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val earliestLogDate = logs.mapNotNull {
            runCatching { LocalDate.parse(it.dateString) }.getOrNull()
        }.minOrNull()
        val startBound = if (earliestLogDate != null && earliestLogDate.isBefore(createdDate)) earliestLogDate else createdDate

        var best = 0
        var run = 0
        var cursor = startBound
        while (!cursor.isAfter(asOfDate)) {
            if (habit.isScheduledOnDate(cursor)) {
                val log = logsByDate[cursor.toString()]
                val met = when (habit.habitType) {
                    HabitType.BUILD -> log?.isCompleted == true
                    HabitType.QUIT -> log?.isSlip != true
                }
                val skipped = habit.habitType == HabitType.BUILD && log?.isSkipped == true
                if (met) {
                    run++
                    if (run > best) best = run
                } else if (!skipped) {
                    run = 0
                }
            }
            cursor = cursor.plusDays(1)
        }
        return best
    }

    fun computeMilestones(
        habits: List<Habit>,
        allLogs: List<HabitLog>,
        asOfDate: LocalDate = LocalDate.now()
    ): List<HabitMilestone> {
        val logsByHabit = allLogs.groupBy { it.habitId }
        val totalCheckIns = allLogs.count { it.isCompleted } + habits.count { it.habitType == HabitType.QUIT }
        val maxBestStreak = habits.maxOfOrNull { h ->
            calculateBestStreak(h, asOfDate, logsByHabit[h.id].orEmpty())
        } ?: 0
        val maxStrength = habits.maxOfOrNull { h ->
            calculateStrength(h, asOfDate, logsByHabit[h.id].orEmpty())
        } ?: 0

        return listOf(
            HabitMilestone("first_spark", "First Spark", "Complete your 1st habit", totalCheckIns >= 1),
            HabitMilestone("week_warrior", "7-Day Streak", "Reach a 7-day streak", maxBestStreak >= 7),
            HabitMilestone("fortnight_flow", "14-Day Flow", "Two full weeks steady", maxBestStreak >= 14),
            HabitMilestone("month_master", "30-Day Mastery", "A full month unbroken", maxBestStreak >= 30),
            HabitMilestone("iron_consistency", "80% Strength", "Hit 80%+ habit strength", maxStrength >= 80),
            HabitMilestone("fifty_club", "50 Check-Ins", "Log 50 total completions", totalCheckIns >= 50)
        )
    }
}
