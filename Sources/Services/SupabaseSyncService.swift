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
    let details: HabitDetails
    let createdAt: Date

    init(
        id: UUID,
        title: String,
        typeRaw: String,
        scheduleDays: [Int],
        reminderHour: Int? = nil,
        reminderMinute: Int? = nil,
        reminderTimes: [String] = [],
        sortOrder: Int,
        isArchived: Bool,
        details: HabitDetails,
        createdAt: Date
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
        self.details = details
        self.createdAt = createdAt
    }

    @MainActor
    init(_ habit: Habit) {
        let slots = habit.reminderTimes
        self.init(
            id: habit.id,
            title: habit.title,
            typeRaw: habit.typeRawValue,
            scheduleDays: habit.scheduleDays,
            reminderHour: slots.first?.hour,
            reminderMinute: slots.first?.minute,
            reminderTimes: slots.map(\.storageKey),
            sortOrder: habit.sortOrder,
            isArchived: habit.isArchived,
            details: HabitDetails(habit),
            createdAt: habit.createdAt
        )
    }
}

struct CloudHabitLogDTO: Sendable {
    let id: UUID
    let habitId: UUID
    let date: Date
    let isCompleted: Bool
    let isSlip: Bool
    let isSkipped: Bool
    let progressValue: Int
    let memo: String

    @MainActor
    init(_ log: HabitLog, habitId: UUID) {
        id = log.id
        self.habitId = habitId
        date = log.date
        isCompleted = log.isCompleted
        isSlip = log.isSlip
        isSkipped = log.isSkipped
        progressValue = log.progressValue
        memo = log.memo
    }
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
    let created_at: String?
    /// Left out of the request when nil, for databases without this column.
    var details: HabitDetails?

    enum CodingKeys: String, CodingKey {
        case id, user_id, title, type, schedule_days, reminder_hour, reminder_minute, reminder_times
        case sort_order, is_archived, updated_at, created_at, details
    }

    /// Writes explicit nulls, so turning a reminder off also clears it in the cloud.
    func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encode(id, forKey: .id)
        try container.encode(user_id, forKey: .user_id)
        try container.encode(title, forKey: .title)
        try container.encode(type, forKey: .type)
        try container.encode(schedule_days, forKey: .schedule_days)
        try container.encode(reminder_hour, forKey: .reminder_hour)
        try container.encode(reminder_minute, forKey: .reminder_minute)
        try container.encode(reminder_times, forKey: .reminder_times)
        try container.encode(sort_order, forKey: .sort_order)
        try container.encode(is_archived, forKey: .is_archived)
        try container.encode(updated_at, forKey: .updated_at)
        try container.encodeIfPresent(created_at, forKey: .created_at)
        try container.encodeIfPresent(details, forKey: .details)
    }
}

private struct HabitLogRowPayload: Codable, Sendable {
    let id: UUID
    let user_id: UUID
    let habit_id: UUID
    let date: String
    let is_completed: Bool
    let is_slip: Bool
    let updated_at: String
    /// Left out of the request when nil, for databases without these columns.
    var is_skipped: Bool?
    var progress_value: Int?
    var memo: String?
}

private struct DeletedHabitRow: Decodable, Sendable {
    let habit_id: UUID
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
        // The friend code and unsent changes belong to the account that is leaving
        self.friendCode = ""
        self.friends = []
        for key in ["friendCode", Self.profileOwnerKey, Self.pendingKey, Self.detailsOwnerKey] {
            UserDefaults.standard.removeObject(forKey: key)
        }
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

        try await adoptCloudProfile(client: client, userID: userID)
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

    /// Uses the friend code already stored for this account, so signing in on a second device
    /// does not replace the code friends already have.
    private func adoptCloudProfile(client: SupabaseClient, userID: UUID) async throws {
        let defaults = UserDefaults.standard
        guard defaults.string(forKey: Self.profileOwnerKey) != userID.uuidString else { return }
        if let profile = try await Self.selectOwnProfile(client: client, userID: userID.uuidString) {
            if !profile.friend_code.isEmpty {
                friendCode = profile.friend_code
                defaults.set(friendCode, forKey: "friendCode")
            }
            if !profile.display_name.isEmpty {
                displayName = profile.display_name
                defaults.set(displayName, forKey: "displayName")
            }
        }
        defaults.set(userID.uuidString, forKey: Self.profileOwnerKey)
    }

