import SwiftUI

struct FocusTimerSheet: View {
    let habits: [Habit]
    let initialHabit: Habit?
    let onCompleteSession: (Habit, Int) -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var selectedHabitID: UUID?
    @State private var selectedMinutes: Int = 15
    @State private var remainingSeconds: Int = 15 * 60
    @State private var isRunning: Bool = false
    /// The timer counts down to this moment, so it stays right while the app is in the background.
    @State private var endsAt: Date = .now

    private let presets = [5, 10, 15, 25, 45]

    private var buildHabits: [Habit] {
        habits.filter { !$0.isArchived && $0.type == .build }
    }

    private var selectedHabit: Habit? {
        buildHabits.first { $0.id == selectedHabitID }
    }

    init(
        habits: [Habit],
        initialHabit: Habit? = nil,
        onCompleteSession: @escaping (Habit, Int) -> Void
    ) {
        self.habits = habits
        self.initialHabit = initialHabit
        self.onCompleteSession = onCompleteSession
        let builds = habits.filter { !$0.isArchived && $0.type == .build }
        _selectedHabitID = State(initialValue: initialHabit?.id ?? builds.first?.id)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 18) {
                if !buildHabits.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(buildHabits) { habit in
                                let isSel = habit.id == selectedHabitID
                                Button {
                                    selectedHabitID = habit.id
                                } label: {
                                    Text(habit.title)
                                        .font(.hostGrotesk(isSel ? .semibold : .medium, size: 12))
                                        .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 6)
                                        .background(isSel ? Color.cobaltBlue : Color.cardSurface)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }

                HStack(spacing: 6) {
                    ForEach(presets, id: \.self) { m in
                        let isSel = selectedMinutes == m
                        Button {
                            isRunning = false
                            selectedMinutes = m
                            remainingSeconds = m * 60
                        } label: {
                            Text("\(m)m")
                                .font(.hostGrotesk(.semibold, size: 12))
                                .foregroundStyle(isSel ? Color.cobaltBlue : Color.secondaryText)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .background(isSel ? Color.cobaltBlue.opacity(0.12) : Color.cardSurface)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 8)
                                        .stroke(isSel ? Color.cobaltBlue : Color.hairline, lineWidth: 1)
                                )
                        }
                        .buttonStyle(.plain)
                    }
                }

                let totalSeconds = max(60, selectedMinutes * 60)
                let fraction = CGFloat(remainingSeconds) / CGFloat(totalSeconds)

                ZStack {
                    Circle()
                        .stroke(Color.hairline, lineWidth: 10)
                        .frame(width: 176, height: 176)

                    Circle()
                        .trim(from: 0, to: max(0, min(1, fraction)))
                        .stroke(Color.cobaltBlue, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .frame(width: 176, height: 176)
                        .animation(reduceMotion ? .none : .snappySpring, value: remainingSeconds)

                    VStack(spacing: 4) {
                        Text(formattedClock)
                            .font(.hostGrotesk(.bold, size: 34))
                            .monospacedDigit()
                            .foregroundStyle(Color.primaryText)

                        Text(remainingSeconds == 0 ? "Session Complete" : (isRunning ? "Focusing..." : "Ready"))
                            .font(.hostGrotesk(.medium, size: 11))
                            .foregroundStyle(remainingSeconds == 0 ? Color.cobaltBlue : Color.mutedText)
                    }
                }
                .padding(.vertical, 6)

                HStack(spacing: 12) {
                    Button {
                        isRunning = false
                        remainingSeconds = selectedMinutes * 60
                    } label: {
                        Image(systemName: "arrow.counterclockwise")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(Color.secondaryText)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 11)
                            .background(Color.cardSurface)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(Color.hairline, lineWidth: 1))
                    }
                    .buttonStyle(AppPillButtonStyle())

                    Button {
                        if remainingSeconds == 0 {
                            remainingSeconds = selectedMinutes * 60
                        }
                        endsAt = Date.now.addingTimeInterval(Double(remainingSeconds))
                        isRunning.toggle()
                    } label: {
                        Label(isRunning ? "Pause" : "Start", systemImage: isRunning ? "pause.fill" : "play.fill")
                            .font(.hostGrotesk(.semibold, size: 15))
                            .foregroundStyle(Color.cobaltLabel)
                            .padding(.horizontal, 24)
                            .padding(.vertical, 11)
                            .background(Color.cobaltBlue)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(AppPillButtonStyle())

                    Button {
                        selectedMinutes += 5
                        remainingSeconds += 5 * 60
                        endsAt = endsAt.addingTimeInterval(5 * 60)
                    } label: {
                        Text("+5m")
                            .font(.hostGrotesk(.semibold, size: 12))
                            .foregroundStyle(Color.cobaltBlue)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 11)
                            .background(Color.cardSurface)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(Color.hairline, lineWidth: 1))
                    }
                    .buttonStyle(AppPillButtonStyle())
                }

                Spacer()

                if let selectedHabit {
                    Button {
                        let elapsedMins = remainingSeconds == totalSeconds
                            ? selectedMinutes
                            : max(1, (totalSeconds - remainingSeconds + 59) / 60)
                        onCompleteSession(selectedHabit, elapsedMins)
                        dismiss()
                    } label: {
                        Label("Complete \"\(selectedHabit.title)\" & Log", systemImage: "checkmark")
                            .font(.hostGrotesk(.semibold, size: 15))
                            .foregroundStyle(Color.pageGround)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(Color.primaryText)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(AppPillButtonStyle())
                } else {
                    Text("Add a Build habit in Today to log timed focus sessions.")
                        .font(.hostGrotesk(.regular, size: 12))
                        .foregroundStyle(Color.mutedText)
                }
            }
            .padding(20)
            .background(Color.pageGround.ignoresSafeArea())
            .navigationTitle("Focus Timer")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .task(id: isRunning) {
                while isRunning && !Task.isCancelled {
                    remainingSeconds = max(0, Int(endsAt.timeIntervalSinceNow.rounded(.up)))
                    if remainingSeconds == 0 {
                        isRunning = false
                    } else {
                        try? await Task.sleep(for: .milliseconds(200))
                    }
                }
            }
        }
    }

    private var formattedClock: String {
        String(format: "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)
    }
}
