import MapKit
import SwiftUI

/// Many segments on the system's map, panned and zoomed north-up (segments/segment-browse, ui/ios-design-system): runs in their rating
/// level's colour on its casing with the levels' legend in the top-leading corner (segments/trail-ratings, `TrailRatingStyle`), lifts thin, dashed and muted, and the selected run highlighted over them, in Kotlin's drawing order (`SegmentsMap`,
/// which the shared map's stand-in asks too). A tap selects the run Kotlin finds nearest within a finger's width (`SegmentsMap.nearest`),
/// or clears the choice; each time the map stops it reports what it shows; each new camera request moves it once.
///
/// Where the map was left and which request it took last are kept in `memory`, which the page that holds the map keeps, so a map made
/// again, coming back to Segments mode, opens where it was left rather than where it was first sent, as the shared map's saved camera does.
/// Outside a signed-in session (`\.liveMaps`) it draws the lines on a plain tile instead, so previews and snapshots fetch nothing.
struct SegmentsMapView: View {
    let map: SegmentsMap
    let camera: MapCameraRequest?
    let memory: SegmentsMapMemory
    let onViewport: (MapViewport) -> Void
    let onSelect: (String?) -> Void
    /// A place the map marks without moving, such as the spot a trail profile's readout marks (segments/path-profile).
    var marker: GeoPoint?
    /// The lines riders say are closed (segments/trail-reports), each labelled Closed at its middle, in words as well as colour.
    var closed: Set<String> = []
    /// How much of the map's top and bottom something lies over (the bars, the Trail page's sheet), so a camera request frames its
    /// place in the rest.
    var coveredTop: CGFloat = 0
    var coveredBottom: CGFloat = 0
    /// The same of its sides (Explore's panel or side list, and what the screen itself cuts off beside them).
    var coveredLeading: CGFloat = 0
    var coveredTrailing: CGFloat = 0
    /// Whether the levels' legend shows in the top-leading corner; browse leaves it out, its rows' swatches carrying the level.
    var legend = true
    /// Whether a selected or hovered run keeps its own colour on its casing over a wide violet halo (browse), not the accent colour.
    var selectionHalo = false
    /// Recenter on the map's bottom trailing corner, labelled `recenterLabel`, or none.
    var onRecenter: (() -> Void)?
    var recenterLabel: (any AppText)?
    /// Amenity discs (places/amenities), drawn under a street-level span and the selected one always; a tap within a disc's reach sends
    /// `onAmenity` with its id rather than selecting a line.
    var amenityMarks: [AmenityMark] = []
    var onAmenity: ((String) -> Void)?
    /// Sites' marks at their places (places/explore), those that would overlap dropped but never `chosenPlace`'s; a tap on one sends
    /// `onSelect` with its URI, as its outline does.
    var placeMarks: [MapPlaceMark] = []
    var chosenPlace: String?
    /// What hides the map's edges from the area it reports (Explore's sheet or panel), or nil for a map that reports all it shows.
    var browsed: MapEdges?
    /// Whether what lies over the map has been measured; until then it takes no camera request and reports nothing.
    var placed = true

    @Environment(\.liveMaps) private var liveMaps

    var body: some View {
        Group {
            if liveMaps {
                LiveSegmentsMap(
                    map: map, camera: camera, memory: memory, onViewport: onViewport, onSelect: onSelect, marker: marker,
                    closed: closed,
                    covered: MapEdges(
                        top: coveredTop, bottom: coveredBottom, leading: coveredLeading, trailing: coveredTrailing),
                    selectionHalo: selectionHalo, amenityMarks: amenityMarks, onAmenity: onAmenity, placeMarks: placeMarks,
                    chosenPlace: chosenPlace, browsed: browsed, placed: placed)
            } else if let browsed {
                // Framed in the part left open, as the live map frames it.
                SegmentsSketch(
                    map: map, closed: closed, selectionHalo: selectionHalo, amenityMarks: amenityMarks, placeMarks: placeMarks,
                    chosenPlace: chosenPlace
                )
                .padding(.top, browsed.top).padding(.bottom, browsed.bottom).padding(.leading, browsed.leading)
                .padding(.trailing, browsed.trailing)
                .background(Color(.quaternarySystemFill))
            } else {
                SegmentsSketch(
                    map: map, closed: closed, coveredTop: coveredTop, coveredBottom: coveredBottom, selectionHalo: selectionHalo,
                    amenityMarks: amenityMarks
                )
                .background(Color(.quaternarySystemFill))
            }
        }
        .overlay(alignment: .topLeading) {
            if legend { RatingLegendView(map: map).padding(8).padding(.top, coveredTop) }
        }
        .overlay(alignment: .bottomTrailing) {
            if let onRecenter, let recenterLabel {
                AppIconButton(.recenter, label: recenterLabel, action: onRecenter)
                    .floatingControl(in: Circle())
                    .padding(8)
                    .padding(.bottom, coveredBottom)
                    .padding(.trailing, coveredTrailing)
            }
        }
    }
}

