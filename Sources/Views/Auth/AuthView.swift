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

    var body: some View {
        VStack(spacing: 0) {
            // Dismiss Bar
            HStack {
                Spacer()
                Button {
                    dismiss()
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 24))
                        .foregroundStyle(Color.mutedText.opacity(0.8))
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 20)
            .padding(.top, 16)
            .padding(.bottom, 4)

            ScrollView {
                VStack(spacing: 24) {
                    Spacer().frame(height: 12)

                    // Header & Brand Logo
                    VStack(spacing: 12) {
                        ZStack {
                            Circle()
                                .fill(Color.cobaltBlue.opacity(0.12))
                                .frame(width: 60, height: 60)

                            Image(systemName: "checkmark.seal.fill")
                                .font(.system(size: 28))
                                .foregroundStyle(Color.cobaltBlue)
                        }

                        VStack(spacing: 4) {
                            Text("Habit Tracker")
                                .font(.hostGrotesk(.bold, size: 26))
                                .foregroundStyle(Color.primaryText)

                            Text("Build discipline, break barriers.")
                                .font(.hostGrotesk(.regular, size: 14))
                                .foregroundStyle(Color.secondaryText)
                        }
                    }

                    // Mode Switcher Pill (Sign In / Sign Up)
                    HStack(spacing: 4) {
                        Button {
                            withAnimation(.snappySpring) {
                                isSignUp = false
                                errorMessage = nil
                            }
                        } label: {
                            Text("Sign In")
                                .font(.hostGrotesk(.medium, size: 14))
                                .foregroundStyle(!isSignUp ? Color.cobaltLabel : Color.primaryText)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .background(
                                    !isSignUp ? Color.cobaltBlue : Color.clear
                                )
                                .clipShape(Capsule())
                        }
                        .buttonStyle(AppPillButtonStyle())

                        Button {
                            withAnimation(.snappySpring) {
                                isSignUp = true
                                errorMessage = nil
                            }
                        } label: {
                            Text("Create Account")
                                .font(.hostGrotesk(.medium, size: 14))
                                .foregroundStyle(isSignUp ? Color.cobaltLabel : Color.primaryText)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .background(
                                    isSignUp ? Color.cobaltBlue : Color.clear
                                )
                                .clipShape(Capsule())
                        }
                        .buttonStyle(AppPillButtonStyle())
                    }
                    .padding(4)
                    .background(Color.cardSurface)
                    .clipShape(Capsule())

                    // Error Banner
                    if let errorMessage {
                        HStack(spacing: 8) {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .font(.system(size: 13))
                                .foregroundStyle(Color.red)
                            Text(errorMessage)
                                .font(.hostGrotesk(.regular, size: 13))
                                .foregroundStyle(Color.red)
                            Spacer()
                        }
                        .padding(12)
                        .background(Color.red.opacity(0.08))
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }

                    // Main Form Card
                    VStack(spacing: 14) {
                        if isSignUp {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("Display Name")
                                    .font(.hostGrotesk(.medium, size: 12))
                                    .foregroundStyle(Color.secondaryText)

                                TextField("", text: $displayName, prompt: Text("e.g. Alex Rivera").foregroundStyle(Color.mutedText))
                                    .font(.hostGrotesk(.regular, size: 15))
                                    .foregroundStyle(Color.primaryText)
                                    .tint(Color.cobaltBlue)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 12)
                                    .background(Color.pageGround)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                            }
                        }

                        VStack(alignment: .leading, spacing: 6) {
                            Text("Email Address")
                                .font(.hostGrotesk(.medium, size: 12))
                                .foregroundStyle(Color.secondaryText)

                            TextField("", text: $email, prompt: Text("name@example.com").foregroundStyle(Color.mutedText))
                                .font(.hostGrotesk(.regular, size: 15))
                                .foregroundStyle(Color.primaryText)
                                .tint(Color.cobaltBlue)
                                .keyboardType(.emailAddress)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .padding(.horizontal, 14)
                                .padding(.vertical, 12)
                                .background(Color.pageGround)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                        }

                        VStack(alignment: .leading, spacing: 6) {
                            Text("Password")
                                .font(.hostGrotesk(.medium, size: 12))
                                .foregroundStyle(Color.secondaryText)

                            HStack(spacing: 8) {
                                Group {
                                    if showPassword {
                                        TextField("", text: $password, prompt: Text("Password").foregroundStyle(Color.mutedText))
                                    } else {
                                        SecureField("", text: $password, prompt: Text("Password").foregroundStyle(Color.mutedText))
                                    }
                                }
                                .font(.system(size: 15))
                                .foregroundStyle(Color.primaryText)
                                .tint(Color.cobaltBlue)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()

                                Button {
                                    showPassword.toggle()
                                } label: {
                                    Image(systemName: showPassword ? "eye.slash.fill" : "eye.fill")
                                        .font(.system(size: 14))
                                        .foregroundStyle(Color.mutedText)
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 12)
                            .background(Color.pageGround)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                        }

                        Spacer().frame(height: 4)

                        // Submit Button
                        Button {
                            handleSubmit()
                        } label: {
                            HStack(spacing: 8) {
                                if isLoading {
                                    ProgressView()
                                        .tint(Color.cobaltLabel)
                                }
                                Text(isSignUp ? "Create Account" : "Sign In")
                                    .font(.hostGrotesk(.semibold, size: 15))
                                    .foregroundStyle(Color.cobaltLabel)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(Color.cobaltBlue)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(AppPillButtonStyle())
                        .disabled(isLoading || email.isEmpty || password.isEmpty)
                        .opacity((email.isEmpty || password.isEmpty) ? 0.6 : 1.0)
                    }
                    .padding(18)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 8))

                    // OR Text
                    Text("OR CONTINUE WITH")
                        .font(.hostGrotesk(.semibold, size: 11))
                        .foregroundStyle(Color.mutedText)
                        .padding(.vertical, 4)

                    // OAuth Providers (Supabase OAuth)
                    VStack(spacing: 10) {
                        OAuthButton(
                            title: "Continue with Google",
                            iconName: "globe.americas.fill",
                            onClick: { handleOAuth(provider: .google) }
                        )

                        OAuthButton(
                            title: "Continue with Apple",
                            iconName: "applelogo",
                            onClick: { handleOAuth(provider: .apple) }
                        )

                        OAuthButton(
                            title: "Continue with GitHub",
                            iconName: "chevron.left.forwardslash.chevron.right",
                            onClick: { handleOAuth(provider: .github) }
                        )
                    }

                    Spacer().frame(height: 32)
                }
                .padding(.horizontal, 20)
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .preferredColorScheme(.light)
        .onChange(of: syncService.isAuthenticated) { _, isAuth in
            if isAuth {
                dismiss()
            }
        }
    }

    // MARK: - Actions

    private func handleSubmit() {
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
                await MainActor.run {
                    self.isLoading = false
                    dismiss()
                }
            } catch {
                await MainActor.run {
                    self.errorMessage = error.localizedDescription
                    self.isLoading = false
                }
            }
        }
    }

    private func handleOAuth(provider: Provider) {
        Task {
            do {
                let authURL = try await syncService.getOAuthURL(provider: provider)
                await MainActor.run {
                    openURL(authURL)
                }
            } catch {
                await MainActor.run {
                    self.errorMessage = error.localizedDescription
                }
            }
        }
    }
}

// MARK: - OAuth Button Component

private struct OAuthButton: View {
    let title: String
    let iconName: String
    let onClick: () -> Void

    var body: some View {
        Button {
            onClick()
        } label: {
            HStack(spacing: 12) {
                Image(systemName: iconName)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(Color.primaryText)
                    .frame(width: 22)

                Text(title)
                    .font(.hostGrotesk(.medium, size: 14))
                    .foregroundStyle(Color.primaryText)

                Spacer()

                Image(systemName: "arrow.up.right")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundStyle(Color.mutedText)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(Color.cardSurface)
            .clipShape(RoundedRectangle(cornerRadius: 8))
        }
        .buttonStyle(AppPillButtonStyle())
    }
}
