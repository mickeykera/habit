import SwiftUI
import SwiftData
import FirebaseCore

@main
struct HabitTrackerApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @State private var syncService = SupabaseSyncService()
    @State private var adManager = AdManager()
    @State private var subscriptionManager = SubscriptionManager()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(syncService)
                .environment(adManager)
                .environment(subscriptionManager)
        }
        .modelContainer(for: [Habit.self, HabitLog.self])
    }
}
