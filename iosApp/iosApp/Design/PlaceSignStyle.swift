import SwiftUI

/// A place sign's colours by its look (ui/card-pages, DESIGN.md "Place sign"), as the shared `PlaceSignColors`, whose values the catalog's
/// `PlaceSign…Color` sets hold (`PlaceSignCatalogTest`): the same in light and dark, since a sign is a sign; the paved and dive signs draw
/// a hairline (`edge`) under them in dark to part them from the sheet.
struct PlaceSignStyle {
    let panel: Color
    let ink: Color
    let muted: Color
    /// The groove or edge lines drawn on the panel.
    let detail: Color
    let edge: Color?

    static func of(_ look: PlaceSignLook) -> PlaceSignStyle {
        switch look {
        case .Trail: trail
        case .Paved, .Kerb: paved
        case .Tartan: tartan
        case .Summit, .Pass: summit
        case .Crag: crag
        case .Water, .River: water
        case .Venue: venue
        default: dive
        }
    }

    /// Park brown with cream lettering and a routed groove: a dirt, mixed or unknown trail.
    static let trail = PlaceSignStyle(
        panel: Color(.placeSignTrailPanel), ink: Color(.placeSignTrailInk), muted: Color(.placeSignTrailMuted),
        detail: Color(.placeSignTrailMuted).opacity(0.4), edge: nil)
    /// Asphalt with white lettering and edge lines: a paved trail or a road.
    static let paved = PlaceSignStyle(
        panel: Color(.placeSignPavedPanel), ink: .white, muted: Color(.placeSignPavedMuted), detail: .white.opacity(0.7),
        edge: .white.opacity(0.2))
    /// A dive site's ring and line arrow, in a row and on a map: the dive sign's navy, or its pale blue in dark, where the navy wouldn't
    /// show.
    static let diveMark = Color(
        UIColor { UIColor($0.userInterfaceStyle == .dark ? Color(.placeSignDiveMuted) : Color(.placeSignDivePanel)) })
    /// Diver-down navy with white lettering: a dive site.
    static let dive = PlaceSignStyle(
        panel: Color(.placeSignDivePanel), ink: .white, muted: Color(.placeSignDiveMuted), detail: Color(.placeSignDiveMuted),
        edge: .white.opacity(0.2))

    /// Granite with near-white lettering and faint engraved contour rings: a summit or pass. Its tile is `ink` holding the glyph and the
    /// elevation in `panel`.
    static let summit = PlaceSignStyle(
        panel: Color(.placeSignSummitPanel), ink: Color(.placeSignSummitInk), muted: Color(.placeSignSummitMuted),
        detail: .white.opacity(0.08), edge: .white.opacity(0.2))

    /// Rust sandstone with cream lettering and faint cross-bedding lines: a crag (sites/crags). Its tile is `ink` holding the carabiner
    /// (a boulder field's boulder) over the grade range in `panel`.
    static let crag = PlaceSignStyle(
        panel: Color(.placeSignCragPanel), ink: Color(.placeSignCragInk), muted: Color(.placeSignCragMuted),
        detail: .white.opacity(0.055), edge: .white.opacity(0.2))

    /// Sea glass with foam lettering and faint swell arcs: a surf or swim spot (sites/water-spots). Its tile is `ink` holding the wave,
    /// kite or swimmer over the break or water in `panel`.
    static let water = PlaceSignStyle(
        panel: Color(.placeSignWaterPanel), ink: Color(.placeSignWaterInk), muted: Color(.placeSignWaterMuted),
        detail: .white.opacity(0.06), edge: .white.opacity(0.2))

    /// Steel blue-grey with pale lettering and faint horizontal lines, as ribbed steel cladding: an indoor venue (sites/venues). Its tile
    /// is `ink` holding the roof over "Venue" in `panel`, and its facility chips are the tile's colours.
    static let venue = PlaceSignStyle(
        panel: Color(.placeSignVenuePanel), ink: Color(.placeSignVenueInk), muted: Color(.placeSignVenueMuted),
        detail: .white.opacity(0.045), edge: .white.opacity(0.2))

    /// Terracotta tartan with warm white lettering: a running track (segments/lap-tracks). Its lane lines are white in the centre line's
    /// row, and its lap tile is `ink` holding the lap oval and the lap in `panel`.
    static let tartan = PlaceSignStyle(
        panel: Color(.placeSignTartanPanel), ink: Color(.placeSignTartanInk), muted: Color(.placeSignTartanMuted),
        detail: .clear, edge: .white.opacity(0.2))

    /// A whitewater section's long current lines across the water sign's sea glass (segments/path-page): white at about 10%.
    static let currentLine = Color.white.opacity(0.1)

    /// The paved sign's dashed centre line.
    static let centreLine = Color(.placeSignCentreLine)
    /// The diver-down flag's red.
    static let flagRed = Color(.placeSignFlagRed)
    /// The red of a velodrome's or circuit's kerb band (segments/lap-tracks), striped with `kerbWhite`.
    static let kerbRed = Color(.placeSignKerbRed)
    static let kerbWhite = Color.white
    /// A running track's lane lines.
    static let laneLine = Color.white
    /// The cream tile a trail sign's rating shapes sit on.
    static let ratingTile = Color(.placeSignRatingTile)
    /// A cave's or cavern's warning band, deeper than the dive panel, its line in `overheadLine` and a hairline (`overheadRule`) over it.
    static let overheadBand = Color(.placeSignOverheadBand)
    static let overheadLine = Color(.placeSignOverheadLine)
    static let overheadRule = Color.white.opacity(0.14)

    static let side: CGFloat = 16
    /// The top margin of an edge-to-edge sign.
    static let top: CGFloat = 24
    /// A board's corner radius, which its groove is concentric with.
    static let boardCorner: CGFloat = 16
    /// How far a board sits in from the sheet's sides, as the cards under it do.
    static let boardInset: CGFloat = 16
    /// How far below the sheet's top edge a board starts, under the grabber.
    static let boardTop: CGFloat = 20
}
