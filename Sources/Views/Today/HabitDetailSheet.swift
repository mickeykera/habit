import SwiftUI

struct HabitDetailSheet: View {
    let habit: Habit
    let selectedDate: Date
    let onSaveMemo: (String) -> Void
    let onStartTimer: () -> Void
    let onEditHabit: () -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var noteDraft = ""

    /// Weeks of history shown; with seven days each they make cells big enough to read.
    private static let historyWeeks = 17
    private var today: Date { DayClock.shared.today }

    private var savedNote: String {
        habit.logs.first { Calendar.current.isDate($0.date, inSameDayAs: selectedDate) }?.memo ?? ""
    }

    private var trimmedNote: String { noteDraft.trimmingCharacters(in: .whitespacesAndNewlines) }

    private var recentNotes: [HabitLog] {
        Array(habit.logs.filter { !$0.memo.isEmpty }.sorted { $0.date > $1.date }.prefix(5))
    }

    var body: some View {
        let days = HabitDayEvaluator(habit, today: today)
        SheetPage(title: "") {
            heading
            if !habit.habitDescription.isEmpty { Text(habit.habitDescription).text(AppType.body, .secondaryText) }
            if !habit.tags.isEmpty {
                Text(habit.tags.map { "#\($0)" }.joined(separator: "  ")).text(AppType.label, .secondaryText)
            }
            AppCard {
                HStack(spacing: 12) {
                    StatCell(value: dayCount(StreakCalculator.currentStreak(days, asOf: selectedDate)), label: "Streak")
                    StatCell(value: dayCount(StreakCalculator.bestStreak(days, asOf: today)), label: "Best streak")
                    StatCell(value: "\(StreakCalculator.strengthPercentage(days, asOf: selectedDate))%", label: "Strength")
                }
            }
            historyCard(days)
            notesCard
        }
        .onAppear { noteDraft = savedNote }
    }

    private var heading: some View {
        HStack(spacing: 16) {
            HabitIconTile(habit, size: 64)
            VStack(alignment: .leading, spacing: 2) {
                Text(habit.title).text(AppType.title).accessibilityAddTraits(.isHeader)
                Text([goalLabel, habit.groupName == "General" ? "" : habit.groupName].filter { !$0.isEmpty }.joined(separator: " · "))
                    .text(AppType.label, .secondaryText)
            }
            Spacer(minLength: 0)
            if habit.type == .build {
                AppIconButton(icon: "timer", label: "Start focus timer") {
                    onStartTimer()
                    dismiss()
                }
            }
            AppIconButton(icon: "pencil", label: "Edit habit") {
                onEditHabit()
                dismiss()
            }
        }
    }

    private var goalLabel: String {
        if habit.type == .quit { return "Quit habit" }
        let period = switch habit.goalPeriodType {
        case "week": "a week"
        case "month": "a month"
        case "custom": "every \(dayCount(habit.goalPeriodDays))"
        default: "a day"
        }
        return habit.targetValue <= 1 ? "Once \(period)" : "\(habit.targetValue) \(habit.unit) \(period)"
    }

    private func historyCard(_ days: HabitDayEvaluator) -> some View {
        let monday = DayKey.weekStart(for: today)
        let from = Calendar.current.date(byAdding: .day, value: -7 * (Self.historyWeeks - 1), to: monday) ?? monday
        let color = habit.color.color
        return AppCard(spacing: 12) {
            SectionTitle("History")
            HeatGrid(weeks: statusWeeks(days, from: from, to: today), color: color, description: "Check-ins since \(from.written("MMMMd"))")
            HStack {
                Text(from.written("MMMd"))
                Spacer()
                Text("Today")
            }
            .text(AppType.caption, .mutedText)
            FlowLayout(spacing: 16) {
                legend("Done", color)
                legend(habit.type == .quit ? "Slipped" : "Missed", habit.type == .quit ? .negativeRed : .trackSurface)
                legend("Skipped", dayColor(.skipped, color))
            }
        }
    }

    private func legend(_ label: String, _ color: Color) -> some View {
        HStack(spacing: 6) {
            RoundedRectangle(cornerRadius: 4).fill(color).frame(width: 12, height: 12)
            Text(label).text(AppType.caption, .secondaryText)
        }
    }

    private var notesCard: some View {
        AppCard(spacing: 12) {
            SectionTitle("Notes")
            AppTextField(
                label: "Note for \(selectedDate == today ? "today" : selectedDate.written("MMMMd"))",
                text: $noteDraft,
                placeholder: "How did it go?",
                minLines: 3
            )
            if trimmedNote != savedNote { AppButton("Save note") { onSaveMemo(trimmedNote) } }
            ForEach(recentNotes) { entry in
                RowDivider(startInset: 0)
                VStack(alignment: .leading, spacing: 2) {
                    Text(entry.date.written("EEEMMMd")).text(AppType.caption, .mutedText)
                    Text(entry.memo).text(AppType.body)
                }
            }
        }
    }
}
