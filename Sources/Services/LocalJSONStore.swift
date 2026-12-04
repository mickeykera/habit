import Foundation
import SwiftData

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
    }

    struct HabitPayload: Codable, Sendable {
        let id: String
        let title: String
        let type: String
        let scheduleDays: [Int]
        let reminderHour: Int?
        let reminderMinute: Int?
        let reminderTimes: [String]?
        let isArchived: Bool
        let createdAt: String
        let sortOrder: Int
        let logs: [HabitLogPayload]
    }

    struct HabitLogPayload: Codable, Sendable {
        let id: String?
        let date: String
        let isCompleted: Bool
        let isSlip: Bool
    }

    // MARK: - Save & Load

    static func save(modelContext: ModelContext) {
        let descriptor = FetchDescriptor<Habit>(sortBy: [SortDescriptor(\Habit.sortOrder)])
        let habits = (try? modelContext.fetch(descriptor)) ?? []

        let defaults = UserDefaults.standard
        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd"
        dateFormatter.timeZone = .current

        let isoFormatter = ISO8601DateFormatter()
        isoFormatter.formatOptions = [.withInternetDateTime]

        let calendar = Calendar.current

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
                        date: dateFormatter.string(from: log.date),
                        isCompleted: log.isCompleted,
                        isSlip: log.isSlip
                    )
                }

            return HabitPayload(
                id: habit.id.uuidString,
                title: habit.title,
                type: habit.typeRawValue,
                scheduleDays: habit.scheduleDays,
                reminderHour: rHour,
                reminderMinute: rMin,
                reminderTimes: rTimes,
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
                dailyReminderMinute: defaults.object(forKey: "dailyReminderMinute") as? Int ?? 0
            ),
            moods: [:],
            habits: habitPayloads
        )

        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        guard let data = try? encoder.encode(payload) else { return }
        try? data.write(to: fileURL, options: [.atomic])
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
                if !payload.profile.displayName.isEmpty {
                    defaults.set(payload.profile.displayName, forKey: "displayName")
                }
                if !payload.profile.friendCode.isEmpty {
                    defaults.set(payload.profile.friendCode, forKey: "friendCode")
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
                            isSlip: logDict["isSlip"] as? Bool ?? false
                        )
                    )
                }
            }
            legacyPayloads.append(
                HabitPayload(
                    id: idStr,
                    title: title,
                    type: typeStr,
                    scheduleDays: scheduleDays,
                    reminderHour: nil,
                    reminderMinute: nil,
                    reminderTimes: nil,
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

        let shortFormatter = DateFormatter()
        shortFormatter.dateFormat = "yyyy-MM-dd"
        shortFormatter.timeZone = .current
        let isoFormatter = ISO8601DateFormatter()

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
            let createdDate = isoFormatter.date(from: item.createdAt) ?? .now

            let targetHabit: Habit
            if let existing = existingById[habitUUID] {
                existing.title = item.title
                existing.type = type
                existing.scheduleDays = item.scheduleDays
                existing.reminderTimes = parsedReminders
                existing.isArchived = item.isArchived
                existing.sortOrder = item.sortOrder
                targetHabit = existing
            } else {
                let inserted = Habit(
                    id: habitUUID,
                    title: item.title,
                    type: type,
                    scheduleDays: item.scheduleDays,
                    reminderTime: parsedReminders.first?.date,
                    reminderTimes: parsedReminders,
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
                let parsedDate: Date? = shortFormatter.date(from: logItem.date)
                    ?? isoFormatter.date(from: logItem.date)
                guard let date = parsedDate else { continue }
                let day = Calendar.current.startOfDay(for: date)
                if let existingLog = targetHabit.logs.first(where: { Calendar.current.isDate($0.date, inSameDayAs: day) }) {
                    existingLog.isCompleted = logItem.isCompleted
                    existingLog.isSlip = logItem.isSlip
                } else {
                    let logUUID = logItem.id.flatMap(UUID.init(uuidString:)) ?? UUID()
                    let newLog = HabitLog(
                        id: logUUID,
                        date: day,
                        isCompleted: logItem.isCompleted,
                        isSlip: logItem.isSlip,
                        habit: targetHabit
                    )
                    modelContext.insert(newLog)
                }
            }
        }

        return importedCount
    }
}
