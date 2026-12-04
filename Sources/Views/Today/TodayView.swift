import SwiftUI
import SwiftData

enum TodayFilter: String, CaseIterable, Identifiable {
    case all = "All"
    case build = "Build"
    case quit = "Quit"

    var id: String { rawValue }
}

struct TodayView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(SupabaseSyncService.self) private var syncService
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]

    @State private var selectedDate: Date = Calendar.current.startOfDay(for: .now)
    @State private var selectedFilter: TodayFilter = .all
    @State private var selectedGroup: String = "All"
    @State private var showAddSheet = false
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

    private var scheduledHabits: [Habit] {
        return habits.filter { habit in
            guard habit.isScheduled(on: selectedDate) else { return false }
            if selectedGroup != "All" && (habit.groupName.isEmpty ? "General" : habit.groupName) != selectedGroup {
                return false
            }

            switch selectedFilter {
            case .all:
                return true
            case .build:
                return habit.type == .build
            case .quit:
                return habit.type == .quit
            }
        }
    }

    private var completedCount: Int {
        scheduledHabits.filter { habit in
            logFor(habit: habit)?.isCompleted ?? false
        }.count
    }

    private var selectedDateLabel: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "EEEE, MMM dd"
        return formatter.string(from: selectedDate)
    }

    var body: some View {
        VStack(spacing: 0) {
            // Top Bar
            HStack(alignment: .center) {
                // Left: Filter Pill
                Menu {
                    ForEach(TodayFilter.allCases) { filter in
                        Button {
                            withAnimation(.snappySpring) {
                                selectedFilter = filter
                            }
                        } label: {
                            HStack {
                                Text(filter.rawValue)
                                if selectedFilter == filter {
                                    Image(systemName: "checkmark")
                                }
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Text(selectedFilter.rawValue)
                            .font(.hostGrotesk(.medium, size: 13))
                            .foregroundStyle(Color.primaryText)

                        Image(systemName: "chevron.down")
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundStyle(Color.mutedText)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(Color.cardSurface)
                    .clipShape(Capsule())
                }
                .buttonStyle(AppPillButtonStyle())

                Spacer()

                // Center: Today title + selected date
                let isTodaySelected = Calendar.current.isDateInToday(selectedDate)
                VStack(spacing: 2) {
                    Text(isTodaySelected ? "Today" : selectedDateLabel)
                        .font(.hostGrotesk(.medium, size: isTodaySelected ? 22 : 18))
                        .foregroundStyle(Color.primaryText)

                    Text(isTodaySelected ? "\(selectedDateLabel) · \(completedCount) / \(scheduledHabits.count)" : "\(completedCount) / \(scheduledHabits.count)")
                        .font(.hostGrotesk(.medium, size: 12))
                        .monospacedDigit()
                        .foregroundStyle(Color.cobaltBlue)
                }

                Spacer()

                // Right: Profile/Status Button
                ZStack {
                    Circle()
                        .fill(Color.cardSurface)
                        .frame(width: 36, height: 36)

                    Text(syncService.isAuthenticated ? syncService.displayName.prefix(1).uppercased() : "●")
                        .font(.hostGrotesk(.semibold, size: 13))
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 14)
            .padding(.bottom, 8)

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

            // Habit List or Empty State
            if scheduledHabits.isEmpty {
                Spacer()
                VStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(Color.cobaltBlue.opacity(0.12))
                            .frame(width: 64, height: 64)

                        Image(systemName: "sparkles")
                            .font(.system(size: 28))
                            .foregroundStyle(Color.cobaltBlue)
                    }

                    Text("No habits scheduled")
                        .font(.hostGrotesk(.medium, size: 18))
                        .foregroundStyle(Color.secondaryText)

                    Text("Tap + to add or unfilter your habits")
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
                                onToggle: {
                                    toggleCompletion(for: habit)
                                },
                                onSlip: habit.type == .quit ? {
                                    markSlip(for: habit)
                                } : nil,
                                onEdit: {
                                    editingHabit = habit
                                }
                            )
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 96) // Breathing room above floating navigation bar
                }
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .task {
            autoSyncDailyStats()
        }
        .sheet(isPresented: $showAddSheet) {
            AddHabitSheet()
        }
        .sheet(item: $editingHabit) { habit in
            AddHabitSheet(habit: habit)
        }
        .alert("Memo · \(memoPromptHabitTitle)", isPresented: $showMemoAlert) {
            TextField("Note after completion (optional)", text: $memoDraft)
            Button("Save Note") {
                if let log = memoPromptLog {
                    log.memo = memoDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                    try? modelContext.save()
                    LocalJSONStore.save(modelContext: modelContext)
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

    private func toggleCompletion(for habit: Habit) {
        let existing = logFor(habit: habit)
        let isCurrentlyDone = existing?.isCompleted ?? false
        let target = max(1, habit.targetValue)
        withAnimation(.snappySpring) {
            if target > 1, habit.type == .build {
                if let existing {
                    if existing.isCompleted {
                        existing.progressValue = 0
                        existing.isCompleted = false
                    } else {
                        existing.progressValue += 1
                        existing.isCompleted = existing.progressValue >= target
                    }
                } else {
                    let newLog = HabitLog(
                        date: selectedDate,
                        isCompleted: 1 >= target,
                        isSlip: false,
                        progressValue: 1,
                        habit: habit
                    )
                    modelContext.insert(newLog)
                }
            } else {
                HabitLog.toggleLog(
                    for: habit,
                    on: selectedDate,
                    context: modelContext
                )
            }
        }
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        let updatedLog = logFor(habit: habit)
        if !isCurrentlyDone, updatedLog?.isCompleted == true {
            FirebaseAnalyticsHelper.logHabitCompleted(habitType: habit.title)
        }
        if habit.memoAfterCompletion, let updatedLog, updatedLog.isCompleted {
            memoPromptLog = updatedLog
            memoPromptHabitTitle = habit.title
            memoDraft = updatedLog.memo
            showMemoAlert = true
        }
        if let updatedLog {
            syncLogToCloud(updatedLog, habitId: habit.id)
        }
        autoSyncDailyStats()
    }

    private func markSlip(for habit: Habit) {
        withAnimation(.snappySpring) {
            HabitLog.toggleLog(
                for: habit,
                on: selectedDate,
                asSlip: true,
                context: modelContext
            )
        }
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        let updatedLog = logFor(habit: habit)
        if habit.memoAfterCompletion, let updatedLog, updatedLog.isSlip {
            memoPromptLog = updatedLog
            memoPromptHabitTitle = habit.title
            memoDraft = updatedLog.memo
            showMemoAlert = true
        }
        if let updatedLog {
            syncLogToCloud(updatedLog, habitId: habit.id)
        }
        autoSyncDailyStats()
    }

    private func syncLogToCloud(_ log: HabitLog, habitId: UUID) {
        guard syncService.isConfigured else { return }
        let dto = CloudHabitLogDTO(
            id: log.id,
            habitId: habitId,
            date: log.date,
            isCompleted: log.isCompleted,
            isSlip: log.isSlip
        )
        Task {
            await syncService.syncHabitLog(dto)
        }
    }

    private func autoSyncDailyStats() {
        guard syncService.isConfigured else { return }
        let scheduled = scheduledHabits.count
        let completed = completedCount
        let rate = scheduled > 0 ? Double(completed) / Double(scheduled) : 0.0
        let streak = habits.map { StreakCalculator.currentStreak(for: $0, asOf: selectedDate, logs: $0.logs) }.max() ?? 0
        Task {
            try? await syncService.syncDailyStats(
                completedCount: completed,
                scheduledCount: scheduled,
                completionRate: rate,
                activeStreak: streak
            )
        }
    }
}

#Preview {
    TodayView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
}
