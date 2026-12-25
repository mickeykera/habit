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
    /// Icon or emoji without its colour; empty means it follows the name.
    @State private var customIcon: String = ""
    @State private var pickedColor: HabitColor?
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
    @State private var slotBeingSet: EditableReminderSlot?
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

    @State private var openRow: String?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private let shortDayNames = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"]
    /// Weeks start on Monday across the app; days are stored as 0 = Sunday.
    private let weekOrder = [1, 2, 3, 4, 5, 6, 0]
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

    private var iconCode: String { HabitIconCode.combine(icon: customIcon, color: pickedColor) }
    private var color: HabitColor { HabitColor.of(customIcon: iconCode, title: title) }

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
                isEditing ? "Edit habit" : "New habit"
            )
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if showCustomForm && !isEditing {
                        Button("Ideas") {
                            showCustomForm = false
                        }
                        .tint(.cobaltBlue)
                    } else {
                        Button("Cancel") { dismiss() }
                            .tint(.secondaryText)
                    }
                }

                if showCustomForm && !isEditing {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button("Close") { dismiss() }
                            .tint(.secondaryText)
                    }
                }
            }
            .onAppear {
                if let habit = existingHabit {
                    showCustomForm = true
                    title = habit.title
                    habitDescription = habit.habitDescription
                    customIcon = HabitIconCode.icon(habit.customIcon)
                    pickedColor = HabitIconCode.color(habit.customIcon)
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
                        reminderSlots = existingTimes.map { EditableReminderSlot(time: $0) }
                    }
                    reminderSoundName = habit.reminderSoundName
                    memoAfterCompletion = habit.memoAfterCompletion
                    chartType = habit.chartType
                    termDays = habit.termDays
                    useCustomTerm = habit.termDays > 0 && ![21, 30, 90].contains(habit.termDays)
                    if habit.termDays > 0 {
                        customTermDaysText = "\(habit.termDays)"
                    }
                }
            }
            .sheet(isPresented: $showIconPicker) {
                HabitIconPickerSheet(current: customIcon, color: color) { chosen in
                    customIcon = chosen
                    showIconPicker = false
                }
            }
            .sheet(item: $slotBeingSet) { slot in
                TimePickerSheet(title: "Reminder", initial: slot.time) { setTime($0, for: slot) }
            }
            .alert("New group", isPresented: $showNewGroupAlert) {
                TextField("Group name", text: $newGroupText)
                Button("Add") {
                    let trimmed = newGroupText.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !trimmed.isEmpty {
                        customGroups.append(trimmed)
                        groupName = trimmed
                    }
                }
                Button("Cancel", role: .cancel) {}
            }
            .alert("Delete \(existingHabit?.title ?? "habit")?", isPresented: $showDeleteConfirmation) {
                Button("Delete habit", role: .destructive) { deleteHabit() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Its whole history is deleted too. To keep the history, archive the habit instead.")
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

    // MARK: - Ideas

    private var presetCatalogView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                AppButton("Create your own", icon: "plus") { resetToBlankCustom() }
                    .padding(.horizontal, AppLayout.screenPadding)
                    .padding(.top, 12)
                SectionTitle("Or start from an idea")
                    .padding(.horizontal, AppLayout.screenPadding)
                    .padding(.top, 24)
                    .padding(.bottom, 4)

                ChipStrip {
                    ForEach(HabitPresetCategory.allCases) { category in
                        FormChip(label: category.rawValue, selected: selectedPresetCategory == category, background: .cardSurface) {
                            selectedPresetCategory = category
                        }
                    }
                }

                FormPanel {
                    let presets = HabitPreset.forCategory(selectedPresetCategory)
                    ForEach(presets) { preset in
                        if preset.id != presets.first?.id { FormDivider(startInset: 74) }
                        presetRow(preset)
                    }
                }
                .padding(.horizontal, AppLayout.screenPadding)
                .padding(.vertical, 8)
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
    }

    private func presetRow(_ preset: HabitPreset) -> some View {
        Button {
            applyPreset(preset)
        } label: {
            HStack(spacing: 14) {
                HabitIconTile(
                    icon: HabitPreset.symbol(for: preset.customIcon) ?? "star.fill",
                    emoji: nil,
                    color: HabitColor.of(customIcon: preset.customIcon, title: preset.title)
                )
                VStack(alignment: .leading, spacing: 0) {
                    Text(preset.title).text(AppType.bodyStrong)
                    Text(presetSummary(preset)).text(AppType.label, .mutedText)
                }
                Spacer()
                Image(systemName: "plus").font(.system(size: 16, weight: .semibold)).foregroundStyle(Color.cobaltBlue)
            }
            .padding(.horizontal, 16)
            .frame(minHeight: 68)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }

    private func presetSummary(_ preset: HabitPreset) -> String {
        let amount = "\(preset.targetValue) \(preset.unit)"
        if preset.type == .quit { return "Quit, limit \(amount) a day" }
        return preset.targetValue == 1 && preset.unit == "times" ? "Once a day" : "\(amount) a day"
    }

    // MARK: - Form

    private var customFormView: some View {
        ScrollView {
            VStack(spacing: 16) {
                identityPanel
                typePicker
                AmountControl(
                    title: habitType == .quit ? "Limit" : "Goal",
                    periodLabel: goalPeriodLabel,
                    amount: $targetValue,
                    unit: $unit
                )
                schedulePanel
                optionsPanel
                if isEditing { archiveAndDeleteButtons }
            }
            .padding(.horizontal, AppLayout.screenPadding)
            .padding(.vertical, 12)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Color.pageGround.ignoresSafeArea())
        .safeAreaInset(edge: .bottom) { saveButton }
    }

    private var hasName: Bool { !title.trimmingCharacters(in: .whitespaces).isEmpty }

    private var saveButton: some View {
        AppButton(!hasName ? "Add a name to save" : isEditing ? "Save changes" : "Save habit", action: save)
            .disabled(!hasName)
            .padding(.horizontal, AppLayout.screenPadding)
            .padding(.vertical, 12)
            .background(Color.cardSurface.ignoresSafeArea())
    }

    private var identityPanel: some View {
        FormPanel {
            HStack(spacing: 16) {
                Button {
                    showIconPicker = true
                } label: {
                    iconTile
                }
                .buttonStyle(AppPillButtonStyle())
                .accessibilityLabel("Change icon")

                VStack(spacing: 0) {
                    TextField("Habit name", text: $title)
                        .font(AppType.heading)
                        .frame(minHeight: 48)
                    Rectangle().fill(Color.hairline).frame(height: 1)
                    TextField("Description (optional)", text: $habitDescription, axis: .vertical)
                        .font(AppType.body)
                        .lineLimit(1...3)
                        .frame(minHeight: 48)
                }
                .foregroundStyle(Color.primaryText)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            RowDivider(startInset: 0)
            ColorRow(selected: color) { pickedColor = $0 }
        }
    }

    private var iconTile: some View {
        let preview = Habit(title: title.isEmpty ? "Habit" : title, customIcon: iconCode, type: habitType)
        return HabitIconTile(icon: preview.iconName, emoji: preview.customEmoji, color: color, size: 64)
        .overlay(alignment: .bottomTrailing) {
            Image(systemName: "pencil")
                .font(.system(size: 11, weight: .bold))
                .foregroundStyle(Color.cobaltLabel)
                .frame(width: 22, height: 22)
                .background(color.color, in: .circle)
                .overlay { Circle().stroke(Color.cardSurface, lineWidth: 2) }
                .offset(x: 4, y: 4)
        }
    }

    private var typePicker: some View {
        SegmentedControl(
            options: HabitType.allCases,
            selected: habitType,
            label: { $0 == .build ? "Build a habit" : "Quit a habit" }
        ) { habitType = $0 }
    }

    private func toggleRow(_ row: String) {
        withAnimation(reduceMotion ? nil : .snappySpring) {
            openRow = openRow == row ? nil : row
        }
    }

    private func row<Content: View>(
        _ id: String,
        icon: String,
        tint: HabitColor,
        label: String,
        value: String,
        @ViewBuilder content: () -> Content
    ) -> some View {
        ExpandingRow(icon: icon, tint: tint.color, label: label, value: value, expanded: openRow == id, onToggle: { toggleRow(id) }, content: content)
    }

    // MARK: When

    private var schedulePanel: some View {
        FormPanel {
            row("repeat", icon: "repeat", tint: .blue, label: "Repeat", value: repeatSummary) { repeatOptions }
            FormDivider()
            row("time", icon: "sun.max.fill", tint: .amber, label: "Time of day", value: timeRange.capitalized) {
                ChipStrip {
                    ForEach(["anytime", "morning", "afternoon", "evening"], id: \.self) { key in
                        FormChip(label: key.capitalized, selected: timeRange == key) { timeRange = key }
                    }
                }
            }
            FormDivider()
            reminderSection
        }
    }

    private var repeatSummary: String {
        switch taskDaysMode {
        case "weekdays":
            if selectedDays.isEmpty || selectedDays.count == 7 { return "Every day" }
            if selectedDays == [1, 2, 3, 4, 5] { return "Weekdays" }
            if selectedDays == [0, 6] { return "Weekends" }
            return weekOrder.filter { selectedDays.contains($0) }.map { shortDayNames[$0] }.joined(separator: ", ")
        case "times_per_week":
            return taskFrequencyCount == 1 ? "Once a week" : "\(taskFrequencyCount) times a week"
        case "month_days":
            return "Monthly on " + selectedMonthDays.sorted().map(String.init).joined(separator: ", ")
        default:
            return "Every day"
        }
    }

    @ViewBuilder
    private var repeatOptions: some View {
        FlowLayout(spacing: 8) {
            ForEach([
                ("everyday", "Every day"),
                ("weekdays", "Certain days"),
                ("times_per_week", "Times a week"),
                ("month_days", "Days of the month")
            ], id: \.0) { item in
                FormChip(label: item.1, selected: taskDaysMode == item.0) {
                    taskDaysMode = item.0
                    if item.0 == "weekdays" && selectedDays.isEmpty { selectedDays = [1, 2, 3, 4, 5] }
                }
            }
        }
        .padding(.horizontal, 16)

        if taskDaysMode == "weekdays" {
            HStack(spacing: 2) {
                ForEach(weekOrder, id: \.self) { day in
                    DayToggle(
                        label: String(shortDayNames[day].prefix(1)),
                        description: shortDayNames[day],
                        selected: selectedDays.contains(day)
                    ) { toggle(day, in: &selectedDays) }
                }
            }
            .padding(.horizontal, 12)
        } else if taskDaysMode == "times_per_week" {
            HStack(spacing: 2) {
                ForEach(1...7, id: \.self) { count in
                    DayToggle(
                        label: "\(count)×",
                        description: "\(count) times a week",
                        selected: taskFrequencyCount == count
                    ) { taskFrequencyCount = count }
                }
            }
            .padding(.horizontal, 12)
        } else if taskDaysMode == "month_days" {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 2), count: 7), spacing: 2) {
                ForEach(1...31, id: \.self) { day in
                    DayToggle(label: "\(day)", description: "Day \(day)", selected: selectedMonthDays.contains(day)) {
                        toggle(day, in: &selectedMonthDays)
                    }
                }
            }
            .padding(.horizontal, 12)
        }
    }

    /// Flips a day, but always leaves at least one selected.
    private func toggle(_ day: Int, in days: inout Set<Int>) {
        if !days.contains(day) {
            days.insert(day)
        } else if days.count > 1 {
            days.remove(day)
        }
    }

    @ViewBuilder
    private var reminderSection: some View {
        SwitchRow(
            icon: "bell.fill",
            label: "Reminder",
            tint: HabitColor.coral.color,
            isOn: $hasReminder.animation(reduceMotion ? nil : .snappySpring)
        )
        .onChange(of: hasReminder) { _, enabled in
            if enabled && reminderSlots.isEmpty {
                reminderSlots = [EditableReminderSlot(time: HabitReminderTime(hour: 9, minute: 0))]
            }
        }

        if hasReminder {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(reminderSlots) { slot in
                    reminderRow(slot)
                }
                ChipStrip {
                    FormChip(label: "Add a time") { addNextReminderSlot() }
                    FormChip(label: "5 times a day") { applyFiveDailyPreset() }
                }

                Text("Sound")
                    .text(AppType.labelStrong, .secondaryText)
                    .padding(.horizontal, 16)
                    .padding(.top, 10)
                ChipStrip {
                    ForEach(soundOptions, id: \.self) { sound in
                        FormChip(label: sound, selected: reminderSoundName == sound) { reminderSoundName = sound }
                    }
                }
            }
            .padding(.bottom, 12)
            .transition(.opacity)
        }
    }

    /// One reminder time. Tapping it opens the time picker.
    private func reminderRow(_ slot: EditableReminderSlot) -> some View {
        HStack(spacing: 0) {
            Button { slotBeingSet = slot } label: {
                Text(slot.time.formattedDisplay)
                    .text(AppType.heading, .cobaltBlue)
                    .frame(maxWidth: .infinity, minHeight: 50, alignment: .leading)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityHint("Changes the time")
            if reminderSlots.count > 1 {
                AppIconButton(icon: "xmark", label: "Remove \(slot.time.formattedDisplay)", tint: .mutedText) {
                    reminderSlots.removeAll { $0.id == slot.id }
                }
            }
        }
        .padding(.leading, 66)
        .padding(.trailing, 6)
    }

    // MARK: Everything optional

    private var goalPeriodLabel: String {
        switch goalPeriodType {
        case "week": "a week"
        case "month": "a month"
        case "custom": "every \(goalPeriodDaysText.isEmpty ? "1" : goalPeriodDaysText) days"
        default: "a day"
        }
    }

    private var tagSummary: String {
        if !selectedTags.isEmpty { return selectedTags.sorted().joined(separator: ", ") }
        return subscriptionManager.isSubscribed ? "None" : "Pro"
    }

    private var endSummary: String {
        if useCustomTerm { return "After \(customTermDaysText.isEmpty ? "…" : customTermDaysText) days" }
        return termDays > 0 ? "After \(termDays) days" : "Never"
    }

    private var goalPeriodSummary: String {
        goalPeriodType == "custom"
            ? "\(goalPeriodDaysText.isEmpty ? "…" : goalPeriodDaysText) days"
            : goalPeriodType.capitalized
    }

    private var optionsPanel: some View {
        FormPanel {
            row("group", icon: "folder.fill", tint: .sky, label: "Group", value: groupName) {
                FlowLayout(spacing: 8) {
                    ForEach(availableGroups, id: \.self) { group in
                        FormChip(label: group, selected: groupName == group) { groupName = group }
                    }
                    FormChip(label: "New group…") {
                        newGroupText = ""
                        showNewGroupAlert = true
                    }
                }
                .padding(.horizontal, 16)
            }
            FormDivider()
            ExpandingRow(
                icon: "tag.fill",
                tint: HabitColor.violet.color,
                label: "Tags",
                value: tagSummary,
                expanded: openRow == "tags",
                onToggle: { if subscriptionManager.isSubscribed { toggleRow("tags") } else { showPaywall = true } }
            ) { tagOptions }
            FormDivider()
            row("ends", icon: "flag.fill", tint: .green, label: "Ends", value: endSummary) { endOptions }
            FormDivider()
            row("period", icon: "calendar", tint: .teal, label: "Goal period", value: goalPeriodSummary) { goalPeriodOptions }
            FormDivider()
            SwitchRow(
                icon: "square.and.pencil",
                label: "Ask for a note",
                hint: "After each check-in",
                tint: HabitColor.pink.color,
                isOn: $memoAfterCompletion
            )
        }
    }

    @ViewBuilder
    private var tagOptions: some View {
        let suggested = ["Essential", "Focus", "Energy", "Wellness", "Career"]
        FlowLayout(spacing: 8) {
            ForEach(suggested + selectedTags.subtracting(suggested).sorted(), id: \.self) { tag in
                FormChip(label: tag, selected: selectedTags.contains(tag)) {
                    if selectedTags.contains(tag) { selectedTags.remove(tag) } else { selectedTags.insert(tag) }
                }
            }
        }
        .padding(.horizontal, 16)
        HStack(spacing: 8) {
            InlineField(placeholder: "New tag", text: $customTagInput)
            Button("Add") {
                // Tags are stored as a comma-separated list
                let tag = customTagInput
                    .replacingOccurrences(of: "#", with: "")
                    .replacingOccurrences(of: ",", with: " ")
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                if !tag.isEmpty { selectedTags.insert(tag) }
                customTagInput = ""
            }
            .font(AppType.button)
            .tint(.cobaltBlue)
            .frame(minWidth: 52, minHeight: 44)
            .disabled(customTagInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
        .padding(.horizontal, 16)
    }

    @ViewBuilder
    private var endOptions: some View {
        ChipStrip {
            ForEach([(0, "Never"), (21, "21 days"), (30, "30 days"), (90, "90 days")], id: \.0) { item in
                FormChip(label: item.1, selected: !useCustomTerm && termDays == item.0) {
                    useCustomTerm = false
                    termDays = item.0
                }
            }
            FormChip(label: "Other", selected: useCustomTerm) { useCustomTerm = true }
        }
        if useCustomTerm {
            InlineField(placeholder: "Number of days", text: digitsOnly($customTermDaysText), isNumber: true)
                .padding(.horizontal, 16)
        }
    }

    @ViewBuilder
    private var goalPeriodOptions: some View {
        ChipStrip {
            ForEach([("day", "Day"), ("week", "Week"), ("month", "Month"), ("custom", "Other")], id: \.0) { item in
                FormChip(label: item.1, selected: goalPeriodType == item.0) {
                    goalPeriodType = item.0
                    switch item.0 {
                    case "day": goalPeriodDaysText = "1"
                    case "week": goalPeriodDaysText = "7"
                    case "month": goalPeriodDaysText = "30"
                    default: if goalPeriodDaysText.isEmpty { goalPeriodDaysText = "14" }
                    }
                }
            }
        }
        if goalPeriodType == "custom" {
            InlineField(placeholder: "Number of days", text: digitsOnly($goalPeriodDaysText), isNumber: true)
                .padding(.horizontal, 16)
        }
    }

    private func digitsOnly(_ text: Binding<String>) -> Binding<String> {
        Binding(
            get: { text.wrappedValue },
            set: { text.wrappedValue = String($0.filter(\.isNumber).prefix(4)) }
        )
    }

    private var archiveAndDeleteButtons: some View {
        HStack(spacing: 8) {
            AppButton("Archive", kind: .secondary, action: archiveHabit)
            AppButton("Delete", kind: .secondary, color: .negativeRed) { showDeleteConfirmation = true }
        }
    }

    // MARK: - Form Helpers

    private func setTime(_ time: HabitReminderTime, for slot: EditableReminderSlot) {
        if let index = reminderSlots.firstIndex(where: { $0.id == slot.id }) {
            reminderSlots[index].time = time
        } else {
            // "Add a time" only adds the slot once its time is set
            reminderSlots.append(EditableReminderSlot(id: slot.id, time: time))
        }
    }

    private func applyPreset(_ preset: HabitPreset) {
        title = preset.title
        habitDescription = preset.description
        customIcon = preset.customIcon
        pickedColor = nil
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
        pickedColor = nil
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
        slotBeingSet = EditableReminderSlot(time: candidate)
    }

    private func applyFiveDailyPreset() {
        let preset = [8, 11, 14, 17, 20].map { EditableReminderSlot(time: HabitReminderTime(hour: $0, minute: 0)) }
        reminderSlots = preset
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
            habit.customIcon = iconCode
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
                customIcon: iconCode,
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
    let current: String
    let color: HabitColor
    let onSelect: (String) -> Void

    @State private var showsEmoji: Bool
    @State private var typedEmoji = ""

    init(current: String, color: HabitColor, onSelect: @escaping (String) -> Void) {
        self.current = current
        self.color = color
        self.onSelect = onSelect
        _showsEmoji = State(initialValue: current.hasPrefix("emoji:"))
    }

    var body: some View {
        SheetPage(title: "Icon") {
            SegmentedControl(options: [false, true], selected: showsEmoji, label: { $0 ? "Emoji" : "Icons" }) { showsEmoji = $0 }
            AppCard(padding: 10) {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 52), spacing: 4)], spacing: 4) {
                    if showsEmoji {
                        ForEach(HabitPreset.selectableEmojis, id: \.self) { emoji in
                            cell("emoji:\(emoji)", label: emoji) { Text(emoji).font(.system(size: 28)) }
                        }
                    } else {
                        ForEach(HabitPreset.selectableIcons, id: \.key) { item in
                            cell("icon:\(item.key)", label: item.label) {
                                Image(systemName: item.symbol).font(.system(size: 22, weight: .medium)).foregroundStyle(color.color)
                            }
                        }
                    }
                }
            }
            if showsEmoji {
                AppTextField(label: "Any other emoji", text: $typedEmoji, placeholder: "Type one here", background: .cardSurface) {
                    AppButton("Use", kind: .quiet, fillsWidth: false) { onSelect("emoji:\(typedEmoji)") }
                        .disabled(typedEmoji.isEmpty)
                }
                .onChange(of: typedEmoji) { _, typed in
                    // One symbol is all that fits, and '#' would be read as a colour
                    let last = typed.last { !$0.isWhitespace && $0 != "#" }.map(String.init) ?? ""
                    if last != typed { typedEmoji = last }
                }
            }
            if !current.isEmpty {
                AppButton("Choose for me, by name", kind: .quiet) { onSelect("") }
            }
        }
    }

    private func cell<Content: View>(_ code: String, label: String, @ViewBuilder content: () -> Content) -> some View {
        let isSelected = code == current
        return Button { onSelect(code) } label: {
            content()
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(isSelected ? color.tint : .clear, in: .rect(cornerRadius: AppLayout.controlRadius))
                .overlay {
                    if isSelected {
                        RoundedRectangle(cornerRadius: AppLayout.controlRadius).strokeBorder(color.color, lineWidth: 2)
                    }
                }
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#Preview {
    AddHabitSheet()
        .environment(SupabaseSyncService())
        .environment(AdManager())
        .environment(SubscriptionManager())
}
