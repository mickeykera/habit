import Foundation
import Observation
import Supabase
import SwiftData

// MARK: - Timeframe

enum Timeframe: String, Codable, CaseIterable, Sendable {
    case today
    case thisWeek
    case thisMonth

    var displayName: String {
        switch self {
        case .today: "Today"
        case .thisWeek: "This Week"
        case .thisMonth: "This Month"
        }
    }

    var label: String { displayName }
}

// MARK: - FriendStats

struct FriendStats: Codable, Identifiable, Sendable {
    let id: UUID
    let displayName: String
    let avatarInitials: String
    let completionRate: Double
    let totalCompletions: Int
    let currentStreak: Int

    enum CodingKeys: String, CodingKey {
        case id
        case displayName = "display_name"
        case avatarInitials = "avatar_initials"
        case completionRate = "completion_rate"
        case totalCompletions = "total_completions"
        case currentStreak = "current_streak"
    }
}

// MARK: - Sendable Sync DTOs

struct CloudHabitDTO: Sendable {
    let id: UUID
    let title: String
    let typeRaw: String
    let scheduleDays: [Int]
    let reminderHour: Int?
    let reminderMinute: Int?
    let reminderTimes: [String]
    let sortOrder: Int
    let isArchived: Bool

    init(
        id: UUID,
        title: String,
        typeRaw: String,
        scheduleDays: [Int],
        reminderHour: Int? = nil,
        reminderMinute: Int? = nil,
        reminderTimes: [String] = [],
        sortOrder: Int,
        isArchived: Bool
    ) {
        self.id = id
        self.title = title
        self.typeRaw = typeRaw
        self.scheduleDays = scheduleDays
        self.reminderHour = reminderHour
        self.reminderMinute = reminderMinute
        self.reminderTimes = reminderTimes
        self.sortOrder = sortOrder
        self.isArchived = isArchived
    }
}

struct CloudHabitLogDTO: Sendable {
    let id: UUID
    let habitId: UUID
    let date: Date
    let isCompleted: Bool
    let isSlip: Bool
}

struct ProGrantRow: Decodable, Identifiable, Sendable {
    var id: String { email }
    let email: String
    let expires_at: String?
    let grant_admin: Bool?
    let note: String?
    let granted_at: String?
}

// MARK: - Supabase Data Payloads

private struct ProfileRowPayload: Encodable, Sendable {
    let id: String
    let display_name: String
    let email: String?
    let friend_code: String
}

private struct ProGrantUpsertPayload: Encodable, Sendable {
    let email: String
    let grant_admin: Bool
    let note: String?
}

private struct DailyStatsRowPayload: Encodable, Sendable {
    let user_id: String
    let date: String
    let completed_count: Int
    let scheduled_count: Int
    let completion_rate: Double
    let active_streak: Int
    let updated_at: String
}

private struct FriendConnectionRowPayload: Encodable, Sendable {
    let user_id_a: String
    let user_id_b: String
}

private struct HabitRowPayload: Codable, Sendable {
    let id: UUID
    let user_id: UUID
    let title: String
    let type: String
    let schedule_days: String
    let reminder_hour: Int?
    let reminder_minute: Int?
    let reminder_times: String?
    let sort_order: Int
    let is_archived: Bool
    let updated_at: String
}

private struct HabitLogRowPayload: Codable, Sendable {
    let id: UUID
    let user_id: UUID
    let habit_id: UUID
    let date: String
    let is_completed: Bool
    let is_slip: Bool
    let updated_at: String
}

private struct DailyMoodRowPayload: Codable, Sendable {
    let user_id: UUID
    let date: String
    let mood: String
    let updated_at: String
}

private struct UserPreferencesRowPayload: Codable, Sendable {
    let user_id: UUID
    let week_start_day: String
    let default_habit_type: String
    let haptics_enabled: Bool
    let daily_reminder_enabled: Bool
    let daily_reminder_hour: Int
    let daily_reminder_minute: Int
    let updated_at: String
}

// MARK: - SupabaseSyncService

@MainActor
@Observable
final class SupabaseSyncService {

    // MARK: Published State

    var isConfigured: Bool = false
    var isSyncing: Bool = false
    var isAuthenticated: Bool = false
    var hasCloudSession: Bool = false
    var isProRemote: Bool = false
    var isAdmin: Bool = false
    var proGrants: [ProGrantRow] = []
    var currentUserEmail: String?
    var lastSyncDate: Date?
    var displayName: String = "Habit Tracker"
    var friendCode: String = ""
    var friends: [FriendStats] = []

