import SwiftUI

/// Four dots and a number pad. `onComplete` gets the PIN as soon as its last digit is in.
struct PinPad: View {
    static let length = 4

    var onDigit: () -> Void = {}
    let onComplete: (String) -> Void
    @State private var pin = ""
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        VStack(spacing: 28) {
            HStack(spacing: 18) {
                ForEach(0..<Self.length, id: \.self) { index in
                    Circle().fill(index < pin.count ? Color.cobaltBlue : Color(rgb: 0xCAD2E0)).frame(width: 16, height: 16)
                }
            }
            .accessibilityElement()
            .accessibilityLabel("\(pin.count) of \(Self.length) digits entered")

            VStack(spacing: 12) {
                ForEach([["1", "2", "3"], ["4", "5", "6"], ["7", "8", "9"], ["", "0", "del"]], id: \.self) { row in
                    HStack(spacing: 20) {
                        ForEach(row, id: \.self) { key in padKey(key) }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func padKey(_ key: String) -> some View {
        switch key {
        case "":
            Color.clear.frame(width: 72, height: 72)
        case "del":
            Button { pin = String(pin.dropLast()) } label: {
                Image(systemName: "delete.left")
                    .font(.system(size: 22, weight: .medium))
                    .foregroundStyle(pin.isEmpty ? Color.mutedText.opacity(0.4) : Color.secondaryText)
                    .frame(width: 72, height: 72)
                    .contentShape(.circle)
            }
            .buttonStyle(AppPillButtonStyle(pressedScale: 0.92))
            .disabled(pin.isEmpty)
            .accessibilityLabel("Delete digit")
        default:
            Button { press(key) } label: {
                Text(key)
                    .text(AppType.title, isEnabled ? .primaryText : .mutedText)
                    .frame(width: 72, height: 72)
                    .background(Color.cardSurface, in: .circle)
            }
            .buttonStyle(AppPillButtonStyle(pressedScale: 0.92))
        }
    }

    private func press(_ digit: String) {
        guard isEnabled, pin.count < Self.length else { return }
        onDigit()
        pin += digit
        if pin.count == Self.length {
            let entered = pin
            pin = ""
            onComplete(entered)
        }
    }
}
