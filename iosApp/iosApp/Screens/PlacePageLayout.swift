import SwiftUI

/// What the place pages (segment, trail, dive site) share, as the shared UI's `PlacePageLayout` (ui/card-pages, DESIGN.md "Place page"):
/// once a side pane fits (`SidePane`), the place's sign over its list in a `PlacePage.paneWidth` column beside the map, with anything
/// `docked` under the map (the trail's profile); on a phone the map filling the page under a sheet (`MapSheetLayout`) headed by the sign
/// as a board, inset under the sheet's grabber. `lines` are the page's own lines under the sign's name (the trails a segment lies on); `list` is
/// told whether it is beside the map, where a page may leave out what it docks there. A new `raisesSheet` (a line tapped on the map) lifts
/// the sheet from its lowest, so the list's row for it shows.
struct PlacePageLayout<Lines: View, Map: View, ListContent: View, Docked: View>: View {
    let sign: PlaceSign
    @ViewBuilder let lines: () -> Lines
    @ViewBuilder let map: (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map
    @ViewBuilder let list: (_ wide: Bool) -> ListContent
    @ViewBuilder let docked: () -> Docked
    let raisesSheet: AnyHashable?
    /// What the line under the sign's name opens, when it is a link (a route's crag).
    private var openSubtitle: (() -> Void)?

    /// Whether the sign and list are a column beside the map (`SidePane`'s rule), rather than a sheet over it.
    @State private var wide = false
    /// Where the sheet rests over the map on a phone.
    @State private var detent = MapSheetDetent.middle
    /// The list's edges: the gutter, which is the sign's too, its pictures keeping to it on a phone held sideways.
    @State private var edges = OpenEdges()

    init(
        sign: PlaceSign, @ViewBuilder lines: @escaping () -> Lines,
        @ViewBuilder map: @escaping (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map,
        @ViewBuilder list: @escaping (_ wide: Bool) -> ListContent, @ViewBuilder docked: @escaping () -> Docked,
        raisesSheet: AnyHashable? = nil
    ) {
        self.sign = sign
        self.lines = lines
        self.map = map
        self.list = list
        self.docked = docked
        self.raisesSheet = raisesSheet
    }

    var body: some View {
        Group {
            if wide {
                SidePaneStack(paneWidth: PlacePage.paneWidth) {
                    VStack(spacing: 0) {
                        signView
                        list(true).contentMargins(.top, 0, for: .scrollContent).environment(\.columnEdges, OpenEdges())
                    }
                    .frame(maxHeight: .infinity, alignment: .top)
                } main: {
                    VStack(spacing: 0) {
                        map(0, 0)
                        docked()
                    }
                }
            } else {
                MapSheetLayout(detent: $detent, grabberColor: nil) { top, bottom in
                    map(top, bottom)
                } sheet: {
                    // The first group's own space parts it from the board (`PlacePage.top`), not the list's top margin.
                    list(false).contentMargins(.top, 0, for: .scrollContent).environment(\.columnEdges, edges)
                } head: {
                    PlaceSignView(sign: sign, openSubtitle: openSubtitle, board: true) { lines() }
                        .padding(.horizontal, PlaceSignStyle.boardInset)
                        .padding(.top, PlaceSignStyle.boardTop)
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .onGeometryChange(for: Bool.self) {
            SidePane.fits($0.size)
        } action: {
            wide = $0
        }
        .onGeometryChange(for: OpenEdges.self) {
            OpenEdges(bleeds: $0.size.width < OpenEdges.wide)
        } action: {
            edges = $0
        }
        .onChange(of: raisesSheet) { _, raise in
            if raise != nil, detent == .peek {
                withMotion { detent = .middle }
            }
        }
    }

    private var signView: some View {
        PlaceSignView(sign: sign, openSubtitle: openSubtitle) { lines() }
    }

    /// The layout with the line under the sign's name opening `action` (a route's crag, climbing/route-records).
    func subtitleOpens(_ action: @escaping () -> Void) -> Self {
        var layout = self
        layout.openSubtitle = action
        return layout
    }
}

extension PlacePageLayout where Lines == EmptyView {
    init(
        sign: PlaceSign, raisesSheet: AnyHashable? = nil,
        @ViewBuilder map: @escaping (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map,
        @ViewBuilder list: @escaping (_ wide: Bool) -> ListContent, @ViewBuilder docked: @escaping () -> Docked
    ) {
        self.init(sign: sign, lines: { EmptyView() }, map: map, list: list, docked: docked, raisesSheet: raisesSheet)
    }
}

extension PlacePageLayout where Docked == EmptyView, Map == PlaceRouteMap {
    /// A segment's or a dive site's page: its route map (`routeMap`, the ground's colour without one) filling the page with its
    /// `amenities`' discs (and a river segment's `downstream` chevrons), nothing docked; an amenity selected on the map raises the
    /// sheet so its row shows.
    init(
        sign: PlaceSign, routeMap: RouteMap?, lineArrowAt: GeoPoint? = nil, amenities: MapAmenities? = nil, downstream: Bool = false,
        @ViewBuilder lines: @escaping () -> Lines, @ViewBuilder list: @escaping () -> ListContent
    ) {
        self.init(
            sign: sign, lines: lines,
            map: {
                PlaceRouteMap(
                    map: routeMap, lineArrowAt: lineArrowAt, amenities: amenities, downstream: downstream, coveredTop: $0,
                    coveredBottom: $1)
            }, list: { _ in list() },
            docked: { EmptyView() }, raisesSheet: amenities?.selected)
    }
}

extension PlacePageLayout where Docked == EmptyView, Map == PlaceRouteMap, Lines == EmptyView {
    init(
        sign: PlaceSign, routeMap: RouteMap?, lineArrowAt: GeoPoint? = nil, amenities: MapAmenities? = nil,
        @ViewBuilder list: @escaping () -> ListContent
    ) {
        self.init(sign: sign, routeMap: routeMap, lineArrowAt: lineArrowAt, amenities: amenities, lines: { EmptyView() }, list: list)
    }
}

/// A place's line or outline on the native route map filling the page, framed between the bars and the sheet where it opens.
struct PlaceRouteMap: View {
    let map: RouteMap?
    var lineArrowAt: GeoPoint?
    var amenities: MapAmenities?
    var downstream = false
    let coveredTop: CGFloat
    let coveredBottom: CGFloat

    var body: some View {
        if let map {
            RouteMapView(
                map: map, height: nil, interactive: true, overlayTop: coveredTop, overlayBottom: coveredBottom, lineArrowAt: lineArrowAt,
                amenities: amenities, downstream: downstream)
        } else {
            Color(.secondarySystemBackground)
        }
    }
}

/// What the place pages share: the column's width beside the map on a wide window, as the shared pages' `PlacePaneWidth`, and the space over
/// their groups.
enum PlacePage {
    static let paneWidth = CGFloat(LayoutSizes.shared.PLACE_PANE_WIDTH)

    /// Above the heading of the group right under the sign; a group with none sits as far under the sign as the sign is in from the sides.
    static let firstTop: CGFloat = 12

    /// Above a place page's group: the `first` close under the sign, the rest as on any open page.
    static func top(first: Bool, titled: Bool = true) -> CGFloat {
        if first { titled ? firstTop : PageRhythm.gutter } else { PageRhythm.top(first: false, titled: titled) }
    }
}
