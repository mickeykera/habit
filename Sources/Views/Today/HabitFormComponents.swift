import SwiftUI

/// One panel holding related settings; rows inside are separated by `FormDivider`.
struct FormPanel<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.cardSurface)
            .clipShape(.rect(cornerRadius: AppLayout.cardRadius))
    }
}

struct FormDivider: View {
    var startInset: CGFloat = 66
    var body: some View { RowDivider(startInset: startInset) }
}

struct FormChip: View {
    let label: String
    var selected = false
    var background: Color = .fieldSurface
    var selectedColor: Color = .cobaltBlue
    var fillsWidth = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .text(AppType.labelStrong, selected ? .cobaltLabel : .primaryText)
                .lineLimit(1)
                .padding(.horizontal, fillsWidth ? 4 : 14)
                .frame(minWidth: fillsWidth ? 0 : 48, maxWidth: fillsWidth ? .infinity : nil, minHeight: 38)
                .background(selected ? selectedColor : background, in: .capsule)
                .frame(minHeight: 46)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// A single line of chips that scrolls sideways, aligned with the panel's edge.
struct ChipStrip<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) { content }
                .padding(.horizontal, 16)
        }
    }
}

/// A setting that shows its current value and opens in place.
struct ExpandingRow<Content: View>: View {
    let icon: String
    var tint: Color = .cobaltBlue
    let label: String
    let value: String
    let expanded: Bool
    let onToggle: () -> Void
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button(action: onToggle) {
                HStack(spacing: 14) {
                    IconTile(icon: icon, tint: tint, size: 36)
                    Text(label).text(AppType.bodyStrong).layoutPriority(1)
                    Spacer(minLength: 0)
                    Text(value).text(AppType.label, expanded ? .cobaltBlue : .mutedText).lineLimit(1)
                    Image(systemName: "chevron.down")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(Color.mutedText)
                        .rotationEffect(.degrees(expanded ? 180 : 0))
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .frame(minHeight: 60)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(label)
            .accessibilityValue(value)
            .accessibilityHint(expanded ? "Closes the options" : "Shows the options")

            if expanded {
                VStack(alignment: .leading, spacing: 8) { content }
                    .padding(.bottom, 12)
                    .transition(.opacity)
            }
        }
    }
}

struct SwitchRow: View {
    let icon: String
    let label: String
    var hint: String?
    var tint: Color = .cobaltBlue
    @Binding var isOn: Bool

    var body: some View {
        Toggle(isOn: $isOn) {
            HStack(spacing: 14) {
                IconTile(icon: icon, tint: tint, size: 36)
                VStack(alignment: .leading, spacing: 0) {
                    Text(label).text(AppType.bodyStrong)
                    if let hint { Text(hint).text(AppType.label, .mutedText) }
                }
            }
        }
        .tint(.cobaltBlue)
        .padding(.horizontal, 16)
        .padding(.vertical, 6)
        .frame(minHeight: 60)
    }
}

/// A filled field for use inside an open row.
struct InlineField: View {
    let placeholder: String
    @Binding var text: String
    var isNumber = false

    var body: some View {
        TextField(placeholder, text: $text, prompt: Text(placeholder).foregroundStyle(Color.mutedText))
            .text(AppType.body)
            .keyboardType(isNumber ? .numberPad : .default)
            .padding(.horizontal, 14)
            .frame(minHeight: 48)
            .background(Color.fieldSurface, in: .rect(cornerRadius: AppLayout.controlRadius))
    }
}

struct DayToggle: View {
    let label: String
    let description: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .text(AppType.labelStrong, selected ? .cobaltLabel : .primaryText)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(selected ? Color.cobaltBlue : .clear, in: .capsule)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(description)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// The eight habit colours in one row.
struct ColorRow: View {
    let selected: HabitColor
    let onSelect: (HabitColor) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(HabitColor.allCases) { option in
                Button { onSelect(option) } label: {
                    ZStack {
                        Circle().fill(option.color).frame(width: 28, height: 28)
                        if option == selected {
                            Image(systemName: "checkmark").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                        }
                    }
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(option.label)
                .accessibilityAddTraits(option == selected ? .isSelected : [])
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
    }
}

/// How much: a number that can be typed, stepped or picked, and the unit it is measured in.
/// `periodLabel` reads after the unit, e.g. "a day".
struct AmountControl: View {
    let title: String
    let periodLabel: String
    @Binding var amount: Int
    @Binding var unit: String

