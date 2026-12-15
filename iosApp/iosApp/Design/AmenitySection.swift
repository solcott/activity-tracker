import MapKit
import SwiftUI

/// A page's amenities card (places/amenities, DESIGN.md "Place row"; the shared `AmenityCard`'s counterpart): headed by its title and
/// count ("Along the way · 8"), a place row per amenity with its kind's glyph on a neutral tile, its name or kind, the muted line and the
/// trailing figure ("3.2" over "mi in", or Start or End), folded to five rows with "Show all 8" under them, and the OpenStreetMap credit
/// last. Each row is a disclosure: the selected one is open, with a line per detail (its link, a website or phone, tappable), its source
/// and one outlined Directions, which opens the system's maps; tapping it again closes it. Which row is open is Kotlin's (`AmenityList`),
/// shared with the page's map. It goes in the system's `List`, as a section of its own, or in a plain list as rows under a heading row.
struct AmenitySection: View {
    let list: AmenityList
    /// Whether this sits in a plain list (the trail page's sheet), whose rows draw on the page's ground rather than a card's. A plain
    /// list pins its section headers over the rows below them, which covered the row the sheet scrolls to for a disc tapped on the map,
    /// so there the heading is a row that scrolls with the list, as `TrailDetailsSection(headingsAsRows:)` does.
    var plain = false

    @Environment(\.openURL) private var openURL

    var body: some View {
        if plain {
            Text(list.heading)
                .font(.headline)
                .foregroundStyle(.primary)
                .accessibilityAddTraits(.isHeader)
                .padding(.top, 8)
                .listRowSeparator(.hidden)
                .amenityRowBackground(selected: false, plain: true)
            rows
        } else {
            Section {
                rows
            } header: {
                SectionHeader(Text(list.heading))
            }
        }
    }

    @ViewBuilder private var rows: some View {
        ForEach(list.shownRows, id: \.id) { row in
            let selected = list.isSelected(row: row)
            DisclosureGroup(isExpanded: .strip(isOpen: { list.isSelected(row: row) }, toggle: { send(list.selectEvent(row: row)) })) {
                AmenityRowDetails(row: row) { if let url = URL(string: row.directionsUrl) { openURL(url) } }
                    .amenityRowBackground(selected: true, plain: plain)
            } label: {
                AmenityRowLabel(row: row)
            }
            .disclosureGroupStyle(ExpandInPlaceStyle())
            .id(row.id)
            .amenityRowBackground(selected: selected, plain: plain)
            .accessibilityAddTraits(selected ? .isSelected : [])
            .accessibilityValue(Text(LabelText.shared.expanded(expanded: selected)))
        }
        if let showAll = list.showAll {
            AppTextButton(showAll) { send(list.showAllEvent) }
                .amenityRowBackground(selected: false, plain: plain)
        }
        // The OpenStreetMap credit, on a place's own card; a trail's or segment's page credits it once for the whole page.
        if let credit = list.credit {
            Text(credit)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .amenityRowBackground(selected: false, plain: plain)
        }
    }

    private func send(_ event: any AmenityEvent) {
        list.eventSink(event)
    }
}

/// A row that opens its lines under itself: the label with a down chevron that turns up while open, the lines below. The system's
/// disclosure arrow points right, which a list reads as a push to another page.
private struct ExpandInPlaceStyle: DisclosureGroupStyle {
    func makeBody(configuration: Configuration) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Button {
                configuration.isExpanded.toggle()
            } label: {
                HStack(spacing: 8) {
                    configuration.label.frame(maxWidth: .infinity, alignment: .leading)
                    Image(systemName: configuration.isExpanded ? "chevron.up" : "chevron.down")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(.tertiary)
                        .accessibilityHidden(true)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if configuration.isExpanded {
                configuration.content
            }
        }
    }
}

/// An amenity's place row, closed: its tile, its name or kind over the muted line, and the trailing figure, read as one phrase.
struct AmenityRowLabel: View {
    let row: AmenityRow

