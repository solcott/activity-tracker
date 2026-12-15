import SwiftUI

/// A place page's sign (ui/card-pages, DESIGN.md "Place sign"), heading its map sheet edge to edge, as the shared `PlaceSignView`: a trail
/// sign in park brown with a routed groove and the rating shapes on a cream tile, a paved sign in asphalt with white edge lines and a dashed
/// yellow centre line between the name and the figures, a dive sign in navy with the diver-down flag, or a summit or pass sign in granite
/// with faint engraved contour rings and a tile holding the peak or saddle glyph over the elevation (sites/summits), or a crag sign in rust
/// sandstone with faint cross-bedding and a cream tile holding the carabiner (a boulder field's boulder) over the grades (sites/crags), or a lap track's sign (segments/lap-tracks): tartan with white lane lines, or asphalt with a red-and-white kerb band, in the centre line's row, and a tile holding the lap oval over the lap. Then the kicker, the name (the
/// page's heading) and the status badge, "originally" its old name when renamed, and the figures as Stat Blocks, each with its detail
/// under it; with `openSubtitle` the line under the name opens its parent (a route's crag). `lines` are the page's own lines under the name (the trails a segment lies on), in the sign's ink. What it says and which look is Kotlin's
/// (`PlaceSign`).
struct PlaceSignView<Lines: View>: View {
    let sign: PlaceSign
    /// Makes the line under the name a link (a route's crag, climbing/route-records).
    var openSubtitle: (() -> Void)?
    @ViewBuilder var lines: Lines
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let style = PlaceSignStyle.of(sign.look)
        VStack(alignment: .leading, spacing: 0) {
            body(style)
                .padding(.horizontal, PlaceSignStyle.side)
                .padding(.top, PlaceSignStyle.top)
                .padding(.bottom, PlaceSignStyle.side)
            if let warning = sign.warning { OverheadBand(warning: warning, ink: style.ink) }
        }
        .foregroundStyle(style.ink)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            ZStack {
                style.panel
                switch sign.look {
                case .Trail:
                    RoundedRectangle(cornerRadius: 16, style: .continuous).inset(by: 6).stroke(style.detail, lineWidth: 2)
                case .Paved, .Kerb:
                    VStack {
                        Rectangle().fill(style.detail).frame(height: 2).padding(.top, 4)
                        Spacer()
                        Rectangle().fill(style.detail).frame(height: 2).padding(.bottom, 4)
                    }
                case .Summit, .Pass: ContourRings(colour: style.detail)
                case .Crag: CrossBedding(colour: style.detail)
                case .Water: SwellArcs(colour: style.detail)
                case .River: CurrentLines()
                case .Venue: SteelLines(colour: style.detail)
                default: EmptyView()
                }
            }
            .clipped()
        }
        .overlay(alignment: .bottom) {
            if colorScheme == .dark, let edge = style.edge { Rectangle().fill(edge).frame(height: 1) }
        }
        .environment(\.colorScheme, .dark)
    }

    /// The sign above its band: the tile, kicker, name and badge, the old name, the page's lines and the figures.
    private func body(_ style: PlaceSignStyle) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .center, spacing: 12) {
                if sign.showsRatings { RatingTile(ratings: sign.shownRatings, label: sign.ratingsLabel) }
                if sign.showsFlag { DiveFlag() }
                if sign.showsTile { ElevationTile(sign: sign, style: style) }
                if sign.showsGrades { GradeTile(grades: sign.grades, style: style) }
                if sign.showsSpot, let spot = sign.spot { SpotTile(spot: spot, style: style) }
                if sign.showsLap, let lap = sign.lap { LapTile(lap: lap, style: style) }
                if sign.showsRoof { RoofTile(style: style) }
                if sign.showsRiverTile { ClassTile(river: sign.riverClass, style: style) }
                VStack(alignment: .leading, spacing: 2) {
                    Text(sign.kicker).font(.footnote).foregroundStyle(style.muted)
                    Text(verbatim: sign.name)
                        .font(.title2.weight(.semibold))
                        .lineLimit(3)
                        .accessibilityAddTraits(.isHeader)
                    // A crag's area, as part of its name (sites/crags).
                    if let subtitle = sign.subtitle {
                        if let openSubtitle {
                            Button(action: openSubtitle) {
                                Text(subtitle).font(.subheadline).underline().foregroundStyle(style.muted)
                                    .multilineTextAlignment(.leading)
                            }
                            .buttonStyle(.plain)
                        } else {
                            Text(subtitle).font(.subheadline).foregroundStyle(style.muted)
                        }
                    }
                    // A venue's facilities (sites/venues).
                    let chips = sign.shownChips
                    if !chips.isEmpty { VenueChips(chips: chips, style: style).padding(.top, 8) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if let status = sign.status { StatusBadge(mark: status, onPanel: style.ink) }
            }
            if let original = sign.original {
                Text(original).font(.subheadline).foregroundStyle(style.muted).padding(.top, 4)
            }
            lines
            // The paved sign's centre line, or in its row a running track's lane lines or a velodrome's or circuit's kerb.
            let band = sign.showsCentreLine || sign.showsLaneLines || sign.showsKerb
            if band {
                Group {
                    if sign.showsLaneLines {
                        LaneLines()
                    } else if sign.showsKerb {
                        KerbBand()
                    } else {
                        CentreLine()
                    }
                }
                .padding(.horizontal, -PlaceSignStyle.side)
                .padding(.top, 12)
                .padding(.bottom, 10)
            }
            let figures = sign.shownFigures
            if !figures.isEmpty {
                FigureRow(figures, spacing: 0, font: .headline, ink: style.ink, muted: style.muted, detailFont: .footnote)
                    .padding(.top, band ? 0 : 12)
            }
        }
    }
}

