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

    @State private var attempt = ""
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
        VStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(Color.navySurface)
                    .frame(width: 72, height: 72)

                Image(systemName: "lock.shield.fill")
                    .font(.system(size: 32))
                    .foregroundStyle(Color.electricBlueBright)
            }
            Text("SafeLock")
                .font(.hostGrotesk(.bold, size: 22))
                .foregroundStyle(Color.primaryText)
            Text("Enter your 4-digit PIN to unlock HabitTracker")
                .font(.hostGrotesk(.regular, size: 13))
                .foregroundStyle(Color.mutedText)
            SecureField("4-digit PIN", text: $attempt)
                .keyboardType(.numberPad)
                .multilineTextAlignment(.center)
                .padding(12)
                .frame(width: 160)
                .background(Color.cardSurface)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .onChange(of: attempt) { _, newValue in
                    let digits = String(newValue.filter(\.isNumber).prefix(4))
                    if digits != newValue { attempt = digits }
                }
            if secondsLeft > 0 {
                Text("Too many attempts. Try again in \(secondsLeft)s")
                    .font(.hostGrotesk(.medium, size: 12))
                    .foregroundStyle(Color.negativeRed)
            } else if showError {
                Text("Incorrect PIN")
                    .font(.hostGrotesk(.medium, size: 12))
                    .foregroundStyle(Color.negativeRed)
            }
            Button("Unlock", action: submit)
                .font(.hostGrotesk(.semibold, size: 15))
                .foregroundStyle(Color.cobaltLabel)
                .padding(.horizontal, 28)
                .padding(.vertical, 10)
                .background(Color.cobaltBlue)
                .clipShape(Capsule())
                .disabled(secondsLeft > 0 || attempt.count != 4)
        }
        .padding(24)
    }

    private func submit() {
        guard Date.now.timeIntervalSince1970 >= cooldownUntil else { return }
        if SafeLockHelper.verify(attempt: attempt) {
            failures = 0
            cooldownUntil = 0
            onUnlocked()
            return
        }
        attempt = ""
        showError = true
        failures += 1
        if failures >= 5 {
            failures = 0
            cooldownUntil = Date.now.timeIntervalSince1970 + 30
        }
    }
}
