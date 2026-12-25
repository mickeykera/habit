import SwiftUI

/// Distances and corners used on every screen. Same values as Android.
enum AppLayout {
    static let screenPadding: CGFloat = 20
    static let cardRadius: CGFloat = 18
    static let controlRadius: CGFloat = 14
}

// MARK: - Structure

/// A screen's own title, large and left-aligned, with its actions on the right.
struct ScreenHeader<Actions: View>: View {
    let title: String
    var subtitle: String?
    @ViewBuilder let actions: Actions

    var body: some View {
        HStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 0) {
                Text(title).text(AppType.title)
                if let subtitle { Text(subtitle).text(AppType.label, .secondaryText) }
            }
            .lineLimit(1)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            actions
        }
        .padding(.leading, AppLayout.screenPadding)
        .padding(.trailing, 10)
        .padding(.top, 8)
        .padding(.bottom, 4)
        .frame(minHeight: 64)
    }
}

extension ScreenHeader where Actions == EmptyView {
    init(title: String, subtitle: String? = nil) {
        self.init(title: title, subtitle: subtitle) { EmptyView() }
    }
}

/// A sheet with a title bar, scrolling content and an optional footer that stays in view.
struct SheetPage<Content: View, Footer: View>: View {
    let title: String
    var scrolls = true
    @ViewBuilder let content: Content
    @ViewBuilder let footer: Footer
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Group {
                if scrolls {
                    ScrollView { stack }.scrollDismissesKeyboard(.interactively)
                } else {
                    stack.frame(maxHeight: .infinity, alignment: .top)
                }
            }
            .background(Color.pageGround.ignoresSafeArea())
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if Footer.self != EmptyView.self {
                    VStack(spacing: 8) { footer }
                        .padding(.horizontal, AppLayout.screenPadding)
                        .padding(.vertical, 12)
                        .background(Color.cardSurface.ignoresSafeArea())
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: {
                        Image(systemName: "xmark").font(.system(size: 15, weight: .semibold))
                    }
                    .tint(.primaryText)
                    .accessibilityLabel("Close")
                }
            }
        }
    }

    private var stack: some View {
        VStack(alignment: .leading, spacing: 16) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, AppLayout.screenPadding)
            .padding(.top, 8)
            .padding(.bottom, 24)
    }
}

extension SheetPage where Footer == EmptyView {
    init(title: String, scrolls: Bool = true, @ViewBuilder content: () -> Content) {
        self.init(title: title, scrolls: scrolls, content: content) { EmptyView() }
    }
}

struct AppCard<Content: View>: View {
    var padding: CGFloat = 16
    var spacing: CGFloat = 0
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: spacing) { content }
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.cardSurface, in: .rect(cornerRadius: AppLayout.cardRadius))
    }
}

/// Title of a card or a group of cards, with an optional value or action opposite.
struct SectionTitle<Trailing: View>: View {
    let text: String
    @ViewBuilder let trailing: Trailing

    var body: some View {
        HStack {
            Text(text).text(AppType.section).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            trailing
        }
    }
}

extension SectionTitle where Trailing == EmptyView {
    init(_ text: String) { self.init(text: text) { EmptyView() } }
}

struct RowDivider: View {
    var startInset: CGFloat = 16

    var body: some View {
        Rectangle().fill(Color.hairline).frame(height: 1).padding(.leading, startInset)
    }
}

/// Shown where a list or a chart has nothing to show yet.
struct EmptyState: View {
    let icon: String
    let title: String
    let message: String
    var actionLabel: String?
    var action: () -> Void = {}

