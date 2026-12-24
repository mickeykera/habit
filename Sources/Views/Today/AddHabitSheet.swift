import SwiftUI
import SwiftData

private struct EditableReminderSlot: Identifiable, Hashable {
    let id: UUID
    var time: HabitReminderTime

    init(id: UUID = UUID(), time: HabitReminderTime) {
        self.id = id
        self.time = time
    }
}

struct AddHabitSheet: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.dismiss) private var dismiss
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(AdManager.self) private var adManager
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Query(filter: #Predicate<Habit> { !$0.isArchived }) private var allHabits: [Habit]

    let existingHabit: Habit?

    @State private var showCustomForm: Bool = false
    @State private var selectedPresetCategory: HabitPresetCategory = .popular

    @State private var title: String = ""
    @State private var habitDescription: String = ""
    @State private var customIcon: String = ""
    @State private var showIconPicker: Bool = false

    @State private var groupName: String = "General"
    @State private var showNewGroupAlert: Bool = false
    @State private var newGroupText: String = ""
    @State private var customGroups: [String] = []
    @State private var selectedTags: Set<String> = []
    @State private var customTagInput: String = ""

    @State private var habitType: HabitType = .build
    @State private var goalPeriodType: String = "day"
    @State private var goalPeriodDaysText: String = "1"
    @State private var targetValue: Int = 1
    @State private var unit: String = "times"

    @State private var taskDaysMode: String = "everyday"
    @State private var selectedDays: Set<Int> = [] // 0=Sun..6=Sat
    @State private var taskFrequencyCount: Int = 3
    @State private var selectedMonthDays: Set<Int> = [1, 15]

    @State private var timeRange: String = "anytime"

    @State private var hasReminder: Bool = false
    @State private var reminderSlots: [EditableReminderSlot] = [EditableReminderSlot(time: HabitReminderTime(hour: 9, minute: 0))]
    @State private var selectedSlotID: UUID?
    @State private var wheelDate: Date = HabitReminderTime(hour: 9, minute: 0).date
    @State private var reminderSoundName: String = "Default"

    @State private var memoAfterCompletion: Bool = false
    @State private var chartType: String = "bar"
    @State private var termDays: Int = 0
    @State private var useCustomTerm: Bool = false
    @State private var customTermDaysText: String = "60"

    @AppStorage("defaultHabitType") private var defaultHabitType: String = "build"
    @State private var showDeleteConfirmation: Bool = false
    @State private var showAdGate: Bool = false
    @State private var showPaywall: Bool = false

    private let weekdayLabels = ["S", "M", "T", "W", "T", "F", "S"]
    private let commonUnits = ["times", "glasses", "min", "hr", "pages", "kcal", "km", "steps", "kg", "cups"]
    private let soundOptions = ["Default", "Bell", "Chime", "Alert", "Silent"]

    private var isEditing: Bool { existingHabit != nil }

    private var availableGroups: [String] {
        let base = ["General", "Morning", "Health & Fitness", "Mind & Faith", "Work & Study", "Evening"]
        let habitGroups = allHabits.map(\.groupName)
        var seen = Set<String>()
        return (base + customGroups + habitGroups).filter { g in
            let trimmed = g.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty, !seen.contains(trimmed) else { return false }
            seen.insert(trimmed)
            return true
        }
    }

    init(habit: Habit? = nil) {
        self.existingHabit = habit
    }

    var body: some View {
        NavigationStack {
            Group {
                if !showCustomForm && !isEditing {
                    presetCatalogView
                } else {
                    customFormView
                }
            }
            .navigationTitle(
                !showCustomForm && !isEditing
                    ? "Add New Habit"
                    : (isEditing ? "Edit Habit" : "Custom Habit")
            )
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if showCustomForm && !isEditing {
                        Button("Presets") {
                            showCustomForm = false
                        }
                        .foregroundStyle(Color.cobaltBlue)
                    } else {
                        Button("Cancel") { dismiss() }
                            .foregroundStyle(Color.mutedText)
                    }
                }

                if showCustomForm && !isEditing {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button("Close") { dismiss() }
                            .foregroundStyle(Color.mutedText)
                    }
                }
            }
            .onAppear {
                if let habit = existingHabit {
                    showCustomForm = true
                    title = habit.title
                    habitDescription = habit.habitDescription
                    customIcon = habit.customIcon
                    groupName = habit.groupName.isEmpty ? "General" : habit.groupName
                    selectedTags = Set(habit.tags)
                    habitType = habit.type
                    goalPeriodType = habit.goalPeriodType
                    goalPeriodDaysText = "\(habit.goalPeriodDays)"
                    targetValue = max(1, habit.targetValue)
                    unit = habit.unit.isEmpty ? "times" : habit.unit
                    taskDaysMode = habit.taskDaysMode
                    selectedDays = Set(habit.scheduleDays)
                    taskFrequencyCount = max(1, habit.taskFrequencyCount)
                    selectedMonthDays = habit.monthDays.isEmpty ? [1, 15] : Set(habit.monthDays)
                    timeRange = habit.timeRange
                    let existingTimes = habit.reminderTimes
                    hasReminder = !existingTimes.isEmpty
                    if !existingTimes.isEmpty {
                        let mapped = existingTimes.map { EditableReminderSlot(time: $0) }
                        reminderSlots = mapped
                        if let first = mapped.first {
                            selectedSlotID = first.id
                            wheelDate = first.time.date
                        }
                    } else if let first = reminderSlots.first {
                        selectedSlotID = first.id
                        wheelDate = first.time.date
                    }
                    reminderSoundName = habit.reminderSoundName
                    memoAfterCompletion = habit.memoAfterCompletion
                    chartType = habit.chartType
                    termDays = habit.termDays
                    useCustomTerm = habit.termDays > 0 && ![21, 30, 90].contains(habit.termDays)
                    if habit.termDays > 0 {
                        customTermDaysText = "\(habit.termDays)"
                    }
                } else if selectedSlotID == nil, let first = reminderSlots.first {
                    selectedSlotID = first.id
                    wheelDate = first.time.date
                }
            }
            .sheet(isPresented: $showIconPicker) {
                HabitIconPickerSheet(currentCustomIcon: customIcon) { chosen in
                    customIcon = chosen
                    showIconPicker = false
                }
            }
            .alert("New Group", isPresented: $showNewGroupAlert) {
                TextField("Group Name", text: $newGroupText)
                Button("Add") {
                    let trimmed = newGroupText.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !trimmed.isEmpty {
                        customGroups.append(trimmed)
                        groupName = trimmed
                    }
                }
                Button("Cancel", role: .cancel) {}
            }
            .alert("Delete Habit?", isPresented: $showDeleteConfirmation) {
                Button("Delete", role: .destructive) { deleteHabit() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will permanently delete this habit and all its history. This cannot be undone.")
            }
            .sheet(isPresented: $showAdGate) {
                HabitAdGateSheet(
                    onUnlockSingleHabit: {
                        showAdGate = false
                        commitSave()
                    },
                    onUnlockThreeHabits: {
                        showAdGate = false
                        commitSave()
                    },
                    onOpenSubscription: {
                        showAdGate = false
                        showPaywall = true
                    },
                    onCancel: {
                        showAdGate = false
                    }
                )
            }
            .sheet(isPresented: $showPaywall) {
                SubscriptionPaywallSheet()
            }
        }
    }

    // MARK: - Preset Catalog View

    private var presetCatalogView: some View {
        VStack(spacing: 0) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(HabitPresetCategory.allCases) { category in
                        let isSel = selectedPresetCategory == category
                        Button {
                            selectedPresetCategory = category
                        } label: {
                            Text(category.rawValue)
                                .font(.hostGrotesk(isSel ? .semibold : .medium, size: 13))
                                .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 8)
                                .background(isSel ? Color.cobaltBlue : Color.cardSurface)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(isSel ? Color.cobaltBlue : Color.hairline, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }

            ScrollView {
                VStack(spacing: 8) {
                    ForEach(HabitPreset.forCategory(selectedPresetCategory)) { preset in
                        Button {
                            applyPreset(preset)
                        } label: {
                            HStack(spacing: 12) {
                                ZStack {
                                    RoundedRectangle(cornerRadius: 10)
                                        .fill(Color.pageGround)
                                        .frame(width: 40, height: 40)

                                    Image(systemName: HabitPreset.symbol(for: preset.customIcon) ?? "star.fill")
                                        .font(.system(size: 18, weight: .medium))
                                        .foregroundStyle(Color.cobaltBlue)
                                }

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(preset.title)
                                        .font(.hostGrotesk(.semibold, size: 15))
                                        .foregroundStyle(Color.primaryText)

                                    Text("\(preset.targetValue) \(preset.unit) · \(preset.type.displayName)")
                                        .font(.hostGrotesk(.regular, size: 12))
                                        .foregroundStyle(Color.secondaryText)
                                }

                                Spacer()

                                Image(systemName: "chevron.right")
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(Color.mutedText)
                            }
                            .padding(12)
                            .background(Color.cardSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 16)
            }

            Button {
                resetToBlankCustom()
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "plus.circle.fill")
                    Text("Custom Habit")
                        .font(.hostGrotesk(.semibold, size: 16))
                }
                .foregroundStyle(Color.cobaltLabel)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
                .background(Color.cobaltBlue)
                .clipShape(Capsule())
            }
            .buttonStyle(AppPillButtonStyle())
            .padding(16)
        }
        .background(Color.pageGround.ignoresSafeArea())
    }

    // MARK: - Full Custom Habit Form

    private var customFormView: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 14) {
                    // 1. Left Customizable Icon/Emoji + Name & Description
                    formCard {
                        HStack(alignment: .top, spacing: 12) {
                            Button {
                                showIconPicker = true
                            } label: {
                                ZStack(alignment: .bottomTrailing) {
                                    RoundedRectangle(cornerRadius: 14)
                                        .fill(Color.cobaltBlue.opacity(0.12))
                                        .frame(width: 54, height: 54)
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 14)
                                                .stroke(Color.cobaltBlue.opacity(0.35), lineWidth: 1)
                                        )

                                    if customIcon.hasPrefix("emoji:") {
                                        Text(String(customIcon.dropFirst("emoji:".count)))
                                            .font(.system(size: 26))
                                            .frame(width: 54, height: 54)
                                    } else {
                                        let preview = Habit(title: title.isEmpty ? "Habit" : title, customIcon: customIcon, type: habitType)
                                        Image(systemName: preview.iconName)
                                            .font(.system(size: 22, weight: .semibold))
                                            .foregroundStyle(Color.cobaltBlue)
                                            .frame(width: 54, height: 54)
                                    }

                                    Image(systemName: "pencil.circle.fill")
                                        .font(.system(size: 16))
                                        .foregroundStyle(Color.cobaltBlue)
                                        .background(Circle().fill(Color.pageGround))
                                }
                            }
                            .buttonStyle(.plain)

                            VStack(spacing: 8) {
                                TextField("Habit Name", text: $title)
                                    .font(.hostGrotesk(.medium, size: 16))
                                    .padding(11)
                                    .background(Color.pageGround)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))

                                TextField("Description (optional)", text: $habitDescription)
                                    .font(.hostGrotesk(.regular, size: 14))
                                    .padding(11)
                                    .background(Color.pageGround)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                            }
                        }
                    }

                    // 2. Group System & Habit Tags (Pro)
                    formCard(title: "Group") {
                        FlowLayout(spacing: 6) {
                            ForEach(availableGroups, id: \.self) { grp in
                                selectPill(label: grp, selected: groupName == grp) {
                                    groupName = grp
                                }
                            }
                            Button {
                                newGroupText = ""
                                showNewGroupAlert = true
                            } label: {
                                HStack(spacing: 4) {
                                    Image(systemName: "folder.badge.plus")
                                        .font(.system(size: 11))
                                    Text("+ Group")
                                        .font(.hostGrotesk(.semibold, size: 12))
                                }
                                .foregroundStyle(Color.cobaltBlue)
                                .padding(.horizontal, 11)
                                .padding(.vertical, 6)
                                .background(Color.pageGround)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(Color.cobaltBlue.opacity(0.4), lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    formCard(title: subscriptionManager.isSubscribed ? "Habit Tags" : "Habit Tags · PRO") {
                        let baseTags = ["Essential", "Focus", "Energy", "Wellness", "Career"]
                        let allTags = Array(Set(baseTags + Array(selectedTags))).sorted()
                        FlowLayout(spacing: 6) {
                            ForEach(allTags, id: \.self) { tag in
                                let isSel = selectedTags.contains(tag)
                                selectPill(label: "#\(tag)", selected: isSel) {
                                    if !subscriptionManager.isSubscribed {
                                        showPaywall = true
                                    } else if isSel {
                                        selectedTags.remove(tag)
                                    } else {
                                        selectedTags.insert(tag)
                                    }
                                }
                            }
                        }
                        if subscriptionManager.isSubscribed {
                            HStack(spacing: 6) {
                                TextField("Add custom tag", text: $customTagInput)
                                    .font(.hostGrotesk(.regular, size: 13))
                                    .padding(9)
                                    .background(Color.pageGround)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                                Button("Add") {
                                    let t = customTagInput.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: "#", with: "")
                                    if !t.isEmpty {
                                        selectedTags.insert(t)
                                        customTagInput = ""
                                    }
                                }
                                .buttonStyle(.borderedProminent)
                                .tint(Color.cobaltBlue)
                                .disabled(customTagInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                            }
                        } else {
                            Button("Upgrade to Pro to tag and organize habits") {
                                showPaywall = true
                            }
                            .font(.hostGrotesk(.regular, size: 11))
                            .foregroundStyle(Color.cobaltBlue)
                        }
                    }

                    // 3. Habit Type
                    formCard(title: "Habit Type") {
                        HStack(spacing: 4) {
                            ForEach(HabitType.allCases, id: \.self) { type in
                                let isSelected = habitType == type
                                Button {
                                    habitType = type
                                } label: {
                                    HStack(spacing: 6) {
                                        Image(systemName: type == .build ? "plus.circle.fill" : "nosign")
                                            .font(.system(size: 13))
                                        Text(type.displayName)
                                            .font(.hostGrotesk(.medium, size: 14))
                                    }
                                    .foregroundStyle(isSelected ? Color.cobaltLabel : Color.primaryText)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 9)
                                    .background(isSelected ? Color.cobaltBlue : Color.clear)
                                    .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(4)
                        .background(Color.pageGround)
                        .clipShape(Capsule())
                    }

                    // 4. Goal Period
                    formCard(title: "Goal Period") {
                        FlowLayout(spacing: 6) {
                            ForEach([("day", "Day Long"), ("week", "Week Long"), ("month", "Month Long"), ("custom", "Custom")], id: \.0) { item in
                                selectPill(label: item.1, selected: goalPeriodType == item.0) {
                                    goalPeriodType = item.0
                                    if item.0 == "day" { goalPeriodDaysText = "1" }
                                    else if item.0 == "week" { goalPeriodDaysText = "7" }
                                    else if item.0 == "month" { goalPeriodDaysText = "30" }
                                    else if goalPeriodDaysText.isEmpty { goalPeriodDaysText = "14" }
                                }
                            }
                        }
                        if goalPeriodType == "custom" {
                            TextField("Custom Days", text: $goalPeriodDaysText)
                                .keyboardType(.numberPad)
                                .padding(10)
                                .background(Color.pageGround)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                        }
                    }

                    // 5. Allowable Value & Units
                    formCard(title: "Allowable Value & Units") {
                        HStack {
                            Text("Target Value")
                                .font(.hostGrotesk(.regular, size: 14))
                                .foregroundStyle(Color.secondaryText)
                            Spacer()
                            Stepper("\(targetValue)", value: $targetValue, in: 1...9999)
                                .labelsHidden()
                            Text("\(targetValue)")
                                .font(.hostGrotesk(.bold, size: 16))
                                .monospacedDigit()
                                .frame(minWidth: 36)
                        }

                        FlowLayout(spacing: 6) {
                            ForEach(commonUnits, id: \.self) { u in
                                selectPill(label: u, selected: unit.lowercased() == u) {
                                    unit = u
                                }
                            }
                        }

                        TextField("Unit", text: $unit)
                            .font(.hostGrotesk(.regular, size: 14))
                            .padding(10)
                            .background(Color.pageGround)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                    }

                    // 6. Task Days
                    formCard(title: "Task Days") {
                        FlowLayout(spacing: 6) {
                            ForEach([
                                ("everyday", "Everyday"),
                                ("weekdays", "Days of Week"),
                                ("times_per_week", "Times / Week"),
                                ("month_days", "Month Days")
                            ], id: \.0) { item in
                                selectPill(label: item.1, selected: taskDaysMode == item.0) {
                                    taskDaysMode = item.0
                                }
                            }
                        }

                        if taskDaysMode == "weekdays" {
                            HStack(spacing: 8) {
                                ForEach(0..<7, id: \.self) { day in
                                    let isSel = selectedDays.contains(day)
                                    Button {
                                        if isSel { selectedDays.remove(day) } else { selectedDays.insert(day) }
                                    } label: {
                                        Text(weekdayLabels[day])
                                            .font(.hostGrotesk(.medium, size: 13))
                                            .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                            .frame(width: 34, height: 34)
                                            .background(isSel ? Color.cobaltBlue : Color.pageGround)
                                            .clipShape(Circle())
                                            .overlay(Circle().stroke(isSel ? Color.cobaltBlue : Color.hairline, lineWidth: 1))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .frame(maxWidth: .infinity)
                        } else if taskDaysMode == "times_per_week" {
                            HStack {
                                Text("Days per week")
                                    .font(.hostGrotesk(.regular, size: 14))
                                    .foregroundStyle(Color.secondaryText)
                                Spacer()
                                Stepper("\(taskFrequencyCount)× / wk", value: $taskFrequencyCount, in: 1...7)
                            }
                        } else if taskDaysMode == "month_days" {
                            FlowLayout(spacing: 5) {
                                ForEach(1...31, id: \.self) { dayNum in
                                    let isSel = selectedMonthDays.contains(dayNum)
                                    Button {
                                        if isSel && selectedMonthDays.count > 1 {
                                            selectedMonthDays.remove(dayNum)
                                        } else {
                                            selectedMonthDays.insert(dayNum)
                                        }
                                    } label: {
                                        Text("\(dayNum)")
                                            .font(.hostGrotesk(.medium, size: 11))
                                            .monospacedDigit()
                                            .foregroundStyle(isSel ? Color.cobaltLabel : Color.primaryText)
                                            .frame(width: 30, height: 30)
                                            .background(isSel ? Color.cobaltBlue : Color.pageGround)
                                            .clipShape(Circle())
                                            .overlay(Circle().stroke(isSel ? Color.cobaltBlue : Color.hairline, lineWidth: 1))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }

                    // 7. Time Range
                    formCard(title: "Time Range") {
                        FlowLayout(spacing: 6) {
                            ForEach([("anytime", "Anytime"), ("morning", "Morning"), ("afternoon", "Afternoon"), ("evening", "Evening")], id: \.0) { item in
                                selectPill(label: item.1, selected: timeRange == item.0) {
                                    timeRange = item.0
                                }
                            }
                        }
                    }

                    // 8. Reminders (Times + Ringtone)
                    formCard {
                        Toggle(isOn: $hasReminder) {
                            Label("Reminders", systemImage: "bell.fill")
                                .font(.hostGrotesk(.semibold, size: 15))
                                .foregroundStyle(Color.primaryText)
                        }
                        .tint(.cobaltBlue)
                        .onChange(of: hasReminder) { _, enabled in
                            if enabled && reminderSlots.isEmpty {
                                let initial = EditableReminderSlot(time: HabitReminderTime(hour: 9, minute: 0))
                                reminderSlots = [initial]
                                selectedSlotID = initial.id
                                wheelDate = initial.time.date
                            }
                        }

                        if hasReminder {
                            HStack {
                                Text("Times (\(reminderSlots.count))")
                                    .font(.hostGrotesk(.medium, size: 12))
                                    .foregroundStyle(Color.mutedText)
                                Spacer()
                                Button { addNextReminderSlot() } label: {
                                    HStack(spacing: 4) {
                                        Image(systemName: "plus.circle.fill")
                                        Text("Add Time")
                                    }
                                    .font(.hostGrotesk(.semibold, size: 12))
                                    .foregroundStyle(Color.cobaltLabel)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(Color.cobaltBlue)
                                    .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)

                                Button { applyFiveDailyPreset() } label: {
                                    Text("5× Day")
                                        .font(.hostGrotesk(.medium, size: 12))
                                        .foregroundStyle(Color.cobaltBlue)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(Color.pageGround)
                                        .clipShape(Capsule())
                                        .overlay(Capsule().stroke(Color.hairline, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            }

                            LazyVGrid(columns: [GridItem(.adaptive(minimum: 102), spacing: 8)], spacing: 8) {
                                ForEach(reminderSlots) { slot in
                                    let isSelected = slot.id == (selectedSlotID ?? reminderSlots.first?.id)
                                    HStack(spacing: 4) {
                                        Image(systemName: "clock.fill")
                                            .font(.system(size: 10))
                                        Text(slot.time.formattedDisplay)
                                            .font(.hostGrotesk(.semibold, size: 12))
                                            .monospacedDigit()
                                            .lineLimit(1)
                                        if reminderSlots.count > 1 {
                                            Button { removeSlot(slot) } label: {
                                                Image(systemName: "xmark.circle.fill")
                                                    .font(.system(size: 12))
                                                    .foregroundStyle(isSelected ? Color.cobaltLabel.opacity(0.85) : Color.mutedText)
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                    .foregroundStyle(isSelected ? Color.cobaltLabel : Color.primaryText)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .frame(maxWidth: .infinity)
                                    .background(isSelected ? Color.cobaltBlue : Color.pageGround)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(isSelected ? Color.cobaltBlue : Color.hairline, lineWidth: 1))
                                    .onTapGesture {
                                        selectedSlotID = slot.id
                                        wheelDate = slot.time.date
                                    }
                                }
                            }

                            DatePicker("Reminder Time", selection: $wheelDate, displayedComponents: .hourAndMinute)
                                .datePickerStyle(.wheel)
                                .labelsHidden()
                                .frame(maxWidth: .infinity)
                                .frame(height: 150)
                                .clipped()
                                .background(Color.pageGround)
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                                .onChange(of: wheelDate) { _, newDate in
                                    updateSelectedSlot(from: newDate)
                                }

                            VStack(alignment: .leading, spacing: 6) {
                                Text("Ringtone / Sound")
                                    .font(.hostGrotesk(.medium, size: 12))
                                    .foregroundStyle(Color.secondaryText)
                                FlowLayout(spacing: 6) {
                                    ForEach(soundOptions, id: \.self) { sound in
                                        selectPill(label: sound, selected: reminderSoundName == sound) {
                                            reminderSoundName = sound
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 9. Memo After Completion & Chart Type
                    formCard(title: "Post-Completion & Analytics") {
                        Toggle(isOn: $memoAfterCompletion) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Memo After Completion")
                                    .font(.hostGrotesk(.medium, size: 14))
                                Text("Ask for a short note when checked in.")
                                    .font(.hostGrotesk(.regular, size: 11))
                                    .foregroundStyle(Color.mutedText)
                            }
                        }
                        .tint(.cobaltBlue)

                        VStack(alignment: .leading, spacing: 6) {
                            Label("Chart Type", systemImage: "chart.bar.fill")
                                .font(.hostGrotesk(.medium, size: 13))
                                .foregroundStyle(Color.primaryText)
                            FlowLayout(spacing: 6) {
                                ForEach([("bar", "Bar"), ("line", "Line"), ("calendar", "Calendar"), ("ring", "Ring")], id: \.0) { item in
                                    selectPill(label: item.1, selected: chartType == item.0) {
                                        chartType = item.0
                                    }
                                }
                            }
                        }
                    }

                    // 10. Habit Term
                    formCard(title: "Habit Term") {
                        FlowLayout(spacing: 6) {
                            ForEach([(0, "Ongoing"), (21, "21 Days"), (30, "30 Days"), (90, "90 Days")], id: \.0) { item in
                                selectPill(label: item.1, selected: !useCustomTerm && termDays == item.0) {
                                    useCustomTerm = false
                                    termDays = item.0
                                }
                            }
                            selectPill(label: "Custom", selected: useCustomTerm) {
                                useCustomTerm = true
                            }
                        }
                        if useCustomTerm {
                            TextField("Term Duration (Days)", text: $customTermDaysText)
                                .keyboardType(.numberPad)
                                .padding(10)
                                .background(Color.pageGround)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                        }
                    }

                    if isEditing {
                        HStack(spacing: 12) {
                            Button { archiveHabit() } label: {
                                Text("Archive")
                                    .font(.hostGrotesk(.medium, size: 14))
                                    .foregroundStyle(Color.secondaryText)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(Color.cardSurface)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                            }
                            .buttonStyle(AppPillButtonStyle())

                            Button { showDeleteConfirmation = true } label: {
                                Text("Delete")
                                    .font(.hostGrotesk(.medium, size: 14))
                                    .foregroundStyle(Color.red)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(Color.red.opacity(0.08))
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                            }
                            .buttonStyle(AppPillButtonStyle())
                        }
                    }
                }
                .padding(16)
            }

            // Bottom Save Button
            Button {
                save()
            } label: {
                Text(isEditing ? "Update Habit" : "Save Habit")
                    .font(.hostGrotesk(.semibold, size: 16))
                    .foregroundStyle(Color.cobaltLabel)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(title.trimmingCharacters(in: .whitespaces).isEmpty ? Color.mutedText.opacity(0.4) : Color.cobaltBlue)
                    .clipShape(Capsule())
            }
            .buttonStyle(AppPillButtonStyle())
            .disabled(title.trimmingCharacters(in: .whitespaces).isEmpty)
            .padding(16)
        }
        .background(Color.pageGround.ignoresSafeArea())
    }

    // MARK: - Form Helpers

    @ViewBuilder
    private func formCard<Content: View>(title: String? = nil, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title {
                Text(title)
                    .font(.hostGrotesk(.semibold, size: 12))
                    .foregroundStyle(Color.secondaryText)
            }
            content()
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
    }

    private func selectPill(label: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.hostGrotesk(selected ? .semibold : .medium, size: 12))
                .foregroundStyle(selected ? Color.cobaltLabel : Color.primaryText)
                .padding(.horizontal, 11)
                .padding(.vertical, 6)
                .background(selected ? Color.cobaltBlue : Color.pageGround)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(selected ? Color.cobaltBlue : Color.hairline, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func applyPreset(_ preset: HabitPreset) {
        title = preset.title
        habitDescription = preset.description
        customIcon = preset.customIcon
        groupName = preset.groupName
        habitType = preset.type
        goalPeriodType = preset.goalPeriodType
        goalPeriodDaysText = "\(preset.goalPeriodDays)"
        targetValue = preset.targetValue
        unit = preset.unit
        timeRange = preset.timeRange
        taskDaysMode = "everyday"
        showCustomForm = true
    }

    private func resetToBlankCustom() {
        title = ""
        habitDescription = ""
        customIcon = ""
        groupName = "General"
        selectedTags = []
        habitType = HabitType(rawValue: defaultHabitType) ?? .build
        goalPeriodType = "day"
        goalPeriodDaysText = "1"
        targetValue = 1
        unit = "times"
        taskDaysMode = "everyday"
        selectedDays = []
        timeRange = "anytime"
        hasReminder = false
        memoAfterCompletion = false
        chartType = "bar"
        termDays = 0
        useCustomTerm = false
        showCustomForm = true
    }

    // MARK: - Actions

    private func save() {
        let trimmedTitle = title.trimmingCharacters(in: .whitespaces)
        guard !trimmedTitle.isEmpty else { return }

        if isEditing || subscriptionManager.isSubscribed || adManager.consumeHabitCreditIfAvailable() {
            commitSave()
        } else {
            showAdGate = true
        }
    }

    private func addNextReminderSlot() {
        var nextHour = ((reminderSlots.last?.time.hour ?? 8) + 3) % 24
        let nextMinute = reminderSlots.last?.time.minute ?? 0
        var candidate = HabitReminderTime(hour: nextHour, minute: nextMinute)
        var attempts = 0
        while reminderSlots.contains(where: { $0.time == candidate }) && attempts < 24 {
            nextHour = (nextHour + 1) % 24
            candidate = HabitReminderTime(hour: nextHour, minute: nextMinute)
            attempts += 1
        }
        let slot = EditableReminderSlot(time: candidate)
        reminderSlots.append(slot)
        selectedSlotID = slot.id
        wheelDate = candidate.date
    }

    private func applyFiveDailyPreset() {
        let preset = [8, 11, 14, 17, 20].map { EditableReminderSlot(time: HabitReminderTime(hour: $0, minute: 0)) }
        reminderSlots = preset
        if let first = preset.first {
            selectedSlotID = first.id
            wheelDate = first.time.date
        }
    }

    private func removeSlot(_ slot: EditableReminderSlot) {
        reminderSlots.removeAll { $0.id == slot.id }
        if selectedSlotID == slot.id, let first = reminderSlots.first {
            selectedSlotID = first.id
            wheelDate = first.time.date
        }
    }

    private func updateSelectedSlot(from newDate: Date) {
        let updated = HabitReminderTime.from(date: newDate)
        let activeID = selectedSlotID ?? reminderSlots.first?.id
        if let activeID, let idx = reminderSlots.firstIndex(where: { $0.id == activeID }) {
            if reminderSlots[idx].time == updated { return }
            reminderSlots[idx].time = updated
            selectedSlotID = activeID
        } else {
            let newSlot = EditableReminderSlot(time: updated)
            reminderSlots.append(newSlot)
            selectedSlotID = newSlot.id
        }
    }

    /// New habits go to the end of the list, after archived ones too.
    private var nextSortOrder: Int {
        let habits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        return (habits.map(\.sortOrder).max() ?? -1) + 1
    }

    private func commitSave() {
        let trimmedTitle = title.trimmingCharacters(in: .whitespaces)
        guard !trimmedTitle.isEmpty else { return }

        let scheduleDays = taskDaysMode == "weekdays" ? Array(selectedDays).sorted() : [Int]()
        let monthDaysList = taskDaysMode == "month_days" ? Array(selectedMonthDays).sorted() : [Int]()
        let finalTimes = hasReminder ? Set(reminderSlots.map(\.time)).sorted() : []
        let resolvedGoalDays: Int = {
            switch goalPeriodType {
            case "day": return 1
            case "week": return 7
            case "month": return 30
            default: return max(1, Int(goalPeriodDaysText) ?? 1)
            }
        }()
        let resolvedTermDays = useCustomTerm ? max(1, Int(customTermDaysText) ?? 30) : termDays
        let today = Calendar.current.startOfDay(for: .now)
        // Keep an existing habit's (possibly open) start date so its history still counts
        let start: Date? = existingHabit == nil ? today : existingHabit?.startDate
        let end = endDate(termDays: resolvedTermDays, start: start ?? today, today: today)

        let savedHabit: Habit
        if let habit = existingHabit {
            habit.title = trimmedTitle
            habit.habitDescription = habitDescription.trimmingCharacters(in: .whitespacesAndNewlines)
            habit.customIcon = customIcon
            habit.groupName = groupName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "General" : groupName
            habit.tags = Array(selectedTags).sorted()
            habit.type = habitType
            habit.goalPeriodType = goalPeriodType
            habit.goalPeriodDays = resolvedGoalDays
            habit.targetValue = max(1, targetValue)
            habit.unit = unit.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "times" : unit
            habit.taskDaysMode = taskDaysMode
            habit.scheduleDays = scheduleDays
            habit.taskFrequencyCount = max(1, taskFrequencyCount)
            habit.monthDays = monthDaysList
            habit.timeRange = timeRange
            habit.reminderTimes = finalTimes
            habit.reminderSoundName = reminderSoundName
            habit.memoAfterCompletion = memoAfterCompletion
            habit.chartType = chartType
            habit.termDays = resolvedTermDays
            habit.startDate = start
            habit.endDate = end
            savedHabit = habit
        } else {
            let habit = Habit(
                title: trimmedTitle,
                habitDescription: habitDescription.trimmingCharacters(in: .whitespacesAndNewlines),
                customIcon: customIcon,
                groupName: groupName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "General" : groupName,
                tags: Array(selectedTags).sorted(),
                type: habitType,
                goalPeriodType: goalPeriodType,
                goalPeriodDays: resolvedGoalDays,
                targetValue: max(1, targetValue),
                unit: unit.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "times" : unit,
                taskDaysMode: taskDaysMode,
                scheduleDays: scheduleDays,
                taskFrequencyCount: max(1, taskFrequencyCount),
                monthDays: monthDaysList,
                timeRange: timeRange,
                reminderTime: finalTimes.first?.date,
                reminderTimes: finalTimes,
                reminderSoundName: reminderSoundName,
                memoAfterCompletion: memoAfterCompletion,
                chartType: chartType,
                termDays: resolvedTermDays,
                startDate: start,
                endDate: end,
                sortOrder: nextSortOrder
            )
            modelContext.insert(habit)
            savedHabit = habit
        }

        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)

        if syncService.isConfigured {
            let dto = CloudHabitDTO(savedHabit)
            Task { await syncService.syncHabit(dto) }
        }

        if hasReminder && !finalTimes.isEmpty {
            ReminderManager.scheduleNotifications(for: savedHabit)
        } else {
            ReminderManager.removeNotifications(for: savedHabit.id)
        }

        dismiss()
    }

    private func endDate(termDays: Int, start: Date, today: Date) -> Date? {
        guard termDays > 0 else { return nil }
        if let habit = existingHabit, habit.termDays == termDays, let current = habit.endDate {
            return current
        }
        let calendar = Calendar.current
        let end = calendar.date(byAdding: .day, value: termDays - 1, to: start) ?? start
        // A new term that would already be over runs from today instead
        return end < today ? calendar.date(byAdding: .day, value: termDays - 1, to: today) : end
    }

    private func archiveHabit() {
        guard let habit = existingHabit else { return }
        habit.isArchived = true
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        ReminderManager.removeNotifications(for: habit.id)
        if syncService.isConfigured {
            let dto = CloudHabitDTO(habit)
            Task { await syncService.syncHabit(dto) }
        }
        dismiss()
    }

    private func deleteHabit() {
        guard let habit = existingHabit else { return }
        let habitID = habit.id
        ReminderManager.removeNotifications(for: habitID)
        modelContext.delete(habit)
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        if syncService.isConfigured {
            Task { await syncService.deleteHabit(id: habitID) }
        }
        dismiss()
    }
}

private struct HabitIconPickerSheet: View {
    let currentCustomIcon: String
    let onSelect: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var selectedTab = 0
    @State private var customEmoji = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                Picker("Mode", selection: $selectedTab) {
                    Text("Icons").tag(0)
                    Text("Emoji").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)

                ScrollView {
                    if selectedTab == 0 {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 72), spacing: 10)], spacing: 10) {
                            ForEach(HabitPreset.selectableIcons, id: \.key) { item in
                                let isSel = currentCustomIcon == "icon:\(item.key)"
                                Button {
                                    onSelect("icon:\(item.key)")
                                } label: {
                                    VStack(spacing: 6) {
                                        Image(systemName: item.symbol)
                                            .font(.system(size: 20))
                                            .foregroundStyle(Color.cobaltBlue)
                                        Text(item.label)
                                            .font(.hostGrotesk(.regular, size: 11))
                                            .foregroundStyle(Color.secondaryText)
                                            .lineLimit(1)
                                    }
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                                    .background(isSel ? Color.cobaltBlue.opacity(0.14) : Color.cardSurface)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(16)
                    } else {
                        VStack(spacing: 12) {
                            HStack {
                                TextField("Type or paste any emoji", text: $customEmoji)
                                    .padding(10)
                                    .background(Color.cardSurface)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))

                                Button("Use") {
                                    let trimmed = customEmoji.trimmingCharacters(in: .whitespacesAndNewlines)
                                    if !trimmed.isEmpty { onSelect("emoji:\(trimmed)") }
                                }
                                .buttonStyle(.borderedProminent)
                                .tint(Color.cobaltBlue)
                            }

                            LazyVGrid(columns: [GridItem(.adaptive(minimum: 48), spacing: 10)], spacing: 10) {
                                ForEach(HabitPreset.selectableEmojis, id: \.self) { emoji in
                                    Button {
                                        onSelect("emoji:\(emoji)")
                                    } label: {
                                        Text(emoji)
                                            .font(.system(size: 24))
                                            .frame(width: 48, height: 48)
                                            .background(Color.cardSurface)
                                            .clipShape(RoundedRectangle(cornerRadius: 10))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                        .padding(16)
                    }
                }
            }
            .navigationTitle("Icon or Emoji")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Auto") { onSelect("") }
                        .foregroundStyle(Color.cobaltBlue)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Cancel") { dismiss() }
                        .foregroundStyle(Color.mutedText)
                }
            }
        }
    }
}

#Preview {
    AddHabitSheet()
        .environment(SupabaseSyncService())
        .environment(AdManager())
        .environment(SubscriptionManager())
}
