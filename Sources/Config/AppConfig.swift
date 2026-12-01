import Foundation

/// Central application configuration for backend, ads, and subscription services.
/// Defaults use Google Mobile Ads test unit IDs so builds work safely out of the box;
/// replace with your production AdMob IDs (or inject via CI secrets) before store release.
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

    /// Top & bottom small banner ad unit ID (defaults to Google test banner ID)
    public static let iosBannerAdUnitID: String = "ca-app-pub-3940256099942544/2934735716"

    /// 5-second skippable ad unit ID for adding 1 habit (defaults to Google test interstitial ID)
    public static let iosInterstitialAdUnitID: String = "ca-app-pub-3940256099942544/4411468910"

    /// 30-second unskippable rewarded ad unit ID for unlocking 3 ad-free habits (defaults to Google test rewarded ID)
    public static let iosRewardedAdUnitID: String = "ca-app-pub-3940256099942544/1712485313"

    // MARK: - StoreKit Subscription Product IDs

    public static let proMonthlyProductID: String = "habittracker_pro_monthly"
    public static let proYearlyProductID: String = "habittracker_pro_yearly"
}
