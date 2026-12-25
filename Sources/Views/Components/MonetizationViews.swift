@preconcurrency import GoogleMobileAds
import StoreKit
import SwiftUI

/// The one banner of the free version, under the tab bar.
struct BannerAdBar: View {
    let isSubscribed: Bool
    let onUpgradeTap: () -> Void

    @State private var isAdLoaded = false

    var body: some View {
        if !isSubscribed {
            ZStack {
                if !isAdLoaded {
                    Button(action: onUpgradeTap) {
                        HStack {
                            Text("Remove all ads").text(AppType.label, .secondaryText)
                            Spacer()
                            Text("See Pro").text(AppType.labelStrong, .cobaltBlue)
                        }
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                        .padding(.horizontal, AppLayout.screenPadding)
                        .frame(maxHeight: .infinity)
                        .contentShape(.rect)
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
            .frame(height: 50)
            .background(Color.fieldSurface.ignoresSafeArea(edges: .bottom))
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
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                Text("Save this habit").text(AppType.heading).accessibilityAddTraits(.isHeader)
                Text("The free version is paid for by ads. Watch one to add this habit, or go Pro and never see them.")
                    .text(AppType.label, .secondaryText)
                    .padding(.bottom, 8)
                AppButton("Watch a short ad", icon: "play.fill") {
                    let shown = adManager.presentInterstitialIfLoaded { onUnlockSingleHabit() }
                    if !shown { activeAdMode = .oneHabitSkippable }
                }
                AppButton("Watch 30 seconds, add 3 habits", kind: .secondary) {
                    let shown = adManager.presentRewardedIfLoaded(
                        onRewardEarned: {
                            adManager.grantThreeHabitPackAfterCurrent()
                            onUnlockThreeHabits()
                        },
                        onDismissWithoutReward: {}
                    )
                    if !shown { activeAdMode = .threeHabitsUnskippable }
                }
                AppButton("See Pro", kind: .quiet, action: onOpenSubscription)
                AppButton("Don't save", kind: .quiet, color: .secondaryText, action: onCancel)
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(Color.cardSurface.ignoresSafeArea())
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
        .presentationDetents([.height(390), .large])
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

    private var hint: String {
        if !canContinue { return "Your habit is ready in a moment." }
        return mode == .oneHabitSkippable
            ? "You can save your habit now."
            : "You can save this habit and two more without ads."
    }

    var body: some View {
        VStack(spacing: 12) {
            Spacer()
            ProgressRing(
                progress: Double(mode.durationSeconds - secondsLeft) / Double(mode.durationSeconds),
                color: .cobaltBlue,
                size: 144,
                lineWidth: 10
            ) {
                if canContinue {
                    Image(systemName: "checkmark").font(.system(size: 44, weight: .bold)).foregroundStyle(Color.cobaltBlue)
                } else {
                    Text("\(secondsLeft)").text(AppType.figure)
                }
            }
            .padding(.bottom, 8)
            Text(canContinue ? "Thanks for waiting" : "No ad available right now").text(AppType.heading)
            Text(hint).text(AppType.label, .secondaryText).multilineTextAlignment(.center)
            AppButton("Save habit", action: onCompleted).disabled(!canContinue).padding(.top, 12)
            Spacer()
        }
        .padding(24)
        .frame(maxWidth: .infinity)
        .background(Color.pageGround.ignoresSafeArea())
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

    private var monthlyPrice: String {
        subscriptionManager.products.first(where: { $0.id == AppConfig.proMonthlyProductID })?.displayPrice
            .appending(" / month") ?? "$2.99 / month"
    }

    private var yearlyPrice: String {
        subscriptionManager.products.first(where: { $0.id == AppConfig.proYearlyProductID })?.displayPrice
            .appending(" / year") ?? "$19.99 / year"
    }

    private struct Perk: Identifiable {
        let icon: String
        let title: String
        let hint: String
        let tint: HabitColor
        var id: String { title }
    }

    private let perks = [
        Perk(icon: "nosign", title: "No ads", hint: "Add as many habits as you like", tint: .blue),
        Perk(icon: "calendar", title: "Yearly report", hint: "Your whole year on one page", tint: .sky),
        Perk(icon: "chart.line.uptrend.xyaxis", title: "Trends", hint: "Eight weeks of every habit", tint: .teal),
        Perk(icon: "forward.end.fill", title: "Skip days", hint: "Rest without losing your streak", tint: .green),
        Perk(icon: "tag.fill", title: "Tags", hint: "Sort and find habits your way", tint: .amber),
        Perk(icon: "waveform.path.ecg", title: "Mood and stress charts", hint: "With heart rate variability", tint: .coral),
        Perk(icon: "lock.fill", title: "PIN lock", hint: "Keep your habits private", tint: .pink),
        Perk(icon: "paintpalette.fill", title: "Backgrounds", hint: "Four more colours", tint: .violet)
    ]
    @State private var yearly = true

    var body: some View {
        SheetPage(title: "HabitTracker Pro") {
            Text(subscriptionManager.isSubscribed ? "Pro is active. Everything below is yours." : "Everything in the app, without ads.")
                .text(AppType.body, .secondaryText)
            if !subscriptionManager.isSubscribed {
                HStack(spacing: 12) {
                    plan("Yearly", price: yearlyPrice, hint: "Best value", selected: yearly) { yearly = true }
                    plan("Monthly", price: monthlyPrice, hint: "Cancel anytime", selected: !yearly) { yearly = false }
                }
            }
            AppCard(spacing: 14) {
                ForEach(perks) { perk in
                    HStack(spacing: 14) {
                        IconTile(icon: perk.icon, tint: perk.tint.color, size: 40)
                        VStack(alignment: .leading, spacing: 0) {
                            Text(perk.title).text(AppType.bodyStrong)
                            Text(perk.hint).text(AppType.label, .secondaryText)
                        }
                    }
                    .accessibilityElement(children: .combine)
                }
            }
        } footer: {
            if let message = subscriptionManager.statusMessage {
                Text(message).text(AppType.label, .secondaryText).multilineTextAlignment(.center)
            }
            if subscriptionManager.isSubscribed {
                AppButton("Check my subscription", kind: .secondary, action: restore)
            } else {
                AppButton(yearly ? "Get Pro for a year" : "Get Pro monthly") {
                    let product = yearly ? AppConfig.proYearlyProductID : AppConfig.proMonthlyProductID
                    Task { await subscriptionManager.purchase(productID: product, syncService: syncService) }
                }
                .disabled(subscriptionManager.isLoading)
                AppButton("Restore a purchase", kind: .quiet, action: restore)
            }
        }
    }

    private func restore() {
        Task { await subscriptionManager.restorePurchases(syncService: syncService) }
    }

    private func plan(_ name: String, price: String, hint: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 4) {
                Text(name).text(AppType.labelStrong, selected ? .cobaltBlue : .secondaryText)
                Text(price).text(AppType.section).minimumScaleFactor(0.8)
                Text(hint).text(AppType.label, .mutedText)
            }
            .lineLimit(1)
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.cardSurface, in: .rect(cornerRadius: AppLayout.cardRadius))
            .overlay {
                RoundedRectangle(cornerRadius: AppLayout.cardRadius).strokeBorder(selected ? Color.cobaltBlue : .clear, lineWidth: 2)
            }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

// MARK: - Admin Pro Grants Sheet

struct AdminProGrantsSheet: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(SubscriptionManager.self) private var subscriptionManager

    @State private var emailInput: String = ""
    @State private var noteInput: String = ""
    @State private var isBusy: Bool = false
    @State private var feedbackMessage: String?

    private var trimmedEmail: String { emailInput.trimmingCharacters(in: .whitespacesAndNewlines) }

    var body: some View {
        SheetPage(title: "Give someone Pro") {
            AppCard(spacing: 14) {
                AppTextField(label: "Account email", text: $emailInput, placeholder: "name@example.com")
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.emailAddress)
                AppTextField(label: "Note (optional)", text: $noteInput, placeholder: "Friend")
                AppButton(isBusy ? "Saving…" : "Give lifetime Pro") { grant(email: emailInput) }
                    .disabled(isBusy || trimmedEmail.isEmpty)
                if let myEmail = syncService.currentUserEmail, !myEmail.isEmpty {
                    AppButton("Give it to my own account", kind: .quiet) { grant(email: myEmail) }.disabled(isBusy)
                }
                if let feedbackMessage { Text(feedbackMessage).text(AppType.label, .secondaryText) }
            }
            SectionTitle(text: "People with Pro") { Text("\(syncService.proGrants.count)").text(AppType.label, .mutedText) }
            if syncService.proGrants.isEmpty {
                Text("Nobody yet.").text(AppType.label, .secondaryText)
            } else {
                FormPanel {
                    ForEach(syncService.proGrants) { grant in
                        if grant.id != syncService.proGrants.first?.id { RowDivider() }
                        HStack {
                            VStack(alignment: .leading, spacing: 0) {
                                Text(grant.email).text(AppType.bodyStrong).lineLimit(1)
                                Text(grant.grant_admin == true ? "Admin" : (grant.note ?? "").isEmpty ? "Lifetime Pro" : grant.note ?? "")
                                    .text(AppType.label, .mutedText)
                            }
                            Spacer(minLength: 0)
                            if grant.grant_admin != true {
                                AppIconButton(icon: "trash", label: "Take Pro away from \(grant.email)", tint: .mutedText) {
                                    revoke(email: grant.email)
                                }
                                .disabled(isBusy)
                            }
                        }
                        .padding(.leading, 16)
                        .padding(.trailing, 6)
                        .frame(minHeight: 64)
                    }
                }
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
                feedbackMessage = "\(trimmed.lowercased()) now has Pro."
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
                feedbackMessage = "\(email) no longer has Pro."
            } catch {
                feedbackMessage = error.localizedDescription
            }
            isBusy = false
        }
    }
}