    var supabaseURL: String {
        AppConfig.defaultSupabaseURL.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    var supabaseAnonKey: String {
        AppConfig.defaultSupabaseAnonKey.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    // MARK: Private

    private var client: SupabaseClient?

    // MARK: Init

    init() {
        let savedName = UserDefaults.standard.string(forKey: "displayName")
        let savedCode = UserDefaults.standard.string(forKey: "friendCode")
        let savedEmail = UserDefaults.standard.string(forKey: "currentUserEmail")
        let savedAuth = UserDefaults.standard.bool(forKey: "is_authenticated")

        if let savedName, !savedName.isEmpty {
            self.displayName = savedName
        }
        if let savedCode, !savedCode.isEmpty {
            self.friendCode = savedCode
        }
        if let savedEmail, !savedEmail.isEmpty {
            self.currentUserEmail = savedEmail
        }
        self.isAuthenticated = savedAuth
        self.isProRemote = UserDefaults.standard.bool(forKey: "is_pro_remote")
        self.isAdmin = UserDefaults.standard.bool(forKey: "is_admin_remote")

        if let url = URL(string: supabaseURL), !supabaseURL.isEmpty, !supabaseAnonKey.isEmpty {
            self.client = SupabaseClient(supabaseURL: url, supabaseKey: supabaseAnonKey)
            self.isConfigured = true
        }
    }

    // MARK: - Friend Code Generation

    func generateFriendCode() -> String {
        let characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return String((0..<6).map { _ in characters.randomElement()! })
    }

    // MARK: - Authenticated Cloud Session

    /// Restores an existing email-authenticated Supabase session. Cloud sync only runs once signed in.
    func ensureSession() async -> Bool {
        guard let client else { return false }

        if let session = try? await client.auth.session {
            applySession(session)
            if isAuthenticated {
                try? await ensureUser()
                return true
            }
        }

        return false
    }

    private func applySession(_ session: Session) {
        let email = session.user.email
        let isPermanent = !(session.user.isAnonymous) && !(email ?? "").isEmpty
        hasCloudSession = isPermanent
        isAuthenticated = isPermanent
        currentUserEmail = email
        if isPermanent {
            UserDefaults.standard.set(email, forKey: "currentUserEmail")
            UserDefaults.standard.set(true, forKey: "is_authenticated")
        }
        if case let .string(metaName) = session.user.userMetadata["display_name"], !metaName.isEmpty {
            displayName = metaName
            UserDefaults.standard.set(metaName, forKey: "displayName")
        }
    }

    // MARK: - Auth

    static let authRedirectURL = URL(string: "com.legacy.HabitTracker://callback")

    /// Sign up with email, password, and display name using Supabase Auth.
    func signUp(email: String, password: String, displayName: String) async throws {
        guard let client else {
            throw NSError(domain: "Supabase", code: 400, userInfo: [NSLocalizedDescriptionKey: "Built-in cloud sync is not configured in AppConfig."])
        }

        let trimmedEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedName = displayName.trimmingCharacters(in: .whitespacesAndNewlines)

        let response = try await client.auth.signUp(
            email: trimmedEmail,
            password: password,
            data: ["display_name": .string(trimmedName)],
            redirectTo: Self.authRedirectURL
        )

        guard response.session != nil else {
            throw NSError(domain: "Supabase", code: 401, userInfo: [NSLocalizedDescriptionKey: "Account created. Please confirm your email before signing in."])
        }

        self.displayName = trimmedName.isEmpty ? "Habit Tracker" : trimmedName
        self.currentUserEmail = trimmedEmail
        self.isAuthenticated = true
        self.hasCloudSession = true
        UserDefaults.standard.set(self.displayName, forKey: "displayName")
        UserDefaults.standard.set(self.currentUserEmail, forKey: "currentUserEmail")
        UserDefaults.standard.set(true, forKey: "is_authenticated")

        try? await ensureUser()
    }

    /// Sign in with existing email and password.
    func signIn(email: String, password: String) async throws {
        guard let client else {
            throw NSError(domain: "Supabase", code: 400, userInfo: [NSLocalizedDescriptionKey: "Built-in cloud sync is not configured in AppConfig."])
        }

        let trimmedEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        let session = try await client.auth.signIn(email: trimmedEmail, password: password)

        self.currentUserEmail = session.user.email ?? trimmedEmail
        if case let .string(metaName) = session.user.userMetadata["display_name"], !metaName.isEmpty {
            self.displayName = metaName
            UserDefaults.standard.set(metaName, forKey: "displayName")
        }
        self.isAuthenticated = true
        self.hasCloudSession = true
        UserDefaults.standard.set(self.currentUserEmail, forKey: "currentUserEmail")
        UserDefaults.standard.set(true, forKey: "is_authenticated")

        try? await ensureUser()
    }

    /// Retrieve OAuth authorization URL for the given provider.
    func getOAuthURL(provider: Provider, redirectTo: URL? = nil) async throws -> URL {
        guard let client else {
            throw NSError(domain: "Supabase", code: 400, userInfo: [NSLocalizedDescriptionKey: "Built-in cloud sync is not configured in AppConfig."])
        }
        return try await client.auth.getOAuthSignInURL(provider: provider, redirectTo: redirectTo ?? Self.authRedirectURL)
    }

    /// Handle incoming deep link from email confirmation or OAuth callback.
    func handleAuthCallback(url: URL) async {
        guard let client,
              url.scheme?.caseInsensitiveCompare("com.legacy.HabitTracker") == .orderedSame,
              url.host?.caseInsensitiveCompare("callback") == .orderedSame else { return }
        guard let session = try? await client.auth.session(from: url) else { return }
        applySession(session)
        try? await ensureUser()
    }

    /// Sign out and clear active session.
    func signOut() async {
        try? await client?.auth.signOut()
        self.isAuthenticated = false
        self.hasCloudSession = false
        self.isProRemote = false
        self.isAdmin = false
        self.proGrants = []
        self.currentUserEmail = nil
        UserDefaults.standard.removeObject(forKey: "is_authenticated")
        UserDefaults.standard.removeObject(forKey: "currentUserEmail")
        UserDefaults.standard.removeObject(forKey: "is_pro_remote")
        UserDefaults.standard.removeObject(forKey: "is_admin_remote")
    }

    /// Retrieve the current email-authenticated user's ID, or nil if not signed in.
    private func currentUserID() async -> UUID? {
        guard let client else { return nil }
        if let session = try? await client.auth.session,
           !(session.user.isAnonymous),
           !(session.user.email ?? "").isEmpty {
            hasCloudSession = true
            isAuthenticated = true
            return session.user.id
        }
        return nil
    }

    /// Ensure the current user has a session, a friend code, and a profile row.
    func ensureUser() async throws {
        guard let client else { return }
        guard let userID = await currentUserID() else { return }

        if friendCode.isEmpty {
            friendCode = generateFriendCode()
            UserDefaults.standard.set(friendCode, forKey: "friendCode")
        }

        let normalizedEmail = currentUserEmail?
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
        let payload = ProfileRowPayload(
            id: userID.uuidString,
            display_name: displayName,
            email: (normalizedEmail?.isEmpty == false) ? normalizedEmail : nil,
            friend_code: friendCode
        )

        try await Self.upsertRow(client: client, table: "profiles", payload: payload, onConflict: "id")
    }

    /// Update the user's Pro subscription status in Supabase `profiles`.
    func syncProStatus(isPro: Bool) async {
        isProRemote = isPro
        UserDefaults.standard.set(isPro, forKey: "is_pro_remote")
        guard let client, let userID = await currentUserID() else { return }
        struct ProPatch: Encodable, Sendable {
            let is_pro: Bool
        }
        try? await Self.updateProfilePro(client: client, userID: userID.uuidString, payload: ProPatch(is_pro: isPro))
    }

    /// Fetch the user's Pro & admin status from Supabase `profiles` and `pro_grants`.
    func fetchProStatus() async -> Bool {
        let isVipEmail = AppConfig.isComplimentaryProEmail(currentUserEmail)
        guard isAuthenticated else {
            isProRemote = false
            isAdmin = false
            UserDefaults.standard.set(false, forKey: "is_pro_remote")
            UserDefaults.standard.set(false, forKey: "is_admin_remote")
            return false
        }
        guard let client, let userID = await currentUserID() else {
            if isVipEmail {
                isProRemote = true
                UserDefaults.standard.set(true, forKey: "is_pro_remote")
            }
            return isProRemote
        }

        struct ProRow: Decodable, Sendable {
            let is_pro: Bool?
            let is_admin: Bool?
            let pro_expires_at: String?
        }

        var profilePro = false
        var adminFlag = false
        if let rows: [ProRow] = try? await Self.selectRowsById(client: client, table: "profiles", id: userID.uuidString),
           let row = rows.first {
            adminFlag = row.is_admin ?? false
            let activePro = (row.is_pro ?? false) && !Self.isExpiredTimestamp(row.pro_expires_at)
            profilePro = adminFlag || activePro
        }

        var grantPro = false
        if let email = currentUserEmail?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
           !email.isEmpty,
           let grants = try? await Self.selectProGrantForEmail(client: client, email: email) {
            if let activeGrant = grants.first(where: { !Self.isExpiredTimestamp($0.expires_at) || ($0.grant_admin ?? false) }) {
                grantPro = true
                if activeGrant.grant_admin == true {
                    adminFlag = true
                }
            }
        }

        isAdmin = adminFlag
        UserDefaults.standard.set(adminFlag, forKey: "is_admin_remote")

        let resolved = profilePro || grantPro || isVipEmail
        isProRemote = resolved
        UserDefaults.standard.set(resolved, forKey: "is_pro_remote")
        return resolved
    }

    /// Load all complimentary Pro grants (admin only).
    func loadProGrants() async throws {
        guard let client, isAuthenticated, isAdmin else { return }
        let rows = try await Self.selectAllProGrants(client: client)
        self.proGrants = rows
    }

    /// Grant complimentary lifetime Pro to an email address (admin only).
    func grantPro(toEmail email: String, note: String? = nil) async throws {
        guard let client, isAuthenticated, isAdmin else {
            throw SyncError.adminRequired
        }
        let normalized = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !normalized.isEmpty, normalized.contains("@") else {
            throw SyncError.invalidEmail
        }
        let trimmedNote = note?.trimmingCharacters(in: .whitespacesAndNewlines)
        let payload = ProGrantUpsertPayload(
            email: normalized,
            grant_admin: false,
            note: (trimmedNote?.isEmpty == false) ? trimmedNote : "Complimentary Pro"
        )
        try await Self.upsertRow(client: client, table: "pro_grants", payload: payload, onConflict: "email")
        if normalized == currentUserEmail?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
            isProRemote = true
            UserDefaults.standard.set(true, forKey: "is_pro_remote")
        }
        try await loadProGrants()
    }

    /// Revoke complimentary Pro from an email address (admin only).
    func revokePro(forEmail email: String) async throws {
        guard let client, isAuthenticated, isAdmin else {
            throw SyncError.adminRequired
        }
        let normalized = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !normalized.isEmpty else { return }
        try await Self.deleteProGrant(client: client, email: normalized)
        try await loadProGrants()
    }

    // MARK: - Automatic Cloud Database Sync (Habits & Logs)

    /// Upsert a single habit to Supabase.
    func syncHabit(_ habit: CloudHabitDTO) async {
        guard let client, let userID = await currentUserID() else { return }
        try? await ensureUser()

        let scheduleString = habit.scheduleDays.isEmpty
            ? "0,1,2,3,4,5,6"
            : habit.scheduleDays.map(String.init).joined(separator: ",")

        let payload = HabitRowPayload(
            id: habit.id,
            user_id: userID,
            title: habit.title,
            type: habit.typeRaw,
            schedule_days: scheduleString,
            reminder_hour: habit.reminderHour,
            reminder_minute: habit.reminderMinute,
            reminder_times: habit.reminderTimes.isEmpty ? nil : habit.reminderTimes.joined(separator: ","),
            sort_order: habit.sortOrder,
            is_archived: habit.isArchived,
            updated_at: Self.iso8601TimestampString(for: .now)
        )

        try? await Self.upsertRow(client: client, table: "habits", payload: payload, onConflict: "id")
        lastSyncDate = .now
    }

    /// Upsert user preferences to Supabase.
    func syncUserPreferences() async {
        guard let client, let userID = await currentUserID() else { return }
        try? await ensureUser()

        let defaults = UserDefaults.standard
        let payload = UserPreferencesRowPayload(
            user_id: userID,
            week_start_day: defaults.string(forKey: "weekStartDay") ?? "Monday",
            default_habit_type: defaults.string(forKey: "defaultHabitType") ?? "build",
            haptics_enabled: defaults.object(forKey: "hapticsEnabled") as? Bool ?? true,
            daily_reminder_enabled: defaults.bool(forKey: "dailyReminderEnabled"),
            daily_reminder_hour: defaults.object(forKey: "dailyReminderHour") as? Int ?? 9,
            daily_reminder_minute: defaults.object(forKey: "dailyReminderMinute") as? Int ?? 0,
            updated_at: Self.iso8601TimestampString(for: .now)
        )

        try? await Self.upsertRow(client: client, table: "user_preferences", payload: payload, onConflict: "user_id")
        lastSyncDate = .now
    }

    /// Delete a habit from Supabase (cascades logs).
    func deleteHabit(id: UUID) async {
        guard let client, let userID = await currentUserID() else { return }
        try? await Self.deleteHabitRow(client: client, id: id.uuidString, userID: userID.uuidString)
        lastSyncDate = .now
    }

    /// Upsert a single habit log to Supabase.
    func syncHabitLog(_ log: CloudHabitLogDTO) async {
        guard let client, let userID = await currentUserID() else { return }
        try? await ensureUser()

        let payload = HabitLogRowPayload(
            id: log.id,
            user_id: userID,
            habit_id: log.habitId,
            date: Self.iso8601DateString(for: log.date),
            is_completed: log.isCompleted,
            is_slip: log.isSlip,
            updated_at: Self.iso8601TimestampString(for: .now)
        )

        try? await Self.upsertRow(client: client, table: "habit_logs", payload: payload, onConflict: "habit_id,date")
        lastSyncDate = .now
    }

    /// Delete all habits, logs, preferences, moods, and daily stats for the current user in Supabase.
    func resetCloudData() async {
        guard let client, let userID = await currentUserID() else { return }
        let uid = userID.uuidString
        for table in ["habit_logs", "habits", "daily_stats", "daily_moods", "user_preferences"] {
            try? await Self.deleteRowsForUser(client: client, table: table, userID: uid)
        }
        lastSyncDate = .now
    }

    /// Bidirectional sync: ensures session, pulls remote habits/logs into SwiftData, and pushes local items up.
    func syncWithLocalStore(modelContext: ModelContext) async {
        guard isConfigured, let client else { return }
        guard await ensureSession(), let userID = await currentUserID() else { return }

        isSyncing = true
        defer { isSyncing = false }

        let uid = userID.uuidString
        let remoteHabits: [HabitRowPayload] = (try? await Self.selectUserRows(client: client, table: "habits", userID: uid)) ?? []
        let remoteLogs: [HabitLogRowPayload] = (try? await Self.selectUserRows(client: client, table: "habit_logs", userID: uid)) ?? []

        let localHabits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        var localHabitById = Dictionary(uniqueKeysWithValues: localHabits.map { ($0.id, $0) })

        for remote in remoteHabits {
            let parsedTimes = HabitReminderTime.parseList(
                storage: remote.reminder_times,
                fallbackHour: remote.reminder_hour,
                fallbackMinute: remote.reminder_minute
            )
            if let existing = localHabitById[remote.id] {
                existing.title = remote.title
                existing.typeRawValue = remote.type
                existing.scheduleDays = Self.parseScheduleDays(remote.schedule_days)
                existing.reminderTimes = parsedTimes
                existing.sortOrder = remote.sort_order
                existing.isArchived = remote.is_archived
            } else {
                let inserted = Habit(
                    id: remote.id,
                    title: remote.title,
                    type: HabitType(rawValue: remote.type) ?? .build,
                    scheduleDays: Self.parseScheduleDays(remote.schedule_days),
                    reminderTime: parsedTimes.first?.date,
                    reminderTimes: parsedTimes,
                    isArchived: remote.is_archived,
                    sortOrder: remote.sort_order
                )
                modelContext.insert(inserted)
                localHabitById[remote.id] = inserted
            }
        }

        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd"
        dateFormatter.timeZone = .current

        for remoteLog in remoteLogs {
            guard let habit = localHabitById[remoteLog.habit_id],
                  let parsedDate = dateFormatter.date(from: remoteLog.date) else { continue }
            let day = Calendar.current.startOfDay(for: parsedDate)
            if let existingLog = habit.logs.first(where: { Calendar.current.isDate($0.date, inSameDayAs: day) }) {
                existingLog.isCompleted = remoteLog.is_completed
                existingLog.isSlip = remoteLog.is_slip
            } else {
                let newLog = HabitLog(
                    id: remoteLog.id,
                    date: day,
                    isCompleted: remoteLog.is_completed,
                    isSlip: remoteLog.is_slip,
                    habit: habit
                )
                modelContext.insert(newLog)
            }
        }

        try? modelContext.save()

        // Push any local-only habits and logs up to Supabase
        let remoteHabitIDs = Set(remoteHabits.map(\.id))
        let remoteLogKeys = Set(remoteLogs.map { "\($0.habit_id.uuidString)_\($0.date)" })
        let calendar = Calendar.current

        let allLocalHabits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        for habit in allLocalHabits {
            if !remoteHabitIDs.contains(habit.id) {
                let slots = habit.reminderTimes
                await syncHabit(CloudHabitDTO(
                    id: habit.id,
                    title: habit.title,
                    typeRaw: habit.typeRawValue,
                    scheduleDays: habit.scheduleDays,
                    reminderHour: slots.first?.hour,
                    reminderMinute: slots.first?.minute,
                    reminderTimes: slots.map(\.storageKey),
                    sortOrder: habit.sortOrder,
                    isArchived: habit.isArchived
                ))
            }
            for log in habit.logs {
                let key = "\(habit.id.uuidString)_\(Self.iso8601DateString(for: log.date))"
                if !remoteLogKeys.contains(key) {
                    await syncHabitLog(CloudHabitLogDTO(
                        id: log.id,
                        habitId: habit.id,
                        date: log.date,
                        isCompleted: log.isCompleted,
                        isSlip: log.isSlip
                    ))
                }
            }
        }

        await syncUserPreferences()
        LocalJSONStore.save(modelContext: modelContext)
        lastSyncDate = .now
    }

    // MARK: - Sync Daily Stats

    /// Upsert today's aggregate stats. NEVER sends habit names — only anonymized counts.
    func syncDailyStats(
        completedCount: Int = 0,
        scheduledCount: Int = 0,
        completionRate: Double = 0.0,
        activeStreak: Int = 0
    ) async throws {
        guard let client else { return }
        try await ensureUser()

        guard let userID = await currentUserID() else { return }

        isSyncing = true
        defer { isSyncing = false }

        let today = Self.iso8601DateString(for: .now)

        let payload = DailyStatsRowPayload(
            user_id: userID.uuidString,
            date: today,
            completed_count: completedCount,
            scheduled_count: scheduledCount,
            completion_rate: completionRate,
            active_streak: activeStreak,
            updated_at: Self.iso8601TimestampString(for: .now)
        )

        try await Self.upsertRow(client: client, table: "daily_stats", payload: payload, onConflict: "user_id,date")

        lastSyncDate = .now
    }

    // MARK: - Fetch Friends

    /// Fetch aggregated friend stats for the given timeframe.
    func fetchFriends(timeframe: Timeframe) async throws -> [FriendStats] {
        guard let client else { return [] }
        try? await ensureUser()

        guard let userID = await currentUserID() else { return [] }

        isSyncing = true
        defer { isSyncing = false }

        let (startDate, endDate) = Self.dateRange(for: timeframe)
        let uid = userID.uuidString

        let result = try await Self.fetchFriendsRemote(
            client: client,
            userID: uid,
            startDate: startDate,
            endDate: endDate
        )

        friends = result
        return result
    }

    // MARK: - Add Friend

    /// Add a friend connection by their 6-character friend code.
    func addFriend(code: String) async throws {
        guard let client else { return }
        try await ensureUser()

        guard let userID = await currentUserID() else { return }

        let normalized = code.uppercased().trimmingCharacters(in: .whitespaces)
        guard let friendID = try await Self.lookupFriendID(client: client, code: normalized) else {
            throw SyncError.friendNotFound
        }

        guard friendID != userID else {
            throw SyncError.cannotAddSelf
        }

        let (a, b) = userID.uuidString < friendID.uuidString ? (userID, friendID) : (friendID, userID)

        let payload = FriendConnectionRowPayload(
            user_id_a: a.uuidString,
            user_id_b: b.uuidString
        )

        try await Self.upsertRow(client: client, table: "friend_connections", payload: payload, onConflict: "user_id_a,user_id_b")
    }

    /// Upsert or delete a daily mood emoji for the authenticated user.
    func syncMood(dateString: String, emoji: String?) async {
        guard let client, let userID = await currentUserID() else { return }
        try? await ensureUser()
        if let emoji, !emoji.isEmpty {
            let payload = DailyMoodRowPayload(
                user_id: userID,
                date: dateString,
                mood: emoji,
                updated_at: Self.iso8601TimestampString(for: .now)
            )
            try? await Self.upsertRow(client: client, table: "daily_moods", payload: payload, onConflict: "user_id,date")
        } else {
            try? await Self.deleteDailyMoodRow(client: client, userID: userID.uuidString, dateString: dateString)
        }
    }

    // MARK: - Nonisolated Postgrest Helpers (Swift 6 Sendable Safety)

    private nonisolated static func upsertRow<T: Encodable & Sendable>(
        client: SupabaseClient,
        table: String,
        payload: T,
        onConflict: String
    ) async throws {
        _ = try await client.from(table)
            .upsert(payload, onConflict: onConflict)
            .execute()
    }

    private nonisolated static func updateProfilePro<T: Encodable & Sendable>(
        client: SupabaseClient,
        userID: String,
        payload: T
    ) async throws {
        _ = try await client.from("profiles")
            .update(payload)
            .eq("id", value: userID)
            .execute()
    }

    private nonisolated static func selectRowsById<Row: Decodable & Sendable>(
        client: SupabaseClient,
        table: String,
        id: String
    ) async throws -> [Row] {
        let rows: [Row] = try await client.from(table)
            .select()
            .eq("id", value: id)
            .limit(1)
            .execute()
            .value
        return rows
    }

    private nonisolated static func selectProGrantForEmail(
        client: SupabaseClient,
        email: String
    ) async throws -> [ProGrantRow] {
        let rows: [ProGrantRow] = try await client.from("pro_grants")
            .select()
            .eq("email", value: email)
            .limit(1)
            .execute()
            .value
        return rows
    }

    private nonisolated static func selectAllProGrants(
        client: SupabaseClient
    ) async throws -> [ProGrantRow] {
        let rows: [ProGrantRow] = try await client.from("pro_grants")
            .select()
            .order("granted_at", ascending: false)
            .execute()
            .value
        return rows
    }

    private nonisolated static func deleteProGrant(
        client: SupabaseClient,
        email: String
    ) async throws {
        _ = try await client.from("pro_grants")
            .delete()
            .eq("email", value: email)
            .execute()
    }

    private nonisolated static func deleteHabitRow(
        client: SupabaseClient,
        id: String,
        userID: String
    ) async throws {
        _ = try await client.from("habits")
            .delete()
            .eq("id", value: id)
            .eq("user_id", value: userID)
            .execute()
    }

    private nonisolated static func deleteDailyMoodRow(
        client: SupabaseClient,
        userID: String,
        dateString: String
    ) async throws {
        _ = try await client.from("daily_moods")
            .delete()
            .eq("user_id", value: userID)
            .eq("date", value: dateString)
            .execute()
    }

    private nonisolated static func deleteRowsForUser(
        client: SupabaseClient,
        table: String,
        userID: String
    ) async throws {
        _ = try await client.from(table)
            .delete()
            .eq("user_id", value: userID)
            .execute()
    }

    private nonisolated static func selectUserRows<Row: Decodable & Sendable>(
        client: SupabaseClient,
        table: String,
        userID: String
    ) async throws -> [Row] {
        let rows: [Row] = try await client.from(table)
            .select()
            .eq("user_id", value: userID)
            .execute()
            .value
        return rows
    }

    private nonisolated static func lookupFriendID(
        client: SupabaseClient,
        code: String
    ) async throws -> UUID? {
        if let rpcUUID: UUID? = try? await client
            .rpc("lookup_friend_by_code", params: ["target_code": code])
            .execute()
            .value,
           let resolved = rpcUUID {
            return resolved
        }

        struct ProfileLookup: Decodable, Sendable {
            let id: UUID
        }

        let profiles: [ProfileLookup] = try await client.from("profiles")
            .select("id")
            .eq("friend_code", value: code)
            .limit(1)
            .execute()
            .value
        return profiles.first?.id
    }

    private nonisolated static func fetchFriendsRemote(
        client: SupabaseClient,
        userID: String,
        startDate: String,
        endDate: String
    ) async throws -> [FriendStats] {
        struct ConnectionRow: Decodable, Sendable {
            let user_id_a: UUID
            let user_id_b: UUID
        }

        let connectionsA: [ConnectionRow] = try await client.from("friend_connections")
            .select("user_id_a, user_id_b")
            .eq("user_id_a", value: userID)
            .execute()
            .value

        let connectionsB: [ConnectionRow] = try await client.from("friend_connections")
            .select("user_id_a, user_id_b")
            .eq("user_id_b", value: userID)
            .execute()
            .value

        var friendIDs: [UUID] = []
        for c in connectionsA { if !friendIDs.contains(c.user_id_b) { friendIDs.append(c.user_id_b) } }
        for c in connectionsB { if !friendIDs.contains(c.user_id_a) { friendIDs.append(c.user_id_a) } }

        guard !friendIDs.isEmpty else {
            return []
        }

        let friendIDStrings = friendIDs.map(\.uuidString)

        struct StatsRow: Decodable, Sendable {
            let user_id: UUID
            let completed_count: Int
            let scheduled_count: Int
            let completion_rate: Double
            let active_streak: Int
        }

        let stats: [StatsRow] = try await client.from("daily_stats")
            .select("user_id, completed_count, scheduled_count, completion_rate, active_streak")
            .in("user_id", values: friendIDStrings)
            .gte("date", value: startDate)
            .lte("date", value: endDate)
            .execute()
            .value

        struct ProfileRow: Decodable, Sendable {
            let id: UUID
            let display_name: String
        }

        let profiles: [ProfileRow] = (try? await client.from("profiles")
            .select("id, display_name")
            .in("id", values: friendIDStrings)
            .execute()
            .value) ?? []

        let profileMap = Dictionary(uniqueKeysWithValues: profiles.map { ($0.id, $0.display_name) })

        var aggregated: [UUID: (totalCompleted: Int, totalScheduled: Int, maxStreak: Int)] = [:]
        for s in stats {
            var agg = aggregated[s.user_id] ?? (0, 0, 0)
            agg.totalCompleted += s.completed_count
            agg.totalScheduled += s.scheduled_count
            agg.maxStreak = max(agg.maxStreak, s.active_streak)
            aggregated[s.user_id] = agg
        }

        return friendIDs.compactMap { fid in
            let name = profileMap[fid] ?? "Friend"
            let agg = aggregated[fid] ?? (0, 0, 0)
            let rate = agg.totalScheduled > 0
                ? Double(agg.totalCompleted) / Double(agg.totalScheduled)
                : 0.0
            return FriendStats(
                id: fid,
                displayName: name,
                avatarInitials: initials(from: name),
                completionRate: rate,
                totalCompletions: agg.totalCompleted,
                currentStreak: agg.maxStreak
            )
        }.sorted { $0.completionRate > $1.completionRate }
    }

    // MARK: - Errors

    enum SyncError: LocalizedError, Sendable {
        case friendNotFound
        case cannotAddSelf
        case adminRequired
        case invalidEmail

        var errorDescription: String? {
            switch self {
            case .friendNotFound: "No user found with that friend code."
            case .cannotAddSelf: "You can't add yourself as a friend."
            case .adminRequired: "Only admin accounts can manage Pro grants."
            case .invalidEmail: "Please enter a valid email address."
            }
        }
    }

    // MARK: - Helpers

    private nonisolated static func isExpiredTimestamp(_ isoString: String?) -> Bool {
        guard let isoString, !isoString.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return false
        }
        let fractional = ISO8601DateFormatter()
        fractional.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        if let date = fractional.date(from: isoString) {
            return date <= Date()
        }
        let plain = ISO8601DateFormatter()
        plain.formatOptions = [.withInternetDateTime]
        if let date = plain.date(from: isoString) {
            return date <= Date()
        }
        return false
    }