extension PlaceSignView where Lines == EmptyView {
    init(sign: PlaceSign) {
        self.init(sign: sign) { EmptyView() }
    }
}

/// A cave's or cavern's warning band (sites/cave-dive-sites, DESIGN.md "Place sign"): edge to edge under the figures, deep navy under a
/// hairline, the warning triangle beside the title and its line, read as one phrase.
private struct OverheadBand: View {
    let warning: PlaceSignWarning
    let ink: Color

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(AppIcon.warning).font(.system(size: 17)).foregroundStyle(ink).padding(.top, 1)
            VStack(alignment: .leading, spacing: 2) {
                Text(warning.title).font(.subheadline.weight(.semibold)).foregroundStyle(ink)
                Text(warning.line).font(.footnote).foregroundStyle(PlaceSignStyle.overheadLine)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(12)
        .padding(.horizontal, PlaceSignStyle.side - 12)
        .background(PlaceSignStyle.overheadBand)
        .overlay(alignment: .top) { Rectangle().fill(PlaceSignStyle.overheadRule).frame(height: 1) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(warning.spoken))
    }
}

/// The paved sign's dashed yellow centre line, edge to edge as its own row, so no text runs over it.
private struct CentreLine: View {
    var body: some View {
        Canvas { context, size in
            var x: CGFloat = 0
            while x < size.width {
                context.fill(
                    Path(CGRect(x: x, y: 0, width: min(22, size.width - x), height: size.height)), with: .color(PlaceSignStyle.centreLine))
                x += 22 + 14
            }
        }
        .frame(height: 4)
        .accessibilityHidden(true)
    }
}

/// A running track's lane lines (segments/lap-tracks): three thin white lines edge to edge in the centre line's row.
private struct LaneLines: View {
    var body: some View {
        VStack(spacing: 5) {
            ForEach(0..<3, id: \.self) { _ in Rectangle().fill(PlaceSignStyle.laneLine).frame(height: 2) }
        }
        .accessibilityHidden(true)
    }
}

