import SwiftUI
import SwiftData

// MARK: - Manage habits

struct HabitManagerSheet: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \Habit.sortOrder) private var habits: [Habit]
    @State private var editingHabit: Habit?
    @State private var habitToDelete: Habit?

    var body: some View {
        let active = habits.filter { !$0.isArchived }
        let archived = habits.filter(\.isArchived)
        SheetPage(title: "Manage habits") {
            if habits.isEmpty {
                EmptyState(icon: "checklist", title: "No habits yet", message: "Add your first one with the + button on Today.")
            }
            if !active.isEmpty { panel(active) }
            if !archived.isEmpty {
                SectionTitle("Archived").padding(.top, 8)
                panel(archived)
            }
        }
        .sheet(item: $editingHabit) { AddHabitSheet(habit: $0) }
        .alert(
            "Delete \(habitToDelete?.title ?? "habit")?",
            isPresented: Binding(get: { habitToDelete != nil }, set: { if !$0 { habitToDelete = nil } }),
            presenting: habitToDelete
        ) { habit in
            Button("Cancel", role: .cancel) {}
            Button("Delete habit", role: .destructive) { delete(habit) }
        } message: { _ in
            Text("Its whole history is deleted too. To keep the history, archive the habit instead.")
        }
    }

    private func panel(_ habits: [Habit]) -> some View {
        FormPanel {
            ForEach(habits) { habit in
                if habit.id != habits.first?.id { RowDivider(startInset: 74) }
                row(habit)
            }
        }
    }

    private func row(_ habit: Habit) -> some View {
        HStack(spacing: 14) {
            HabitIconTile(habit)
            VStack(alignment: .leading, spacing: 0) {
                Text(habit.title).text(AppType.bodyStrong, habit.isArchived ? .secondaryText : .primaryText)
                if !habit.isArchived, !habit.reminderTimes.isEmpty {
                    Text(habit.reminderTimes.map(\.formattedDisplay).joined(separator: ", ")).text(AppType.label, .mutedText)
                }
            }
            .lineLimit(1)
            Spacer(minLength: 0)
            Menu {
                if !habit.isArchived { Button("Edit habit", systemImage: "pencil") { editingHabit = habit } }
                Button(
                    habit.isArchived ? "Bring back" : "Archive",
                    systemImage: habit.isArchived ? "tray.and.arrow.up" : "archivebox"
                ) { setArchived(habit, !habit.isArchived) }
                Button("Delete", systemImage: "trash", role: .destructive) { habitToDelete = habit }
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(Color.mutedText)
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
            }
            .accessibilityLabel("Options for \(habit.title)")
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
        .padding(.vertical, 8)
        .frame(minHeight: 68)
        .contentShape(.rect)
        .onTapGesture { if !habit.isArchived { editingHabit = habit } }
    }

    private func setArchived(_ habit: Habit, _ archived: Bool) {
        withAnimation { habit.isArchived = archived }
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        if archived {
            ReminderManager.removeNotifications(for: habit.id)
        } else {
            ReminderManager.scheduleNotifications(for: habit)
        }
        guard syncService.isConfigured else { return }
        let dto = CloudHabitDTO(habit)
        Task { await syncService.syncHabit(dto) }
    }

    private func delete(_ habit: Habit) {
        let id = habit.id
        ReminderManager.removeNotifications(for: id)
        modelContext.delete(habit)
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        if syncService.isConfigured { Task { await syncService.deleteHabit(id: id) } }
    }
}

// MARK: - Background

struct BackgroundSheet: View {
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @AppStorage("wallpaperTheme") private var wallpaperTheme = "default"
    @State private var showPaywall = false

