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
    func thePodiumsGoldReadsOnDuskAndUnderItsInk(style: UIUserInterfaceStyle) {
        let gold = named("PodiumGoldColor", style)
        let onDusk = contrast(gold, named("ShellDusk", style))
        #expect(onDusk >= 4.5, "PodiumGoldColor on ShellDusk: \(onDusk)")
        let ink = contrast(named("OnPodiumGoldColor", style), gold)
        #expect(ink >= 4.5, "OnPodiumGoldColor on PodiumGoldColor: \(ink)")
    }

    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func theLikeHeartShowsOnTheBackgrounds(style: UIUserInterfaceStyle) {
        for (name, background) in backgrounds(style) {
            let ratio = contrast(named("LikeColor", style), background)
            #expect(ratio >= 3, "LikeColor on \(name): \(ratio)")
        }
    }

    /// A chart's labels and its line read on the panel behind it, on a page and on a card.
    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func aChartReadsOnItsPanel(style: UIUserInterfaceStyle) {
        let card = ("secondarySystemGroupedBackground", system(.secondarySystemGroupedBackground, style))
        for (name, ground) in backgrounds(style) + [card] {
            let panel = over(system(.tertiarySystemFill, style), ground)
            let label = system(.label, style).withAlphaComponent(ChartPanelStyle.mutedOpacity)
            let axis = contrast(over(label, panel), panel)
            #expect(axis >= 4.5, "axis labels on the panel on \(name): \(axis)")
            let line = contrast(named("AccentColor", style), panel)
            #expect(line >= 3, "the line on the panel on \(name): \(line)")
        }
        // A dive's warnings are drawn only on the activity page, whose ground is the plain one.
        let page = over(system(.tertiarySystemFill, style), system(.systemBackground, style))
        let warning = contrast(named("ErrorColor", style), page)
        #expect(warning >= 4.5, "ErrorColor on the panel: \(warning)")
    }

    /// A goal panel's words read on its ground, its fill and the met violet, and the line carrying the fill's edge shows on the ground.
    @Test(arguments: [UIUserInterfaceStyle.light, .dark])
    func aGoalPanelReads(style: UIUserInterfaceStyle) {
        for name in ["GoalPanelColor", "GoalFillColor"] {
            let ground = named(name, style)
            let words = contrast(system(.label, style), ground)
            #expect(words >= 4.5, "label on \(name): \(words)")
            let muted = contrast(over(system(.label, style).withAlphaComponent(ChartPanelStyle.mutedOpacity), ground), ground)
            #expect(muted >= 4.5, "muted label on \(name): \(muted)")
        }
        let met = contrast(.white, named("GoalMetColor", style))
        #expect(met >= 4.5, "white on GoalMetColor: \(met)")
        let line = contrast(named("AccentColor", style), named("GoalPanelColor", style))
        #expect(line >= 3, "the line on the panel: \(line)")
    }

    /// `color`, with its opacity, over an opaque `ground`.
    private func over(_ color: UIColor, _ ground: UIColor) -> UIColor {
        var (red, green, blue, alpha): (CGFloat, CGFloat, CGFloat, CGFloat) = (0, 0, 0, 0)
        var (backRed, backGreen, backBlue, backAlpha): (CGFloat, CGFloat, CGFloat, CGFloat) = (0, 0, 0, 0)
        color.getRed(&red, green: &green, blue: &blue, alpha: &alpha)
        ground.getRed(&backRed, green: &backGreen, blue: &backBlue, alpha: &backAlpha)
        func mix(_ top: CGFloat, _ bottom: CGFloat) -> CGFloat { top * alpha + bottom * (1 - alpha) }
        return UIColor(red: mix(red, backRed), green: mix(green, backGreen), blue: mix(blue, backBlue), alpha: 1)
    }

    /// White of `opacity` over `ground`.
    private func white(_ opacity: Double, over ground: UIColor) -> UIColor { over(.white.withAlphaComponent(opacity), ground) }

    /// Everything on the activity page's violet header reads (feed/activity-page-layout): white and muted white on the dusk and on a badge's
    /// fill, the light violet marks, and the medal as a graphic. No error is drawn there.
    @Test func theActivityHeaderReads() {
        let dusk = UIColor(HeaderColors.ground).resolvedColor(with: UITraitCollection(userInterfaceStyle: .light))
        #expect(
            dusk == UIColor(HeaderColors.ground).resolvedColor(with: UITraitCollection(userInterfaceStyle: .dark)),
            "the header's ground changes with the appearance")
        let badge = white(HeaderColors.badgeOpacity, over: dusk)
        let muted = white(HeaderColors.mutedOpacity, over: dusk)
        let text: [(String, UIColor, UIColor)] = [
            ("white", .white, dusk), ("muted", muted, dusk), ("white on a badge", .white, badge),
            ("marks", named("AccentColor", .dark), dusk),
        ]
        for (name, color, ground) in text {
            let ratio = contrast(color, ground)
            #expect(ratio >= 4.5, "\(name): \(ratio)")
        }
        let medal = contrast(named("LikeColor", .dark), dusk)
        #expect(medal >= 3, "LikeColor on the header: \(medal)")
    }

    /// A profile portrait's words and bar buttons read over any photo (profile/profile-page).
    @Test(arguments: ["white", "black", "mid-grey"])
    func aPortraitsWordsReadOverAnyPhoto(photo: String) {
        let base: Double = photo == "white" ? 1 : photo == "black" ? 0 : 0.5
        let under = UIColor(white: base, alpha: 1)
        let ink = UIColor(HeaderColors.blackViolet)
        let shaded = mix(ink, over: under, at: HeaderColors.shadeOpacity)
        let name = contrast(.white, shaded)
        #expect(name >= 9, "The name over \(photo): \(name)")
        let handle = contrast(mix(.white, over: shaded, at: HeaderColors.mutedOpacity), shaded)
        #expect(handle >= 5, "The handle over \(photo): \(handle)")
        let badge = contrast(.white, mix(.white, over: shaded, at: HeaderColors.badgeOpacity))
        #expect(badge >= 4.5, "A badge over \(photo): \(badge)")
        let button = contrast(.white, mix(ink, over: under, at: HeaderColors.overPhotoOpacity))
        #expect(button >= 4.5, "A bar button over \(photo): \(button)")
    }

    /// `color` at `opacity` over an opaque `ground`.
    private func mix(_ color: UIColor, over ground: UIColor, at opacity: Double) -> UIColor {
        var top: (red: CGFloat, green: CGFloat, blue: CGFloat) = (0, 0, 0)
        var bottom: (red: CGFloat, green: CGFloat, blue: CGFloat) = (0, 0, 0)
        var alpha: CGFloat = 0
        color.getRed(&top.red, green: &top.green, blue: &top.blue, alpha: &alpha)
        ground.getRed(&bottom.red, green: &bottom.green, blue: &bottom.blue, alpha: &alpha)
        func blend(_ front: CGFloat, _ back: CGFloat) -> CGFloat { front * opacity + back * (1 - opacity) }
        return UIColor(
            red: blend(top.red, bottom.red), green: blend(top.green, bottom.green), blue: blend(top.blue, bottom.blue), alpha: 1)
    }
}
