import SwiftUI

/// The activity page's header (feed/activity-page-layout, DESIGN.md "Activity header"), drawing Kotlin's `ActivityLogbook` as the shared
/// `ActivityHeader` does: a band of the app's dusk violet across the page holding the activity's picture and what names and sums it up:
/// the title after the sport's icon, as the page's heading, the author with the start and device, the club event, dive site and
/// description, the hero figures and the story, each item scrolling to its section through `jump`. A route or photos lead it on a phone
/// and an effort picture follows its words; from 600 points (`beside`) either stands at its trailing edge, over the page's trailing column
/// when it is `paned`, a route or photos in a rounded frame. It is one list row, as wide as the list, its words between `leading` and `trailing`. `titlePlaced` and `placed` hear where the title and the header end on screen, so the
/// bar can take the title, then its own colours back, once each has scrolled away (`ListHeadline`).
struct ActivityHeaderView: View {
    let page: ActivityDetailPage
    let card: ActivityCardContent
    let logbook: ActivityLogbook
    let map: RouteMap?
    let mosaic: MediaMosaic?
    let picture: EffortPicture?
    let beside: Bool
    let paned: Bool
    let leading: CGFloat
    let trailing: CGFloat
    let jump: (String) -> Void
    /// Opens the section the effort picture is drawn from; nil while the page has none.
    var openPicture: (() -> Void)?
    var titlePlaced: (CGFloat) -> Void = { _ in }
    var placed: (CGFloat) -> Void = { _ in }