/// A velodrome's or circuit's kerb (segments/lap-tracks): red and white blocks edge to edge in the centre line's row.
private struct KerbBand: View {
    var body: some View {
        Canvas { context, size in
            var x: CGFloat = 0
            var red = true
            while x < size.width {
                context.fill(
                    Path(CGRect(x: x, y: 0, width: min(16, size.width - x), height: size.height)),
                    with: .color(red ? PlaceSignStyle.kerbRed : PlaceSignStyle.kerbWhite))
                x += 16
                red.toggle()
            }
        }
        .frame(height: 8)
        .accessibilityHidden(true)
    }
}

/// A lap track's tile (segments/lap-tracks): the sign's ink holding the lap oval over the lap and its unit in the panel's colour, read as
/// one phrase ("Lap 400 m").
private struct LapTile: View {
    let lap: SignLap
    let style: PlaceSignStyle

    var body: some View {
        VStack(spacing: 0) {
            LapOval().inset(by: 1).stroke(style.panel, lineWidth: 2).frame(width: 20, height: 11)
            Text(lap.value).font(.subheadline.weight(.bold)).monospacedDigit().lineLimit(1).padding(.top, 2)
            Text(lap.unit).font(.caption2).lineLimit(1)
        }
        .foregroundStyle(style.panel)
        .padding(4)
        // At least the tile's size, growing with large text rather than clipping the figure.
        .frame(minWidth: 56, minHeight: 56)
        .background(style.ink, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(lap.spoken))
    }
}

/// The trail sign's tile: each rating's shape on cream, as a trailhead's rating plate shows them.
private struct RatingTile: View {
    let ratings: [SignRating]
    let label: (any AppText)?

    var body: some View {
        let one = ratings.count == 1
        HStack(spacing: 6) {
            ForEach(ratings.indices, id: \.self) { index in
                RatingShape(rating: ratings[index].rating).frame(width: one ? 32 : 20, height: one ? 32 : 20)
            }
        }
        .padding(.horizontal, one ? 8 : 10)
        .frame(height: 48)
        .background(PlaceSignStyle.ratingTile, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label.map { Text($0) } ?? Text(verbatim: ""))
    }
}

/// A rating's shape as trail signs draw it: a white or green circle, a blue square, a black diamond, or two black diamonds.
private struct RatingShape: View {
    let rating: TrailRating

    var body: some View {
        Canvas { context, size in
            let side = min(size.width, size.height)
            let colour = GraphicsContext.Shading.color(TrailRatingStyle.line(rating))
            let centre = CGPoint(x: size.width / 2, y: size.height / 2)
            switch rating {
            case .EASIEST:
                let circle = Path(ellipseIn: CGRect(x: 0, y: 0, width: side, height: side))
                context.fill(circle, with: colour)
                context.stroke(
                    Path(ellipseIn: CGRect(x: 1, y: 1, width: side - 2, height: side - 2)), with: .color(TrailRatingStyle.casing(rating)),
                    lineWidth: 2)
            case .EASY:
                context.fill(Path(ellipseIn: CGRect(x: 0, y: 0, width: side, height: side)), with: colour)
            case .INTERMEDIATE:
                let inset = side * 0.1
                context.fill(
                    Path(
                        roundedRect: CGRect(x: inset, y: inset, width: side - inset * 2, height: side - inset * 2),
                        cornerRadius: side * 0.08),
                    with: colour)
            case .DIFFICULT:
                context.fill(diamond(at: centre, side: side * 0.7), with: colour)
            default:
                let half = side * 0.35
                context.fill(diamond(at: CGPoint(x: centre.x - half * 0.95, y: centre.y), side: half * 2 * 0.9), with: colour)
                context.fill(diamond(at: CGPoint(x: centre.x + half * 0.95, y: centre.y), side: half * 2 * 0.9), with: colour)
            }
        }
    }

    /// A square of side [side] turned on its corner, centred on [at].
    private func diamond(at centre: CGPoint, side: CGFloat) -> Path {
        let reach = side / 2 * 2.squareRoot()
        var path = Path()
        path.move(to: CGPoint(x: centre.x, y: centre.y - reach))
        path.addLine(to: CGPoint(x: centre.x + reach, y: centre.y))
        path.addLine(to: CGPoint(x: centre.x, y: centre.y + reach))
        path.addLine(to: CGPoint(x: centre.x - reach, y: centre.y))
        path.closeSubpath()
        return path
    }
}

