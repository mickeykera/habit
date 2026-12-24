import Foundation

/// Locale-independent day and timestamp conversions for storage, backups and the cloud.
/// (`DateFormatter` follows the device calendar, which would write e.g. Buddhist-era years.)
enum DayKey: Sendable {
    /// `yyyy-MM-dd` for the calendar day of `date`.
    static func string(from date: Date) -> String {
        let parts = gregorian.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }

    /// Start of the day for a `yyyy-MM-dd` string.
    static func date(from string: String) -> Date? {
        let parts = string.split(separator: "-").map { Int($0) }
        guard parts.count == 3, let year = parts[0], let month = parts[1], let day = parts[2],
              let date = gregorian.date(from: DateComponents(year: year, month: month, day: day)) else {
            return nil
        }
        return gregorian.startOfDay(for: date)
    }

    /// Parses ISO 8601 timestamps with or without fractional seconds.
    static func timestamp(from string: String) -> Date? {
        let whole = string.replacingOccurrences(of: #"\.\d+"#, with: "", options: .regularExpression)
        return ISO8601DateFormatter().date(from: whole)
    }

    /// Monday on or before `date`; weeks start on Monday throughout the app.
    static func weekStart(for date: Date) -> Date {
        let day = gregorian.startOfDay(for: date)
        let daysSinceMonday = (gregorian.component(.weekday, from: day) + 5) % 7
        return gregorian.date(byAdding: .day, value: -daysSinceMonday, to: day) ?? day
    }

    private static var gregorian: Calendar { Calendar(identifier: .gregorian) }
}