    var body: some View {
        AppItemRow(Text(row.title), lines: row.line.map { [Text($0)] } ?? []) {
            AmenityTile(glyph: row.glyph, numeral: row.numeral)
        }
        .figure(figure)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(row.spoken))
    }

    /// "3.2" over "mi in", or Start or End alone; none in a map's box without a centre.
    private var figure: AppItemFigure? {
        if let end = row.end {
            return AppItemFigure(value: Text(end), caption: nil)
        }
        return row.value.map { AppItemFigure(value: Text($0.value), caption: Text($0.unit)) }
    }
}

/// An open amenity row's lines (places/amenities): each detail's label with its value trailing (a link opening when tapped),
/// OpenStreetMap's description when it has one, its source, and one outlined Directions (none for a rapid, out on the water).
struct AmenityRowDetails: View {
    let row: AmenityRow
    /// Whether Directions fills the width (a pinned card's), rather than a row's small button.
    var wide = false
    let directions: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(row.shownDetails.enumerated()), id: \.offset) { _, line in
                AmenityDetailRow(line: line)
            }
            if let about = row.about {
                Text(about).font(.subheadline).foregroundStyle(.primary).fixedSize(horizontal: false, vertical: true)
            }
            Text(row.source).font(.footnote).foregroundStyle(.secondary)
            if row.offersDirections {
                AppSecondaryButton(row.directions, small: !wide, wide: wide, action: directions)
            }
        }
        .padding(.vertical, 4)
    }
}

/// One detail of an open amenity: its label, and its value kept trailing on the line, as a form row keeps a control; a website or phone
/// number opens when tapped.
private struct AmenityDetailRow: View {
    let line: AmenityDetailLine

    var body: some View {
        LabeledContent {
            if let link = line.link.flatMap(URL.init(string:)) {
                // Borderless, so in a list row only the link takes the tap, not the whole row (and Directions with it).
                Link(destination: link) { Text(line.value).multilineTextAlignment(.trailing) }
                    .buttonStyle(.borderless)
            } else {
                Text(line.value).multilineTextAlignment(.trailing).foregroundStyle(.primary)
            }
        } label: {
            Text(line.label).foregroundStyle(.secondary)
        }
        .font(.subheadline)
    }
}

/// An amenity kind's glyph in ink on a neutral tile (places/amenities): never a sign's colours, the violet or the amber. As wide as a
/// summit's swatch, so names line up down a list of places. A graded rapid's tile holds its class numeral ("IV") bold in ink in the
/// glyph's place, never a trail rating's colours.
struct AmenityTile: View {
    let glyph: AmenityGlyph
    var numeral: String?

    var body: some View {
        AmenityFace(glyph: glyph, numeral: numeral, side: 16, numeralFont: .system(size: 12, weight: .bold))
            .foregroundStyle(.primary)
            .frame(width: 26, height: 26)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 7, style: .continuous))
            .accessibilityHidden(true)
    }
}

/// An amenity's disc on a map (places/amenities, the cave line arrow's mark family): its glyph in ink on the surface colour with a small
/// shadow and a hairline ring that keeps it apart from a dark map, or a graded rapid's class numeral in its place; while selected, the
/// violet ring and a size up. The rows carry it, so VoiceOver skips it.
struct AmenityMapMark: View {
    let glyph: AmenityGlyph
    let selected: Bool
    var numeral: String?

    init(glyph: AmenityGlyph, selected: Bool, numeral: String? = nil) {
        self.glyph = glyph
        self.selected = selected
        self.numeral = numeral
    }

    /// `mark`'s disc: its glyph, or its numeral.
    init(_ mark: AmenityMark) {
        self.init(glyph: mark.glyph, selected: mark.selected, numeral: mark.numeral)
    }

