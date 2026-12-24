import Foundation

/// The parts of a habit stored in the cloud's `details` column. The keys are shared with the
/// Android app (`CloudMerge.habitDetails`); keep both in step.
struct HabitDetails: Codable, Equatable, Sendable {
    var description = ""
    var customIcon = ""
    var groupName = "General"
    var tags: [String] = []
    var goalPeriodType = "day"
    var goalPeriodDays = 1
    var targetValue = 1
    var unit = "times"
    var taskDaysMode = "everyday"
    var taskFrequencyCount = 1
    var monthDays: [Int] = []
    var timeRange = "anytime"
    var memoAfterCompletion = false
    var chartType = "bar"
    var termDays = 0
    var startDateString = ""
    var endDateString = ""

    init() {}

    init(_ habit: Habit) {
        description = habit.habitDescription
        customIcon = habit.customIcon
        groupName = habit.groupName
        tags = habit.tags
        goalPeriodType = habit.goalPeriodType
        goalPeriodDays = habit.goalPeriodDays
        targetValue = habit.targetValue
        unit = habit.unit
        taskDaysMode = habit.taskDaysMode
        taskFrequencyCount = habit.taskFrequencyCount
        monthDays = habit.monthDays
        timeRange = habit.timeRange
        memoAfterCompletion = habit.memoAfterCompletion
        chartType = habit.chartType
        termDays = habit.termDays
        startDateString = habit.startDate.map(DayKey.string(from:)) ?? ""
        endDateString = habit.endDate.map(DayKey.string(from:)) ?? ""
    }

    /// A key missing from the cloud keeps its default, so one odd row can't fail the whole sync.
    init(from decoder: Decoder) throws {
        let row = try decoder.container(keyedBy: CodingKeys.self)
        func read<T: Decodable>(_ key: CodingKeys, _ fallback: T) -> T {
            (try? row.decodeIfPresent(T.self, forKey: key)) ?? fallback
        }
        description = read(.description, description)
        customIcon = read(.customIcon, customIcon)
        groupName = read(.groupName, groupName)
        tags = read(.tags, tags)
        goalPeriodType = read(.goalPeriodType, goalPeriodType)
        goalPeriodDays = read(.goalPeriodDays, goalPeriodDays)
        targetValue = read(.targetValue, targetValue)
        unit = read(.unit, unit)
        taskDaysMode = read(.taskDaysMode, taskDaysMode)
        taskFrequencyCount = read(.taskFrequencyCount, taskFrequencyCount)
        monthDays = read(.monthDays, monthDays)
        timeRange = read(.timeRange, timeRange)
        memoAfterCompletion = read(.memoAfterCompletion, memoAfterCompletion)
        chartType = read(.chartType, chartType)
        termDays = read(.termDays, termDays)
        startDateString = read(.startDateString, startDateString)
        endDateString = read(.endDateString, endDateString)
    }

    /// Replaces every value that is still at its default with the local one.
    func filled(from local: HabitDetails) -> HabitDetails {
        let defaults = HabitDetails()
        var result = self
        func fill<T: Equatable>(_ path: WritableKeyPath<HabitDetails, T>) {
            if result[keyPath: path] == defaults[keyPath: path] { result[keyPath: path] = local[keyPath: path] }
        }
        fill(\.description)
        fill(\.customIcon)
        fill(\.groupName)
        fill(\.tags)
        fill(\.goalPeriodType)
        fill(\.goalPeriodDays)
        fill(\.targetValue)
        fill(\.unit)
        fill(\.taskDaysMode)
        fill(\.taskFrequencyCount)
        fill(\.monthDays)
        fill(\.timeRange)
        fill(\.memoAfterCompletion)
        fill(\.chartType)
        fill(\.termDays)
        fill(\.startDateString)
        fill(\.endDateString)
        return result
    }

    func apply(to habit: Habit) {
        habit.habitDescription = description
        habit.customIcon = customIcon
        habit.groupName = groupName.isEmpty ? "General" : groupName
        habit.tags = tags
        habit.goalPeriodType = goalPeriodType
        habit.goalPeriodDays = max(1, goalPeriodDays)
        habit.targetValue = max(1, targetValue)
        habit.unit = unit
        habit.taskDaysMode = taskDaysMode
        habit.taskFrequencyCount = max(1, taskFrequencyCount)
        habit.monthDays = monthDays
        habit.timeRange = timeRange
        habit.memoAfterCompletion = memoAfterCompletion
        habit.chartType = chartType
        habit.termDays = max(0, termDays)
        habit.startDate = DayKey.date(from: startDateString)
        habit.endDate = DayKey.date(from: endDateString)
    }
}

/// Merges cloud rows into local models. `firstDetailSync` is true until this device has synced
/// details once: the cloud may not know them yet, so a value it still has at its default doesn't
/// replace one that was set here. Both functions return whether the cloud copy is missing
/// something this device has.
enum CloudMerge {
    /// Expects `habit.scheduleDays` to hold the cloud's days already.
    static func mergeDetails(
        _ cloud: HabitDetails?,
        cloudCreatedAt: Date?,
        into habit: Habit,
        firstDetailSync: Bool
    ) -> Bool {
        var details = cloud ?? HabitDetails()
        if cloud == nil, !habit.scheduleDays.isEmpty { details.taskDaysMode = "weekdays" }
        let cloudState = details
        if cloud == nil || firstDetailSync { details = details.filled(from: HabitDetails(habit)) }
        if details.taskDaysMode == "weekdays", habit.scheduleDays.isEmpty { details.taskDaysMode = "everyday" }
        details.apply(to: habit)

        // Streaks count from the creation day, so every device uses the earliest one known
        guard let cloudCreatedAt else { return details != cloudState }
        habit.createdAt = min(habit.createdAt, cloudCreatedAt)
        return details != cloudState || habit.createdAt < cloudCreatedAt.addingTimeInterval(-60)
    }

    static func mergeLog(
        completed: Bool,
        slipped: Bool,
        skipped cloudSkipped: Bool?,
        progress cloudProgress: Int?,
        memo cloudMemo: String?,
        into log: HabitLog,
        target: Int,
        firstDetailSync: Bool
    ) -> Bool {
        var skipped = cloudSkipped ?? false
        var memo = cloudMemo ?? ""
        var progress = cloudProgress ?? 0
        if cloudSkipped == nil || firstDetailSync {
            skipped = skipped || log.isSkipped
            if memo.isEmpty { memo = log.memo }
            if !log.isCompleted { progress = max(progress, log.progressValue) }
        }
        skipped = skipped && !completed && !slipped
        if completed {
            progress = max(progress, target, 1)
        } else if progress >= target {
            progress = 0 // was completed before, unchecked since
        }
        log.isCompleted = completed
        log.isSlip = slipped
        log.isSkipped = skipped
        log.progressValue = progress
        log.memo = memo
        return (skipped && cloudSkipped != true) || memo != (cloudMemo ?? "")
            || (!completed && progress > (cloudProgress ?? 0))
    }
}
