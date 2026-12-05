import SwiftUI

// MARK: - Editorial Vector Illustrations

struct EmptyHabitsIllustration: View {
    var size: CGFloat = 112
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var breathing = false

    private var floatDy: CGFloat {
        (breathing && !reduceMotion) ? -3 : 3
    }

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.cobaltBlue.opacity(0.08))
                .frame(width: size * 0.80, height: size * 0.80)

            Circle()
                .strokeBorder(Color.cobaltBlue.opacity(0.18), lineWidth: 1.5)
                .frame(width: size * (breathing && !reduceMotion ? 0.66 : 0.62), height: size * (breathing && !reduceMotion ? 0.66 : 0.62))

            Circle()
                .fill(Color.cobaltBlue.opacity(0.45))
                .frame(width: 6, height: 6)
                .offset(x: -size * 0.28, y: -size * 0.16 + floatDy)

            Circle()
                .fill(Color.cobaltBlue.opacity(0.28))
                .frame(width: 4, height: 4)
                .offset(x: size * 0.28, y: -size * 0.20 - floatDy)

            Canvas { context, canvasSize in
                let w = canvasSize.width
                let h = canvasSize.height

                // Horizon ground arc
                var ground = Path()
                ground.move(to: CGPoint(x: w * 0.24, y: h * 0.72))
                ground.addQuadCurve(to: CGPoint(x: w * 0.76, y: h * 0.72), control: CGPoint(x: w * 0.50, y: h * 0.64))
                context.stroke(ground, with: .color(Color.primaryText.opacity(0.72)), style: StrokeStyle(lineWidth: 3.2, lineCap: .round))

                // Stem
                var stem = Path()
                stem.move(to: CGPoint(x: w * 0.50, y: h * 0.67))
                stem.addLine(to: CGPoint(x: w * 0.50, y: h * 0.34))
                context.stroke(stem, with: .color(Color.cobaltBlue), style: StrokeStyle(lineWidth: 3.5, lineCap: .round))

                // Left leaf
                var leftLeaf = Path()
                leftLeaf.move(to: CGPoint(x: w * 0.50, y: h * 0.50))
                leftLeaf.addCurve(
                    to: CGPoint(x: w * 0.37, y: h * 0.33),
                    control1: CGPoint(x: w * 0.36, y: h * 0.48),
                    control2: CGPoint(x: w * 0.30, y: h * 0.37)
                )
                leftLeaf.addCurve(
                    to: CGPoint(x: w * 0.50, y: h * 0.50),
                    control1: CGPoint(x: w * 0.45, y: h * 0.30),
                    control2: CGPoint(x: w * 0.50, y: h * 0.40)
                )
                context.fill(leftLeaf, with: .color(Color.cobaltBlue.opacity(0.22)))
                context.stroke(leftLeaf, with: .color(Color.cobaltBlue), style: StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round))

                // Right leaf
                var rightLeaf = Path()
                rightLeaf.move(to: CGPoint(x: w * 0.50, y: h * 0.44))
                rightLeaf.addCurve(
                    to: CGPoint(x: w * 0.63, y: h * 0.25),
                    control1: CGPoint(x: w * 0.63, y: h * 0.42),
                    control2: CGPoint(x: w * 0.70, y: h * 0.30)
                )
                rightLeaf.addCurve(
                    to: CGPoint(x: w * 0.50, y: h * 0.44),
                    control1: CGPoint(x: w * 0.55, y: h * 0.22),
                    control2: CGPoint(x: w * 0.50, y: h * 0.33)
                )
                context.fill(rightLeaf, with: .color(Color.cobaltBlue.opacity(0.88)))
            }
            .frame(width: size, height: size)
            .offset(y: floatDy * 0.5)
        }
        .frame(width: size, height: size)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.8).repeatForever(autoreverses: true)) {
                breathing = true
            }
        }
    }
}

