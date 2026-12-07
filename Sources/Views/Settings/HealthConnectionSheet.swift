import SwiftUI

struct HealthConnectionSheet: View {
    @Environment(HealthDataManager.self) private var healthDataManager
    @Environment(\.dismiss) private var dismiss

    let onSynced: () -> Void

    @State private var rhrText: String = ""
    @State private var stressText: String = ""
    @State private var sleepText: String = ""
    @State private var isAuthorizing: Bool = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    // Header Card
                    HStack(spacing: 12) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 12)
                                .fill(Color.cobaltBlue.opacity(0.12))
                                .frame(width: 44, height: 44)
                            Image(systemName: "waveform.path.ecg")
                                .font(.system(size: 20, weight: .semibold))
                                .foregroundStyle(Color.cobaltBlue)
                        }

                        VStack(alignment: .leading, spacing: 2) {
                            Text("Connect Apple Health")
                                .font(.hostGrotesk(.bold, size: 18))
                                .foregroundStyle(Color.primaryText)
                            Text("\(healthDataManager.detectedDeviceName) · \(healthDataManager.osLabel)")
                                .font(.hostGrotesk(.regular, size: 12))
                                .foregroundStyle(Color.mutedText)
                        }
                    }

                    // Device / Capability Explanation Card
                    HStack(alignment: .top, spacing: 10) {
                        Image(systemName: "iphone")
                            .font(.system(size: 16, weight: .medium))
                            .foregroundStyle(Color.cobaltBlue)
                            .padding(.top, 2)

                        Text(
                            healthDataManager.authorizationErrorMessage
                            ?? "Tap Open Apple Health to view or allow permissions, or sync your latest Resting HR, Stress & Sleep directly into HabitTracker."
                        )
                        .font(.hostGrotesk(.regular, size: 12))
                        .foregroundStyle(Color.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                    // Native Apple Health Actions
                    VStack(spacing: 10) {
                        Button {
                            healthDataManager.openAppleHealthApp()
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "heart.fill")
                                    .font(.system(size: 14))
                                Text("Open Apple Health")
                                    .font(.hostGrotesk(.semibold, size: 15))
                            }
                            .foregroundStyle(.white)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(Color.cobaltBlue)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(AppPillButtonStyle())

                        if healthDataManager.isAvailable {
                            Button {
                                isAuthorizing = true
                                Task {
                                    let ok = await healthDataManager.requestAccessAndSync()
                                    isAuthorizing = false
                                    onSynced()
                                    if ok {
                                        dismiss()
                                    }
                                }
                            } label: {
                                Text(isAuthorizing ? "Requesting Permission..." : "Retry Apple Health Authorization")
                                    .font(.hostGrotesk(.semibold, size: 13))
                                    .foregroundStyle(Color.cobaltBlue)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                                    .background(Color.cardSurface)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(Color.hairline, lineWidth: 1))
                            }
                            .buttonStyle(AppPillButtonStyle())
                            .disabled(isAuthorizing)
                        }
                    }

                    // Quick Vitals Import from Apple Health
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 6) {
                            Image(systemName: "heart.text.square.fill")
                                .font(.system(size: 14))
                                .foregroundStyle(Color.cobaltBlue)
                            Text("Sync Vitals from Apple Health")
                                .font(.hostGrotesk(.semibold, size: 13))
                                .foregroundStyle(Color.primaryText)
                        }

                        Text("Optional: enter today's readings from Apple Health to populate Moods & Stress Meter immediately.")
                            .font(.hostGrotesk(.regular, size: 11))
                            .foregroundStyle(Color.mutedText)

                        HStack(spacing: 8) {
                            vitalInputField(title: "Resting HR", placeholder: "62", text: $rhrText, decimal: false)
                            vitalInputField(title: "Stress (10-99)", placeholder: "34", text: $stressText, decimal: false)
                            vitalInputField(title: "Sleep (hrs)", placeholder: "7.5", text: $sleepText, decimal: true)
                        }

                        Button {
                            Task {
                                await healthDataManager.saveManualVitals(
                                    restingHeartRateBpm: Int(rhrText),
                                    stressScore: Int(stressText),
                                    sleepHours: Double(sleepText)
                                )
                                onSynced()
                                dismiss()
                            }
                        } label: {
                            Text("Save & Link Vitals")
                                .font(.hostGrotesk(.semibold, size: 15))
                                .foregroundStyle(.white)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 13)
                                .background(Color.inverseSurface)
                                .clipShape(Capsule())
                        }
                        .buttonStyle(AppPillButtonStyle())
                    }
                    .padding(14)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
                }
                .padding(20)
            }
            .background(Color.pageGround.ignoresSafeArea())
            .navigationTitle("Apple Health")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Close") { dismiss() }
                        .foregroundStyle(Color.cobaltBlue)
                }
            }
            .onAppear {
                if let rhr = healthDataManager.restingHeartRateBpm {
                    rhrText = String(rhr)
                }
                if let stress = healthDataManager.todayStressAverage {
                    stressText = String(stress)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func vitalInputField(title: String, placeholder: String, text: Binding<String>, decimal: Bool) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.hostGrotesk(.medium, size: 10))
                .foregroundStyle(Color.mutedText)
            TextField(placeholder, text: text)
                .keyboardType(decimal ? .decimalPad : .numberPad)
                .font(.hostGrotesk(.semibold, size: 15))
                .foregroundStyle(Color.primaryText)
                .padding(.horizontal, 10)
                .padding(.vertical, 9)
                .background(Color.pageGround)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
        }
    }
}