    // MARK: - Unsent local changes
    // Changes that have not reached the cloud yet, so the next sync pushes them instead of
    // overwriting them with older cloud rows.

    private static let pendingKey = "pendingSyncKeys"
    private static let profileOwnerKey = "profileOwnerID"
    private static let detailsOwnerKey = "detailsSyncedOwnerID"
    private nonisolated static let unknownColumn = "PGRST204"
    private nonisolated static let unknownTable = ["PGRST205", "42P01"] // depends on the PostgREST version
    private var pendingVersions: [String: Int] = [:]
    /// Edits made while a sync is running; the rows it has already downloaded are older.
    private var editedDuringSync: Set<String> = []
    private var lastSyncAttempt: Date?

    private var pendingKeys: Set<String> {
        get { Set(UserDefaults.standard.stringArray(forKey: Self.pendingKey) ?? []) }
        set { UserDefaults.standard.set(Array(newValue), forKey: Self.pendingKey) }
    }

    private static func logKey(habitID: UUID, date: String) -> String {
        "log:\(habitID.uuidString):\(date)"
    }

    /// After an import the backup's habits win over the cloud's, also over earlier deletions.
    func markAllHabitsEdited(modelContext: ModelContext) {
        guard isConfigured, isAuthenticated else { return }
        let habits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        pendingKeys.formUnion(habits.map { "habit:\($0.id.uuidString)" })
    }

