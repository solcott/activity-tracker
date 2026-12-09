import SwiftUI

/// A place sign's colours by its look (ui/card-pages, DESIGN.md "Place sign"), as the shared `PlaceSignColors`: the same in light and dark,
/// since a sign is a sign; the paved and dive signs draw a hairline (`edge`) under them in dark to part them from the sheet.
struct PlaceSignStyle {
    let panel: Color
    let ink: Color
    let muted: Color
    /// The groove or edge lines drawn on the panel.
    let detail: Color
    let edge: Color?

    static func of(_ look: PlaceSignLook) -> PlaceSignStyle {
        switch look {
        case .Trail: trail
        case .Paved: paved
        default: dive
        }
    }

    /// Park brown with cream lettering and a routed groove: a dirt, mixed or unknown trail.
    static let trail = PlaceSignStyle(
        panel: Color(hex: 0x5A3E2B), ink: Color(hex: 0xF3E6C8), muted: Color(hex: 0xD9C6A3),
        detail: Color(hex: 0xD9C6A3).opacity(0.4), edge: nil)
    /// Asphalt with white lettering and edge lines: a paved trail or a road.
    static let paved = PlaceSignStyle(
        panel: Color(hex: 0x2B2B2B), ink: .white, muted: Color(hex: 0xC9C9C9), detail: .white.opacity(0.7), edge: .white.opacity(0.2))
    /// Diver-down navy with white lettering: a dive site.
    static let dive = PlaceSignStyle(
        panel: Color(hex: 0x1A3A8F), ink: .white, muted: Color(hex: 0xC9D4F2), detail: Color(hex: 0xC9D4F2), edge: .white.opacity(0.2))

    /// The paved sign's dashed centre line.
    static let centreLine = Color(hex: 0xF2C200)
    /// The diver-down flag's red.
    static let flagRed = Color(hex: 0xD21F26)
    /// The cream tile a trail sign's rating shapes sit on.
    static let ratingTile = Color(hex: 0xF3E6C8)

    static let side: CGFloat = 16
    /// The top margin, which leaves room for the sheet's grabber.
    static let top: CGFloat = 24
}

extension Color {
    /// An opaque sRGB colour from its 0xRRGGBB value.
    fileprivate init(hex: UInt32) {
        self.init(
            .sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}