    @State private var text = ""
    /// A typed number is the user's own choice and survives a change of unit.
    @State private var wasTyped = false
    @State private var showOtherUnit = false
    @FocusState private var isFocused: Bool

    var body: some View {
        FormPanel {
            Text(title)
                .text(AppType.section)
                .padding(.horizontal, 16)
                .padding(.top, 14)

            HStack {
                stepButton("minus", label: "Less", enabled: amount > 1) {
                    pick(HabitAmount.decrease(amount, unit: unit))
                }
                VStack(spacing: 0) {
                    TextField("\(amount)", text: $text)
                        .text(AppType.figure)
                        .multilineTextAlignment(.center)
                        .keyboardType(.numberPad)
                        .focused($isFocused)
                        .accessibilityLabel("\(title) amount")
                    Text("\(unitLabel) \(periodLabel)")
                        .text(AppType.label, .secondaryText)
                        .lineLimit(1)
                }
                stepButton("plus", label: "More", enabled: amount < HabitAmount.maximum) {
                    pick(HabitAmount.increase(amount, unit: unit))
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)

            ChipStrip {
                ForEach(HabitAmount.quickPicks(for: unit), id: \.self) { value in
                    FormChip(label: value.formatted(), selected: amount == value) { pick(value) }
                }
            }

            Text("Measured in")
                .text(AppType.labelStrong, .secondaryText)
                .padding(.horizontal, 16)
                .padding(.top, 14)

            ChipStrip {
                ForEach(HabitAmount.units, id: \.self) { option in
                    FormChip(label: option, selected: !showOtherUnit && unit.lowercased() == option) {
                        isFocused = false
                        showOtherUnit = false
                        unit = option
                        if !wasTyped { amount = HabitAmount.standard(for: option) }
                    }
                }
                FormChip(label: "Other", selected: showOtherUnit) {
                    guard !showOtherUnit else { return }
                    showOtherUnit = true
                    unit = ""
                }
            }

            if showOtherUnit {
                InlineField(placeholder: "Unit, e.g. laps", text: $unit)
                    .padding(.horizontal, 16)
                    .padding(.top, 4)
            }
            Color.clear.frame(height: 12)
        }
        .onAppear { text = "\(amount)" }
        .onChange(of: amount) { _, new in
            if Int(text) != new { text = "\(new)" }
        }
        .onChange(of: unit, initial: true) { _, new in
            // Also covers an edited habit whose unit isn't one of the chips
            if !new.isEmpty, !HabitAmount.units.contains(new.lowercased()) { showOtherUnit = true }
        }
        .onChange(of: text) { _, new in
            let digits = String(new.filter(\.isNumber).prefix(5))
            if digits != new { text = digits }
            guard isFocused, let value = Int(digits), value > 0, value != amount else { return }
            wasTyped = true
            amount = value
        }
        .onChange(of: isFocused) { _, focused in
            // Typing replaces the old number; leaving it empty brings that number back
            text = focused ? "" : "\(amount)"
        }
    }

    private var unitLabel: String {
        let name = unit.isEmpty ? "times" : unit
        return amount == 1 && name == "times" ? "time" : name
    }

    private func pick(_ value: Int) {
        isFocused = false
        wasTyped = false
        amount = value
    }

    private func stepButton(
        _ symbol: String,
        label: String,
        enabled: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 20, weight: .medium))
                .foregroundStyle(enabled ? Color.cobaltBlue : Color.mutedText.opacity(0.45))
                .frame(width: 52, height: 52)
                .background(Color.fieldSurface, in: .circle)
        }
        .buttonStyle(AppPillButtonStyle())
        .disabled(!enabled)
        .accessibilityLabel(label)
    }
}
