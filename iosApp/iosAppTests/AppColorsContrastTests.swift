import Testing
import UIKit

@testable import ActivityTracker

/// The colours the app defines itself read on what they sit on, in light and dark (ui/accessibility): text 4.5:1, the like heart 3:1
/// (WCAG 2.2 AA). They are read from the asset catalog, so the test checks what ships; system colours are Apple's to keep readable.
@MainActor
struct AppColorsContrastTests {

    private func named(_ name: String, _ style: UIUserInterfaceStyle) -> UIColor {
        let color = UIColor(named: name)
        #expect(color != nil, "No colour \(name) in the asset catalog")
        return (color ?? .clear).resolvedColor(with: UITraitCollection(userInterfaceStyle: style))
    }

    private func system(_ color: UIColor, _ style: UIUserInterfaceStyle) -> UIColor {
        color.resolvedColor(with: UITraitCollection(userInterfaceStyle: style))
    }

    private func luminance(_ color: UIColor) -> Double {
        var red: CGFloat = 0
        var green: CGFloat = 0
        var blue: CGFloat = 0
        var alpha: CGFloat = 0
        color.getRed(&red, green: &green, blue: &blue, alpha: &alpha)
        func linear(_ channel: CGFloat) -> Double {
            let value = Double(min(max(channel, 0), 1))
            return value <= 0.039_28 ? value / 12.92 : pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
    }

    private func contrast(_ first: UIColor, _ second: UIColor) -> Double {
        let (one, two) = (luminance(first), luminance(second))
        return (max(one, two) + 0.05) / (min(one, two) + 0.05)
    }

    private func backgrounds(_ style: UIUserInterfaceStyle) -> [(String, UIColor)] {
        [("systemBackground", system(.systemBackground, style)), ("systemGroupedBackground", system(.systemGroupedBackground, style))]
    }

    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func theAccentAndItsLabelRead(style: UIUserInterfaceStyle) {
        let ratio = contrast(named("OnAccentColor", style), named("AccentColor", style))
        #expect(ratio >= 4.5, "OnAccentColor on AccentColor: \(ratio)")
    }

    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func theAccentReadsAsTextOnTheBackgrounds(style: UIUserInterfaceStyle) {
        for (name, background) in backgrounds(style) {
            let ratio = contrast(named("AccentColor", style), background)
            #expect(ratio >= 4.5, "AccentColor on \(name): \(ratio)")
        }
    }

    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func theErrorColourAndItsLabelRead(style: UIUserInterfaceStyle) {
        let error = named("ErrorColor", style)
        let row = ("secondarySystemGroupedBackground", system(.secondarySystemGroupedBackground, style))
        for (name, background) in backgrounds(style) + [row] {
            let ratio = contrast(error, background)
            #expect(ratio >= 4.5, "ErrorColor on \(name): \(ratio)")
        }
        let label = contrast(named("OnErrorColor", style), error)
        #expect(label >= 4.5, "OnErrorColor on ErrorColor: \(label)")
    }

    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func labelsReadOnTheSecondaryContainer(style: UIUserInterfaceStyle) {
        let ratio = contrast(system(.label, style), named("SecondaryContainerColor", style))
        #expect(ratio >= 4.5, "label on SecondaryContainerColor: \(ratio)")
    }

    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func theLikeHeartShowsOnTheBackgrounds(style: UIUserInterfaceStyle) {
        for (name, background) in backgrounds(style) {
            let ratio = contrast(named("LikeColor", style), background)
            #expect(ratio >= 3, "LikeColor on \(name): \(ratio)")
        }
    }
}
