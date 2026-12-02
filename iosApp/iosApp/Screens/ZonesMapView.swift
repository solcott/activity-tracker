import MapKit
import SwiftUI

/// Privacy zones' map (profile/privacy-zones): each zone as a dashed ink circle at its stored, offset centre with its radius, labelled
/// with its name, framed to show every circle whole as Kotlin's `ZonesMap.frame` does. Static, so a drag scrolls the page. Outside a
/// signed-in session (`\.liveMaps`) it draws the circles on a plain ground instead, so previews and snapshots load no tiles.
struct ZonesMapView: View {
    let map: ZonesMap
    var height: CGFloat = 200

    @Environment(\.liveMaps) private var liveMaps
    @State private var position: MapCameraPosition = .automatic
    @State private var size: CGSize = .zero

    private var circles: [KotlinMapCircle] { map.circles.elements(as: KotlinMapCircle.self) }

    var body: some View {
        Group {
            if liveMaps { live } else { ZonesSketch(map: map) }
        }
        .frame(height: height)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(.privacyZonesMapDescription))
    }

    private var live: some View {
        Map(position: $position, interactionModes: []) {
            ForEach(Array(circles.enumerated()), id: \.offset) { _, circle in
                MapKit.MapCircle(center: coordinate(circle.center), radius: CLLocationDistance(circle.radiusMeters))
                    .foregroundStyle(.clear)
                    .stroke(Color.primary, style: StrokeStyle(lineWidth: 2, dash: [6, 4]))
                Annotation(AppStrings.string(circle.label), coordinate: coordinate(circle.center), anchor: .center) {
                    ZoneLabel(text: circle.label)
                }
                .annotationTitles(.hidden)
            }
        }
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: { newSize in
            size = newSize
            frame()
        }
        .onChange(of: map.key) { frame() }
    }

    /// Frames every circle as Kotlin does, in the map's current size.
    private func frame() {
        guard size.width > 0, size.height > 0 else { return }
        position = .rect(MapCamera.rect(map.frame(width: size.width, height: size.height), size: size))
    }

    private func coordinate(_ point: GeoPoint) -> CLLocationCoordinate2D {
        CLLocationCoordinate2D(latitude: point.lat, longitude: point.lng)
    }
}

/// A zone's name over the map, on the surface so it reads over any tiles.
private struct ZoneLabel: View {
    let text: any AppText

    var body: some View {
        Text(text)
            .font(.caption.weight(.medium))
            .padding(.horizontal, 4)
            .background(.background.opacity(0.85), in: RoundedRectangle(cornerRadius: 4))
    }
}

/// The circles drawn on a plain ground where no tiles load, placed as Kotlin's frame places them (`MapFrame.project`).
struct ZonesSketch: View {
    let map: ZonesMap

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            let height = proxy.size.height
            let frame = map.frame(width: width, height: height)
            let circles = map.circles.elements(as: KotlinMapCircle.self)
            ZStack(alignment: .topLeading) {
                Color(uiColor: .tertiarySystemFill)
                Canvas { context, _ in
                    for circle in circles {
                        var path = Path()
                        for (index, point) in circle.ring(steps: 64).elements(as: GeoPoint.self).enumerated() {
                            let at = frame.project(point: point, width: width, height: height)
                            let spot = CGPoint(x: at.x, y: at.y)
                            if index == 0 { path.move(to: spot) } else { path.addLine(to: spot) }
                        }
                        path.closeSubpath()
                        context.stroke(path, with: .color(.primary), style: StrokeStyle(lineWidth: 2, dash: [6, 4]))
                    }
                }
                ForEach(Array(circles.enumerated()), id: \.offset) { _, circle in
                    let at = frame.project(point: circle.center, width: width, height: height)
                    ZoneLabel(text: circle.label).position(x: at.x, y: at.y)
                }
            }
        }
    }
}
