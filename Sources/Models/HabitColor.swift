import SwiftUI

/// The colour a habit wears everywhere: its icon, check mark, calendar and charts.
/// Keep the keys and rules in step with HabitColor.kt on Android.
enum HabitColor: String, CaseIterable, Identifiable, Sendable {
    case blue, sky, teal, green, amber, coral, pink, violet

    var id: String { rawValue }
    var label: String { rawValue.capitalized }

    var color: Color {
        switch self {
        case .blue: Color(rgb: 0x2F6BFF)
        case .sky: Color(rgb: 0x0E8FCB)
        case .teal: Color(rgb: 0x0A968B)
        case .green: Color(rgb: 0x2C9A53)
        case .amber: Color(rgb: 0xC97A00)
        case .coral: Color(rgb: 0xE5573F)
        case .pink: Color(rgb: 0xD8457F)
        case .violet: Color(rgb: 0x7A5AF0)
        }
    }

    /// Soft background for an icon in this colour.
    var tint: Color { color.opacity(0.13) }

    /// Matched against the icon's name first, then the habit's title. First hit wins.
    private static let rules: [(HabitColor, [String])] = [
        (.sky, ["water", "hydrat", "drink", "swim", "coffee", "tea"]),
        (.violet, ["sleep", "bed", "meditat", "yoga", "mindful", "breath", "calm", "pray", "church", "bible", "quran"]),
        (.green, ["walk", "step", "hike", "bike", "cycl", "eat", "diet", "salad", "fruit", "veg", "meal", "save", "money", "budget"]),
        (.coral, ["run", "jog", "gym", "workout", "exercise", "lift", "train", "burn", "calorie", "weight", "stretch", "stand"]),
        (.amber, ["book", "read", "library", "sun", "morning", "wake", "energy"]),
        (.pink, ["heart", "love", "gratitude", "write", "journal", "diary", "music", "guitar", "piano", "art", "draw", "paint", "family", "friend"]),
        (.teal, ["study", "learn", "language", "code", "vitamin", "med", "teeth", "skin", "clean", "tidy", "chore"])
    ]

    static func of(customIcon: String, title: String) -> HabitColor {
        if let picked = HabitIconCode.color(customIcon) { return picked }
        let icon = HabitIconCode.icon(customIcon)
        let iconName = icon.hasPrefix("icon:") ? String(icon.dropFirst(5)) : icon
        return match(iconName.lowercased()) ?? match(title.lowercased()) ?? .blue
    }

    private static func match(_ text: String) -> HabitColor? {
        // Whole words by their start, so "art" doesn't match "start"
        let words = text.split { !$0.isLetter && !$0.isNumber }
        return rules.first { _, stems in stems.contains { stem in words.contains { $0.hasPrefix(stem) } } }?.0
    }
}

extension Habit {
    var color: HabitColor { HabitColor.of(customIcon: customIcon, title: title) }
}

/// `customIcon` holds the icon and, after a '#', the colour the user picked: "icon:water#teal".
/// Sharing one field means the colour syncs and is backed up without a database change.
enum HabitIconCode {
    static func icon(_ code: String) -> String {
        guard color(code) != nil, let mark = code.lastIndex(of: "#") else { return code }
        return String(code[..<mark])
    }

    static func color(_ code: String) -> HabitColor? {
        guard let mark = code.lastIndex(of: "#") else { return nil }
        return HabitColor(rawValue: String(code[code.index(after: mark)...]))
    }

    static func combine(icon: String, color: HabitColor?) -> String {
        guard let color else { return icon }
        return "\(icon)#\(color.rawValue)"
    }
}