/// The diver-down flag: red with a white stripe from top left to bottom right, edged in white.
private struct DiveFlag: View {
    var body: some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(PlaceSignStyle.flagRed))
            let band = size.width * 0.24
            let drop = band * size.height / size.width
            var stripe = Path()
            stripe.move(to: .zero)
            stripe.addLine(to: CGPoint(x: band, y: 0))
            stripe.addLine(to: CGPoint(x: size.width, y: size.height - drop))
            stripe.addLine(to: CGPoint(x: size.width, y: size.height))
            stripe.addLine(to: CGPoint(x: size.width - band, y: size.height))
            stripe.addLine(to: CGPoint(x: 0, y: drop))
            stripe.closeSubpath()
            context.fill(stripe, with: .color(.white))
        }
        .clipShape(RoundedRectangle(cornerRadius: 3))
        .padding(3)
        .background(.white, in: RoundedRectangle(cornerRadius: 3))
        .frame(width: 64, height: 46)
        .accessibilityHidden(true)
    }
}

/// A summit's or pass's tile, like a summit benchmark: the sign's ink holding the peak (or a pass's saddle) glyph over the elevation and
/// its unit in the granite, read as "Elevation 3,582 m"; the glyph alone, unread (the kicker names the kind), without an elevation.
private struct ElevationTile: View {
    let sign: PlaceSign
    let style: PlaceSignStyle

    var body: some View {
        let elevation = sign.elevation
        VStack(spacing: 0) {
            SummitGlyph(pass: sign.showsSaddle)
                .fill(style.panel)
                .frame(width: elevation == nil ? 31.5 : 17.5, height: elevation == nil ? 18 : 10)
            if let elevation {
                Text(elevation.value).font(.subheadline.weight(.bold)).monospacedDigit().lineLimit(1).padding(.top, 2)
                Text(elevation.unit).font(.caption2).lineLimit(1)
            }
        }
        .foregroundStyle(style.panel)
        .padding(4)
        // At least the tile's size, growing with large text rather than clipping the figure.
        .frame(minWidth: 56, minHeight: 56)
        .background(style.ink, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(elevation.map { Text($0.spoken) } ?? Text(verbatim: ""))
        .accessibilityHidden(elevation == nil)
    }
}

/// A crag's tile, like a topo's grade box: the sign's ink holding the carabiner (a boulder field's boulder) over the grade range in the
/// panel's rust, read as "Grades 5.10a to 5.13d"; the glyph alone, unread, without grades.
private struct GradeTile: View {
    let grades: SignGrades?
    let style: PlaceSignStyle

    var body: some View {
        let alone = grades?.hasRange != true
        VStack(spacing: 0) {
            Image(drawable: grades?.boulder == true ? "ic_boulder" : "ic_carabiner")
                .renderingMode(.template)
                .resizable()
                .scaledToFit()
                .frame(width: alone ? 26 : 16, height: alone ? 26 : 16)
            ForEach([grades?.firstLine, grades?.secondLine].compactMap { $0 }, id: \.self) { line in
                Text(verbatim: line).font(.caption.weight(.bold)).lineLimit(1)
            }
        }
        .foregroundStyle(style.panel)
        .padding(4)
        .frame(minWidth: 56, minHeight: 56)
        .background(style.ink, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(grades?.spoken.map { Text($0) } ?? Text(verbatim: ""))
        .accessibilityHidden(grades?.spoken == nil)
    }
}

/// A water spot's tile (sites/water-spots): foam holding the wave, kite or swimmer over the break or water in sea glass, read as one phrase
/// ("Reef break").
private struct SpotTile: View {
    let spot: SignSpot
    let style: PlaceSignStyle

