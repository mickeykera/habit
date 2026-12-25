import SwiftUI

// MARK: - Design Tokens: Colors

/// Page backgrounds. The ids are stored and synced; keep them in step with WallpaperTheme on Android.
enum WallpaperOption: String, CaseIterable, Identifiable {
    case softGrey = "default"
    case blueMist = "cobalt_mist"
    case mint = "ice_frost"
    case sand = "sky_tint"
    case lilac = "navy_veil"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .softGrey: "Soft grey"
        case .blueMist: "Blue mist"
        case .mint: "Mint"
        case .sand: "Sand"
        case .lilac: "Lilac"
        }
    }

    var isPro: Bool { self != .softGrey }

    var groundColor: Color {
        switch self {
        case .softGrey: Color(rgb: 0xF4F6FA)
        case .blueMist: Color(rgb: 0xE9F0FF)
        case .mint: Color(rgb: 0xE9F6F1)
        case .sand: Color(rgb: 0xF8F3EA)
        case .lilac: Color(rgb: 0xF1EEFB)
        }
    }
}

/// The chosen background. Views that draw `Color.pageGround` follow it by themselves.
/// Only ever changed on the main actor (ContentView, when the stored setting changes).
@Observable
final class Wallpaper: @unchecked Sendable {
    static let shared = Wallpaper()
    var id = UserDefaults.standard.string(forKey: "wallpaperTheme") ?? "default"
}

extension Color {
    init(rgb: UInt32) {
        self.init(
            .sRGB,
            red: Double(rgb >> 16 & 0xFF) / 255,
            green: Double(rgb >> 8 & 0xFF) / 255,
            blue: Double(rgb & 0xFF) / 255
        )
    }

    /// The page behind the cards, as chosen under Settings.
    static var pageGround: Color {
        (WallpaperOption(rawValue: Wallpaper.shared.id) ?? .softGrey).groundColor
    }
    static let cardSurface = Color.white
    /// Fields and quiet buttons on a card
    static let fieldSurface = Color(rgb: 0xF2F4F9)
    /// The unfilled part of bars, rings and switches
    static let trackSurface = Color(rgb: 0xE6EAF2)
    static let hairline = Color(rgb: 0xE8ECF3)
    static let primaryText = Color(rgb: 0x0F1B33)
    static let secondaryText = Color(rgb: 0x46536E)
    static let mutedText = Color(rgb: 0x66718A)
    static let cobaltBlue = Color(rgb: 0x0055FF)
    static let cobaltLabel = Color.white
    static let blueTint = Color(rgb: 0xE7EFFF)
    static let negativeRed = Color(rgb: 0xD92D3A)
    static let redTint = Color(rgb: 0xFDECEE)
    static let positiveGreen = Color(rgb: 0x2C9A53)
}

// MARK: - Type

extension Font {
    /// Host Grotesk at a size that follows the phone's text size setting.
    static func hostGrotesk(_ weight: Font.Weight, size: CGFloat) -> Font {
        let name = switch weight {
        case .bold: "HostGrotesk-Bold"
        case .semibold: "HostGrotesk-SemiBold"
        case .medium: "HostGrotesk-Medium"
        default: "HostGrotesk-Regular"
        }
        return .custom(name, size: size, relativeTo: .body)
    }
}

/// The whole type scale. Same names and sizes as AppType on Android.
enum AppType {
    static let title = Font.hostGrotesk(.bold, size: 28)
    static let figure = Font.hostGrotesk(.bold, size: 34)
    static let heading = Font.hostGrotesk(.semibold, size: 20)
    static let section = Font.hostGrotesk(.semibold, size: 17)
    static let body = Font.hostGrotesk(.regular, size: 16)
    static let bodyStrong = Font.hostGrotesk(.medium, size: 16)
    static let button = Font.hostGrotesk(.semibold, size: 16)
    static let label = Font.hostGrotesk(.regular, size: 14)
    static let labelStrong = Font.hostGrotesk(.semibold, size: 14)
    static let caption = Font.hostGrotesk(.medium, size: 12)
}

extension View {
    /// Font and colour together, so no text is left in the system's black.
    func text(_ font: Font, _ color: Color = .primaryText) -> some View {
        self.font(font).foregroundStyle(color)
    }
}

// MARK: - Motion

extension Animation {
    static let snappySpring = Animation.spring(response: 0.25, dampingFraction: 0.88)
}

struct AppPillButtonStyle: ButtonStyle {
    var pressedScale: CGFloat = 0.97
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? pressedScale : 1)
            .opacity(configuration.isPressed && reduceMotion ? 0.7 : 1)
            .animation(.snappySpring, value: configuration.isPressed)
    }
}
