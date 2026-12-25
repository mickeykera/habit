import Foundation
import SwiftData
#if canImport(WidgetKit)
import WidgetKit
#endif

/// Persistent on-device JSON storage (`Documents/habit_tracker_data.json`).
/// Keeps habits, completion logs, preferences, and profile info saved locally as a portable JSON file.
@MainActor
enum LocalJSONStore {

    static let fileName = "habit_tracker_data.json"

    static var fileURL: URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        return docs.appendingPathComponent(fileName)
    }

    // MARK: - Codable Schema (matches Android LocalJsonStore)

    struct BackupPayload: Codable, Sendable {
        let version: Int
        let updatedAt: String
        let profile: ProfilePayload
        let preferences: PreferencesPayload
        let moods: [String: String]
        let habits: [HabitPayload]
    }

    struct ProfilePayload: Codable, Sendable {
        let displayName: String
        let friendCode: String
    }

    struct PreferencesPayload: Codable, Sendable {
        let weekStartDay: String
        let defaultHabitType: String
        let hapticsEnabled: Bool
        let dailyReminderEnabled: Bool
        let dailyReminderHour: Int
        let dailyReminderMinute: Int
        let checkInMethod: String?
        let hasChosenCheckInMethod: Bool?
    }

    struct HabitPayload: Codable, Sendable {
        let id: String
        let title: String
        let description: String?
        let customIcon: String?
        let groupName: String?
        let tags: TagList?
        let type: String
        let goalPeriodType: String?
        let goalPeriodDays: Int?
        let targetValue: Int?
        let unit: String?
        let taskDaysMode: String?
        let scheduleDays: [Int]
        let taskFrequencyCount: Int?
        let monthDays: [Int]?
        let timeRange: String?
        let reminderHour: Int?
        let reminderMinute: Int?
        let reminderTimes: [String]?
        let reminderSoundName: String?
        let memoAfterCompletion: Bool?
        let chartType: String?
        let termDays: Int?
        let startDateString: String?
        let endDateString: String?
        let isArchived: Bool
        let createdAt: String
        let sortOrder: Int
        let logs: [HabitLogPayload]
    }

    /// Tags are a list in current backups and a comma-separated string in older Android ones.
    struct TagList: Codable, Sendable {
        let values: [String]

        init(_ values: [String]) {
            self.values = values
        }

        init(from decoder: Decoder) throws {
            let container = try decoder.singleValueContainer()
            if let list = try? container.decode([String].self) {
                values = list
            } else {
                values = try container.decode(String.self)
                    .split(separator: ",")
                    .map { $0.trimmingCharacters(in: .whitespaces) }
            }
        }

        func encode(to encoder: Encoder) throws {
            var container = encoder.singleValueContainer()
            try container.encode(values)
        }
    }

    struct HabitLogPayload: Codable, Sendable {
        let id: String?
        let date: String
        let isCompleted: Bool
        let isSlip: Bool
        let isSkipped: Bool?
        let progressValue: Int?
        let memo: String?
    }

    // MARK: - Save & Load

    static func save(modelContext: ModelContext) {
        let descriptor = FetchDescriptor<Habit>(sortBy: [SortDescriptor(\Habit.sortOrder)])
        let habits = (try? modelContext.fetch(descriptor)) ?? []

        let defaults = UserDefaults.standard
        let isoFormatter = ISO8601DateFormatter()
        isoFormatter.formatOptions = [.withInternetDateTime]

        var savedMoods: [String: String] = [:]
        for (key, value) in defaults.dictionaryRepresentation() {
            if key.hasPrefix("mood_"), let emoji = value as? String, !emoji.isEmpty {
                let trimmedKey = String(key.dropFirst("mood_".count))
                savedMoods[trimmedKey] = emoji
            }
        }

        let habitPayloads: [HabitPayload] = habits.map { habit in
            let slots = habit.reminderTimes
            let rHour = slots.first?.hour
            let rMin = slots.first?.minute
            let rTimes = slots.isEmpty ? nil : slots.map(\.storageKey)
            let logPayloads: [HabitLogPayload] = habit.logs
                .sorted { $0.date < $1.date }
                .map { log in
                    HabitLogPayload(
                        id: log.id.uuidString,
                        date: DayKey.string(from: log.date),
                        isCompleted: log.isCompleted,
                        isSlip: log.isSlip,
                        isSkipped: log.isSkipped,
                        progressValue: log.progressValue,
                        memo: log.memo
                    )
                }

            return HabitPayload(
                id: habit.id.uuidString,
                title: habit.title,
                description: habit.habitDescription,
                customIcon: habit.customIcon,
                groupName: habit.groupName,
                tags: habit.tags.isEmpty ? nil : TagList(habit.tags),
                type: habit.typeRawValue,
                goalPeriodType: habit.goalPeriodType,
                goalPeriodDays: habit.goalPeriodDays,
                targetValue: habit.targetValue,
                unit: habit.unit,
                taskDaysMode: habit.taskDaysMode,
                scheduleDays: habit.scheduleDays,
                taskFrequencyCount: habit.taskFrequencyCount,
                monthDays: habit.monthDays,
                timeRange: habit.timeRange,
                reminderHour: rHour,
                reminderMinute: rMin,
                reminderTimes: rTimes,
                reminderSoundName: habit.reminderSoundName,
                memoAfterCompletion: habit.memoAfterCompletion,
                chartType: habit.chartType,
                termDays: habit.termDays,
                startDateString: habit.startDate.map { DayKey.string(from: $0) } ?? "",
                endDateString: habit.endDate.map { DayKey.string(from: $0) } ?? "",
                isArchived: habit.isArchived,
                createdAt: isoFormatter.string(from: habit.createdAt),
                sortOrder: habit.sortOrder,
                logs: logPayloads
            )
        }

        let payload = BackupPayload(
            version: 1,
            updatedAt: isoFormatter.string(from: .now),
            profile: ProfilePayload(
                displayName: defaults.string(forKey: "displayName") ?? "Habit Tracker",
                friendCode: defaults.string(forKey: "friendCode") ?? ""
            ),
            preferences: PreferencesPayload(
                weekStartDay: defaults.string(forKey: "weekStartDay") ?? "Monday",
                defaultHabitType: defaults.string(forKey: "defaultHabitType") ?? "build",
                hapticsEnabled: defaults.object(forKey: "hapticsEnabled") as? Bool ?? true,
                dailyReminderEnabled: defaults.bool(forKey: "dailyReminderEnabled"),
                dailyReminderHour: defaults.object(forKey: "dailyReminderHour") as? Int ?? 9,
                dailyReminderMinute: defaults.object(forKey: "dailyReminderMinute") as? Int ?? 0,
                checkInMethod: defaults.string(forKey: "checkInMethod") ?? "tap",
                hasChosenCheckInMethod: defaults.bool(forKey: "hasChosenCheckInMethod")
            ),
            moods: savedMoods,
            habits: habitPayloads
        )

        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        guard let data = try? encoder.encode(payload) else { return }
        try? data.write(to: fileURL, options: [.atomic])
        syncWidgetSnapshot(habits: habits)
    }

    /// Keep in step with `HabitWidgetSnapshot` in the widget.
    private struct WidgetSnapshotPayload: Codable, Sendable {
        struct Item: Codable, Sendable {
            let title: String
            let state: String
            let color: String
        }

        let dateLabel: String
        let completed: Int
        let total: Int
        let items: [Item]
        let message: String?
    }

    /// Stores one snapshot per day for the coming week, so the widget rolls over at midnight
    /// even if the app isn't opened.
    private static func syncWidgetSnapshot(habits: [Habit]) {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let active = habits.filter { !$0.isArchived }
        var snapshots: [String: WidgetSnapshotPayload] = [:]
        for offset in 0..<7 {
            guard let day = calendar.date(byAdding: .day, value: offset, to: today) else { continue }
            snapshots[DayKey.string(from: day)] = widgetSnapshot(for: day, habits: active)
        }

        if let encoded = try? JSONEncoder().encode(snapshots) {
            let shared = UserDefaults(suiteName: "group.com.legacy.HabitTracker")
            shared?.set(encoded, forKey: "habit_widget_days_json")
        }
        #if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
        #endif
    }

    private static func widgetSnapshot(for day: Date, habits: [Habit]) -> WidgetSnapshotPayload {
        var completed = 0
        var total = 0
        var items: [WidgetSnapshotPayload.Item] = []

        for habit in habits where habit.isScheduled(on: day) {
            let log = habit.logs.first { Calendar.current.isDate($0.date, inSameDayAs: day) }
            let state: String
            if habit.type == .quit && log?.isSlip == true {
                state = "slipped"
                total += 1
            } else if log?.isSkipped == true {
                state = "skipped" // skipped habits don't count for or against the day
            } else {
                let isDone = habit.type == .quit || log?.isCompleted == true
                state = isDone ? "done" : "open"
                // Like in the app, a spare day of a "times a week" habit only counts once it is done
                let isSpare = !isDone && habit.taskDaysMode == "times_per_week"
                    && HabitDayEvaluator(habit, today: day).status(on: day) == .notScheduled
                if !isSpare { total += 1 }
                if isDone { completed += 1 }
            }
            items.append(.init(title: habit.title, state: state, color: habit.color.rawValue))
        }
        // What is left to do comes first; the widget shows as many as fit
        items = items.filter { $0.state == "open" } + items.filter { $0.state != "open" }
        return WidgetSnapshotPayload(
            dateLabel: day.written("EEEMMMd"),
            completed: completed,
            total: total,
            items: Array(items.prefix(8)),
            message: !items.isEmpty ? nil : habits.isEmpty ? "Tap to add your first habit" : "Nothing planned for today"
        )
    }

    static func exportJSONString(modelContext: ModelContext) -> String? {
        save(modelContext: modelContext)
        guard let data = try? Data(contentsOf: fileURL) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    @discardableResult
    static func restoreIfNeeded(modelContext: ModelContext) -> Bool {
        let existingCount = (try? modelContext.fetchCount(FetchDescriptor<Habit>())) ?? 0
        guard existingCount == 0,
              FileManager.default.fileExists(atPath: fileURL.path),
              let data = try? Data(contentsOf: fileURL) else {
            return false
        }

        let count = importBackup(from: data, modelContext: modelContext, restorePreferences: true)
        return count > 0
    }

    @discardableResult
    static func importBackup(
        from data: Data,
        modelContext: ModelContext,
        restorePreferences: Bool = false
    ) -> Int {
        let decoder = JSONDecoder()
        if let payload = try? decoder.decode(BackupPayload.self, from: data) {
            if restorePreferences {
                let defaults = UserDefaults.standard
                defaults.set(payload.preferences.weekStartDay, forKey: "weekStartDay")
                defaults.set(payload.preferences.defaultHabitType, forKey: "defaultHabitType")
                defaults.set(payload.preferences.hapticsEnabled, forKey: "hapticsEnabled")
                defaults.set(payload.preferences.dailyReminderEnabled, forKey: "dailyReminderEnabled")
                defaults.set(payload.preferences.dailyReminderHour, forKey: "dailyReminderHour")
                defaults.set(payload.preferences.dailyReminderMinute, forKey: "dailyReminderMinute")
                if let method = payload.preferences.checkInMethod {
                    defaults.set(method, forKey: "checkInMethod")
                }
                if let chosen = payload.preferences.hasChosenCheckInMethod {
                    defaults.set(chosen, forKey: "hasChosenCheckInMethod")
                }
                if !payload.profile.displayName.isEmpty {
                    defaults.set(payload.profile.displayName, forKey: "displayName")
                }
                if !payload.profile.friendCode.isEmpty {
                    defaults.set(payload.profile.friendCode, forKey: "friendCode")
                }
                for (moodKey, emoji) in payload.moods where !emoji.isEmpty {
                    defaults.set(emoji, forKey: "mood_\(moodKey)")
                }
            }
            let imported = insertHabitPayloads(payload.habits, modelContext: modelContext)
            try? modelContext.save()
            save(modelContext: modelContext)
            return imported
        }

        // Legacy array format fallback
        guard let legacyArray = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return 0
        }

        var legacyPayloads: [HabitPayload] = []
        for (index, item) in legacyArray.enumerated() {
            guard let title = item["title"] as? String,
                  let typeStr = item["type"] as? String else { continue }
            let idStr = (item["id"] as? String) ?? UUID().uuidString
            let scheduleDays = item["scheduleDays"] as? [Int] ?? []
            var logPayloads: [HabitLogPayload] = []
            if let logsData = item["logs"] as? [[String: Any]] {
                for logDict in logsData {
                    guard let dateStr = logDict["date"] as? String else { continue }
                    logPayloads.append(
                        HabitLogPayload(
                            id: logDict["id"] as? String,
                            date: dateStr,
                            isCompleted: logDict["isCompleted"] as? Bool ?? false,
                            isSlip: logDict["isSlip"] as? Bool ?? false,
                            isSkipped: logDict["isSkipped"] as? Bool,
                            progressValue: logDict["progressValue"] as? Int,
                            memo: logDict["memo"] as? String
                        )
                    )
                }
            }
            legacyPayloads.append(
                HabitPayload(
                    id: idStr,
                    title: title,
                    description: nil,
                    customIcon: nil,
                    groupName: nil,
                    tags: nil,
                    type: typeStr,
                    goalPeriodType: nil,
                    goalPeriodDays: nil,
                    targetValue: nil,
                    unit: nil,
                    taskDaysMode: nil,
                    scheduleDays: scheduleDays,
                    taskFrequencyCount: nil,
                    monthDays: nil,
                    timeRange: nil,
                    reminderHour: nil,
                    reminderMinute: nil,
                    reminderTimes: nil,
                    reminderSoundName: nil,
                    memoAfterCompletion: nil,
                    chartType: nil,
                    termDays: nil,
                    startDateString: nil,
                    endDateString: nil,
                    isArchived: item["isArchived"] as? Bool ?? false,
                    createdAt: ISO8601DateFormatter().string(from: .now),
                    sortOrder: index,
                    logs: logPayloads
                )
            )
        }

        let imported = insertHabitPayloads(legacyPayloads, modelContext: modelContext)
        try? modelContext.save()
        save(modelContext: modelContext)
        return imported
    }

    static func clearBackupFile(modelContext: ModelContext) {
        try? FileManager.default.removeItem(at: fileURL)
        save(modelContext: modelContext)
    }

    // MARK: - Helpers

    private static func insertHabitPayloads(_ payloads: [HabitPayload], modelContext: ModelContext) -> Int {
        let existingHabits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        var existingById = Dictionary(uniqueKeysWithValues: existingHabits.map { ($0.id, $0) })

        var importedCount = 0

        for item in payloads {
            let habitUUID = UUID(uuidString: item.id) ?? UUID()
            let type = HabitType(rawValue: item.type) ?? .build
            let reminderStorage = item.reminderTimes?.joined(separator: ",")
            let parsedReminders = HabitReminderTime.parseList(
                storage: reminderStorage,
                fallbackHour: item.reminderHour,
                fallbackMinute: item.reminderMinute
            )
            let createdDate = DayKey.timestamp(from: item.createdAt) ?? .now
            let parsedStart = item.startDateString.flatMap { DayKey.date(from: $0) }
            let parsedEnd = item.endDateString.flatMap { DayKey.date(from: $0) }
            let resolvedMode = item.taskDaysMode ?? (item.scheduleDays.isEmpty ? "everyday" : "weekdays")

            let targetHabit: Habit
            if let existing = existingById[habitUUID] {
                existing.title = item.title
                existing.habitDescription = item.description ?? ""
                existing.customIcon = item.customIcon ?? ""
                existing.groupName = item.groupName ?? "General"
                existing.tags = item.tags?.values ?? []
                existing.type = type
                existing.goalPeriodType = item.goalPeriodType ?? "day"
                existing.goalPeriodDays = max(1, item.goalPeriodDays ?? 1)
                existing.targetValue = max(1, item.targetValue ?? 1)
                existing.unit = item.unit ?? "times"
                existing.taskDaysMode = resolvedMode
                existing.scheduleDays = item.scheduleDays
                existing.taskFrequencyCount = max(1, item.taskFrequencyCount ?? 1)
                existing.monthDays = item.monthDays ?? []
                existing.timeRange = item.timeRange ?? "anytime"
                existing.reminderTimes = parsedReminders
                existing.reminderSoundName = item.reminderSoundName ?? "Default"
                existing.memoAfterCompletion = item.memoAfterCompletion ?? false
                existing.chartType = item.chartType ?? "bar"
                existing.termDays = max(0, item.termDays ?? 0)
                existing.startDate = parsedStart
                existing.endDate = parsedEnd
                existing.isArchived = item.isArchived
                existing.sortOrder = item.sortOrder
                targetHabit = existing
            } else {
                let inserted = Habit(
                    id: habitUUID,
                    title: item.title,
                    habitDescription: item.description ?? "",
                    customIcon: item.customIcon ?? "",
                    groupName: item.groupName ?? "General",
                    tags: item.tags?.values ?? [],
                    type: type,
                    goalPeriodType: item.goalPeriodType ?? "day",
                    goalPeriodDays: item.goalPeriodDays ?? 1,
                    targetValue: item.targetValue ?? 1,
                    unit: item.unit ?? "times",
                    taskDaysMode: resolvedMode,
                    scheduleDays: item.scheduleDays,
                    taskFrequencyCount: item.taskFrequencyCount ?? 1,
                    monthDays: item.monthDays ?? [],
                    timeRange: item.timeRange ?? "anytime",
                    reminderTime: parsedReminders.first?.date,
                    reminderTimes: parsedReminders,
                    reminderSoundName: item.reminderSoundName ?? "Default",
                    memoAfterCompletion: item.memoAfterCompletion ?? false,
                    chartType: item.chartType ?? "bar",
                    termDays: item.termDays ?? 0,
                    startDate: parsedStart,
                    endDate: parsedEnd,
                    isArchived: item.isArchived,
                    createdAt: createdDate,
                    sortOrder: item.sortOrder
                )
                modelContext.insert(inserted)
                existingById[habitUUID] = inserted
                targetHabit = inserted
            }
            importedCount += 1

            for logItem in item.logs {
                let parsedDate: Date? = DayKey.date(from: logItem.date)
                    ?? DayKey.timestamp(from: logItem.date)
                guard let date = parsedDate else { continue }
                let day = Calendar.current.startOfDay(for: date)
                if let existingLog = targetHabit.logs.first(where: { Calendar.current.isDate($0.date, inSameDayAs: day) }) {
                    existingLog.isCompleted = logItem.isCompleted
                    existingLog.isSlip = logItem.isSlip
                    existingLog.isSkipped = logItem.isSkipped ?? false
                    existingLog.progressValue = logItem.progressValue ?? 0
                    existingLog.memo = logItem.memo ?? ""
                } else {
                    let logUUID = logItem.id.flatMap(UUID.init(uuidString:)) ?? UUID()
                    let newLog = HabitLog(
                        id: logUUID,
                        date: day,
                        isCompleted: logItem.isCompleted,
                        isSlip: logItem.isSlip,
                        isSkipped: logItem.isSkipped ?? false,
                        progressValue: logItem.progressValue ?? 0,
                        memo: logItem.memo ?? "",
                        habit: targetHabit
                    )
                    modelContext.insert(newLog)
                }
            }
        }

        return importedCount
    }
}
