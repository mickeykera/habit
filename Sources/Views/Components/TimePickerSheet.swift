import SwiftUI

/// Pick an hour, then a minute: two taps for most times, without a wheel or a keyboard.
struct TimePickerSheet: View {
    let title: String
    let onConfirm: (HabitReminderTime) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var hour: Int
    @State private var minute: Int
    @State private var pickingHour = true

    init(title: String, initial: HabitReminderTime, onConfirm: @escaping (HabitReminderTime) -> Void) {
        self.title = title
        self.onConfirm = onConfirm
        _hour = State(initialValue: min(max(initial.hour, 0), 23))
        _minute = State(initialValue: min(max(initial.minute, 0), 59))
    }

    private var is24Hour: Bool {
        // "j" becomes a pattern without "a" (AM/PM) when the phone uses a 24-hour clock
        !(DateFormatter.dateFormat(fromTemplate: "j", options: 0, locale: .current) ?? "").contains("a")
    }

    private var shownHour: String { is24Hour ? padded(hour) : "\((hour + 11) % 12 + 1)" }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(title).text(AppType.heading).accessibilityAddTraits(.isHeader)
            HStack(spacing: 8) {
                part(shownHour, name: "Hour", selected: pickingHour) { pickingHour = true }
                Text(":").text(AppType.figure).accessibilityHidden(true)
                part(padded(minute), name: "Minute", selected: !pickingHour) { pickingHour = false }
                if !is24Hour {
                    VStack(spacing: 0) {
                        choice("AM", selected: hour < 12, minHeight: 36) { hour %= 12 }
                        choice("PM", selected: hour >= 12, minHeight: 36) { hour = hour % 12 + 12 }
                    }
                    .frame(width: 60)
                    .background(Color.fieldSurface, in: .rect(cornerRadius: AppLayout.controlRadius))
                    .padding(.leading, 4)
                }
            }

            if pickingHour {
                grid(is24Hour ? Array(0...23) : Array(0...11), selected: is24Hour ? hour : hour % 12) { value in
                    is24Hour ? padded(value) : "\(value == 0 ? 12 : value)"
                } onSelect: { value in
                    hour = is24Hour ? value : value + hour / 12 * 12
                    pickingHour = false
                }
            } else {
                grid(Array(stride(from: 0, to: 60, by: 5)), selected: minute, label: padded) { minute = $0 }
                HStack(spacing: 0) {
                    Text("One minute at a time").text(AppType.label, .secondaryText)
                    Spacer()
                    AppIconButton(icon: "minus", label: "One minute earlier", tint: .cobaltBlue) { minute = (minute + 59) % 60 }
                    AppIconButton(icon: "plus", label: "One minute later", tint: .cobaltBlue) { minute = (minute + 1) % 60 }
                }
            }

            Spacer(minLength: 0)
            HStack(spacing: 8) {
                AppButton("Cancel", kind: .secondary) { dismiss() }
                AppButton("Set time") {
                    onConfirm(HabitReminderTime(hour: hour, minute: minute))
                    dismiss()
                }
            }
        }
        .padding(24)
        .background(Color.cardSurface.ignoresSafeArea())
        .presentationDetents([.height(is24Hour ? 500 : 420), .large])
        .presentationDragIndicator(.visible)
    }

    private func padded(_ value: Int) -> String { value < 10 ? "0\(value)" : "\(value)" }

    private func part(_ text: String, name: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(text)
                .text(AppType.figure, selected ? .cobaltBlue : .primaryText)
                .lineLimit(1)
                .frame(maxWidth: .infinity, minHeight: 72)
                .background(selected ? Color.blueTint : Color.fieldSurface, in: .rect(cornerRadius: AppLayout.controlRadius))
                .overlay {
                    if selected {
                        RoundedRectangle(cornerRadius: AppLayout.controlRadius).strokeBorder(Color.cobaltBlue, lineWidth: 2)
                    }
                }
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(name), \(text)")
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func grid(
        _ options: [Int],
        selected: Int,
        label: @escaping (Int) -> String,
        onSelect: @escaping (Int) -> Void
    ) -> some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 6), spacing: 4) {
            ForEach(options, id: \.self) { value in
                choice(label(value), selected: value == selected) { onSelect(value) }
            }
        }
    }

    private func choice(_ label: String, selected: Bool, minHeight: CGFloat = 46, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .text(AppType.bodyStrong, selected ? .cobaltLabel : .primaryText)
                .lineLimit(1)
                .frame(maxWidth: .infinity, minHeight: minHeight)
                .background(selected ? Color.cobaltBlue : .clear, in: .rect(cornerRadius: 12))
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