    var body: some View {
        let size: CGFloat = selected ? AmenityMarks.selectedSize : AmenityMarks.size
        AmenityFace(glyph: glyph, numeral: numeral, side: selected ? 18 : 14, numeralFont: .system(size: selected ? 12 : 10, weight: .bold))
            .foregroundStyle(Color.primary)
            .frame(width: size, height: size)
            .background(Color(.systemBackground), in: Circle())
            .overlay {
                if selected {
                    Circle().strokeBorder(.tint, lineWidth: 2)
                } else {
                    Circle().strokeBorder(Color(.separator), lineWidth: 1)
                }
            }
            .shadow(color: .black.opacity(0.25), radius: 2, y: 1)
            .accessibilityHidden(true)
    }
}

/// What a tile or disc holds: a graded rapid's numeral, or its kind's glyph.
private struct AmenityFace: View {
    let glyph: AmenityGlyph
    let numeral: String?
    let side: CGFloat
    let numeralFont: Font

    var body: some View {
        if let numeral {
            Text(verbatim: numeral).font(numeralFont).lineLimit(1).fixedSize()
        } else {
            AmenityGlyphImage(glyph: glyph, side: side)
        }
    }
}

/// An amenity kind's glyph fitted inside a `side`-point square, so a wide symbol (the hut's lodge) keeps the same margin on its tile or
/// disc as a narrow one rather than filling it edge to edge. A kind no SF Symbol says (put-ins, take-outs, portages and rapids, whose
/// system arrows and walking figure read as download, upload and hike) draws the shared UI's drawable instead (`nativeDrawable`).
private struct AmenityGlyphImage: View {
    let glyph: AmenityGlyph
    let side: CGFloat

    var body: some View {
        if let drawable = glyph.nativeDrawable {
            Image(drawable: drawable)
                .renderingMode(.template)
                .resizable()
                .scaledToFit()
                .frame(width: side, height: side)
        } else if let symbol = glyph.sfSymbol {
            Image(systemName: symbol)
                .resizable()
                .fontWeight(.semibold)
                .scaledToFit()
                .frame(width: side, height: side)
        }
    }
}

/// The amenity discs a place's map draws and what a tap on one does (places/amenities): one card's (`AmenityList`), or a river page's
/// Rapids and Along the way together, sharing one selection (`PathState.amenityMarks`, `SegmentState.amenityMarks`).
struct MapAmenities {
    let marks: [AmenityMark]
    /// The open row's id, which raises the sheet.
    let selected: String?
    /// Where the map moves to frame the selected mark, once per request.
    let focus: MapCameraRequest?
    let select: (String) -> Void
    /// Closes the open row, for a map whose card shows it (the enlarged segment map).
    let close: (() -> Void)?

    init(marks: [AmenityMark], selected: String?, focus: MapCameraRequest?, select: @escaping (String) -> Void, close: (() -> Void)? = nil)
    {
        self.marks = marks
        self.selected = selected
        self.focus = focus
        self.select = select
        self.close = close
    }

    init(_ list: AmenityList) {
        self.init(
            marks: list.shownMarks, selected: list.selected, focus: list.focus, select: { list.eventSink(list.markEvent(id: $0)) },
            close: { list.eventSink(list.closeEvent) })
    }
}

/// Which amenity marks a MapKit map draws (places/amenities): under `AmenityMark.MAX_SPAN_DEGREES` of latitude, at most
/// `AmenityMark.MAX_DRAWN`, nearest the map's centre first, and the selected one always (`AmenityMark.drawnAtSpan`).
enum AmenityMarks {
    static let size: CGFloat = 24
    static let selectedSize: CGFloat = 30
    /// How far from a disc's centre a tap still takes it, in points: half the disc and a little more for a finger.
    static let tapReach: CGFloat = 22

    /// The marks drawn on a map showing `span` degrees of latitude about `centre`.
    static func drawn(_ marks: [AmenityMark], span: Double, centre: CLLocationCoordinate2D?) -> [AmenityMark] {
        let shown = marks.filter { $0.drawnAtSpan(spanDegrees: span) }
        let limit = Int(AmenityMark.Companion.shared.MAX_DRAWN)
        guard shown.count > limit else { return shown }
        let nearest = shown.sorted { distance($0, centre) < distance($1, centre) }
        let selected = shown.filter(\.selected)
        let rest = nearest.filter { !$0.selected }.prefix(limit - selected.count)
        return selected + rest
    }

