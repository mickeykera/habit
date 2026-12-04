import Foundation
import SwiftData

// MARK: - HabitType

enum HabitType: String, Codable, CaseIterable, Sendable {
    case build
    case quit

    var displayName: String {
        switch self {
        case .build: "Build"
        case .quit: "Quit"
        }
    }
}

// MARK: - HabitReminderTime

struct HabitReminderTime: Hashable, Comparable, Identifiable, Sendable {
    let hour: Int
    let minute: Int

    var id: String { storageKey }

    var storageKey: String {
        String(format: "%02d:%02d", hour, minute)
    }

    var date: Date {
        var components = DateComponents()
        components.hour = hour
        components.minute = minute
        return Calendar.current.date(from: components) ?? .now
    }

    var formattedDisplay: String {
        let formatter = DateFormatter()
        formatter.timeStyle = .short
        formatter.dateStyle = .none
        return formatter.string(from: date)
    }

    static func < (lhs: HabitReminderTime, rhs: HabitReminderTime) -> Bool {
        lhs.hour != rhs.hour ? lhs.hour < rhs.hour : lhs.minute < rhs.minute
    }

    static func from(date: Date) -> HabitReminderTime {
        let comps = Calendar.current.dateComponents([.hour, .minute], from: date)
        return HabitReminderTime(hour: comps.hour ?? 9, minute: comps.minute ?? 0)
    }

    static func parseList(storage: String?, fallbackHour: Int? = nil, fallbackMinute: Int? = nil) -> [HabitReminderTime] {
        var unique = Set<HabitReminderTime>()
        if let storage, !storage.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            for token in storage.split(separator: ",") {
                let parts = token.trimmingCharacters(in: .whitespaces).split(separator: ":")
                if parts.count == 2,
                   let h = Int(parts[0]), (0...23).contains(h),
                   let m = Int(parts[1]), (0...59).contains(m) {
                    unique.insert(HabitReminderTime(hour: h, minute: m))
                }
            }
        }
        if unique.isEmpty, let h = fallbackHour, let m = fallbackMinute,
           (0...23).contains(h), (0...59).contains(m) {
            unique.insert(HabitReminderTime(hour: h, minute: m))
        }
        return unique.sorted()
    }

    static func serialize(_ times: [HabitReminderTime]) -> String {
        Set(times).sorted().map(\.storageKey).joined(separator: ",")
    }
}

// MARK: - Habit

@Model
final class Habit {
    @Attribute(.unique) var id: UUID
    var title: String

    /// Stored as rawValue string for SwiftData compatibility.
    var typeRawValue: String

    /// Days of the week when this habit is scheduled.
    /// 0 = Sunday … 6 = Saturday. Empty means daily.
    var scheduleDays: [Int]

    var reminderTime: Date?
    var reminderTimesStorage: String = ""
    var isArchived: Bool
    var createdAt: Date
    var sortOrder: Int

    @Relationship(deleteRule: .cascade, inverse: \HabitLog.habit)
    var logs: [HabitLog]

    // MARK: Computed

    var reminderTimes: [HabitReminderTime] {
        get {
            var parsed = HabitReminderTime.parseList(storage: reminderTimesStorage)
            if parsed.isEmpty, let legacy = reminderTime {
                parsed = [HabitReminderTime.from(date: legacy)]
            }
            return parsed
        }
        set {
            let sorted = Set(newValue).sorted()
            reminderTimesStorage = HabitReminderTime.serialize(sorted)
            reminderTime = sorted.first?.date
        }
    }

    var type: HabitType {
        get { HabitType(rawValue: typeRawValue) ?? .build }
        set { typeRawValue = newValue.rawValue }
    }

    var iconName: String {
        let t = title.lowercased()
        if t.contains("read") || t.contains("book") { return "book.fill" }
        if t.contains("water") || t.contains("drink") || t.contains("hydrat") { return "drop.fill" }
        if t.contains("run") || t.contains("walk") || t.contains("gym") || t.contains("workout") || t.contains("exercise") { return "figure.run" }
        if t.contains("sleep") || t.contains("bed") { return "bed.double.fill" }
        if t.contains("meditat") || t.contains("mind") || t.contains("breath") { return "brain.head.profile" }
        if t.contains("code") || t.contains("dev") || t.contains("program") { return "laptopcomputer" }
        if t.contains("write") || t.contains("journal") || t.contains("diary") { return "pencil.line" }
        if t.contains("caffeine") || t.contains("coffee") || t.contains("tea") { return "cup.and.saucer.fill" }
        if t.contains("smoke") || t.contains("vape") || t.contains("nicotine") { return "wind" }
        if t.contains("screen") || t.contains("phone") { return "iphone.slash" }
        if type == .quit { return "leaf.fill" }
        return "star.fill"
    }

    /// Whether this habit is scheduled on a given weekday (1=Sunday…7=Saturday
    /// from Calendar, mapped to 0=Sunday…6=Saturday).
    func isScheduled(on weekday: Int) -> Bool {
        guard !scheduleDays.isEmpty else { return true } // empty = daily
        // Calendar.component(.weekday) returns 1-based (1=Sun), convert to 0-based.
        let zeroBased = weekday - 1
        return scheduleDays.contains(zeroBased)
    }

    // MARK: Init

    init(
        id: UUID = UUID(),
        title: String,
        type: HabitType = .build,
        scheduleDays: [Int] = [],
        reminderTime: Date? = nil,
        reminderTimes: [HabitReminderTime] = [],
        isArchived: Bool = false,
        createdAt: Date = .now,
        sortOrder: Int = 0,
        logs: [HabitLog] = []
    ) {
        self.id = id
        self.title = title
        self.typeRawValue = type.rawValue
        self.scheduleDays = scheduleDays
        let resolvedTimes = !reminderTimes.isEmpty
            ? Set(reminderTimes).sorted()
            : (reminderTime.map { [HabitReminderTime.from(date: $0)] } ?? [])
        self.reminderTime = resolvedTimes.first?.date ?? reminderTime
        self.reminderTimesStorage = HabitReminderTime.serialize(resolvedTimes)
        self.isArchived = isArchived
        self.createdAt = createdAt
        self.sortOrder = sortOrder
        self.logs = logs
    }
}
