import SwiftUI
import SwiftData

private struct Standing: Identifiable {
    let id: String
    let name: String
    let initials: String
    let rate: Double
    let detail: String
    let isMe: Bool
}

struct FriendsView: View {
    var isActive = true
    @Environment(SupabaseSyncService.self) private var syncService
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]
    @State private var timeframe: Timeframe = .thisWeek
    @State private var showAddFriend = false
    @State private var loadFailed = false

    private var standings: [Standing] {
        let me = Standing(
            id: "me", name: "You", initials: initials(from: syncService.displayName),
            rate: userCompletionRate, detail: syncService.displayName, isMe: true
        )
        let friends = syncService.isAuthenticated ? syncService.friends : []
        return (friends.map {
            Standing(
                id: $0.id.uuidString, name: $0.displayName, initials: $0.avatarInitials, rate: $0.completionRate,
                detail: "\($0.totalCompletions) done, \(dayCount($0.currentStreak)) streak", isMe: false
            )
        } + [me]).sorted { $0.rate > $1.rate }
    }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Friends") {
                AppIconButton(icon: "person.badge.plus", label: "Add a friend", tint: .cobaltBlue) { showAddFriend = true }
            }
            SegmentedControl(options: Timeframe.allCases, selected: timeframe, label: shortName) { timeframe = $0 }
                .padding(.horizontal, AppLayout.screenPadding)
            ScrollView {
                VStack(spacing: 16) {
                    let standings = standings
                    FormPanel {
                        ForEach(standings) { standing in
                            if standing.id != standings.first?.id { RowDivider(startInset: 100) }
                            row(standing, rank: standings.filter { $0.rate > standing.rate }.count + 1)
                        }
                    }
                    if loadFailed {
                        AppCard(spacing: 12) {
                            Text("Couldn't load your friends. Check your connection and try again.").text(AppType.label, .secondaryText)
                            AppButton("Try again", kind: .secondary) { Task { await refreshFriends() } }
                        }
                    } else if standings.count == 1 {
                        AppCard(padding: 0) {
                            EmptyState(
                                icon: "person.2.fill",
                                title: "Better together",
                                message: syncService.isAuthenticated
                                    ? "Swap codes with a friend and see who keeps going."
                                    : "Sign in under Settings, then swap codes with a friend and see who keeps going.",
                                actionLabel: "Add a friend"
                            ) { showAddFriend = true }
                        }
                    }
                }
                .padding(.horizontal, AppLayout.screenPadding)
                .padding(.top, 16)
                .padding(.bottom, 24)
            }
            .refreshable { await refreshFriends() }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .sheet(isPresented: $showAddFriend) {
            AddFriendSheet { await refreshFriends() }
        }
        .task(id: "\(isActive)-\(timeframe.rawValue)-\(syncService.isAuthenticated)") { await refreshFriends() }
    }

    private func shortName(_ timeframe: Timeframe) -> String {
        switch timeframe {
        case .today: "Today"
        case .thisWeek: "Week"
        case .thisMonth: "Month"
        }
    }

    private func row(_ standing: Standing, rank: Int) -> some View {
        // Adds up the letters, because Swift's own hash changes with every launch
        let index = standing.id.unicodeScalars.reduce(0) { $0 + Int($1.value) } % HabitColor.allCases.count
        return HStack(spacing: 14) {
            Text("\(rank)").text(AppType.section, rank == 1 ? HabitColor.amber.color : .mutedText).frame(minWidth: 24)
            Avatar(initials: standing.initials, color: standing.isMe ? .cobaltBlue : HabitColor.allCases[index].color)
            VStack(alignment: .leading, spacing: 0) {
                Text(standing.name).text(AppType.bodyStrong)
                Text(standing.detail).text(AppType.label, .secondaryText)
            }
            .lineLimit(1)
            Spacer(minLength: 0)
            Text(percent(standing.rate)).text(AppType.heading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .frame(minHeight: 72)
        .background(standing.isMe ? Color.blueTint.opacity(0.5) : .clear)
        .accessibilityElement(children: .combine)
    }

    private var userCompletionRate: Double {
        let calendar = Calendar.current
        let today = DayClock.shared.today
        let startDate: Date
        switch timeframe {
        case .today:
            startDate = today
        case .thisWeek:
            startDate = DayKey.weekStart(for: today)
        case .thisMonth:
            startDate = calendar.dateInterval(of: .month, for: today)?.start ?? today
        }

        let dayCount = (calendar.dateComponents([.day], from: startDate, to: today).day ?? 0) + 1
        let dates = (0..<dayCount).compactMap { calendar.date(byAdding: .day, value: $0, to: startDate) }
        return CompletionTally(habits.map { HabitDayEvaluator($0) }, on: dates).rate
    }

    private func refreshFriends() async {
        guard isActive else { return }
        guard syncService.isConfigured, syncService.isAuthenticated else {
            loadFailed = false
            return
        }
        do {
            _ = try await syncService.fetchFriends(timeframe: timeframe)
            loadFailed = false
        } catch {
            // Switching tabs cancels the request; that is not a failure
            if !Task.isCancelled { loadFailed = true }
        }
    }

    private func initials(from name: String) -> String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 { return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased() }
        return name.isEmpty ? "ME" : name.prefix(2).uppercased()
    }
}

