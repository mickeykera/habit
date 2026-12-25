import WidgetKit
import SwiftUI
import Foundation

/// Written by the app, one per day (see `LocalJSONStore`).
struct HabitWidgetSnapshot: Codable, Sendable {
    struct Item: Codable, Sendable {
        let title: String
        let state: String
        let color: String
    }

    let dateLabel: String
    let completed: Int
    let total: Int
    let items: [Item]
    let message: String?

    static let empty = HabitWidgetSnapshot(
        dateLabel: "Today",
        completed: 0,
        total: 0,
        items: [],
        message: "Open HabitTracker to see your habits"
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
                items: [
                    .init(title: "Read a book", state: "open", color: "amber"),
                    .init(title: "Meditate", state: "open", color: "violet"),
                    .init(title: "Drink water", state: "done", color: "sky"),
                    .init(title: "Walk", state: "done", color: "green")
                ],
                message: nil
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
    @Environment(\.widgetFamily) private var family

    private let ink = widgetColor(0x0F1B33)
    private let softInk = widgetColor(0x46536E)

    var body: some View {
        let snapshot = entry.snapshot
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text(snapshot.dateLabel).font(.system(size: 14, weight: .semibold)).foregroundStyle(ink)
                Spacer(minLength: 4)
                if snapshot.total > 0 {
                    Text(family == .systemSmall ? "\(snapshot.completed)/\(snapshot.total)" : "\(snapshot.completed) of \(snapshot.total)")
                        .font(.system(size: 13, weight: .medium))
                        .monospacedDigit()
                        .foregroundStyle(softInk)
                }
            }
            .lineLimit(1)
            if let message = snapshot.message {
                Text(message).font(.system(size: 13)).foregroundStyle(softInk).padding(.top, 8)
            } else {
                progressBar(snapshot)
                VStack(alignment: .leading, spacing: 7) {
                    ForEach(Array(snapshot.items.prefix(4).enumerated()), id: \.offset) { _, item in row(item) }
                }
            }
            Spacer(minLength: 0)
        }
        .containerBackground(.white, for: .widget)
    }

    private func progressBar(_ snapshot: HabitWidgetSnapshot) -> some View {
        Capsule()
            .fill(widgetColor(0xE6EAF2))
            .overlay(alignment: .leading) {
                GeometryReader { geometry in
                    Capsule()
                        .fill(widgetColor(0x0055FF))
                        .frame(width: geometry.size.width * Double(snapshot.completed) / Double(max(1, snapshot.total)))
                }
            }
            .frame(height: 6)
            .padding(.vertical, 9)
            .accessibilityHidden(true)
    }

    private func row(_ item: HabitWidgetSnapshot.Item) -> some View {
        let (icon, tint): (String, Color) = switch item.state {
        case "done": ("checkmark.circle.fill", habitColor(item.color))
        case "slipped": ("xmark.circle.fill", widgetColor(0xD92D3A))
        case "skipped": ("minus.circle.fill", widgetColor(0x66718A))
        default: ("circle", habitColor(item.color))
        }
        return HStack(spacing: 8) {
            Image(systemName: icon).font(.system(size: 15, weight: .medium)).foregroundStyle(tint)
            Text(item.title).font(.system(size: 13, weight: .medium)).foregroundStyle(ink).lineLimit(1)
        }
    }

    /// Same colours as `HabitColor` in the app.
    private func habitColor(_ key: String) -> Color {
        switch key {
        case "sky": widgetColor(0x0E8FCB)
        case "teal": widgetColor(0x0A968B)
        case "green": widgetColor(0x2C9A53)
        case "amber": widgetColor(0xC97A00)
        case "coral": widgetColor(0xE5573F)
        case "pink": widgetColor(0xD8457F)
        case "violet": widgetColor(0x7A5AF0)
        default: widgetColor(0x2F6BFF)
        }
    }
}

private func widgetColor(_ rgb: UInt32) -> Color {
    Color(
        .sRGB,
        red: Double(rgb >> 16 & 0xFF) / 255,
        green: Double(rgb >> 8 & 0xFF) / 255,
        blue: Double(rgb & 0xFF) / 255
    )
}

@main
struct HabitTrackerWidget: Widget {
    let kind: String = "HabitTrackerWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: HabitWidgetProvider()) { entry in
            HabitTrackerWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("Today's habits")
        .description("See what is done and what is left today.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
