@preconcurrency import GoogleMobileAds
import StoreKit
import SwiftUI

// MARK: - Top & Bottom Small Banner Ad Bar

struct BannerAdBar: View {
    let isSubscribed: Bool
    let onUpgradeTap: () -> Void

    @State private var isAdLoaded = false

    var body: some View {
        if !isSubscribed {
            ZStack {
                if !isAdLoaded {
                    Button {
                        onUpgradeTap()
                    } label: {
                        HStack(spacing: 8) {
                            Text("AD")
                                .font(.hostGrotesk(.bold, size: 9))
                                .foregroundStyle(Color.inverseText)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 2)
                                .background(Color.inverseSurface)
                                .clipShape(RoundedRectangle(cornerRadius: 4))

                            Text("HabitTracker Free · Remove all ads")
                                .font(.hostGrotesk(.regular, size: 12))
                                .foregroundStyle(Color.secondaryText)

                            Spacer()

                            Text("Go Pro")
                                .font(.hostGrotesk(.semibold, size: 12))
                                .foregroundStyle(Color.cobaltBlue)
                        }
                        .padding(.horizontal, 14)
                    }
                    .buttonStyle(.plain)
                }

                if AdManager.isAdMobConfigured {
                    AdMobBannerRepresentable(
                        adUnitID: AppConfig.iosBannerAdUnitID,
                        isLoaded: $isAdLoaded
                    )
                    .frame(height: 50)
                    .opacity(isAdLoaded ? 1 : 0)
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: isAdLoaded ? 50 : 38)
            .background(Color.cardSurface.opacity(0.95))
            .overlay(
                Rectangle()
                    .fill(Color.hairline)
                    .frame(height: 0.5),
                alignment: .bottom
            )
            .animation(.snappySpring, value: isAdLoaded)
        }
    }
}

private struct AdMobBannerRepresentable: UIViewRepresentable {
    let adUnitID: String
    @Binding var isLoaded: Bool

    func makeCoordinator() -> Coordinator {
        Coordinator(isLoaded: $isLoaded)
    }

    func makeUIView(context: Context) -> BannerView {
        let banner = BannerView(adSize: AdSizeBanner)
        banner.adUnitID = adUnitID
        banner.delegate = context.coordinator
        if let root = AdManager.topViewController() {
            banner.rootViewController = root
            context.coordinator.hasRequestedLoad = true
            banner.load(Request())
        }
        return banner
    }

    func updateUIView(_ uiView: BannerView, context: Context) {
        if uiView.rootViewController == nil {
            uiView.rootViewController = AdManager.topViewController()
        }
        if !context.coordinator.hasRequestedLoad, uiView.rootViewController != nil {
            context.coordinator.hasRequestedLoad = true
            uiView.load(Request())
        }
    }

    final class Coordinator: NSObject, @preconcurrency BannerViewDelegate {
        @Binding var isLoaded: Bool
        var hasRequestedLoad: Bool = false

        init(isLoaded: Binding<Bool>) {
            _isLoaded = isLoaded
        }

        func bannerViewDidReceiveAd(_ bannerView: BannerView) {
            isLoaded = true
        }

        func bannerView(_ bannerView: BannerView, didFailToReceiveAdWithError error: Error) {
            isLoaded = false
        }
    }
}

// MARK: - Habit Ad Gate Sheet (5s Skippable for 1 Habit vs 30s Unskippable for 3 Habits)

enum HabitAdMode: Identifiable, Sendable {
    case oneHabitSkippable
    case threeHabitsUnskippable

    var id: Int { durationSeconds }

    var durationSeconds: Int {
        switch self {
        case .oneHabitSkippable: 5
        case .threeHabitsUnskippable: 30
        }
    }

    var isSkippable: Bool {
        self == .oneHabitSkippable
    }
}

struct HabitAdGateSheet: View {
    @Environment(AdManager.self) private var adManager

    let onUnlockSingleHabit: () -> Void
    let onUnlockThreeHabits: () -> Void
    let onOpenSubscription: () -> Void
    let onCancel: () -> Void

    @State private var activeAdMode: HabitAdMode?

    var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                ZStack {
                    Circle()
                        .fill(Color.cobaltBlue.opacity(0.12))
                        .frame(width: 58, height: 58)

                    Image(systemName: "play.rectangle.fill")
                        .font(.system(size: 24))
                        .foregroundStyle(Color.cobaltBlue)
                }
                .padding(.top, 8)

                Text("Watch an Ad to Add Habit")
                    .font(.hostGrotesk(.bold, size: 20))
                    .foregroundStyle(Color.primaryText)

