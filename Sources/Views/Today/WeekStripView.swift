import SwiftUI

/// The selected week, Monday first. Each day's ring shows how much of it is done; swiping moves a
/// week at a time and keeps the weekday.
struct WeekStripView: View {
    @Binding var selectedDate: Date
    let today: Date
    let progress: (Date) -> Double

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let calendar = Calendar.current

    private var dates: [Date] {
        let monday = DayKey.weekStart(for: selectedDate)
        return (0..<7).compactMap { calendar.date(byAdding: .day, value: $0, to: monday) }
    }

    var body: some View {
        HStack(spacing: 0) {
            ForEach(dates, id: \.self) { date in dayButton(date) }
        }
        .padding(.horizontal, 12)
        .contentShape(.rect)
        .simultaneousGesture(
            DragGesture(minimumDistance: 24).onEnded { value in
                let move = value.translation
                guard abs(move.width) > abs(move.height) * 1.25, abs(move.width) >= 40 else { return }
                let weeks = move.width < 0 ? 7 : -7
                if let date = calendar.date(byAdding: .day, value: weeks, to: selectedDate) {
                    withAnimation(reduceMotion ? nil : .snappySpring) { selectedDate = calendar.startOfDay(for: date) }
                }
            }
        )
    }

    private func dayButton(_ date: Date) -> some View {
        let isSelected = calendar.isDate(date, inSameDayAs: selectedDate)
        let isToday = calendar.isDate(date, inSameDayAs: today)
        let isFuture = date > today
        let done = isFuture ? 0 : progress(date)
        return Button {
            selectedDate = calendar.startOfDay(for: date)
        } label: {
            VStack(spacing: 6) {
                Text(date.formatted(.dateTime.weekday(.abbreviated)))
                    .text(AppType.caption, isToday || isSelected ? .cobaltBlue : .mutedText)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                ProgressRing(progress: done, color: .cobaltBlue, size: 42, lineWidth: 3, track: isFuture ? .clear : .trackSurface) {
                    if isSelected { Circle().fill(Color.cobaltBlue).frame(width: 32, height: 32) }
                    Text("\(calendar.component(.day, from: date))")
                        .text(AppType.labelStrong, isSelected ? .cobaltLabel : isToday ? .cobaltBlue : isFuture ? .mutedText : .primaryText)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .frame(maxWidth: 30)
                }
            }
            .padding(.vertical, 6)
            .frame(maxWidth: .infinity)
            .contentShape(.rect)
        }
        .buttonStyle(AppPillButtonStyle())
        .accessibilityLabel(date.written("EEEEdMMMM"))
        .accessibilityValue(isFuture ? "" : "\(percent(done)) done")
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
