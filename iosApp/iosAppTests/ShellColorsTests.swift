import SwiftUI
import Testing

@testable import ActivityTracker

/// The catalog's shell colours against Kotlin's `ShellPalette` (ui/app-shell), light and dark, so the iOS card and the Compose shells
/// can't drift apart.
@MainActor
struct ShellColorsTests {
    @Test(arguments: [false, true])
    func catalogColoursAreThePalettes(dark: Bool) {
        let palette = ShellAddChoices.shared.palette(dark: dark)
        let traits = UITraitCollection(userInterfaceStyle: dark ? .dark : .light)
        let catalog: [(String, UIColor, Int64)] = [
            ("dusk", UIColor(resource: .shellDusk), palette.dusk),
            ("duskAttached", UIColor(resource: .shellDuskAttached), palette.duskAttached),
            ("barPast", UIColor(resource: .shellBarPast), palette.barPast),
            ("hairline", UIColor(resource: .shellHairline), palette.hairline),
        ]
        for (name, colour, argb) in catalog {
            var red: CGFloat = 0
            var green: CGFloat = 0
            var blue: CGFloat = 0
            var alpha: CGFloat = 0
            colour.resolvedColor(with: traits).getRed(&red, green: &green, blue: &blue, alpha: &alpha)
            let channels = [alpha, red, green, blue].map { Int(($0 * 255).rounded()) }
            let expected = [24, 16, 8, 0].map { Int((argb >> $0) & 0xFF) }
            #expect(channels == expected, "\(name), dark: \(dark)")
        }
    }
}