    private static func reminderDate(hour: Int?, minute: Int?) -> Date? {
        guard let hour, let minute else { return nil }
        var components = DateComponents()
        components.hour = hour
        components.minute = minute
        return Calendar.current.date(from: components)
    }

    private static func parseScheduleDays(_ value: String) -> [Int] {
        let parsed = value
            .split(separator: ",")
            .compactMap { Int($0.trimmingCharacters(in: .whitespaces)) }
            .sorted()
        return parsed.count == 7 ? [] : parsed
    }

    private nonisolated static func initials(from name: String) -> String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return String(parts[0].prefix(1) + parts[1].prefix(1)).uppercased()
        }
        return String(name.prefix(2)).uppercased()
    }

    private static func iso8601DateString(for date: Date) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.timeZone = .current
        return formatter.string(from: date)
    }

    private static func iso8601TimestampString(for date: Date) -> String {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter.string(from: date)
    }

    private static func dateRange(for timeframe: Timeframe) -> (String, String) {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.timeZone = .current

        let end = formatter.string(from: today)

        switch timeframe {
        case .today:
            return (end, end)
        case .thisWeek:
            let startOfWeek = calendar.dateInterval(of: .weekOfYear, for: today)?.start ?? today
            return (formatter.string(from: startOfWeek), end)
        case .thisMonth:
            let startOfMonth = calendar.dateInterval(of: .month, for: today)?.start ?? today
            return (formatter.string(from: startOfMonth), end)
        }
    }
}