private struct AddFriendSheet: View {
    let onAdded: () async -> Void
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(\.dismiss) private var dismiss
    @State private var code = ""
    @State private var errorMessage: String?
    @State private var isAdding = false
    @State private var copied = false

    var body: some View {
        SheetPage(title: "Add a friend") {
            AppCard(spacing: 12) {
                SectionTitle("Your code")
                Text(syncService.friendCode).text(AppType.figure, .cobaltBlue).tracking(4).textSelection(.enabled)
                Text("Send it to a friend so they can add you.").text(AppType.label, .secondaryText)
                HStack(spacing: 8) {
                    AppButton(copied ? "Copied" : "Copy", kind: .secondary, icon: copied ? "checkmark" : "doc.on.doc") {
                        UIPasteboard.general.string = syncService.friendCode
                        copied = true
                    }
                    ShareLink(item: "Add me on HabitTracker with my friend code \(syncService.friendCode)") {
                        Label("Share", systemImage: "square.and.arrow.up")
                            .text(AppType.button, .cobaltBlue)
                            .frame(maxWidth: .infinity, minHeight: 50)
                            .background(Color.blueTint, in: .rect(cornerRadius: AppLayout.controlRadius))
                    }
                    .buttonStyle(AppPillButtonStyle())
                }
            }
            AppCard(spacing: 12) {
                SectionTitle("Your friend's code")
                AppTextField(
                    label: "Friend code",
                    text: $code,
                    placeholder: "6 letters or numbers",
                    error: errorMessage,
                    showsLabel: false
                )
                .textInputAutocapitalization(.characters)
                .autocorrectionDisabled()
                .onChange(of: code) { _, typed in
                    let cleaned = String(typed.uppercased().filter { $0.isLetter || $0.isNumber }.prefix(6))
                    if cleaned != typed { code = cleaned }
                }
                AppButton(isAdding ? "Adding…" : "Add friend", action: addFriend)
                    .disabled(!syncService.isAuthenticated || isAdding || code.count != 6)
                if !syncService.isAuthenticated {
                    Text("Sign in under Settings to add friends.").text(AppType.label, .secondaryText)
                }
            }
        }
    }

    private func addFriend() {
        errorMessage = nil
        isAdding = true
        Task {
            do {
                try await syncService.addFriend(code: code)
                dismiss()
                await onAdded()
            } catch {
                errorMessage = error.localizedDescription
            }
            isAdding = false
        }
    }
}

#Preview {
    FriendsView()
        .environment(SupabaseSyncService())
}