/// How much of a map's edges something drawn over it hides, in points: Kotlin's `MapInsets`, by leading and trailing side.
struct MapEdges: Equatable {
    var top: CGFloat = 0
    var bottom: CGFloat = 0
    var leading: CGFloat = 0
    var trailing: CGFloat = 0

    /// The least of a map kept open when its edges are its safe area, so a sheet over all of it doesn't leave MapKit nothing to frame.
    static let leastOpen: CGFloat = 120

    /// These edges on a map `size` points across, never leaving less than `leastOpen` of it either way.
    func within(_ size: CGSize) -> MapEdges {
        let top = min(top, max(size.height - Self.leastOpen, 0))
        let leading = min(leading, max(size.width - Self.leastOpen, 0))
        return MapEdges(
            top: top, bottom: min(bottom, max(size.height - top - Self.leastOpen, 0)), leading: leading,
            trailing: min(trailing, max(size.width - leading - Self.leastOpen, 0)))
    }

    func left(_ direction: LayoutDirection) -> CGFloat { direction == .rightToLeft ? trailing : leading }
    func right(_ direction: LayoutDirection) -> CGFloat { direction == .rightToLeft ? leading : trailing }

    func insets(_ direction: LayoutDirection) -> MapInsets {
        MapInsets(top: Double(top), bottom: Double(bottom), left: Double(left(direction)), right: Double(right(direction)))
    }
}

extension CGPoint {
    func offset(by other: CGPoint) -> CGPoint { CGPoint(x: x + other.x, y: y + other.y) }
}

/// Where a segments map was left, and the last camera request it took, kept by the page beside the map.
@MainActor @Observable
final class SegmentsMapMemory {
    var position: MapCameraPosition?
    var applied: Int32?
}

private struct LiveSegmentsMap: View {
    let map: SegmentsMap
    let camera: MapCameraRequest?
    let memory: SegmentsMapMemory
    let onViewport: (MapViewport) -> Void
    let onSelect: (String?) -> Void
    let marker: GeoPoint?
    let closed: Set<String>
    let covered: MapEdges
    let selectionHalo: Bool
    let amenityMarks: [AmenityMark]
    let onAmenity: ((String) -> Void)?
    let placeMarks: [MapPlaceMark]
    let chosenPlace: String?
    let browsed: MapEdges?
    let placed: Bool

    @Environment(\.layoutDirection) private var direction
    @State private var position: MapCameraPosition = .automatic
    @State private var size: CGSize = .zero
    @State private var shown: MapKit.MapCamera?
    /// The region the map last stopped on, which says which amenity discs it draws.
    @State private var region: MKCoordinateRegion?
    /// The same on MapKit's flat map, all the map shows and not only its open part, which places the marks and says what that part shows.
    @State private var rect: MKMapRect?
    /// The last request, for as long as the map stays where it sent it. The page can still be laying itself out then, the bar Explore hides
    /// taking room at its top at first, and the request is framed again once it settles.
    @State private var framing: MapCameraRequest?

    /// What covers Explore's map as MapKit's own safe area, which keeps its Legal label, never to be covered, in the open part. MapKit
    /// then frames and reports that part alone, which `open` and `whole` turn to and from all the map shows.
    private var margins: MapEdges { browsed == nil || size == .zero ? MapEdges() : covered.within(size) }

