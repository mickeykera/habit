import SwiftUI
import SwiftData

enum CalendarFilterScope: String, CaseIterable, Identifiable {
    case overall = "All"
    case build = "Build"
    case quit = "Quit"

    var id: String { rawValue }
}

struct CalendarView: View {
    var onAdd: () -> Void = {}
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]

    @State private var selectedMonth = DayClock.shared.today
    @State private var selectedDay = DayClock.shared.today
    @State private var scopeFilter: CalendarFilterScope = .overall
    @State private var selectedHabitId: UUID?

    private let calendar = Calendar.current
    private var today: Date { DayClock.shared.today }
    private var selectedHabit: Habit? { habits.first { $0.id == selectedHabitId } }
    private var accent: Color { selectedHabit?.color.color ?? .cobaltBlue }

    // MARK: - Filtered Habits
    private var filteredHabits: [Habit] {
        if let selectedHabit {
            return [selectedHabit]
        }
        switch scopeFilter {
        case .overall:
            return habits
        case .build:
            return habits.filter { $0.type == .build }
        case .quit:
            return habits.filter { $0.type == .quit }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Calendar") {
                if selectedDay != today || !calendar.isDate(selectedMonth, equalTo: today, toGranularity: .month) {
                    AppIconButton(icon: "calendar.circle", label: "Back to today", tint: .cobaltBlue) {
                        selectedMonth = today
                        selectedDay = today
                    }
                }
            }
            if habits.isEmpty {
                Spacer()
                EmptyState(
                    icon: "calendar",
                    title: "Your history starts here",
                    message: "Every day you check in is marked on this calendar.",
                    actionLabel: "Add a habit",
                    action: onAdd
                )
                Spacer()
            } else {
                let evaluators = filteredHabits.map { HabitDayEvaluator($0, today: today) }
                ScrollView {
                    VStack(spacing: 16) {
                        filterStrip
                        Group {
                            monthCard(evaluators)
                            dayCard(evaluators)
                            statsCard(computeStats(evaluators))
                        }
                        .padding(.horizontal, AppLayout.screenPadding)
                    }
                    .padding(.bottom, 24)
                }
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
    }

    private var filterStrip: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(CalendarFilterScope.allCases) { scope in
                    FormChip(
                        label: scope.rawValue,
                        selected: selectedHabit == nil && scopeFilter == scope,
                        background: .cardSurface
                    ) {
                        scopeFilter = scope
                        selectedHabitId = nil
                    }
                }
                ForEach(habits) { habit in
                    FormChip(
                        label: habit.title,
                        selected: habit.id == selectedHabitId,
                        background: .cardSurface,
                        selectedColor: habit.color.color
                    ) { selectedHabitId = habit.id }
                }
            }
            .padding(.horizontal, AppLayout.screenPadding)
        }
    }

    // MARK: - Month

    /// The days of the month, after an empty cell for each weekday before the first.
    private var monthCells: [Date?] {
        guard let month = calendar.dateInterval(of: .month, for: selectedMonth) else { return [] }
        let leading = (calendar.component(.weekday, from: month.start) + 5) % 7
        return Array(repeating: nil, count: leading) + dates(from: month.start, before: month.end)
    }

    private func monthCard(_ evaluators: [HabitDayEvaluator]) -> some View {
        AppCard(padding: 10) {
            PeriodStepper(
                label: selectedMonth.written("LLLLyyyy"),
                canGoNext: !calendar.isDate(selectedMonth, equalTo: today, toGranularity: .month),
                onPrevious: { changeMonth(by: -1) },
                onNext: { changeMonth(by: 1) }
            )
            HStack(spacing: 0) {
                ForEach(Array(weekdayInitials().enumerated()), id: \.offset) { _, initial in
                    Text(initial).text(AppType.caption, .mutedText).frame(maxWidth: .infinity)
                }
            }
            .accessibilityHidden(true)
            .padding(.top, 4)
            .padding(.bottom, 6)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 7), spacing: 0) {
                ForEach(Array(monthCells.enumerated()), id: \.offset) { _, date in
                    if let date {
                        dayCell(date, tally: CompletionTally(evaluators, on: [date]))
                    } else {
                        Color.clear.frame(height: 50)
                    }
                }
            }
        }
    }

    private func dayCell(_ date: Date, tally: CompletionTally) -> some View {
        let isSelected = date == selectedDay
        let color: Color = tally.isPerfect ? .white : date == today ? accent : date > today ? .mutedText : .primaryText
        return Button { selectedDay = date } label: {
            ProgressRing(
                progress: tally.isPerfect ? 0 : tally.rate,
                color: accent,
                size: 38,
                lineWidth: 3,
                track: tally.scheduled > 0 && !tally.isPerfect ? .trackSurface : .clear
            ) {
                if tally.isPerfect { Circle().fill(accent).frame(width: 36, height: 36) }
                Text("\(calendar.component(.day, from: date))")
                    .text(AppType.labelStrong, color)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .frame(maxWidth: 28)
            }
            .frame(maxWidth: .infinity, minHeight: 50)
            .background(isSelected ? accent.opacity(0.14) : .clear, in: .rect(cornerRadius: 14))
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(date.written("EEEEdMMMM"))
        .accessibilityValue(tally.scheduled > 0 ? "\(tally.done) of \(tally.scheduled) done" : "")
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

    private func changeMonth(by amount: Int) {
        if let month = calendar.date(byAdding: .month, value: amount, to: selectedMonth) { selectedMonth = month }
    }

    // MARK: - The selected day

    private func dayCard(_ evaluators: [HabitDayEvaluator]) -> some View {
        let days = evaluators
            .map { (habit: $0.habit, status: $0.status(on: selectedDay)) }
            .filter { $0.status != .notScheduled }
        return AppCard(padding: 0) {
            SectionTitle(text: selectedDay == today ? "Today" : selectedDay.written("EEEEMMMMd")) {
                if !days.isEmpty {
                    Text("\(days.filter { $0.status == .completed }.count) of \(days.filter { $0.status.isCounted }.count)")
                        .text(AppType.label, .mutedText)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 6)
            if days.isEmpty {
                Text(selectedDay > today ? "This day hasn't started yet." : "No habits were due on this day.")
                    .text(AppType.label, .secondaryText)
                    .padding(.horizontal, 16)
                    .padding(.bottom, 16)
            } else {
                ForEach(days, id: \.habit.id) { dayRow($0.habit, $0.status) }
                Color.clear.frame(height: 8)
            }
        }
    }

    private func dayRow(_ habit: Habit, _ status: DayStatus) -> some View {
        let (label, icon, tint): (String, String, Color) = switch status {
        case .completed: (habit.type == .quit ? "On track" : "Done", "checkmark.circle.fill", habit.color.color)
        case .slipped: ("Slipped", "xmark.circle.fill", .negativeRed)
        case .skipped: ("Skipped", "minus.circle.fill", .mutedText)
        case .missed, .notScheduled: ("Not done", "circle", .mutedText)
        }
        return HStack(spacing: 12) {
            HabitIconTile(habit, size: 36)
            Text(habit.title).text(AppType.bodyStrong).lineLimit(1)
            Spacer(minLength: 0)
            Text(label).text(AppType.label, status == .slipped ? .negativeRed : .secondaryText)
            Image(systemName: icon).font(.system(size: 20)).foregroundStyle(tint).accessibilityHidden(true)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .accessibilityElement(children: .combine)
    }

    // MARK: - Figures

    private func statsCard(_ stats: CalendarComputedStats) -> some View {
        AppCard(spacing: 16) {
            SectionTitle(selectedMonth.written("LLLL"))
            HStack(spacing: 12) {
                StatCell(value: percent(stats.monthlyRate), label: "Completed")
                StatCell(value: "\(stats.habitsDone)", label: "Check-ins")
            }
            HStack(spacing: 12) {
                StatCell(value: "\(stats.perfectDays)", label: "Perfect days")
                StatCell(value: stats.dailyAverage.formatted(.number.precision(.fractionLength(1))), label: "A day on average")
            }
            RowDivider(startInset: 0)
            SectionTitle("All time")
            HStack(spacing: 12) {
                StatCell(value: percent(stats.overallRate), label: "Completed")
                StatCell(value: dayCount(stats.bestStreak), label: "Best streak")
            }
        }
    }

    private struct CalendarComputedStats {
        let monthlyRate: Double
        let overallRate: Double
        let bestStreak: Int
        let perfectDays: Int
        let habitsDone: Int
        let dailyAverage: Double
    }

    private func computeStats(_ evaluators: [HabitDayEvaluator]) -> CalendarComputedStats {
        guard let monthInterval = calendar.dateInterval(of: .month, for: selectedMonth) else {
            return CalendarComputedStats(monthlyRate: 0, overallRate: 0, bestStreak: 0, perfectDays: 0, habitsDone: 0, dailyAverage: 0)
        }

        let firstTracked = evaluators.map(\.trackingStart).min() ?? today

        let monthDates = dates(from: monthInterval.start, before: monthInterval.end)
        let dailyTallies = monthDates.map { CompletionTally(evaluators, on: [$0]) }
        let monthTally = dailyTallies.reduce(CompletionTally(), +)

        let tomorrow = calendar.date(byAdding: .day, value: 1, to: today) ?? today
        let overallTally = CompletionTally(evaluators, on: dates(from: firstTracked, before: tomorrow))

        // Average over the days of this month that were actually tracked, not the ones still ahead
        let trackedDays = monthDates.filter { $0 >= firstTracked && $0 <= today }.count

        return CalendarComputedStats(
            monthlyRate: monthTally.rate,
            overallRate: overallTally.rate,
            bestStreak: evaluators.map { StreakCalculator.bestStreak($0, asOf: today) }.max() ?? 0,
            perfectDays: dailyTallies.filter(\.isPerfect).count,
            habitsDone: monthTally.done,
            dailyAverage: Double(monthTally.done) / Double(max(1, trackedDays))
        )
    }

    private func dates(from start: Date, before end: Date) -> [Date] {
        var result: [Date] = []
        var cursor = start
        while cursor < end {
            result.append(cursor)
            guard let next = calendar.date(byAdding: .day, value: 1, to: cursor) else { break }
            cursor = calendar.startOfDay(for: next)
        }
        return result
    }
}

#Preview {
    CalendarView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
}
