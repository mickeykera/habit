import SwiftUI

struct WeekStripView: View {
    @Binding var selectedDate: Date

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var weekNamespace
    @State private var weekOffset: Int = 0

    private let calendar: Calendar = {
        var cal = Calendar.current
        cal.firstWeekday = 2 // Monday start (Mo..Su)
        return cal
    }()

    private let dayLabels = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]

    private var currentWeekDates: [Date] {
        let today = calendar.startOfDay(for: Date.now)
        guard let baseWeekInterval = calendar.dateInterval(of: .weekOfYear, for: today) else {
            return []
        }
        guard let shiftedWeekStart = calendar.date(byAdding: .weekOfYear, value: weekOffset, to: baseWeekInterval.start) else {
            return []
        }
        return (0..<7).compactMap { dayOffset in
            calendar.date(byAdding: .day, value: dayOffset, to: shiftedWeekStart)
        }
    }

    var body: some View {
        HStack(spacing: 4) {
            ForEach(currentWeekDates, id: \.self) { date in
                let weekdayIndex = (calendar.component(.weekday, from: date) + 5) % 7 // Monday = 0 .. Sunday = 6
                let dayNumber = calendar.component(.day, from: date)
                let isSelected = calendar.isDate(date, inSameDayAs: selectedDate)
                let isToday = calendar.isDateInToday(date)

                Button {
                    withAnimation(reduceMotion ? .none : .snappySpring) {
                        selectedDate = calendar.startOfDay(for: date)
                    }
                } label: {
                    VStack(spacing: 5) {
                        Text(dayLabels[weekdayIndex])
                            .font(.hostGrotesk(isSelected ? .semibold : .medium, size: 11))
                            .foregroundStyle(isSelected ? Color.cobaltBlue : Color.mutedText)

                        ZStack {
                            if isSelected {
                                Circle()
                                    .strokeBorder(Color.cobaltBlue, lineWidth: 2)
                                    .background(Circle().fill(Color.cobaltBlue.opacity(0.12)))
                                    .frame(width: 30, height: 30)
                                    .matchedGeometryEffect(id: "selectedWeekCircle", in: weekNamespace)

                                Text("\(dayNumber)")
                                    .font(.hostGrotesk(.semibold, size: 13))
                                    .monospacedDigit()
                                    .contentTransition(.numericText())
                                    .foregroundStyle(Color.cobaltBlue)
                            } else {
                                Circle()
                                    .fill(isToday ? Color.cardSurface : Color.clear)
                                    .frame(width: 30, height: 30)

                                Text("\(dayNumber)")
                                    .font(.hostGrotesk(.medium, size: 13))
                                    .monospacedDigit()
                                    .contentTransition(.numericText())
                                    .foregroundStyle(isToday ? Color.cobaltBlue : Color.primaryText)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .frame(height: 62)
                    .background {
                        if isSelected {
                            Capsule()
                                .fill(Color.cardSurface)
                                .matchedGeometryEffect(id: "selectedWeekCapsule", in: weekNamespace)
                        }
                    }
                }
                .buttonStyle(AppPillButtonStyle())
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 4)
        .background(Color.pageGround)
        .simultaneousGesture(
            DragGesture(minimumDistance: 36, coordinateSpace: .local)
                .onEnded { value in
                    let dx = value.translation.width
                    let dy = value.translation.height
                    guard abs(dx) > abs(dy) * 1.25 else { return }

                    if dx < -40 {
                        withAnimation(reduceMotion ? .none : .snappySpring) {
                            weekOffset += 1
                            if let newDate = calendar.date(byAdding: .weekOfYear, value: 1, to: selectedDate) {
                                selectedDate = calendar.startOfDay(for: newDate)
                            }
                        }
                    } else if dx > 40 {
                        withAnimation(reduceMotion ? .none : .snappySpring) {
                            weekOffset -= 1
                            if let newDate = calendar.date(byAdding: .weekOfYear, value: -1, to: selectedDate) {
                                selectedDate = calendar.startOfDay(for: newDate)
                            }
                        }
                    }
                }
        )
        .onChange(of: selectedDate) { _, newValue in
            // Compare week starts: Sunday to Monday is one day but already another week
            let dayDiff = calendar.dateComponents(
                [.day],
                from: DayKey.weekStart(for: .now),
                to: DayKey.weekStart(for: newValue)
            ).day ?? 0
            let weekDiff = dayDiff / 7
            if weekDiff != weekOffset {
                weekOffset = weekDiff
            }
        }
    }
}

#Preview {
    @Previewable @State var date = Date.now
    WeekStripView(selectedDate: $date)
        .background(Color.pageGround)
}
