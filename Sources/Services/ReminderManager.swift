import Foundation
import SwiftData
@preconcurrency import UserNotifications

/// Centralized local notification scheduler for per-habit reminders and the daily check-in reminder.
@MainActor
enum ReminderManager {

    private static let dailyReminderID = "dailyReminder"

    // MARK: - Permissions

    static func requestPermission() async -> Bool {
        let center = UNUserNotificationCenter.current()
        return (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    // MARK: - Per-Habit Reminders

    /// When a habit's reminders fire. Repeating triggers can't have an end date, so a habit that
    /// ends soon gets one trigger per remaining day instead (refreshed whenever the app opens).
    private static func reminderDays(for habit: Habit) -> (days: [(key: String, match: DateComponents)], repeats: Bool) {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        if let endDate = habit.endDate {
            let end = calendar.startOfDay(for: endDate)
            let remaining = calendar.dateComponents([.day], from: today, to: end).day ?? 0
            if remaining < 0 { return ([], false) }
            if remaining < 14 {
                let days = (0...remaining)
                    .compactMap { calendar.date(byAdding: .day, value: $0, to: today) }
                    .filter { habit.isScheduled(on: $0) }
                    .map { (key: DayKey.string(from: $0), match: calendar.dateComponents([.year, .month, .day], from: $0)) }
                return (days, false)
            }
        }

        switch habit.taskDaysMode {
        case "month_days" where !habit.monthDays.isEmpty:
            return (habit.monthDays.map { (key: "month\($0)", match: DateComponents(day: $0)) }, true)
        case "everyday", "times_per_week", "month_days":
            return ([(key: "daily", match: DateComponents())], true)
        default:
            let weekdays = habit.scheduleDays
            if weekdays.isEmpty || weekdays.count == 7 {
                return ([(key: "daily", match: DateComponents())], true)
            }
            // 1 = Sunday ... 7 = Saturday
            return (weekdays.map { (key: "\($0)", match: DateComponents(weekday: $0 + 1)) }, true)
        }
    }

    static func scheduleNotifications(for habit: Habit) {
        let habitID = habit.id
        let title = habit.title
        let isArchived = habit.isArchived
        let times = habit.reminderTimes
        let isSilent = habit.reminderSoundName.lowercased() == "silent"
        let schedule = reminderDays(for: habit)

        Task {
            await removeNotificationsAsync(for: habitID)
            guard !isArchived, !times.isEmpty, !schedule.days.isEmpty else { return }
            guard await requestPermission() else { return }

            let center = UNUserNotificationCenter.current()
            for slot in times {
                let slotKey = String(format: "%02d%02d", slot.hour, slot.minute)
                let content = UNMutableNotificationContent()
                content.title = "HabitTracker"
                content.body = "Time for: \(title)"
                content.sound = isSilent ? nil : .default

                for day in schedule.days {
                    var match = day.match
                    match.hour = slot.hour
                    match.minute = slot.minute
                    let request = UNNotificationRequest(
                        identifier: "\(habitID.uuidString)-\(day.key)-\(slotKey)",
                        content: content,
                        trigger: UNCalendarNotificationTrigger(dateMatching: match, repeats: schedule.repeats)
                    )
                    try? await center.add(request)
                }
            }
        }
    }

    static func removeNotifications(for habitID: UUID) {
        Task {
            await removeNotificationsAsync(for: habitID)
        }
    }

    private nonisolated static func removeNotificationsAsync(for habitID: UUID) async {
        let center = UNUserNotificationCenter.current()
        let prefix = "\(habitID.uuidString)-"
        await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
            center.getPendingNotificationRequests { requests in
                let matching = requests.map(\.identifier).filter { $0.hasPrefix(prefix) }
                if !matching.isEmpty {
                    center.removePendingNotificationRequests(withIdentifiers: matching)
                }
                continuation.resume()
            }
        }
    }

    static func removeAllHabitNotifications(for habits: [Habit]) {
        for habit in habits {
            removeNotifications(for: habit.id)
        }
    }

    // MARK: - Daily Check-in Reminder

    static func scheduleDailyReminder(hour: Int, minute: Int) {
        cancelDailyReminder()
        Task {
            guard await requestPermission() else { return }
            let center = UNUserNotificationCenter.current()

            var components = DateComponents()
            components.hour = hour
            components.minute = minute

            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
            let content = UNMutableNotificationContent()
            content.title = "HabitTracker"
            content.body = "Don't forget to check your habits today!"
            content.sound = .default

            let request = UNNotificationRequest(identifier: dailyReminderID, content: content, trigger: trigger)
            try? await center.add(request)
        }
    }

    static func cancelDailyReminder() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [dailyReminderID])
    }

    // MARK: - Reschedule All

    static func rescheduleAll(modelContext: ModelContext) {
        let habits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        for habit in habits {
            scheduleNotifications(for: habit)
        }

        let defaults = UserDefaults.standard
        if defaults.bool(forKey: "dailyReminderEnabled") {
            let hour = defaults.object(forKey: "dailyReminderHour") as? Int ?? 9
            let minute = defaults.object(forKey: "dailyReminderMinute") as? Int ?? 0
            scheduleDailyReminder(hour: hour, minute: minute)
        } else {
            cancelDailyReminder()
        }
    }
}