    var body: some View {
        let margins = margins
        // The map's own conversions count from its safe area's corner.
        let inset = CGPoint(x: margins.left(direction), y: margins.top)
        let lines = map.drawn.elements(as: MapSegment.self)
        let drawnMarks = AmenityMarks.drawn(amenityMarks, in: region)
        let drawnPlaces = rect.map { rect in PlaceMapMarks.uncrowded(placeMarks, chosen: chosenPlace) { rect.place($0, size: size) } } ?? []
        MapReader { proxy in
            Map(position: $position, interactionModes: [.pan, .zoom]) {
                // By URI and role: MapKit keeps an overlay whose identity is unchanged as it was drawn, so a run selected or hovered
                // is made anew in its highlight, on top in Kotlin's drawing order.
                ForEach(lines, id: \.mapIdentity) { line in
                    let coordinates = line.coordinates
                    switch line.role {
                    case .Lift:
                        MapPolyline(coordinates: coordinates).stroke(Color(.systemGray), style: SegmentsMapStyle.lift)
                    case .Selected where selectionHalo:
                        // Browse: the run drawn as it is, over a wide violet halo.
                        MapPolyline(coordinates: coordinates).stroke(SegmentsMapStyle.haloColor, style: SegmentsMapStyle.halo)
                        TrailRatingStyle.run(coordinates, rating: line.rating, trail: line.trail, chosen: true)
                    case .Selected:
                        MapPolyline(coordinates: coordinates).stroke(Color(.like), style: SegmentsMapStyle.selected)
                    default:
                        TrailRatingStyle.run(coordinates, rating: line.rating, trail: line.trail)
                    }
                }
                ForEach(lines.filter { closed.contains($0.uri) }, id: \.uri) { line in
                    if let middle = SegmentsMapGeometry.middle(of: line) {
                        Annotation("", coordinate: middle, anchor: .bottom) { ClosedBadge() }
                            .annotationTitles(.hidden)
                    }
                }
                ForEach(lines.filter { $0.lineArrowAt != nil }, id: \.uri) { line in
                    if let at = line.lineArrowAt { LineArrowAnnotation(at: at) }
                }
                if let marker {
                    Annotation("", coordinate: marker.coordinate, anchor: .center) {
                        Circle().fill(Color(.like))
                            .overlay(Circle().strokeBorder(Color(.systemBackground), lineWidth: 2))
                            .frame(width: 14, height: 14)
                    }
                    .annotationTitles(.hidden)
                }
                // A section's downstream chevrons from zoom 12 (segments/segment-direction): on browse only along the selected one.
                let chevrons = lines.filter { $0.showsChevrons(selectionHalo: selectionHalo) }
                    .flatMap { DownstreamChevrons.along($0.coordinates, region: region, width: size.width) }
                ForEach(Array(chevrons.enumerated()), id: \.offset) { _, chevron in
                    Annotation("", coordinate: chevron.coordinate, anchor: .center) { DownstreamChevronMark(angle: chevron.angle) }
                        .annotationTitles(.hidden)
                }
                ForEach(drawnPlaces, id: \.mark.uri) { placed in
                    Annotation("", coordinate: placed.mark.point.coordinate, anchor: .center) {
                        PlaceMapMark(mark: placed.mark.mark, chosen: placed.mark.uri == chosenPlace)
                    }
                    .annotationTitles(.hidden)
                }
                AmenityMapMarks(marks: drawnMarks)
            }
            .mapStyle(.standard(pointsOfInterest: .excludingAll))
            .mapControlVisibility(.hidden)
            .onMapCameraChange(frequency: .onEnd) { context in
                let whole = context.rect.whole(margins, size: size, direction)
                if let rect, !whole.isAbout(rect) { framing = nil }
                shown = context.camera
                region = margins == MapEdges() ? context.region : MKCoordinateRegion(whole)
                rect = whole
                memory.position = .camera(context.camera)
                report()
            }
            .safeAreaPadding(EdgeInsets(top: margins.top, leading: margins.leading, bottom: margins.bottom, trailing: margins.trailing))
            .animation(nil, value: margins)
            // A tap off every disc and mark selects the nearest line within reach, since SwiftUI's `Map` has no line hit test.
            .amenityTaps(drawnMarks, proxy: proxy, inset: inset, onMark: onAmenity.map { onAmenity in { onAmenity($0.id) } }) { point in
                if let mark = PlaceMapMarks.hit(drawnPlaces, at: point) { return onSelect(mark.uri) }
                let at = point.offset(by: CGPoint(x: -inset.x, y: -inset.y))
                guard let tap = proxy.convert(at, from: .local),
                    let edge = proxy.convert(at.offset(by: CGPoint(x: SegmentsMapStyle.tapSlop, y: 0)), from: .local)
                else { return }
                let reach = SegmentsMapGeometry.meters(from: tap, to: edge)
                onSelect(map.nearest(lat: tap.latitude, lng: tap.longitude, withinMeters: reach))
            }
        }
        .overlay(alignment: .topTrailing) {
            VStack(spacing: 0) { MapZoomButtons(shown: shown, position: $position) }
                .padding(.top, covered.top)
                .padding(.trailing, covered.trailing)
        }
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: { newSize in
            rect = rect?.resized(from: size, to: newSize)
            size = newSize
            move()
        }
        .onChange(of: camera?.id) { move() }
        .onChange(of: placed) {
            move()
            report()
        }
        // The sheet came to rest somewhere else, so the open part shows another area.
        .onChange(of: browsed) { report() }
        // MapKit would move what it shows into its new safe area; the map stays where it is instead.
        .onChange(of: margins) { before, now in
            if let framing, before.top != now.top {
                frame(framing)
            } else if let rect {
                // Once MapKit has laid its new safe area out: before that it would fit the new open part into the old one, zooming out.
                DispatchQueue.main.async { position = .rect(rect.open(margins, size: size, direction)) }
            }
        }
    }

