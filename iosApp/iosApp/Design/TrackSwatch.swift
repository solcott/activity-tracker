import SwiftUI

/// A lap track's glyph (segments/lap-tracks): a stadium oval, two straights joined by half circles, as a track's lanes run. Stroked, it is
/// the lap tile's glyph on a track's sign and the swatch's on an activity's Tracks rows.
nonisolated struct LapOval: InsettableShape {
    var inset: CGFloat = 0

    func path(in rect: CGRect) -> Path {
        let shape = rect.insetBy(dx: inset, dy: inset)
        return Path(roundedRect: shape, cornerRadius: min(shape.width, shape.height) / 2, style: .circular)
    }

    func inset(by amount: CGFloat) -> LapOval {
        LapOval(inset: inset + amount)
    }
}

/// A lap track's swatch (segments/lap-tracks), as the shared `TrackSwatch`: a 20-point rounded square in its sign's board colour holding
/// the lap oval in the sign's ink, leading a row of an activity's Tracks card. Which look is Kotlin's (`TrackSession.look`).
struct TrackSwatch: View {
    let look: PlaceSignLook

    @ScaledMetric(relativeTo: .body) private var side: CGFloat = 20

    var body: some View {
        let style = PlaceSignStyle.of(look)
        LapOval()
            .inset(by: 0.75)
            .stroke(style.ink, lineWidth: 1.5)
            .frame(width: side * 0.7, height: side * 0.4)
            .frame(width: side, height: side)
            .background(style.panel, in: RoundedRectangle(cornerRadius: side * 0.25, style: .continuous))
            .accessibilityHidden(true)
    }
}
