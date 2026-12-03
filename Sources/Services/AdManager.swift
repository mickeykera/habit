import Foundation
@preconcurrency import GoogleMobileAds
import Observation
import UIKit

/// Manages AdMob initialization, banner/interstitial/rewarded preloading, and ad-free habit passes.
@MainActor
@Observable
final class AdManager: NSObject, @preconcurrency FullScreenContentDelegate {

    var adFreeHabitCredits: Int = 0

    private var interstitialAd: InterstitialAd?
    private var rewardedAd: RewardedAd?
    private var onAdCompleted: (() -> Void)?
    private var onAdDismissedWithoutReward: (() -> Void)?
    private var pendingRewardEarned: Bool = false
    private var isRewardedPresentation: Bool = false

    private static let creditsKey = "ad_free_habit_credits"

    static var isAdMobConfigured: Bool {
        guard let appID = Bundle.main.object(forInfoDictionaryKey: "GADApplicationIdentifier") as? String else {
            return false
        }
        let trimmed = appID.trimmingCharacters(in: .whitespacesAndNewlines)
        return !trimmed.isEmpty && trimmed.hasPrefix("ca-app-pub-")
    }

    override init() {
        super.init()
        self.adFreeHabitCredits = UserDefaults.standard.integer(forKey: Self.creditsKey)
        guard Self.isAdMobConfigured else { return }
        Task { @MainActor [weak self] in
            _ = await MobileAds.shared.start()
            await self?.preloadInterstitial()
            await self?.preloadRewarded()
        }
    }

    func preloadInterstitial() async {
        guard Self.isAdMobConfigured else { return }
        do {
            let ad = try await InterstitialAd.load(
                with: AppConfig.iosInterstitialAdUnitID,
                request: Request()
            )
            ad.fullScreenContentDelegate = self
            self.interstitialAd = ad
        } catch {
            self.interstitialAd = nil
        }
    }

    func preloadRewarded() async {
        guard Self.isAdMobConfigured else { return }
        do {
            let ad = try await RewardedAd.load(
                with: AppConfig.iosRewardedAdUnitID,
                request: Request()
            )
            ad.fullScreenContentDelegate = self
            self.rewardedAd = ad
        } catch {
            self.rewardedAd = nil
        }
    }

    func consumeHabitCreditIfAvailable() -> Bool {
        guard adFreeHabitCredits > 0 else { return false }
        setCredits(adFreeHabitCredits - 1)
        return true
    }

    func grantThreeHabitPackAfterCurrent() {
        // 1 habit is saved immediately; 2 additional habits remain ad-free (3 total)
        setCredits(adFreeHabitCredits + 2)
    }

    private func setCredits(_ value: Int) {
        let safe = max(0, value)
        adFreeHabitCredits = safe
        UserDefaults.standard.set(safe, forKey: Self.creditsKey)
    }

    func presentInterstitialIfLoaded(onDismiss: @escaping () -> Void) -> Bool {
        guard let ad = interstitialAd, let rootVC = Self.topViewController() else {
            return false
        }
        self.interstitialAd = nil
        self.isRewardedPresentation = false
        self.pendingRewardEarned = false
        self.onAdCompleted = onDismiss
        self.onAdDismissedWithoutReward = nil
        ad.present(from: rootVC)
        return true
    }

    func presentRewardedIfLoaded(
        onRewardEarned: @escaping () -> Void,
        onDismissWithoutReward: @escaping () -> Void
    ) -> Bool {
        guard let ad = rewardedAd, let rootVC = Self.topViewController() else {
            return false
        }
        self.rewardedAd = nil
        self.isRewardedPresentation = true
        self.pendingRewardEarned = false
        self.onAdCompleted = onRewardEarned
        self.onAdDismissedWithoutReward = onDismissWithoutReward
        ad.present(from: rootVC) { [weak self] in
            Task { @MainActor [weak self] in
                self?.pendingRewardEarned = true
            }
        }
        return true
    }

    // MARK: - FullScreenContentDelegate

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        if isRewardedPresentation {
            let earned = pendingRewardEarned
            let complete = onAdCompleted
            let missed = onAdDismissedWithoutReward
            clearCallbacks()
            Task { await preloadRewarded() }
            if earned {
                complete?()
            } else {
                missed?()
            }
        } else {
            let complete = onAdCompleted
            clearCallbacks()
            Task { await preloadInterstitial() }
            complete?()
        }
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        let wasRewarded = isRewardedPresentation
        let missed = onAdDismissedWithoutReward
        let complete = onAdCompleted
        clearCallbacks()
        if wasRewarded {
            Task { await preloadRewarded() }
            missed?()
        } else {
            Task { await preloadInterstitial() }
            complete?()
        }
    }

    private func clearCallbacks() {
        onAdCompleted = nil
        onAdDismissedWithoutReward = nil
        pendingRewardEarned = false
        isRewardedPresentation = false
    }

    static func topViewController() -> UIViewController? {
        guard let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
              var top = scene.windows.first(where: { $0.isKeyWindow })?.rootViewController
                ?? scene.windows.first?.rootViewController else {
            return nil
        }
        while let presented = top.presentedViewController {
            top = presented
        }
        return top
    }
}
