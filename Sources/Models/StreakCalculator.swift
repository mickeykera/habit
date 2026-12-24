import Foundation

struct HabitMilestone: Identifiable, Sendable {
    let id: String
    let title: String
    let subtitle: String
    let isUnlocked: Bool
}

/// How a single calendar day counts for a habit in streaks, rates, and reports.
enum DayStatus: Sendable {
    /// Build habit checked in, or quit habit stayed clean.
    case completed
    /// Quit habit with a logged slip.
    case slipped
    /// Explicitly skipped: neither helps nor hurts.
    case skipped
    /// Was due and not done (includes today while it is still open).
    case missed
    /// Not due: off-schedule, in the future, before tracking began, or a spare "times per week" day.
    case notScheduled

    /// Whether the day belongs in the denominator of a completion rate.
    var isCounted: Bool {
        switch self {
        case .completed, .slipped, .missed: true
        case .skipped, .notScheduled: false
        }
    }
}

/// Single source of truth for what happened with `habit` on any given day.
struct HabitDayEvaluator {
    let habit: Habit
    let today: Date
    /// First day that counts: the creation day, or an earlier back-filled check-in.
    let trackingStart: Date

    private let logsByDay: [Date: HabitLog]
    private let calendar = Calendar.current

    init(habit: Habit, logs: [HabitLog], today: Date = .now) {
        let calendar = Calendar.current
        var logsByDay: [Date: HabitLog] = [:]
        for log in logs {
            logsByDay[calendar.startOfDay(for: log.date)] = log
        }
        let createdDay = calendar.startOfDay(for: habit.createdAt)
        let earliest = logsByDay
            .filter { $0.value.isCompleted || $0.value.isSlip || $0.value.isSkipped || $0.value.progressValue > 0 }
            .keys
            .min()

        self.habit = habit
        self.today = calendar.startOfDay(for: today)
        self.trackingStart = min(createdDay, earliest ?? createdDay)
        self.logsByDay = logsByDay
    }

    func status(on date: Date) -> DayStatus {
        let day = calendar.startOfDay(for: date)
        let log = logsByDay[day]
        if habit.type == .quit {
            if log?.isSlip == true { return .slipped }
            if !isDue(day) { return .notScheduled }
            return log?.isSkipped == true ? .skipped : .completed
        }
        if log?.isCompleted == true { return .completed }
        if log?.isSkipped == true && habit.isScheduled(on: day) { return .skipped }
        if !isDue(day) || isSpareWeeklyDay(day) { return .notScheduled }
        return .missed
    }

    private func isDue(_ day: Date) -> Bool {
        day <= today && day >= trackingStart && habit.isScheduled(on: day)
    }

    /// A "3 times per week" habit has 4 spare days each Monday-based week. The first open days
    /// use up that allowance; only once it is gone does an open day count as missed.
    private func isSpareWeeklyDay(_ day: Date) -> Bool {
        guard habit.taskDaysMode == "times_per_week" else { return false }
        let spareDays = 7 - min(7, max(1, habit.taskFrequencyCount))
        let daysSinceMonday = (calendar.component(.weekday, from: day) + 5) % 7
        var openDays = 0
        for offset in 0...daysSinceMonday {
            guard let cursor = calendar.date(byAdding: .day, value: -offset, to: day) else { continue }
            let log = logsByDay[calendar.startOfDay(for: cursor)]
            if isDue(cursor) && log?.isCompleted != true && log?.isSkipped != true {
                openDays += 1
            }
        }
        return openDays <= spareDays
    }
}

/// Completed vs. counted days, summed over any set of habits and dates.
struct CompletionTally: Equatable, Sendable {
    var done = 0
    var scheduled = 0

    var rate: Double { scheduled > 0 ? Double(done) / Double(scheduled) : 0 }
    var percent: Int { Int((rate * 100).rounded()) }
    var isPerfect: Bool { scheduled > 0 && done == scheduled }

    init(done: Int = 0, scheduled: Int = 0) {
        self.done = done
        self.scheduled = scheduled
    }

    init(_ statuses: [DayStatus]) {
        done = statuses.filter { $0 == .completed }.count
        scheduled = statuses.filter(\.isCounted).count
    }

    init(_ evaluators: [HabitDayEvaluator], on dates: [Date]) {
        for evaluator in evaluators {
            for date in dates {
                let status = evaluator.status(on: date)
                if status.isCounted { scheduled += 1 }
                if status == .completed { done += 1 }
            }
        }
    }

    static func + (lhs: CompletionTally, rhs: CompletionTally) -> CompletionTally {
        CompletionTally(done: lhs.done + rhs.done, scheduled: lhs.scheduled + rhs.scheduled)
    }
}

enum StreakCalculator: Sendable {
    private static let maxDays = 3660

    /// Consecutive completed days ending at `date`. Skipped, unscheduled, and spare weekly days
    /// are neutral, and today does not break the streak while it is still open.
    static func currentStreak(
        for habit: Habit,
        asOf date: Date,
        logs: [HabitLog]
    ) -> Int {
        let calendar = Calendar.current
        let days = HabitDayEvaluator(habit: habit, logs: logs)
        var cursor = min(calendar.startOfDay(for: date), days.today)
        var streak = 0

        for _ in 0..<maxDays {
            guard cursor >= days.trackingStart else { break }
            switch days.status(on: cursor) {
            case .completed: streak += 1
            case .slipped: return streak
            case .missed: if cursor != days.today { return streak }
            case .skipped, .notScheduled: break
            }
            guard let previous = calendar.date(byAdding: .day, value: -1, to: cursor) else { break }
            cursor = calendar.startOfDay(for: previous)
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
        let days = HabitDayEvaluator(habit: habit, logs: logs)
        var samples: [Double] = []
        var cursor = min(calendar.startOfDay(for: date), days.today)

        for _ in 0..<180 {
            guard cursor >= days.trackingStart, samples.count < 30 else { break }
            switch days.status(on: cursor) {
            case .completed: samples.append(1)
            case .slipped: samples.append(0)
            case .missed: if cursor != days.today { samples.append(0) }
            case .skipped, .notScheduled: break
            }
            guard let previous = calendar.date(byAdding: .day, value: -1, to: cursor) else { break }
            cursor = calendar.startOfDay(for: previous)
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
        let days = HabitDayEvaluator(habit: habit, logs: logs)
        let end = min(calendar.startOfDay(for: date), days.today)
        let earliest = calendar.date(byAdding: .day, value: -maxDays, to: end) ?? days.trackingStart
        var cursor = max(days.trackingStart, calendar.startOfDay(for: earliest))
        var best = 0
        var run = 0

        while cursor <= end {
            switch days.status(on: cursor) {
            case .completed:
                run += 1
                best = max(best, run)
            case .slipped: run = 0
            case .missed: if cursor != days.today { run = 0 }
            case .skipped, .notScheduled: break
            }
            guard let next = calendar.date(byAdding: .day, value: 1, to: cursor) else { break }
            cursor = calendar.startOfDay(for: next)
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
