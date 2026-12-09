import SwiftUI

/// A place page's sign (ui/card-pages, DESIGN.md "Place sign"), heading its map sheet edge to edge, as the shared `PlaceSignView`: a trail
/// sign in park brown with a routed groove and the rating shapes on a cream tile, a paved sign in asphalt with white edge lines and a dashed
/// yellow centre line between the name and the figures, or a dive sign in navy with the diver-down flag. Then the kicker, the name (the
/// page's heading) and the status badge, and the figures as Stat Blocks, each with its detail under it. `lines` are the page's own lines
/// under the name (a segment's original name and the trails it lies on), in the sign's ink. What it says and which look is Kotlin's
/// (`PlaceSign`).
struct PlaceSignView<Lines: View>: View {
    let sign: PlaceSign
    @ViewBuilder var lines: Lines
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let style = PlaceSignStyle.of(sign.look)
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .center, spacing: 12) {
                if sign.showsRatings { RatingTile(ratings: sign.shownRatings) }
                if sign.showsFlag { DiveFlag() }
                VStack(alignment: .leading, spacing: 2) {
                    Text(sign.kicker).font(.footnote).foregroundStyle(style.muted)
                    Text(verbatim: sign.name)
                        .font(.title2.weight(.semibold))
                        .lineLimit(3)
                        .accessibilityAddTraits(.isHeader)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if let status = sign.status { StatusBadge(mark: status, onPanel: style.ink) }
            }
            lines
            if sign.showsCentreLine {
                CentreLine()
                    .padding(.horizontal, -PlaceSignStyle.side)
                    .padding(.top, 12)
                    .padding(.bottom, 10)
            }
            let figures = sign.shownFigures
            if !figures.isEmpty {
                HStack(alignment: .top, spacing: 0) {
                    ForEach(figures.indices, id: \.self) { index in
                        let figure = figures[index]
                        VStack(alignment: .leading, spacing: 2) {
                            StatBlock(
                                value: Text(figure.value), label: Text(figure.label), alignment: .leading, font: .headline, ink: style.ink,
                                muted: style.muted)
                            if let detail = figure.detail { Text(detail).font(.footnote).foregroundStyle(style.muted) }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                .padding(.top, sign.showsCentreLine ? 0 : 12)
            }
        }
        .foregroundStyle(style.ink)
        .padding(.horizontal, PlaceSignStyle.side)
        .padding(.top, PlaceSignStyle.top)
        .padding(.bottom, PlaceSignStyle.side)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            ZStack {
                style.panel
                switch sign.look {
                case .Trail:
                    RoundedRectangle(cornerRadius: 16, style: .continuous).inset(by: 6).stroke(style.detail, lineWidth: 2)
                case .Paved:
                    VStack {
                        Rectangle().fill(style.detail).frame(height: 2).padding(.top, 4)
                        Spacer()
                        Rectangle().fill(style.detail).frame(height: 2).padding(.bottom, 4)
                    }
                default: EmptyView()
                }
            }
        }
        .overlay(alignment: .bottom) {
            if colorScheme == .dark, let edge = style.edge { Rectangle().fill(edge).frame(height: 1) }
        }
        .environment(\.colorScheme, .dark)
    }
}

extension PlaceSignView where Lines == EmptyView {
    init(sign: PlaceSign) {
        self.init(sign: sign) { EmptyView() }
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

/// The trail sign's tile: each rating's shape on cream, as a trailhead's rating plate shows them.
private struct RatingTile: View {
    let ratings: [SignRating]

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
        .accessibilityLabel(Text(ratings.map { AppStrings.string($0.rating.label) }.joined(separator: ", ")))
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