    private func trackPending(_ key: String, push: () async throws -> Void) async {
        guard isConfigured, isAuthenticated else { return }
        let version = (pendingVersions[key] ?? 0) + 1
        pendingVersions[key] = version
        pendingKeys.insert(key)
        editedDuringSync.insert(key)
        do {
            try await push()
            // A newer edit of the same item may have started meanwhile; leave it to that one
            if pendingVersions[key] == version { pendingKeys.remove(key) }
            lastSyncDate = .now
        } catch {
            // Stays pending and is retried by the next full sync
        }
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

    /// Other admin accounts get Pro, but only the owner can give it away.
    var canGivePro: Bool {
        isAuthenticated && isAdmin && AppConfig.isOwnerEmail(currentUserEmail)
    }

    /// Load all complimentary Pro grants (owner only).
    func loadProGrants() async throws {
        guard let client, canGivePro else { return }
        let rows = try await Self.selectAllProGrants(client: client)
        self.proGrants = rows
    }

    /// Grant complimentary lifetime Pro to an email address (owner only).
    func grantPro(toEmail email: String, note: String? = nil) async throws {
        guard let client, canGivePro else {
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

    /// Revoke complimentary Pro from an email address (owner only).
    func revokePro(forEmail email: String) async throws {
        guard let client, canGivePro else {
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
        await trackPending("habit:\(habit.id.uuidString)") { try await pushHabit(habit) }
    }

    private func pushHabit(_ habit: CloudHabitDTO) async throws {
        guard let client, let userID = await currentUserID() else { throw SyncError.notSignedIn }
        try? await ensureUser()

        let scheduleString = habit.scheduleDays.isEmpty
            ? "0,1,2,3,4,5,6"
            : habit.scheduleDays.map(String.init).joined(separator: ",")

        var payload = HabitRowPayload(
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
            updated_at: Self.iso8601TimestampString(for: .now),
            created_at: Self.iso8601TimestampString(for: habit.createdAt),
            details: habit.details
        )

        do {
            try await Self.upsertRow(client: client, table: "habits", payload: payload, onConflict: "id")
        } catch let error as PostgrestError where error.code == Self.unknownColumn {
            // The latest schema.sql hasn't been run yet; basic sync keeps working without the details
            payload.details = nil
            try await Self.upsertRow(client: client, table: "habits", payload: payload, onConflict: "id")
        }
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
        await trackPending("delete:\(id.uuidString)") {
            guard let client, let userID = await currentUserID() else { throw SyncError.notSignedIn }
            try await Self.deleteHabitRow(client: client, id: id.uuidString, userID: userID.uuidString)
        }
    }

    /// Upsert a single habit log to Supabase.
    func syncHabitLog(_ log: CloudHabitLogDTO) async {
        let key = Self.logKey(habitID: log.habitId, date: DayKey.string(from: log.date))
        await trackPending(key) { try await pushHabitLog(log) }
    }

    private func pushHabitLog(_ log: CloudHabitLogDTO) async throws {
        guard let client, let userID = await currentUserID() else { throw SyncError.notSignedIn }
        try? await ensureUser()

        var payload = HabitLogRowPayload(
            id: log.id,
            user_id: userID,
            habit_id: log.habitId,
            date: DayKey.string(from: log.date),
            is_completed: log.isCompleted,
            is_slip: log.isSlip,
            updated_at: Self.iso8601TimestampString(for: .now),
            is_skipped: log.isSkipped,
            progress_value: log.progressValue,
            memo: log.memo
        )

        do {
            try await Self.upsertRow(client: client, table: "habit_logs", payload: payload, onConflict: "habit_id,date")
        } catch let error as PostgrestError where error.code == Self.unknownColumn {
            payload.is_skipped = nil
            payload.progress_value = nil
            payload.memo = nil
            try await Self.upsertRow(client: client, table: "habit_logs", payload: payload, onConflict: "habit_id,date")
        }
    }

    /// Delete all habits, logs, preferences, moods, and daily stats for the current user in Supabase.
    func resetCloudData() async {
        guard let client, let userID = await currentUserID() else { return }
        pendingKeys = []
        let uid = userID.uuidString
        for table in ["habit_logs", "habits", "daily_stats", "daily_moods", "user_preferences"] {
            try? await Self.deleteRowsForUser(client: client, table: table, userID: uid)
        }
        lastSyncDate = .now
    }

    /// Picks up other devices' changes when the app comes back to the front.
    func syncOnReturn(modelContext: ModelContext, removingDeleted: Bool) async {
        // Without an earlier attempt the launch sync hasn't run yet and will do the work
        guard isAuthenticated, let last = lastSyncAttempt, Date.now.timeIntervalSince(last) >= 15 else { return }
        await syncWithLocalStore(modelContext: modelContext, removingDeleted: removingDeleted)
    }

    /// Two-way sync: cloud rows are merged into the local models, then everything the cloud is
    /// missing is uploaded. Reminder sounds stay on the device. Pass `removingDeleted: false` while
    /// a sheet may be showing a habit; habits deleted elsewhere are then removed by the next sync.
    func syncWithLocalStore(modelContext: ModelContext, removingDeleted: Bool = true) async {
        while isSyncing {
            try? await Task.sleep(for: .milliseconds(100))
            if Task.isCancelled { return }
        }
        guard isConfigured, let client else { return }
        isSyncing = true
        defer { isSyncing = false }
        lastSyncAttempt = .now
        guard await ensureSession(), let userID = await currentUserID() else { return }
        editedDuringSync = []

        let uid = userID.uuidString
        let deletedIDs: Set<UUID>? // nil: the database doesn't track deletions and details yet
        let remoteHabits: [HabitRowPayload]
        let remoteLogs: [HabitLogRowPayload]
        do {
            // Load everything first: a failed request must not look like an empty cloud
            remoteHabits = try await Self.selectUserRows(client: client, table: "habits", userID: uid)
            remoteLogs = try await Self.selectUserRows(client: client, table: "habit_logs", userID: uid)
            deletedIDs = try await Self.selectDeletedHabitIDs(client: client, userID: uid)
        } catch {
            return
        }
        let storesDetails = deletedIDs != nil
        let firstDetailSync = UserDefaults.standard.string(forKey: Self.detailsOwnerKey) != uid
        var incompleteInCloud: Set<String> = []

        for key in pendingKeys where key.hasPrefix("delete:") {
            if let id = UUID(uuidString: String(key.dropFirst("delete:".count))) {
                await deleteHabit(id: id)
            }
        }

        // Nothing below waits until the merge is saved, so no edit can slip in between
        let pending = pendingKeys.union(editedDuringSync)
        let removedIDs = (deletedIDs ?? []).filter { !pending.contains("habit:\($0.uuidString)") }
        let localHabits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        var habitsByID = Dictionary(uniqueKeysWithValues: localHabits.map { ($0.id, $0) })

        for id in removedIDs {
            guard let habit = habitsByID.removeValue(forKey: id), removingDeleted else { continue }
            ReminderManager.removeNotifications(for: id)
            modelContext.delete(habit)
            pendingKeys = pendingKeys.filter { !$0.hasPrefix("log:\(id.uuidString):") }
        }

        for remote in remoteHabits
        where !pending.contains("delete:\(remote.id.uuidString)") && !removedIDs.contains(remote.id) {
            if pending.contains("habit:\(remote.id.uuidString)"), habitsByID[remote.id] != nil { continue }
            let createdAt = remote.created_at.flatMap(DayKey.timestamp(from:))
            let habit: Habit
            if let existing = habitsByID[remote.id] {
                habit = existing
            } else {
                habit = Habit(
                    id: remote.id,
                    title: remote.title,
                    createdAt: createdAt ?? .now
                )
                modelContext.insert(habit)
                habitsByID[remote.id] = habit
            }
            habit.title = remote.title
            habit.typeRawValue = remote.type
            habit.scheduleDays = Self.parseScheduleDays(remote.schedule_days)
            if CloudMerge.mergeDetails(
                remote.details,
                cloudCreatedAt: createdAt,
                into: habit,
                firstDetailSync: firstDetailSync
            ) {
                incompleteInCloud.insert("habit:\(remote.id.uuidString)")
            }
            habit.reminderTimes = HabitReminderTime.parseList(
                storage: remote.reminder_times,
                fallbackHour: remote.reminder_hour,
                fallbackMinute: remote.reminder_minute
            )
            habit.sortOrder = remote.sort_order
            habit.isArchived = remote.is_archived
        }

        for remote in remoteLogs {
            let key = Self.logKey(habitID: remote.habit_id, date: remote.date)
            guard !pending.contains(key),
                  let habit = habitsByID[remote.habit_id],
                  let day = DayKey.date(from: remote.date) else { continue }
            let log: HabitLog
            if let existing = habit.logs.first(where: { Calendar.current.isDate($0.date, inSameDayAs: day) }) {
                log = existing
            } else {
                log = HabitLog(id: remote.id, date: day, habit: habit)
                modelContext.insert(log)
            }
            if CloudMerge.mergeLog(
                completed: remote.is_completed,
                slipped: remote.is_slip,
                skipped: remote.is_skipped,
                progress: remote.progress_value,
                memo: remote.memo,
                into: log,
                target: habit.targetValue,
                firstDetailSync: firstDetailSync
            ) {
                incompleteInCloud.insert(key)
            }
        }

        try? modelContext.save()

        // Push local-only, unsent and incomplete rows
        let toPush = storesDetails ? pending.union(incompleteInCloud) : pending
        let remoteHabitIDs = Set(remoteHabits.map(\.id))
        let remoteLogKeys = Set(remoteLogs.map { Self.logKey(habitID: $0.habit_id, date: $0.date) })
        let habits = (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? []
        // Copied up front: a habit can be deleted on screen while the uploads run
        var habitUploads: [CloudHabitDTO] = []
        var logUploads: [CloudHabitLogDTO] = []
        for habit in habits where !removedIDs.contains(habit.id) {
            if !remoteHabitIDs.contains(habit.id) || toPush.contains("habit:\(habit.id.uuidString)") {
                habitUploads.append(CloudHabitDTO(habit))
            }
            for log in habit.logs {
                let key = Self.logKey(habitID: habit.id, date: DayKey.string(from: log.date))
                if !remoteLogKeys.contains(key) || toPush.contains(key) {
                    logUploads.append(CloudHabitLogDTO(log, habitId: habit.id))
                }
            }
        }
        // Edits made meanwhile are uploaded on their own and are newer than these copies
        editedDuringSync = []
        for habit in habitUploads {
            let key = "habit:\(habit.id.uuidString)"
            if editedDuringSync.contains(key)
                || editedDuringSync.contains("delete:\(habit.id.uuidString)") { continue }
            await syncHabit(habit)
        }
        for log in logUploads {
            let key = Self.logKey(habitID: log.habitId, date: DayKey.string(from: log.date))
            if editedDuringSync.contains(key)
                || editedDuringSync.contains("delete:\(log.habitId.uuidString)") { continue }
            await syncHabitLog(log)
        }
        // Rows that failed to upload above are pending, so the next sync won't replace them
        if storesDetails, isAuthenticated { UserDefaults.standard.set(uid, forKey: Self.detailsOwnerKey) }

        await syncUserPreferences()
        LocalJSONStore.save(modelContext: modelContext)
        await syncTodayStats(habits: (try? modelContext.fetch(FetchDescriptor<Habit>())) ?? [])
        lastSyncDate = .now
    }

    // MARK: - Sync Daily Stats

    /// Publishes today's totals for the friends leaderboard. Never includes habit names.
    func syncTodayStats(habits: [Habit]) async {
        guard isConfigured, isAuthenticated else { return }
        let active = habits.filter { !$0.isArchived }
        let days = active.map { HabitDayEvaluator($0) }
        let tally = CompletionTally(days, on: [.now])
        let streak = days.map { StreakCalculator.currentStreak($0, asOf: .now) }.max() ?? 0
        try? await syncDailyStats(
            completedCount: tally.done,
            scheduledCount: tally.scheduled,
            completionRate: tally.rate,
            activeStreak: streak
        )
    }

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

        let today = DayKey.string(from: .now)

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
        guard let client, let userID = await currentUserID() else { throw SyncError.notSignedIn }
        try await ensureUser()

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

        try await Self.insertRowIfNew(client: client, table: "friend_connections", payload: payload, onConflict: "user_id_a,user_id_b")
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

    /// Leaves an existing row untouched (connections have no update permission).
    private nonisolated static func insertRowIfNew<T: Encodable & Sendable>(
        client: SupabaseClient,
        table: String,
        payload: T,
        onConflict: String
    ) async throws {
        _ = try await client.from(table)
            .upsert(payload, onConflict: onConflict, ignoreDuplicates: true)
            .execute()
    }

    private struct OwnProfileRow: Decodable, Sendable {
        let display_name: String
        let friend_code: String
    }

    private nonisolated static func selectOwnProfile(
        client: SupabaseClient,
        userID: String
    ) async throws -> OwnProfileRow? {
        let rows: [OwnProfileRow] = try await client.from("profiles")
            .select("display_name, friend_code")
            .eq("id", value: userID)
            .limit(1)
            .execute()
            .value
        return rows.first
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

    private nonisolated static func selectDeletedHabitIDs(client: SupabaseClient, userID: String) async throws -> Set<UUID>? {
        do {
            let rows: [DeletedHabitRow] = try await selectUserRows(
                client: client, table: "deleted_habits", userID: userID, orderedBy: "habit_id"
            )
            return Set(rows.map(\.habit_id))
        } catch let error as PostgrestError where unknownTable.contains(error.code ?? "") {
            // Any other failure must stop the sync: deleted habits would be uploaded again
            return nil
        }
    }

    private nonisolated static func selectUserRows<Row: Decodable & Sendable>(
        client: SupabaseClient,
        table: String,
        userID: String,
        orderedBy column: String = "id"
    ) async throws -> [Row] {
        // The API caps each response at 1000 rows
        let pageSize = 1000
        var rows: [Row] = []
        while true {
            let page: [Row] = try await client.from(table)
                .select()
                .eq("user_id", value: userID)
                .order(column, ascending: true)
                .range(from: rows.count, to: rows.count + pageSize - 1)
                .execute()
                .value
            rows += page
            if page.count < pageSize { return rows }
        }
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
            .order("date", ascending: true)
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

        var aggregated: [UUID: (totalCompleted: Int, totalScheduled: Int, streak: Int)] = [:]
        for s in stats {
            var agg = aggregated[s.user_id] ?? (0, 0, 0)
            agg.totalCompleted += s.completed_count
            agg.totalScheduled += s.scheduled_count
            agg.streak = s.active_streak // rows are oldest first, so the latest day wins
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
                currentStreak: agg.streak
            )
        }.sorted { $0.completionRate > $1.completionRate }
    }

    // MARK: - Errors

    enum SyncError: LocalizedError, Sendable {
        case notSignedIn
        case friendNotFound
        case cannotAddSelf
        case adminRequired
        case invalidEmail

        var errorDescription: String? {
            switch self {
            case .notSignedIn: "Sign in to use cloud features."
            case .friendNotFound: "No user found with that friend code."
            case .cannotAddSelf: "You can't add yourself as a friend."
            case .adminRequired: "Only the owner's account can give or remove Pro."
            case .invalidEmail: "Please enter a valid email address."
            }
        }
    }

    // MARK: - Helpers

    private nonisolated static func isExpiredTimestamp(_ isoString: String?) -> Bool {
        guard let isoString, !isoString.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return false
        }
        guard let date = DayKey.timestamp(from: isoString) else { return false }
        return date <= Date()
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

    private static func iso8601TimestampString(for date: Date) -> String {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter.string(from: date)
    }

    private static func dateRange(for timeframe: Timeframe) -> (String, String) {
        let today = Date.now
        let end = DayKey.string(from: today)
        switch timeframe {
        case .today:
            return (end, end)
        case .thisWeek:
            return (DayKey.string(from: DayKey.weekStart(for: today)), end)
        case .thisMonth:
            return (String(end.prefix(8)) + "01", end)
        }
    }
}