    var body: some View {
        VStack(spacing: 0) {
            Image(systemName: icon)
                .font(.system(size: 30, weight: .medium))
                .foregroundStyle(Color.cobaltBlue)
                .frame(width: 72, height: 72)
                .background(Color.blueTint, in: .circle)
                .accessibilityHidden(true)
                .padding(.bottom, 16)
            Text(title).text(AppType.heading).padding(.bottom, 4)
            Text(message).text(AppType.label, .secondaryText).frame(maxWidth: 300)
            if let actionLabel {
                AppButton(actionLabel, fillsWidth: false, action: action).padding(.top, 20)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(24)
    }
}

// MARK: - Buttons

struct AppIconButton: View {
    let icon: String
    let label: String
    var tint: Color = .primaryText
    var active = false
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: 18, weight: .medium))
                .foregroundStyle(isEnabled ? (active ? Color.cobaltBlue : tint) : Color.mutedText.opacity(0.4))
                .frame(width: 40, height: 40)
                .background(active ? Color.blueTint : .clear, in: .circle)
                .frame(width: 44, height: 44)
                .contentShape(.rect)
        }
        .buttonStyle(AppPillButtonStyle(pressedScale: 0.92))
        .accessibilityLabel(label)
    }
}

struct AppButton: View {
    /// Primary for the main action, secondary next to it, quiet for the way out.
    enum Kind { case primary, secondary, quiet }

    let label: String
    var kind: Kind = .primary
    var icon: String?
    var color: Color = .cobaltBlue
    var fillsWidth = true
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    init(
        _ label: String,
        kind: Kind = .primary,
        icon: String? = nil,
        color: Color = .cobaltBlue,
        fillsWidth: Bool = true,
        action: @escaping () -> Void
    ) {
        self.label = label
        self.kind = kind
        self.icon = icon
        self.color = color
        self.fillsWidth = fillsWidth
        self.action = action
    }

    private var foreground: Color {
        guard isEnabled else { return .mutedText }
        return kind == .primary ? .cobaltLabel : color
    }

    private var background: Color {
        switch kind {
        case .primary: isEnabled ? color : .trackSurface
        case .secondary: color == .negativeRed ? .redTint : .blueTint
        case .quiet: .clear
        }
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let icon { Image(systemName: icon).font(.system(size: 16, weight: .semibold)) }
                Text(label).font(AppType.button)
            }
            .foregroundStyle(foreground)
            .padding(.horizontal, 20)
            .padding(.vertical, 10)
            .frame(maxWidth: fillsWidth ? .infinity : nil, minHeight: 50)
            .background(background, in: .rect(cornerRadius: AppLayout.controlRadius))
            .contentShape(.rect)
        }
        .buttonStyle(AppPillButtonStyle())
    }
}

// MARK: - Choices

/// Two to four equal choices in one bar.
struct SegmentedControl<Option: Hashable>: View {
    let options: [Option]
    let selected: Option
    let label: (Option) -> String
    var locked: (Option) -> Bool = { _ in false }
    let onSelect: (Option) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 0) {
            ForEach(options, id: \.self) { option in
                let isSelected = option == selected
                Button { onSelect(option) } label: {
                    HStack(spacing: 4) {
                        Text(label(option)).font(AppType.labelStrong).lineLimit(1).minimumScaleFactor(0.8)
                        if locked(option) {
                            Image(systemName: "lock.fill")
                                .font(.system(size: 10))
                                .foregroundStyle(Color.mutedText)
                                .accessibilityLabel("Pro")
                        }
                    }
                    .foregroundStyle(isSelected ? Color.primaryText : Color.secondaryText)
                    .padding(.horizontal, 6)
                    .frame(maxWidth: .infinity, minHeight: 42)
                    .background(isSelected ? Color.cardSurface : .clear, in: .rect(cornerRadius: 11))
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
        .padding(3)
        .background(Color.trackSurface, in: .rect(cornerRadius: AppLayout.controlRadius))
        .animation(reduceMotion ? nil : .easeOut(duration: 0.15), value: selected)
    }
}

/// A row that opens something. The value on the right says how it is set now.
struct NavRow: View {
    let icon: String
    let title: String
    var value: String?
    var hint: String?
    var tint: Color = .cobaltBlue
    var titleColor: Color = .primaryText
    var showsChevron = true
    var showsPro = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                IconTile(icon: icon, tint: tint, size: 36)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).text(AppType.bodyStrong, titleColor)
                    if let hint { Text(hint).text(AppType.label, .mutedText) }
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                if let value { Text(value).text(AppType.label, .mutedText).lineLimit(1) }
                if showsPro { ProTag() }
                if showsChevron { RowChevron() }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .frame(minHeight: 60)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}