    var body: some View {
        SheetPage(title: "Background") {
            FormPanel {
                ForEach(WallpaperOption.allCases) { option in
                    let isLocked = option.isPro && !subscriptionManager.isSubscribed
                    let isSelected = option.rawValue == wallpaperTheme
                    if option != WallpaperOption.allCases.first { RowDivider(startInset: 74) }
                    Button {
                        if isLocked { showPaywall = true } else { wallpaperTheme = option.rawValue }
                    } label: {
                        HStack(spacing: 14) {
                            RoundedRectangle(cornerRadius: AppLayout.controlRadius)
                                .fill(option.groundColor)
                                .strokeBorder(Color.trackSurface, lineWidth: 1)
                                .frame(width: 44, height: 44)
                            Text(option.label).text(AppType.bodyStrong)
                            Spacer()
                            if isLocked { ProTag() }
                            if isSelected {
                                Image(systemName: "checkmark").font(.system(size: 16, weight: .bold)).foregroundStyle(Color.cobaltBlue)
                            }
                        }
                        .padding(.horizontal, 16)
                        .frame(minHeight: 64)
                        .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
        }
        .sheet(isPresented: $showPaywall) { SubscriptionPaywallSheet() }
    }
}

// MARK: - PIN lock

/// Asks for the new PIN twice, because a mistyped one would lock the user out.
struct LockSheet: View {
    @Environment(\.dismiss) private var dismiss
    @AppStorage("safeLockEnabled") private var safeLockEnabled = false
    @State private var firstPin: String?
    @State private var mismatch = false

    var body: some View {
        SheetPage(title: "PIN lock") {
            VStack(spacing: 6) {
                Text(firstPin != nil ? "Enter it once more" : safeLockEnabled ? "Choose a new PIN" : "Choose a PIN").text(AppType.heading)
                Text(mismatch ? "Those PINs were different. Start again." : "HabitTracker asks for it each time you open the app.")
                    .text(AppType.label, mismatch ? .negativeRed : .secondaryText)
                    .multilineTextAlignment(.center)
                PinPad(onDigit: { mismatch = false }, onComplete: entered).padding(.top, 24)
                if safeLockEnabled {
                    AppButton("Turn off PIN lock", kind: .quiet, color: .negativeRed, fillsWidth: false) {
                        SafeLockHelper.clearPin()
                        safeLockEnabled = false
                        dismiss()
                    }
                    .padding(.top, 16)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 24)
        }
    }

    private func entered(_ pin: String) {
        guard let first = firstPin else {
            firstPin = pin
            return
        }
        if first == pin {
            SafeLockHelper.savePin(pin)
            safeLockEnabled = true
            dismiss()
        } else {
            firstPin = nil
            mismatch = true
        }
    }
}

// MARK: - Quote

struct QuoteSheet: View {
    @State private var quote: DailyQuote?
    @State private var isLoading = true

    var body: some View {
        SheetPage(title: "Quote of the day") {
            if let quote {
                VStack(alignment: .leading, spacing: 16) {
                    Text("\u{201C}\(quote.text)\u{201D}").text(.hostGrotesk(.medium, size: 28))
                    Text(quote.author).text(AppType.body, .secondaryText)
                }
                .padding(.top, 32)
            }
        } footer: {
            AppButton(isLoading ? "Loading…" : "Show another", kind: .secondary) { Task { await load(another: true) } }
                .disabled(isLoading)
        }
        .task { await load(another: false) }
    }

    private func load(another: Bool) async {
        isLoading = true
        quote = await DailyQuotesService.fetchDailyQuote(forceRefresh: another)
        isLoading = false
    }
}

// MARK: - Mood and stress

struct WellbeingSheet: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(HealthDataManager.self) private var healthDataManager
    @Environment(\.modelContext) private var modelContext

    @State private var weeklyMoods: [Int: String] = [:]
    @State private var pickedDay: Int?
    @State private var showConnect = false
    @State private var showPaywall = false

    /// Moods are stored as these emoji; the words are for people who can't see them.
    private let moodScale = [("😊", "Great"), ("🙂", "Good"), ("😐", "Okay"), ("😔", "Low"), ("😴", "Tired")]

    private var today: Date { DayClock.shared.today }
    private var currentWeekStartDate: Date { DayKey.weekStart(for: today) }
    private var currentWeekStartKey: String { DayKey.string(from: currentWeekStartDate) }
    private var todayIndex: Int { Calendar.current.dateComponents([.day], from: currentWeekStartDate, to: today).day ?? 0 }
    private var selectedDay: Int { pickedDay ?? todayIndex }

    var body: some View {
        SheetPage(title: "Mood and stress") {
            moodCard
            stressCard
            if subscriptionManager.isSubscribed {
                stressHistoryCard
                heartVariabilityCard
            } else {
                FormPanel {
                    NavRow(
                        icon: "waveform.path.ecg",
                        title: "Stress history",
                        hint: "30 days of stress and heart rate variability",
                        showsPro: true
                    ) { showPaywall = true }
                }
            }
        }
        .task {
            loadWeeklyMoods()
            await healthDataManager.checkAuthorizationStatusAndRefresh()
            mergeSyncedMoodsFromHealth()
        }
        .sheet(isPresented: $showConnect) { HealthConnectionSheet { mergeSyncedMoodsFromHealth() } }
        .sheet(isPresented: $showPaywall) { SubscriptionPaywallSheet() }
    }

    // MARK: Mood

    private func dayName(_ index: Int) -> String {
        Calendar.current.date(byAdding: .day, value: index, to: currentWeekStartDate)?.written("EEEE") ?? ""
    }

    private var moodCard: some View {
        AppCard(padding: 12, spacing: 14) {
            SectionTitle(selectedDay == todayIndex ? "How are you today?" : "How was \(dayName(selectedDay))?").padding(.horizontal, 4)
            HStack(spacing: 0) {
                ForEach(moodScale, id: \.0) { emoji, label in
                    let isSelected = weeklyMoods[selectedDay] == emoji
                    Button { setMood(isSelected ? nil : emoji, on: selectedDay) } label: {
                        VStack(spacing: 4) {
                            Text(emoji).font(.system(size: 28))
                            Text(label).text(AppType.caption, isSelected ? .cobaltBlue : .secondaryText).lineLimit(1)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(isSelected ? Color.blueTint : .clear, in: .rect(cornerRadius: AppLayout.controlRadius))
                        .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(label)
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
            RowDivider(startInset: 0)
            HStack(spacing: 0) {
                let initials = weekdayInitials()
                ForEach(0..<7, id: \.self) { day in
                    let isSelected = day == selectedDay
                    Button { pickedDay = day } label: {
                        VStack(spacing: 6) {
                            Text(initials[day]).text(AppType.caption, isSelected ? .cobaltBlue : .mutedText)
                            Group {
                                if let mood = weeklyMoods[day] {
                                    Text(mood).font(.system(size: 22))
                                } else {
                                    Circle().fill(Color.trackSurface).frame(width: 10, height: 10)
                                }
                            }
                            .frame(width: 30, height: 30)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(isSelected ? Color.fieldSurface : .clear, in: .rect(cornerRadius: AppLayout.controlRadius))
                        .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .disabled(day > todayIndex)
                    .accessibilityLabel(dayName(day))
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
            if !subscriptionManager.isSubscribed {
                AppButton("See your week as a chart with Pro", kind: .quiet) { showPaywall = true }
            } else if !weeklyMoods.isEmpty {
                RowDivider(startInset: 0)
                ForEach(moodScale, id: \.0) { emoji, label in
                    let count = weeklyMoods.values.filter { $0 == emoji }.count
                    if count > 0 {
                        HStack(spacing: 10) {
                            Text(emoji).font(.system(size: 18))
                            ProgressBar(progress: Double(count) / 7, color: .cobaltBlue)
                            Text("\(count)").text(AppType.labelStrong, .secondaryText)
                        }
                        .padding(.horizontal, 4)
                        .accessibilityElement()
                        .accessibilityLabel("\(label): \(dayCount(count))")
                    }
                }
            }
        }
    }

    // MARK: Stress

    private var stressCard: some View {
        let provider = healthDataManager.providerName
        let isLinked = healthDataManager.hasRequestedAuthorization
        return AppCard(spacing: 14) {
            SectionTitle("Stress")
            HStack(spacing: 12) {
                StatCell(value: healthDataManager.todayStressAverage.map(String.init) ?? "–", label: "Today")
                StatCell(value: healthDataManager.yesterdayStressAverage.map(String.init) ?? "–", label: "Yesterday")
                StatCell(value: healthDataManager.restingHeartRateBpm.map { "\($0) bpm" } ?? "–", label: "Resting heart")
            }
            Text(isLinked ? healthDataManager.statusMessage : "Connect \(provider) to fill this in from your watch or phone.")
                .text(AppType.label, .secondaryText)
            AppButton(
                healthDataManager.isSyncing ? "Updating…" : isLinked ? "Update from \(provider)" : "Connect \(provider)",
                kind: .secondary
            ) {
                Task {
                    let succeeded = await healthDataManager.requestAccessAndSync()
                    mergeSyncedMoodsFromHealth()
                    if !succeeded { showConnect = true }
                }
            }
            .disabled(healthDataManager.isSyncing)
            if isLinked { AppButton("Enter readings yourself", kind: .quiet) { showConnect = true } }
        }
    }

    private var stressHistoryCard: some View {
        AppCard(spacing: 12) {
            SectionTitle("Stress, last 30 days")
            if healthDataManager.stressCalendarByDate.isEmpty {
                Text("No readings yet.").text(AppType.label, .secondaryText)
            } else {
                HStack(alignment: .bottom, spacing: 3) {
                    ForEach((0..<30).reversed(), id: \.self) { back in
                        let day = Calendar.current.date(byAdding: .day, value: -back, to: today) ?? today
                        let score = healthDataManager.stressCalendarByDate[day]
                        RoundedRectangle(cornerRadius: 3)
                            .fill(stressColor(score))
                            .frame(height: 88 * min(max(Double(score ?? 4) / 100, 0.04), 1))
                    }
                }
                .frame(height: 88, alignment: .bottom)
                .accessibilityHidden(true)
                Text("Green is calm, amber is raised, red is high.").text(AppType.label, .secondaryText)
            }
        }
    }

    private func stressColor(_ score: Int?) -> Color {
        guard let score else { return .trackSurface }
        return score >= 70 ? .negativeRed : score >= 45 ? HabitColor.amber.color : .positiveGreen
    }

    private var heartVariabilityCard: some View {
        let points = healthDataManager.hrvTrendPoints.suffix(14).map(\.ms)
        let highest = max(1, points.max() ?? 1)
        return AppCard(spacing: 12) {
            SectionTitle(text: "Heart rate variability") {
                if let latest = points.last { Text("\(Int(latest.rounded())) ms").text(AppType.labelStrong, .secondaryText) }
            }
            if points.isEmpty {
                Text("No readings yet.").text(AppType.label, .secondaryText)
            } else {
                RateBars(
                    rates: points.map { $0 / highest },
                    color: .cobaltBlue,
                    description: "Heart rate variability, latest \(Int((points.last ?? 0).rounded())) milliseconds",
                    height: 72
                )
            }
        }
    }

    // MARK: Storage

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

    private func setMood(_ mood: String?, on day: Int) {
        weeklyMoods[day] = mood
        let key = "mood_\(currentWeekStartKey)_\(day)"
        if let mood { UserDefaults.standard.set(mood, forKey: key) } else { UserDefaults.standard.removeObject(forKey: key) }
        LocalJSONStore.save(modelContext: modelContext)
        guard syncService.isConfigured,
              let date = Calendar.current.date(byAdding: .day, value: day, to: currentWeekStartDate) else { return }
        let dateString = DayKey.string(from: date)
        Task { await syncService.syncMood(dateString: dateString, emoji: mood) }
    }
}
