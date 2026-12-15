import MapKit
import SwiftUI

/// A route on the system's map (ui/ios-design-system), for any native page that shows one: the activity page, a segment's or dive
/// site's page, segment browse, an invite's route preview. What it draws is Kotlin's (`RouteMap`, which the shared map asks too): each
/// piece of the line smoothed, as a thin line in the accent colour with no casing, a dashed connector across each break with its stop and resume
/// markers, the start and end markers where the viewer's map shows them, and a highlighted stretch over the route when the map has one
/// (`RouteMap.highlight`: a new segment's), wider, in the colour the segments map's selected run takes. It frames the whole route north-up as Kotlin frames it
/// (`RouteMap.frame`: the shared margin, never closer than zoom 16), converted to MapKit's camera by `MapCamera`. The route is drawn on
/// the device; only MapKit's tiles are fetched, for the region shown, and the map shows Apple's credit itself.
///
/// It is static by default, so a drag over it scrolls the page. With `expand`, a tap on it or its expand button opens the enlarged map;
/// `interactive` pans and zooms it, north-up, with Recenter. `overlayTop` is the height of anything the page draws over its top edge,
/// which the frame keeps the route below, and `overlayBottom` of what covers its bottom (a place page's sheet), which it keeps the route
/// above. A nil `height` fills the space the page gives the map, as the enlarged map does.
///
/// Outside a signed-in session (`\.liveMaps`, which `SessionView` sets) it draws the route as `RouteSketch` instead, so previews and
/// snapshots load no tiles and look the same on every run.
struct RouteMapView: View {
    let map: RouteMap
    var height: CGFloat? = 240
    var interactive = false
    var expand: (() -> Void)?
    var overlayTop: CGFloat = 0
    var overlayBottom: CGFloat = 0
    /// A trim's preview (feed/activity-trim): the route is what's cut, dashed and muted, and the highlight what's kept, in the route
    /// colour, with the start and end markers at its ends.
    var cut = false
    /// The line outlines a place rather than a route (a club's home area): dashed in ink, as a privacy zone's circle is, never the
    /// accent colour, which is for doing.
    var area = false
    /// Where a cave's or cavern's line arrow stands (sites/cave-dive-sites): its centre, on the live map and the sketch alike.
    var lineArrowAt: GeoPoint?
    /// The place's amenities (places/amenities): their discs under a street-level span, the selected one always, a tap on one selecting
    /// its row, and the map moving to `MapAmenities.focus` once per request. The sketch draws every one it has room for.
    var amenities: MapAmenities?
    /// Whether the line carries downstream chevrons (segments/segment-direction: a one-way paddle segment's), from zoom 12 on the live
    /// map and always on the sketch.
    var downstream = false
    /// Whether a tap away from every disc closes the open amenity (the enlarged segment map, whose card shows it).
    var tapClosesAmenity = false

    @Environment(\.liveMaps) private var liveMaps

    var body: some View {
        Group {
            if liveMaps {
                LiveRouteMap(
                    map: map, interactive: interactive, overlayTop: overlayTop, overlayBottom: overlayBottom, cut: cut, area: area,
                    lineArrowAt: lineArrowAt, amenities: amenities, tapClosesAmenity: tapClosesAmenity, downstream: downstream)
            } else {
                RouteSketch(area: area) { size in map.sketch(width: size.width, height: size.height, pad: RouteMarkerStyle.sketchPad) }
                    .overlay {
                        // A cave's line arrow where the sketch's fit puts its centre, as the shared preview draws it.
                        if let lineArrowAt {
                            GeometryReader { geometry in
                                if let at = map.sketchPlace(
                                    point: lineArrowAt, width: geometry.size.width, height: geometry.size.height,
                                    pad: RouteMarkerStyle.sketchPad)
                                {
                                    LineArrowMapMark().position(at.cgPoint)
                                }
                            }
                        }
                    }
                    .overlay {
                        // The downstream chevrons along the line, placed by the sketch's fit (segments/segment-direction).
                        if downstream {
                            Canvas { context, size in
                                for piece in map.pieces.elements(as: MapLine.self) {
                                    let points = piece.points.elements(as: GeoPoint.self).compactMap {
                                        map.sketchPlace(
                                            point: $0, width: size.width, height: size.height, pad: RouteMarkerStyle.sketchPad)?.cgPoint
                                    }
                                    DownstreamChevrons.draw(
                                        along: points, in: context, fill: Color(.systemBackground), edge: .primary)
                                }
                            }
                            .accessibilityHidden(true)
                        }
                    }
                    .overlay {
                        // The amenity and rapid discs where the sketch's fit puts them, every one it has room for, as the shared
                        // preview draws them (`AmenityMarks.uncrowded`).
                        if let marks = amenities?.marks, !marks.isEmpty {
                            GeometryReader { geometry in
                                let placed = AmenityMarks.uncrowded(marks) {
                                    map.sketchPlace(
                                        point: $0.point, width: geometry.size.width, height: geometry.size.height,
                                        pad: RouteMarkerStyle.sketchPad)?.cgPoint
                                }
                                ForEach(placed, id: \.mark.id) { item in
                                    AmenityMapMark(item.mark).position(item.at)
                                }
                            }
                        }
                    }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: height == nil ? .infinity : nil)
        .frame(height: height)
        .overlay(alignment: .topTrailing) {
            if let expand, !interactive {
                MapButton(.expand, label: .mapExpand, action: expand)
            }
        }
        .onTapGesture {
            if !interactive { expand?() }
        }
    }
}

extension EnvironmentValues {
    /// Whether route maps draw MapKit's live map: true in a signed-in session, false in previews and snapshots, which draw the line
    /// preview so they fetch nothing and stay the same on every run.
    @Entry var liveMaps = false
}

/// The MapKit map itself, framed from Kotlin's camera whenever its size or route changes, and again on Recenter.
private struct LiveRouteMap: View {
    let map: RouteMap
    let interactive: Bool
    let overlayTop: CGFloat
    let overlayBottom: CGFloat
    let cut: Bool
    let area: Bool
    let lineArrowAt: GeoPoint?
    let amenities: MapAmenities?
    let tapClosesAmenity: Bool
    let downstream: Bool