struct AllDoneCelebrationIllustration: View {
    var size: CGFloat = 56
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var pulse = false

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.cobaltBlue.opacity(pulse && !reduceMotion ? 0.16 : 0.10))
                .frame(width: size * (pulse && !reduceMotion ? 0.96 : 0.86), height: size * (pulse && !reduceMotion ? 0.96 : 0.86))

            ForEach(0..<6, id: \.self) { index in
                Capsule()
                    .fill(Color.cobaltBlue.opacity(0.55))
                    .frame(width: 2, height: size * 0.10)
                    .offset(y: -size * 0.44)
                    .rotationEffect(.degrees(Double(index) * 60))
            }

            Circle()
                .fill(Color.cobaltBlue)
                .frame(width: size * 0.64, height: size * 0.64)

            Image(systemName: "checkmark")
                .font(.system(size: size * 0.28, weight: .bold))
                .foregroundStyle(Color.cobaltLabel)
        }
        .frame(width: size, height: size)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.2).repeatForever(autoreverses: true)) {
                pulse = true
            }
        }
    }
}

struct CheckInOnboardingIllustration: View {
    let method: String
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var animateCue = false

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 10)
                .fill(Color.cardSurface)
                .frame(width: 240, height: 72)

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
                    .background(Color.pageGround)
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
                .background(Color.pageGround)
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

struct FriendsCommunityIllustration: View {
    var size: CGFloat = 104
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var floatUp = false

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.cobaltBlue.opacity(0.08))
                .frame(width: size * 0.84, height: size * 0.84)

            Canvas { context, canvasSize in
                let w = canvasSize.width
                let h = canvasSize.height

                var bridge = Path()
                bridge.move(to: CGPoint(x: w * 0.34, y: h * 0.42))
                bridge.addQuadCurve(to: CGPoint(x: w * 0.66, y: h * 0.42), control: CGPoint(x: w * 0.50, y: h * 0.24))
                context.stroke(bridge, with: .color(Color.cobaltBlue.opacity(0.40)), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))

                // Left companion
                let leftHead = CGRect(x: w * 0.24, y: h * 0.34, width: w * 0.22, height: w * 0.22)
                context.fill(Path(ellipseIn: leftHead), with: .color(.white))
                context.stroke(Path(ellipseIn: leftHead), with: .color(Color.primaryText), lineWidth: 2.4)

                var leftArc = Path()
                leftArc.move(to: CGPoint(x: w * 0.21, y: h * 0.72))
                leftArc.addQuadCurve(to: CGPoint(x: w * 0.49, y: h * 0.72), control: CGPoint(x: w * 0.35, y: h * 0.56))
                context.stroke(leftArc, with: .color(Color.primaryText), style: StrokeStyle(lineWidth: 2.8, lineCap: .round))

                // Right companion
                let rightHead = CGRect(x: w * 0.54, y: h * 0.34, width: w * 0.22, height: w * 0.22)
                context.fill(Path(ellipseIn: rightHead), with: .color(Color.cobaltBlue.opacity(0.18)))
                context.stroke(Path(ellipseIn: rightHead), with: .color(Color.cobaltBlue), lineWidth: 2.4)

                var rightArc = Path()
                rightArc.move(to: CGPoint(x: w * 0.51, y: h * 0.72))
                rightArc.addQuadCurve(to: CGPoint(x: w * 0.79, y: h * 0.72), control: CGPoint(x: w * 0.65, y: h * 0.56))
                context.stroke(rightArc, with: .color(Color.cobaltBlue), style: StrokeStyle(lineWidth: 2.8, lineCap: .round))
            }
            .frame(width: size, height: size)

            Circle()
                .fill(Color.cobaltBlue)
                .frame(width: 7, height: 7)
                .offset(y: -size * 0.26 + ((floatUp && !reduceMotion) ? -2 : 2))
        }
        .frame(width: size, height: size)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 2.5).repeatForever(autoreverses: true)) {
                floatUp = true
            }
        }
    }
}

