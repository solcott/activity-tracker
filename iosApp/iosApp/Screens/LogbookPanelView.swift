import SwiftUI

/// The activity page's logbook panel (feed/activity-page-layout, DESIGN.md "Logbook panel"), drawing Kotlin's `ActivityLogbook` as the
/// shared `LogbookPanel` does, with the system's styles: an ink rule along the card's top, the kicker (sport and start in small caps, the
/// start's narrower visibility beside it and the activity's at the end), the title as the page's heading, the author (opening their
/// profile) and device, the club event, dive site and description, the hero figures in a ruled grid, and the story line under a dashed
/// rule, each item scrolling to its section through `jump`. It takes the page's own neutrals, never a place sign's colours. A list row:
/// the page places it as a section of its own. `titlePlaced` hears where the title ends on screen, so the bar can name the page once it
/// has scrolled away (`ListHeadline`).
struct LogbookPanelView: View {
    let page: ActivityDetailPage
    let card: ActivityCardContent
    let logbook: ActivityLogbook
    let jump: (String) -> Void
    var titlePlaced: ((CGFloat) -> Void)?

    /// The ink rule's height along the card's top.
    static let topRule: CGFloat = 5

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Rectangle().fill(Color(.label)).frame(height: Self.topRule).accessibilityHidden(true)
            head.padding(.horizontal, 16).padding(.vertical, 14)
            let figures = logbook.figures.elements(as: Figure.self)
            if !figures.isEmpty {
                Divider()
                LogbookFigures(figures: figures)
            }
            if logbook.hasStory {
                LogbookStoryLine(story: logbook.story.elements(as: LogbookStory.self), jump: jump)
            }
        }
    }

    private var head: some View {
        VStack(alignment: .leading, spacing: 6) {
            NoticeChips(notices: card.notices())
            LogbookKicker(logbook: logbook, type: card.type)
            title
            LogbookAuthorLine(page: page, logbook: logbook)
            LogbookPlaceLines(page: page).padding(.top, 2)
            if let about = card.descriptionText() {
                MentionedText(text: about, selectable: true) { page.eventSink(ActivityDetailEvent.OpenMention(target: $0)) }
                    .padding(.top, 2)
            }
        }
    }

    @ViewBuilder private var title: some View {
        let text = Text(logbook.title).font(.title.bold()).accessibilityAddTraits(.isHeader)
        if let titlePlaced {
            text.selectable().onGeometryChange(for: CGFloat.self) {
                $0.frame(in: .global).maxY
            } action: {
                titlePlaced($0)
            }
        } else {
            text.selectable()
        }
    }
}

/// "RIDE · YESTERDAY AT 7:12 AM" in small caps after the sport's icon, the start's narrower visibility beside it, the activity's at the
/// end; read as written, with both visibilities.
private struct LogbookKicker: View {
    let logbook: ActivityLogbook
    let type: KotlinActivityType

    @Environment(\.clock) private var clock

    var body: some View {
        let visibility = VisibilityTexts.shared
        let spoken = clock.string(LogbookTexts.shared.kickerSpoken(logbook: logbook))
        HStack(spacing: 8) {
            HStack(spacing: 6) {
                SportIcon(type, size: 16).foregroundStyle(.secondary)
                clock.text(logbook.kicker)
                    .textCase(.uppercase)
                    .font(.caption.weight(.semibold))
                    .tracking(0.8)
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
                MarkBadge(mark: logbook.startMark)
            }
            Spacer(minLength: 0)
            MarkBadge(text: visibility.badge(visibility: logbook.visibility))
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: spoken))
    }
}

/// The author's picture and name in ink, opening their profile, then the device muted.
private struct LogbookAuthorLine: View {
    let page: ActivityDetailPage
    let logbook: ActivityLogbook

