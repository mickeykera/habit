import SwiftUI
import SwiftData

enum AppTab: Int, CaseIterable, Sendable {
    case today = 0
    case calendar = 1
    case friends = 2
    case report = 3
    case settings = 4

    var icon: String {
        switch self {
        case .today: "checkmark.circle.fill"
        case .calendar: "calendar"
        case .friends: "person.2.fill"
        case .report: "chart.bar.fill"
        case .settings: "gearshape.fill"
        }
    }

    var title: String {
        switch self {
        case .today: "Today"
        case .calendar: "Calendar"
        case .friends: "Friends"
        case .report: "Report"
        case .settings: "Settings"
        }
    }
}

struct ContentView: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(AdManager.self) private var adManager
    @Environment(\.modelContext) private var modelContext
    @Environment(\.scenePhase) private var scenePhase
    @State private var selectedTab: AppTab = .today
    @State private var showAddHabitSheet = false
    @State private var showPaywallSheet = false
    @AppStorage("checkInMethod") private var checkInMethod: String = "tap"
    @AppStorage("hasChosenCheckInMethod") private var hasChosenCheckInMethod: Bool = false
    @AppStorage("wallpaperTheme") private var wallpaperTheme: String = "default"
    @AppStorage("safeLockEnabled") private var safeLockEnabled: Bool = false
    @State private var showCheckInPrompt = false
    @State private var isSafeLockUnlocked = !SafeLockHelper.isLockActive
    @State private var safeLockWindow = SafeLockWindow()

    private var isLocked: Bool {
        safeLockEnabled && !isSafeLockUnlocked && SafeLockHelper.isLockActive
    }

    var body: some View {
        VStack(spacing: 0) {
            TabView(selection: $selectedTab) {
                ForEach(AppTab.allCases, id: \.self) { tab in
                    screen(for: tab)
                        .toolbarBackground(Color.cardSurface, for: .tabBar)
                        .toolbarBackground(.visible, for: .tabBar)
                        .tabItem { Label(tab.title, systemImage: tab.icon) }
                        .tag(tab)
                }
            }
            .tint(.cobaltBlue)

            if !subscriptionManager.isSubscribed {
                BannerAdBar(isSubscribed: subscriptionManager.isSubscribed) {
                    showPaywallSheet = true
                }
            }
        }
        .background(Color.cardSurface.ignoresSafeArea())
        .preferredColorScheme(.light)
        .onChange(of: wallpaperTheme, initial: true) { _, id in Wallpaper.shared.id = id }
        .overlay {
            if isLocked {
                SafeLockScreen { isSafeLockUnlocked = true }
            }
        }
        // Sheets are drawn above the overlay, so the lock also gets a window of its own on top
        .onChange(of: isLocked, initial: true) { _, locked in
            if locked {
                safeLockWindow.show { isSafeLockUnlocked = true }
            } else {
                safeLockWindow.hide()
            }
        }
        .sheet(isPresented: $showAddHabitSheet) {
            AddHabitSheet()
        }
        .sheet(isPresented: $showPaywallSheet) {
            SubscriptionPaywallSheet()
        }
        .sheet(isPresented: $showCheckInPrompt) {
            CheckInMethodSheet(checkInMethod: $checkInMethod) { chosen in
                checkInMethod = chosen
                hasChosenCheckInMethod = true
                showCheckInPrompt = false
                LocalJSONStore.save(modelContext: modelContext)
            }
        }
        .onAppear {
            if !hasChosenCheckInMethod {
                showCheckInPrompt = true
            }
        }
        .task(id: syncService.isAuthenticated) {
            await subscriptionManager.refresh(syncService: syncService)
            LocalJSONStore.restoreIfNeeded(modelContext: modelContext)
            if syncService.isAuthenticated {
                await syncService.syncWithLocalStore(modelContext: modelContext)
            }
            LocalJSONStore.save(modelContext: modelContext)
            ReminderManager.rescheduleAll(modelContext: modelContext)
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .background && SafeLockHelper.isLockActive {
                isSafeLockUnlocked = false
            } else if phase == .active {
                DayClock.shared.refresh()
                if isLocked { safeLockWindow.show { isSafeLockUnlocked = true } }
                Task {
                    await subscriptionManager.updateEntitlements(syncService: syncService)
                    let sheetIsOpen = AdManager.topViewController()?.presentingViewController != nil
                    await syncService.syncOnReturn(modelContext: modelContext, removingDeleted: !sheetIsOpen)
                    ReminderManager.rescheduleAll(modelContext: modelContext)
                }
            }
        }
        .onOpenURL { url in
            Task {
                await syncService.handleAuthCallback(url: url)
                await subscriptionManager.refresh(syncService: syncService)
            }
        }
    }

    @ViewBuilder
    private func screen(for tab: AppTab) -> some View {
        switch tab {
        case .today: TodayView(onAdd: { showAddHabitSheet = true })
        case .calendar: CalendarView(onAdd: { showAddHabitSheet = true })
        case .friends: FriendsView(isActive: selectedTab == .friends)
        case .report: ReportView()
        case .settings: SettingsView()
        }
    }
}

#Preview {
    ContentView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
        .environment(SupabaseSyncService())
        .environment(AdManager())
        .environment(SubscriptionManager())
}
