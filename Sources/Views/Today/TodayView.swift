import SwiftUI
import SwiftData

enum TodayFilter: String, CaseIterable, Identifiable {
    case all = "All"
    case met = "Met"
    case unmet = "Unmet"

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
    var onOpenSettings: (() -> Void)? = nil
    @Environment(\.modelContext) private var modelContext
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]

    @State private var selectedDate: Date = Calendar.current.startOfDay(for: .now)
    @State private var selectedFilter: TodayFilter = .all
    @State private var selectedTimeFilter: TodayTimeFilter = .all
    @State private var selectedGroup: String = "All"
    @State private var showFilterPopover = false
    @State private var showSearchBar = false
    @State private var searchQuery = ""
    @State private var focusTimerRequest: FocusTimerRequest?
    @State private var inspectingHabit: Habit?
    /// Runs once the insights sheet is gone; two sheets can't be swapped in a single step.
    @State private var afterInspecting: (() -> Void)?
    @State private var showAddSheet = false
    @State private var showPaywallSheet = false
    @State private var editingHabit: Habit?
    @State private var memoPromptLog: HabitLog?
    @State private var memoPromptHabitTitle: String = ""
    @State private var memoDraft: String = ""
    @State private var showMemoAlert: Bool = false
    @AppStorage("checkInMethod") private var checkInMethod: String = "tap"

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
    private var countedHabits: [Habit] {
        dateScheduledHabits.filter { logFor(habit: $0)?.isSkipped != true }
    }

    private var completedCount: Int {
        countedHabits.filter { habit in
            isHabitMet(habit, log: logFor(habit: habit))
        }.count
    }

    private var isAllClear: Bool {
        !countedHabits.isEmpty && completedCount == countedHabits.count && selectedDate <= .now
    }

    private var emptyStateText: (title: String, hint: String) {
        if habits.isEmpty { return ("No habits yet", "Tap + to add your first habit") }
        if dateScheduledHabits.isEmpty { return ("Nothing scheduled", "No habits are due on this day") }
        return ("No habits match", "Adjust your search or filters")
    }

    private var selectedDateLabel: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "EEEE, MMM dd"
        return formatter.string(from: selectedDate)
    }

    var body: some View {
        VStack(spacing: 0) {
            // Top Bar (Adaptive iPhone Header — Left Title + Right Action Cluster)
            let isTodaySelected = Calendar.current.isDateInToday(selectedDate)
            let isFiltered = selectedFilter != .all || selectedTimeFilter != .all
            let filterLabel = isFiltered
                ? [selectedFilter == .all ? nil : selectedFilter.rawValue, selectedTimeFilter == .all ? nil : selectedTimeFilter.rawValue].compactMap { $0 }.joined(separator: " · ")
                : "All"

            VStack(spacing: 8) {
                HStack(alignment: .center, spacing: 8) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(isTodaySelected ? "Today" : selectedDateLabel)
                            .font(.hostGrotesk(.semibold, size: isTodaySelected ? 26 : 19))
                            .foregroundStyle(Color.primaryText)
                            .lineLimit(1)

                        Text(isTodaySelected ? "\(selectedDateLabel) · \(completedCount) / \(countedHabits.count)" : "\(completedCount) / \(countedHabits.count) met")
                            .font(.hostGrotesk(.medium, size: 12))
                            .monospacedDigit()
                            .contentTransition(.numericText())
                            .foregroundStyle(Color.cobaltBlue)
                            .lineLimit(1)
                    }

                    Spacer(minLength: 8)

                    HStack(spacing: 6) {
                        Button {
                            withAnimation(reduceMotion ? .none : .snappySpring) {
                                showFilterPopover.toggle()
                            }
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "line.3.horizontal.decrease")
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundStyle(Color.cobaltBlue)

                                Text(filterLabel)
                                    .font(.hostGrotesk(.medium, size: 12))
                                    .foregroundStyle(Color.primaryText)
                                    .lineLimit(1)

                                Image(systemName: showFilterPopover ? "chevron.up" : "chevron.down")
                                    .font(.system(size: 9, weight: .semibold))
                                    .foregroundStyle(Color.mutedText)
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 7)
                            .background((isFiltered || showFilterPopover) ? Color.cobaltBlue.opacity(0.14) : Color.cardSurface)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(AppPillButtonStyle())

                        Button {
                            withAnimation(reduceMotion ? .none : .snappySpring) {
                                showSearchBar.toggle()
                                if !showSearchBar { searchQuery = "" }
                            }
                        } label: {
                            Image(systemName: "magnifyingglass")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(Color.cobaltBlue)
                                .frame(width: 32, height: 32)
                                .background((showSearchBar || !searchQuery.isEmpty) ? Color.cobaltBlue.opacity(0.14) : Color.cardSurface)
                                .clipShape(Circle())
                        }
                        .buttonStyle(AppPillButtonStyle())

                        Button {
                            focusTimerRequest = FocusTimerRequest(habit: nil)
                        } label: {
                            Image(systemName: "timer")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(Color.cobaltBlue)
                                .frame(width: 32, height: 32)
                                .background(Color.cardSurface)
                                .clipShape(Circle())
                        }
                        .buttonStyle(AppPillButtonStyle())

                        Button {
                            onOpenSettings?()
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(Color.cardSurface)
                                    .frame(width: 32, height: 32)

                                Text(syncService.isAuthenticated ? syncService.displayName.prefix(1).uppercased() : "●")
                                    .font(.hostGrotesk(.semibold, size: 12))
                                    .foregroundStyle(Color.cobaltBlue)
                            }
                        }
                        .buttonStyle(AppPillButtonStyle())
                    }
                }

                if showFilterPopover {
                    VStack(alignment: .leading, spacing: 10) {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text("Status")
                                    .font(.hostGrotesk(.semibold, size: 11))
                                    .foregroundStyle(Color.mutedText)
                                Spacer()
                                if isFiltered {
                                    Button("Reset") {
                                        withAnimation(reduceMotion ? .none : .snappySpring) {
                                            selectedFilter = .all
                                            selectedTimeFilter = .all
                                        }
                                    }
                                    .font(.hostGrotesk(.semibold, size: 11))
                                    .foregroundStyle(Color.cobaltBlue)
                                }
                            }

                            HStack(spacing: 6) {
                                ForEach([TodayFilter.met, TodayFilter.unmet, TodayFilter.all]) { status in
                                    let isSel = selectedFilter == status
                                    Button {
                                        withAnimation(reduceMotion ? .none : .snappySpring) { selectedFilter = status }
                                    } label: {
                                        Text(status.rawValue)
                                            .font(.hostGrotesk(isSel ? .semibold : .medium, size: 12))
                                            .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 6)
                                            .background(isSel ? Color.cobaltBlue : Color.pageGround)
                                            .clipShape(Capsule())
                                    }
                                    .buttonStyle(AppPillButtonStyle())
                                }
                            }
                        }

                        Divider()

                        VStack(alignment: .leading, spacing: 6) {
                            Text("Time")
                                .font(.hostGrotesk(.semibold, size: 11))
                                .foregroundStyle(Color.mutedText)

                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 6) {
                                    ForEach(TodayTimeFilter.allCases) { tf in
                                        let isSel = selectedTimeFilter == tf
                                        Button {
                                            withAnimation(reduceMotion ? .none : .snappySpring) { selectedTimeFilter = tf }
                                        } label: {
                                            Text(tf.rawValue)
                                                .font(.hostGrotesk(isSel ? .semibold : .medium, size: 12))
                                                .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                                .padding(.horizontal, 12)
                                                .padding(.vertical, 6)
                                                .background(isSel ? Color.cobaltBlue : Color.pageGround)
                                                .clipShape(Capsule())
                                        }
                                        .buttonStyle(AppPillButtonStyle())
                                    }
                                }
                            }
                        }
                    }
                    .padding(12)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
                    .transition(.scale(scale: 0.96, anchor: .top).combined(with: .opacity))
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)
            .padding(.bottom, 6)

            if showSearchBar {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 13))
                        .foregroundStyle(Color.cobaltBlue)

                    TextField("Search habits, groups or #tags...", text: $searchQuery)
                        .font(.hostGrotesk(.regular, size: 13))
                        .foregroundStyle(Color.primaryText)

                    if !searchQuery.isEmpty {
                        Button {
                            searchQuery = ""
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 14))
                                .foregroundStyle(Color.mutedText)
                        }
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(Color.cardSurface)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
                .padding(.horizontal, 16)
                .padding(.bottom, 6)
                .transition(.move(edge: .top).combined(with: .opacity))
            }

            // 7-day Horizontal Week Strip
            WeekStripView(selectedDate: $selectedDate)
                .padding(.bottom, 4)

            if !availableGroups.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(availableGroups, id: \.self) { grp in
                            let isSel = selectedGroup == grp
                            Button {
                                selectedGroup = grp
                            } label: {
                                Text(grp)
                                    .font(.hostGrotesk(isSel ? .semibold : .medium, size: 12))
                                    .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 5)
                                    .background(isSel ? Color.cobaltBlue : Color.cardSurface)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 6)
                }
            }

            if checkInMethod == "swipe" && !scheduledHabits.isEmpty {
                HStack(spacing: 4) {
                    Image(systemName: "hand.draw")
                        .font(.system(size: 11))
                    Text("Swipe a habit card to check in · Tap to edit")
                        .font(.hostGrotesk(.regular, size: 11))
                }
                .foregroundStyle(Color.mutedText)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.bottom, 4)
            }

            // All-Done Celebration Banner
            if isAllClear && !scheduledHabits.isEmpty {
                HStack(spacing: 12) {
                    AllDoneCelebrationIllustration(size: 44)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(isTodaySelected ? "All clear for today!" : "All clear for this day!")
                            .font(.hostGrotesk(.semibold, size: 14))
                            .foregroundStyle(Color.inverseText)

                        Text("\(completedCount) of \(countedHabits.count) habits completed cleanly.")
                            .font(.hostGrotesk(.regular, size: 12))
                            .foregroundStyle(Color.inverseText.opacity(0.8))
                    }
                    Spacer()
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(Color.navySurface)
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.navyTrack, lineWidth: 1))
                .padding(.horizontal, 16)
                .padding(.bottom, 6)
                .transition(.scale(scale: 0.95).combined(with: .opacity))
            }

            // Habit List or Empty State
            if scheduledHabits.isEmpty {
                Spacer()
                VStack(spacing: 12) {
                    EmptyHabitsIllustration(size: 116)

                    Text(emptyStateText.title)
                        .font(.hostGrotesk(.medium, size: 18))
                        .foregroundStyle(Color.secondaryText)

                    Text(emptyStateText.hint)
                        .font(.hostGrotesk(.regular, size: 14))
                        .foregroundStyle(Color.mutedText)
                }
                .padding(.bottom, 80)
                Spacer()
            } else {
                ScrollView {
                    LazyVStack(spacing: 10) {
                        ForEach(scheduledHabits) { habit in
                            HabitRowView(
                                habit: habit,
                                date: selectedDate,
                                log: logFor(habit: habit),
                                checkInMethod: checkInMethod,
                                isSubscribed: subscriptionManager.isSubscribed,
                                onToggle: {
                                    toggleCompletion(for: habit)
                                },
                                onCompleteWhole: {
                                    toggleCompletion(for: habit, completeWhole: true)
                                },
                                onSlip: habit.type == .quit ? {
                                    markSlip(for: habit)
                                } : nil,
                                onSkip: habit.type == .build ? {
                                    toggleSkip(for: habit)
                                } : nil,
                                onInspect: {
                                    inspectingHabit = habit
                                },
                                onStartTimer: habit.type == .build ? {
                                    focusTimerRequest = FocusTimerRequest(habit: habit)
                                } : nil,
                                onEdit: {
                                    editingHabit = habit
                                }
                            )
                            .transition(.scale(scale: 0.96).combined(with: .opacity))
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 96) // Breathing room above floating navigation bar
                    .animation(.snappySpring, value: scheduledHabits.map(\.id))
                }
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .task {
            await syncService.syncTodayStats(habits: habits)
        }
        .sheet(isPresented: $showAddSheet) {
            AddHabitSheet()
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
        .alert("Memo · \(memoPromptHabitTitle)", isPresented: $showMemoAlert) {
            TextField("Note after completion (optional)", text: $memoDraft)
            Button("Save Note") {
                if let log = memoPromptLog {
                    log.memo = memoDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                    persist(log)
                }
            }
            Button("Skip", role: .cancel) {}
        }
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

    private func toggleCompletion(for habit: Habit, completeWhole: Bool = false) {
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        let wasCompleted = log.isCompleted
        let target = max(1, habit.targetValue)
        withAnimation(.snappySpring) {
            if target > 1, habit.type == .build {
                log.progressValue = wasCompleted ? 0 : (completeWhole ? target : min(target, log.progressValue + 1))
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
        withAnimation(.snappySpring) {
            log.isSkipped.toggle()
            log.isCompleted = false
            log.isSlip = false
            log.progressValue = 0
        }
        persist(log)
    }

    private func markSlip(for habit: Habit) {
        let log = HabitLog.findOrCreateLog(for: habit, on: selectedDate, context: modelContext)
        withAnimation(.snappySpring) {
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