                Text("Choose an option below to add your habit, or subscribe to remove all ads.")
                    .font(.hostGrotesk(.regular, size: 13))
                    .foregroundStyle(Color.secondaryText)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 12)

                VStack(spacing: 10) {
                    Button {
                        let shown = adManager.presentInterstitialIfLoaded {
                            onUnlockSingleHabit()
                        }
                        if !shown {
                            activeAdMode = .oneHabitSkippable
                        }
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "forward.fill")
                                .font(.system(size: 13))
                            Text("Add 1 Habit (5s Skippable Ad)")
                                .font(.hostGrotesk(.semibold, size: 14))
                        }
                        .foregroundStyle(Color.cobaltLabel)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(Color.cobaltBlue)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                    .buttonStyle(AppPillButtonStyle())

                    Button {
                        let shown = adManager.presentRewardedIfLoaded(
                            onRewardEarned: {
                                adManager.grantThreeHabitPackAfterCurrent()
                                onUnlockThreeHabits()
                            },
                            onDismissWithoutReward: {}
                        )
                        if !shown {
                            activeAdMode = .threeHabitsUnskippable
                        }
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "lock.fill")
                                .font(.system(size: 13))
                            Text("Add 3 Habits Ad-Free (30s Unskippable)")
                                .font(.hostGrotesk(.medium, size: 14))
                        }
                        .foregroundStyle(Color.primaryText)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(Color.cardSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
                    }
                    .buttonStyle(AppPillButtonStyle())

                    Button {
                        onOpenSubscription()
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "crown.fill")
                                .font(.system(size: 13))
                            Text("Go Ad-Free with Pro Subscription")
                                .font(.hostGrotesk(.semibold, size: 14))
                        }
                        .foregroundStyle(Color.cobaltBlue)
                        .padding(.vertical, 10)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.top, 4)

                Spacer()
            }
            .padding(20)
            .background(Color.pageGround.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onCancel() }
                        .foregroundStyle(Color.mutedText)
                }
            }
            .fullScreenCover(item: $activeAdMode) { mode in
                TimedHabitAdOverlay(
                    mode: mode,
                    onCompleted: {
                        activeAdMode = nil
                        if mode == .oneHabitSkippable {
                            onUnlockSingleHabit()
                        } else {
                            adManager.grantThreeHabitPackAfterCurrent()
                            onUnlockThreeHabits()
                        }
                    }
                )
            }
        }
        .presentationDetents([.medium])
    }
}

private struct TimedHabitAdOverlay: View {
    let mode: HabitAdMode
    let onCompleted: () -> Void

    @State private var secondsLeft: Int

    init(mode: HabitAdMode, onCompleted: @escaping () -> Void) {
        self.mode = mode
        self.onCompleted = onCompleted
        _secondsLeft = State(initialValue: mode.durationSeconds)
    }

    private var canContinue: Bool { secondsLeft == 0 }

    var body: some View {
        ZStack {
            Color.inverseSurface.ignoresSafeArea()

            VStack {
                HStack {
                    Text(
                        mode.isSkippable
                        ? (canContinue ? "Skippable Ad · Ready" : "Skippable in \(secondsLeft)s")
                        : (canContinue ? "30s Ad Complete" : "Unskippable Ad · \(secondsLeft)s")
                    )
                    .font(.hostGrotesk(.medium, size: 12))
                    .monospacedDigit()
                    .foregroundStyle(Color.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Color.white.opacity(0.14))
                    .clipShape(Capsule())

                    Spacer()

                    if canContinue {
                        Button {
                            onCompleted()
                        } label: {
                            HStack(spacing: 4) {
                                Text(mode.isSkippable ? "Skip & Save Habit" : "Claim 3 Habits")
                                    .font(.hostGrotesk(.semibold, size: 12))
                                Image(systemName: "xmark")
                                    .font(.system(size: 11, weight: .bold))
                            }
                            .foregroundStyle(Color.cobaltLabel)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(Color.cobaltBlue)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    } else {
                        Image(systemName: "lock.fill")
                            .font(.system(size: 16))
                            .foregroundStyle(Color.white.opacity(0.5))
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)

                Spacer()

                VStack(spacing: 12) {
                    Text("SPONSORED")
                        .font(.hostGrotesk(.bold, size: 11))
                        .foregroundStyle(Color.electricBlueBright)

                    Text(mode.isSkippable ? "Unlocking 1 New Habit" : "Unlocking 3 Ad-Free Habits")
                        .font(.hostGrotesk(.bold, size: 22))
                        .foregroundStyle(Color.white)

                    Text(
                        mode.isSkippable
                        ? "You can skip this ad after 5 seconds to save your habit."
                        : "Watch the full 30-second ad to add this habit plus your next 2 habits without any ads."
                    )
                    .font(.hostGrotesk(.regular, size: 13))
                    .foregroundStyle(Color.white.opacity(0.78))
                    .multilineTextAlignment(.center)

                    ProgressView(
                        value: Double(mode.durationSeconds - secondsLeft),
                        total: Double(mode.durationSeconds)
                    )
                    .tint(Color.electricBlueBright)
                    .padding(.top, 8)

                    Text(canContinue ? "Unlocked! Tap above to continue." : "\(secondsLeft)s remaining")
                        .font(.hostGrotesk(.medium, size: 12))
                        .monospacedDigit()
                        .foregroundStyle(Color.white.opacity(0.84))
                }
                .padding(24)
                .background(Color.navyElevated)
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.navyTrack, lineWidth: 1))
                .padding(.horizontal, 20)

                Spacer()
            }
        }
        .interactiveDismissDisabled(true)
        .task(id: mode.id) {
            while secondsLeft > 0 {
                try? await Task.sleep(for: .seconds(1))
                if secondsLeft > 0 {
                    secondsLeft -= 1
                }
            }
        }
    }
}

