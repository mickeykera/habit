import SwiftUI
import SwiftData
import UniformTypeIdentifiers

struct SettingsView: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(AdManager.self) private var adManager
    @Environment(HealthDataManager.self) private var healthDataManager
    @Environment(\.modelContext) private var modelContext

    @AppStorage("weekStartDay") private var weekStartDay: String = "Monday"
    @AppStorage("defaultHabitType") private var defaultHabitType: String = "build"
    @AppStorage("hapticsEnabled") private var hapticsEnabled: Bool = true
    @AppStorage("checkInMethod") private var checkInMethod: String = "tap"
    @AppStorage("hasChosenCheckInMethod") private var hasChosenCheckInMethod: Bool = false
    @AppStorage("dailyReminderEnabled") private var dailyReminderEnabled: Bool = false
    @AppStorage("dailyReminderHour") private var dailyReminderHour: Int = 9
    @AppStorage("dailyReminderMinute") private var dailyReminderMinute: Int = 0
    @AppStorage("wallpaperTheme") private var wallpaperTheme: String = "default"
    @AppStorage("safeLockEnabled") private var safeLockEnabled: Bool = false

    @State private var displayName: String = ""
    @State private var isEditingName: Bool = false
    @State private var showResetConfirmation = false
    @State private var showImporter = false
    @State private var weeklyMoods: [Int: String] = [:]

    // Sheets
    @State private var showHabitManager = false
    @State private var showPreferencesSheet = false
    @State private var showDataBackupSheet = false
    @State private var showAuthSheet = false
    @State private var showPaywallSheet = false
    @State private var showAdminGrantsSheet = false
    @State private var showDailyQuotesSheet = false
    @State private var showWallpapersSheet = false
    @State private var showSafeLockSheet = false
    @State private var showHealthConnectSheet = false
    @State private var editingHabit: Habit?

    @State private var quoteItem: DailyQuote? = nil
    @State private var isLoadingQuote: Bool = false
    @State private var pinDraft: String = ""

    private let moodList = ["😊", "🙂", "😐", "😔", "😴"]
    private let dayLabels = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]

    @Query private var habits: [Habit]
    @Query private var habitLogs: [HabitLog]

    private var reminderTime: Binding<Date> {
        Binding(
            get: {
                var components = DateComponents()
                components.hour = dailyReminderHour
                components.minute = dailyReminderMinute
                return Calendar.current.date(from: components) ?? .now
            },
            set: { newDate in
                let components = Calendar.current.dateComponents([.hour, .minute], from: newDate)
                dailyReminderHour = components.hour ?? 9
                dailyReminderMinute = components.minute ?? 0
                if dailyReminderEnabled {
                    scheduleDailyReminder()
                }
            }
        )
    }

    var body: some View {
        VStack(spacing: 0) {
            // Clean Top Bar Header
            HStack {
                Text("Settings")
                    .font(.hostGrotesk(.semibold, size: 26))
                    .foregroundStyle(Color.primaryText)
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)
            .padding(.bottom, 6)

            ScrollView {
                VStack(spacing: 16) {
                    // 1. TOP MODULE: Moods (Apple Health Sync + Weekly Strip + Pro Mood Chart)
                    moodsModuleCard

                    // 2. SECOND MODULE: Stress Meter (Today/Yesterday Avg & Resting HR Free + Pro Calendar & HRV)
                    stressMeterModuleCard

                    // Header Profile Card
                    if syncService.isAuthenticated {
                        authenticatedHeaderCard
                    } else {
                        unauthenticatedHeaderCard
                    }

                    // Grouped Flat #F7F6F6 Cards for Daily Quotes, Wallpapers, SafeLock, Habit Manager, Preferences, Data & Backup
                    groupedSettingsCard

                    // About Card
                    aboutCard
                }
                .padding(.horizontal, 16)
                .padding(.top, 16)
                .padding(.bottom, 96) // Floating nav bar padding
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .onAppear {
            displayName = syncService.displayName
            loadWeeklyMoods()
        }
        .task {
            await healthDataManager.checkAuthorizationStatusAndRefresh()
            mergeSyncedMoodsFromHealth()
        }
        .sheet(isPresented: $showAuthSheet) {
            AuthView()
        }
        .sheet(isPresented: $showHabitManager) {
            habitManagerSheet
        }
        .sheet(isPresented: $showPreferencesSheet) {
            preferencesSheet
        }
        .sheet(isPresented: $showDataBackupSheet) {
            dataBackupSheet
        }
        .sheet(isPresented: $showDailyQuotesSheet) {
            dailyQuotesSheet
        }
        .sheet(isPresented: $showWallpapersSheet) {
            wallpapersSheet
        }
        .sheet(isPresented: $showSafeLockSheet) {
            safeLockSheet
        }
        .sheet(isPresented: $showPaywallSheet) {
            SubscriptionPaywallSheet()
        }
        .sheet(isPresented: $showAdminGrantsSheet) {
            AdminProGrantsSheet()
        }
        .sheet(isPresented: $showHealthConnectSheet) {
            HealthConnectionSheet {
                mergeSyncedMoodsFromHealth()
            }
        }
        .alert("Reset All Data", isPresented: $showResetConfirmation) {
            Button("Cancel", role: .cancel) {}
            Button("Delete Everything", role: .destructive) {
                resetAllData()
            }
        } message: {
            Text("This will permanently delete all habits and logs. This action cannot be undone.")
        }
        .fileImporter(
            isPresented: $showImporter,
            allowedContentTypes: [.json],
            allowsMultipleSelection: false
        ) { result in
            handleImport(result)
        }
    }

    // MARK: - Top Module: Moods (HealthKit Sync + Weekly Strip + Pro Mood Chart)
    private var moodsModuleCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Moods")
                        .font(.hostGrotesk(.semibold, size: 15))
                        .foregroundStyle(Color.primaryText)

                    Text(healthDataManager.hasRequestedAuthorization ? "\(healthDataManager.providerName) linked · Tap day to log" : "Sync moods via \(healthDataManager.providerName) or tap day")
                        .font(.hostGrotesk(.regular, size: 11))
                        .foregroundStyle(Color.mutedText)
                }

                Spacer()

                Button {
                    Task {
                        let ok = await healthDataManager.requestAccessAndSync()
                        mergeSyncedMoodsFromHealth()
                        if !ok {
                            showHealthConnectSheet = true
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: "heart.fill")
                            .font(.system(size: 11))
                        Text(healthDataManager.isSyncing ? "Syncing..." : (healthDataManager.hasRequestedAuthorization ? "Sync Health" : "Connect \(healthDataManager.providerName)"))
                            .font(.hostGrotesk(.semibold, size: 11))
                    }
                    .foregroundStyle(Color.cobaltLabel)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(Color.cobaltBlue)
                    .clipShape(Capsule())
                }
                .buttonStyle(AppPillButtonStyle())
                .disabled(healthDataManager.isSyncing)
            }

            HStack {
                ForEach(0..<7, id: \.self) { index in
                    let currentMood = weeklyMoods[index]
                    VStack(spacing: 4) {
                        Text(dayLabels[index])
                            .font(.hostGrotesk(.medium, size: 11))
                            .foregroundStyle(Color.mutedText)

                        Button {
                            cycleMood(at: index)
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(Color.pageGround)
                                    .frame(width: 34, height: 34)
                                    .overlay(Circle().stroke(currentMood == nil ? Color.clear : Color.hairline, lineWidth: 1))

                                if let mood = currentMood {
                                    Text(mood)
                                        .font(.system(size: 16))
                                } else {
                                    Text("+")
                                        .font(.hostGrotesk(.medium, size: 12))
                                        .foregroundStyle(Color.mutedText)
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    }
                    .frame(maxWidth: .infinity)
                }
            }

            if subscriptionManager.isSubscribed {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Mood Chart (Weekly Breakdown)")
                        .font(.hostGrotesk(.semibold, size: 11))
                        .foregroundStyle(Color.secondaryText)

                    HStack(alignment: .bottom, spacing: 8) {
                        ForEach(moodList, id: \.self) { emoji in
                            let count = weeklyMoods.values.filter { $0 == emoji }.count
                            VStack(spacing: 3) {
                                RoundedRectangle(cornerRadius: 4)
                                    .fill(count > 0 ? Color.cobaltBlue : Color.hairline)
                                    .frame(width: 18, height: CGFloat(8 + count * 8))

                                Text(emoji)
                                    .font(.system(size: 13))
                            }
                            .frame(maxWidth: .infinity)
                        }
                    }
                }
                .padding(10)
                .background(Color.pageGround)
                .clipShape(RoundedRectangle(cornerRadius: 8))
            } else {
                Button {
                    showPaywallSheet = true
                } label: {
                    HStack {
                        Image(systemName: "lock.fill")
                            .font(.system(size: 12))
                            .foregroundStyle(Color.cobaltBlue)
                        Text("Mood Chart · Unlock with Pro")
                            .font(.hostGrotesk(.medium, size: 12))
                            .foregroundStyle(Color.primaryText)
                        Spacer()
                        Text("PRO")
                            .font(.hostGrotesk(.bold, size: 10))
                            .foregroundStyle(Color.cobaltBlue)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(Color.pageGround)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                }
                .buttonStyle(.plain)
            }
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    // MARK: - Second Module: Stress Meter (Free Metrics + Pro Calendar Summary & HRV Chart)
    private var stressMeterModuleCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                HStack(spacing: 6) {
                    Image(systemName: "waveform.path.ecg")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(Color.cobaltBlue)
                    Text("Stress Meter")
                        .font(.hostGrotesk(.semibold, size: 15))
                        .foregroundStyle(Color.primaryText)
                    StressPulseGraphic()
                }

                Spacer()

                Button(healthDataManager.hasRequestedAuthorization ? "\(healthDataManager.providerName) Linked" : "Connect \(healthDataManager.providerName)") {
                    Task {
                        let ok = await healthDataManager.requestAccessAndSync()
                        mergeSyncedMoodsFromHealth()
                        if !ok || healthDataManager.hasRequestedAuthorization {
                            showHealthConnectSheet = true
                        }
                    }
                }
                .font(.hostGrotesk(.semibold, size: 11))
                .foregroundStyle(Color.cobaltBlue)
            }

            HStack {
                Text(healthDataManager.deviceAndProviderSummary)
                    .font(.hostGrotesk(.medium, size: 11))
                    .foregroundStyle(Color.secondaryText)

                Spacer()

                if healthDataManager.isAvailable {
                    Button("Open Apple Health") {
                        healthDataManager.openAppleHealthApp()
                    }
                    .font(.hostGrotesk(.semibold, size: 11))
                    .foregroundStyle(Color.cobaltBlue)
                }
            }

            Text(healthDataManager.statusMessage)
                .font(.hostGrotesk(.regular, size: 11))
                .foregroundStyle(Color.mutedText)

            HStack(spacing: 8) {
                stressMetricTile(
                    label: "Today's Avg",
                    value: healthDataManager.todayStressAverage.map(String.init) ?? "--"
                )
                stressMetricTile(
                    label: "Yesterday's Avg",
                    value: healthDataManager.yesterdayStressAverage.map(String.init) ?? "--"
                )
                stressMetricTile(
                    label: "Resting HR",
                    value: healthDataManager.restingHeartRateBpm.map { "\($0) bpm" } ?? "--"
                )
            }

            if subscriptionManager.isSubscribed {
                stressProSection
            } else {
                stressLockedSection
            }
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    private var stressProSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Calendar Summary (30 Days)")
                    .font(.hostGrotesk(.semibold, size: 12))
                    .foregroundStyle(Color.primaryText)
                Spacer()
                Text("PRO ACTIVE")
                    .font(.hostGrotesk(.bold, size: 10))
                    .foregroundStyle(Color.cobaltBlue)
            }

            stressCalendarStrip
            stressHrvChart
        }
        .padding(12)
        .background(Color.pageGround)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    private var stressCalendarStrip: some View {
        let cal = Calendar.current
        let today = cal.startOfDay(for: .now)
        return ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 4) {
                ForEach((0..<30).reversed(), id: \.self) { offset in
                    let d = cal.date(byAdding: .day, value: -offset, to: today) ?? today
                    let score = healthDataManager.stressCalendarByDate[d]
                    stressCalendarDayCell(date: d, score: score, cal: cal)
                }
            }
        }
    }

    private func stressCalendarDayCell(date: Date, score: Int?, cal: Calendar) -> some View {
        let bg: Color = {
            guard let score else { return Color.cardSurface }
            if score >= 70 { return Color.negativeRed.opacity(0.78) }
            if score >= 45 { return Color.orange.opacity(0.78) }
            return Color.green.opacity(0.78)
        }()
        let label = score.map(String.init) ?? "\(cal.component(.day, from: date))"
        return RoundedRectangle(cornerRadius: 4)
            .fill(bg)
            .frame(width: 20, height: 20)
            .overlay(
                Text(label)
                    .font(.hostGrotesk(.bold, size: 8))
                    .foregroundStyle(score != nil ? Color.white : Color.mutedText)
            )
    }

    private var stressHrvChart: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("HRV Chart (ms)")
                .font(.hostGrotesk(.semibold, size: 12))
                .foregroundStyle(Color.primaryText)

            if healthDataManager.hrvTrendPoints.isEmpty {
                Text("No HRV samples recorded in Apple Health yet.")
                    .font(.hostGrotesk(.regular, size: 11))
                    .foregroundStyle(Color.mutedText)
            } else {
                let recent = Array(healthDataManager.hrvTrendPoints.suffix(14))
                let maxMs = max(1.0, recent.map(\.ms).max() ?? 1.0)
                HStack(alignment: .bottom, spacing: 4) {
                    ForEach(Array(recent.enumerated()), id: \.offset) { _, item in
                        RoundedRectangle(cornerRadius: 3)
                            .fill(Color.cobaltBlue)
                            .frame(height: max(6, CGFloat(item.ms / maxMs) * 44))
                            .frame(maxWidth: .infinity)
                    }
                }
            }
        }
    }

    private var stressLockedSection: some View {
        Button {
            showPaywallSheet = true
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Image(systemName: "lock.fill")
                        .font(.system(size: 12))
                        .foregroundStyle(Color.cobaltBlue)
                    Text("Calendar Summary & HRV Chart")
                        .font(.hostGrotesk(.semibold, size: 12))
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    Text("UNLOCK PRO")
                        .font(.hostGrotesk(.bold, size: 10))
                        .foregroundStyle(Color.cobaltBlue)
                }
                Text("Upgrade to Pro to unlock your 30-day Stress Calendar Summary and HRV Chart.")
                    .font(.hostGrotesk(.regular, size: 11))
                    .foregroundStyle(Color.mutedText)
            }
            .padding(12)
            .background(Color.pageGround)
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func stressMetricTile(label: String, value: String) -> some View {
        VStack(spacing: 4) {
            Text(label)
                .font(.hostGrotesk(.medium, size: 10))
                .foregroundStyle(Color.mutedText)
            Text(value)
                .font(.hostGrotesk(.bold, size: 16))
                .monospacedDigit()
                .foregroundStyle(Color.primaryText)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .padding(.horizontal, 8)
        .background(Color.pageGround)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    // MARK: - Daily Quotes, Wallpapers & SafeLock Sheets
    private var dailyQuotesSheet: some View {
        NavigationStack {
            VStack(spacing: 16) {
                DailyQuoteIllustration(size: 64)
                    .padding(.top, 6)

                if isLoadingQuote {
                    ProgressView("Searching online for today's quote...")
                        .font(.hostGrotesk(.regular, size: 13))
                        .padding(.top, 24)
                } else if let quoteItem {
                    VStack(alignment: .leading, spacing: 10) {
                        Image(systemName: "quote.opening")
                            .font(.system(size: 22))
                            .foregroundStyle(Color.cobaltBlue)

                        Text("\"\(quoteItem.text)\"")
                            .font(.hostGrotesk(.medium, size: 18))
                            .foregroundStyle(Color.primaryText)

                        Text("— \(quoteItem.author)")
                            .font(.hostGrotesk(.semibold, size: 14))
                            .foregroundStyle(Color.cobaltBlue)

                        Text(quoteItem.isLiveFromInternet ? "Fetched from live internet quotes feed" : "Daily offline selection")
                            .font(.hostGrotesk(.regular, size: 11))
                            .foregroundStyle(Color.mutedText)
                    }
                    .padding(18)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                }

                Button {
                    Task {
                        isLoadingQuote = true
                        quoteItem = await DailyQuotesService.fetchDailyQuote(forceRefresh: true)
                        isLoadingQuote = false
                    }
                } label: {
                    Label("Find Another Quote Online", systemImage: "arrow.clockwise")
                        .font(.hostGrotesk(.semibold, size: 14))
                        .foregroundStyle(Color.cobaltLabel)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color.cobaltBlue)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .buttonStyle(AppPillButtonStyle())
                .disabled(isLoadingQuote)

                Spacer()
            }
            .padding(16)
            .background(Color.pageGround.ignoresSafeArea())
            .navigationTitle("Daily Quotes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { showDailyQuotesSheet = false }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .task {
                isLoadingQuote = true
                quoteItem = await DailyQuotesService.fetchDailyQuote(forceRefresh: false)
                isLoadingQuote = false
            }
        }
    }

    private var wallpapersSheet: some View {
        NavigationStack {
            List {
                ForEach(WallpaperOption.allCases) { option in
                    let locked = option.isPro && !subscriptionManager.isSubscribed
                    Button {
                        if locked {
                            showWallpapersSheet = false
                            showPaywallSheet = true
                        } else {
                            wallpaperTheme = option.rawValue
                        }
                    } label: {
                        HStack(spacing: 12) {
                            Circle()
                                .fill(option.groundColor)
                                .frame(width: 24, height: 24)
                                .overlay(Circle().stroke(Color.hairline, lineWidth: 1))

                            Text(option.label)
                                .font(.hostGrotesk(.medium, size: 15))
                                .foregroundStyle(Color.primaryText)

                            Spacer()

                            if locked {
                                Text("PRO")
                                    .font(.hostGrotesk(.bold, size: 11))
                                    .foregroundStyle(Color.cobaltBlue)
                            } else if wallpaperTheme == option.rawValue {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(Color.cobaltBlue)
                            }
                        }
                    }
                }
            }
            .navigationTitle("Wallpapers")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { showWallpapersSheet = false }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
        }
    }

    private var safeLockSheet: some View {
        NavigationStack {
            Form {
                Section("4-Digit PIN") {
                    SecureField("Enter 4-digit PIN", text: $pinDraft)
                        .keyboardType(.numberPad)
                        .onChange(of: pinDraft) { _, newValue in
                            let filtered = String(newValue.filter(\.isNumber).prefix(4))
                            if filtered != newValue { pinDraft = filtered }
                        }
                }

                Section {
                    Button("Enable SafeLock PIN") {
                        guard pinDraft.count == 4 else { return }
                        SafeLockHelper.savePin(pinDraft)
                        safeLockEnabled = true
                        pinDraft = ""
                        showSafeLockSheet = false
                    }
                    .foregroundStyle(Color.cobaltBlue)
                    .disabled(pinDraft.count != 4)

                    if safeLockEnabled {
                        Button("Disable SafeLock", role: .destructive) {
                            SafeLockHelper.clearPin()
                            safeLockEnabled = false
                            pinDraft = ""
                            showSafeLockSheet = false
                        }
                    }
                }
            }
            .navigationTitle("SafeLock")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Cancel") { showSafeLockSheet = false }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
        }
    }

    // MARK: - Moods Persistence & Health Merge
    private var currentWeekStartDate: Date {
        var cal = Calendar(identifier: .iso8601)
        cal.firstWeekday = 2
        let comps = cal.dateComponents([.yearForWeekOfYear, .weekOfYear], from: .now)
        return cal.date(from: comps) ?? cal.startOfDay(for: .now)
    }

    private var currentWeekStartKey: String {
        let df = DateFormatter()
        df.dateFormat = "yyyy-MM-dd"
        return df.string(from: currentWeekStartDate)
    }

    private func loadWeeklyMoods() {
        let key = currentWeekStartKey
        var loaded: [Int: String] = [:]
        for i in 0..<7 {
            if let emoji = UserDefaults.standard.string(forKey: "mood_\(key)_\(i)"), !emoji.isEmpty {
                loaded[i] = emoji
            }
        }
        weeklyMoods = loaded
    }

    private func mergeSyncedMoodsFromHealth() {
        let cal = Calendar.current
        let start = currentWeekStartDate
        let key = currentWeekStartKey
        for (date, emoji) in healthDataManager.syncedMoodsByDate {
            for i in 0..<7 {
                if let dayDate = cal.date(byAdding: .day, value: i, to: start),
                   cal.isDate(dayDate, inSameDayAs: date),
                   weeklyMoods[i] == nil {
                    weeklyMoods[i] = emoji
                    UserDefaults.standard.set(emoji, forKey: "mood_\(key)_\(i)")
                }
            }
        }
    }

    private func cycleMood(at index: Int) {
        let key = currentWeekStartKey
        let df = DateFormatter()
        df.dateFormat = "yyyy-MM-dd"
        let currentMood = weeklyMoods[index]
        let nextMood: String?
        if let currentMood, let idx = moodList.firstIndex(of: currentMood) {
            nextMood = idx + 1 < moodList.count ? moodList[idx + 1] : nil
        } else {
            nextMood = moodList.first
        }
        if let nextMood {
            weeklyMoods[index] = nextMood
            UserDefaults.standard.set(nextMood, forKey: "mood_\(key)_\(index)")
        } else {
            weeklyMoods.removeValue(forKey: index)
            UserDefaults.standard.removeObject(forKey: "mood_\(key)_\(index)")
        }
        LocalJSONStore.save(modelContext: modelContext)
        if let moodDate = Calendar.current.date(byAdding: .day, value: index, to: currentWeekStartDate) {
            let dateStr = df.string(from: moodDate)
            if syncService.isConfigured {
                Task { await syncService.syncMood(dateString: dateStr, emoji: nextMood) }
            }
        }
    }

    // MARK: - Header Profile Card (Authenticated)
    private var authenticatedHeaderCard: some View {
        HStack(spacing: 14) {
            // Circular Initials Avatar
            ZStack {
                Circle()
                    .fill(Color.cobaltBlue)
                    .frame(width: 50, height: 50)

                Text(initials(from: syncService.displayName))
                    .font(.hostGrotesk(.bold, size: 18))
                    .foregroundStyle(Color.cobaltLabel)
            }

            VStack(alignment: .leading, spacing: 3) {
                if isEditingName {
                    HStack {
                        TextField("", text: $displayName, prompt: Text("Display Name").foregroundStyle(Color.mutedText))
                            .font(.hostGrotesk(.semibold, size: 16))
                            .foregroundStyle(Color.primaryText)
                            .tint(Color.cobaltBlue)
                            .textFieldStyle(.plain)

                        Button("Done") {
                            syncService.displayName = displayName
                            UserDefaults.standard.set(displayName, forKey: "displayName")
                            isEditingName = false
                            LocalJSONStore.save(modelContext: modelContext)
                            if syncService.isConfigured {
                                Task { try? await syncService.ensureUser() }
                            }
                        }
                        .font(.hostGrotesk(.medium, size: 13))
                        .foregroundStyle(Color.cobaltBlue)
                    }
                } else {
                    HStack(spacing: 6) {
                        Text(syncService.displayName)
                            .font(.hostGrotesk(.semibold, size: 16))
                            .foregroundStyle(Color.primaryText)

                        Button {
                            isEditingName = true
                        } label: {
                            Image(systemName: "pencil")
                                .font(.system(size: 11))
                                .foregroundStyle(Color.mutedText)
                        }
                    }
                }

                if let email = syncService.currentUserEmail, !email.isEmpty {
                    Text(email)
                        .font(.hostGrotesk(.regular, size: 12))
                        .foregroundStyle(Color.mutedText)
                }
            }

            Spacer()

            HStack(spacing: 5) {
                Circle()
                    .fill(Color.green)
                    .frame(width: 7, height: 7)
                Text("Synced")
                    .font(.hostGrotesk(.medium, size: 11))
                    .foregroundStyle(Color.mutedText)
            }
        }
        .padding(14)
        .background(Color.pageGround)
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
    }

    // MARK: - Header Profile Card (Unauthenticated)
    private var unauthenticatedHeaderCard: some View {
        HStack(spacing: 14) {
            ZStack {
                Circle()
                    .fill(Color.cardSurface)
                    .frame(width: 50, height: 50)

                Image(systemName: "person.crop.circle.badge.plus")
                    .font(.system(size: 24))
                    .foregroundStyle(Color.cobaltBlue)
            }

            VStack(alignment: .leading, spacing: 3) {
                Text("Account / Sign Up")
                    .font(.hostGrotesk(.semibold, size: 16))
                    .foregroundStyle(Color.primaryText)

                Text("Save data permanently in the cloud.")
                    .font(.hostGrotesk(.regular, size: 12))
                    .foregroundStyle(Color.mutedText)
            }

            Spacer()

            Button {
                showAuthSheet = true
            } label: {
                Text("Sign Up")
                    .font(.hostGrotesk(.semibold, size: 13))
                    .foregroundStyle(Color.cobaltLabel)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Color.cobaltBlue)
                    .clipShape(Capsule())
            }
            .buttonStyle(AppPillButtonStyle())
        }
        .padding(14)
        .background(Color.pageGround)
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
    }

    // MARK: - Grouped Settings Card (Flat #F7F6F6, 8pt radius, clean row spacing)
    private var groupedSettingsCard: some View {
        VStack(spacing: 12) {
            settingRow(
                title: "HabitTracker Pro",
                subtitle: subscriptionManager.isSubscribed
                    ? "Active · Ad-Free"
                    : (adManager.adFreeHabitCredits > 0 ? "Remove Ads · \(adManager.adFreeHabitCredits) passes" : "Remove Ads"),
                icon: "crown.fill"
            ) {
                showPaywallSheet = true
            }

            if syncService.isAuthenticated && syncService.isAdmin {
                settingRow(
                    title: "Admin · Grant Premium",
                    subtitle: "Manage Pro emails",
                    icon: "person.badge.key.fill"
                ) {
                    showAdminGrantsSheet = true
                }
            }

            settingRow(title: "Daily Quotes", subtitle: "Internet daily inspiration", icon: "quote.bubble") {
                showDailyQuotesSheet = true
            }

            settingRow(
                title: "Wallpapers",
                subtitle: (WallpaperOption(rawValue: wallpaperTheme) ?? .cleanWhite).label,
                icon: "paintbrush"
            ) {
                showWallpapersSheet = true
            }

            settingRow(
                title: "SafeLock",
                subtitle: safeLockEnabled ? "PIN Protected" : (subscriptionManager.isSubscribed ? "Off" : "Pro"),
                icon: "lock.shield"
            ) {
                if subscriptionManager.isSubscribed {
                    pinDraft = ""
                    showSafeLockSheet = true
                } else {
                    showPaywallSheet = true
                }
            }

            settingRow(title: "Habit Manager", subtitle: "\(habits.count) habits", icon: "slider.horizontal.3") {
                showHabitManager = true
            }

            settingRow(title: "Preferences", subtitle: "\(weekStartDay) start", icon: "gearshape") {
                showPreferencesSheet = true
            }

            settingRow(title: "Data & Backup", subtitle: "JSON / CSV / Reset", icon: "externaldrive") {
                showDataBackupSheet = true
            }

            if syncService.isAuthenticated {
                settingRow(title: "Sign Out", subtitle: syncService.currentUserEmail ?? "Account", icon: "rectangle.portrait.and.arrow.right") {
                    Task {
                        await syncService.signOut()
                        await subscriptionManager.updateEntitlements(syncService: syncService)
                    }
                }
            }
        }
        .padding(12)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    private func settingRow(title: String, subtitle: String? = nil, icon: String, action: @escaping () -> Void) -> some View {
        Button {
            action()
        } label: {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(Color.pageGround)
                        .frame(width: 34, height: 34)

                    Image(systemName: icon)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(Color.cobaltBlue)
                }

                Text(title)
                    .font(.hostGrotesk(.medium, size: 15))
                    .foregroundStyle(Color.primaryText)

                Spacer()

                if let subtitle {
                    Text(subtitle)
                        .font(.hostGrotesk(.regular, size: 13))
                        .foregroundStyle(Color.mutedText)
                }

                Image(systemName: "chevron.right")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundStyle(Color.mutedText)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 8)
        }
        .buttonStyle(AppPillButtonStyle())
    }

    // MARK: - About Card
    private var aboutCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("About HabitTracker")
                    .font(.hostGrotesk(.semibold, size: 14))
                    .foregroundStyle(Color.primaryText)

                Spacer()

                Text("v\(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.1")")
                    .font(.hostGrotesk(.medium, size: 12))
                    .monospacedDigit()
                    .foregroundStyle(Color.secondaryText)
            }

            Text("Built with SwiftUI, SwiftData, Apple HealthKit sync, local JSON backup, and automatic Supabase cloud sync.")
                .font(.hostGrotesk(.regular, size: 12))
                .foregroundStyle(Color.mutedText)
                .lineSpacing(2)
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    // MARK: ==========================================
    // MARK: SUB-SHEETS
    // MARK: ==========================================

    // MARK: Habit Manager Sheet
    private var habitManagerSheet: some View {
        NavigationStack {
            List {
                Section("Active Habits") {
                    ForEach(habits.filter { !$0.isArchived }) { habit in
                        HStack(spacing: 10) {
                            Image(systemName: habit.iconName)
                                .font(.system(size: 14))
                                .foregroundStyle(Color.cobaltBlue)

                            VStack(alignment: .leading, spacing: 2) {
                                Text(habit.title)
                                    .font(.hostGrotesk(.medium, size: 15))
                                HStack(spacing: 4) {
                                    Text(habit.type == .quit ? "Quit Habit" : "Build Habit")
                                    let slots = habit.reminderTimes
                                    if !slots.isEmpty {
                                        Text("·")
                                        Text(slots.map(\.formattedDisplay).joined(separator: ", "))
                                            .lineLimit(1)
                                    }
                                }
                                .font(.hostGrotesk(.regular, size: 11))
                                .foregroundStyle(Color.mutedText)
                            }

                            Spacer()

                            Button {
                                editingHabit = habit
                            } label: {
                                Image(systemName: "bell")
                                    .font(.system(size: 13))
                                    .foregroundStyle(Color.cobaltBlue)
                            }
                            .buttonStyle(.borderless)

                            Button {
                                withAnimation { habit.isArchived = true }
                                try? modelContext.save()
                                LocalJSONStore.save(modelContext: modelContext)
                                ReminderManager.removeNotifications(for: habit.id)
                                syncHabitToCloud(habit)
                            } label: {
                                Image(systemName: "archivebox")
                                    .font(.system(size: 13))
                                    .foregroundStyle(Color.mutedText)
                            }
                            .buttonStyle(.borderless)
                        }
                    }
                    .onDelete { indexSet in
                        let active = habits.filter { !$0.isArchived }
                        for index in indexSet {
                            let target = active[index]
                            let targetID = target.id
                            ReminderManager.removeNotifications(for: targetID)
                            modelContext.delete(target)
                            if syncService.isConfigured {
                                Task { await syncService.deleteHabit(id: targetID) }
                            }
                        }
                        try? modelContext.save()
                        LocalJSONStore.save(modelContext: modelContext)
                    }
                }

                let archived = habits.filter { $0.isArchived }
                if !archived.isEmpty {
                    Section("Archived Habits") {
                        ForEach(archived) { habit in
                            HStack {
                                Text(habit.title)
                                    .font(.hostGrotesk(.regular, size: 14))
                                    .foregroundStyle(Color.mutedText)

                                Spacer()

                                Button("Unarchive") {
                                    withAnimation { habit.isArchived = false }
                                    try? modelContext.save()
                                    LocalJSONStore.save(modelContext: modelContext)
                                    ReminderManager.scheduleNotifications(for: habit)
                                    syncHabitToCloud(habit)
                                }
                                .font(.hostGrotesk(.medium, size: 12))
                                .foregroundStyle(Color.cobaltBlue)
                            }
                        }
                    }
                }
            }
            .navigationTitle("Habit Manager")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { showHabitManager = false }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .sheet(item: $editingHabit) { habit in
                AddHabitSheet(habit: habit)
            }
        }
    }

    // MARK: Preferences Sheet
    private var preferencesSheet: some View {
        NavigationStack {
            Form {
                Section("Calendar") {
                    Picker("Week starts on", selection: $weekStartDay) {
                        Text("Monday").tag("Monday")
                        Text("Sunday").tag("Sunday")
                    }
                }

                Section("Habit Defaults") {
                    Picker("Default habit type", selection: $defaultHabitType) {
                        Text("Build").tag("build")
                        Text("Quit").tag("quit")
                    }
                }

                Section("Interaction") {
                    Picker("Check-In Method", selection: $checkInMethod) {
                        Text("Tap to Check In").tag("tap")
                        Text("Swipe to Check In").tag("swipe")
                    }
                    .onChange(of: checkInMethod) { _, _ in
                        hasChosenCheckInMethod = true
                    }
                    Toggle("Haptic Feedback", isOn: $hapticsEnabled)
                }

                Section("Daily Reminder") {
                    Toggle("Daily Reminder", isOn: $dailyReminderEnabled)
                        .onChange(of: dailyReminderEnabled) { _, enabled in
                            if enabled { requestNotificationPermission() } else { cancelDailyReminder() }
                        }

                    if dailyReminderEnabled {
                        DatePicker("Time", selection: reminderTime, displayedComponents: .hourAndMinute)
                            .datePickerStyle(.wheel)
                            .labelsHidden()
                    }
                }
            }
            .navigationTitle("Preferences")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") {
                        LocalJSONStore.save(modelContext: modelContext)
                        if syncService.isConfigured {
                            Task { await syncService.syncUserPreferences() }
                        }
                        showPreferencesSheet = false
                    }
                    .foregroundStyle(Color.cobaltBlue)
                }
            }
        }
    }

    // MARK: Data & Backup Sheet
    private var dataBackupSheet: some View {
        NavigationStack {
            List {
                Section("On-Device JSON & Cloud") {
                    VStack(alignment: .leading, spacing: 4) {
                        Label("Auto-Saved as JSON", systemImage: "doc.text.fill")
                            .font(.hostGrotesk(.medium, size: 14))
                        Text("Your habits, logs, and settings are automatically saved on this device in Files → HabitTracker → \(LocalJSONStore.fileName).")
                            .font(.hostGrotesk(.regular, size: 12))
                            .foregroundStyle(Color.mutedText)
                    }

                    HStack {
                        Label("Supabase Cloud Sync", systemImage: syncService.isConfigured ? "icloud.fill" : "icloud.slash")
                            .font(.hostGrotesk(.medium, size: 14))
                        Spacer()
                        Text(syncService.isConfigured ? "Connected" : "Not Configured")
                            .font(.hostGrotesk(.medium, size: 12))
                            .foregroundStyle(syncService.isConfigured ? Color.cobaltBlue : Color.mutedText)
                    }
                }

                Section("Export") {
                    Button {
                        exportJSON()
                    } label: {
                        Label("Export Data as JSON", systemImage: "square.and.arrow.up")
                    }

                    Button {
                        exportCSV()
                    } label: {
                        Label("Export Logs as CSV", systemImage: "tablecells")
                    }
                }

                Section("Import") {
                    Button {
                        showImporter = true
                    } label: {
                        Label("Import JSON Backup", systemImage: "square.and.arrow.down")
                    }
                }

                Section {
                    Button(role: .destructive) {
                        showResetConfirmation = true
                    } label: {
                        Label("Reset All Data", systemImage: "trash")
                            .foregroundStyle(.red)
                    }
                }
            }
            .navigationTitle("Data & Backup")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { showDataBackupSheet = false }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
        }
    }

    // MARK: - Helpers & Actions
    private func initials(from name: String) -> String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return name.prefix(2).uppercased()
    }

    private func requestNotificationPermission() {
        Task {
            let granted = await ReminderManager.requestPermission()
            if granted {
                scheduleDailyReminder()
            } else {
                dailyReminderEnabled = false
            }
        }
    }

    private func scheduleDailyReminder() {
        ReminderManager.scheduleDailyReminder(hour: dailyReminderHour, minute: dailyReminderMinute)
    }

    private func cancelDailyReminder() {
        ReminderManager.cancelDailyReminder()
    }

    private func resetAllData() {
        ReminderManager.removeAllHabitNotifications(for: habits)
        for log in habitLogs {
            modelContext.delete(log)
        }
        for habit in habits {
            modelContext.delete(habit)
        }
        try? modelContext.save()
        LocalJSONStore.clearBackupFile(modelContext: modelContext)
        if syncService.isConfigured {
            Task { await syncService.resetCloudData() }
        }
    }

    private func syncHabitToCloud(_ habit: Habit) {
        guard syncService.isConfigured else { return }
        let slots = habit.reminderTimes
        let dto = CloudHabitDTO(
            id: habit.id,
            title: habit.title,
            typeRaw: habit.typeRawValue,
            scheduleDays: habit.scheduleDays,
            reminderHour: slots.first?.hour,
            reminderMinute: slots.first?.minute,
            reminderTimes: slots.map(\.storageKey),
            sortOrder: habit.sortOrder,
            isArchived: habit.isArchived
        )
        Task { await syncService.syncHabit(dto) }
    }

    private func exportJSON() {
        guard let jsonString = LocalJSONStore.exportJSONString(modelContext: modelContext) else { return }
        shareText(jsonString, filename: LocalJSONStore.fileName)
    }

    private func exportCSV() {
        var csv = "Habit,Date,Completed,Slip\n"
        let formatter = ISO8601DateFormatter()
        for habit in habits {
            let escapedTitle = habit.title.replacingOccurrences(of: "\"", with: "\"\"")
            for log in habit.logs {
                let dateStr = formatter.string(from: log.date)
                csv += "\"\(escapedTitle)\",\(dateStr),\(log.isCompleted),\(log.isSlip)\n"
            }
        }
        shareText(csv, filename: "HabitTracker_Logs.csv")
    }

    private func shareText(_ text: String, filename: String) {
        let tempURL = FileManager.default.temporaryDirectory.appendingPathComponent(filename)
        try? text.write(to: tempURL, atomically: true, encoding: .utf8)

        let av = UIActivityViewController(activityItems: [tempURL], applicationActivities: nil)
        if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let rootVC = windowScene.windows.first?.rootViewController {
            rootVC.present(av, animated: true)
        }
    }

    private func handleImport(_ result: Result<[URL], Error>) {
        guard case .success(let urls) = result, let url = urls.first else { return }
        guard url.startAccessingSecurityScopedResource() else { return }
        defer { url.stopAccessingSecurityScopedResource() }

        guard let data = try? Data(contentsOf: url) else { return }
        LocalJSONStore.importBackup(from: data, modelContext: modelContext)
        ReminderManager.rescheduleAll(modelContext: modelContext)
        if syncService.isConfigured {
            Task { await syncService.syncWithLocalStore(modelContext: modelContext) }
        }
    }
}

#Preview {
    SettingsView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
        .environment(SupabaseSyncService())
        .environment(AdManager())
        .environment(SubscriptionManager())
        .environment(HealthDataManager())
}