    /// The page's own appearance, which its map keeps.
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Group {
            if beside, mosaic != nil || picture != nil {
                BesidePicture(leading: leading, trailing: trailing, paned: paned, framed: mosaic != nil) {
                    words
                    if let mosaic {
                        mosaicView(mosaic, height: nil)
                    } else if let picture {
                        effort(picture)
                    }
                }
            } else {
                VStack(alignment: .leading, spacing: 0) {
                    if let mosaic { mosaicView(mosaic, height: MediaMosaicLayout.height) }
                    words.padding(.leading, leading).padding(.trailing, trailing)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .onHeader()
        .background(HeaderColors.ground)
        .onGeometryChange(for: CGFloat.self) {
            $0.frame(in: .global).maxY
        } action: {
            placed($0)
        }
    }

    private var words: some View {
        HeaderWords(
            page: page, card: card, logbook: logbook, jump: jump, titlePlaced: titlePlaced, beside: beside,
            picture: beside || mosaic != nil ? nil : picture.map { AnyView(effort($0)) })
    }

    private func effort(_ picture: EffortPicture) -> some View {
        EffortPictureView(picture: picture, height: 200).opensPicture(openPicture)
    }

    /// Square tiles, the header showing between them.
    private func mosaicView(_ mosaic: MediaMosaic, height: CGFloat?) -> some View {
        MediaMosaicView(
            mosaic: mosaic, content: card, revealed: page.revealed.contains(key: page.activity.uri.value),
            reveal: { page.revealed.eventSink(page.activity.uri.value) },
            open: { page.eventSink(ActivityDetailEvent.OpenMedia(index: $0)) },
            height: height, corner: 0, gap: 2, framed: beside ? MediaMosaicLayout.cardCorner : nil, effort: picture, openEffort: openPicture
        ) {
            if let map {
                RouteMapView(map: map, height: height, expand: { page.eventSink(ActivityDetailEvent.OpenMap.shared) })
                    .background(Color(.secondarySystemBackground))
                    .offHeader(scheme)
            }
        }
    }
}

/// The words on the page's leading side and the picture at its trailing edge: as wide as the text of the column under it on a page with one
/// (`paned`), else at most that and at most half. A `framed` picture is as tall as the words, within `heights`.
private struct BesidePicture: Layout {
    let leading: CGFloat
    let trailing: CGFloat
    let paned: Bool
    let framed: Bool

    /// Over and under the picture, as over and under the words.
    static let edge: CGFloat = 24
    /// Between the words and the picture.
    private static let gap: CGFloat = 32
    /// So a framed picture is never a sliver, nor a tower beside a long description.
    private static let heights: ClosedRange<CGFloat> = 270...360
    /// The trailing column's text's width.
    private static let column = SidePane.width - 2 * PageRhythm.gutter

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.replacingUnspecifiedDimensions(by: CGSize(width: 800, height: 0)).width
        return CGSize(width: width, height: measured(width, subviews).height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard subviews.count == 2 else { return }
        let (words, picture, height) = measured(bounds.width, subviews)
        subviews[0].place(
            at: CGPoint(x: bounds.minX + leading, y: bounds.minY), anchor: .topLeading,
            proposal: ProposedViewSize(width: words, height: nil))
        subviews[1].place(
            at: CGPoint(x: bounds.maxX - trailing, y: bounds.minY + Self.edge), anchor: .topTrailing,
            proposal: ProposedViewSize(width: picture, height: framed ? frame(height) : nil))
    }

    /// The framed picture's height in a header this tall.
    private func frame(_ height: CGFloat) -> CGFloat {
        min(max(height - 2 * Self.edge, Self.heights.lowerBound), Self.heights.upperBound)
    }

    private func measured(_ width: CGFloat, _ subviews: Subviews) -> (words: CGFloat, picture: CGFloat, height: CGFloat) {
        guard subviews.count == 2 else { return (0, 0, 0) }
        let content = max(0, width - leading - trailing)
        let picture = paned ? min(Self.column, content) : min(Self.column, max(0, content - Self.gap) / 2)
        let words = max(0, content - picture - Self.gap)
        let drawn = framed ? Self.heights.lowerBound : subviews[1].sizeThatFits(ProposedViewSize(width: picture, height: nil)).height
        let text = subviews[0].sizeThatFits(ProposedViewSize(width: words, height: nil)).height
        return (words, picture, max(text, drawn + 2 * Self.edge))
    }
}

/// Everything in the header but its picture, in the order the page is read; `picture` is what a phone puts under the story.
private struct HeaderWords: View {
    let page: ActivityDetailPage
    let card: ActivityCardContent
    let logbook: ActivityLogbook
    let jump: (String) -> Void
    let titlePlaced: (CGFloat) -> Void
    /// On a wide page, the words start level with the picture and the figures may go four to a row.
    let beside: Bool
    let picture: AnyView?

    @Environment(\.stats) private var stats
    /// From this width the words take more room and a larger title.
    @State private var roomy = false
    /// The sport's icon, as `SportIcon` scales it.
    @ScaledMetric(relativeTo: .body) private var iconSide: CGFloat = 24

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            title
            HeaderAuthorLine(page: page, logbook: logbook)
            VStack(alignment: .leading, spacing: 6) {
                HeaderPlaceLines(page: page)
                if let about = card.descriptionText() {
                    MentionedText(text: about, selectable: true) { page.eventSink(ActivityDetailEvent.OpenMention(target: $0)) }
                }
            }
            let figures = logbook.figures.elements(as: Figure.self)
            if !figures.isEmpty {
                HeaderFigures(figures: figures, wide: beside).padding(.top, 14)
            }
            // Which of them the athlete edited or added by hand (feed/figure-corrections).
            if let typed = logbook.typedFigures(units: stats.units) {
                Text(typed).font(.subheadline).foregroundStyle(.muted).padding(.top, 8)
            }
            if logbook.hasStory {
                HeaderStory(story: logbook.story.elements(as: LogbookStory.self), jump: jump).padding(.top, 6)
            }
            if let lock = ActivityPageTexts.shared.mapLock(page: page) {
                LockLabel(lock).font(.footnote).foregroundStyle(.muted).padding(.top, 8)
            }
            if let picture { picture.padding(.top, 12).padding(.bottom, 8) }
        }
        .padding(.vertical, beside || roomy ? BesidePicture.edge : 16)
        .frame(maxWidth: CGFloat(LayoutSizes.shared.HEADER_WORDS_MAX_WIDTH), alignment: .leading)
        .frame(maxWidth: .infinity, alignment: .leading)
        .onGeometryChange(for: Bool.self) {
            $0.size.width >= 440
        } action: {
            roomy = $0
        }
    }