// MARK: - Pro Subscription Paywall Sheet

struct SubscriptionPaywallSheet: View {
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(\.dismiss) private var dismiss

    private var monthlyPrice: String {
        subscriptionManager.products.first(where: { $0.id == AppConfig.proMonthlyProductID })?.displayPrice
            .appending(" / month") ?? "$2.99 / month"
    }

    private var yearlyPrice: String {
        subscriptionManager.products.first(where: { $0.id == AppConfig.proYearlyProductID })?.displayPrice
            .appending(" / year") ?? "$19.99 / year"
    }

    private let proPerks: [String] = [
        "Yearly Chart",
        "Habit Reports",
        "HRV Chart",
        "Mood Chart",
        "Stress Calendar Summary",
        "Habit Tags",
        "Cloud Sync",
        "SafeLock",
        "More Habit Charts",
        "Wallpapers",
        "Skip Habits",
        "All Future Features"
    ]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ZStack {
                        Circle()
                            .fill(Color.navySurface)
                            .frame(width: 64, height: 64)

                        Image(systemName: "crown.fill")
                            .font(.system(size: 28))
                            .foregroundStyle(Color.electricBlueBright)
                    }
                    .padding(.top, 8)

                    Text("HabitTracker Pro")
                        .font(.hostGrotesk(.bold, size: 24))
                        .foregroundStyle(Color.primaryText)

                    if subscriptionManager.isSubscribed {
                        VStack(spacing: 12) {
                            HStack(spacing: 8) {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(Color.green)
                                Text("Your Pro subscription is active. All features & ad-free mode are unlocked!")
                                    .font(.hostGrotesk(.medium, size: 14))
                                    .foregroundStyle(Color.primaryText)
                            }
                            .padding(14)
                            .background(Color.cardSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                    } else {
                        Text("Unlock every analytics suite, health chart, customization & cloud backup with zero ads.")
                            .font(.hostGrotesk(.regular, size: 14))
                            .foregroundStyle(Color.secondaryText)
                            .multilineTextAlignment(.center)
                    }

                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                        ForEach(proPerks, id: \.self) { perk in
                            HStack(spacing: 6) {
                                Image(systemName: "checkmark.circle.fill")
                                    .font(.system(size: 11))
                                    .foregroundStyle(Color.cobaltBlue)
                                Text(perk)
                                    .font(.hostGrotesk(.medium, size: 12))
                                    .foregroundStyle(Color.primaryText)
                                    .lineLimit(1)
                                Spacer()
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 8)
                            .background(Color.cardSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                        }
                    }

                    if subscriptionManager.isSubscribed {
                        Button("Refresh Account Status") {
                            Task {
                                await subscriptionManager.restorePurchases(syncService: syncService)
                            }
                        }
                        .font(.hostGrotesk(.medium, size: 13))
                        .foregroundStyle(Color.cobaltBlue)
                    } else {
                        VStack(spacing: 10) {
                            Button {
                                Task {
                                    await subscriptionManager.purchase(
                                        productID: AppConfig.proYearlyProductID,
                                        syncService: syncService
                                    )
                                }
                            } label: {
                                Text("Yearly Pro · \(yearlyPrice) (Best Value)")
                                    .font(.hostGrotesk(.semibold, size: 15))
                                    .foregroundStyle(Color.cobaltLabel)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 14)
                                    .background(Color.cobaltBlue)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                            }
                            .buttonStyle(AppPillButtonStyle())
                            .disabled(subscriptionManager.isLoading)

                            Button {
                                Task {
                                    await subscriptionManager.purchase(
                                        productID: AppConfig.proMonthlyProductID,
                                        syncService: syncService
                                    )
                                }
                            } label: {
                                Text("Monthly Pro · \(monthlyPrice)")
                                    .font(.hostGrotesk(.medium, size: 15))
                                    .foregroundStyle(Color.primaryText)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 14)
                                    .background(Color.cardSurface)
                                    .clipShape(RoundedRectangle(cornerRadius: 10))
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
                            }
                            .buttonStyle(AppPillButtonStyle())
                            .disabled(subscriptionManager.isLoading)

                            Button("Restore Purchases") {
                                Task {
                                    await subscriptionManager.restorePurchases(syncService: syncService)
                                }
                            }
                            .font(.hostGrotesk(.medium, size: 13))
                            .foregroundStyle(Color.cobaltBlue)
                            .padding(.top, 4)
                        }
                    }

