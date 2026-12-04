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

    let existingHabit: Habit?

    @State private var title: String = ""
    @State private var habitType: HabitType = .build
    @State private var isDaily: Bool = true
    @State private var selectedDays: Set<Int> = [] // 0=Sun..6=Sat
    @State private var hasReminder: Bool = false
    @State private var reminderSlots: [EditableReminderSlot] = [EditableReminderSlot(time: HabitReminderTime(hour: 9, minute: 0))]
    @State private var selectedSlotID: UUID?
    @State private var wheelDate: Date = HabitReminderTime(hour: 9, minute: 0).date
    @State private var showDeleteConfirmation: Bool = false
    @State private var showAdGate: Bool = false
    @State private var showPaywall: Bool = false

    private let weekdayLabels = ["S", "M", "T", "W", "T", "F", "S"]

    private var isEditing: Bool { existingHabit != nil }

    init(habit: Habit? = nil) {
        self.existingHabit = habit
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    // Title field
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Habit Name")
                            .font(.hostGrotesk(.medium, size: 13))
                            .foregroundStyle(Color.mutedText)

                        TextField("", text: $title, prompt: Text("e.g., Read 20 minutes").foregroundStyle(Color.mutedText))
                            .font(.hostGrotesk(.regular, size: 16))
                            .foregroundStyle(Color.primaryText)
                            .tint(Color.cobaltBlue)
                            .padding(14)
                            .background(Color.cardSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                    }

                    // Type picker
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Type")
                            .font(.hostGrotesk(.medium, size: 13))
                            .foregroundStyle(Color.mutedText)

                        HStack(spacing: 8) {
                            Button {
                                habitType = .build
                            } label: {
                                HStack(spacing: 6) {
                                    Image(systemName: "plus.circle.fill")
                                        .font(.system(size: 14, weight: .semibold))
                                    Text("Build")
                                        .font(.hostGrotesk(.medium, size: 14))
                                }
                                .foregroundStyle(habitType == .build ? Color.cobaltLabel : Color.primaryText)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(habitType == .build ? Color.cobaltBlue : Color.cardSurface)
                                .clipShape(Capsule())
                            }
                            .buttonStyle(AppPillButtonStyle())

                            Button {
                                habitType = .quit
                            } label: {
                                HStack(spacing: 6) {
                                    Image(systemName: "hand.raised.fill")
                                        .font(.system(size: 14, weight: .semibold))
                                    Text("Quit")
                                        .font(.hostGrotesk(.medium, size: 14))
                                }
                                .foregroundStyle(habitType == .quit ? Color.cobaltLabel : Color.primaryText)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(habitType == .quit ? Color.cobaltBlue : Color.cardSurface)
                                .clipShape(Capsule())
                            }
                            .buttonStyle(AppPillButtonStyle())
                        }
                    }

                    // Schedule
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Schedule")
                            .font(.hostGrotesk(.medium, size: 13))
                            .foregroundStyle(Color.mutedText)

                        Toggle(isOn: $isDaily) {
                            Label("Every day", systemImage: "calendar")
                                .font(.hostGrotesk(.regular, size: 16))
                                .foregroundStyle(Color.primaryText)
                        }
                        .tint(.cobaltBlue)

                        if !isDaily {
                            HStack(spacing: 8) {
                                ForEach(0..<7, id: \.self) { day in
                                    let isSelected = selectedDays.contains(day)
                                    Button {
                                        if isSelected {
                                            selectedDays.remove(day)
                                        } else {
                                            selectedDays.insert(day)
                                        }
                                    } label: {
                                        Text(weekdayLabels[day])
                                            .font(.hostGrotesk(.medium, size: 13))
                                            .frame(width: 36, height: 36)
                                            .foregroundStyle(isSelected ? Color.cobaltLabel : Color.primaryText)
                                            .background(
                                                Circle()
                                                    .fill(isSelected ? Color.cobaltBlue : Color.cardSurface)
                                            )
                                    }
                                    .buttonStyle(AppPillButtonStyle())
                                }
                            }
                        }
                    }

                    // Multiple Reminders
                    VStack(alignment: .leading, spacing: 10) {
                        Toggle(isOn: $hasReminder) {
                            Label("Reminders", systemImage: "bell.fill")
                                .font(.hostGrotesk(.regular, size: 16))
                                .foregroundStyle(Color.primaryText)
                        }
                        .tint(.cobaltBlue)
                        .onChange(of: hasReminder) { _, enabled in
                            if enabled {
                                if reminderSlots.isEmpty {
                                    let initial = EditableReminderSlot(time: HabitReminderTime(hour: 9, minute: 0))
                                    reminderSlots = [initial]
                                    selectedSlotID = initial.id
                                    wheelDate = initial.time.date
                                } else if selectedSlotID == nil, let first = reminderSlots.first {
                                    selectedSlotID = first.id
                                    wheelDate = first.time.date
                                }
                            }
                        }

                        if hasReminder {
                            VStack(alignment: .leading, spacing: 10) {
                                HStack {
                                    Text("Reminder Times (\(reminderSlots.count))")
                                        .font(.hostGrotesk(.medium, size: 12))
                                        .foregroundStyle(Color.mutedText)

                                    Spacer()

                                    Button {
                                        addNextReminderSlot()
                                    } label: {
                                        HStack(spacing: 4) {
                                            Image(systemName: "plus.circle.fill")
                                                .font(.system(size: 12))
                                            Text("Add Time")
                                                .font(.hostGrotesk(.semibold, size: 12))
                                        }
                                        .foregroundStyle(Color.cobaltLabel)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(Color.cobaltBlue)
                                        .clipShape(Capsule())
                                    }
                                    .buttonStyle(AppPillButtonStyle())

                                    Button {
                                        applyFiveDailyPreset()
                                    } label: {
                                        HStack(spacing: 4) {
                                            Image(systemName: "drop.fill")
                                                .font(.system(size: 11))
                                            Text("5× Day")
                                                .font(.hostGrotesk(.medium, size: 12))
                                        }
                                        .foregroundStyle(Color.cobaltBlue)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(Color.cardSurface)
                                        .clipShape(Capsule())
                                        .overlay(Capsule().stroke(Color.hairline, lineWidth: 1))
                                    }
                                    .buttonStyle(AppPillButtonStyle())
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
                                                Button {
                                                    removeSlot(slot)
                                                } label: {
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
                                        .background(isSelected ? Color.cobaltBlue : Color.cardSurface)
                                        .clipShape(Capsule())
                                        .overlay(Capsule().stroke(isSelected ? Color.cobaltBlue : Color.hairline, lineWidth: 1))
                                        .onTapGesture {
                                            selectedSlotID = slot.id
                                            wheelDate = slot.time.date
                                        }
                                    }
                                }

                                // Rotating iPhone wheel dial
                                DatePicker(
                                    "Reminder Time",
                                    selection: $wheelDate,
                                    displayedComponents: .hourAndMinute
                                )
                                .datePickerStyle(.wheel)
                                .labelsHidden()
                                .frame(maxWidth: .infinity)
                                .frame(height: 150)
                                .clipped()
                                .background(Color.cardSurface)
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
                                .onChange(of: wheelDate) { _, newDate in
                                    updateSelectedSlot(from: newDate)
                                }
                            }
                        }
                    }

                    // Save button
                    Button {
                        save()
                    } label: {
                        Text(isEditing ? "Update Habit" : "Add Habit")
                            .font(.hostGrotesk(.semibold, size: 16))
                            .foregroundStyle(Color.cobaltLabel)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(Color.cobaltBlue)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(AppPillButtonStyle())
                    .disabled(title.trimmingCharacters(in: .whitespaces).isEmpty)

                    // Edit-mode actions
                    if isEditing {
                        VStack(spacing: 12) {
                            Button {
                                archiveHabit()
                            } label: {
                                Text("Archive Habit")
                                    .font(.hostGrotesk(.medium, size: 16))
                                    .foregroundStyle(Color.secondaryText)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(Color.cardSurface)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(AppPillButtonStyle())

                            Button(role: .destructive) {
                                showDeleteConfirmation = true
                            } label: {
                                Text("Delete Habit")
                                    .font(.hostGrotesk(.medium, size: 16))
                                    .foregroundStyle(.red)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 12)
                                    .background(Color.cardSurface)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(AppPillButtonStyle())
                        }
                        .padding(.top, 8)
                    }
                }
                .padding(16)
            }
            .background(Color.pageGround.ignoresSafeArea())
            .navigationTitle(isEditing ? "Edit Habit" : "New Habit")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                    .foregroundStyle(Color.cobaltBlue)
                }
            }
            .alert("Delete Habit", isPresented: $showDeleteConfirmation) {
                Button("Delete", role: .destructive) {
                    deleteHabit()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will permanently delete this habit and all its history. This cannot be undone.")
            }
            .onAppear {
                if let habit = existingHabit {
                    title = habit.title
                    habitType = habit.type
                    isDaily = habit.scheduleDays.isEmpty
                    selectedDays = Set(habit.scheduleDays)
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
                } else if selectedSlotID == nil, let first = reminderSlots.first {
                    selectedSlotID = first.id
                    wheelDate = first.time.date
                }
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

    private func commitSave() {
        let trimmedTitle = title.trimmingCharacters(in: .whitespaces)
        guard !trimmedTitle.isEmpty else { return }

        let scheduleDays = isDaily ? [Int]() : Array(selectedDays).sorted()
        let finalTimes = hasReminder ? Set(reminderSlots.map(\.time)).sorted() : []

        let savedHabit: Habit
        if let habit = existingHabit {
            habit.title = trimmedTitle
            habit.type = habitType
            habit.scheduleDays = scheduleDays
            habit.reminderTimes = finalTimes
            savedHabit = habit
        } else {
            let habit = Habit(
                title: trimmedTitle,
                type: habitType,
                scheduleDays: scheduleDays,
                reminderTime: finalTimes.first?.date,
                reminderTimes: finalTimes
            )
            modelContext.insert(habit)
            savedHabit = habit
        }

        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)

        if syncService.isConfigured {
            let slots = savedHabit.reminderTimes
            let dto = CloudHabitDTO(
                id: savedHabit.id,
                title: savedHabit.title,
                typeRaw: savedHabit.typeRawValue,
                scheduleDays: savedHabit.scheduleDays,
                reminderHour: slots.first?.hour,
                reminderMinute: slots.first?.minute,
                reminderTimes: slots.map(\.storageKey),
                sortOrder: savedHabit.sortOrder,
                isArchived: savedHabit.isArchived
            )
            Task {
                await syncService.syncHabit(dto)
            }
        }

        if hasReminder && !finalTimes.isEmpty {
            ReminderManager.scheduleNotifications(for: savedHabit)
        } else {
            ReminderManager.removeNotifications(for: savedHabit.id)
        }

        dismiss()
    }

    private func archiveHabit() {
        guard let habit = existingHabit else { return }
        habit.isArchived = true
        try? modelContext.save()
        LocalJSONStore.save(modelContext: modelContext)
        ReminderManager.removeNotifications(for: habit.id)
        if syncService.isConfigured {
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
                isArchived: true
            )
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

#Preview {
    AddHabitSheet()
        .environment(SupabaseSyncService())
        .environment(AdManager())
        .environment(SubscriptionManager())
}
