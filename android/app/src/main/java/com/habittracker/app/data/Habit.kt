package com.habittracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

enum class HabitType(val value: String, val displayName: String) {
    BUILD("build", "Build"),
    QUIT("quit", "Quit");

    companion object {
        fun fromString(value: String): HabitType =
            entries.find { it.value == value } ?: BUILD
    }
}

data class ReminderSlot(val hour: Int, val minute: Int) : Comparable<ReminderSlot> {
    val storageKey: String
        get() = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun formatted(is24Hour: Boolean): String {
        return if (is24Hour) {
            String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
        } else {
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val amPm = if (hour < 12) "AM" else "PM"
            String.format(Locale.getDefault(), "%d:%02d %s", h12, minute, amPm)
        }
    }

    override fun compareTo(other: ReminderSlot): Int =
        if (hour != other.hour) hour.compareTo(other.hour) else minute.compareTo(other.minute)
}

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val customIcon: String = "", // "", "emoji:💧", or "icon:water_drop"
    val groupName: String = "General",
    val tags: String = "", // Comma-separated habit tags (Pro feature)
    val type: String = HabitType.BUILD.value,
    val goalPeriodType: String = "day", // "day", "week", "month", "custom"
    val goalPeriodDays: Int = 1,
    val targetValue: Int = 1, // Allowable value (1 for most habits)
    val unit: String = "times",
    val taskDaysMode: String = "everyday", // "everyday", "weekdays", "times_per_week", "month_days"
    val scheduleDays: String = "", // Comma-separated 0..6 (0=Sun..6=Sat), empty=daily
    val taskFrequencyCount: Int = 1,
    val monthDays: String = "", // Comma-separated 1..31
    val timeRange: String = "anytime", // "anytime", "morning", "afternoon", "evening"
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val reminderTimes: String = "", // Comma-separated HH:mm slots (e.g. "08:00,11:00,14:00")
    val reminderRingtoneUri: String = "",
    val reminderRingtoneName: String = "Default",
    val memoAfterCompletion: Boolean = false,
    val chartType: String = "bar", // "bar", "line", "calendar", "ring"
    val termDays: Int = 0, // 0 = ongoing
    val startDateString: String = "", // YYYY-MM-DD
    val endDateString: String = "", // YYYY-MM-DD
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
) {
    val habitType: HabitType
        get() = HabitType.fromString(type)

    fun getScheduleDayList(): List<Int> {
        if (scheduleDays.isBlank()) return emptyList()
        return scheduleDays.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    fun getMonthDayList(): List<Int> {
        if (monthDays.isBlank()) return emptyList()
        return monthDays.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    fun getTagList(): List<String> {
        if (tags.isBlank()) return emptyList()
        return tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun isScheduledOn(zeroBasedWeekday: Int): Boolean {
        if (taskDaysMode == "everyday" || taskDaysMode == "times_per_week") return true
        if (taskDaysMode == "month_days") return true
        val days = getScheduleDayList()
        return days.isEmpty() || days.contains(zeroBasedWeekday)
    }

    fun isScheduledOnDate(date: LocalDate): Boolean {
        val start = startDateString.takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        if (start != null && date.isBefore(start)) return false
        val end = endDateString.takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        if (end != null && date.isAfter(end)) return false

        return when (taskDaysMode) {
            "weekdays" -> {
                val zeroBasedWeekday = date.dayOfWeek.value % 7
                val days = getScheduleDayList()
                days.isEmpty() || days.contains(zeroBasedWeekday)
            }
            "month_days" -> {
                val mDays = getMonthDayList()
                mDays.isEmpty() || mDays.contains(date.dayOfMonth)
            }
            "times_per_week", "everyday" -> true
            else -> {
                val zeroBasedWeekday = date.dayOfWeek.value % 7
                val days = getScheduleDayList()
                days.isEmpty() || days.contains(zeroBasedWeekday)
            }
        }
    }

    fun getReminderSlots(): List<ReminderSlot> =
        parseReminderSlots(reminderTimes, reminderHour, reminderMinute)

    fun formattedTargetLabel(): String {
        val safeTarget = maxOf(1, targetValue)
        val cleanUnit = unit.trim().ifEmpty { "times" }
        return "$safeTarget $cleanUnit"
    }

    companion object {
        fun parseReminderSlots(
            raw: String?,
            fallbackHour: Int? = null,
            fallbackMinute: Int? = null
        ): List<ReminderSlot> {
            val unique = linkedSetOf<ReminderSlot>()
            if (!raw.isNullOrBlank()) {
                for (token in raw.split(",")) {
                    val parts = token.trim().split(":")
                    if (parts.size == 2) {
                        val h = parts[0].toIntOrNull()
                        val m = parts[1].toIntOrNull()
                        if (h != null && m != null && h in 0..23 && m in 0..59) {
                            unique.add(ReminderSlot(h, m))
                        }
                    }
                }
            }
            if (unique.isEmpty() && fallbackHour != null && fallbackMinute != null &&
                fallbackHour in 0..23 && fallbackMinute in 0..59
            ) {
                unique.add(ReminderSlot(fallbackHour, fallbackMinute))
            }
            return unique.sorted()
        }

        fun serializeReminderSlots(slots: List<ReminderSlot>): String =
            slots.distinct().sorted().joinToString(",") { it.storageKey }
    }
}
