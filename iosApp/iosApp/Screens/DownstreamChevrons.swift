import MapKit
import SwiftUI

/// Small chevrons along a whitewater section's or a one-way paddle segment's line (segments/segment-direction, DESIGN.md's downstream
/// chevrons), as the shared `DownstreamChevrons` draws them: filled in the surface colour and edged in ink, pointing the way the line is
/// drawn (downstream), one every 72 points from half a spacing in. The live maps draw them from zoom
/// `MapSegmentLine.DOWNSTREAM_MIN_ZOOM` and only in the region shown; the stand-in sketches always.
enum DownstreamChevrons {
    /// How far apart the chevrons are along a line, in points on screen.
    static let spacing: CGFloat = 72
    /// A chevron's size.
    static let size: CGFloat = 9
    private static let notch: CGFloat = 0.9
    private static let edgeWidth: CGFloat = 1

    /// A chevron's place and the way it points, in radians from +x with y down.
    struct Placed {
        let at: CGPoint
        let angle: Double
    }

    /// The chevrons along `points` one every `spacing` from half a spacing in, each turned to the way the line runs there.
    static func along(_ points: [CGPoint], spacing: CGFloat = spacing) -> [Placed] {
        guard points.count >= 2, spacing > 0 else { return [] }
        var placed: [Placed] = []
        var next = spacing / 2
        var walked: CGFloat = 0
        for (a, b) in zip(points, points.dropFirst()) {
            let length = hypot(b.x - a.x, b.y - a.y)
            guard length > 0 else { continue }
            let angle = atan2(Double(b.y - a.y), Double(b.x - a.x))
            while next <= walked + length {
                let t = (next - walked) / length
                placed.append(Placed(at: CGPoint(x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t), angle: angle))
                next += spacing
            }
            walked += length
        }
        return placed
    }

    /// Strokes the chevrons along `points` (on screen) into a sketch's canvas.
    static func draw(along points: [CGPoint], in context: GraphicsContext, fill: Color, edge: Color) {
        for chevron in along(points) {
            let path = shape(at: chevron.at, angle: chevron.angle)
            context.fill(path, with: .color(fill))
            context.stroke(path, with: .color(edge), style: StrokeStyle(lineWidth: edgeWidth, lineJoin: .round))
        }
    }

    /// One chevron centred on `at`, turned `angle` from +x: an arrowhead with a notched back.
    static func shape(at centre: CGPoint, angle: Double) -> Path {
        let half = size / 2
        var path = Path()
        path.move(to: CGPoint(x: -half, y: -half))
        path.addLine(to: CGPoint(x: half, y: 0))
        path.addLine(to: CGPoint(x: -half, y: half))
        path.addLine(to: CGPoint(x: -half + half * notch, y: 0))
        path.closeSubpath()
        return path.applying(CGAffineTransform(rotationAngle: angle).concatenating(CGAffineTransform(translationX: centre.x, y: centre.y)))
    }

    /// The zoom (Kotlin's and MapLibre's) a map `width` points wide shows over `region`.
    static func zoom(of region: MKCoordinateRegion, width: CGFloat) -> Double {
        guard region.span.longitudeDelta > 0, width > 0 else { return 0 }
        return log2(360 * Double(width) / (MapFrame.Companion.shared.WORLD * region.span.longitudeDelta))
    }

    /// The chevrons a live map draws along `coordinates` while it shows `region` `width` points wide: none below the minimum zoom, and
    /// only those in the region shown, spaced by MapKit's map points at that zoom.
    static func along(_ coordinates: [CLLocationCoordinate2D], region: MKCoordinateRegion?, width: CGFloat) -> [(
        coordinate: CLLocationCoordinate2D, angle: Double
    )] {
        guard let region else { return [] }
        let zoom = zoom(of: region, width: width)
        guard zoom >= MapSegmentLine.Companion.shared.DOWNSTREAM_MIN_ZOOM else { return [] }
        let perPoint = MKMapSize.world.width / (MapFrame.Companion.shared.WORLD * pow(2, zoom))
        let points = coordinates.map { MKMapPoint($0) }.map { CGPoint(x: $0.x, y: $0.y) }
        let shown = MKMapRect(region: region).insetBy(dx: -spacing * perPoint, dy: -spacing * perPoint)
        return along(points, spacing: spacing * perPoint)
            .filter { shown.contains(MKMapPoint(x: $0.at.x, y: $0.at.y)) }
            .map { (MKMapPoint(x: $0.at.x, y: $0.at.y).coordinate, $0.angle) }
    }
}

/// A chevron on a live map, as an annotation: the sketch's shape, drawn about its centre. Decorative, so VoiceOver skips it.
struct DownstreamChevronMark: View {
    let angle: Double

    var body: some View {
        Canvas { context, size in
            let path = DownstreamChevrons.shape(at: CGPoint(x: size.width / 2, y: size.height / 2), angle: angle)
            context.fill(path, with: .color(Color(.systemBackground)))
            context.stroke(path, with: .color(.primary), style: StrokeStyle(lineWidth: 1, lineJoin: .round))
        }
        .frame(width: 14, height: 14)
        .accessibilityHidden(true)
    }
}

/// The chevrons along `lines`, as a live map's annotations, while it shows `region` `width` points wide.
struct DownstreamChevronMarks: MapContent {
    let lines: [[CLLocationCoordinate2D]]
    let region: MKCoordinateRegion?
    let width: CGFloat

    var body: some MapContent {
        let chevrons = lines.flatMap { DownstreamChevrons.along($0, region: region, width: width) }
        ForEach(Array(chevrons.enumerated()), id: \.offset) { _, chevron in
            Annotation("", coordinate: chevron.coordinate, anchor: .center) { DownstreamChevronMark(angle: chevron.angle) }
                .annotationTitles(.hidden)
        }
    }
}

extension MKMapRect {
    /// The map rect a region covers.
    init(region: MKCoordinateRegion) {
        let corner = MKMapPoint(
            CLLocationCoordinate2D(
                latitude: region.center.latitude + region.span.latitudeDelta / 2,
                longitude: region.center.longitude - region.span.longitudeDelta / 2))
        let opposite = MKMapPoint(
            CLLocationCoordinate2D(
                latitude: region.center.latitude - region.span.latitudeDelta / 2,
                longitude: region.center.longitude + region.span.longitudeDelta / 2))
        self.init(x: corner.x, y: corner.y, width: opposite.x - corner.x, height: opposite.y - corner.y)
    }
}
