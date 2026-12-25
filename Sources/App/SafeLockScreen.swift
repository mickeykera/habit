import SwiftUI
import UIKit

/// Shows the lock above everything in the app, including open sheets, without closing them.
@MainActor
final class SafeLockWindow {
    private var window: UIWindow?

    func show(onUnlocked: @escaping () -> Void) {
        guard window == nil,
              let scene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first else { return }
        let window = UIWindow(windowScene: scene)
        window.windowLevel = .alert + 1
        window.rootViewController = UIHostingController(rootView: SafeLockScreen(onUnlocked: onUnlocked))
        window.makeKeyAndVisible()
        self.window = window
    }

    func hide() {
        guard let window else { return }
        let scene = window.windowScene
        window.isHidden = true
        self.window = nil
        scene?.windows.first { $0 !== window && !$0.isHidden }?.makeKey()
    }
}

struct SafeLockScreen: View {
    let onUnlocked: () -> Void

    @State private var showError = false
    // Persisted, so restarting the app doesn't reset the attempt limit
    @AppStorage("safeLockFailures") private var failures = 0
    @AppStorage("safeLockCooldownUntil") private var cooldownUntil: Double = 0

    var body: some View {
        ZStack {
            Color.pageGround.ignoresSafeArea()
            // Ticks once a second to keep the countdown and the button up to date
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                let secondsLeft = Int((cooldownUntil - Date.now.timeIntervalSince1970).rounded(.up))
                content(secondsLeft: max(0, secondsLeft))
            }
        }
    }

    private func content(secondsLeft: Int) -> some View {
        VStack(spacing: 8) {
            Spacer()
            Image(systemName: "lock.fill")
                .font(.system(size: 26, weight: .medium))
                .foregroundStyle(Color.cobaltBlue)
                .frame(width: 64, height: 64)
                .background(Color.blueTint, in: .circle)
                .accessibilityHidden(true)
            Text("Enter your PIN").text(AppType.heading).padding(.top, 8)
            Group {
                if secondsLeft > 0 {
                    Text("Too many tries. Wait \(secondsLeft) seconds.").text(AppType.label, .negativeRed)
                } else if showError {
                    Text("That PIN isn't right. Try again.").text(AppType.label, .negativeRed)
                } else {
                    Text("HabitTracker is locked").text(AppType.label, .secondaryText)
                }
            }
            .monospacedDigit()
            PinPad(onDigit: { showError = false }, onComplete: submit)
                .disabled(secondsLeft > 0)
                .padding(.top, 24)
            Spacer()
        }
        .frame(maxWidth: .infinity)
        .padding(24)
    }

    private func submit(_ attempt: String) {
        guard Date.now.timeIntervalSince1970 >= cooldownUntil else { return }
        if SafeLockHelper.verify(attempt: attempt) {
            failures = 0
            cooldownUntil = 0
            onUnlocked()
            return
        }
        showError = true
        failures += 1
        if failures >= 5 {
            failures = 0
            cooldownUntil = Date.now.timeIntervalSince1970 + 30
        }
    }
}