    @State private var position: MapCameraPosition = .automatic
    @State private var size: CGSize = .zero
    @State private var shown: MapKit.MapCamera?
    /// The region the map last stopped on, which says which amenity discs it draws.
    @State private var region: MKCoordinateRegion?
    /// The last amenity focus request the map took.
    @State private var focused: Int32?

    var body: some View {
        let drawnMarks = AmenityMarks.drawn(
            amenities?.marks ?? [], span: region?.span.latitudeDelta ?? .infinity, centre: region?.center)
        MapReader { proxy in
            mapContent(drawnMarks)
                .highPriorityGesture(
                    SpatialTapGesture().onEnded { tapped in
                        guard let amenities else { return }
                        if let mark = AmenityMarks.hit(drawnMarks, at: tapped.location, place: { proxy.convert($0, to: .local) }) {
                            amenities.select(mark.id)
                        } else if tapClosesAmenity, amenities.selected != nil {
                            amenities.close?()
                        }
                    }, including: amenities == nil ? .subviews : .all)
        }
        // Over the tap gesture, not under it: inside, the map's high-priority tap would take the buttons' taps too.
        .overlay(alignment: .topTrailing) {
            if interactive {
                VStack(spacing: 0) {
                    MapButton(.recenter, label: .mapRecenter) {
                        withAnimation { frame() }
                    }
                    MapZoomButtons(shown: shown, position: $position)
                }
            }
        }
        .onChange(of: amenities?.focus?.id) { focus() }
    }

