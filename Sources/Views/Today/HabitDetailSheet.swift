import SwiftUI

struct HabitDetailSheet: View {
    let habit: Habit
    let selectedDate: Date
    let onSaveMemo: (String) -> Void
    let onStartTimer: () -> Void
    let onEditHabit: () -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var noteDraft: String = ""

    private var calendar: Calendar { Calendar.current }

    private var strength: Int {
        StreakCalculator.strengthPercentage(for: habit, asOf: selectedDate, logs: habit.logs)
    }

    private var currentStreak: Int {
        StreakCalculator.currentStreak(for: habit, asOf: selectedDate, logs: habit.logs)
    }

    private var bestStreak: Int {
        StreakCalculator.bestStreak(for: habit, asOf: .now, logs: habit.logs)
    }

    private var recentNotes: [HabitLog] {
        habit.logs
            .filter { !$0.memo.isEmpty }
            .sorted { $0.date > $1.date }
            .prefix(5)
            .map { $0 }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 12) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 10)
                                .fill(Color.cobaltBlue.opacity(0.12))
                                .frame(width: 42, height: 42)

                            if let emoji = habit.customEmoji {
                                Text(emoji).font(.system(size: 20))
                            } else {
                                Image(systemName: habit.iconName)
                                    .font(.system(size: 18, weight: .medium))
                                    .foregroundStyle(Color.cobaltBlue)
                            }
                        }

                        VStack(alignment: .leading, spacing: 2) {
                            Text(habit.title)
                                .font(.hostGrotesk(.bold, size: 18))
                                .foregroundStyle(Color.primaryText)

                            Text("\(habit.type == .quit ? "Quit" : "Build") · \(habit.groupName) · \(habit.timeRange.capitalized)")
                                .font(.hostGrotesk(.regular, size: 12))
                                .foregroundStyle(Color.mutedText)
                        }
                        Spacer()
                    }

                    HStack(spacing: 8) {
                        detailMetricCell(label: "Strength", value: "\(strength)%")
                        detailMetricCell(label: "Current", value: "\(currentStreak)d")
                        detailMetricCell(label: "Best", value: "\(bestStreak)d")
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text("Last 30 Days")
                            .font(.hostGrotesk(.semibold, size: 13))
                            .foregroundStyle(Color.primaryText)

                        let today = calendar.startOfDay(for: .now)
                        let days: [Date] = (0..<30).reversed().compactMap { offset in
                            calendar.date(byAdding: .day, value: -offset, to: today)
                        }
                        let cols = Array(repeating: GridItem(.flexible(), spacing: 4), count: 10)
                        LazyVGrid(columns: cols, spacing: 4) {
                            ForEach(days, id: \.self) { day in
                                let bg = cellColor(for: day)
                                RoundedRectangle(cornerRadius: 4)
                                    .fill(bg)
                                    .frame(height: 20)
                                    .overlay(
                                        Text("\(calendar.component(.day, from: day))")
                                            .font(.hostGrotesk(.medium, size: 8))
                                            .foregroundStyle(bg == Color.cobaltBlue || bg == Color.negativeRed ? Color.white : Color.mutedText)
                                    )
                            }
                        }
                    }
                    .padding(12)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                    VStack(alignment: .leading, spacing: 8) {
                        Text("Journal & Notes")
                            .font(.hostGrotesk(.semibold, size: 13))
                            .foregroundStyle(Color.primaryText)

                        TextField("Add a note for today...", text: $noteDraft, axis: .vertical)
                            .lineLimit(2...3)
                            .padding(10)
                            .background(Color.cardSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 8))

                        Button("Save Note") {
                            onSaveMemo(noteDraft.trimmingCharacters(in: .whitespacesAndNewlines))
                        }
                        .font(.hostGrotesk(.semibold, size: 12))
                        .foregroundStyle(Color.cobaltBlue)

                        if !recentNotes.isEmpty {
                            VStack(spacing: 6) {
                                ForEach(recentNotes) { entry in
                                    HStack {
                                        Text(entry.memo)
                                            .font(.hostGrotesk(.regular, size: 12))
                                            .foregroundStyle(Color.primaryText)
                                        Spacer()
                                        Text(entry.date, style: .date)
                                            .font(.hostGrotesk(.regular, size: 10))
                                            .foregroundStyle(Color.mutedText)
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 7)
                                    .background(Color.cardSurface)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                }
                            }
                        }
                    }

                    HStack(spacing: 10) {
                        if habit.type == .build {
                            Button {
                                dismiss()
                                onStartTimer()
                            } label: {
                                Label("Focus Timer", systemImage: "timer")
                                    .font(.hostGrotesk(.semibold, size: 14))
                                    .foregroundStyle(Color.cobaltLabel)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(Color.cobaltBlue)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(AppPillButtonStyle())
                        }

                        Button {
                            dismiss()
                            onEditHabit()
                        } label: {
                            Label("Edit Habit", systemImage: "pencil")
                                .font(.hostGrotesk(.medium, size: 14))
                                .foregroundStyle(Color.primaryText)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(Color.cardSurface)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(Color.hairline, lineWidth: 1))
                        }
                        .buttonStyle(AppPillButtonStyle())
                    }
                }
                .padding(18)
            }
            .background(Color.pageGround.ignoresSafeArea())
            .navigationTitle("Habit Insights")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .onAppear {
                let start = calendar.startOfDay(for: selectedDate)
                noteDraft = habit.logs.first { calendar.isDate($0.date, inSameDayAs: start) }?.memo ?? ""
            }
        }
    }

    private func cellColor(for date: Date) -> Color {
        guard habit.isScheduled(on: date) else { return Color.pageGround }
        let start = calendar.startOfDay(for: date)
        let log = habit.logs.first { calendar.isDate($0.date, inSameDayAs: start) }
        if habit.type == .quit {
            if log?.isSlip == true { return Color.negativeRed }
            let created = calendar.startOfDay(for: habit.createdAt)
            if start < created && log == nil { return Color.pageGround }
            return Color.cobaltBlue
        }
        if log?.isCompleted == true { return Color.cobaltBlue }
        if log?.isSkipped == true { return Color.orange }
        return Color.hairline.opacity(0.75)
    }

    private func detailMetricCell(label: String, value: String) -> some View {
        VStack(spacing: 3) {
            Text(value)
                .font(.hostGrotesk(.bold, size: 16))
                .monospacedDigit()
                .foregroundStyle(Color.cobaltBlue)
            Text(label)
                .font(.hostGrotesk(.regular, size: 10))
                .foregroundStyle(Color.mutedText)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }
}
