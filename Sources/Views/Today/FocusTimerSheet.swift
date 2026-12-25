import SwiftUI

struct FocusTimerSheet: View {
    let habits: [Habit]
    let initialHabit: Habit?
    let onCompleteSession: (Habit, Int) -> Void

    @Environment(\.dismiss) private var dismiss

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

    private var totalSeconds: Int { max(60, selectedMinutes * 60) }
    private var color: Color { selectedHabit?.color.color ?? .cobaltBlue }
    private var isFinished: Bool { remainingSeconds == 0 }

    private var status: String {
        if isFinished { return "Time's up" }
        if isRunning { return "Focusing" }
        return remainingSeconds < totalSeconds ? "Paused" : "Ready"
    }

    var body: some View {
        SheetPage(title: "Focus timer") {
            if !buildHabits.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(buildHabits) { habit in
                            FormChip(
                                label: habit.title,
                                selected: habit.id == selectedHabitID,
                                background: .cardSurface,
                                selectedColor: habit.color.color
                            ) { selectedHabitID = habit.id }
                        }
                    }
                }
                .scrollClipDisabled()
            }
            ProgressRing(progress: Double(remainingSeconds) / Double(totalSeconds), color: color, size: 264, lineWidth: 14) {
                VStack(spacing: 0) {
                    Text(String(format: "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60))
                        .text(.hostGrotesk(.bold, size: 56))
                        .lineLimit(1)
                        .minimumScaleFactor(0.5)
                        .frame(maxWidth: 210)
                    Text(status).text(AppType.body, isFinished ? color : .secondaryText)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            controls
            AppCard(padding: 14, spacing: 4) {
                Text("Minutes").text(AppType.labelStrong, .secondaryText)
                HStack(spacing: 6) {
                    ForEach(presets, id: \.self) { minutes in
                        FormChip(label: "\(minutes)", selected: selectedMinutes == minutes, fillsWidth: true) {
                            isRunning = false
                            selectedMinutes = minutes
                            remainingSeconds = minutes * 60
                        }
                    }
                }
            }
        } footer: {
            if let selectedHabit {
                AppButton(isFinished ? "Finish and check in" : "Check in now", icon: "checkmark") {
                    let elapsed = remainingSeconds == totalSeconds
                        ? selectedMinutes
                        : max(1, (totalSeconds - remainingSeconds + 59) / 60)
                    onCompleteSession(selectedHabit, elapsed)
                    dismiss()
                }
            } else {
                Text("Add a habit to log your focus time against it.")
                    .text(AppType.label, .secondaryText)
                    .multilineTextAlignment(.center)
            }
        }
        .sensoryFeedback(.success, trigger: isFinished) { _, finished in finished }
        .task(id: isRunning) {
            while isRunning, !Task.isCancelled {
                remainingSeconds = max(0, Int(endsAt.timeIntervalSinceNow.rounded(.up)))
                if remainingSeconds == 0 {
                    isRunning = false
                } else {
                    try? await Task.sleep(for: .milliseconds(200))
                }
            }
        }
    }

    private var controls: some View {
        HStack(spacing: 24) {
            roundButton(size: 56, background: .cardSurface, label: "Start over") {
                Image(systemName: "arrow.counterclockwise").font(.system(size: 20, weight: .semibold)).foregroundStyle(Color.primaryText)
            } action: {
                isRunning = false
                remainingSeconds = selectedMinutes * 60
            }
            roundButton(size: 80, background: color, label: isRunning ? "Pause" : "Start") {
                Image(systemName: isRunning ? "pause.fill" : "play.fill").font(.system(size: 30)).foregroundStyle(.white)
            } action: {
                if remainingSeconds == 0 { remainingSeconds = selectedMinutes * 60 }
                endsAt = Date.now.addingTimeInterval(Double(remainingSeconds))
                isRunning.toggle()
            }
            roundButton(size: 56, background: .cardSurface, label: "Add 5 minutes") {
                Text("+5").text(AppType.section)
            } action: {
                selectedMinutes += 5
                remainingSeconds += 5 * 60
                endsAt = endsAt.addingTimeInterval(5 * 60)
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func roundButton<Content: View>(
        size: CGFloat,
        background: Color,
        label: String,
        @ViewBuilder content: () -> Content,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            content().frame(width: size, height: size).background(background, in: .circle)
        }
        .buttonStyle(AppPillButtonStyle(pressedScale: 0.94))
        .accessibilityLabel(label)
    }
}
