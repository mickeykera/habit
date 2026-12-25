package com.habittracker.app.domain

import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitLog
import com.habittracker.app.data.HabitType
import com.habittracker.app.data.parseDay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class HabitMilestone(
    val id: String,
    val title: String,
    val subtitle: String,
    val isUnlocked: Boolean
)

/** How a single calendar day counts for a habit in streaks, rates, and reports. */
enum class DayStatus {
    /** Build habit checked in, or quit habit stayed clean. */
    COMPLETED,
    /** Quit habit with a logged slip. */
    SLIPPED,
    /** Explicitly skipped: neither helps nor hurts. */
    SKIPPED,
    /** Was due and not done (includes today while it is still open). */
    MISSED,
    /** Not due: off-schedule, in the future, before tracking began, or a spare "times per week" day. */
    NOT_SCHEDULED;

    /** Whether the day belongs in the denominator of a completion rate. */
    val isCounted: Boolean
        get() = this == COMPLETED || this == SLIPPED || this == MISSED
}

/** Single source of truth for what happened with [habit] on any given day. */
class HabitDayEvaluator(
    val habit: Habit,
    logs: List<HabitLog>,
    val today: LocalDate = LocalDate.now()
) {
    private val logsByDate: Map<LocalDate, HabitLog> = buildMap {
        for (log in logs) {
            parseDay(log.dateString)?.let { put(it, log) }
        }
    }

    private val schedule = habit.schedule()

    /** First day that counts: the creation day, or an earlier back-filled check-in. */
    val trackingStart: LocalDate = run {
        val created = Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val earliest = logsByDate.entries
            .filter { (_, log) -> log.isCompleted || log.isSlip || log.isSkipped || log.progressValue > 0 }
            .minOfOrNull { it.key }
        if (earliest != null && earliest.isBefore(created)) earliest else created
    }

    fun statusOn(date: LocalDate): DayStatus {
        val log = logsByDate[date]
        if (habit.habitType == HabitType.QUIT) {
            return when {
                log?.isSlip == true -> DayStatus.SLIPPED
                !isDue(date) -> DayStatus.NOT_SCHEDULED
                log?.isSkipped == true -> DayStatus.SKIPPED
                else -> DayStatus.COMPLETED
            }
        }
        return when {
            log?.isCompleted == true -> DayStatus.COMPLETED
            log?.isSkipped == true && schedule.includes(date) -> DayStatus.SKIPPED
            !isDue(date) || isSpareWeeklyDay(date) -> DayStatus.NOT_SCHEDULED
            else -> DayStatus.MISSED
        }
    }

    private fun isDue(date: LocalDate): Boolean =
        !date.isAfter(today) && !date.isBefore(trackingStart) && schedule.includes(date)

    /**
     * A "3 times per week" habit has 4 spare days each Monday-based week. The first open days
     * use up that allowance; only once it is gone does an open day count as missed.
     */
    private fun isSpareWeeklyDay(date: LocalDate): Boolean {
        if (habit.taskDaysMode != "times_per_week") return false
        val spareDays = 7 - habit.taskFrequencyCount.coerceIn(1, 7)
        var openDays = 0
        var cursor = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        while (!cursor.isAfter(date)) {
            val log = logsByDate[cursor]
            if (isDue(cursor) && log?.isCompleted != true && log?.isSkipped != true) openDays++
            cursor = cursor.plusDays(1)
        }
        return openDays <= spareDays
    }
}

/** Everything the screens show about the past, prepared once for all active habits. */
class HabitHistory(val habits: List<Habit>, val logs: List<HabitLog>, val today: LocalDate) {
    val logsByHabit: Map<String, List<HabitLog>> = logs.groupBy { it.habitId }
    val days: List<HabitDayEvaluator> = habits.map { HabitDayEvaluator(it, logsOf(it), today) }
    private val daysById = days.associateBy { it.habit.id }
    private val logsByDay = logs.associateBy { it.habitId to it.dateString }

