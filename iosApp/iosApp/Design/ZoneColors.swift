import SwiftUI

/// Training zones' fixed palette (DESIGN.md "Training zones"), as the shared `ZoneBars` colours them. Which tone a zone takes is Kotlin's
/// (`ZoneTone.of`, carried by each `ZoneRow`); this only says what colour each tone is. Each is a catalog colour, at Material's 400 tone
/// on a light surface and its 300 tone on a dark one, as the grade bands step.
enum ZoneColors {
    static func color(_ tone: ZoneTone) -> Color {
        switch tone {
        case .Recovery: Color(.zoneRecovery)
        case .Blue: Color(.zoneBlue)
        case .Green: Color(.zoneGreen)
        case .Yellow: Color(.zoneYellow)
        case .Orange: Color(.zoneOrange)
        case .Red: Color(.zoneRed)
        case .Purple: Color(.zonePurple)
        }
    }

    /// The text on a zone's colour (DESIGN.md "Zone blocks"): ink, or white where Kotlin says ink falls short (`ZoneBand`).
    static func ink(_ tone: ZoneTone, _ scheme: ColorScheme) -> Color {
        ZoneBand.shared.takesLightInk(tone: tone, darkTheme: scheme == .dark) ? .white : Color(white: 0x1C / 255)
    }

    /// The hairline a zone's bar or dot takes on a light surface, where the lighter tones (yellow, green, grey) sit under 3:1 against it,
    /// so its edge still reads (WCAG 1.4.11): black at 45%, as the shared `ZoneBars` draws it. None on a dark one.
    static func edge(_ scheme: ColorScheme) -> Color { scheme == .light ? Color.black.opacity(0.45) : .clear }
}
