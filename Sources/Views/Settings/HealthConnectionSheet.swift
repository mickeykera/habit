import SwiftUI

struct HealthConnectionSheet: View {
    @Environment(HealthDataManager.self) private var healthDataManager
    @Environment(\.dismiss) private var dismiss

    let onSynced: () -> Void

    @State private var rhrText = ""
    @State private var stressText = ""
    @State private var sleepText = ""
    @State private var isAuthorizing = false

    var body: some View {
        SheetPage(title: "Connect Apple Health") {
            Text(
                healthDataManager.authorizationErrorMessage
                    ?? "Allow HabitTracker to read your heart rate and sleep. You can change this in Apple Health at any time."
            )
            .text(AppType.body, .secondaryText)
            VStack(spacing: 8) {
                if healthDataManager.isAvailable {
                    AppButton(isAuthorizing ? "Asking for permission…" : "Allow access", kind: .secondary, icon: "heart.fill", action: authorize)
                        .disabled(isAuthorizing)
                }
                AppButton("Open Apple Health", kind: .quiet, icon: "arrow.up.right") { healthDataManager.openAppleHealthApp() }
            }
            AppCard(spacing: 14) {
                VStack(alignment: .leading, spacing: 0) {
                    SectionTitle("Today's readings")
                    Text("Optional. Copy them from Apple Health if they don't arrive by themselves.").text(AppType.label, .secondaryText)
                }
                AppTextField(label: "Resting heart rate, beats a minute", text: $rhrText, placeholder: "62").keyboardType(.numberPad)
                AppTextField(label: "Stress, 0 to 99", text: $stressText, placeholder: "34").keyboardType(.numberPad)
                AppTextField(label: "Sleep, hours", text: $sleepText, placeholder: "7.5").keyboardType(.decimalPad)
            }
        } footer: {
            AppButton("Save", action: save).disabled(rhrText.isEmpty && stressText.isEmpty && sleepText.isEmpty)
        }
        .onAppear {
            rhrText = healthDataManager.restingHeartRateBpm.map(String.init) ?? ""
            stressText = healthDataManager.todayStressAverage.map(String.init) ?? ""
        }
    }

    private func authorize() {
        isAuthorizing = true
        Task {
            let succeeded = await healthDataManager.requestAccessAndSync()
            isAuthorizing = false
            onSynced()
            if succeeded { dismiss() }
        }
    }

    private func save() {
        Task {
            await healthDataManager.saveManualVitals(
                restingHeartRateBpm: Int(rhrText),
                stressScore: Int(stressText),
                // Many keyboards type a comma for the decimal point
                sleepHours: Double(sleepText.replacingOccurrences(of: ",", with: "."))
            )
            onSynced()
            dismiss()
        }
    }
}
