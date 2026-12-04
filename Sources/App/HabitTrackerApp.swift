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
                .preferredColorScheme(.light)
                .tint(Color.cobaltBlue)
                .environment(syncService)
                .environment(adManager)
                .environment(subscriptionManager)
        }
        .modelContainer(for: [Habit.self, HabitLog.self])
    }
}