    private var title: some View {
        let font: Font = roomy ? .largeTitle.bold() : .title.bold()
        return HStack(alignment: .firstTextBaseline, spacing: 10) {
            // On the title's first line, however many it takes.
            Text(verbatim: " ").font(font).frame(width: iconSide)
                .overlay {
                    SportIcon(card.type, size: 24).accessibilityHidden(false).accessibilityLabel(Text(logbook.sport))
                }
            Text(logbook.title).font(font).accessibilityAddTraits(.isHeader).selectable()
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.frame(in: .global).maxY
        } action: {
            titlePlaced($0)
        }
    }
}

/// The author's picture and name over when it started and what recorded it, one button opening their profile, with the start's narrower
/// visibility and the activity's after the line.
private struct HeaderAuthorLine: View {
    let page: ActivityDetailPage
    let logbook: ActivityLogbook

    @Environment(\.clock) private var clock

    var body: some View {
        let name = AppStrings.string(logbook.author)
        let visibility = VisibilityTexts.shared
        Button {
            page.eventSink(ActivityDetailEvent.OpenAuthor.shared)
        } label: {
            HStack(spacing: 10) {
                Avatar(account: page.activity.author, name: name, size: 36)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: name).font(.subheadline.weight(.semibold)).lineLimit(1)
                    FlowRow(spacing: 8, lineSpacing: 4) {
                        if let line = logbook.line {
                            clock.text(line).font(.subheadline).foregroundStyle(.muted)
                        }
                        MarkBadge(mark: logbook.startMark)
                        MarkBadge(
                            text: visibility.badge(visibility: logbook.visibility),
                            description: visibility.badgeDescription(visibility: logbook.visibility))
                    }
                }
                .multilineTextAlignment(.leading)
            }
            .padding(.vertical, 6)
            .frame(minHeight: 48)
            .contentShape(Rectangle())
        }
        // Plain, so the line keeps the header's white rather than the accent.
        .buttonStyle(.plain)
    }
}

/// The club event the activity was linked to (clubs/club-events), the club and the event each opening its page, and the dive site,
/// opening its page when it has one.
private struct HeaderPlaceLines: View {
    let page: ActivityDetailPage

