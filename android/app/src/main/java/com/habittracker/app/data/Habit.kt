package com.habittracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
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
    val type: String = HabitType.BUILD.value,
    val scheduleDays: String = "", // Comma-separated 0..6 (0=Sun..6=Sat), empty=daily
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val reminderTimes: String = "", // Comma-separated HH:mm slots (e.g. "08:00,11:00,14:00")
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

    fun isScheduledOn(zeroBasedWeekday: Int): Boolean {
        val days = getScheduleDayList()
        return days.isEmpty() || days.contains(zeroBasedWeekday)
    }

    fun getReminderSlots(): List<ReminderSlot> =
        parseReminderSlots(reminderTimes, reminderHour, reminderMinute)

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