    private func mapContent(_ drawnMarks: [AmenityMark]) -> some View {
        let lines = map.pieces.elements(as: MapLine.self).map(\.coordinates)
        let breaks = map.breaks.elements(as: MapBreak.self)
        let second = map.second.elements(as: MapLine.self).map(\.coordinates)
        return Map(position: $position, interactionModes: interactive ? [.pan, .zoom] : []) {
            // A second route (feed/duplicate-compare: the file beside what it repeats): dashed in ink under the first, which gets a
            // white casing so the two read apart where they run together.
            ForEach(Array(second.enumerated()), id: \.offset) { _, line in
                MapPolyline(coordinates: line).stroke(Color.primary, style: RouteMarkerStyle.secondLine)
            }
            if !second.isEmpty {
                ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                    MapPolyline(coordinates: line).stroke(Color.white, style: RouteMarkerStyle.casing)
                }
            }
            ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                // The catalog colour by name: inside a map's content `Color.accentColor` is the system's blue, not the app's tint.
                if area {
                    MapPolyline(coordinates: line).stroke(Color.primary, style: RouteMarkerStyle.areaLine)
                } else if cut {
                    MapPolyline(coordinates: line).stroke(RouteMarkerStyle.cutColor, style: RouteMarkerStyle.cutLine)
                } else {
                    MapPolyline(coordinates: line)
                        .stroke(Color(.accent), style: second.isEmpty ? RouteMarkerStyle.line : RouteMarkerStyle.casedLine)
                }
            }
            if let highlight = map.highlight {
                let stretch = highlight.coordinates
                if cut {
                    MapPolyline(coordinates: stretch).stroke(Color(.accent), style: RouteMarkerStyle.line)
                } else {
                    MapPolyline(coordinates: stretch).stroke(RouteMarkerStyle.highlightColor, style: RouteMarkerStyle.highlight)
                }
            }
            ForEach(Array(breaks.enumerated()), id: \.offset) { _, gap in
                MapPolyline(coordinates: [gap.stop.coordinate, gap.resume.coordinate])
                    .stroke(RouteMarkerStyle.breakColor, style: RouteMarkerStyle.connector)
            }
            ForEach(Array(breaks.enumerated()), id: \.offset) { _, gap in
                Annotation("", coordinate: gap.stop.coordinate, anchor: .center) {
                    RouteMarkerDot(fill: RouteMarkerStyle.breakColor, ring: .white)
                }
                .annotationTitles(.hidden)
                Annotation("", coordinate: gap.resume.coordinate, anchor: .center) {
                    RouteMarkerDot(fill: .white, ring: RouteMarkerStyle.breakColor, ringWidth: RouteMarkerStyle.resumeRing)
                }
                .annotationTitles(.hidden)
            }
            if let start = cut ? map.highlight?.points.elements(as: GeoPoint.self).first ?? map.start : map.start {
                Annotation("", coordinate: start.coordinate, anchor: .center) {
                    RouteMarkerDot(fill: RouteMarkerStyle.startColor, ring: .white)
                }
                .annotationTitles(.hidden)
            }
            if let end = cut ? map.highlight?.points.elements(as: GeoPoint.self).last ?? map.end : map.end {
                Annotation("", coordinate: end.coordinate, anchor: .center) {
                    RouteMarkerDot(fill: RouteMarkerStyle.endColor, ring: .white)
                }
                .annotationTitles(.hidden)
            }
            if let lineArrowAt {
                Annotation("", coordinate: lineArrowAt.coordinate, anchor: .center) { LineArrowMapMark() }
                    .annotationTitles(.hidden)
            }
            ForEach(drawnMarks, id: \.id) { mark in
                Annotation("", coordinate: mark.point.coordinate, anchor: .center) {
                    AmenityMapMark(mark)
                }
                .annotationTitles(.hidden)
            }
            if downstream {
                let chevrons = lines.flatMap { DownstreamChevrons.along($0, region: region, width: size.width) }
                ForEach(Array(chevrons.enumerated()), id: \.offset) { _, chevron in
                    Annotation("", coordinate: chevron.coordinate, anchor: .center) { DownstreamChevronMark(angle: chevron.angle) }
                        .annotationTitles(.hidden)
                }
            }
        }
        .mapStyle(.standard(pointsOfInterest: .excludingAll))
        .mapControlVisibility(.hidden)
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: { newSize in
            size = newSize
            frame()
            // A focus request that came while the map had no size yet.
            focus()
        }
        .onChange(of: map.key) { frame() }
        .onMapCameraChange(frequency: .onEnd) {
            shown = $0.camera
            region = $0.region
        }
        .accessibilityHidden(!interactive)
    }

    /// Frames the whole route as Kotlin does, in the map's current size.
    private func frame() {
        guard size.width > 0, size.height > 0 else { return }
        let camera = map.frame(width: size.width, height: size.height, top: overlayTop, bottom: overlayBottom)
        position = .rect(MapCamera.rect(camera, size: size))
    }

    /// Moves to the selected amenity's mark on a new focus request (`AmenityList.focus`), in the part the overlays leave open.
    private func focus() {
        guard let request = amenities?.focus, request.id != focused, size.width > 0, size.height > 0 else { return }
        focused = request.id
        withAnimation { position = .rect(MapCamera.rect(request, size: size, top: overlayTop, bottom: overlayBottom)) }
    }
}

/// Kotlin's camera as MapKit's: Kotlin's zoom draws the world `MapFrame.WORLD` points wide at zoom 0 and twice as wide each step, and
/// MapKit's world is `MKMapSize.world` map points wide, so a map `size` points across shows a rect that many map points per point.
enum MapCamera {
    static func rect(_ frame: MapFrame, size: CGSize) -> MKMapRect {
        let centre = MKMapPoint(CLLocationCoordinate2D(latitude: frame.latitude, longitude: frame.longitude))
        let perPoint = MKMapSize.world.width / (MapFrame.Companion.shared.WORLD * pow(2, frame.zoom))
        let width = size.width * perPoint
        let height = size.height * perPoint
        return MKMapRect(x: centre.x - width / 2, y: centre.y - height / 2, width: width, height: height)
    }

    /// The rect a camera request frames on a map `size` points across, its place in the part `top` and `bottom` leave open, at the same
    /// scale over the covered parts.
    static func rect(_ request: MapCameraRequest, size: CGSize, top: CGFloat, bottom: CGFloat) -> MKMapRect {
        let open = CGSize(width: size.width, height: max(size.height - top - bottom, size.height / 4))
        var rect = MapCamera.rect(request.frame(width: Double(open.width), height: Double(open.height), bottom: 0), size: open)
        let perPoint = rect.size.height / open.height
        rect.origin.y -= top * perPoint
        rect.size.height = size.height * perPoint
        return rect
    }
}

