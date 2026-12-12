import SwiftUI

/// The app shells' colours (ui/app-shell, DESIGN.md "App shells"): dusk for the Your week card's ground, Ridgeline Violet for Add and a
/// selected destination, the near range's violet for past days' bars. Those that change with the appearance are catalog colours
/// (`ShellDusk`, `ShellDuskAttached`, `ShellBarPast`, `ShellHairline`), which a Swift test holds to Kotlin's `ShellPalette`, the values the
/// Compose shells draw with too; the rest are the same in light and dark and are read from the palette itself.
enum ShellColors {
    static let dusk = Color(.shellDusk)
    static let duskAttached = Color(.shellDuskAttached)
    static let barPast = Color(.shellBarPast)
    /// Floating dusk's 1px edge on a dark page; clear on a light one.
    static let hairline = Color(.shellHairline)

    private static let palette = ShellAddChoices.shared.palette(dark: false)
    static let selected = color(palette.selected)
    static let onDusk = color(palette.onDusk)
    static let barToday = color(palette.barToday)
    static let barEmpty = color(palette.barEmpty)
    static let barFuture = color(palette.barFuture)

    /// Secondary text on dusk, a touch fainter in dark mode.
    static func onDuskMuted(_ scheme: ColorScheme) -> Color {
        color(ShellAddChoices.shared.palette(dark: scheme == .dark).onDuskMuted)
    }

    /// An ARGB value from Kotlin as a colour.
    static func color(_ argb: Int64) -> Color {
        Color(.sRGB, red: channel(argb, 16), green: channel(argb, 8), blue: channel(argb, 0), opacity: channel(argb, 24))
    }

    static func channel(_ argb: Int64, _ shift: Int64) -> Double {
        Double((argb >> shift) & 0xFF) / 255
    }
}
