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
        case .today: "house.fill"
        case .calendar: "calendar"
        case .friends: "person.2.fill"
        case .report: "list.bullet.clipboard.fill"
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
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var navTabNamespace
    @State private var selectedTab: AppTab = .today
    @State private var showAddHabitSheet = false
    @State private var showPaywallSheet = false
    @AppStorage("checkInMethod") private var checkInMethod: String = "tap"
    @AppStorage("hasChosenCheckInMethod") private var hasChosenCheckInMethod: Bool = false
    @AppStorage("wallpaperTheme") private var wallpaperTheme: String = "default"
    @AppStorage("safeLockEnabled") private var safeLockEnabled: Bool = false
    @State private var showCheckInPrompt = false
    @State private var isSafeLockUnlocked = false
    @State private var safeLockAttempt = ""
    @State private var safeLockError = false
    @State private var safeLockFailures = 0
    @State private var safeLockCooldownUntil: Date? = nil

    var body: some View {
        VStack(spacing: 0) {
            if !subscriptionManager.isSubscribed {
                BannerAdBar(isSubscribed: subscriptionManager.isSubscribed) {
                    showPaywallSheet = true
                }
            }

            ZStack(alignment: .bottom) {
                Color.pageGround
                    .ignoresSafeArea()

                ZStack {
                    TodayView(onOpenSettings: {
                        withAnimation(reduceMotion ? .none : .snappySpring) {
                            selectedTab = .settings
                        }
                    })
                    .opacity(selectedTab == .today ? 1 : 0)
                    .scaleEffect(selectedTab == .today ? 1 : 0.985)
                    .allowsHitTesting(selectedTab == .today)

                    CalendarView()
                        .opacity(selectedTab == .calendar ? 1 : 0)
                        .scaleEffect(selectedTab == .calendar ? 1 : 0.985)
                        .allowsHitTesting(selectedTab == .calendar)

                    FriendsView(isActive: selectedTab == .friends)
                        .opacity(selectedTab == .friends ? 1 : 0)
                        .scaleEffect(selectedTab == .friends ? 1 : 0.985)
                        .allowsHitTesting(selectedTab == .friends)

                    ReportView()
                        .opacity(selectedTab == .report ? 1 : 0)
                        .scaleEffect(selectedTab == .report ? 1 : 0.985)
                        .allowsHitTesting(selectedTab == .report)

                    SettingsView()
                        .opacity(selectedTab == .settings ? 1 : 0)
                        .scaleEffect(selectedTab == .settings ? 1 : 0.985)
                        .allowsHitTesting(selectedTab == .settings)
                }
                .animation(reduceMotion ? .none : .snappySpring, value: selectedTab)
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                // Floating Pill Bottom Navigation Bar
                floatingNavigationBar
                    .padding(.horizontal, 24)
                    .padding(.bottom, 12)
            }

            if !subscriptionManager.isSubscribed {
                BannerAdBar(isSubscribed: subscriptionManager.isSubscribed) {
                    showPaywallSheet = true
                }
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .id("wallpaper-\(wallpaperTheme)")
        .overlay {
            if safeLockEnabled && SafeLockHelper.isLockActive && !isSafeLockUnlocked {
                ZStack {
                    Color.pageGround.ignoresSafeArea()
                    VStack(spacing: 16) {
                        ZStack {
                            Circle()
                                .fill(Color.navySurface)
                                .frame(width: 72, height: 72)

                            Image(systemName: "lock.shield.fill")
                                .font(.system(size: 32))
                                .foregroundStyle(Color.electricBlueBright)
                        }
                        Text("SafeLock")
                            .font(.hostGrotesk(.bold, size: 22))
                            .foregroundStyle(Color.primaryText)
                        Text("Enter your 4-digit PIN to unlock HabitTracker")
                            .font(.hostGrotesk(.regular, size: 13))
                            .foregroundStyle(Color.mutedText)
                        SecureField("4-digit PIN", text: $safeLockAttempt)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.center)
                            .padding(12)
                            .frame(width: 160)
                            .background(Color.cardSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                        if let cooldown = safeLockCooldownUntil, cooldown > .now {
                            let secs = Int(ceil(cooldown.timeIntervalSinceNow))
                            Text("Too many attempts. Try again in \(secs)s")
                                .font(.hostGrotesk(.medium, size: 12))
                                .foregroundStyle(Color.negativeRed)
                        } else if safeLockError {
                            Text("Incorrect PIN")
                                .font(.hostGrotesk(.medium, size: 12))
                                .foregroundStyle(Color.negativeRed)
                        }
                        Button("Unlock") {
                            if let cooldown = safeLockCooldownUntil, cooldown > .now {
                                return
                            }
                            if SafeLockHelper.verify(attempt: safeLockAttempt) {
                                isSafeLockUnlocked = true
                                safeLockError = false
                                safeLockFailures = 0
                                safeLockCooldownUntil = nil
                                safeLockAttempt = ""
                            } else {
                                safeLockFailures += 1
                                safeLockError = true
                                safeLockAttempt = ""
                                if safeLockFailures >= 5 {
                                    safeLockCooldownUntil = Date.now.addingTimeInterval(30)
                                    safeLockFailures = 0
                                }
                            }
                        }
                        .font(.hostGrotesk(.semibold, size: 15))
                        .foregroundStyle(Color.cobaltLabel)
                        .padding(.horizontal, 28)
                        .padding(.vertical, 10)
                        .background(Color.cobaltBlue)
                        .clipShape(Capsule())
                    }
                    .padding(24)
                }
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
                safeLockAttempt = ""
                safeLockError = false
            } else if phase == .active {
                Task {
                    await subscriptionManager.updateEntitlements(syncService: syncService)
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

    private var floatingNavigationBar: some View {
        HStack(spacing: 6) {
            ForEach(AppTab.allCases, id: \.self) { tab in
                let isSelected = selectedTab == tab

                if tab == .today && selectedTab == .today {
                    // Smart `+` Shortcut: Solid Royal Blue circular button to open AddHabitSheet
                    Button {
                        showAddHabitSheet = true
                    } label: {
                        ZStack {
                            Circle()
                                .fill(Color.cobaltBlue)
                                .frame(width: 44, height: 44)
                                .shadow(color: Color.cobaltBlue.opacity(0.28), radius: 8, y: 3)

                            Image(systemName: "plus")
                                .font(.system(size: 20, weight: .semibold))
                                .foregroundStyle(Color.cobaltLabel)
                        }
                    }
                    .buttonStyle(AppPillButtonStyle())
                    .frame(maxWidth: .infinity)
                    .transition(.scale(scale: 0.85).combined(with: .opacity))
                } else {
                    Button {
                        withAnimation(reduceMotion ? .none : .snappySpring) {
                            selectedTab = tab
                        }
                    } label: {
                        ZStack {
                            if isSelected {
                                Capsule()
                                    .fill(Color.cobaltBlue.opacity(0.14))
                                    .frame(height: 38)
                                    .matchedGeometryEffect(id: "activeNavPill", in: navTabNamespace)
                            }

                            Image(systemName: tab.icon)
                                .font(.system(size: 18, weight: isSelected ? .semibold : .regular))
                                .foregroundStyle(
                                    isSelected ? Color.cobaltBlue : Color.secondaryText
                                )
                                .scaleEffect(isSelected ? 1.06 : 1.0)
                                .frame(width: 44, height: 38)
                        }
                    }
                    .buttonStyle(AppPillButtonStyle())
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .background(.ultraThinMaterial, in: Capsule())
        .overlay(
            Capsule()
                .stroke(Color.hairline.opacity(0.85), lineWidth: 1)
        )
        .shadow(color: Color.navySurface.opacity(0.14), radius: 14, y: 6)
    }
}

#Preview {
    ContentView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
        .environment(SupabaseSyncService())
        .environment(AdManager())
        .environment(SubscriptionManager())
}
