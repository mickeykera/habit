import SwiftUI
import SwiftData

struct FriendsView: View {
    var isActive: Bool = true
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(\.modelContext) private var modelContext
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var timeframeNamespace
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]
    @State private var timeframe: Timeframe = .thisWeek
    @State private var friendCodeInput = ""
    @State private var showAddFriend = false
    @State private var errorMessage: String?
    @State private var showError = false

    private var displayFriends: [FriendStats] {
        syncService.friends
    }

    var body: some View {
        VStack(spacing: 0) {
            // Top Bar
            HStack {
                Text("Friends")
                    .font(.hostGrotesk(.semibold, size: 26))
                    .foregroundStyle(Color.primaryText)

                Spacer()

                // Right + pill button
                Button {
                    showAddFriend = true
                } label: {
                    ZStack {
                        Circle()
                            .fill(Color.cardSurface)
                            .frame(width: 32, height: 32)

                        Image(systemName: "plus")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(Color.cobaltBlue)
                    }
                }
                .buttonStyle(AppPillButtonStyle())
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)
            .padding(.bottom, 6)

            ScrollView {
                VStack(spacing: 20) {
                    // User Card
                    userCard

                    // Timeframe Picker Pills
                    timeframePicker

                    // Leaderboard or Empty State
                    if displayFriends.isEmpty {
                        emptyStateView
                    } else {
                        leaderboardSection
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 16)
                .padding(.bottom, 96) // Floating bar padding
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .sheet(isPresented: $showAddFriend) {
            addFriendSheet
        }
        .alert("Error", isPresented: $showError) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(errorMessage ?? "Something went wrong.")
        }
        .task(id: "\(isActive)-\(timeframe.rawValue)") {
            guard isActive else { return }
            await refreshFriends()
        }
    }

    // MARK: - Empty State View
    private var emptyStateView: some View {
        VStack(spacing: 14) {
            FriendsCommunityIllustration()
                .padding(.top, 10)

            Text("It's always nice to have someone by your side. Tap + to invite a friend.")
                .font(.hostGrotesk(.medium, size: 15))
                .foregroundStyle(Color.secondaryText)
                .multilineTextAlignment(.center)
                .lineSpacing(3)
                .padding(.horizontal, 20)

            Button {
                showAddFriend = true
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "plus")
                        .font(.system(size: 13, weight: .bold))
                    Text("Add Friend")
                        .font(.hostGrotesk(.semibold, size: 14))
                }
                .foregroundStyle(Color.cobaltLabel)
                .padding(.horizontal, 20)
                .padding(.vertical, 10)
                .background(Color.cobaltBlue)
                .clipShape(Capsule())
            }
            .buttonStyle(AppPillButtonStyle())
            .padding(.bottom, 8)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 20)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    // MARK: - User Card
    private var userCard: some View {
        HStack(spacing: 14) {
            // Circular Avatar Initials
            ZStack {
                Circle()
                    .fill(Color.cobaltBlue)
                    .frame(width: 44, height: 44)

                Text(initials(from: syncService.displayName))
                    .font(.hostGrotesk(.bold, size: 16))
                    .foregroundStyle(Color.cobaltLabel)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text(syncService.displayName)
                    .font(.hostGrotesk(.semibold, size: 16))
                    .foregroundStyle(Color.primaryText)

                HStack(spacing: 6) {
                    Text("Code: \(syncService.friendCode)")
                        .font(.hostGrotesk(.regular, size: 12))
                        .monospacedDigit()
                        .foregroundStyle(Color.mutedText)

                    Button {
                        UIPasteboard.general.string = syncService.friendCode
                    } label: {
                        Image(systemName: "doc.on.doc")
                            .font(.system(size: 11))
                            .foregroundStyle(Color.cobaltBlue)
                    }
                    .buttonStyle(.plain)
                }
            }

            Spacer()

            VStack(alignment: .trailing, spacing: 3) {
                let myRate = userCompletionRate
                Text("\(Int(round(myRate * 100)))%")
                    .font(.hostGrotesk(.bold, size: 20))
                    .foregroundStyle(Color.cobaltBlue)
                    .monospacedDigit()

                Text("Rank #\(userRank(myRate: myRate))")
                    .font(.hostGrotesk(.semibold, size: 12))
                    .foregroundStyle(Color.secondaryText)
            }
        }
        .padding(14)
        .background(Color.cobaltBlue.opacity(0.08))
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    // MARK: - Timeframe Picker (Pills)
    private var timeframePicker: some View {
        HStack(spacing: 4) {
            ForEach(Timeframe.allCases, id: \.self) { tf in
                let isSelected = timeframe == tf
                Button {
                    withAnimation(reduceMotion ? .none : .snappySpring) {
                        timeframe = tf
                    }
                } label: {
                    Text(tf.displayName)
                        .font(.hostGrotesk(isSelected ? .semibold : .medium, size: 13))
                        .foregroundStyle(isSelected ? Color.cobaltLabel : Color.primaryText)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(Color.cobaltBlue)
                                    .matchedGeometryEffect(id: "friendsTimeframePill", in: timeframeNamespace)
                            }
                        }
                }
                .buttonStyle(AppPillButtonStyle())
            }
        }
        .padding(4)
        .background(Color.cardSurface)
        .clipShape(Capsule())
    }

    // MARK: - Leaderboard Section
    private var leaderboardSection: some View {
        VStack(spacing: 10) {
            HStack {
                Text("LEADERBOARD")
                    .font(.hostGrotesk(.semibold, size: 12))
                    .foregroundStyle(Color.mutedText)
                Spacer()
            }

            VStack(spacing: 8) {
                ForEach(Array(displayFriends.enumerated()), id: \.element.id) { index, friend in
                    friendRow(rank: index + 1, friend: friend)
                }
            }
        }
    }

    private func friendRow(rank: Int, friend: FriendStats) -> some View {
        HStack(spacing: 12) {
            // Rank number
            Text("\(rank)")
                .font(.hostGrotesk(.bold, size: 14))
                .monospacedDigit()
                .foregroundStyle(rank == 1 ? Color.cobaltBlue : Color.secondaryText)
                .frame(width: 20)

            // Avatar circle
            ZStack {
                Circle()
                    .fill(Color.inverseSurface)
                    .frame(width: 34, height: 34)

                Text(friend.avatarInitials)
                    .font(.hostGrotesk(.semibold, size: 12))
                    .foregroundStyle(Color.inverseText)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text(friend.displayName)
                    .font(.hostGrotesk(.medium, size: 15))
                    .foregroundStyle(Color.primaryText)

                HStack(spacing: 6) {
                    Text("\(friend.totalCompletions) done")
                        .font(.hostGrotesk(.regular, size: 12))
                        .monospacedDigit()
                        .foregroundStyle(Color.mutedText)

                    Text("·")
                        .foregroundStyle(Color.mutedText)

                    Text("\(friend.currentStreak)d streak")
                        .font(.hostGrotesk(.regular, size: 12))
                        .monospacedDigit()
                        .foregroundStyle(Color.mutedText)
                }

                // Flat progress bar
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(Color.pageGround)

                        Capsule()
                            .fill(Color.cobaltBlue)
                            .frame(width: max(0, geo.size.width * CGFloat(friend.completionRate)))
                    }
                }
                .frame(height: 5)
                .padding(.top, 1)
            }

            Spacer()

            Text("\(Int(friend.completionRate * 100))%")
                .font(.hostGrotesk(.bold, size: 16))
                .foregroundStyle(Color.cobaltBlue)
                .monospacedDigit()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    // MARK: - Add Friend Sheet
    private var addFriendSheet: some View {
        NavigationStack {
            VStack(spacing: 20) {
                // Your code
                VStack(alignment: .leading, spacing: 8) {
                    Text("YOUR FRIEND CODE")
                        .font(.hostGrotesk(.semibold, size: 12))
                        .foregroundStyle(Color.mutedText)

                    HStack {
                        Text(syncService.friendCode.isEmpty ? "------" : syncService.friendCode)
                            .font(.hostGrotesk(.bold, size: 26))
                            .foregroundStyle(Color.primaryText)
                            .monospacedDigit()

                        Spacer()

                        Button {
                            UIPasteboard.general.string = syncService.friendCode
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "doc.on.doc")
                                Text("Copy")
                            }
                            .font(.hostGrotesk(.medium, size: 13))
                            .foregroundStyle(Color.cobaltBlue)
                        }
                    }
                    .padding(14)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                }

                // Add by code
                VStack(alignment: .leading, spacing: 8) {
                    Text("ENTER FRIEND'S CODE")
                        .font(.hostGrotesk(.semibold, size: 12))
                        .foregroundStyle(Color.mutedText)

                    HStack {
                        TextField("", text: $friendCodeInput, prompt: Text("6-character code").foregroundStyle(Color.mutedText))
                            .font(.hostGrotesk(.regular, size: 16))
                            .foregroundStyle(Color.primaryText)
                            .tint(Color.cobaltBlue)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()

                        Button("Add") {
                            addFriend()
                        }
                        .font(.hostGrotesk(.semibold, size: 14))
                        .foregroundStyle(Color.cobaltLabel)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(Color.cobaltBlue)
                        .clipShape(Capsule())
                        .disabled(friendCodeInput.trimmingCharacters(in: .whitespaces).count != 6)
                    }
                    .padding(12)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                }

                Spacer()
            }
            .padding(16)
            .background(Color.pageGround.ignoresSafeArea())
            .navigationTitle("Add Friend")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Close") { showAddFriend = false }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
        }
    }

    private func addFriend() {
        let code = friendCodeInput.trimmingCharacters(in: .whitespaces).uppercased()
        guard code.count == 6 else { return }

        Task {
            do {
                try await syncService.addFriend(code: code)
                friendCodeInput = ""
                showAddFriend = false
                await refreshFriends()
            } catch {
                errorMessage = error.localizedDescription
                showError = true
            }
        }
    }

    private var userCompletionRate: Double {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let startDate: Date
        switch timeframe {
        case .today:
            startDate = today
        case .thisWeek:
            startDate = calendar.dateInterval(of: .weekOfYear, for: today)?.start ?? today
        case .thisMonth:
            startDate = calendar.dateInterval(of: .month, for: today)?.start ?? today
        }

        var scheduledCount = 0
        var completedCount = 0
        var date = startDate
        while date <= today {
            let weekday = calendar.component(.weekday, from: date)
            let scheduled = habits.filter { $0.isScheduled(on: weekday) }
            scheduledCount += scheduled.count
            for habit in scheduled {
                if habit.logs.contains(where: { calendar.isDate($0.date, inSameDayAs: date) && $0.isCompleted }) {
                    completedCount += 1
                }
            }
            guard let next = calendar.date(byAdding: .day, value: 1, to: date) else { break }
            date = next
        }

        guard scheduledCount > 0 else { return 0 }
        return Double(completedCount) / Double(scheduledCount)
    }

    private func userRank(myRate: Double) -> Int {
        displayFriends.filter { $0.completionRate > myRate }.count + 1
    }

    private func refreshFriends() async {
        guard isActive, syncService.isConfigured, syncService.isAuthenticated else { return }
        _ = try? await syncService.fetchFriends(timeframe: timeframe)
    }

    private func initials(from name: String) -> String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return name.prefix(2).uppercased()
    }
}

#Preview {
    FriendsView()
        .environment(SupabaseSyncService())
}