    /// Reports the area shown where the map last stopped: all of it, or, over Explore, what the sheet or panel leaves open.
    private func report() {
        guard placed, let region, let rect else { return }
        if let browsed {
            guard size.width > 0, rect.width > 0 else { return }
            onViewport(
                MapCamera.frame(rect, size: size)
                    .viewport(width: Double(size.width), height: Double(size.height), insets: browsed.insets(direction)))
        } else {
            onViewport(SegmentsMapGeometry.viewport(region))
        }
    }

    /// Takes a camera request the map hasn't taken yet, else goes back to where it was left.
    private func move() {
        guard placed, size.width > 0, size.height > 0 else { return }
        if let camera, camera.id != memory.applied {
            memory.applied = camera.id
            framing = camera
            frame(camera)
        } else if let left = memory.position, position == .automatic {
            position = left
        }
    }

    /// Sends the map to `camera`: a selected row's line is framed at the map's size, less what lies over its edges; a place to open at
    /// keeps its zoom.
    private func frame(_ camera: MapCameraRequest) {
        guard size.width > 0, size.height > 0 else { return }
        let framed = MapCamera.rect(
            camera, size: size, top: covered.top, bottom: covered.bottom, left: covered.left(direction), right: covered.right(direction))
        // Known before the map gets there, so a change of what covers it in the same moment keeps to it.
        if margins != MapEdges() { rect = framed }
        position = .rect(framed.open(margins, size: size, direction))
    }
}

extension MapSegment {
    /// A line's identity on the map: its URI and how it's drawn, so a change of role or level replaces its overlay.
    fileprivate var mapIdentity: String { "\(uri)|\(role)|\(String(describing: rating))|\(trail)" }
}

/// The conversions between MapKit's geometry and Kotlin's (a coordinate, a region's box, a tap's reach), kept apart for their tests.
enum SegmentsMapGeometry {
    /// What a map showing `region` reports: its box and centre, as Kotlin rounds them.
    static func viewport(_ region: MKCoordinateRegion) -> MapViewport {
        let centre = region.center
        let halfLat = region.span.latitudeDelta / 2
        let halfLng = region.span.longitudeDelta / 2
        return MapViewport.Companion.shared.ofDegrees(
            south: centre.latitude - halfLat, west: centre.longitude - halfLng, north: centre.latitude + halfLat,
            east: centre.longitude + halfLng, centerLat: centre.latitude, centerLng: centre.longitude)
    }

