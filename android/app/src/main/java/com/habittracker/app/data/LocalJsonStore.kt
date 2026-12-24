package com.habittracker.app.data

import org.json.JSONException
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Persistent on-device JSON storage (`habit_tracker_data.json`).
 * Automatically keeps habits, logs, moods, preferences, and profile saved on the phone as JSON.
 */
object LocalJsonStore {
    const val FILE_NAME = "habit_tracker_data.json"
    private const val PREFS_NAME = "habit_tracker_prefs"
    private val saveMutex = Mutex()

    fun internalFile(context: Context): File =
        File(context.applicationContext.filesDir, FILE_NAME)

    fun externalFile(context: Context): File? =
        context.applicationContext.getExternalFilesDir(null)?.let { File(it, FILE_NAME) }

    suspend fun save(context: Context, habitDao: HabitDao) = withContext(Dispatchers.IO) {
        val habits = habitDao.getAllHabits()
        val allLogs = mutableListOf<HabitLog>()
        for (h in habits) {
            allLogs.addAll(habitDao.getLogsForHabit(h.id))
        }
        val json = buildBackupJson(context.applicationContext, habits, allLogs).toString(2)
        saveMutex.withLock {
            writeAtomically(internalFile(context), json)
            externalFile(context)?.let { ext ->
                try {
                    writeAtomically(ext, json)
                } catch (_: Exception) {
                }
            }
        }
        try {
            com.habittracker.app.widget.HabitWidgetProvider.updateAllWidgets(context)
        } catch (_: Exception) {
        }
    }

    suspend fun exportJsonString(context: Context, habitDao: HabitDao): String = withContext(Dispatchers.IO) {
        save(context, habitDao)
        val file = internalFile(context)
        if (file.exists()) file.readText() else "{}"
    }

    suspend fun restoreIfNeeded(context: Context, habitDao: HabitDao): Boolean = withContext(Dispatchers.IO) {
        if (habitDao.getAllHabits().isNotEmpty()) return@withContext false
        val file = internalFile(context).takeIf { it.exists() }
            ?: externalFile(context)?.takeIf { it.exists() }
            ?: return@withContext false

        val text = try {
            file.readText()
        } catch (_: Exception) {
            return@withContext false
        }
        importJson(context, habitDao, text, restorePreferences = true) > 0
    }

    /** Imports a backup and returns how many habits it held; 0 if the text isn't a valid backup. */
    suspend fun importJson(
        context: Context,
        habitDao: HabitDao,
        jsonText: String,
        restorePreferences: Boolean = false
    ): Int = try {
        importParsedJson(context, habitDao, jsonText, restorePreferences)
    } catch (_: JSONException) {
        0
    }

    private suspend fun importParsedJson(
        context: Context,
        habitDao: HabitDao,
        jsonText: String,
        restorePreferences: Boolean
    ): Int = withContext(Dispatchers.IO) {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) return@withContext 0

