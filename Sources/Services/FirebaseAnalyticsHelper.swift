import Foundation
import FirebaseCore
import FirebaseAnalytics

public enum FirebaseAnalyticsHelper {
    /// Logs a custom Analytics event: logEvent("habit_completed") with parameter "habit_type".
    public static func logHabitCompleted(habitType: String = "Exercise") {
        guard FirebaseApp.app() != nil else { return }
        Analytics.logEvent("habit_completed", parameters: [
            "habit_type": habitType
        ])
    }
}
