import WidgetKit
import SwiftUI
import Foundation

struct HabitWidgetSnapshot: Codable, Sendable {
    let dateLabel: String
    let completed: Int
    let total: Int
    let lines: [String]

    static let empty = HabitWidgetSnapshot(
        dateLabel: "Today's Habits",
        completed: 0,
        total: 0,
        lines: ["Open HabitTracker to sync habits"]
    )
}

struct HabitWidgetEntry: TimelineEntry {
    let date: Date
    let snapshot: HabitWidgetSnapshot
}

struct HabitWidgetProvider: TimelineProvider {
    private static let suiteName = "group.com.legacy.HabitTracker"
    private static let snapshotKey = "habit_widget_days_json"

    func placeholder(in context: Context) -> HabitWidgetEntry {
        HabitWidgetEntry(
            date: .now,
            snapshot: HabitWidgetSnapshot(
                dateLabel: "Today",
                completed: 2,
                total: 4,
                lines: ["✓ Drink Water", "✓ Walk", "○ Read a Book", "○ Meditate"]
            )
        )
    }

    func getSnapshot(in context: Context, completion: @escaping @Sendable (HabitWidgetEntry) -> Void) {
        completion(HabitWidgetEntry(date: .now, snapshot: loadSnapshot(for: .now)))
    }

    func getTimeline(in context: Context, completion: @escaping @Sendable (Timeline<HabitWidgetEntry>) -> Void) {
        // One entry now and one at each coming midnight; the app reloads the timeline on every change
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        var entries = [HabitWidgetEntry(date: .now, snapshot: loadSnapshot(for: .now))]
        for offset in 1..<7 {
            guard let day = calendar.date(byAdding: .day, value: offset, to: today) else { continue }
            entries.append(HabitWidgetEntry(date: day, snapshot: loadSnapshot(for: day)))
        }
        completion(Timeline(entries: entries, policy: .atEnd))
    }

    private func loadSnapshot(for date: Date) -> HabitWidgetSnapshot {
        let defaults = UserDefaults(suiteName: Self.suiteName) ?? UserDefaults.standard
        guard let data = defaults.data(forKey: Self.snapshotKey),
              let days = try? JSONDecoder().decode([String: HabitWidgetSnapshot].self, from: data) else {
            return .empty
        }
        return days[Self.dayKey(for: date)] ?? .empty
    }

    /// Same `yyyy-MM-dd` key the app writes (see `DayKey`).
    private static func dayKey(for date: Date) -> String {
        let parts = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }
}

struct HabitTrackerWidgetEntryView: View {
    var entry: HabitWidgetProvider.Entry

    private let electricBlue = Color(red: 0x00 / 255.0, green: 0x55 / 255.0, blue: 0xFF / 255.0)
    private let cardSurface = Color(red: 0xF2 / 255.0, green: 0xF6 / 255.0, blue: 0xFF / 255.0)
    private let navySurface = Color(red: 0x0B / 255.0, green: 0x1A / 255.0, blue: 0x3B / 255.0)
    private let primaryText = Color(red: 0x0A / 255.0, green: 0x19 / 255.0, blue: 0x3A / 255.0)
    private let mutedText = Color(red: 0x56 / 255.0, green: 0x68 / 255.0, blue: 0x8F / 255.0)

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text("HabitTracker")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(navySurface)

                Spacer()

                Text("\(entry.snapshot.completed)/\(entry.snapshot.total)")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(electricBlue)
                    .clipShape(Capsule())
            }

            Text(entry.snapshot.dateLabel)
                .font(.system(size: 10, weight: .medium))
                .foregroundStyle(mutedText)

            VStack(alignment: .leading, spacing: 3) {
                ForEach(Array(entry.snapshot.lines.prefix(4).enumerated()), id: \.offset) { _, line in
                    Text(line)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(primaryText)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 0)
        }
        .padding(12)
        .containerBackground(.white, for: .widget)
    }
}

@main
struct HabitTrackerWidget: Widget {
    let kind: String = "HabitTrackerWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: HabitWidgetProvider()) { entry in
            HabitTrackerWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("Daily Habits")
        .description("Track your daily habit progress at a glance.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