    /// Where a line's Closed label stands: halfway along its positions, or nil for a line with none.
    static func middle(of line: MapSegment) -> CLLocationCoordinate2D? {
        return middle(line.coordinates.map { CGPoint(x: $0.longitude, y: $0.latitude) }).map {
            CLLocationCoordinate2D(latitude: $0.y, longitude: $0.x)
        }
    }

    /// The point halfway through `points` by index: the middle one, or between the two middle ones.
    static func middle(_ points: [CGPoint]) -> CGPoint? {
        guard !points.isEmpty else { return nil }
        let a = points[(points.count - 1) / 2]
        let b = points[points.count / 2]
        return CGPoint(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2)
    }

    /// Where a line drawn on a stand-in tile takes its label: the point along it nearest its middle whose height is in `open` (the tile
    /// less what lies over it), else its middle moved into `open`, so the label shows even when the line is under the Trail page's sheet.
    static func labelSpot(_ points: [CGPoint], open: ClosedRange<CGFloat>) -> CGPoint? {
        guard let middle = middle(points) else { return nil }
        if open.contains(middle.y) { return middle }
        var samples: [CGPoint] = []
        for (a, b) in zip(points, points.dropFirst()) {
            for step in 0...20 {
                let t = CGFloat(step) / 20
                samples.append(CGPoint(x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t))
            }
        }
        let visible = samples.filter { open.contains($0.y) }
        if let nearest = visible.min(by: { hypot($0.x - middle.x, $0.y - middle.y) < hypot($1.x - middle.x, $1.y - middle.y) }) {
            return nearest
        }
        return CGPoint(x: middle.x, y: min(max(middle.y, open.lowerBound), open.upperBound))
    }

    /// How far apart two coordinates are on the ground, in metres: how far a tap reaches, from its point to one a finger's width away.
    static func meters(from a: CLLocationCoordinate2D, to b: CLLocationCoordinate2D) -> Double {
        CLLocation(latitude: a.latitude, longitude: a.longitude).distance(from: CLLocation(latitude: b.latitude, longitude: b.longitude))
    }
}

/// How a segments map draws its lines, as the shared map draws them.
enum SegmentsMapStyle {
    static let selected = StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round)
    /// A selected run's violet halo on the browse map, as the shared map draws it (`SELECTION_HALO_WIDTH`, `SELECTION_HALO_ALPHA`).
    static let halo = StrokeStyle(lineWidth: 14, lineCap: .round, lineJoin: .round)
    /// The catalog's colour by name: a map draws `Color.accentColor` in the system's blue.
    static let haloColor = Color(.accent).opacity(0.28)
    static let lift = StrokeStyle(lineWidth: 2, lineCap: .butt, dash: [6, 4])
    /// A finger's width from a tap, as the shared map's tap box reaches.
    static let tapSlop: CGFloat = 12
}

/// The segments on a plain tile, in Kotlin's drawing order and fit (`SegmentsMap.sketch`): what previews and snapshots show for the map.
private struct SegmentsSketch: View {
    let map: SegmentsMap
    var closed: Set<String> = []
    /// What lies over the tile's top and bottom (the bars, the Trail page's sheet), which a Closed label keeps out of.
    var coveredTop: CGFloat = 0
    var coveredBottom: CGFloat = 0
    var selectionHalo = false
    /// Amenity discs, placed by the lines' fit: the selected one always, the rest only when the tile shows a street-level span, as the
    /// live map draws them.
    var amenityMarks: [AmenityMark] = []
    /// Sites' marks, placed by the same fit.
    var placeMarks: [MapPlaceMark] = []
    var chosenPlace: String?

