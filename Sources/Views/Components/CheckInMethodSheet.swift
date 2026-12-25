import SwiftUI

/// Asked once, before the first check-in.
struct CheckInMethodSheet: View {
    @Binding var checkInMethod: String
    let onConfirm: (String) -> Void
    @State private var selected: String

    init(checkInMethod: Binding<String>, onConfirm: @escaping (String) -> Void) {
        _checkInMethod = checkInMethod
        self.onConfirm = onConfirm
        _selected = State(initialValue: checkInMethod.wrappedValue == "swipe" ? "swipe" : "tap")
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("How do you want to check in?").text(AppType.heading).accessibilityAddTraits(.isHeader)
                    Text("You can change this later in Settings.").text(AppType.label, .secondaryText)
                }
                CheckInOnboardingIllustration(method: selected)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(Color.pageGround, in: .rect(cornerRadius: AppLayout.cardRadius))
                option("Tap", hint: "Tap a habit to mark it done", icon: "hand.tap", value: "tap")
                option("Swipe", hint: "Swipe a habit to mark it done, tap it to edit", icon: "hand.draw", value: "swipe")
                AppButton("Continue") {
                    checkInMethod = selected
                    onConfirm(selected)
                }
            }
            .padding(24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(Color.cardSurface.ignoresSafeArea())
        .interactiveDismissDisabled()
        .presentationDetents([.height(500), .large])
    }

    private func option(_ title: String, hint: String, icon: String, value: String) -> some View {
        let isSelected = selected == value
        return Button { selected = value } label: {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.system(size: 22))
                    .foregroundStyle(isSelected ? Color.cobaltBlue : Color.secondaryText)
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).text(AppType.bodyStrong)
                    Text(hint).text(AppType.label, .secondaryText)
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .padding(14)
            .background(isSelected ? Color.blueTint : Color.fieldSurface, in: .rect(cornerRadius: AppLayout.cardRadius))
            .overlay {
                RoundedRectangle(cornerRadius: AppLayout.cardRadius).strokeBorder(isSelected ? Color.cobaltBlue : .clear, lineWidth: 2)
            }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
