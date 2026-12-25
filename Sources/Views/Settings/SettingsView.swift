import SwiftUI
import SwiftData
import UniformTypeIdentifiers

private enum SettingsPage: String, Identifiable {
    case account, pro, admin, habits, wellbeing, background, lock, quote, time
    var id: String { rawValue }
}

private enum SettingsQuestion {
    case signOut, deleteEverything
}

struct SettingsView: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(AdManager.self) private var adManager
    @Environment(\.modelContext) private var modelContext
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @AppStorage("hapticsEnabled") private var hapticsEnabled = true
    @AppStorage("checkInMethod") private var checkInMethod = "tap"
    @AppStorage("hasChosenCheckInMethod") private var hasChosenCheckInMethod = false
    @AppStorage("dailyReminderEnabled") private var dailyReminderEnabled = false
    @AppStorage("dailyReminderHour") private var dailyReminderHour = 9
    @AppStorage("dailyReminderMinute") private var dailyReminderMinute = 0
    @AppStorage("defaultHabitType") private var defaultHabitType = "build"
    @AppStorage("wallpaperTheme") private var wallpaperTheme = "default"
    @AppStorage("safeLockEnabled") private var safeLockEnabled = false

    @State private var page: SettingsPage?
    @State private var question: SettingsQuestion?
    @State private var isEditingName = false
    @State private var nameDraft = ""
    @State private var showImporter = false

    @Query private var habits: [Habit]
    @Query private var habitLogs: [HabitLog]

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Settings")
            ScrollView {
                VStack(spacing: 24) {
                    accountCard
                    proPanel
                    group("Habits") { habitRows }
                    group("Reminders") { reminderRows }
                    group("App") { appRows }
                    group("Your data") { dataRows }
                    if syncService.isAuthenticated {
                        AppButton("Sign out", kind: .secondary, color: .negativeRed) { question = .signOut }
                    }
                    Text("HabitTracker \(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")")
                        .text(AppType.label, .mutedText)
                }
                .padding(.horizontal, AppLayout.screenPadding)
                .padding(.top, 8)
                .padding(.bottom, 32)
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .sheet(item: $page) { content(for: $0) }
        .alert("Your name", isPresented: $isEditingName) {
            TextField("Name", text: $nameDraft).textInputAutocapitalization(.words)
            Button("Save", action: saveName)
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Your friends see this name.")
        }
        .alert(
            question == .signOut ? "Sign out?" : "Delete everything?",
            isPresented: Binding(get: { question != nil }, set: { if !$0 { question = nil } }),
            presenting: question
        ) { question in
            Button("Cancel", role: .cancel) {}
            switch question {
            case .signOut: Button("Sign out", role: .destructive, action: signOut)
            case .deleteEverything: Button("Delete everything", role: .destructive, action: resetAllData)
            }
        } message: { question in
            switch question {
            case .signOut:
                Text("Your habits stay on this phone. They stop syncing until you sign in again.")
            case .deleteEverything:
                Text(syncService.isAuthenticated
                    ? "All habits and check-ins are permanently deleted from this phone, your account and your other signed-in devices."
                    : "All habits and check-ins are permanently deleted from this phone.")
            }
        }
        .fileImporter(isPresented: $showImporter, allowedContentTypes: [.json], allowsMultipleSelection: false) { handleImport($0) }
    }

    @ViewBuilder
    private func content(for page: SettingsPage) -> some View {
        switch page {
        case .account: AuthView()
        case .pro: SubscriptionPaywallSheet()
        case .admin: AdminProGrantsSheet()
        case .habits: HabitManagerSheet()
        case .wellbeing: WellbeingSheet()
        case .background: BackgroundSheet()
        case .lock: LockSheet()
        case .quote: QuoteSheet()
        case .time:
            TimePickerSheet(
                title: "Daily reminder",
                initial: HabitReminderTime(hour: dailyReminderHour, minute: dailyReminderMinute)
            ) { time in
                dailyReminderHour = time.hour
                dailyReminderMinute = time.minute
                scheduleDailyReminder()
                savePreferences()
            }
        }
    }

    // MARK: - Groups

    private func group<Content: View>(_ title: String, @ViewBuilder rows: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionTitle(title)
            FormPanel(content: rows)
        }
    }

    @ViewBuilder
    private var accountCard: some View {
        if syncService.isAuthenticated {
            AppCard {
                HStack(spacing: 14) {
                    Avatar(initials: initials(from: syncService.displayName), color: .cobaltBlue, size: 56)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(syncService.displayName).text(AppType.heading)
                        if let email = syncService.currentUserEmail, !email.isEmpty { Text(email).text(AppType.label, .secondaryText) }
                    }
                    .lineLimit(1)
                    Spacer(minLength: 0)
                    AppIconButton(icon: "pencil", label: "Change your name", tint: .mutedText) {
                        nameDraft = syncService.displayName
                        isEditingName = true
                    }
                }
            }
        } else {
            AppCard(spacing: 14) {
                HStack(spacing: 14) {
                    IconTile(icon: "icloud.and.arrow.up", tint: .cobaltBlue, size: 48)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Keep your habits safe").text(AppType.section)
                        Text("Back them up and use them on all your devices").text(AppType.label, .secondaryText)
                    }
                }
                AppButton("Sign in or create an account") { page = .account }
            }
        }
    }

    private var proHint: String {
        if subscriptionManager.isSubscribed { return "Active, thank you" }
        switch adManager.adFreeHabitCredits {
        case 0: return "No ads, yearly report, trends and more"
        case 1: return "1 ad-free habit left"
        default: return "\(adManager.adFreeHabitCredits) ad-free habits left"
        }
    }

    private var proPanel: some View {
        FormPanel {
            NavRow(icon: "crown.fill", title: "HabitTracker Pro", hint: proHint, tint: HabitColor.amber.color) { page = .pro }
            if syncService.isAuthenticated && syncService.isAdmin {
                RowDivider(startInset: 66)
                NavRow(icon: "person.badge.plus", title: "Give someone Pro", tint: HabitColor.violet.color) { page = .admin }
            }
        }
    }

    @ViewBuilder
    private var habitRows: some View {
        NavRow(
            icon: "checklist",
            title: "Manage habits",
            value: "\(habits.filter { !$0.isArchived }.count)",
            tint: HabitColor.green.color
        ) { page = .habits }
        RowDivider(startInset: 66)
        NavRow(icon: "face.smiling", title: "Mood and stress", tint: HabitColor.pink.color) { page = .wellbeing }
        RowDivider(startInset: 66)
        choiceRow("Check in by", icon: "hand.tap", tint: .blue, options: ["tap", "swipe"], selected: checkInMethod) { method in
            checkInMethod = method
            hasChosenCheckInMethod = true
            savePreferences()
        }
        RowDivider(startInset: 66)
        choiceRow("New habits", icon: "plus", tint: .sky, options: ["build", "quit"], selected: defaultHabitType) { type in
            defaultHabitType = type
            savePreferences()
        }
        RowDivider(startInset: 66)
        SwitchRow(
            icon: "iphone.radiowaves.left.and.right",
            label: "Vibrate on check-in",
            tint: HabitColor.teal.color,
            isOn: $hapticsEnabled
        )
        .onChange(of: hapticsEnabled) { savePreferences() }
    }

    private func choiceRow(
        _ title: String,
        icon: String,
        tint: HabitColor,
        options: [String],
        selected: String,
        onSelect: @escaping (String) -> Void
    ) -> some View {
        HStack(spacing: 14) {
            IconTile(icon: icon, tint: tint.color, size: 36)
            Text(title).text(AppType.bodyStrong)
            Spacer(minLength: 0)
            SegmentedControl(options: options, selected: selected, label: \.capitalized, onSelect: onSelect).frame(width: 148)
        }
        .padding(.leading, 16)
        .padding(.trailing, 12)
        .padding(.vertical, 8)
    }

    @ViewBuilder
    private var reminderRows: some View {
        SwitchRow(
            icon: "bell.fill",
            label: "Daily reminder",
            hint: "A nudge to check in",
            tint: HabitColor.coral.color,
            isOn: $dailyReminderEnabled.animation(reduceMotion ? nil : .snappySpring)
        )
        .onChange(of: dailyReminderEnabled) { _, enabled in
            if enabled { requestNotificationPermission() } else { ReminderManager.cancelDailyReminder() }
            savePreferences()
        }
        if dailyReminderEnabled {
            RowDivider(startInset: 66)
            NavRow(
                icon: "clock.fill",
                title: "Time",
                value: HabitReminderTime(hour: dailyReminderHour, minute: dailyReminderMinute).formattedDisplay,
                tint: HabitColor.coral.color
            ) { page = .time }
        }
    }

    @ViewBuilder
    private var appRows: some View {
        NavRow(
            icon: "paintpalette.fill",
            title: "Background",
            value: (WallpaperOption(rawValue: wallpaperTheme) ?? .softGrey).label,
            tint: HabitColor.violet.color
        ) { page = .background }
        RowDivider(startInset: 66)
        NavRow(
            icon: "lock.fill",
            title: "PIN lock",
            value: safeLockEnabled ? "On" : subscriptionManager.isSubscribed ? "Off" : nil,
            tint: HabitColor.sky.color,
            showsPro: !subscriptionManager.isSubscribed && !safeLockEnabled
        ) {
            // An existing lock stays reachable after Pro ends, so it can be turned off
            page = subscriptionManager.isSubscribed || safeLockEnabled ? .lock : .pro
        }
        RowDivider(startInset: 66)
        NavRow(icon: "quote.opening", title: "Quote of the day", tint: HabitColor.amber.color) { page = .quote }
    }

    @ViewBuilder
    private var dataRows: some View {
        NavRow(icon: "square.and.arrow.up", title: "Save a backup", hint: "Habits, check-ins and settings", showsChevron: false, action: exportJSON)
        RowDivider(startInset: 66)
        NavRow(icon: "square.and.arrow.down", title: "Restore a backup", showsChevron: false) { showImporter = true }
        RowDivider(startInset: 66)
        NavRow(icon: "tablecells", title: "Export check-ins", hint: "A CSV file for spreadsheets", showsChevron: false, action: exportCSV)
        RowDivider(startInset: 66)
        NavRow(icon: "trash", title: "Delete everything", tint: .negativeRed, titleColor: .negativeRed, showsChevron: false) {
            question = .deleteEverything
        }
    }

    // MARK: - Actions

    private func savePreferences() {
        LocalJSONStore.save(modelContext: modelContext)
        if syncService.isConfigured { Task { await syncService.syncUserPreferences() } }
    }

    private func saveName() {
        let name = nameDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty else { return }
        syncService.displayName = name
        UserDefaults.standard.set(name, forKey: "displayName")
        LocalJSONStore.save(modelContext: modelContext)
        if syncService.isConfigured { Task { try? await syncService.ensureUser() } }
    }

    private func signOut() {
        Task {
            await syncService.signOut()
            await subscriptionManager.updateEntitlements(syncService: syncService)
        }
    }

    private func initials(from name: String) -> String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 { return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased() }
        return name.isEmpty ? "ME" : name.prefix(2).uppercased()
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

    private func exportJSON() {
        guard let jsonString = LocalJSONStore.exportJSONString(modelContext: modelContext) else { return }
        shareText(jsonString, filename: LocalJSONStore.fileName)
    }

    private func exportCSV() {
        var csv = "Habit,Date,Completed,Slip\n"
        for habit in habits {
            let escapedTitle = habit.title.replacingOccurrences(of: "\"", with: "\"\"")
            for log in habit.logs.sorted(by: { $0.date < $1.date }) {
                let dateStr = DayKey.string(from: log.date)
                csv += "\"\(escapedTitle)\",\(dateStr),\(log.isCompleted),\(log.isSlip)\n"
            }
        }
        shareText(csv, filename: "HabitTracker_Logs.csv")
    }

    private func shareText(_ text: String, filename: String) {
        let tempURL = FileManager.default.temporaryDirectory.appendingPathComponent(filename)
        try? text.write(to: tempURL, atomically: true, encoding: .utf8)

        let av = UIActivityViewController(activityItems: [tempURL], applicationActivities: nil)
        // Present from the open topmost sheet, not from the view behind it
        guard let presenter = AdManager.topViewController() else { return }
        if let popover = av.popoverPresentationController { // required on iPad
            popover.sourceView = presenter.view
            popover.sourceRect = CGRect(x: presenter.view.bounds.midX, y: presenter.view.bounds.midY, width: 0, height: 0)
            popover.permittedArrowDirections = []
        }
        presenter.present(av, animated: true)
    }

    private func handleImport(_ result: Result<[URL], Error>) {
        guard case .success(let urls) = result, let url = urls.first else { return }
        guard url.startAccessingSecurityScopedResource() else { return }
        defer { url.stopAccessingSecurityScopedResource() }

        guard let data = try? Data(contentsOf: url) else { return }
        let imported = LocalJSONStore.importBackup(from: data, modelContext: modelContext)
        ReminderManager.rescheduleAll(modelContext: modelContext)
        if syncService.isConfigured {
            if imported > 0 { syncService.markAllHabitsEdited(modelContext: modelContext) }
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
