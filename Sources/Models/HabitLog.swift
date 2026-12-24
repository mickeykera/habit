import Foundation
import SwiftData

@Model
final class HabitLog {
    @Attribute(.unique) var id: UUID

    /// Normalized to the start of the calendar day.
    var date: Date

    var isCompleted: Bool

    /// For quit habits — indicates a slip was logged on this day.
    var isSlip: Bool
    var isSkipped: Bool = false
    var progressValue: Int = 0
    var memo: String = ""

    var habit: Habit?

    // MARK: Init

    init(
        id: UUID = UUID(),
        date: Date = .now,
        isCompleted: Bool = false,
        isSlip: Bool = false,
        isSkipped: Bool = false,
        progressValue: Int = 0,
        memo: String = "",
        habit: Habit? = nil
    ) {
        self.id = id
        self.date = Calendar.current.startOfDay(for: date)
        self.isCompleted = isCompleted
        self.isSlip = isSlip
        self.isSkipped = isSkipped
        self.progressValue = progressValue
        self.memo = memo
        self.habit = habit
    }

    // MARK: - Toggle / Slip Convenience

    /// Flips the check mark. For **quit** habits, `asSlip: true` flips the slip instead.
    func toggle(for habit: Habit, asSlip: Bool = false) {
        isSkipped = false
        if asSlip && habit.type == .quit {
            isSlip.toggle()
            isCompleted = false
        } else {
            isCompleted.toggle()
            isSlip = false
        }
        // Keep multi-unit progress in step with the check mark
        progressValue = isCompleted ? max(1, habit.targetValue) : 0
    }

    static func findOrCreateLog(for habit: Habit, on date: Date, context: ModelContext) -> HabitLog {
        if let existing = habit.logs.first(where: { Calendar.current.isDate($0.date, inSameDayAs: date) }) {
            return existing
        }
        let log = HabitLog(date: date, habit: habit)
        context.insert(log)
        return log
    }
}
