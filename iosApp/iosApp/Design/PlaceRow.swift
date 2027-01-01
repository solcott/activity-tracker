import SwiftUI

/// What leads a place row or a selection's card (DESIGN.md "Place row"): a trail's rating swatch, a dive site's navy ring (holding the
/// cave diver's line arrow at a cave or cavern, sites/cave-dive-sites), a summit's or pass's granite swatch, a crag's sandstone one, or
/// a water spot's sea-glass one, an indoor venue's steel one holding its lead facility's glyph, or nothing.
enum PlaceMark {
    case rating(TrailRating?)
    case site(overhead: Bool)
    case summit(pass: Bool)
    case crag(boulder: Bool)
    /// A surf or swim spot's sea-glass swatch holding its wave, kite or swimmer (sites/water-spots).
    case water(glyph: String)
    /// An indoor venue's steel swatch holding its lead facility's glyph (sites/venues).
    case venue(glyph: String)
    /// An amenity's glyph in ink on its neutral tile (places/amenities).
    case amenity(AmenityGlyph)
    /// A graded rapid's class numeral ("IV") in ink on the amenity's neutral tile (places/amenities).
    case rapid(String)
    case none

    /// The mark a Kotlin selection names: a rapid's numeral or an amenity's glyph, else its place's (`BrowseMark`).
    init(_ selection: BrowseSelection) {
        if let numeral = selection.rapidNumeral {
            self = .rapid(numeral)
        } else if let glyph = selection.amenityGlyph {
            self = .amenity(glyph)
        } else {
            self.init(selection.mark)
        }
    }

    /// The mark Kotlin gives a place (`ExploreTexts.mark`): a crag's, summit's, water spot's or venue's swatch (a whitewater section's
    /// is sea glass holding the river glyph), a dive site's ring, or a line's rating swatch.
    init(_ mark: BrowseMark) {
        if let crag = mark as? BrowseMark.Crag {
            self = .crag(boulder: crag.boulder)
        } else if let water = mark as? BrowseMark.Water {
            self = .water(glyph: water.glyph.drawable)
        } else if let venue = mark as? BrowseMark.Venue {
            self = .venue(glyph: venue.glyph.drawable)
        } else if let summit = mark as? BrowseMark.Summit {
            self = .summit(pass: summit.pass)
        } else if let site = mark as? BrowseMark.Site {
            self = .site(overhead: site.overhead)
        } else {
            self = .rating((mark as? BrowseMark.Line)?.rating)
        }
    }

    var view: some View { view(showsUnrated: false) }

    /// The mark; with [showsUnrated], a list of trails among sites', an unrated trail's is the grey line the map draws it in
    /// (segments/trail-ratings) rather than nothing.
    @ViewBuilder func view(showsUnrated: Bool) -> some View {
        switch self {
        case .rating(let rating): RatingSwatch(rating: rating, showsUnrated: showsUnrated)
        // As wide as a summit's swatch, so a dive site's name lines up with a trail's.
        case .site(let overhead):
            Circle()
                .strokeBorder(PlaceSignStyle.diveMark, lineWidth: 2.5)
                .frame(width: 22, height: 22)
                .overlay {
                    if overhead {
                        DrawableImage(name: "line_arrow", side: 14).foregroundStyle(PlaceSignStyle.diveMark)
                    }
                }
                .accessibilityHidden(true)
        case .summit(let pass):
            SummitGlyph(pass: pass)
                .fill(PlaceSignStyle.summit.ink)
                .frame(width: 17.5, height: 10)
                .frame(width: 22, height: 22)
                .background(PlaceSignStyle.summit.panel, in: RoundedRectangle(cornerRadius: 5, style: .continuous))
                .accessibilityHidden(true)
        // Sandstone holding the carabiner, or a boulder field's boulder, in cream (sites/crags; the summit swatch's rule).
        case .crag(let boulder):
            SignSwatch(glyph: CragTexts.shared.glyph(boulder: boulder).drawable, style: .crag)
        // Sea glass holding the spot's glyph in foam (sites/water-spots; the crag swatch's rule).
        case .water(let glyph):
            SignSwatch(glyph: glyph, style: .water)
        // Steel holding the lead facility's glyph in pale ink (sites/venues; the crag swatch's rule).
        case .venue(let glyph):
            SignSwatch(glyph: glyph, style: .venue)
        case .amenity(let glyph): AmenityTile(glyph: glyph)
        case .rapid(let numeral): AmenityTile(glyph: .Rapid, numeral: numeral)
        case .none: EmptyView()
        }
    }
}

