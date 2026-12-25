import Foundation

/// Central application configuration for backend, ads, and subscription services.
/// Production AdMob IDs are configured below (and can be overridden via CI secrets if needed).
public enum AppConfig {
    /// Paste your Supabase Project URL here (e.g. "https://abcdefghijklmnopqrst.supabase.co")
    public static let defaultSupabaseURL: String = ""

    /// Paste your Supabase Anon Public Key here
    public static let defaultSupabaseAnonKey: String = ""

    /// Whether automatic cloud sync is active
    public static var isAutoSyncConfigured: Bool {
        !defaultSupabaseURL.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        !defaultSupabaseAnonKey.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    // MARK: - AdMob Ad Unit IDs (iOS)

    /// Top & bottom small banner ad unit ID
    public static let iosBannerAdUnitID: String = "ca-app-pub-7617908314207374/8627926794"

    /// 5-second skippable ad unit ID for adding 1 habit
    public static let iosInterstitialAdUnitID: String = "ca-app-pub-7617908314207374/1362634115"

    /// 30-second unskippable rewarded ad unit ID for unlocking 3 ad-free habits
    public static let iosRewardedAdUnitID: String = "ca-app-pub-7617908314207374/7725908668"

    // MARK: - StoreKit Subscription Product IDs

    public static let proMonthlyProductID: String = "habittracker_pro_monthly"
    public static let proYearlyProductID: String = "habittracker_pro_yearly"

    // MARK: - Owner

    /// The only account that can see and use "Give someone Pro".
    public static let ownerEmail: String = "owner@example.com"

    public static func isOwnerEmail(_ email: String?) -> Bool {
        email?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() == ownerEmail
    }

    // MARK: - Complimentary VIP Pro Emails

    /// Add emails here (or inject via CI secret PRO_VIP_EMAILS) to grant ad-free Pro to specific accounts.
    public static let complimentaryProEmails: [String] = [ownerEmail]

    public static func isComplimentaryProEmail(_ email: String?) -> Bool {
        guard let normalized = email?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
              !normalized.isEmpty else {
            return false
        }
        return complimentaryProEmails.contains {
            $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() == normalized
        }
    }
}