    var body: some View {
        let name = AppStrings.string(logbook.author)
        HStack(spacing: 6) {
            Button {
                page.eventSink(ActivityDetailEvent.OpenAuthor.shared)
            } label: {
                HStack(spacing: 8) {
                    Avatar(account: page.activity.author, name: name, size: 22)
                    Text(verbatim: name).font(.subheadline.weight(.semibold)).lineLimit(1)
                }
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(.borderless)
            // In ink, not the accent: a borderless button's `.primary` would follow its tint.
            .tint(Color(.label))
            if let device = logbook.device {
                Text(device).font(.subheadline).foregroundStyle(.secondary).lineLimit(1)
            }
        }
    }
}

/// The club event the activity was linked to (clubs/club-events), the club and the event each opening its page, and the dive site,
/// opening its page when it has one.
private struct LogbookPlaceLines: View {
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
            .foregroundStyle(.secondary)
        }
        if let site = texts.diveSite(activity: activity) {
            let label = Label {
                Text(site)
            } icon: {
                Image(.location)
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
                label.foregroundStyle(.secondary)
            }
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}

/// The hero figures as Stat Blocks in a grid ruled by hairlines, as many columns as Kotlin's `FigureTexts.heroColumns` says (two at the
/// accessibility text sizes, so a label wraps rather than a value): three or fewer in one row, set larger while every value fits its
/// column on one line ("Little data").
private struct LogbookFigures: View {
    let figures: [Figure]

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

    /// Rows of `columns` equal columns, each row as tall as its tallest figure, a hairline between rows and between columns.
    private func grid(columns: Int, font: Font, unitFont: Font, oneLine: Bool) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(stride(from: 0, to: figures.count, by: columns)), id: \.self) { start in
                if start > 0 {
                    Divider()
                }
                EqualColumns(columns: columns, spacing: 0) {
                    ForEach(start..<min(start + columns, figures.count), id: \.self) { index in
                        FigureBlock(figure: figures[index], font: font, unitFont: unitFont, oneLine: oneLine)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .frame(maxHeight: .infinity, alignment: .topLeading)
                    }
                }
                .overlay { ColumnRules(columns: columns) }
            }
        }
    }
}

/// Hairlines between `columns` equal columns, drawn over a row without changing its size.
private struct ColumnRules: View {
    let columns: Int
    @Environment(\.displayScale) private var scale

    var body: some View {
        GeometryReader { proxy in
            Path { path in
                for column in 1..<max(columns, 1) {
                    let x = proxy.size.width * CGFloat(column) / CGFloat(columns)
                    path.move(to: CGPoint(x: x, y: 0))
                    path.addLine(to: CGPoint(x: x, y: proxy.size.height))
                }
            }
            .stroke(Color(.separator), lineWidth: 1 / scale)
        }
        .accessibilityHidden(true)
    }
}

/// The story under a dashed rule: each item an icon and its text, a button scrolling to its section, in ink; only a top 3 place's medal is
/// amber. A met goal, with nowhere to scroll, is its flag and text alone; the venue, first, is its 16-point steel swatch and name alone
/// (sites/venues), since the Venue card opens it.
private struct LogbookStoryLine: View {
    let story: [LogbookStory]
    let jump: (String) -> Void

    var body: some View {
        VStack(spacing: 0) {
            DashedRule().stroke(Color(.separator), style: StrokeStyle(lineWidth: 1, dash: [4, 3])).frame(height: 1)
                .accessibilityHidden(true)
            // Wrapping when they don't fit one line; each is a full touch target high, so the lines need no gap.
            FlowRow(spacing: 16, lineSpacing: 0) { items }
                .padding(.horizontal, 16)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var items: some View {
        ForEach(Array(story.enumerated()), id: \.offset) { _, item in
            if let target = item.jump {
                Button {
                    jump(target)
                } label: {
                    label(item)
                }
                .buttonStyle(.borderless)
                .tint(Color(.label))
            } else {
                label(item).foregroundStyle(Color(.label))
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

/// A horizontal line across its frame's top, for a dashed stroke.
nonisolated private struct DashedRule: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.minY + 0.5))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY + 0.5))
        }
    }
}
