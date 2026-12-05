import SwiftUI

/// An activity's route as the line preview draws it (feed/feed-route-map), on a tile of the system's quaternary fill: each piece
/// of the line in the accent colour, a dashed connector across each break with its stop and resume markers, and the start and end
/// markers, and a highlighted stretch when the shape has one. Where everything goes is Kotlin's (`RouteShape`, which smooths and fits the route the viewer was served into the tile's
/// size); this only strokes it, so the route is drawn on the device and sent nowhere. Asked again whenever the tile's size changes.
struct RouteSketch: View {
    /// The route placed on a tile of a size: the card's `routeShape`.
    let shape: (CGSize) -> RouteShape?
    /// The line outlines an area (a club's home area): dashed in ink, not the accent colour.
    var area = false

    init(area: Bool = false, shape: @escaping (CGSize) -> RouteShape?) {
        self.area = area
        self.shape = shape
    }

    var body: some View {
        Canvas { context, size in
            guard let shape = shape(size) else { return }
            draw(shape, in: &context)
        }
        .background(Color(.quaternarySystemFill))
        .accessibilityHidden(true)
    }

    private func draw(_ shape: RouteShape, in context: inout GraphicsContext) {
        var line = Path()
        for piece in shape.pieces.elements(as: RoutePiece.self) {
            line.addPath(Path(polyline: piece.cgPoints))
        }
        // A second route: dashed in ink under the first, which gets a white casing.
        var second = Path()
        for piece in shape.second.elements(as: RoutePiece.self) {
            second.addPath(Path(polyline: piece.cgPoints))
        }
        if !second.isEmpty {
            context.stroke(second, with: .color(.primary), style: RouteMarkerStyle.secondLine)
            context.stroke(line, with: .color(.white), style: RouteMarkerStyle.casing)
            context.stroke(line, with: .color(.accentColor), style: RouteMarkerStyle.casedLine)
        } else if area {
            context.stroke(line, with: .color(.primary), style: RouteMarkerStyle.areaLine)
        } else {
            context.stroke(line, with: .color(.accentColor), style: RouteMarkerStyle.line)
        }
        // A highlighted stretch (a new segment's) over the line, wider.
        if let highlight = shape.highlight {
            let stretch = Path(polyline: highlight.cgPoints)
            if !stretch.isEmpty {
                context.stroke(stretch, with: .color(RouteMarkerStyle.highlightColor), style: RouteMarkerStyle.highlight)
            }
        }
        let breaks = shape.breaks.elements(as: RouteBreak.self)
        for gap in breaks {
            var connector = Path()
            connector.move(to: gap.stop.cgPoint)
            connector.addLine(to: gap.resume.cgPoint)
            context.stroke(
                connector, with: .color(RouteMarkerStyle.breakColor), style: RouteMarkerStyle.connector)
        }
        for gap in breaks {
            marker(at: gap.stop, fill: RouteMarkerStyle.breakColor, ring: .white, in: &context)
            marker(at: gap.resume, fill: .white, ring: RouteMarkerStyle.breakColor, ringWidth: RouteMarkerStyle.resumeRing, in: &context)
        }
        // A map whose ends are hidden (a dive site's outline) marks neither.
        if let start = shape.start { marker(at: start, fill: RouteMarkerStyle.startColor, ring: .white, in: &context) }
        if let end = shape.end { marker(at: end, fill: RouteMarkerStyle.endColor, ring: .white, in: &context) }
    }

    /// A dot filled with `fill` and ringed with `ring`, as the shared preview draws its markers.
    private func marker(
        at point: ShapePoint, fill: Color, ring: Color, ringWidth: CGFloat = RouteMarkerStyle.ring, in context: inout GraphicsContext
    ) {
        let center = point.cgPoint
        context.fill(Path(ellipseIn: Self.circle(center, RouteMarkerStyle.radius)), with: .color(ring))
        context.fill(Path(ellipseIn: Self.circle(center, RouteMarkerStyle.radius - ringWidth)), with: .color(fill))
    }

    private static func circle(_ center: CGPoint, _ radius: CGFloat) -> CGRect {
        CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)
    }
}