        val habitsArray: JSONArray
        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            if (restorePreferences) {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val editor = prefs.edit()
                root.optJSONObject("profile")?.let { prof ->
                    val name = prof.optString("displayName", "")
                    if (name.isNotBlank()) editor.putString("display_name", name)
                    val code = prof.optString("friendCode", "")
                    if (code.isNotBlank()) editor.putString("friend_code", code)
                }
                root.optJSONObject("preferences")?.let { prefObj ->
                    editor.putString("week_start_day", prefObj.optString("weekStartDay", "Monday"))
                    editor.putString("default_habit_type", prefObj.optString("defaultHabitType", "build"))
                    if (prefObj.has("hapticsEnabled")) {
                        editor.putBoolean("haptics_enabled", prefObj.optBoolean("hapticsEnabled", true))
                    }
                    if (prefObj.has("dailyReminderEnabled")) {
                        editor.putBoolean("daily_reminder_enabled", prefObj.optBoolean("dailyReminderEnabled", false))
                    }
                    if (prefObj.has("dailyReminderHour")) {
                        editor.putInt("daily_reminder_hour", prefObj.optInt("dailyReminderHour", 9))
                    }
                    if (prefObj.has("dailyReminderMinute")) {
                        editor.putInt("daily_reminder_minute", prefObj.optInt("dailyReminderMinute", 0))
                    }
                    if (prefObj.has("checkInMethod")) {
                        editor.putString("check_in_method", prefObj.optString("checkInMethod", "tap"))
                    }
                    if (prefObj.has("hasChosenCheckInMethod")) {
                        editor.putBoolean("has_chosen_check_in_method", prefObj.optBoolean("hasChosenCheckInMethod", false))
                    }
                }
                root.optJSONObject("moods")?.let { moodsObj ->
                    val keys = moodsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = moodsObj.optString(k, "")
                        if (v.isNotBlank()) {
                            editor.putString("mood_$k", v)
                        }
                    }
                }
                editor.apply()
            }
            habitsArray = root.optJSONArray("habits") ?: JSONArray()
        } else if (trimmed.startsWith("[")) {
            habitsArray = JSONArray(trimmed)
        } else {
            return@withContext 0
        }

        var importedCount = 0
        for (i in 0 until habitsArray.length()) {
            val obj = habitsArray.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            if (title.isEmpty()) continue
            val rawId = obj.optString("id", "").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            // iOS backups use upper-case UUIDs, the cloud returns lower-case ones
            val id = if (habitDao.getHabitById(rawId) != null) {
                rawId
            } else {
                runCatching { UUID.fromString(rawId).toString() }.getOrDefault(rawId)
            }
            val type = obj.optString("type", HabitType.BUILD.value)

            val scheduleDaysList = mutableListOf<Int>()
            val schedArr = obj.optJSONArray("scheduleDays")
            if (schedArr != null) {
                for (j in 0 until schedArr.length()) {
                    scheduleDaysList.add(schedArr.optInt(j))
                }
            }
            val scheduleDaysStr = scheduleDaysList.distinct().sorted().joinToString(",")
            val reminderHour = if (obj.has("reminderHour") && !obj.isNull("reminderHour")) obj.optInt("reminderHour") else null
            val reminderMinute = if (obj.has("reminderMinute") && !obj.isNull("reminderMinute")) obj.optInt("reminderMinute") else null
            val timesList = mutableListOf<String>()
            val timesArr = obj.optJSONArray("reminderTimes")
            if (timesArr != null) {
                for (j in 0 until timesArr.length()) {
                    val s = timesArr.optString(j, "").trim()
                    if (s.isNotEmpty()) timesList.add(s)
                }
            }
            val parsedSlots = Habit.parseReminderSlots(timesList.joinToString(","), reminderHour, reminderMinute)
            val isArchived = obj.optBoolean("isArchived", false)
            val sortOrder = obj.optInt("sortOrder", i)
            val createdAtMillis = obj.optString("createdAt", "").takeIf { it.isNotBlank() }?.let {
                try { Instant.parse(it).toEpochMilli() } catch (_: Exception) { null }
            } ?: System.currentTimeMillis()

            val monthDaysList = mutableListOf<Int>()
            val monthArr = obj.optJSONArray("monthDays")
            if (monthArr != null) {
                for (j in 0 until monthArr.length()) {
                    monthDaysList.add(monthArr.optInt(j))
                }
            }
            val monthDaysStr = monthDaysList.distinct().sorted().joinToString(",")
            val resolvedTaskMode = obj.optString("taskDaysMode", "").takeIf { it.isNotBlank() }
                ?: if (scheduleDaysList.isNotEmpty()) "weekdays" else "everyday"

            val habit = Habit(
                id = id,
                title = title,
                description = obj.optString("description", ""),
                customIcon = obj.optString("customIcon", ""),
                groupName = obj.optString("groupName", "General").ifBlank { "General" },
                tags = parseTags(obj),
                type = type,
                goalPeriodType = obj.optString("goalPeriodType", "day").ifBlank { "day" },
                goalPeriodDays = maxOf(1, obj.optInt("goalPeriodDays", 1)),
                targetValue = maxOf(1, obj.optInt("targetValue", 1)),
                unit = obj.optString("unit", "times").ifBlank { "times" },
                taskDaysMode = resolvedTaskMode,
                scheduleDays = scheduleDaysStr,
                taskFrequencyCount = maxOf(1, obj.optInt("taskFrequencyCount", 1)),
                monthDays = monthDaysStr,
                timeRange = obj.optString("timeRange", "anytime").ifBlank { "anytime" },
                reminderHour = parsedSlots.firstOrNull()?.hour,
                reminderMinute = parsedSlots.firstOrNull()?.minute,
                reminderTimes = Habit.serializeReminderSlots(parsedSlots),
                reminderRingtoneUri = obj.optString("reminderRingtoneUri", ""),
                reminderRingtoneName = obj.optString("reminderRingtoneName", "Default").ifBlank { "Default" },
                memoAfterCompletion = obj.optBoolean("memoAfterCompletion", false),
                chartType = obj.optString("chartType", "bar").ifBlank { "bar" },
                termDays = maxOf(0, obj.optInt("termDays", 0)),
                startDateString = obj.optString("startDateString", ""),
                endDateString = obj.optString("endDateString", ""),
                isArchived = isArchived,
                createdAt = createdAtMillis,
                sortOrder = sortOrder
            )

            val existingHabit = habitDao.getHabitById(id)
            if (existingHabit != null) {
                habitDao.updateHabit(habit)
            } else {
                habitDao.insertHabit(habit)
            }
            importedCount++

            val logsArr = obj.optJSONArray("logs")
            if (logsArr != null) {
                for (j in 0 until logsArr.length()) {
                    val logObj = logsArr.optJSONObject(j) ?: continue
                    val rawDate = logObj.optString("date", "").trim()
                    if (rawDate.isEmpty()) continue
                    val normalizedDate = rawDate.take(10)
                    val existingLog = habitDao.getLog(id, normalizedDate)
                    val logId = existingLog?.id
                        ?: logObj.optString("id", "").takeIf { it.isNotBlank() }
                        ?: UUID.randomUUID().toString()
                    habitDao.insertOrUpdateLog(
                        HabitLog(
                            id = logId,
                            habitId = id,
                            dateString = normalizedDate,
                            isCompleted = logObj.optBoolean("isCompleted", false),
                            isSlip = logObj.optBoolean("isSlip", false),
                            isSkipped = logObj.optBoolean("isSkipped", false),
                            progressValue = logObj.optInt("progressValue", 0),
                            memo = logObj.optString("memo", "")
                        )
                    )
                }
            }
        }

        save(context, habitDao)
        importedCount
    }

    suspend fun clear(context: Context, habitDao: HabitDao) = withContext(Dispatchers.IO) {
        try {
            internalFile(context).delete()
            externalFile(context)?.delete()
        } catch (_: Exception) {
        }
        save(context, habitDao)
    }

    private fun buildBackupJson(
        context: Context,
        habits: List<Habit>,
        allLogs: List<HabitLog>
    ): JSONObject {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val logsGrouped = allLogs.groupBy { it.habitId }

        val profileObj = JSONObject().apply {
            put("displayName", prefs.getString("display_name", "Habit Tracker") ?: "Habit Tracker")
            put("friendCode", prefs.getString("friend_code", "") ?: "")
        }

        val preferencesObj = JSONObject().apply {
            put("weekStartDay", prefs.getString("week_start_day", "Monday") ?: "Monday")
            put("defaultHabitType", prefs.getString("default_habit_type", "build") ?: "build")
            put("hapticsEnabled", prefs.getBoolean("haptics_enabled", true))
            put("dailyReminderEnabled", prefs.getBoolean("daily_reminder_enabled", false))
            put("dailyReminderHour", prefs.getInt("daily_reminder_hour", 9))
            put("dailyReminderMinute", prefs.getInt("daily_reminder_minute", 0))
            put("checkInMethod", prefs.getString("check_in_method", "tap") ?: "tap")
            put("hasChosenCheckInMethod", prefs.getBoolean("has_chosen_check_in_method", false))
        }

        val moodsObj = JSONObject()
        for ((key, value) in prefs.all) {
            if (key.startsWith("mood_") && value is String) {
                moodsObj.put(key.removePrefix("mood_"), value)
            }
        }

        val habitsArr = JSONArray()
        for (habit in habits) {
            val habitObj = JSONObject().apply {
                put("id", habit.id)
                put("title", habit.title)
                put("description", habit.description)
                put("customIcon", habit.customIcon)
                put("groupName", habit.groupName)
                put("tags", JSONArray(habit.getTagList()))
                put("type", habit.type)
                put("goalPeriodType", habit.goalPeriodType)
                put("goalPeriodDays", habit.goalPeriodDays)
                put("targetValue", habit.targetValue)
                put("unit", habit.unit)
                put("taskDaysMode", habit.taskDaysMode)
                put("scheduleDays", JSONArray(habit.getScheduleDayList()))
                put("taskFrequencyCount", habit.taskFrequencyCount)
                put("monthDays", JSONArray(habit.getMonthDayList()))
                put("timeRange", habit.timeRange)
                val slots = habit.getReminderSlots()
                if (slots.isNotEmpty()) {
                    put("reminderHour", slots.first().hour)
                    put("reminderMinute", slots.first().minute)
                    put("reminderTimes", JSONArray(slots.map { it.storageKey }))
                } else {
                    put("reminderHour", JSONObject.NULL)
                    put("reminderMinute", JSONObject.NULL)
                    put("reminderTimes", JSONArray())
                }
                put("reminderRingtoneUri", habit.reminderRingtoneUri)
                put("reminderRingtoneName", habit.reminderRingtoneName)
                put("memoAfterCompletion", habit.memoAfterCompletion)
                put("chartType", habit.chartType)
                put("termDays", habit.termDays)
                put("startDateString", habit.startDateString)
                put("endDateString", habit.endDateString)
                put("isArchived", habit.isArchived)
                put("createdAt", DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(habit.createdAt)))
                put("sortOrder", habit.sortOrder)

                val logArr = JSONArray()
                logsGrouped[habit.id].orEmpty()
                    .sortedBy { it.dateString }
                    .forEach { log ->
                        logArr.put(JSONObject().apply {
                            put("id", log.id)
                            put("date", log.dateString)
                            put("isCompleted", log.isCompleted)
                            put("isSlip", log.isSlip)
                            put("isSkipped", log.isSkipped)
                            put("progressValue", log.progressValue)
                            put("memo", log.memo)
                        })
                    }
                put("logs", logArr)
            }
            habitsArr.put(habitObj)
        }

        return JSONObject().apply {
            put("version", 1)
            put("updatedAt", DateTimeFormatter.ISO_INSTANT.format(Instant.now()))
            put("profile", profileObj)
            put("preferences", preferencesObj)
            put("moods", moodsObj)
            put("habits", habitsArr)
        }
    }

    /** Tags are a list in current backups and a comma-separated string in older Android ones. */
    private fun parseTags(obj: JSONObject): String {
        val list = obj.optJSONArray("tags") ?: return if (obj.isNull("tags")) "" else obj.optString("tags", "")
        return (0 until list.length()).map { list.optString(it).trim() }.filter { it.isNotEmpty() }.joinToString(",")
    }

    private fun writeAtomically(target: File, contents: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(contents, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(contents, Charsets.UTF_8)
            tmp.delete()
        }
    }
}