/// A button over the map, on a disc so it reads over any tiles.
struct MapButton: View {
    let icon: AppIcon
    let label: LocalizedStringResource
    let action: () -> Void

    init(_ icon: AppIcon, label: LocalizedStringResource, action: @escaping () -> Void) {
        self.icon = icon
        self.label = label
        self.action = action
    }

    var body: some View {
        AppIconButton(icon, label: label, action: action)
            .background(.regularMaterial, in: Circle())
            .padding(8)
    }
}

/// Zoom in and out without gestures, a level at a time about the centre: for the simulator's panel, a pointer, or anyone who can't pinch.
struct MapZoomButtons: View {
    /// Where the map last stopped; nothing to zoom from before it has.
    let shown: MapKit.MapCamera?
    @Binding var position: MapCameraPosition

    var body: some View {
        MapButton(.zoomIn, label: .mapZoomIn) { zoom(by: 0.5) }
        MapButton(.zoomOut, label: .mapZoomOut) { zoom(by: 2) }
    }

    private func zoom(by factor: Double) {
        guard var camera = shown else { return }
        camera.distance = min(max(camera.distance * factor, 50), 40_000_000)
        withAnimation { position = .camera(camera) }
    }
}

/// A route marker: a dot filled with `fill` and ringed with `ring`, as the line preview draws its markers.
struct RouteMarkerDot: View {
    let fill: Color
    let ring: Color
    var ringWidth: CGFloat = RouteMarkerStyle.ring

    var body: some View {
        Circle()
            .fill(fill)
            .padding(ringWidth)
            .background(Circle().fill(ring))
            .frame(width: RouteMarkerStyle.radius * 2, height: RouteMarkerStyle.radius * 2)
            .accessibilityHidden(true)
    }
}

/// How a route's line and markers look, on the map and in the line preview alike: copied from the shared UI's `RouteMarkers`, so every
/// platform draws the same marks.
enum RouteMarkerStyle {
    static let startColor = RouteColors.start
    static let endColor = RouteColors.end
    static let breakColor = RouteColors.gap
    /// A highlighted stretch's colour: the catalog's, by name, since inside a map's content the asset symbols resolve as the system's.
    static let highlightColor = Color(.like)
    static let radius: CGFloat = 7
    static let ring: CGFloat = 2
    static let resumeRing: CGFloat = 3
    static let connectorWidth: CGFloat = 2.5
    static let dash: CGFloat = 8
    static let space: CGFloat = 5
    /// The margin the line preview keeps clear around a route, as the shared preview does.
    static let sketchPad: CGFloat = 12

    static let line = StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round)
    /// A highlighted stretch, wider than the line, as the shared map draws one.
    static let highlight = StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round)
    static let connector = StrokeStyle(lineWidth: connectorWidth, dash: [dash, space])
    /// A trim's cut parts, as the shared map draws them: short dashes in a muted colour.
    static let cutColor = Color.gray
    static let cutLine = StrokeStyle(lineWidth: 3, lineCap: .round, dash: [3, 6])
    /// An area's outline, as a privacy zone's circle is drawn: 2 points, 6 on and 4 off, in ink.
    static let areaLine = StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round, dash: [6, 4])
    /// A second route on the map (DESIGN.md "Two routes on one map"), as the shared map draws it: 3 points in ink, 6 on and 4.5 off.
    static let secondLine = StrokeStyle(lineWidth: 3, lineCap: .butt, lineJoin: .round, dash: [6, 4.5])
    /// The first route over a second: 4 points, on a white casing 1.5 points each side.
    static let casedLine = StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round)
    static let casing = StrokeStyle(lineWidth: 7, lineCap: .round, lineJoin: .round)
}

/// A cave's or cavern's mark on a map (sites/cave-dive-sites, DESIGN.md "Place row"): the cave diver's line arrow in violet in a ringed
/// disc of the surface colour, as the shared `LineArrowMapMark`. The page or row names the site, so it is unread.
struct LineArrowMapMark: View {
    var body: some View {
        Image(drawable: "line_arrow")
            .resizable()
            .frame(width: 17, height: 17)
            .foregroundStyle(Color.accentColor)
            .frame(width: 28, height: 28)
            .background(Color(.systemBackground), in: Circle())
            .overlay { Circle().strokeBorder(Color.accentColor, lineWidth: 2.5) }
            .shadow(color: .black.opacity(0.25), radius: 2, y: 1)
            .accessibilityHidden(true)
    }
}