    var body: some View {
        let alone = spot.word == nil
        VStack(spacing: 0) {
            Image(drawable: spot.glyph.drawable)
                .renderingMode(.template)
                .resizable()
                .scaledToFit()
                .frame(width: alone ? 26 : 16, height: alone ? 26 : 16)
            if let word = spot.word {
                Text(word).font(.caption.weight(.bold)).lineLimit(1)
            }
        }
        .foregroundStyle(style.panel)
        .padding(4)
        .frame(minWidth: 56, minHeight: 56)
        .background(style.ink, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spot.spoken.map { Text($0) } ?? Text(verbatim: ""))
        .accessibilityHidden(spot.spoken == nil)
    }
}

/// A whitewater section's tile (segments/path-page), the crag's grade tile in foam: the sign's ink holding the class in Roman numerals
/// over the hardest rapid's in parentheses ("III" over "(IV)") in the sea glass, read as one phrase ("Class III, hardest rapid IV"); the
/// river glyph alone, unread, without a class. Never a trail rating's colours.
private struct ClassTile: View {
    let river: SignClass?
    let style: PlaceSignStyle

    var body: some View {
        VStack(spacing: 0) {
            if let river {
                Text(verbatim: river.value).font(.title3.weight(.bold)).lineLimit(1)
                if let hardest = river.hardest {
                    Text(verbatim: hardest).font(.caption2.weight(.semibold)).lineLimit(1)
                }
            } else {
                Image(drawable: SpotGlyph.River.drawable)
                    .renderingMode(.template)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 26, height: 26)
            }
        }
        .foregroundStyle(style.panel)
        .padding(4)
        .frame(minWidth: 56, minHeight: 56)
        .background(style.ink, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(river.map { Text($0.spoken) } ?? Text(verbatim: ""))
        .accessibilityHidden(river == nil)
    }
}

/// A whitewater section's current lines (segments/path-page): long, gently waving lines across the whole board every 28 points, each
/// starting half a wave further along than the one above so they don't crest together, so a section reads apart from a surf spot on the
/// same sea glass.
private struct CurrentLines: View {
    var body: some View {
        Canvas { context, size in
            let step: CGFloat = 28
            let swing: CGFloat = 5
            let wave: CGFloat = 96
            var y = step * 0.7
            var row = 0
            while y < size.height + swing {
                var x = -wave * CGFloat(row % 2) / 2
                var path = Path()
                path.move(to: CGPoint(x: x, y: y))
                var up = true
                while x < size.width {
                    path.addQuadCurve(to: CGPoint(x: x + wave, y: y), control: CGPoint(x: x + wave / 2, y: y + (up ? -swing : swing)))
                    x += wave
                    up.toggle()
                }
                context.stroke(path, with: .color(PlaceSignStyle.currentLine), lineWidth: 1.4)
                y += step
                row += 1
            }
        }
        .accessibilityHidden(true)
    }
}

/// A venue's tile, the same on every venue (sites/venues): the sign's ink holding the roof over "Venue" in the steel; unread, as the
/// kicker names the kind.
private struct RoofTile: View {
    let style: PlaceSignStyle

    var body: some View {
        VStack(spacing: 2) {
            Image(drawable: VenueGlyph.Roof.drawable)
                .renderingMode(.template)
                .resizable()
                .scaledToFit()
                .frame(width: 22, height: 22)
            Text(VenueTexts.shared.tileWord).font(.caption.weight(.bold)).lineLimit(1)
        }
        .foregroundStyle(style.panel)
        .padding(4)
        .frame(minWidth: 56, minHeight: 56)
        .background(style.ink, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityHidden(true)
    }
}

/// A venue's facility chips under its name (sites/venues): each its glyph and word in the steel on the sign's ink, wrapping onto more
/// lines.
private struct VenueChips: View {
    let chips: [SignChip]
    let style: PlaceSignStyle

    var body: some View {
        FlowRow(spacing: 6, lineSpacing: 6) {
            ForEach(chips.indices, id: \.self) { index in
                let chip = chips[index]
                HStack(spacing: 4) {
                    Image(drawable: chip.glyph.drawable)
                        .renderingMode(.template)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 14, height: 14)
                        .accessibilityHidden(true)
                    Text(chip.word).font(.footnote.weight(.semibold))
                }
                .foregroundStyle(style.panel)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(style.ink, in: RoundedRectangle(cornerRadius: 5, style: .continuous))
                .accessibilityElement(children: .combine)
            }
        }
    }
}

/// The venue sign's faint horizontal lines: a hairline every 16 points down the board, as ribbed steel cladding reads.
private struct SteelLines: View {
    let colour: Color

