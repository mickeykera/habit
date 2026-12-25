import SwiftUI
import SwiftData

enum TodayFilter: String, CaseIterable, Identifiable {
    case all = "All"
    case met = "Done"
    case unmet = "To do"

    var id: String { rawValue }
}

enum TodayTimeFilter: String, CaseIterable, Identifiable {
    case all = "All"
    case anytime = "Anytime"
    case morning = "Morning"
    case afternoon = "Afternoon"
    case evening = "Evening"

    var id: String { rawValue }
    var key: String { rawValue.lowercased() }
}

/// Which habit the focus timer opens with (nil lets the user pick one).
private struct FocusTimerRequest: Identifiable {
    let id = UUID()
    let habit: Habit?
}

struct TodayView: View {
    var onAdd: () -> Void = {}
    @Environment(\.modelContext) private var modelContext
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]

    @State private var selectedDate = DayClock.shared.today
    @State private var selectedFilter: TodayFilter = .all
    @State private var selectedTimeFilter: TodayTimeFilter = .all
    @State private var selectedGroup: String = "All"
    @State private var showFilters = false
    @State private var showSearchBar = false
    @State private var searchQuery = ""
    @State private var focusTimerRequest: FocusTimerRequest?
    @State private var inspectingHabit: Habit?
    /// Runs once the insights sheet is gone; two sheets can't be swapped in a single step.
    @State private var afterInspecting: (() -> Void)?
    @State private var showPaywallSheet = false
    @State private var editingHabit: Habit?
    @State private var memoPromptLog: HabitLog?
    @State private var memoPromptHabitTitle: String = ""
    @State private var memoDraft: String = ""
    @State private var showMemoAlert: Bool = false
    @AppStorage("checkInMethod") private var checkInMethod: String = "tap"
    @FocusState private var isSearching: Bool

    private var today: Date { DayClock.shared.today }

    private var availableGroups: [String] {
        let groups = Array(Set(habits.map { $0.groupName.isEmpty ? "General" : $0.groupName })).sorted()
        return groups.count > 1 ? ["All"] + groups : []
    }

    private func isHabitMet(_ habit: Habit, log: HabitLog?) -> Bool {
        if habit.type == .quit {
            return log?.isSlip != true
        }
        return log?.isCompleted ?? false
    }

    private var dateScheduledHabits: [Habit] {
        habits.filter { $0.isScheduled(on: selectedDate) }
    }

    private var scheduledHabits: [Habit] {
        return dateScheduledHabits.filter { habit in
            if selectedGroup != "All" && (habit.groupName.isEmpty ? "General" : habit.groupName) != selectedGroup {
                return false
            }
            if selectedTimeFilter != .all && habit.timeRange.lowercased() != selectedTimeFilter.key {
                return false
            }
            let trimmedQuery = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            if !trimmedQuery.isEmpty {
                let matches = habit.title.lowercased().contains(trimmedQuery) ||
                    habit.habitDescription.lowercased().contains(trimmedQuery) ||
                    habit.groupName.lowercased().contains(trimmedQuery) ||
                    habit.tagsStorage.lowercased().contains(trimmedQuery)
                if !matches { return false }
            }
            let met = isHabitMet(habit, log: logFor(habit: habit))
            switch selectedFilter {
            case .all:
                return true
            case .met:
                return met
            case .unmet:
                return !met
            }
        }
    }

    /// Skipped habits are neutral: they count neither as done nor as remaining.
    /// Counted like everywhere else: skipped habits and spare "times a week" days are left out.
    /// Nothing is due yet on a future day, so there the planned habits are counted.
    private var dayTally: CompletionTally {
        selectedDate > today ? CompletionTally(scheduled: dateScheduledHabits.count) : tally(on: selectedDate)
    }

    private func tally(on date: Date) -> CompletionTally {
        CompletionTally(habits.map { HabitDayEvaluator($0, today: today) }, on: [date])
    }

    private var hasFilters: Bool { selectedFilter != .all || selectedTimeFilter != .all || selectedGroup != "All" }

    private func clearFilters() {
        selectedFilter = .all
        selectedTimeFilter = .all
        selectedGroup = "All"
        searchQuery = ""
        showSearchBar = false
    }

    private func animated(_ change: () -> Void) {
        withAnimation(reduceMotion ? nil : .snappySpring, change)
    }

    private var headerTitle: String {
        let calendar = Calendar.current
        switch calendar.dateComponents([.day], from: today, to: selectedDate).day {
        case 0: return "Today"
        case -1: return "Yesterday"
        case 1: return "Tomorrow"
        default: return selectedDate.written("EEEE")
        }
    }

    private var headerSubtitle: String {
        let sameYear = Calendar.current.isDate(selectedDate, equalTo: today, toGranularity: .year)
        return selectedDate.written(sameYear ? "MMMMd" : "MMMMdyyyy")
    }

    /// Share of the day's habits that are done, for the rings in the week strip.
    private func progress(on date: Date) -> Double { tally(on: date).rate }

    private var sections: [(slot: TodayTimeFilter, habits: [Habit])] {
        let grouped = Dictionary(grouping: scheduledHabits) { habit in
            TodayTimeFilter.allCases.first { $0 != .all && $0.key == habit.timeRange.lowercased() } ?? .anytime
        }
        return TodayTimeFilter.allCases.compactMap { slot in grouped[slot].map { (slot, $0) } }
    }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: headerTitle, subtitle: headerSubtitle) {
                if selectedDate != today {
                    AppIconButton(icon: "calendar.circle", label: "Back to today", tint: .cobaltBlue) {
                        animated { selectedDate = today }
                    }
                }
                AppIconButton(icon: "timer", label: "Focus timer") { focusTimerRequest = FocusTimerRequest(habit: nil) }
                AppIconButton(icon: "magnifyingglass", label: "Search habits", active: showSearchBar) {
                    animated {
                        showSearchBar.toggle()
                        if !showSearchBar { searchQuery = "" }
                    }
                    isSearching = showSearchBar
                }
                AppIconButton(icon: "slider.horizontal.3", label: "Filter habits", active: showFilters || hasFilters) {
                    animated { showFilters.toggle() }
                }
            }
            WeekStripView(selectedDate: $selectedDate, today: today, progress: progress)
            if showSearchBar { searchField }
            if showFilters { filterPanel }
            if scheduledHabits.isEmpty { emptyState } else { habitList }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .overlay(alignment: .bottomTrailing) { addButton }
        .onChange(of: today) { old, new in
            // A new day has started: follow it, unless the user is looking at another day
            if selectedDate == old { selectedDate = new }
        }
        .task {
            await syncService.syncTodayStats(habits: habits)
        }
        .sheet(item: $editingHabit) { habit in
            AddHabitSheet(habit: habit)
        }
        .sheet(isPresented: $showPaywallSheet) {
            SubscriptionPaywallSheet()
        }
        .sheet(item: $focusTimerRequest) { request in
            FocusTimerSheet(
                habits: habits,
                initialHabit: request.habit
            ) { targetHabit, focusMinutes in
                completeFocusSession(for: targetHabit, minutes: focusMinutes)
            }
        }
        .sheet(item: $inspectingHabit, onDismiss: {
            afterInspecting?()
            afterInspecting = nil
        }) { detailHabit in
            HabitDetailSheet(
                habit: detailHabit,
                selectedDate: selectedDate,
                onSaveMemo: { noteText in
                    saveNote(for: detailHabit, memo: noteText)
                },
                onStartTimer: {
                    afterInspecting = { focusTimerRequest = FocusTimerRequest(habit: detailHabit) }
                },
                onEditHabit: {
                    afterInspecting = { editingHabit = detailHabit }
                }
            )
        }
        .alert("Add a note?", isPresented: $showMemoAlert) {
            TextField("How did it go?", text: $memoDraft)
            Button("Save note") {
                if let log = memoPromptLog {
                    log.memo = memoDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                    persist(log)
                }
            }
            Button("Not now", role: .cancel) {}
        } message: {
            Text(memoPromptHabitTitle)
        }
    }

    // MARK: - Parts

    private var searchField: some View {
        AppTextField(
            label: "Search habits",
            text: $searchQuery,
            placeholder: "Name, group or tag",
            showsLabel: false,
            icon: "magnifyingglass",
            background: .cardSurface
        ) {
            if !searchQuery.isEmpty {
                AppIconButton(icon: "xmark.circle.fill", label: "Clear search", tint: .mutedText) { searchQuery = "" }
            }
        }
        .focused($isSearching)
        .submitLabel(.search)
        .autocorrectionDisabled()
        .padding(.horizontal, AppLayout.screenPadding)
        .padding(.top, 10)
        .transition(.opacity)
    }

    private var filterPanel: some View {
        AppCard(padding: 0) {
            Color.clear.frame(height: 8)
            filterRow("Status", options: TodayFilter.allCases, selected: selectedFilter, label: \.rawValue) { selectedFilter = $0 }
            filterRow("Time of day", options: TodayTimeFilter.allCases, selected: selectedTimeFilter, label: \.rawValue) {
                selectedTimeFilter = $0
            }
            if !availableGroups.isEmpty {
                filterRow("Group", options: availableGroups, selected: selectedGroup, label: \.self) { selectedGroup = $0 }
            }
            if hasFilters {
                AppButton("Clear filters", kind: .quiet) { animated { clearFilters() } }
            } else {
                Color.clear.frame(height: 10)
            }
        }
        .padding(.horizontal, AppLayout.screenPadding)
        .padding(.top, 10)
        .transition(.opacity)
    }

    @ViewBuilder
    private func filterRow<Option: Hashable>(
        _ title: String,
        options: [Option],
        selected: Option,
        label: @escaping (Option) -> String,
        onSelect: @escaping (Option) -> Void
    ) -> some View {
        Text(title).text(AppType.labelStrong, .secondaryText).padding(.leading, 16).padding(.top, 6)
        ChipStrip {
            ForEach(options, id: \.self) { option in
                FormChip(label: label(option), selected: option == selected) { animated { onSelect(option) } }
            }
        }
    }

    private var emptyState: some View {
        VStack {
            Spacer()
            if habits.isEmpty {
                EmptyState(
                    icon: "checkmark.circle.fill",
                    title: "Start your first habit",
                    message: "Pick one from the list or make your own. Small and daily works best.",
                    actionLabel: "Add a habit",
                    action: onAdd
                )
            } else if dateScheduledHabits.isEmpty {
                EmptyState(icon: "calendar.badge.checkmark", title: "Nothing planned", message: "None of your habits are due on this day.")
            } else {
                EmptyState(
                    icon: "magnifyingglass",
                    title: "No matching habits",
                    message: "No habit on this day fits your search or filters.",
                    actionLabel: "Clear filters",
                    action: { animated { clearFilters() } }
                )
            }
            Spacer()
        }
        .padding(.bottom, 72)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var habitList: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 10) {
                dayProgress
                if checkInMethod == "swipe", habits.reduce(0, { $0 + $1.logs.count }) < 3 {
                    Label("Swipe a habit to check it in, tap it to edit", systemImage: "hand.draw").text(AppType.label, .secondaryText)
                }
                ForEach(sections, id: \.slot) { section in
                    if sections.count > 1 {
                        Text(section.slot.rawValue)
                            .text(AppType.section)
                            .padding(.top, 8)
                            .accessibilityAddTraits(.isHeader)
                    }
                    ForEach(section.habits) { habit in card(for: habit) }
                }
            }
            .padding(.horizontal, AppLayout.screenPadding)
            .padding(.top, 14)
            .padding(.bottom, 96) // Room at the end, so the add button never covers the last habit
        }
        .scrollDismissesKeyboard(.immediately)
    }

    private func card(for habit: Habit) -> some View {
        HabitRowView(
            habit: habit,
            log: logFor(habit: habit),
            streak: StreakCalculator.currentStreak(HabitDayEvaluator(habit), asOf: selectedDate),
            swipeMode: checkInMethod == "swipe",
            canSkip: subscriptionManager.isSubscribed,
            actions: HabitCardActions(
                checkIn: { toggle(habit) },
                completeAll: { toggle(habit, completeWhole: true) },
                toggleSkip: { toggleSkip(for: habit) },
                openDetails: { inspectingHabit = habit },
                startTimer: { focusTimerRequest = FocusTimerRequest(habit: habit) },
                edit: { editingHabit = habit }
            )
        )
        // A new day gets a new card, so a half-finished swipe never carries over
        .id("\(habit.id)-\(selectedDate.timeIntervalSince1970)")
    }

    private var dayProgress: some View {
        let tally = dayTally
        let total = tally.scheduled
        let done = tally.done
        let allDone = total > 0 && done == total && selectedDate <= today
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) {
                if allDone { Image(systemName: "checkmark.circle.fill").foregroundStyle(Color.positiveGreen) }
                Text(
                    total == 0 ? (selectedDate == today ? "Nothing due today" : "Nothing due")
                        : allDone ? (selectedDate == today ? "All done for today" : "All done")
                        : "\(done) of \(total) done"
                )
                .text(AppType.labelStrong, allDone ? .positiveGreen : .secondaryText)
            }
            ProgressBar(progress: total == 0 ? 0 : Double(done) / Double(total), color: allDone ? .positiveGreen : .cobaltBlue)
        }
        .padding(.bottom, 4)
        .accessibilityElement(children: .combine)
    }

    private var addButton: some View {
        Button(action: onAdd) {
            Image(systemName: "plus")
                .font(.system(size: 22, weight: .semibold))
                .foregroundStyle(Color.cobaltLabel)
                .frame(width: 58, height: 58)
                .background(Color.cobaltBlue, in: .rect(cornerRadius: 18))
        }
        .buttonStyle(AppPillButtonStyle(pressedScale: 0.94))
        .padding(.trailing, AppLayout.screenPadding)
        .padding(.bottom, 16)
        .accessibilityLabel("Add a habit")
    }

    // MARK: - Helpers

    private func logFor(habit: Habit) -> HabitLog? {
        let startOfDay = Calendar.current.startOfDay(for: selectedDate)
        return habit.logs.first {
            Calendar.current.isDate($0.date, inSameDayAs: startOfDay)
        }
    }

    private func completeFocusSession(for habit: Habit, minutes: Int) {
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        log.isCompleted = true
        log.isSlip = false
        log.isSkipped = false
        log.progressValue = max(1, habit.targetValue)
        if log.memo.isEmpty {
            log.memo = "Focused \(minutes)m session"
        }
        persist(log)
    }

    private func saveNote(for habit: Habit, memo: String) {
        // Nothing to store: don't leave an empty log behind
        if memo.isEmpty && logFor(habit: habit) == nil { return }
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        log.memo = memo
        persist(log)
    }

    /// Tapping or swiping a card: habits to quit log a slip, all others count up.
    private func toggle(_ habit: Habit, completeWhole: Bool = false) {
        if habit.type == .quit { markSlip(for: habit) } else { toggleCompletion(for: habit, completeWhole: completeWhole) }
    }

    private func toggleCompletion(for habit: Habit, completeWhole: Bool) {
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        let wasCompleted = log.isCompleted
        let target = max(1, habit.targetValue)
        animated {
            if target > 1, habit.type == .build {
                log.progressValue = wasCompleted ? 0 : (completeWhole ? target : HabitAmount.afterTap(log.progressValue, target: target, unit: habit.unit))
                log.isCompleted = log.progressValue >= target
                log.isSlip = false
                log.isSkipped = false
            } else {
                log.toggle(for: habit)
            }
        }
        persist(log)
        if !wasCompleted && log.isCompleted {
            // Only the type: habit names are private
            FirebaseAnalyticsHelper.logHabitCompleted(habitType: habit.typeRawValue)
        }
        if log.isCompleted { promptForMemo(log, habit: habit) }
    }

    private func toggleSkip(for habit: Habit) {
        guard subscriptionManager.isSubscribed else {
            showPaywallSheet = true
            return
        }
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        animated {
            log.isSkipped.toggle()
            log.isCompleted = false
            log.isSlip = false
            log.progressValue = 0
        }
        persist(log)
    }

    private func markSlip(for habit: Habit) {
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        animated {
            log.toggle(for: habit, asSlip: true)
        }
        persist(log)
        if log.isSlip { promptForMemo(log, habit: habit) }
    }

    private func promptForMemo(_ log: HabitLog, habit: Habit) {
        guard habit.memoAfterCompletion else { return }
        memoPromptLog = log
        memoPromptHabitTitle = habit.title
        memoDraft = log.memo
        showMemoAlert = true
    }

    /// Saves locally, then pushes the log and today's totals to the cloud.
    private func persist(_ log: HabitLog) {
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        guard syncService.isConfigured, let habit = log.habit else { return }
        let dto = CloudHabitLogDTO(log, habitId: habit.id)
        Task {
            await syncService.syncHabitLog(dto)
            await syncService.syncTodayStats(habits: habits)
        }
    }
}

#Preview {
    TodayView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
}
