import SwiftUI

struct CompletionCircle: View {
    let isCompleted: Bool
    var isQuit: Bool = false
    var isSlip: Bool = false

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var showNegative: Bool { isQuit && isSlip }

    var body: some View {
        ZStack {
            if showNegative {
                Circle()
                    .fill(Color.red)
                    .frame(width: 28, height: 28)

                Image(systemName: "xmark")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(Color.cobaltLabel)
                    .contentTransition(.symbolEffect(.replace))
                    .transition(.scale(scale: 0.85).combined(with: .opacity))
            } else if isCompleted {
                Circle()
                    .fill(Color.cobaltBlue)
                    .frame(width: 28, height: 28)

                Image(systemName: "checkmark")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(Color.cobaltLabel)
                    .contentTransition(.symbolEffect(.replace))
                    .transition(.scale(scale: 0.85).combined(with: .opacity))
            } else {
                Circle()
                    .strokeBorder(Color.hairline, lineWidth: 1.5)
                    .frame(width: 28, height: 28)
            }
        }
        .animation(reduceMotion ? .none : .snappySpring, value: isCompleted || showNegative)
        .accessibilityLabel(showNegative ? "Slipped" : (isCompleted ? "Completed" : "Not completed"))
    }
}

#Preview("Incomplete") {
    CompletionCircle(isCompleted: false)
        .padding()
}

#Preview("Completed") {
    CompletionCircle(isCompleted: true)
        .padding()
}