    var body: some View {
        Canvas { context, size in
            var y: CGFloat = 15
            while y < size.height {
                context.fill(Path(CGRect(x: 0, y: y, width: size.width, height: 1)), with: .color(colour))
                y += 16
            }
        }
        .accessibilityHidden(true)
    }
}

/// The water sign's swell: faint wide arcs around a point below the sign's middle, as swell lines roll toward a beach.
private struct SwellArcs: View {
    let colour: Color

    var body: some View {
        Canvas { context, size in
            let centre = CGPoint(x: size.width / 2, y: size.height * 1.6)
            let step: CGFloat = 12
            var ry = step
            while ry < centre.y + step {
                let rx = ry * 2.3
                context.stroke(
                    Path(ellipseIn: CGRect(x: centre.x - rx, y: centre.y - ry, width: rx * 2, height: ry * 2)),
                    with: .color(colour), lineWidth: 1)
                ry += step
            }
        }
        .accessibilityHidden(true)
    }
}

/// The crag sign's cross-bedding: faint lines sloping gently across the sandstone in sets, alternate sets leaning the other way, as a
/// sandstone face's beds run.
private struct CrossBedding: View {
    let colour: Color

    var body: some View {
        Canvas { context, size in
            let slope: CGFloat = 0.12
            let step: CGFloat = 9
            var y = -size.width * slope
            var set = 0
            while y < size.height + size.width * slope {
                let lean = set % 2 == 0 ? slope : -slope / 2
                var line = Path()
                line.move(to: CGPoint(x: 0, y: y))
                line.addLine(to: CGPoint(x: size.width, y: y + size.width * lean))
                context.stroke(line, with: .color(colour), lineWidth: 1)
                y += step
                if Int(y / step) % 4 == 0 { set += 1 }
            }
        }
        .accessibilityHidden(true)
    }
}

/// The summit sign's engraved contour rings: concentric ellipses around a point beyond its bottom right corner, as a topographic map's
/// contours ring a summit, faint enough to read as texture in the granite.
private struct ContourRings: View {
    let colour: Color

    var body: some View {
        Canvas { context, size in
            let centre = CGPoint(x: size.width * 0.85, y: size.height * 1.2)
            let farthest = (max(centre.x, size.width - centre.x) + centre.y) * 1.5
            var radius: CGFloat = 15
            while radius < farthest {
                let ry = radius * 0.7
                context.stroke(
                    Path(ellipseIn: CGRect(x: centre.x - radius, y: centre.y - ry, width: radius * 2, height: ry * 2)),
                    with: .color(colour), lineWidth: 1)
                radius += 15
            }
        }
        .accessibilityHidden(true)
    }
}

/// The peak glyph (a main summit with a lower shoulder to its right) or, for a pass, the saddle (two rises with the dip between them), on a
/// flat base, as the shared sign draws them.
nonisolated struct SummitGlyph: Shape {
    let pass: Bool

    func path(in rect: CGRect) -> Path {
        let w = rect.width
        let h = rect.height
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.maxY))
        if pass {
            path.addLine(to: CGPoint(x: rect.minX + w * 0.22, y: rect.minY))
            path.addQuadCurve(
                to: CGPoint(x: rect.minX + w * 0.78, y: rect.minY), control: CGPoint(x: rect.midX, y: rect.minY + h * 1.1))
        } else {
            path.addLine(to: CGPoint(x: rect.minX + w * 6 / 14, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.minX + w * 9 / 14, y: rect.minY + h * 0.5))
            path.addLine(to: CGPoint(x: rect.minX + w * 10.5 / 14, y: rect.minY + h * 2.5 / 8))
        }
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
        path.closeSubpath()
        return path
    }
}
