import SwiftUI
import SwiftData
import FirebaseCore

@main
struct HabitTrackerApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @State private var syncService = SupabaseSyncService()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(syncService)
        }
        .modelContainer(for: [Habit.self, HabitLog.self])
    }
}