struct RowChevron: View {
    var body: some View {
        Image(systemName: "chevron.right")
            .font(.system(size: 13, weight: .semibold))
            .foregroundStyle(Color.mutedText)
            .accessibilityHidden(true)
    }
}

struct IconTile: View {
    let icon: String
    let tint: Color
    var size: CGFloat = 44

    var body: some View {
        Image(systemName: icon)
            .font(.system(size: size * 0.44, weight: .medium))
            .foregroundStyle(tint)
            .frame(width: size, height: size)
            .background(tint.opacity(0.12), in: .rect(cornerRadius: size * 0.3))
            .accessibilityHidden(true)
    }
}

/// Marks something only Pro members get.
struct ProTag: View {
    var body: some View {
        Text("Pro")
            .text(AppType.caption, .cobaltBlue)
            .padding(.horizontal, 8)
            .padding(.vertical, 2)
            .background(Color.blueTint, in: .capsule)
    }
}

/// A labelled text field. `error` appears under the field it belongs to.
struct AppTextField<Trailing: View>: View {
    let label: String
    @Binding var text: String
    var placeholder = ""
    var error: String?
    var isSecure = false
    var showsLabel = true
    var icon: String?
    var background: Color = .fieldSurface
    var minLines = 1
    @ViewBuilder let trailing: Trailing

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if showsLabel { Text(label).text(AppType.labelStrong, .secondaryText) }
            HStack(alignment: minLines > 1 ? .top : .center, spacing: 10) {
                if let icon {
                    Image(systemName: icon).foregroundStyle(Color.mutedText).accessibilityHidden(true)
                }
                Group {
                    let prompt = Text(placeholder).foregroundStyle(Color.mutedText)
                    if isSecure {
                        SecureField(label, text: $text, prompt: prompt)
                    } else if minLines > 1 {
                        TextField(label, text: $text, prompt: prompt, axis: .vertical).lineLimit(minLines...8)
                    } else {
                        TextField(label, text: $text, prompt: prompt)
                    }
                }
                .text(AppType.body)
                .padding(.vertical, 13)
                trailing
            }
            .padding(.leading, 14)
            .padding(.trailing, Trailing.self == EmptyView.self ? 14 : 4)
            .frame(minHeight: 50)
            .background(background, in: .rect(cornerRadius: AppLayout.controlRadius))
            .overlay {
                if error != nil {
                    RoundedRectangle(cornerRadius: AppLayout.controlRadius).stroke(Color.negativeRed, lineWidth: 1.5)
                }
            }
            if let error { Text(error).text(AppType.label, .negativeRed) }
        }
    }
}

extension AppTextField where Trailing == EmptyView {
    init(
        label: String,
        text: Binding<String>,
        placeholder: String = "",
        error: String? = nil,
        isSecure: Bool = false,
        showsLabel: Bool = true,
        icon: String? = nil,
        background: Color = .fieldSurface,
        minLines: Int = 1
    ) {
        self.init(
            label: label, text: text, placeholder: placeholder, error: error, isSecure: isSecure,
            showsLabel: showsLabel, icon: icon, background: background, minLines: minLines
        ) { EmptyView() }
    }
}

// MARK: - Habits

/// The habit's icon or emoji on its own colour.
struct HabitIconTile: View {
    let icon: String
    let emoji: String?
    let color: HabitColor
    var size: CGFloat = 44

    init(icon: String, emoji: String?, color: HabitColor, size: CGFloat = 44) {
        self.icon = icon
        self.emoji = emoji
        self.color = color
        self.size = size
    }

    init(_ habit: Habit, size: CGFloat = 44) {
        self.init(icon: habit.iconName, emoji: habit.customEmoji, color: habit.color, size: size)
    }

