import SwiftUI

/// Shows the chosen way to check in: a tap on the circle, or a swipe across the card.
struct CheckInOnboardingIllustration: View {
    let method: String
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var animateCue = false

    var body: some View {
        ZStack {
            if method == "swipe" {
                let shift: CGFloat = (animateCue && !reduceMotion) ? 32 : 0
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 10)
                        .fill(Color.cobaltBlue)
                        .frame(width: 72 + shift, height: 64)
                        .padding(.leading, 4)

                    HStack(spacing: 10) {
                        RoundedRectangle(cornerRadius: 6)
                            .fill(Color.primaryText.opacity(0.75))
                            .frame(width: 96, height: 8)
                        Spacer()
                        Circle()
                            .fill(Color.cobaltBlue.opacity(0.22))
                            .frame(width: 24, height: 24)
                            .overlay(
                                Circle()
                                    .fill(Color.cobaltBlue)
                                    .frame(width: 10, height: 10)
                            )
                    }
                    .padding(.horizontal, 14)
                    .frame(width: 224, height: 60)
                    .background(Color.cardSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
                    .offset(x: shift)
                }
                .frame(width: 232, height: 64)
            } else {
                HStack {
                    VStack(alignment: .leading, spacing: 6) {
                        RoundedRectangle(cornerRadius: 4)
                            .fill(Color.primaryText.opacity(0.78))
                            .frame(width: 100, height: 8)
                        RoundedRectangle(cornerRadius: 3)
                            .fill(Color.mutedText.opacity(0.35))
                            .frame(width: 58, height: 6)
                    }
                    Spacer()
                    ZStack {
                        Circle()
                            .stroke(Color.cobaltBlue.opacity(animateCue && !reduceMotion ? 0.0 : 0.45), lineWidth: 2)
                            .frame(width: animateCue && !reduceMotion ? 38 : 26, height: animateCue && !reduceMotion ? 38 : 26)

                        Circle()
                            .fill(Color.cobaltBlue)
                            .frame(width: 26, height: 26)

                        Image(systemName: "checkmark")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(Color.cobaltLabel)
                    }
                }
                .padding(.horizontal, 16)
                .frame(width: 224, height: 60)
                .background(Color.cardSurface)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.hairline, lineWidth: 1))
            }
        }
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 1.5).repeatForever(autoreverses: true)) {
                animateCue = true
            }
        }
    }
}
