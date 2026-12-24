import MapKit
import SwiftUI

/// A site's mark on a map (places/explore, DESIGN.md "Map browse"; the shared `PlaceMapMarks`' counterpart): the mark its row leads with
/// on a plate of the surface colour, so it reads on any tiles, ringed in violet while it is the `chosen` one. The rows carry it, so
/// VoiceOver skips it.
struct PlaceMapMark: View {
    let mark: BrowseMark
    let chosen: Bool

    var body: some View {
        let round = mark is BrowseMark.Site
        let plate = RoundedRectangle(cornerRadius: round ? PlaceMapMarks.plate / 2 : 7, style: round ? .circular : .continuous)
        PlaceMark(mark).view
            .frame(width: PlaceMapMarks.plate, height: PlaceMapMarks.plate)
            .background(Color(.systemBackground), in: plate)
            .overlay {
                if chosen {
                    RoundedRectangle(cornerRadius: round ? PlaceMapMarks.plate : 10, style: round ? .circular : .continuous)
                        .stroke(Color(.accent), lineWidth: 3)
                        .padding(-1.5)
                }
            }
            .shadow(color: .black.opacity(0.25), radius: 2, y: 1)
            .accessibilityHidden(true)
    }
}

/// Which sites' marks a map has room for and which one a tap is on.
enum PlaceMapMarks {
    /// A mark's plate, the row's 22-point swatch with a margin, and how near another mark's centre may be.
    static let plate: CGFloat = 27
    /// How far from a mark's centre a tap still takes it, in points: a finger's reach.
    static let tapReach: CGFloat = 22

    /// A mark a map draws and where.
    struct Placed {
        let mark: MapPlaceMark
        let at: CGPoint
    }

    /// Those of `marks` drawn, placed by `place`: the `chosen` one, then each in Kotlin's order (nearest first) that overlaps none
    /// already drawn, the chosen one last so it lies on top.
    static func uncrowded(_ marks: [MapPlaceMark], chosen: String?, place: (GeoPoint) -> CGPoint?) -> [Placed] {
        var kept: [Placed] = []
        for mark in marks.filter({ $0.uri == chosen }) + marks.filter({ $0.uri != chosen }) {
            guard let at = place(mark.point), !kept.contains(where: { hypot($0.at.x - at.x, $0.at.y - at.y) < plate }) else { continue }
            kept.append(Placed(mark: mark, at: at))
        }
        return kept.reversed()
    }

    /// The drawn mark within reach of `point`, the nearest one.
    static func hit(_ drawn: [Placed], at point: CGPoint) -> MapPlaceMark? {
        drawn.map { ($0.mark, hypot($0.at.x - point.x, $0.at.y - point.y)) }.filter { $0.1 <= tapReach }.min { $0.1 < $1.1 }?.0
    }
}

extension MKMapRect {
    /// Where `point` lies on a north-up map `size` points across showing this rect.
    func place(_ point: GeoPoint, size: CGSize) -> CGPoint? {
        guard width > 0, height > 0 else { return nil }
        let at = MKMapPoint(point.coordinate)
        return CGPoint(x: (at.x - minX) / width * size.width, y: (at.y - minY) / height * size.height)
    }

    /// The part of this rect, shown by a map `size` points across, that `edges` leave open.
    func open(_ edges: MapEdges, size: CGSize, _ direction: LayoutDirection) -> MKMapRect {
        guard size.width > 0, size.height > 0 else { return self }
        let across = width / size.width
        let down = height / size.height
        return MKMapRect(
            x: minX + edges.left(direction) * across, y: minY + edges.top * down,
            width: width - (edges.leading + edges.trailing) * across, height: height - (edges.top + edges.bottom) * down)
    }

    /// What a map this rect fills at `size` shows once it is `newSize`, as when a phone turns: the same middle at the same zoom.
    func resized(from size: CGSize, to newSize: CGSize) -> MKMapRect {
        guard size.width > 0, size.height > 0, newSize.width > 0, newSize.height > 0 else { return self }
        let scale = width / size.width
        let resized = MKMapSize(width: newSize.width * scale, height: newSize.height * scale)
        return MKMapRect(origin: MKMapPoint(x: midX - resized.width / 2, y: midY - resized.height / 2), size: resized)
    }

    /// Whether the two are the same place at the same zoom, but for MapKit's rounding.
    func isAbout(_ other: MKMapRect) -> Bool {
        abs(midX - other.midX) < width / 100 && abs(midY - other.midY) < height / 100 && abs(width - other.width) < width / 100
    }

    /// What a map `size` points across shows in all when this rect fills the part `edges` leave open: `open(_:size:_:)` the other way round.
    func whole(_ edges: MapEdges, size: CGSize, _ direction: LayoutDirection) -> MKMapRect {
        let open = CGSize(width: size.width - edges.leading - edges.trailing, height: size.height - edges.top - edges.bottom)
        guard open.width > 0, open.height > 0 else { return self }
        let across = width / open.width
        let down = height / open.height
        return MKMapRect(
            x: minX - edges.left(direction) * across, y: minY - edges.top * down, width: size.width * across, height: size.height * down)
    }
}
