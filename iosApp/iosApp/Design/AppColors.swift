import SwiftUI

/// The error colour (DESIGN.md "The Semantic Colours Only Rule"): the shared theme's red in light mode, since the system's is only 3.2:1 as
/// text on a grouped page, and the system's in dark mode, where it reads (`AppColorsContrastTests`). A failed action, a closed trail or a
/// full list says so in it; a screen never names `.red` itself.
extension ShapeStyle where Self == Color {
    static var error: Color { Color(.error) }

    /// What reads on the error colour (the theme's `onError`): a label filling a red capsule.
    static var onError: Color { Color(.onError) }

    /// Dusk Slate Container (the theme's `secondaryContainer`, from `Color.kt`): a decision banner, and the days between a range's ends.
    static var secondaryContainer: Color { Color(.secondaryContainer) }
}

/// The marks on a route (start, end, a break in recording), Kotlin's `RouteMarkerColors` so every platform draws the same marks:
/// Material's green 600, red 600 and amber, a semantic palette that carries data, as the zone and grade colours do.
enum RouteColors {
    static let start = Color(argb: RouteMarkerColors.shared.START)
    static let end = Color(argb: RouteMarkerColors.shared.END)
    static let gap = Color(argb: RouteMarkerColors.shared.BREAK)
}

extension Color {
    /// An ARGB value from Kotlin (a shell colour) as an sRGB colour.
    init(argb: Int64) {
        func channel(_ shift: Int64) -> Double { Double((argb >> shift) & 0xFF) / 255 }
        self.init(.sRGB, red: channel(16), green: channel(8), blue: channel(0), opacity: channel(24))
    }

    /// An opaque RGB value from Kotlin (a club's avatar colour) as an sRGB colour.
    init(rgb: Int64) {
        self.init(argb: 0xFF00_0000 | (rgb & 0xFF_FFFF))
    }
}
