import SwiftUI

/// The error colour (DESIGN.md "The Semantic Colours Only Rule"): the system's red, which follows dark mode and Increase Contrast. A failed
/// action, a closed trail or a full list says so in it; a screen never names `.red` itself.
extension ShapeStyle where Self == Color {
    static var error: Color { .red }

    /// Dusk Slate Container (the theme's `secondaryContainer`, from `Color.kt`): a decision banner, and the days between a range's ends.
    static var secondaryContainer: Color { Color(.secondaryContainer) }
}

/// The marks on a route (start, end, a break in recording), copied from the shared UI's `RouteMarkers` so every platform draws the same
/// marks: Material's green 600, red 600 and amber, a semantic palette that carries data, as the zone and grade colours do.
enum RouteColors {
    static let start = Color(red: 0x43 / 255, green: 0xA0 / 255, blue: 0x47 / 255)
    static let end = Color(red: 0xE5 / 255, green: 0x39 / 255, blue: 0x35 / 255)
    static let gap = Color(red: 1, green: 0xA0 / 255, blue: 0)
}
