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
    private static let snapshotKey = "habit_widget_snapshot_json"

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
        completion(HabitWidgetEntry(date: .now, snapshot: loadSnapshot()))
    }

    func getTimeline(in context: Context, completion: @escaping @Sendable (Timeline<HabitWidgetEntry>) -> Void) {
        let entry = HabitWidgetEntry(date: .now, snapshot: loadSnapshot())
        let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: .now) ?? .now.addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
    }

    private func loadSnapshot() -> HabitWidgetSnapshot {
        let defaults = UserDefaults(suiteName: Self.suiteName) ?? UserDefaults.standard
        guard let data = defaults.data(forKey: Self.snapshotKey),
              let decoded = try? JSONDecoder().decode(HabitWidgetSnapshot.self, from: data) else {
            return .empty
        }
        return decoded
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
