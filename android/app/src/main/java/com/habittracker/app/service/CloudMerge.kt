package com.habittracker.app.service

import com.habittracker.app.data.Habit
import com.habittracker.app.data.HabitLog
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Translates between local rows and cloud rows. The `details` keys are shared with the iOS app
 * (`HabitDetails` in CloudDetails.swift); keep both in step.
 *
 * `fillFromLocal` is used while the cloud may not know this device's details yet (rows written
 * before the details existed): a value the cloud still has at its default then doesn't replace a
 * value that was set here.
 */
object CloudMerge {
    private const val CREATED_AT_TOLERANCE_MS = 60_000L

    data class Merged<T>(val value: T, /** The cloud copy is missing something this device has. */ val needsPush: Boolean)

    fun habitDetails(habit: Habit): JSONObject = JSONObject().apply {
        put("description", habit.description)
        put("customIcon", habit.customIcon)
        put("groupName", habit.groupName)
        put("tags", JSONArray(habit.getTagList()))
        put("goalPeriodType", habit.goalPeriodType)
        put("goalPeriodDays", habit.goalPeriodDays)
        put("targetValue", habit.targetValue)
        put("unit", habit.unit)
        put("taskDaysMode", habit.taskDaysMode)
        put("taskFrequencyCount", habit.taskFrequencyCount)
        put("monthDays", JSONArray(habit.getMonthDayList()))
        put("timeRange", habit.timeRange)
        put("memoAfterCompletion", habit.memoAfterCompletion)
        put("chartType", habit.chartType)
        put("termDays", habit.termDays)
        put("startDateString", habit.startDateString)
        put("endDateString", habit.endDateString)
    }

    fun mergeHabit(existing: Habit?, id: String, row: JSONObject, firstDetailSync: Boolean): Merged<Habit> {
        val days = row.optString("schedule_days", "").split(",").mapNotNull { it.trim().toIntOrNull() }
        val scheduleDays = if (days.size == 7) "" else days.joinToString(",")
        val hour = if (row.isNull("reminder_hour")) null else row.optInt("reminder_hour")
        val minute = if (row.isNull("reminder_minute")) null else row.optInt("reminder_minute")
        val times = if (row.isNull("reminder_times")) null else row.optString("reminder_times")
        val slots = Habit.parseReminderSlots(times, hour, minute)
        val cloudCreatedAt = parseTimestamp(row.optString("created_at"))?.toEpochMilli()
        val base = existing ?: Habit(id = id, title = "Habit", createdAt = cloudCreatedAt ?: System.currentTimeMillis())

        val defaults = habitDetails(Habit(title = ""))
        val cloudDetails = row.optJSONObject("details")
        val details = JSONObject((cloudDetails ?: defaults).toString())
        if (cloudDetails == null && scheduleDays.isNotEmpty()) details.put("taskDaysMode", "weekdays")
        val cloudState = details.toString()
        if (cloudDetails == null || firstDetailSync) {
            val local = habitDetails(base)
            for (key in defaults.keys()) {
                val cloudValue = details.opt(key)
                if (cloudValue == null || cloudValue.toString() == defaults.get(key).toString()) details.put(key, local.get(key))
            }
        }
        if (details.optString("taskDaysMode") == "weekdays" && scheduleDays.isEmpty()) details.put("taskDaysMode", "everyday")

        val merged = base.copy(
            title = row.optString("title", base.title),
            type = row.optString("type", base.type),
            description = details.optString("description", base.description),
            customIcon = details.optString("customIcon", base.customIcon),
            groupName = details.optString("groupName", base.groupName).ifBlank { "General" },
            tags = strings(details.optJSONArray("tags"))?.joinToString(",") ?: base.tags,
            goalPeriodType = details.optString("goalPeriodType", base.goalPeriodType),
            goalPeriodDays = maxOf(1, details.optInt("goalPeriodDays", base.goalPeriodDays)),
            targetValue = maxOf(1, details.optInt("targetValue", base.targetValue)),
            unit = details.optString("unit", base.unit),
            taskDaysMode = details.optString("taskDaysMode", base.taskDaysMode),
            scheduleDays = scheduleDays,
            taskFrequencyCount = maxOf(1, details.optInt("taskFrequencyCount", base.taskFrequencyCount)),
            monthDays = strings(details.optJSONArray("monthDays"))?.joinToString(",") ?: base.monthDays,
            timeRange = details.optString("timeRange", base.timeRange),
            memoAfterCompletion = details.optBoolean("memoAfterCompletion", base.memoAfterCompletion),
            chartType = details.optString("chartType", base.chartType),
            termDays = maxOf(0, details.optInt("termDays", base.termDays)),
            startDateString = details.optString("startDateString", base.startDateString),
            endDateString = details.optString("endDateString", base.endDateString),
            reminderHour = slots.firstOrNull()?.hour,
            reminderMinute = slots.firstOrNull()?.minute,
            reminderTimes = Habit.serializeReminderSlots(slots),
            isArchived = row.optBoolean("is_archived", false),
            // Streaks count from the creation day, so every device uses the earliest one known
            createdAt = minOf(base.createdAt, cloudCreatedAt ?: base.createdAt),
            sortOrder = row.optInt("sort_order", base.sortOrder)
        )
        val hasOlderCreation = cloudCreatedAt != null && merged.createdAt < cloudCreatedAt - CREATED_AT_TOLERANCE_MS
        return Merged(merged, details.toString() != cloudState || hasOlderCreation)
    }

    fun mergeLog(
        existing: HabitLog?,
        habit: Habit,
        logId: String,
        dateString: String,
        row: JSONObject,
        firstDetailSync: Boolean
    ): Merged<HabitLog> {
        val base = existing ?: HabitLog(id = logId, habitId = habit.id, dateString = dateString)
        val completed = row.optBoolean("is_completed", false)
        val slipped = row.optBoolean("is_slip", false)
        val cloudSkipped = row.optBoolean("is_skipped", false)
        val cloudMemo = if (row.isNull("memo")) "" else row.optString("memo")
        val cloudProgress = row.optInt("progress_value", 0)

        var skipped = cloudSkipped
        var memo = cloudMemo
        var progress = cloudProgress
        if (row.isNull("is_skipped") || firstDetailSync) {
            skipped = skipped || base.isSkipped
            memo = memo.ifBlank { base.memo }
            if (!base.isCompleted) progress = maxOf(progress, base.progressValue)
        }
        skipped = skipped && !completed && !slipped
        progress = when {
            completed -> maxOf(progress, habit.targetValue, 1)
            progress >= habit.targetValue -> 0 // was completed before, unchecked since
            else -> progress
        }
        return Merged(
            base.copy(isCompleted = completed, isSlip = slipped, isSkipped = skipped, progressValue = progress, memo = memo),
            (skipped && !cloudSkipped) || memo != cloudMemo || (!completed && progress > cloudProgress)
        )
    }

    /** Parses Postgres timestamps, which carry an offset such as `+00:00` rather than `Z`. */
    fun parseTimestamp(raw: String?): Instant? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
    }

    private fun strings(array: JSONArray?): List<String>? =
        array?.let { a -> (0 until a.length()).map { a.get(it).toString() } }
}
