import SwiftUI

/// How one day of a habit is painted in every calendar and heat map.
func dayColor(_ status: DayStatus?, _ color: Color) -> Color {
    switch status {
    case .completed: color
    case .slipped: .negativeRed
    case .skipped: color.opacity(0.28)
    case .missed: .trackSurface
    case .notScheduled: .fieldSurface
    case nil: .clear
    }
}

/// Weeks as columns, Monday on top, always as wide as its container.
struct HeatGrid: View {
    let weeks: [[DayStatus?]]
    let color: Color
    let description: String

    var body: some View {
        Canvas { context, size in
            let pitch = size.width / CGFloat(max(1, weeks.count))
            let cell = pitch * 0.82
            for (column, week) in weeks.enumerated() {
                for (row, status) in week.enumerated() where status != nil {
                    let frame = CGRect(x: CGFloat(column) * pitch, y: CGFloat(row) * pitch, width: cell, height: cell)
                    context.fill(Path(roundedRect: frame, cornerRadius: cell * 0.28), with: .color(dayColor(status, color)))
                }
            }
        }
        .aspectRatio(CGFloat(max(1, weeks.count)) / 7, contentMode: .fit)
        .accessibilityElement()
        .accessibilityLabel(description)
    }
}

/// Whole Monday-based weeks from `from` to `to`; days outside that range stay empty.
func statusWeeks(_ days: HabitDayEvaluator, from: Date, to: Date) -> [[DayStatus?]] {
    let calendar = Calendar.current
    var monday = DayKey.weekStart(for: from)
    var weeks: [[DayStatus?]] = []
    while monday <= to {
        weeks.append((0..<7).map { offset in
            guard let day = calendar.date(byAdding: .day, value: offset, to: monday), day >= from, day <= to else { return nil }
            return days.status(on: day)
        })
        guard let next = calendar.date(byAdding: .day, value: 7, to: monday) else { break }
        monday = next
    }
    return weeks
}

/// Completion per day, week or month as bars on a shared 0-100% scale.
struct RateBars: View {
    let rates: [Double]
    var labels: [String] = []
    let color: Color
    let description: String
    var height: CGFloat = 120
    var highlighted: Int?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: rates.count > 8 ? 6 : 10) {
            ForEach(rates.indices, id: \.self) { index in
                let rate = min(max(rates[index], 0), 1)
                VStack(spacing: 6) {
                    RoundedRectangle(cornerRadius: 8)
                        .fill(Color.fieldSurface)
                        .overlay(alignment: .bottom) {
                            if rate > 0 {
                                RoundedRectangle(cornerRadius: 8).fill(color).frame(height: height * max(rate, 0.05))
                            }
                        }
                        .clipShape(.rect(cornerRadius: 8))
                        .frame(height: height)
                    if labels.indices.contains(index) {
                        Text(labels[index])
                            .text(AppType.caption, index == highlighted ? color : .mutedText)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                }
                .frame(maxWidth: .infinity)
            }
        }
        .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: rates)
        .accessibilityElement()
        .accessibilityLabel(description)
    }
}

/// Steps through weeks, months or years.
struct PeriodStepper: View {
    let label: String
    var canGoNext = true
    let onPrevious: () -> Void
    let onNext: () -> Void

    var body: some View {
        HStack {
            AppIconButton(icon: "chevron.left", label: "Previous", action: onPrevious)
            Text(label).text(AppType.section).lineLimit(1).frame(maxWidth: .infinity)
            AppIconButton(icon: "chevron.right", label: "Next", action: onNext).disabled(!canGoNext)
        }
    }
}

func percent(_ rate: Double) -> String { "\(Int((rate * 100).rounded()))%" }

func dayCount(_ days: Int) -> String { days == 1 ? "1 day" : "\(days) days" }

/// Narrow weekday names, Monday first, in the phone's language.
func weekdayInitials() -> [String] { mondayFirst(Calendar.current.veryShortStandaloneWeekdaySymbols) }

func mondayFirst(_ symbols: [String]) -> [String] { Array(symbols.dropFirst() + symbols.prefix(1)) }

extension Date {
    /// The date written with the given parts, in the phone's language and order.
    func written(_ template: String) -> String {
        let formatter = DateFormatter()
        formatter.setLocalizedDateFormatFromTemplate(template)
        return formatter.string(from: self)
    }
}