struct DailyQuoteIllustration: View {
    var size: CGFloat = 64

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.cobaltBlue.opacity(0.10))
                .frame(width: size * 0.86, height: size * 0.86)

            Canvas { context, canvasSize in
                let w = canvasSize.width
                let h = canvasSize.height
                var pages = Path()
                pages.move(to: CGPoint(x: w * 0.50, y: h * 0.68))
                pages.addQuadCurve(to: CGPoint(x: w * 0.22, y: h * 0.66), control: CGPoint(x: w * 0.34, y: h * 0.60))
                pages.addLine(to: CGPoint(x: w * 0.22, y: h * 0.42))
                pages.addQuadCurve(to: CGPoint(x: w * 0.50, y: h * 0.44), control: CGPoint(x: w * 0.34, y: h * 0.36))
                pages.addQuadCurve(to: CGPoint(x: w * 0.78, y: h * 0.42), control: CGPoint(x: w * 0.66, y: h * 0.36))
                pages.addLine(to: CGPoint(x: w * 0.78, y: h * 0.66))
                pages.addQuadCurve(to: CGPoint(x: w * 0.50, y: h * 0.68), control: CGPoint(x: w * 0.66, y: h * 0.60))
                context.fill(pages, with: .color(.white))
                context.stroke(pages, with: .color(Color.cobaltBlue), style: StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round))

                var spine = Path()
                spine.move(to: CGPoint(x: w * 0.50, y: h * 0.44))
                spine.addLine(to: CGPoint(x: w * 0.50, y: h * 0.68))
                context.stroke(spine, with: .color(Color.cobaltBlue.opacity(0.45)), lineWidth: 1.5)
            }
            .frame(width: size, height: size)

            Circle()
                .fill(Color.cobaltBlue)
                .frame(width: 6, height: 6)
                .offset(y: -size * 0.23)
        }
        .frame(width: size, height: size)
    }
}

struct CalendarCalmIllustration: View {
    var size: CGFloat = 56

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.cobaltBlue.opacity(0.09))
                .frame(width: size * 0.82, height: size * 0.82)

            VStack(spacing: 4) {
                Rectangle()
                    .fill(Color.cobaltBlue.opacity(0.28))
                    .frame(width: size * 0.52, height: 6)
                HStack(spacing: 6) {
                    Circle().fill(Color.cobaltBlue).frame(width: 5, height: 5)
                    Circle().fill(Color.cobaltBlue.opacity(0.35)).frame(width: 5, height: 5)
                }
            }
            .frame(width: size * 0.52, height: size * 0.46)
            .background(Color.pageGround)
            .clipShape(RoundedRectangle(cornerRadius: 6))
            .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color.cobaltBlue, lineWidth: 1.8))
        }
        .frame(width: size, height: size)
    }
}

struct StressPulseGraphic: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var travel = false

    var body: some View {
        ZStack(alignment: .leading) {
            Canvas { context, size in
                let w = size.width
                let h = size.height
                let mid = h * 0.56
                var wave = Path()
                wave.move(to: CGPoint(x: 0, y: mid))
                wave.addLine(to: CGPoint(x: w * 0.22, y: mid))
                wave.addLine(to: CGPoint(x: w * 0.30, y: mid - h * 0.16))
                wave.addLine(to: CGPoint(x: w * 0.38, y: mid + h * 0.22))
                wave.addLine(to: CGPoint(x: w * 0.46, y: h * 0.14))
                wave.addLine(to: CGPoint(x: w * 0.54, y: h * 0.86))
                wave.addLine(to: CGPoint(x: w * 0.62, y: mid - h * 0.10))
                wave.addLine(to: CGPoint(x: w * 0.72, y: mid))
                wave.addLine(to: CGPoint(x: w, y: mid))
                context.stroke(wave, with: .color(Color.cobaltBlue.opacity(0.28)), style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
            }
            .frame(width: 72, height: 22)

            Circle()
                .fill(Color.cobaltBlue)
                .frame(width: 5, height: 5)
                .offset(x: (travel && !reduceMotion) ? 67 : 0, y: 1.5)
        }
        .frame(width: 72, height: 22)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.linear(duration: 1.8).repeatForever(autoreverses: false)) {
                travel = true
            }
        }
    }
}