    fun logsOf(habit: Habit): List<HabitLog> = logsByHabit[habit.id].orEmpty()
    fun daysOf(habit: Habit): HabitDayEvaluator = daysById[habit.id] ?: HabitDayEvaluator(habit, logsOf(habit), today)
    fun log(habit: Habit, dateString: String): HabitLog? = logsByDay[habit.id to dateString]
}

/** Completed vs. counted days, summed over any set of habits and dates. */
data class CompletionTally(val done: Int, val scheduled: Int) {
    val rate: Double
        get() = if (scheduled > 0) done.toDouble() / scheduled else 0.0

    companion object {
        fun of(evaluators: List<HabitDayEvaluator>, dates: List<LocalDate>): CompletionTally {
            var done = 0
            var scheduled = 0
            for (date in dates) {
                for (evaluator in evaluators) {
                    val status = evaluator.statusOn(date)
                    if (status.isCounted) scheduled++
                    if (status == DayStatus.COMPLETED) done++
                }
            }
            return CompletionTally(done, scheduled)
        }
    }
}

object StreakCalculator {
    private const val MAX_DAYS = 3660

    /**
     * Consecutive completed days ending at [asOfDate]. Skipped, unscheduled, and spare weekly days
     * are neutral, and today does not break the streak while it is still open.
     */
    fun calculateStreak(days: HabitDayEvaluator, asOfDate: LocalDate): Int {
        var cursor = minOf(asOfDate, days.today)
        var streak = 0
        var visited = 0
        while (!cursor.isBefore(days.trackingStart) && visited < MAX_DAYS) {
            when (days.statusOn(cursor)) {
                DayStatus.COMPLETED -> streak++
                DayStatus.SLIPPED -> return streak
                DayStatus.MISSED -> if (cursor != days.today) return streak
                DayStatus.SKIPPED, DayStatus.NOT_SCHEDULED -> Unit
            }
            cursor = cursor.minusDays(1)
            visited++
        }
        return streak
    }

    /**
     * Exponentially weighted habit strength (0..100%) over the last 30 scheduled days,
     * inspired by Loop Habit Tracker's consistency model.
     */
    fun calculateStrength(days: HabitDayEvaluator, asOfDate: LocalDate): Int {
        val samples = mutableListOf<Double>()
        var cursor = minOf(asOfDate, days.today)
        var visited = 0
        while (!cursor.isBefore(days.trackingStart) && visited < 180 && samples.size < 30) {
            when (days.statusOn(cursor)) {
                DayStatus.COMPLETED -> samples.add(1.0)
                DayStatus.SLIPPED -> samples.add(0.0)
                DayStatus.MISSED -> if (cursor != days.today) samples.add(0.0)
                DayStatus.SKIPPED, DayStatus.NOT_SCHEDULED -> Unit
            }
            cursor = cursor.minusDays(1)
            visited++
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

    fun calculateBestStreak(days: HabitDayEvaluator, asOfDate: LocalDate): Int {
        val end = minOf(asOfDate, days.today)
        var cursor = maxOf(days.trackingStart, end.minusDays(MAX_DAYS.toLong()))
        var best = 0
        var run = 0
        while (!cursor.isAfter(end)) {
            when (days.statusOn(cursor)) {
                DayStatus.COMPLETED -> {
                    run++
                    best = maxOf(best, run)
                }
                DayStatus.SLIPPED -> run = 0
                DayStatus.MISSED -> if (cursor != days.today) run = 0
                DayStatus.SKIPPED, DayStatus.NOT_SCHEDULED -> Unit
            }
            cursor = cursor.plusDays(1)
        }
        return best
    }

    fun calculateStreak(habit: Habit, asOfDate: LocalDate, logs: List<HabitLog>): Int =
        calculateStreak(HabitDayEvaluator(habit, logs), asOfDate)

    fun computeMilestones(history: HabitHistory): List<HabitMilestone> {
        val totalCheckIns = history.logs.count { it.isCompleted } + history.habits.count { it.habitType == HabitType.QUIT }
        val maxBestStreak = history.days.maxOfOrNull { calculateBestStreak(it, history.today) } ?: 0
        val maxStrength = history.days.maxOfOrNull { calculateStrength(it, history.today) } ?: 0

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
