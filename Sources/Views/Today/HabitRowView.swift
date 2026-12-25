import SwiftUI

/// What a habit card can do besides checking in.
struct HabitCardActions {
    let checkIn: () -> Void
    let completeAll: () -> Void
    let toggleSkip: () -> Void
    let openDetails: () -> Void
    let startTimer: () -> Void
    let edit: () -> Void
}

struct HabitRowView: View {
    let habit: Habit
    let log: HabitLog?
    let streak: Int
    let swipeMode: Bool
    let canSkip: Bool
    let actions: HabitCardActions

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @AppStorage("hapticsEnabled") private var hapticsEnabled = true
    @State private var dragOffset: CGFloat = 0
    @State private var isHorizontalSwipe: Bool?

    private static let swipeThreshold: CGFloat = 56

    private var target: Int { max(1, habit.targetValue) }
    private var amount: Int { state == .done ? target : (log?.progressValue ?? 0) }
    private var crossedThreshold: Bool { abs(dragOffset) >= Self.swipeThreshold }

    private var state: CheckState {
        if habit.type == .quit { return log?.isSlip == true ? .slipped : .clean }
        if log?.isCompleted == true { return .done }
        return log?.isSkipped == true ? .skipped : .open
    }

    var body: some View {
        ZStack {
            if dragOffset != 0 { swipeBackdrop }
            card
                .offset(x: dragOffset)
                .onTapGesture { swipeMode ? actions.edit() : actions.checkIn() }
                // Don't add a long press for a pressed look: it wins over the tap and blocks it
                .simultaneousGesture(swipe)
        }
        .clipShape(.rect(cornerRadius: AppLayout.cardRadius))
        .contextMenu { menuItems }
        .sensoryFeedback(trigger: crossedThreshold) { _, _ in hapticsEnabled ? .selection : nil }
        .sensoryFeedback(trigger: amount) { _, _ in hapticsEnabled ? .impact : nil }
        .sensoryFeedback(trigger: state) { _, _ in hapticsEnabled ? .impact : nil }
    }

    private var card: some View {
        HStack(spacing: 0) {
            HabitIconTile(habit, size: 46)
            VStack(alignment: .leading, spacing: 2) {
                Text(habit.title)
                    .text(AppType.bodyStrong, state == .skipped ? .mutedText : .primaryText)
                    .lineLimit(2)
                details
                if let note = log?.memo, !note.isEmpty {
                    Text(note).text(AppType.label, .mutedText).lineLimit(1)
                }
            }
            .padding(.leading, 14)
            .padding(.trailing, 4)
            .frame(maxWidth: .infinity, alignment: .leading)

            Menu { menuItems } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(Color.mutedText)
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
            }
            .accessibilityLabel("Options for \(habit.title)")
            CheckButton(
                state: state,
                progress: Double(amount) / Double(target),
                color: habit.color.color,
                label: habit.title,
                action: actions.checkIn
            )
        }
        .padding(.leading, 14)
        .padding(.trailing, 6)
        .padding(.vertical, 10)
        .frame(minHeight: 76)
        .background(Color.cardSurface, in: .rect(cornerRadius: AppLayout.cardRadius))
        .contentShape(.rect)
    }

    // MARK: One line: how far along today is, then the streak

    private var status: String {
        switch state {
        case .slipped: "Slipped"
        case .clean: "On track"
        case .skipped: "Skipped"
        case .open, .done:
            target > 1
                ? "\(amount.formatted()) of \(target.formatted()) \(habit.unit)"
                : (streak == 0 ? habit.habitDescription : "")
        }
    }

    @ViewBuilder
    private var details: some View {
        if !status.isEmpty || streak > 0 {
            // On two lines when they don't fit on one
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 10) { detailParts }
                VStack(alignment: .leading, spacing: 0) { detailParts }
            }
            .lineLimit(1)
        }
    }

    @ViewBuilder
    private var detailParts: some View {
        if !status.isEmpty {
            Text(status).text(AppType.label, state == .slipped ? .negativeRed : .secondaryText)
        }
        if streak > 0 {
            HStack(spacing: 3) {
                Image(systemName: "flame.fill").font(.system(size: 12)).foregroundStyle(HabitColor.amber.color)
                Text(dayCount(streak)).text(AppType.label, .secondaryText)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Streak: \(dayCount(streak))")
        }
    }

    // MARK: Menu

    @ViewBuilder
    private var menuItems: some View {
        if target > 1, !HabitAmount.completesInOneTap(habit.unit), state == .open || state == .skipped {
            Button("Mark as done", systemImage: "checkmark.circle", action: actions.completeAll)
        }
        Button("Details and notes", systemImage: "chart.bar", action: actions.openDetails)
        Button("Edit habit", systemImage: "pencil", action: actions.edit)
        if habit.type == .build {
            Button("Focus timer", systemImage: "timer", action: actions.startTimer)
        }
        if state == .open || state == .skipped {
            Button(
                state == .skipped ? "Don't skip" : canSkip ? "Skip this day" : "Skip this day (Pro)",
                systemImage: "forward.end",
                action: actions.toggleSkip
            )
        }
    }

    // MARK: Swipe

    private var swipe: some Gesture {
        DragGesture(minimumDistance: 12)
            .onChanged { value in
                let move = value.translation
                if isHorizontalSwipe == nil { isHorizontalSwipe = abs(move.width) > abs(move.height) * 1.1 }
                if isHorizontalSwipe == true { dragOffset = min(max(move.width, -120), 120) }
            }
            .onEnded { value in
                if isHorizontalSwipe == true, abs(value.translation.width) >= Self.swipeThreshold { actions.completeAll() }
                isHorizontalSwipe = nil
                withAnimation(reduceMotion ? nil : .snappySpring) { dragOffset = 0 }
            }
    }

    private var swipeBackdrop: some View {
        let (label, icon) = switch state {
        case .slipped: ("Clear slip", "arrow.uturn.backward")
        case .clean: ("Log slip", "xmark")
        case .done: ("Undo", "arrow.uturn.backward")
        case .open, .skipped: ("Done", "checkmark")
        }
        return Label(label, systemImage: icon)
            .text(AppType.labelStrong, .white)
            .padding(.horizontal, 20)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: dragOffset > 0 ? .leading : .trailing)
            .background(state == .clean ? Color.negativeRed : habit.color.color)
    }
}
