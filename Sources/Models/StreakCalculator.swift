import Foundation

struct HabitMilestone: Identifiable, Sendable {
    let id: String
    let title: String
    let subtitle: String
    let isUnlocked: Bool
}

enum StreakCalculator: Sendable {
    /// Calculate the current streak for a habit as of a given date.
    ///
    /// - **Build** habits: count consecutive scheduled days backward from `date`
    ///   where a completed log exists. If today is scheduled and not yet completed,
    ///   the existing streak from the prior scheduled day is preserved (completing
    ///   today advances the streak). If a prior scheduled day was missed, the streak is 0.
    /// - **Quit** habits: count consecutive scheduled days backward from `date`
    ///   where no slip was logged (a missing log counts as clean/stayed clean).
    ///   A slip immediately resets the streak to 0.
    static func currentStreak(
        for habit: Habit,
        asOf date: Date,
        logs: [HabitLog]
    ) -> Int {
        let calendar = Calendar.current

        // Index logs by start-of-day for O(1) lookups.
        var logsByDate: [Date: HabitLog] = [:]
        for log in logs {
            let day = calendar.startOfDay(for: log.date)
            logsByDate[day] = log
        }

        var streak = 0
        var currentDate = calendar.startOfDay(for: date)
        let isEvaluatingToday = calendar.isDateInToday(currentDate)

        let createdDay = calendar.startOfDay(for: habit.createdAt)
        let earliestLogDay = logs.map { calendar.startOfDay(for: $0.date) }.min()
        let quitStartDay = min(createdDay, earliestLogDay ?? createdDay)

        // For build habits, today is in progress: an incomplete status today does not wipe
        // yesterday's established streak yet.
        var allowIncompleteToday = isEvaluatingToday

        for _ in 0..<1000 {
            if habit.type == .quit && currentDate < quitStartDay {
                return streak
            }

            if habit.isScheduled(on: currentDate) {
                let log = logsByDate[currentDate]

                switch habit.type {
                case .build:
                    if log?.isCompleted == true {
                        streak += 1
                        allowIncompleteToday = false
                    } else if log?.isSkipped == true {
                        // Skipped day preserves streak without breaking
                        allowIncompleteToday = false
                    } else if allowIncompleteToday {
                        // Today is still underway; examine prior scheduled days without breaking yet
                        allowIncompleteToday = false
                    } else {
                        // A past scheduled day was missed — streak stops here
                        return streak
                    }

                case .quit:
                    if log?.isSlip == true {
                        // Logged a slip — streak breaks immediately
                        return streak
                    } else {
                        // Stayed clean (or default clean)
                        streak += 1
                    }
                }
            }

            guard let previousDay = calendar.date(byAdding: .day, value: -1, to: currentDate) else {
                break
            }
            currentDate = previousDay
        }

        return streak
    }

    /// Exponentially weighted habit strength (0...100%) over the last 30 scheduled days.
    static func strengthPercentage(
        for habit: Habit,
        asOf date: Date,
        logs: [HabitLog]
    ) -> Int {
        let calendar = Calendar.current
        var logsByDate: [Date: HabitLog] = [:]
        for log in logs {
            logsByDate[calendar.startOfDay(for: log.date)] = log
        }

        let createdDay = calendar.startOfDay(for: habit.createdAt)
        let earliestLogDay = logs.map { calendar.startOfDay(for: $0.date) }.min()
        let startBound = min(createdDay, earliestLogDay ?? createdDay)

        var samples: [Double] = []
        var cursor = calendar.startOfDay(for: date)

        for i in 0..<60 {
            if cursor < startBound && logsByDate[cursor] == nil { break }
            if habit.isScheduled(on: cursor) {
                let log = logsByDate[cursor]
                switch habit.type {
                case .build:
                    if log?.isCompleted == true {
                        samples.append(1.0)
                    } else if log?.isSkipped == true {
                        break
                    } else if i == 0 && log == nil {
                        break
                    } else {
                        samples.append(0.0)
                    }
                case .quit:
                    samples.append(log?.isSlip == true ? 0.0 : 1.0)
                }
            }
            if samples.count >= 30 { break }
            guard let prev = calendar.date(byAdding: .day, value: -1, to: cursor) else { break }
            cursor = prev
        }

        guard !samples.isEmpty else { return 0 }
        var score = 0.0
        let alpha = 0.16
        for value in samples.reversed() {
            score = score * (1.0 - alpha) + value * alpha
        }
        let maxPossible = 1.0 - pow(1.0 - alpha, Double(samples.count))
        let normalized = maxPossible > 0 ? (score / maxPossible) : 0.0
        return min(100, max(0, Int(round(normalized * 100.0))))
    }

    static func bestStreak(
        for habit: Habit,
        asOf date: Date,
        logs: [HabitLog]
    ) -> Int {
        let calendar = Calendar.current
        var logsByDate: [Date: HabitLog] = [:]
        for log in logs {
            logsByDate[calendar.startOfDay(for: log.date)] = log
        }

        let createdDay = calendar.startOfDay(for: habit.createdAt)
        let earliestLogDay = logs.map { calendar.startOfDay(for: $0.date) }.min()
        var cursor = min(createdDay, earliestLogDay ?? createdDay)
        let endDay = calendar.startOfDay(for: date)

        var best = 0
        var run = 0
        while cursor <= endDay {
            if habit.isScheduled(on: cursor) {
                let log = logsByDate[cursor]
                let met = habit.type == .quit ? (log?.isSlip != true) : (log?.isCompleted == true)
                let skipped = habit.type == .build && (log?.isSkipped == true)
                if met {
                    run += 1
                    if run > best { best = run }
                } else if !skipped {
                    run = 0
                }
            }
            guard let next = calendar.date(byAdding: .day, value: 1, to: cursor) else { break }
            cursor = next
        }
        return best
    }

    static func computeMilestones(
        habits: [Habit],
        asOf date: Date = .now
    ) -> [HabitMilestone] {
        let totalCheckIns = habits.reduce(0) { sum, h in
            sum + h.logs.filter(\.isCompleted).count + (h.type == .quit ? 1 : 0)
        }
        let maxBest = habits.map { bestStreak(for: $0, asOf: date, logs: $0.logs) }.max() ?? 0
        let maxStrength = habits.map { strengthPercentage(for: $0, asOf: date, logs: $0.logs) }.max() ?? 0

        return [
            HabitMilestone(id: "first_spark", title: "First Spark", subtitle: "Complete your 1st habit", isUnlocked: totalCheckIns >= 1),
            HabitMilestone(id: "week_warrior", title: "7-Day Streak", subtitle: "Reach a 7-day streak", isUnlocked: maxBest >= 7),
            HabitMilestone(id: "fortnight_flow", title: "14-Day Flow", subtitle: "Two full weeks steady", isUnlocked: maxBest >= 14),
            HabitMilestone(id: "month_master", title: "30-Day Mastery", subtitle: "A full month unbroken", isUnlocked: maxBest >= 30),
            HabitMilestone(id: "iron_consistency", title: "80% Strength", subtitle: "Hit 80%+ habit strength", isUnlocked: maxStrength >= 80),
            HabitMilestone(id: "fifty_club", title: "50 Check-Ins", subtitle: "Log 50 total completions", isUnlocked: totalCheckIns >= 50)
        ]
    }
}