    var body: some View {
        Canvas { context, size in
            for line in map.sketch(width: size.width, height: size.height, pad: 16) {
                let path = Path(polyline: line.cgPoints)
                guard !path.isEmpty else { continue }
                switch line.role {
                case .Lift: context.stroke(path, with: .color(Color(.systemGray)), style: SegmentsMapStyle.lift)
                case .Selected where selectionHalo:
                    context.stroke(path, with: .color(SegmentsMapStyle.haloColor), style: SegmentsMapStyle.halo)
                    TrailRatingStyle.stroke(path, in: context, rating: line.rating, trail: line.trail, chosen: true)
                case .Selected: context.stroke(path, with: .color(Color(.like)), style: SegmentsMapStyle.selected)
                default: TrailRatingStyle.stroke(path, in: context, rating: line.rating, trail: line.trail)
                }
            }
            // A section's downstream chevrons (segments/segment-direction), the sketch keeping the drawn lines' order.
            for (drawn, placed) in zip(map.drawn.elements(as: MapSegment.self), map.sketch(width: size.width, height: size.height, pad: 16))
            where drawn.showsChevrons(selectionHalo: selectionHalo) {
                DownstreamChevrons.draw(along: placed.cgPoints, in: context, fill: Color(.systemBackground), edge: .primary)
            }
        }
        .overlay {
            if !closed.isEmpty {
                // The sketch keeps the drawn lines' order, so each closed line's middle is found by its place among them.
                GeometryReader { geometry in
                    let drawn = map.drawn.elements(as: MapSegment.self)
                    let placed = map.sketch(width: geometry.size.width, height: geometry.size.height, pad: 16)
                    ForEach(Array(zip(drawn, placed).enumerated()), id: \.offset) { _, pair in
                        let points = pair.1.cgPoints
                        let open = (coveredTop + 40)...max(coveredTop + 40, geometry.size.height - coveredBottom - 8)
                        if closed.contains(pair.0.uri), let spot = SegmentsMapGeometry.labelSpot(points, open: open) {
                            ClosedBadge().fixedSize().position(x: spot.x, y: spot.y - 14)
                        }
                    }
                }
            }
        }
        .overlay {
            if !placeMarks.isEmpty {
                GeometryReader { geometry in
                    let size = geometry.size
                    if let fit = AppPackage.TileFit.Companion.shared.of(
                        points: map.allPoints, width: size.width, height: size.height, pad: 16)
                    {
                        let placed = PlaceMapMarks.uncrowded(placeMarks, chosen: chosenPlace) { fit.place(point: $0).cgPoint }
                        ForEach(placed, id: \.mark.uri) { item in
                            PlaceMapMark(mark: item.mark.mark, chosen: item.mark.uri == chosenPlace).position(item.at)
                        }
                    }
                }
            }
        }
        .overlay {
            if !amenityMarks.isEmpty {
                GeometryReader { geometry in
                    let placed = SegmentsSketchMarks.placed(amenityMarks, map: map, size: geometry.size, pad: 16)
                    ForEach(placed, id: \.mark.id) { item in
                        AmenityMapMark(item.mark).position(item.at)
                    }
                }
            }
        }
        .accessibilityHidden(true)
    }
}

/// Where a segments sketch puts amenity discs: by the lines' own fit (`TileFit`, as `SegmentsMap.sketch` places the lines), every one the
/// tile has room for as the shared preview draws them (`AmenityMarks.uncrowded`: the selected one, then the harder rapid, the rest giving
/// way where discs would overlap), the selected one last so it lies on top.
enum SegmentsSketchMarks {
    static func placed(_ marks: [AmenityMark], map: SegmentsMap, size: CGSize, pad: Double) -> [AmenityMarks.Placed] {
        guard
            let fit = AppPackage.TileFit.Companion.shared.of(
                points: map.allPoints, width: size.width, height: size.height, pad: pad)
        else { return [] }
        return AmenityMarks.uncrowded(marks) { fit.place(point: $0.point).cgPoint }
    }
}

/// The label a closed line carries on a map (segments/trail-reports): Closed with its symbol, `onError` on the error colour.
struct ClosedBadge: View {
    var body: some View {
        HStack(spacing: 4) {
            Image(.closed).accessibilityHidden(true)
            Text(.trailConditionClosed)
        }
        .font(.caption.weight(.semibold))
        .foregroundStyle(Color.onError)
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(Color.error, in: Capsule())
        .overlay(Capsule().strokeBorder(Color(.systemBackground), lineWidth: 1.5))
    }
}