                    if let msg = subscriptionManager.statusMessage {
                        Text(msg)
                            .font(.hostGrotesk(.regular, size: 12))
                            .foregroundStyle(Color.mutedText)
                            .multilineTextAlignment(.center)
                    }
                }
                .padding(20)
            }
            .background(Color.pageGround.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Close") { dismiss() }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
        }
    }
}

// MARK: - Admin Pro Grants Sheet

struct AdminProGrantsSheet: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(\.dismiss) private var dismiss

    @State private var emailInput: String = ""
    @State private var noteInput: String = ""
    @State private var isBusy: Bool = false
    @State private var feedbackMessage: String?

    var body: some View {
        NavigationStack {
            List {
                Section("Grant Premium by Email") {
                    TextField("Account email (name@example.com)", text: $emailInput)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .keyboardType(.emailAddress)

                    TextField("Note (optional, e.g. Friend / VIP)", text: $noteInput)

                    Button {
                        grant(email: emailInput)
                    } label: {
                        Text(isBusy ? "Updating..." : "Grant Lifetime Premium")
                            .font(.hostGrotesk(.semibold, size: 15))
                            .foregroundStyle(Color.cobaltBlue)
                    }
                    .disabled(isBusy || emailInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    if let myEmail = syncService.currentUserEmail, !myEmail.isEmpty {
                        Button("Grant to My Current Account (\(myEmail))") {
                            grant(email: myEmail)
                        }
                        .font(.hostGrotesk(.medium, size: 13))
                        .foregroundStyle(Color.secondaryText)
                        .disabled(isBusy)
                    }
                }

                if let feedbackMessage {
                    Section {
                        Text(feedbackMessage)
                            .font(.hostGrotesk(.regular, size: 13))
                            .foregroundStyle(Color.cobaltBlue)
                    }
                }

                Section("Complimentary Pro Accounts (\(syncService.proGrants.count))") {
                    if syncService.proGrants.isEmpty {
                        Text("No granted accounts yet.")
                            .font(.hostGrotesk(.regular, size: 13))
                            .foregroundStyle(Color.mutedText)
                    } else {
                        ForEach(syncService.proGrants) { grant in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(grant.email)
                                        .font(.hostGrotesk(.medium, size: 14))
                                        .foregroundStyle(Color.primaryText)
                                    Text(grant.grant_admin == true ? "Admin · Lifetime Pro" : (grant.note ?? "Complimentary Pro"))
                                        .font(.hostGrotesk(.regular, size: 12))
                                        .foregroundStyle(Color.mutedText)
                                }

                                Spacer()

                                if grant.grant_admin != true {
                                    Button("Revoke", role: .destructive) {
                                        revoke(email: grant.email)
                                    }
                                    .font(.hostGrotesk(.medium, size: 12))
                                    .disabled(isBusy)
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Grant Premium")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .task {
                do {
                    try await syncService.loadProGrants()
                } catch {
                    feedbackMessage = error.localizedDescription
                }
            }
        }
    }

    private func grant(email: String) {
        let trimmed = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        isBusy = true
        feedbackMessage = nil
        Task {
            do {
                try await syncService.grantPro(toEmail: trimmed, note: noteInput)
                await subscriptionManager.updateEntitlements(syncService: syncService)
                emailInput = ""
                noteInput = ""
                feedbackMessage = "Granted Premium to \(trimmed.lowercased())."
            } catch {
                feedbackMessage = error.localizedDescription
            }
            isBusy = false
        }
    }

    private func revoke(email: String) {
        isBusy = true
        feedbackMessage = nil
        Task {
            do {
                try await syncService.revokePro(forEmail: email)
                await subscriptionManager.updateEntitlements(syncService: syncService)
                feedbackMessage = "Revoked Premium from \(email)."
            } catch {
                feedbackMessage = error.localizedDescription
            }
            isBusy = false
        }
    }
}