    var body: some View {
        Group {
            if let emoji {
                Text(emoji).font(.system(size: size * 0.5))
            } else {
                Image(systemName: icon)
                    .font(.system(size: size * 0.44, weight: .medium))
                    .foregroundStyle(color.color)
            }
        }
        .frame(width: size, height: size)
        .background(color.tint, in: .rect(cornerRadius: size * 0.3))
        .accessibilityHidden(true)
    }
}

enum CheckState: Sendable {
    case open, done, clean, slipped, skipped

    var spoken: String {
        switch self {
        case .open: "Not done"
        case .done: "Done"
        case .clean: "On track"
        case .slipped: "Slipped"
        case .skipped: "Skipped"
        }
    }
}

/// The round button that checks a habit in. Its rim fills up as an amount is logged.
struct CheckButton: View {
    let state: CheckState
    let progress: Double
    let color: Color
    let label: String
    let action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var base: Color { state == .slipped ? .negativeRed : color }
    private var isFilled: Bool { state == .done || state == .slipped }

    private var glyph: String? {
        switch state {
        case .open: nil
        case .done, .clean: "checkmark"
        case .slipped: "xmark"
        case .skipped: "minus"
        }
    }

    var body: some View {
        Button(action: action) {
            ZStack {
                switch state {
                case .skipped: Circle().fill(Color.trackSurface)
                case .clean: Circle().fill(base.opacity(0.16))
                case .open, .done, .slipped:
                    Circle().fill(base.opacity(0.10))
                    Circle().strokeBorder(base.opacity(0.32), lineWidth: 3)
                    Circle()
                        .inset(by: 1.5)
                        .trim(from: 0, to: min(max(progress, 0), 1))
                        .stroke(base, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    Circle().fill(base).scaleEffect(isFilled ? 1 : 0.6).opacity(isFilled ? 1 : 0)
                }
                if let glyph {
                    Image(systemName: glyph)
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(state == .clean ? base : state == .skipped ? Color.secondaryText : .white)
                }
            }
            .frame(width: 34, height: 34)
            .frame(width: 48, height: 48)
            .contentShape(.circle)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: state)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: progress)
        }
        .buttonStyle(AppPillButtonStyle(pressedScale: 0.9))
        .accessibilityLabel(label)
        .accessibilityValue(state.spoken)
    }
}

// MARK: - Figures

struct ProgressRing<Content: View>: View {
    let progress: Double
    let color: Color
    let size: CGFloat
    let lineWidth: CGFloat
    var track: Color = .trackSurface
    @ViewBuilder let content: Content
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            Circle().inset(by: lineWidth / 2).stroke(track, lineWidth: lineWidth)
            if progress > 0 {
                Circle()
                    .inset(by: lineWidth / 2)
                    .trim(from: 0, to: min(progress, 1))
                    .stroke(color, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                    .rotationEffect(.degrees(-90))
            }
            content
        }
        .frame(width: size, height: size)
        .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: progress)
    }
}

struct ProgressBar: View {
    let progress: Double
    let color: Color
    var height: CGFloat = 8
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Capsule()
            .fill(Color.trackSurface)
            .overlay(alignment: .leading) {
                GeometryReader { geometry in
                    Capsule().fill(color).frame(width: geometry.size.width * min(max(progress, 0), 1))
                }
            }
            .clipShape(.capsule)
            .frame(height: height)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: progress)
            .accessibilityHidden(true)
    }
}

/// A number with what it means under it. Used side by side, so all of them carry equal weight.
struct StatCell: View {
    let value: String
    let label: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(value).text(AppType.heading).lineLimit(1).minimumScaleFactor(0.7)
            Text(label).text(AppType.label, .mutedText)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

/// A person, by their initials.
struct Avatar: View {
    let initials: String
    let color: Color
    var size: CGFloat = 44

    var body: some View {
        Text(initials)
            .text(size > 50 ? AppType.heading : AppType.labelStrong, .white)
            .lineLimit(1)
            .minimumScaleFactor(0.6)
            .frame(width: size, height: size)
            .background(color, in: .circle)
            .accessibilityHidden(true)
    }
}
