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
    var habitDescription: String = ""
    var customIcon: String = ""
    var groupName: String = "General"
    var tagsStorage: String = ""

    /// Stored as rawValue string for SwiftData compatibility.
    var typeRawValue: String

    var goalPeriodType: String = "day"
    var goalPeriodDays: Int = 1
    var targetValue: Int = 1
    var unit: String = "times"
    var taskDaysMode: String = "everyday"

    /// Days of the week when this habit is scheduled.
    /// 0 = Sunday … 6 = Saturday. Empty means daily.
    var scheduleDays: [Int]
    var taskFrequencyCount: Int = 1
    var monthDaysStorage: String = ""
    var timeRange: String = "anytime"

    var reminderTime: Date?
    var reminderTimesStorage: String = ""
    var reminderSoundName: String = "Default"
    var memoAfterCompletion: Bool = false
    var chartType: String = "bar"
    var termDays: Int = 0
    var startDate: Date?
    var endDate: Date?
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

    var customEmoji: String? {
        let code = HabitIconCode.icon(customIcon)
        guard code.hasPrefix("emoji:") else { return nil }
        let val = String(code.dropFirst("emoji:".count))
        return val.isEmpty ? nil : val
    }

    var iconName: String {
        if let symbol = HabitPreset.symbol(for: customIcon) {
            return symbol
        }
        let t = title.lowercased()
        if t.contains("water") || t.contains("hydrat") || t.contains("h2o") { return "drop.fill" }
        if t.contains("library") { return "books.vertical.fill" }
        if t.contains("read") || t.contains("book") || t.contains("novel") { return "book.fill" }
        if t.contains("church") || t.contains("mass") || t.contains("chapel") || t.contains("worship") { return "building.columns.fill" }
        if t.contains("pray") || t.contains("bible") || t.contains("quran") || t.contains("faith") { return "sparkles" }
        if t.contains("study") || t.contains("school") || t.contains("learn") || t.contains("homework") || t.contains("exam") { return "graduationcap.fill" }
        if t.contains("run") || t.contains("jog") || t.contains("cardio") { return "figure.run" }
        if t.contains("walk") || t.contains("step") || t.contains("hike") { return "figure.walk" }
        if t.contains("gym") || t.contains("workout") || t.contains("exercise") || t.contains("lift") || t.contains("fitness") { return "dumbbell.fill" }
        if t.contains("bike") || t.contains("cycl") { return "bicycle" }
        if t.contains("swim") { return "figure.pool.swim" }
        if t.contains("yoga") || t.contains("stretch") || t.contains("meditat") || t.contains("mind") || t.contains("breath") { return "figure.mind.and.body" }
        if t.contains("sleep") || t.contains("bed") || t.contains("nap") { return "bed.double.fill" }
        if t.contains("wake") || t.contains("morning") { return "sunrise.fill" }
        if t.contains("smoke") || t.contains("vape") || t.contains("nicotine") { return "lungs.fill" }
        if t.contains("alcohol") || t.contains("beer") || t.contains("wine") || t.contains("sober") { return "wineglass" }
        if t.contains("sugar") || t.contains("junk") || t.contains("soda") || t.contains("candy") { return "fork.knife" }
        if t.contains("caffeine") || t.contains("coffee") || t.contains("tea") { return "cup.and.saucer.fill" }
        if t.contains("drink") { return "drop.fill" }
        if t.contains("screen") || t.contains("phone") || t.contains("scroll") || t.contains("social") { return "iphone.slash" }
        if t.contains("game") || t.contains("gaming") { return "gamecontroller.fill" }
        if t.contains("eat") || t.contains("diet") || t.contains("salad") || t.contains("meal") || t.contains("cook") { return "fork.knife" }
        if t.contains("vitamin") || t.contains("med") || t.contains("pill") { return "pills.fill" }
        if t.contains("code") || t.contains("dev") || t.contains("program") { return "laptopcomputer" }
        if t.contains("write") || t.contains("journal") || t.contains("diary") { return "pencil.line" }
        if t.contains("work") || t.contains("focus") || t.contains("plan") { return "briefcase.fill" }
        if t.contains("clean") || t.contains("tidy") || t.contains("laundry") || t.contains("brush") || t.contains("teeth") { return "sparkles" }
        if t.contains("save") || t.contains("money") || t.contains("budget") || t.contains("spend") { return "banknote.fill" }
        if t.contains("music") || t.contains("guitar") || t.contains("piano") { return "music.note" }
        if t.contains("art") || t.contains("draw") || t.contains("paint") { return "paintbrush.fill" }
        if t.contains("family") || t.contains("friend") || t.contains("call") { return "person.2.fill" }
        if type == .quit { return "hand.raised.fill" }
        return "star.fill"
    }

    var tags: [String] {
        get {
            tagsStorage
                .split(separator: ",")
                .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                .filter { !$0.isEmpty }
        }
        set {
            var seen = Set<String>()
            let cleaned = newValue.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty && seen.insert($0).inserted }
            tagsStorage = cleaned.joined(separator: ",")
        }
    }

    var monthDays: [Int] {
        get {
            monthDaysStorage
                .split(separator: ",")
                .compactMap { Int($0.trimmingCharacters(in: .whitespaces)) }
                .filter { (1...31).contains($0) }
                .sorted()
        }
        set {
            let unique = Set(newValue.filter { (1...31).contains($0) }).sorted()
            monthDaysStorage = unique.map(String.init).joined(separator: ",")
        }
    }

    func isScheduled(on date: Date) -> Bool { schedule.includes(date) }

    /// The days this habit is planned for, read once so that many dates can be checked quickly.
    var schedule: HabitSchedule {
        let calendar = Calendar.current
        let anyWeekday = ["everyday", "times_per_week", "month_days"].contains(taskDaysMode)
        return HabitSchedule(
            start: startDate.map { calendar.startOfDay(for: $0) },
            end: endDate.map { calendar.startOfDay(for: $0) },
            weekdays: anyWeekday ? [] : Set(scheduleDays),
            monthDays: taskDaysMode == "month_days" ? Set(monthDays) : []
        )
    }

    /// Whether this habit is scheduled on a given weekday (1=Sunday…7=Saturday
    /// from Calendar, mapped to 0=Sunday…6=Saturday).
    func isScheduled(on weekday: Int) -> Bool {
        if taskDaysMode == "everyday" || taskDaysMode == "times_per_week" || taskDaysMode == "month_days" {
            return true
        }
        guard !scheduleDays.isEmpty else { return true } // empty = daily
        // Calendar.component(.weekday) returns 1-based (1=Sun), convert to 0-based.
        let zeroBased = weekday - 1
        return scheduleDays.contains(zeroBased)
    }

    // MARK: Init

    init(
        id: UUID = UUID(),
        title: String,
        habitDescription: String = "",
        customIcon: String = "",
        groupName: String = "General",
        tags: [String] = [],
        type: HabitType = .build,
        goalPeriodType: String = "day",
        goalPeriodDays: Int = 1,
        targetValue: Int = 1,
        unit: String = "times",
        taskDaysMode: String = "everyday",
        scheduleDays: [Int] = [],
        taskFrequencyCount: Int = 1,
        monthDays: [Int] = [],
        timeRange: String = "anytime",
        reminderTime: Date? = nil,
        reminderTimes: [HabitReminderTime] = [],
        reminderSoundName: String = "Default",
        memoAfterCompletion: Bool = false,
        chartType: String = "bar",
        termDays: Int = 0,
        startDate: Date? = nil,
        endDate: Date? = nil,
        isArchived: Bool = false,
        createdAt: Date = .now,
        sortOrder: Int = 0,
        logs: [HabitLog] = []
    ) {
        self.id = id
        self.title = title
        self.habitDescription = habitDescription
        self.customIcon = customIcon
        self.groupName = groupName
        self.tagsStorage = tags.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }.joined(separator: ",")
        self.typeRawValue = type.rawValue
        self.goalPeriodType = goalPeriodType
        self.goalPeriodDays = max(1, goalPeriodDays)
        self.targetValue = max(1, targetValue)
        self.unit = unit
        self.taskDaysMode = taskDaysMode
        self.scheduleDays = scheduleDays
        self.taskFrequencyCount = max(1, taskFrequencyCount)
        self.monthDaysStorage = Set(monthDays.filter { (1...31).contains($0) }).sorted().map(String.init).joined(separator: ",")
        self.timeRange = timeRange
        let resolvedTimes = !reminderTimes.isEmpty
            ? Set(reminderTimes).sorted()
            : (reminderTime.map { [HabitReminderTime.from(date: $0)] } ?? [])
        self.reminderTime = resolvedTimes.first?.date ?? reminderTime
        self.reminderTimesStorage = HabitReminderTime.serialize(resolvedTimes)
        self.reminderSoundName = reminderSoundName
        self.memoAfterCompletion = memoAfterCompletion
        self.chartType = chartType
        self.termDays = max(0, termDays)
        self.startDate = startDate
        self.endDate = endDate
        self.isArchived = isArchived
        self.createdAt = createdAt
        self.sortOrder = sortOrder
        self.logs = logs
    }
}

/// Weekdays are 0 = Sunday to 6 = Saturday. An empty set allows every day.
struct HabitSchedule {
    let start: Date?
    let end: Date?
    let weekdays: Set<Int>
    let monthDays: Set<Int>

    func includes(_ date: Date) -> Bool {
        let calendar = Calendar.current
        let day = calendar.startOfDay(for: date)
        if let start, day < start { return false }
        if let end, day > end { return false }
        return (weekdays.isEmpty || weekdays.contains(calendar.component(.weekday, from: day) - 1))
            && (monthDays.isEmpty || monthDays.contains(calendar.component(.day, from: day)))
    }
}