    /// The drawn mark whose disc is within reach of `point`, nearest first, by `place`, which says where a coordinate is on the screen.
    static func hit(_ marks: [AmenityMark], at point: CGPoint, place: (CLLocationCoordinate2D) -> CGPoint?) -> AmenityMark? {
        marks.compactMap { mark in place(mark.point.coordinate).map { (mark, hypot($0.x - point.x, $0.y - point.y)) } }
            .filter { $0.1 <= tapReach }
            .min { $0.1 < $1.1 }?.0
    }

    /// A mark a stand-in draws and where.
    struct Placed {
        let mark: AmenityMark
        let at: CGPoint
    }

    /// Where a stand-in (a map's sketch, which has no zoom) draws `marks`, placed by `place`: every one it has room for, as the shared
    /// preview does. By Kotlin's `AmenityMark.priority` (the selected one, then the harder rapid), a disc whose centre falls within a disc's
    /// width of one already kept drops out rather than overlap it; the kept ones come lowest first, so the selected one lies on top.
    static func uncrowded(_ marks: [AmenityMark], place: (AmenityMark) -> CGPoint?) -> [Placed] {
        var kept: [Placed] = []
        for mark in AmenityMark.Companion.shared.byPriority(marks: marks) {
            guard let at = place(mark), !kept.contains(where: { hypot($0.at.x - at.x, $0.at.y - at.y) < size }) else { continue }
            kept.append(Placed(mark: mark, at: at))
        }
        return kept.reversed()
    }

    private static func distance(_ mark: AmenityMark, _ centre: CLLocationCoordinate2D?) -> Double {
        guard let centre else { return 0 }
        let lat = mark.point.lat - centre.latitude
        let lng = (mark.point.lng - centre.longitude) * cos(centre.latitude * .pi / 180)
        return lat * lat + lng * lng
    }
}

extension AmenityMarks {
    /// The marks drawn on a map that last stopped on `region`, or every one it would draw at any span before it has stopped once.
    static func drawn(_ marks: [AmenityMark], in region: MKCoordinateRegion?) -> [AmenityMark] {
        drawn(marks, span: region?.span.latitudeDelta ?? .infinity, centre: region?.center)
    }
}

/// The amenity discs a MapKit map draws (`AmenityMarks.drawn` says which), each centred on its place, untitled: the rows name them.
struct AmenityMapMarks: MapContent {
    let marks: [AmenityMark]

    var body: some MapContent {
        ForEach(marks, id: \.id) { mark in
            Annotation("", coordinate: mark.point.coordinate, anchor: .center) {
                AmenityMapMark(mark)
            }
            .annotationTitles(.hidden)
        }
    }
}

extension View {
    /// A map's taps on its amenity discs (`drawn`, placed by `proxy`): a tap within reach of one goes to `onMark` when there is one, and
    /// any other to `otherwise` with where it fell. Ahead of the map's own gestures: a plain or simultaneous tap gesture on a `Map` never
    /// fires (seen on iOS 26), and a tap doesn't compete with its pan and pinch, which still work.
    func amenityTaps(
        _ drawn: [AmenityMark], proxy: MapProxy, including mask: GestureMask = .all, onMark: ((AmenityMark) -> Void)?,
        otherwise: @escaping (CGPoint) -> Void
    ) -> some View {
        highPriorityGesture(
            SpatialTapGesture().onEnded { tapped in
                if let onMark, let mark = AmenityMarks.hit(drawn, at: tapped.location, place: { proxy.convert($0, to: .local) }) {
                    onMark(mark)
                } else {
                    otherwise(tapped.location)
                }
            }, including: mask)
    }
}

extension View {
    /// An amenity row's ground: the selected shading while open, else the list's own (clear on the trail page's plain sheet).
    @ViewBuilder fileprivate func amenityRowBackground(selected: Bool, plain: Bool) -> some View {
        if selected {
            listRowBackground(Color.selectedRow)
        } else if plain {
            listRowBackground(Color.clear)
        } else {
            self
        }
    }
}
