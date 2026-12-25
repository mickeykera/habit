import Foundation

/// Sensible amounts per unit for the goal control. Keep in step with HabitAmount.kt on Android.
enum HabitAmount {
    static let maximum = 99_999
    static let units = ["times", "min", "hr", "glasses", "pages", "steps", "km", "kcal", "cups", "kg"]

    private static func profile(_ unit: String) -> (step: Int, standard: Int, quick: [Int]) {
        switch unit.trimmingCharacters(in: .whitespaces).lowercased() {
        case "min": (5, 30, [5, 10, 15, 20, 30, 45, 60, 90])
        case "hr": (1, 1, [1, 2, 3, 4, 6, 8])
        case "glasses": (1, 8, [4, 6, 8, 10, 12])
        case "pages": (5, 10, [5, 10, 20, 30, 50])
        case "steps": (500, 8_000, [3_000, 5_000, 8_000, 10_000, 12_000])
        case "km": (1, 3, [1, 2, 3, 5, 10])
        case "kcal": (50, 300, [100, 200, 300, 400, 500])
        default: (1, 1, [1, 2, 3, 5, 10])
        }
    }

    /// Time is done in one go, so a tap completes it; everything else counts up.
    static func completesInOneTap(_ unit: String) -> Bool {
        ["min", "hr"].contains(unit.trimmingCharacters(in: .whitespaces).lowercased())
    }

    /// Progress after one tap on a habit that isn't done yet.
    static func afterTap(_ progress: Int, target: Int, unit: String) -> Int {
        completesInOneTap(unit) ? target : min(target, progress + profile(unit).step)
    }

    static func standard(for unit: String) -> Int { profile(unit).standard }

    static func quickPicks(for unit: String) -> [Int] { profile(unit).quick }

    /// Next round amount for the unit: 32 min goes to 35, then 40.
    static func increase(_ value: Int, unit: String) -> Int {
        let step = profile(unit).step
        return min((value / step + 1) * step, maximum)
    }

    static func decrease(_ value: Int, unit: String) -> Int {
        let step = profile(unit).step
        return max((value - 1) / step * step, 1)
    }
}
