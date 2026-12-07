import SwiftUI

struct HabitRowView: View {
    let habit: Habit
    let date: Date
    let log: HabitLog?
    var checkInMethod: String = "tap"
    var isSubscribed: Bool = false
    let onToggle: () -> Void
    var onSlip: (() -> Void)?
    var onSkip: (() -> Void)?
    var onInspect: (() -> Void)? = nil
    var onStartTimer: (() -> Void)? = nil
    var onEdit: (() -> Void)? = nil

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var dragOffset: CGFloat = 0
    @State private var isHorizontalSwipeLocked: Bool? = nil
    @State private var isPressed: Bool = false

    private var isCompleted: Bool {
        log?.isCompleted ?? false
    }

    private var isSlip: Bool {
        log?.isSlip ?? false
    }

    private var isSkipped: Bool {
        log?.isSkipped ?? false
    }

    private var streakCount: Int {
        StreakCalculator.currentStreak(
            for: habit,
            asOf: date,
            logs: habit.logs
        )
    }

    private var crossedSwipeThreshold: Bool {
        abs(dragOffset) >= 52
    }

    private func triggerCheckIn() {
        if habit.type == .quit, let onSlip {
            onSlip()
        } else {
            onToggle()
        }
    }

    private var horizontalSwipeGesture: some Gesture {
        DragGesture(minimumDistance: 12, coordinateSpace: .local)
            .onChanged { value in
                let dx = value.translation.width
                let dy = value.translation.height

                if isHorizontalSwipeLocked == nil {
                    if abs(dx) > 10 || abs(dy) > 10 {
                        isHorizontalSwipeLocked = abs(dx) > abs(dy) * 1.1
                    }
                }

                guard isHorizontalSwipeLocked == true else { return }
                dragOffset = min(max(dx, -120), 120)
            }
            .onEnded { value in
                if isHorizontalSwipeLocked == true && abs(value.translation.width) >= 52 {
                    triggerCheckIn()
                }
                isHorizontalSwipeLocked = nil
                withAnimation(reduceMotion ? .none : .snappySpring) {
                    dragOffset = 0
                }
            }
    }