/// A place's swatch (DESIGN.md "Place row"): its sign's panel holding `glyph` in the sign's ink, as a crag's sandstone, a water spot's sea
/// glass or a venue's steel, 22 points in a row, 16 on a feed card's or story's line.
struct SignSwatch: View {
    let glyph: String
    let style: PlaceSignStyle
    var size: CGFloat = 22

    var body: some View {
        DrawableImage(name: glyph, side: size * 15 / 22)
            .foregroundStyle(style.ink)
            .frame(width: size, height: size)
            .background(style.panel, in: RoundedRectangle(cornerRadius: size * 5 / 22, style: .continuous))
            .accessibilityHidden(true)
    }
}

/// A place in a list (DESIGN.md "Place row", the shared `PlaceRow`'s counterpart): its mark, its name, the muted line of what it is, how
/// far away it is or its length as a figure at the end of the name's first line (value over unit), then any trailing control (a starred
/// segment's star). It goes in the system's `List`, whose cells fill their section. `opens` is the tap on the row.
struct PlaceRow<Control: View>: View {
    private let mark: PlaceMark
    private let name: Text
    private let line: Text?
    private let value: ValueParts?
    private let note: (any AppText)?
    private let opens: (() -> Void)?
    private let control: Control
    private var showsUnrated = false

    init(
        mark: PlaceMark, name: Text, line: Text?, value: ValueParts?, note: (any AppText)? = nil, opens: (() -> Void)?,
        @ViewBuilder control: () -> Control
    ) {
        self.mark = mark
        self.name = name
        self.line = line
        self.value = value
        self.note = note
        self.opens = opens
        self.control = control()
    }

    var body: some View {
        AppItemRow(name, lines: line.map { [$0] } ?? [], opens: opens) {
            // A line's swatch is narrower than a site's: among sites' it takes their width, so the names line up.
            mark.view(showsUnrated: showsUnrated).frame(minWidth: showsUnrated ? 22 : nil)
        } trailing: {
            control
        }
        .note(note.map { Text($0) })
        .figure(value.map { AppItemFigure(value: Text($0.value), caption: Text($0.unit)) })
    }

    /// This row in a list of trails among sites, where every row leads with a mark (Explore): an unrated trail's grey line shows, and
    /// every mark takes a site's width.
    func amongSites() -> Self {
        var row = self
        row.showsUnrated = true
        return row
    }
}

extension PlaceRow where Control == EmptyView {
    init(mark: PlaceMark, name: Text, line: Text?, value: ValueParts?, note: (any AppText)? = nil, opens: (() -> Void)?) {
        self.init(mark: mark, name: name, line: line, value: value, note: note, opens: opens) { EmptyView() }
    }
}

extension Text {
    /// This line ending with `end`'s glyph and words after a dot when it has one ("… · ❄ Winter only", the shared `PlaceRow`'s line end),
    /// in the line's own colour; the glyph is decorative, since the word says it.
    func ending(_ end: PlaceLineEnd?) -> Text {
        guard let end else { return self }
        // The dot stays with the line and the glyph with its words (no-break spaces), so a wrap breaks only after the dot.
        return self + Text(verbatim: "\u{00A0}· ") + Text(Image(systemName: end.sfSymbol)).accessibilityLabel(Text(verbatim: ""))
            + Text(verbatim: "\u{00A0}")
            + Text(end.text)
    }
}
