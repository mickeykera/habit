import Foundation
import SwiftData
import UserNotifications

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
        let reminderTime = habit.reminderTime

        removeNotifications(for: habitID)
        guard !isArchived, let reminderTime else { return }

        let calendar = Calendar.current
        let hour = calendar.component(.hour, from: reminderTime)
        let minute = calendar.component(.minute, from: reminderTime)
        let daysToSchedule = scheduleDays.isEmpty ? Array(0..<7) : scheduleDays

        Task {
            guard await requestPermission() else { return }
            let center = UNUserNotificationCenter.current()

            for day in daysToSchedule {
                var dateComponents = DateComponents()
                dateComponents.weekday = day + 1 // 1 = Sunday ... 7 = Saturday
                dateComponents.hour = hour
                dateComponents.minute = minute

                let trigger = UNCalendarNotificationTrigger(
                    dateMatching: dateComponents,
                    repeats: true
                )

                let content = UNMutableNotificationContent()
                content.title = "HabitTracker"
                content.body = "Time for: \(title)"
                content.sound = .default

                let request = UNNotificationRequest(
                    identifier: "\(habitID.uuidString)-\(day)",
                    content: content,
                    trigger: trigger
                )
                try? await center.add(request)
            }
        }
    }

    static func removeNotifications(for habitID: UUID) {
        let center = UNUserNotificationCenter.current()
        let ids = (0..<7).map { "\(habitID.uuidString)-\($0)" }
        center.removePendingNotificationRequests(withIdentifiers: ids)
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
