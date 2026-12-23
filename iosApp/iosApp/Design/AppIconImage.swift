import SwiftUI

extension Image {
    /// One of the app's chrome icons, as its SF Symbol: the filled one for a selected or active state. Like any symbol, it takes the
    /// size of the text around it and the colour its view gives it.
    init(_ icon: AppIcon, filled: Bool = false) {
        self.init(systemName: filled ? icon.filledSymbol : icon.symbol)
    }

    /// An icon whose symbol lights as much of itself as `value` says, from 0 to 1, such as `signalBars`.
    init(_ icon: AppIcon, value: Double) {
        self.init(systemName: icon.symbol, variableValue: value)
    }
}

/// One of the shared UI's vendored drawables, by its name there (dev/ios-native-resources), fitted in a square `side` points wide: a
/// template image, so it takes the colour its view gives it. Each is a vector the asset catalog would rasterise once, at whichever size
/// it was first drawn, and scale that for every other size, so how an icon looked hung on what had been drawn before it. This draws
/// the vector at exactly this side and the screen's scale instead, and keeps that bitmap for the next view of the same size.
struct DrawableImage: View {
    let name: String
    let side: CGFloat
    @Environment(\.displayScale) private var scale

    var body: some View {
        Image(uiImage: DrawableRaster.image(name, side: side, scale: scale))
            .renderingMode(.template)
            .frame(width: side, height: side)
    }
}

/// The drawables `DrawableImage` has drawn, one bitmap for each name, side and scale.
@MainActor
private enum DrawableRaster {
    private static let cache = NSCache<NSString, UIImage>()

    static func image(_ name: String, side: CGFloat, scale: CGFloat) -> UIImage {
        let key = "\(name)|\(side)|\(scale)" as NSString
        if let cached = cache.object(forKey: key) { return cached }
        guard let vector = UIImage(named: "Drawable/\(name)"), side > 0 else { return UIImage() }
        let format = UIGraphicsImageRendererFormat()
        format.scale = scale
        format.opaque = false
        let fit = min(side / vector.size.width, side / vector.size.height)
        let drawn = CGSize(width: vector.size.width * fit, height: vector.size.height * fit)
        let image = UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { _ in
            vector.draw(in: CGRect(origin: CGPoint(x: (side - drawn.width) / 2, y: (side - drawn.height) / 2), size: drawn))
        }.withRenderingMode(.alwaysTemplate)
        cache.setObject(image, forKey: key)
        return image
    }
}

/// A sport's image, as the shared UI draws it: its sub-sport's, else its sport's, else a generic one. Which image is Kotlin's
/// `SportIconNames`, the rule the shared UI follows too. It grows with the text beside it.
struct SportIcon: View {
    private let name: String
    @ScaledMetric private var size: CGFloat

    init(_ type: KotlinActivityType, size: CGFloat = 24) {
        name = SportImages.shared.of(type: type)
        _size = ScaledMetric(wrappedValue: size, relativeTo: .body)
    }

    var body: some View {
        DrawableImage(name: name, side: size)
            // Decorative: it always sits beside the type's name.
            .accessibilityHidden(true)
    }
}

/// One of the shared UI's vendored drawables as a small muted icon beside a line of text (a ski run's or lift's image, an event's sport):
/// 20 points at the headline's size, growing with it, and decorative, since the text beside it says what it is.
struct DrawableIcon: View {
    let name: String
    @ScaledMetric(relativeTo: .headline) private var size: CGFloat = 20

    var body: some View {
        DrawableImage(name: name, side: size)
            .foregroundStyle(.secondary)
            .accessibilityHidden(true)
    }
}