    var body: some View {
        let texts = ActivityPageTexts.shared
        let activity = page.activity
        if let linked = activity.clubEvent {
            HStack(spacing: 4) {
                Button {
                    send(ActivityDetailEvent.OpenClubOfEvent.shared)
                } label: {
                    Text(verbatim: linked.clubName)
                }
                Text(verbatim: "·").accessibilityHidden(true)
                Button {
                    send(ActivityDetailEvent.OpenClubEvent.shared)
                } label: {
                    Text(verbatim: linked.name)
                }
            }
            .buttonStyle(.borderless)
            .lineLimit(1)
            .font(.footnote.weight(.medium))
            .foregroundStyle(.muted)
        }
        if let site = texts.diveSite(activity: activity) {
            // The pin beside the name at the lines' own edge, where a label would keep an icon column's room.
            let label = HStack(spacing: 4) {
                Image(.place).imageScale(.small).accessibilityHidden(true)
                Text(site)
            }
            .font(.subheadline)
            if texts.opensDiveSite(activity: activity) {
                Button {
                    send(ActivityDetailEvent.OpenDiveSite.shared)
                } label: {
                    label
                }
                .buttonStyle(.borderless)
            } else {
                label.foregroundStyle(.muted)
            }
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}

/// The hero figures as Stat Blocks in even columns with no rules, as many as Kotlin's `FigureTexts.heroColumns` says (two at the
/// accessibility text sizes, so a label wraps rather than a value): three or fewer in one row, set larger while every value fits its
/// column on one line ("Little data"), always a step under the title. On a `wide` page four, seven or eight go four to a row when they fit.
private struct HeaderFigures: View {
    let figures: [Figure]
    let wide: Bool

    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var narrow = false

    var body: some View {
        let columns = Int(
            FigureTexts.shared.heroColumns(count: Int32(figures.count), narrow: narrow, accessible: typeSize.isAccessibilitySize))
        Group {
            if figures.count <= 3 && columns == figures.count {
                ViewThatFits(in: .horizontal) {
                    grid(columns: columns, font: .title2, unitFont: .headline, oneLine: true)
                    grid(columns: columns, font: .title3, unitFont: .footnote, oneLine: false)
                }
            } else if wide && !typeSize.isAccessibilitySize && [4, 7, 8].contains(figures.count) {
                ViewThatFits(in: .horizontal) {
                    grid(columns: 4, font: .title3, unitFont: .footnote, oneLine: true)
                    grid(columns: columns, font: .title3, unitFont: .footnote, oneLine: false)
                }
            } else {
                grid(columns: columns, font: .title3, unitFont: .footnote, oneLine: false)
            }
        }
        .onGeometryChange(for: Bool.self) {
            $0.size.width < CGFloat(FigureTexts.shared.HERO_THREE_COLUMNS_WIDTH)
        } action: {
            narrow = $0
        }
    }

    private func grid(columns: Int, font: Font, unitFont: Font, oneLine: Bool) -> some View {
        VStack(spacing: 14) {
            ForEach(Array(stride(from: 0, to: figures.count, by: columns)), id: \.self) { start in
                EqualColumns(columns: columns, spacing: 16) {
                    ForEach(start..<min(start + columns, figures.count), id: \.self) { index in
                        FigureBlock(figure: figures[index], font: font, unitFont: unitFont, oneLine: oneLine)
                    }
                }
            }
        }
    }
}

/// The story, in white: each item an icon and its text, a button scrolling to its section; only a top 3 place's medal is amber. A met
/// goal, with nowhere to scroll, is its flag and text alone; the venue, first, is its 16-point steel swatch and name alone (sites/venues),
/// since the Venue section opens it.
private struct HeaderStory: View {
    let story: [LogbookStory]
    let jump: (String) -> Void

    var body: some View {
        // Wrapping when they don't fit one line; each is a full touch target high, so the lines need no gap.
        FlowRow(spacing: 16, lineSpacing: 0) { items }
    }

    private var items: some View {
        ForEach(Array(story.enumerated()), id: \.offset) { _, item in
            if let target = item.jump {
                Button {
                    jump(target)
                } label: {
                    label(item)
                }
                .buttonStyle(.plain)
            } else {
                label(item)
            }
        }
    }

    private func label(_ item: LogbookStory) -> some View {
        HStack(spacing: 6) {
            if let glyph = item.venueGlyph {
                SignSwatch(glyph: glyph.drawable, style: .venue, size: 16)
            } else {
                icon(item.kind)
            }
            // A long segment name wraps; a button would centre its lines.
            Text(item.text).multilineTextAlignment(.leading)
        }
        .font(.footnote.weight(.medium))
        .padding(.vertical, 4)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
    }

    @ViewBuilder private func icon(_ kind: LogbookStoryKind) -> some View {
        switch kind {
        case .DistancePrs, .HardestSend, .Prs: Image(.trophy)
        case .FirstVisits: SummitIcon()
        case .Places: Image(.medal).foregroundStyle(Color(.like))
        case .Segments: Image(.segment)
        case .GoalMet: Image(.goalMet)
        default: Image(.people)
        }
    }
}
