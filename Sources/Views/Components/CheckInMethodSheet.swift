import SwiftUI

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
        VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 6) {
                Text("Choose Check-In Method")
                    .font(.hostGrotesk(.bold, size: 22))
                    .foregroundStyle(Color.primaryText)

                Text("How would you like to check in your habits each day? You can change this anytime in Settings.")
                    .font(.hostGrotesk(.regular, size: 13))
                    .foregroundStyle(Color.secondaryText)
            }

            HStack {
                Spacer()
                CheckInOnboardingIllustration(method: selected)
                Spacer()
            }

            VStack(spacing: 10) {
                optionCard(
                    title: "Tap to Check In",
                    subtitle: "Tap any habit card or circle to mark it done (or log a slip on Quit habits).",
                    symbol: "hand.tap.fill",
                    value: "tap"
                )

                optionCard(
                    title: "Swipe to Check In",
                    subtitle: "Swipe across a habit card to check in, preventing accidental taps while scrolling.",
                    symbol: "hand.draw.fill",
                    value: "swipe"
                )
            }

            Button {
                checkInMethod = selected
                onConfirm(selected)
            } label: {
                Text("Continue")
                    .font(.hostGrotesk(.semibold, size: 16))
                    .foregroundStyle(Color.cobaltLabel)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color.cobaltBlue)
                    .clipShape(Capsule())
            }
            .buttonStyle(AppPillButtonStyle())
        }
        .padding(24)
        .background(Color.pageGround.ignoresSafeArea())
        .interactiveDismissDisabled()
        .presentationDetents([.medium])
    }

    private func optionCard(title: String, subtitle: String, symbol: String, value: String) -> some View {
        let isSelected = selected == value
        return Button {
            selected = value
        } label: {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10)
                        .fill(isSelected ? Color.cobaltBlue : Color.pageGround)
                        .frame(width: 42, height: 42)

                    Image(systemName: symbol)
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(isSelected ? Color.cobaltLabel : Color.cobaltBlue)
                }

                VStack(alignment: .leading, spacing: 3) {
                    Text(title)
                        .font(.hostGrotesk(.semibold, size: 15))
                        .foregroundStyle(Color.primaryText)

                    Text(subtitle)
                        .font(.hostGrotesk(.regular, size: 12))
                        .foregroundStyle(Color.secondaryText)
                        .multilineTextAlignment(.leading)
                }

                Spacer()

                ZStack {
                    Circle()
                        .fill(isSelected ? Color.cobaltBlue : Color.clear)
                        .frame(width: 22, height: 22)
                        .overlay(
                            Circle()
                                .strokeBorder(isSelected ? Color.cobaltBlue : Color.hairline, lineWidth: 1.5)
                        )

                    if isSelected {
                        Image(systemName: "checkmark")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundStyle(Color.cobaltLabel)
                    }
                }
            }
            .padding(14)
            .background(isSelected ? Color.cobaltBlue.opacity(0.08) : Color.cardSurface)
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(isSelected ? Color.cobaltBlue : Color.hairline, lineWidth: isSelected ? 1.5 : 1)
            )
        }
        .buttonStyle(.plain)
    }
}