    var body: some View {
        let swipeProgress = min(1.0, abs(dragOffset) / 52.0)

        ZStack {
            if dragOffset != 0 {
                HStack {
                    if dragOffset > 0 {
                        Label(
                            habit.type == .quit ? (isSlip ? "Clear Slip" : "Log Slip") : (isCompleted ? "Undo" : "Check In"),
                            systemImage: habit.type == .quit ? "xmark" : "checkmark"
                        )
                        .font(.hostGrotesk(.semibold, size: 13))
                        .foregroundStyle(Color.cobaltLabel)
                        .scaleEffect(0.84 + 0.20 * swipeProgress)
                        .opacity(0.45 + 0.55 * swipeProgress)
                        Spacer()
                    } else {
                        Spacer()
                        Label(
                            habit.type == .quit ? (isSlip ? "Clear Slip" : "Log Slip") : (isCompleted ? "Undo" : "Check In"),
                            systemImage: habit.type == .quit ? "xmark" : "checkmark"
                        )
                        .font(.hostGrotesk(.semibold, size: 13))
                        .foregroundStyle(Color.cobaltLabel)
                        .scaleEffect(0.84 + 0.20 * swipeProgress)
                        .opacity(0.45 + 0.55 * swipeProgress)
                    }
                }
                .padding(.horizontal, 16)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(habit.type == .quit ? Color.red : Color.cobaltBlue)
                .clipShape(RoundedRectangle(cornerRadius: 12))
            }

            HStack(spacing: 12) {
                // Left: Habit icon or emoji badge
                ZStack {
                    RoundedRectangle(cornerRadius: 10)
                        .fill(
                            (habit.type == .quit && isSlip)
                            ? Color.red.opacity(0.14)
                            : (isCompleted ? Color.cobaltBlue.opacity(0.14) : Color.pageGround)
                        )
                        .frame(width: 40, height: 40)

                    if let emoji = habit.customEmoji {
                        Text(emoji)
                            .font(.system(size: 20))
                            .scaleEffect(isCompleted && !reduceMotion ? 1.06 : 1.0)
                    } else {
                        Image(systemName: habit.iconName)
                            .font(.system(size: 18, weight: .medium))
                            .foregroundStyle(
                                (habit.type == .quit && isSlip)
                                ? Color.red
                                : (isCompleted ? Color.cobaltBlue : Color.secondaryText)
                            )
                            .contentTransition(.symbolEffect(.replace))
                    }
                }

                // Center: Title + Optional description + Compact pill tags + animated progress bar
                VStack(alignment: .leading, spacing: 4) {
                    Text(habit.title)
                        .font(.hostGrotesk(.medium, size: 16))
                        .foregroundStyle(Color.primaryText)
                        .lineLimit(1)

                    if !habit.habitDescription.isEmpty {
                        Text(habit.habitDescription)
                            .font(.hostGrotesk(.regular, size: 11))
                            .foregroundStyle(Color.mutedText)
                            .lineLimit(1)
                    }

                    FlowLayout(spacing: 5) {
                        if habit.type == .quit {
                            InverseBadge(text: "QUIT")

                            if isSlip {
                                Text("Slipped")
                                    .font(.hostGrotesk(.semibold, size: 11))
                                    .foregroundStyle(Color.red)
                            } else {
                                Text("Clean · 1/1")
                                    .font(.hostGrotesk(.medium, size: 11))
                                    .foregroundStyle(Color.cobaltBlue)
                            }
                        } else if isSkipped {
                            Text("Skipped")
                                .font(.hostGrotesk(.medium, size: 11))
                                .foregroundStyle(Color.mutedText)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2.5)
                                .background(Color.pageGround)
                                .clipShape(Capsule())
                        } else {
                            let target = max(1, habit.targetValue)
                            let current = log?.progressValue ?? (isCompleted ? target : 0)
                            let label = target > 1 ? "\(current)/\(target) \(habit.unit)" : (isCompleted ? "1/1" : "0/1")
                            Text(label)
                                .font(.hostGrotesk(.medium, size: 11))
                                .monospacedDigit()
                                .contentTransition(.numericText())
                                .foregroundStyle(isCompleted ? Color.cobaltBlue : Color.mutedText)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2.5)
                                .background(isCompleted ? Color.cobaltBlue.opacity(0.12) : Color.pageGround)
                                .clipShape(Capsule())
                        }

                        if !habit.groupName.isEmpty && habit.groupName != "General" {
                            Text(habit.groupName)
                                .font(.hostGrotesk(.medium, size: 10))
                                .foregroundStyle(Color.secondaryText)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2.5)
                                .background(Color.pageGround)
                                .clipShape(Capsule())
                        }

                        ForEach(habit.tags, id: \.self) { tag in
                            Text("#\(tag)")
                                .font(.hostGrotesk(.medium, size: 10))
                                .foregroundStyle(Color.cobaltBlue)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2.5)
                                .background(Color.cobaltBlue.opacity(0.08))
                                .clipShape(Capsule())
                        }

                        if habit.timeRange != "anytime" && !habit.timeRange.isEmpty {
                            Text(habit.timeRange.capitalized)
                                .font(.hostGrotesk(.medium, size: 10))
                                .foregroundStyle(Color.mutedText)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2.5)
                                .background(Color.pageGround)
                                .clipShape(Capsule())
                        }

