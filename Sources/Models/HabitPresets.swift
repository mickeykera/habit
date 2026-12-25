import Foundation

enum HabitPresetCategory: String, CaseIterable, Identifiable, Sendable {
    case popular = "Popular"
    case health = "Health"
    case sports = "Sports"
    case lifestyle = "Lifestyle"
    case time = "Time"
    case quit = "Quit"

    var id: String { rawValue }
}

struct HabitPreset: Identifiable, Hashable, Sendable {
    let id: String
    let title: String
    let description: String
    let categories: [HabitPresetCategory]
    let customIcon: String
    let groupName: String
    let type: HabitType
    let goalPeriodType: String
    let goalPeriodDays: Int
    let targetValue: Int
    let unit: String
    let timeRange: String

    static let selectableIcons: [(key: String, label: String, symbol: String)] = [
        ("water", "Water", "drop.fill"),
        ("walk", "Walk", "figure.walk"),
        ("run", "Run", "figure.run"),
        ("bike", "Cycling", "bicycle"),
        ("gym", "Workout", "dumbbell.fill"),
        ("stand", "Stand", "figure.stand"),
        ("sleep", "Sleep", "bed.double.fill"),
        ("meditation", "Meditate", "figure.mind.and.body"),
        ("calorie", "Active Cal", "bolt.fill"),
        ("burn", "Burn Cal", "flame.fill"),
        ("weight", "Weight", "scalemass.fill"),
        ("book", "Book", "book.fill"),
        ("library", "Library", "books.vertical.fill"),
        ("church", "Church", "building.columns.fill"),
        ("pray", "Faith", "sparkles"),
        ("study", "Study", "graduationcap.fill"),
        ("alcohol", "No Alcohol", "wineglass"),
        ("coffee", "Caffeine", "cup.and.saucer.fill"),
        ("smoke", "No Smoke", "lungs.fill"),
        ("phone", "No Screen", "iphone.slash"),
        ("eat", "Diet", "fork.knife"),
        ("vitamins", "Meds", "pills.fill"),
        ("code", "Code", "laptopcomputer"),
        ("write", "Journal", "pencil.line"),
        ("work", "Focus", "briefcase.fill"),
        ("save", "Save", "banknote.fill"),
        ("music", "Music", "music.note"),
        ("art", "Art", "paintbrush.fill"),
        ("family", "People", "person.2.fill"),
        ("star", "Star", "star.fill"),
        ("block", "Quit", "hand.raised.fill")
    ]

    static let selectableEmojis: [String] = [
        "💧", "🚶", "🏃", "🚴", "💪", "🧘", "😴", "🧍",
        "🔥", "⚡", "⚖️", "📚", "📖", "⛪", "🙏", "🎓",
        "☕", "🍷", "🚭", "📱", "✍️", "💻", "🎵", "🎨",
        "💰", "🥗", "💊", "🧹", "✨", "⭐", "❤️", "🌞"
    ]

    static func symbol(for customIcon: String) -> String? {
        let code = HabitIconCode.icon(customIcon)
        guard code.hasPrefix("icon:") else { return nil }
        let key = String(code.dropFirst("icon:".count))
        return selectableIcons.first(where: { $0.key == key })?.symbol ?? key
    }

    static let all: [HabitPreset] = [
        HabitPreset(id: "walk", title: "Walk", description: "Get moving with a brisk daily walk.", categories: [.popular, .sports, .health], customIcon: "icon:walk", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 30, unit: "min", timeRange: "anytime"),
        HabitPreset(id: "sleep", title: "Sleep", description: "Rest well to recharge body and mind.", categories: [.popular, .health, .lifestyle, .time], customIcon: "icon:sleep", groupName: "Evening", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 8, unit: "hr", timeRange: "evening"),
        HabitPreset(id: "drink_water", title: "Drink Water", description: "Stay hydrated throughout the day.", categories: [.popular, .health, .lifestyle], customIcon: "icon:water", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 8, unit: "glasses", timeRange: "anytime"),
        HabitPreset(id: "meditation", title: "Meditation", description: "Take quiet mindful minutes to reset.", categories: [.popular, .health, .lifestyle, .time], customIcon: "icon:meditation", groupName: "Mind & Faith", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 10, unit: "min", timeRange: "morning"),
        HabitPreset(id: "run", title: "Run", description: "Build endurance with a steady run.", categories: [.popular, .sports], customIcon: "icon:run", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 3, unit: "km", timeRange: "morning"),
        HabitPreset(id: "stand", title: "Stand", description: "Stand up and stretch regularly during the day.", categories: [.health, .lifestyle, .time], customIcon: "icon:stand", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 8, unit: "times", timeRange: "anytime"),
        HabitPreset(id: "cycling", title: "Cycling", description: "Outdoor or stationary bike cardio session.", categories: [.sports], customIcon: "icon:bike", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 30, unit: "min", timeRange: "afternoon"),
        HabitPreset(id: "workout", title: "Workout", description: "Strength or full-body training session.", categories: [.popular, .sports, .time], customIcon: "icon:gym", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 45, unit: "min", timeRange: "anytime"),
        HabitPreset(id: "active_calorie", title: "Active Calorie", description: "Hit your active movement energy goal.", categories: [.health, .sports], customIcon: "icon:calorie", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 400, unit: "kcal", timeRange: "anytime"),
        HabitPreset(id: "burn_calorie", title: "Burn Calorie", description: "Burn daily calories through activity.", categories: [.health, .sports], customIcon: "icon:burn", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 500, unit: "kcal", timeRange: "anytime"),
        HabitPreset(id: "exercise", title: "Exercise", description: "Stay consistent with daily physical exercise.", categories: [.popular, .sports, .time], customIcon: "icon:gym", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 30, unit: "min", timeRange: "anytime"),
        HabitPreset(id: "read_book", title: "Read a Book", description: "Read a few pages every day to keep learning.", categories: [.popular, .lifestyle, .time], customIcon: "icon:book", groupName: "Work & Study", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 20, unit: "pages", timeRange: "evening"),
        HabitPreset(id: "drink_less_alcohol", title: "Drink Less Alcohol", description: "Avoid alcohol or stay strictly within your limit.", categories: [.quit], customIcon: "icon:alcohol", groupName: "Health & Fitness", type: .quit, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 1, unit: "drinks", timeRange: "evening"),
        HabitPreset(id: "drink_less_caffeine", title: "Drink Less Caffeine", description: "Cut back on coffee and caffeinated drinks.", categories: [.quit], customIcon: "icon:coffee", groupName: "Health & Fitness", type: .quit, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 1, unit: "cups", timeRange: "morning"),
        HabitPreset(id: "log_weight", title: "Log Weight", description: "Track your body weight consistently.", categories: [.health, .lifestyle], customIcon: "icon:weight", groupName: "Health & Fitness", type: .build, goalPeriodType: "day", goalPeriodDays: 1, targetValue: 1, unit: "times", timeRange: "morning")
    ]

    static func forCategory(_ category: HabitPresetCategory) -> [HabitPreset] {
        all.filter { $0.categories.contains(category) }
    }
}
