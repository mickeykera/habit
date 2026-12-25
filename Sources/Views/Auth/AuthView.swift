import SwiftUI
import AuthenticationServices
import Supabase

struct AuthView: View {
    @Environment(SupabaseSyncService.self) private var syncService
    @Environment(\.openURL) private var openURL
    @Environment(\.dismiss) private var dismiss

    @State private var isSignUp: Bool = false
    @State private var email: String = ""
    @State private var password: String = ""
    @State private var showPassword: Bool = false
    @State private var displayName: String = ""
    @State private var errorMessage: String? = nil
    @State private var isLoading: Bool = false

    private var canSubmit: Bool { !isLoading && !email.isEmpty && !password.isEmpty }

    var body: some View {
        SheetPage(title: isSignUp ? "Create an account" : "Sign in") {
            Text("Your habits stay backed up and in step on every device you sign in to.").text(AppType.body, .secondaryText)
            SegmentedControl(
                options: [false, true],
                selected: isSignUp,
                label: { $0 ? "Sign up" : "Sign in" }
            ) {
                isSignUp = $0
                errorMessage = nil
            }
            fields
            Text("Or continue with").text(AppType.label, .secondaryText).frame(maxWidth: .infinity)
            HStack(spacing: 8) {
                providerButton("Google", .google)
                providerButton("Apple", .apple)
                providerButton("GitHub", .github)
            }
        }
        .onChange(of: syncService.isAuthenticated) { _, isAuthenticated in
            if isAuthenticated { dismiss() }
        }
    }

    private var fields: some View {
        AppCard(spacing: 14) {
            if isSignUp {
                AppTextField(label: "Your name", text: $displayName, placeholder: "Shown to your friends")
                    .textContentType(.name)
                    .textInputAutocapitalization(.words)
            }
            AppTextField(label: "Email", text: $email, placeholder: "name@example.com")
                .textContentType(.emailAddress)
                .keyboardType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            AppTextField(label: "Password", text: $password, isSecure: !showPassword) {
                AppIconButton(
                    icon: showPassword ? "eye.slash" : "eye",
                    label: showPassword ? "Hide password" : "Show password",
                    tint: .mutedText
                ) { showPassword.toggle() }
            }
            .textContentType(isSignUp ? .newPassword : .password)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            .submitLabel(.go)
            .onSubmit(handleSubmit)
            if let errorMessage {
                Label(errorMessage, systemImage: "exclamationmark.circle")
                    .text(AppType.label)
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.redTint, in: .rect(cornerRadius: AppLayout.controlRadius))
            }
            AppButton(isLoading ? "One moment…" : isSignUp ? "Create account" : "Sign in", action: handleSubmit)
                .disabled(!canSubmit)
        }
    }

    private func providerButton(_ name: String, _ provider: Provider) -> some View {
        Button { handleOAuth(provider: provider) } label: {
            Text(name)
                .text(AppType.button)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(Color.cardSurface, in: .rect(cornerRadius: AppLayout.controlRadius))
        }
        .buttonStyle(AppPillButtonStyle())
        .accessibilityLabel("Continue with \(name)")
    }

    // MARK: - Actions

    private func handleSubmit() {
        guard canSubmit else { return }
        errorMessage = nil
        isLoading = true

        Task {
            do {
                if isSignUp {
                    try await syncService.signUp(
                        email: email,
                        password: password,
                        displayName: displayName.isEmpty ? "Habit Tracker" : displayName
                    )
                } else {
                    try await syncService.signIn(
                        email: email,
                        password: password
                    )
                }
                isLoading = false
                dismiss()
            } catch {
                errorMessage = error.localizedDescription
                isLoading = false
            }
        }
    }

    private func handleOAuth(provider: Provider) {
        Task {
            do {
                let authURL = try await syncService.getOAuthURL(provider: provider)
                openURL(authURL)
            } catch {
                errorMessage = error.localizedDescription
            }
        }
    }
}