                        let times = habit.reminderTimes
                        if let firstTime = times.first {
                            HStack(spacing: 3) {
                                Image(systemName: times.count > 1 ? "bell.badge.fill" : "bell.fill")
                                    .font(.system(size: 9))
                                    .foregroundStyle(Color.cobaltBlue)
                                Text(firstTime.formattedDisplay + (times.count > 1 ? " · \(times.count)×" : ""))
                                    .font(.hostGrotesk(.medium, size: 10))
                                    .monospacedDigit()
                                    .foregroundStyle(Color.secondaryText)
                            }
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2.5)
                            .background(Color.pageGround)
                            .clipShape(Capsule())
                        }

                        if let memo = log?.memo, !memo.isEmpty {
                            HStack(spacing: 3) {
                                Image(systemName: "note.text")
                                    .font(.system(size: 9))
                                    .foregroundStyle(Color.cobaltBlue)
                                Text(memo)
                                    .font(.hostGrotesk(.regular, size: 10))
                                    .foregroundStyle(Color.secondaryText)
                                    .lineLimit(1)
                            }
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2.5)
                            .background(Color.pageGround)
                            .clipShape(Capsule())
                        }

                        if let onInspect {
                            Button {
                                onInspect()
                            } label: {
                                HStack(spacing: 3) {
                                    Image(systemName: "chart.bar")
                                        .font(.system(size: 9))
                                        .foregroundStyle(Color.cobaltBlue)
                                    Text("Insights")
                                        .font(.hostGrotesk(.medium, size: 10))
                                        .foregroundStyle(Color.secondaryText)
                                }
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2.5)
                                .background(Color.pageGround)
                                .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    if habit.type == .build && habit.targetValue > 1 && !isSkipped {
                        let target = max(1, habit.targetValue)
                        let current = log?.progressValue ?? (isCompleted ? target : 0)
                        let ratio = min(1.0, Double(current) / Double(target))
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule()
                                    .fill(Color.pageGround)
                                Capsule()
                                    .fill(Color.cobaltBlue)
                                    .frame(width: max(0, geo.size.width * CGFloat(ratio)))
                            }
                        }
                        .frame(height: 3)
                        .padding(.top, 2)
                    }
                }

                Spacer(minLength: 8)

                // Right: Tabular streak count + direct check-in circle button
                VStack(spacing: 3) {
                    if streakCount > 0 {
                        HStack(spacing: 2) {
                            Image(systemName: "flame.fill")
                                .font(.system(size: 9))
                                .foregroundStyle(isCompleted ? Color.cobaltBlue : Color.mutedText)
                            Text("\(streakCount)d")
                                .font(.hostGrotesk(.semibold, size: 11))
                                .monospacedDigit()
                                .contentTransition(.numericText())
                                .foregroundStyle(isCompleted ? Color.cobaltBlue : Color.mutedText)
                        }
                    } else {
                        Text(" ")
                            .font(.hostGrotesk(.semibold, size: 11))
                    }

                    Button {
                        triggerCheckIn()
                    } label: {
                        CompletionCircle(
                            isCompleted: isCompleted,
                            isQuit: habit.type == .quit,
                            isSlip: isSlip
                        )
                    }
                    .buttonStyle(AppPillButtonStyle())
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(
                (habit.type == .quit && isSlip)
                ? Color.red.opacity(0.08)
                : (isCompleted ? Color.cobaltBlue.opacity(0.08) : Color.cardSurface)
            )
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(
                        (habit.type == .quit && isSlip)
                        ? Color.negativeRed.opacity(0.32)
                        : (isCompleted ? Color.cobaltBlue.opacity(0.28) : Color.hairline.opacity(0.6)),
                        lineWidth: 1
                    )
            )
            .scaleEffect(isPressed ? 0.985 : 1.0)
            .contentShape(Rectangle())
            .offset(x: dragOffset)
            .onTapGesture {
                if checkInMethod == "swipe" {
                    onEdit?()
                } else {
                    triggerCheckIn()
                }
            }
            .onLongPressGesture(minimumDuration: 0.01, pressing: { pressing in
                guard !reduceMotion else { return }
                withAnimation(.snappySpring) {
                    isPressed = pressing
                }
            }, perform: {})
            .simultaneousGesture(horizontalSwipeGesture)
        }
        .sensoryFeedback(.selection, trigger: crossedSwipeThreshold)
        .sensoryFeedback(.impact, trigger: isCompleted || isSlip)
        .contextMenu {
            if let onInspect {
                Button {
                    onInspect()
                } label: {
                    Label("Habit Insights & Notes", systemImage: "chart.bar")
                }
            }
            if let onStartTimer, habit.type == .build {
                Button {
                    onStartTimer()
                } label: {
                    Label("Focus Timer", systemImage: "timer")
                }
            }
            if let onSkip, habit.type == .build {
                Button {
                    onSkip()
                } label: {
                    Label(
                        isSkipped ? "Unskip Today" : (isSubscribed ? "Skip Today" : "Skip Today (Pro)"),
                        systemImage: "forward.frame"
                    )
                }
            }
            if let onEdit {
                Button {
                    onEdit()
                } label: {
                    Label("Edit Habit & Reminder", systemImage: "bell")
                }
            }
        }
        .animation(reduceMotion ? .none : .snappySpring, value: isCompleted || isSlip)
    }
}
