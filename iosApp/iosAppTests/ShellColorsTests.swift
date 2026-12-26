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
        check(catalog, traits: traits, dark: dark)
    }

    /// The sky's catalog colours against Kotlin's `SkyPalette` (ui/phone-sky).
    @Test(arguments: [false, true])
    func skyColoursAreThePalettes(dark: Bool) {
        let palette = SkyWeekTexts.shared.palette(dark: dark)
        let catalog: [(String, UIColor, Int64)] = [
            ("sky", UIColor(resource: .skyGround), palette.sky),
            ("farRange", UIColor(resource: .skyFarRange), palette.farRange),
            ("nearRange", UIColor(resource: .skyNearRange), palette.nearRange),
            ("onNearRange", UIColor(resource: .skyOnNearRange), palette.onNearRange),
            ("onSky", UIColor(SkyColors.onSky), palette.onSky),
            ("onSkyMuted", UIColor(SkyColors.onSkyMuted), palette.onSkyMuted),
            ("today", UIColor(SkyColors.today), palette.today),
        ]
        check(catalog, traits: UITraitCollection(userInterfaceStyle: dark ? .dark : .light), dark: dark)
    }

    private func check(_ catalog: [(String, UIColor, Int64)], traits: UITraitCollection, dark: Bool) {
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
