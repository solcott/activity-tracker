import SwiftUI

/// A club header's colours (clubs/club-page, DESIGN.md "Club header"), Kotlin's `ClubHeaderPalette` for the club: its ground, the same light
/// and dark, and its ridge's ranges.
struct ClubColors {
    let ground: Color
    let far: Color
    let middle: Color
    let front: Color
    let sun: Color

    /// Behind a white label over a cover photo: black-violet, dark enough for it over a white one.
    static let overPhoto = Color(red: 0.09, green: 0.06, blue: 0.16).opacity(0.66)

    init(did: String, dark: Bool) {
        let palette = ClubHeaderLook.shared.paletteOf(did: did, dark: dark)
        ground = Color(rgb: Int64(palette.ground))
        far = Color(rgb: Int64(palette.farRange))
        middle = Color(rgb: Int64(palette.middleRange))
        front = Color(rgb: Int64(palette.frontRange))
        sun = Color(rgb: Int64(palette.sun))
    }
}

/// The club's own skyline at the foot of a header with no cover photo: three ranges of straight, broken slopes placed by Kotlin's
/// `ClubRidge`, a wider window showing more of them. On a day with a club event (`sunUp`) the sun stands over the far range, behind it: it
/// rises once a visit, which `risen` remembers for the page. Decoration, so unread.
struct ClubRidgeView: View {
    let did: String
    let colors: ClubColors
    let sunUp: Bool
    @Binding var risen: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// Off in snapshots, which show the sun up.
    @Environment(\.liveMaps) private var live

    /// How far the sun climbs, from behind the range.
    private static let climb: CGFloat = 40

    var body: some View {
        GeometryReader { geometry in
            let size = geometry.size
            let width = Float(size.width)
            let ridge = ClubHeaderLook.shared.ridgeOf(did: did)
            ZStack(alignment: .topLeading) {
                if sunUp, size.width > 0 {
                    let side = CGFloat(ClubRidge.Companion.shared.SUN_SIZE)
                    let up = risen || reduceMotion || !live
                    Circle().fill(colors.sun).frame(width: side, height: side)
                        .position(
                            x: CGFloat(ridge.sunX(width: width)),
                            y: CGFloat(ridge.sunY(width: width, height: Float(size.height))) + (up ? 0 : Self.climb))
                }
                RidgeLine(points: ridge.far(width: width)).fill(colors.far)
                RidgeLine(points: ridge.middle(width: width)).fill(colors.middle)
                RidgeLine(points: ridge.front(width: width)).fill(colors.front)
            }
        }
        .clipped()
        .accessibilityHidden(true)
        .task(id: sunUp) {
            guard sunUp, !risen else { return }
            // Once the header has drawn.
            try? await Task.sleep(for: .milliseconds(250))
            withMotion(.easeOut(duration: 0.6)) { risen = true }
        }
    }
}

/// One range filled down to the foot: `points` are `x, y` pairs, `x` in points and `y` a share of the height from the top.
nonisolated private struct RidgeLine: Shape {
    let points: [Float]

    func path(in rect: CGRect) -> Path {
        var path = Path()
        guard points.count >= 4 else { return path }
        path.move(to: CGPoint(x: rect.minX, y: rect.maxY))
        for index in stride(from: 0, to: points.count - 1, by: 2) {
            path.addLine(to: CGPoint(x: rect.minX + CGFloat(points[index]), y: rect.minY + CGFloat(points[index + 1]) * rect.height))
        }
        path.addLine(to: CGPoint(x: rect.minX + CGFloat(points[points.count - 2]), y: rect.maxY))
        path.closeSubpath()
        return path
    }
}

/// A club's cover photo, cropped to fill its frame. Its place is the club's far range while it loads and the plain ground once it can't be.
struct ClubCover: View {
    let url: String
    let colors: ClubColors
    /// The largest it is drawn.
    let maxSize: CGSize
    /// The URL that couldn't be loaded.
    @Binding var failed: String?

    /// Whether `url` has `failed`; one that can't even be asked for never reports it.
    static func isMissing(_ url: String, failed: String?) -> Bool { failed == url || RemoteImages.request(for: url) == nil }

    var body: some View {
        let missing = Self.isMissing(url, failed: failed)
        Color.clear
            .overlay {
                RemoteImage(url, maxSize: maxSize, failed: { failed = url }) { missing ? colors.ground : colors.far }
            }
            .clipped()
    }
}

/// On a phone, the cover from edge to edge of the screen's top, under the status bar and the page's bar: it goes up with the list and
/// stretches under a pull. A shade over its top keeps the status bar's white clear of a bright photo. Its own view, so a scroll redraws
/// this alone.
struct ClubCoverBehind: View {
    let url: String
    let colors: ClubColors
    let header: ListHeadline

    /// How tall it is, counted from the screen's top.
    static let height: CGFloat = 252
    private static let shade: CGFloat = 110
    /// Dark enough behind the status bar over a white photo, and before iOS 26, whose Back stands on glass, behind the whole bar.
    private static var shadeStops: [Gradient.Stop] {
        let held: CGFloat = if #available(iOS 26.0, *) { 0.4 } else { 0.85 }
        return [
            .init(color: .black.opacity(0.6), location: 0), .init(color: .black.opacity(0.5), location: held),
            .init(color: .clear, location: 1),
        ]
    }
    @State private var failed: String?

    var body: some View {
        let left = max(0, Self.height - header.scrolled)
        GeometryReader { geometry in
            ClubCover(url: url, colors: colors, maxSize: CGSize(width: geometry.size.width, height: Self.height), failed: $failed)
                .frame(height: Self.height + max(0, -header.scrolled))
                .offset(y: -max(0, header.scrolled))
            if !ClubCover.isMissing(url, failed: failed) {
                LinearGradient(stops: Self.shadeStops, startPoint: .top, endPoint: .bottom)
                    .frame(height: min(Self.shade, left))
            }
        }
        .clipped()
        .accessibilityHidden(true)
    }
}
