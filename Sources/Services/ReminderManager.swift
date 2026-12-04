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

    static func scheduleNotifications(for habit: Habit) {
        let habitID = habit.id
        let title = habit.title
        let scheduleDays = habit.scheduleDays
        let isArchived = habit.isArchived
        let times = habit.reminderTimes
        let isSilent = habit.reminderSoundName.lowercased() == "silent"

        Task {
            await removeNotificationsAsync(for: habitID)
            guard !isArchived, !times.isEmpty else { return }
            guard await requestPermission() else { return }

            let center = UNUserNotificationCenter.current()
            let isEveryDay = scheduleDays.isEmpty || scheduleDays.count == 7

            for slot in times {
                let slotKey = String(format: "%02d%02d", slot.hour, slot.minute)
                let content = UNMutableNotificationContent()
                content.title = "HabitTracker"
                content.body = "Time for: \(title)"
                content.sound = isSilent ? nil : .default

                if isEveryDay {
                    var dateComponents = DateComponents()
                    dateComponents.hour = slot.hour
                    dateComponents.minute = slot.minute

                    let trigger = UNCalendarNotificationTrigger(
                        dateMatching: dateComponents,
                        repeats: true
                    )
                    let request = UNNotificationRequest(
                        identifier: "\(habitID.uuidString)-daily-\(slotKey)",
                        content: content,
                        trigger: trigger
                    )
                    try? await center.add(request)
                } else {
                    for day in scheduleDays {
                        var dateComponents = DateComponents()
                        dateComponents.weekday = day + 1 // 1 = Sunday ... 7 = Saturday
                        dateComponents.hour = slot.hour
                        dateComponents.minute = slot.minute

                        let trigger = UNCalendarNotificationTrigger(
                            dateMatching: dateComponents,
                            repeats: true
                        )
                        let request = UNNotificationRequest(
                            identifier: "\(habitID.uuidString)-\(day)-\(slotKey)",
                            content: content,
                            trigger: trigger
                        )
                        try? await center.add(request)
                    }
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
