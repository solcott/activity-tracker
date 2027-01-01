import SwiftUI

/// The activity page's figures and cards (feed/activity-page-layout), drawn from what Kotlin chose: the hero, the training load, a card
/// per metric (its headline, its lines as native charts, its zones or Set thresholds, its other figures, the laps table), the avg/max
/// table and the stats list, those two in All data. Every word is Kotlin's (`FigureTexts`, `CardLines`, `ZoneRows`, `LapTableTexts`), as the shared page's are.

/// A figure's value in the viewer's units with its unit, as Kotlin words it, read on the page's clock.
enum FigureValueText {
    static func string(_ value: any FigureValue, units: UnitSystem, clock: ShownClock) -> String {
        clock.string(FigureTexts.shared.value(value: value, units: units, now: clock.now, zone: clock.kotlinZone))
    }
}

/// A value's numbers larger than its unit ("7.83" larger than "mi"), in the runs Kotlin splits it into (`FigureParts`), which also keep a
/// narrow column from wrapping inside the unit ("1:59" over "/100 yd"), as the shared figure does.
enum FigureRuns {
    /// `value` with its numbers in `font` and the rest in `unitFont`; all in `font` when it holds no number (a device's name).
    static func text(_ value: String, font: Font, unitFont: Font) -> Text {
        let parts = FigureParts.shared.of(value: value)
        guard parts.contains(where: \.isNumber) else { return Text(verbatim: parts.map(\.text).joined()).font(font) }
        return parts.reduce(Text(verbatim: "")) { text, part in
            text + Text(verbatim: part.text).font(part.isNumber ? font : unitFont)
        }
    }
}

/// A value over its label (DESIGN.md "Stat Block", as `StatBlock`), the value large with its unit smaller: the hero's and a card's
/// headline.
struct FigureBlock: View {
    let figure: Figure
    var font: Font = .title2
    var unitFont: Font = .subheadline
    /// Keeps the value on one line and lets only it count toward the block's ideal width, so a `ViewThatFits` can ask whether every
    /// value fits its column (`HeroFigures`).
    var oneLine = false

    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock

    var body: some View {
        let label = Text(FigureTexts.shared.label(figure: figure)).font(.caption).foregroundStyle(.muted)
        VStack(alignment: .leading, spacing: 2) {
            FigureRuns.text(
                FigureValueText.string(figure.value, units: stats.units, clock: clock), font: font.weight(.semibold), unitFont: unitFont
            )
            .monospacedDigit()
            .fixedSize(horizontal: oneLine, vertical: false)
            // The badge beside the label when both fit the column, else under it, so neither is cut.
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 6) {
                    label.fixedSize()
                    MarkBadge(mark: figure.mark).fixedSize()
                }
                VStack(alignment: .leading, spacing: 2) {
                    label.fixedSize(horizontal: false, vertical: true)
                    MarkBadge(mark: figure.mark).fixedSize()
                }
            }
            .frame(idealWidth: oneLine ? 0 : nil, alignment: .leading)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

/// A label and its value on one row: the label wraps, the value stays whole at the trailing edge. A gear item's opens its page.
struct FigureRowView: View {
    let figure: Figure
    var openGear: ((String) -> Void)?

    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock

    var body: some View {
        let value = FigureValueText.string(figure.value, units: stats.units, clock: clock)
        let row = StatTableRow(value: Text(verbatim: value)) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(FigureTexts.shared.label(figure: figure))
                    MarkBadge(mark: figure.mark)
                }
                if let meaning = FigureTexts.shared.meaning(figure: figure) {
                    Text(meaning).font(.footnote).foregroundStyle(.secondary)
                }
            }
        }
        if let uri = FigureTexts.shared.gearUri(figure: figure), let openGear {
            Button {
                openGear(uri)
            } label: {
                row.contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(.isButton)
        } else {
            row
        }
    }
}

extension MarkBadge {
    /// A narrower category's badge (Followers, Mutuals, Only me) on the owner's page; nothing for none.
    init(mark: String?) {
        self.init(
            text: ActivityPageTexts.shared.mark(mark: mark), description: ActivityPageTexts.shared.markDescription(mark: mark))
    }
}

/// The hero, as the shared `HeroRow` lays it out: three figures or fewer on one row, set larger while every value fits its column on one
/// line, else at the usual size, so a short page reads as a short post and a unit never wraps under a line sized for the larger figures;
/// four two by two, so none sits alone on a row; more three to a row, or two in a narrow column. Kotlin's `FigureTexts.heroColumns` says
/// how many columns, as it does for the shared hero. A label wraps rather than being cut.
struct HeroFigures: View {
    let figures: [Figure]

    /// Whether the hero is narrower than the width that fits three columns (`FigureTexts.HERO_THREE_COLUMNS_WIDTH`).
    @State private var narrow = false

    var body: some View {
        let columns = Int(FigureTexts.shared.heroColumns(count: Int32(figures.count), narrow: narrow, accessible: false))
        if figures.count <= 3 {
            ViewThatFits(in: .horizontal) {
                EqualColumns(spacing: 12) {
                    ForEach(figures.indices, id: \.self) { index in
                        FigureBlock(figure: figures[index], font: .title, unitFont: .headline, oneLine: true)
                    }
                }
                grid(columns: columns, font: .title3, unitFont: .footnote)
            }
        } else {
            grid(columns: columns, font: .title3, unitFont: .footnote)
                .onGeometryChange(for: Bool.self) {
                    $0.size.width < CGFloat(FigureTexts.shared.HERO_THREE_COLUMNS_WIDTH)
                } action: {
                    narrow = $0
                }
        }
    }

    private func grid(columns: Int, font: Font, unitFont: Font) -> some View {
        Grid(alignment: .topLeading, horizontalSpacing: 12, verticalSpacing: 12) {
            ForEach(Array(stride(from: 0, to: figures.count, by: columns)), id: \.self) { start in
                GridRow {
                    ForEach(start..<min(start + columns, figures.count), id: \.self) { index in
                        FigureBlock(figure: figures[index], font: font, unitFont: unitFont)
                    }
                    ForEach(0..<(columns - min(columns, figures.count - start)), id: \.self) { _ in Color.clear.frame(height: 1) }
                }
            }
        }
    }
}

/// One metric's card as a section with its title as the header, as an import's preview shows it, everything showing (`MetricCardRows`).
struct MetricCardSection: View {
    let card: MetricCard
    let charts: ActivityCharts
    let missingZones: Bool
    var caption: (any AppText)?
    let setThresholds: () -> Void

    var body: some View {
        PageGroup {
            MetricCardRows(card: card, charts: charts, missingZones: missingZones, caption: caption, setThresholds: setThresholds)
        } heading: {
            HStack(spacing: 8) {
                Text(FigureTexts.shared.cardTitle(card: card))
                MarkBadge(mark: card.mark)
            }
            .accessibilityAddTraits(.isHeader)
        }
    }
}

/// An open card's rows under its title: on a combined activity the devices its data came from, its headline, each of its charts as
/// Kotlin builds them (`CardLines`: the elevation behind an effort line, a pair's two legs, every tank, a dive's marks and ceiling, the
/// power curve, the gears), its zones (or Set thresholds for the owner who has none), its other figures as rows, and its laps, legs,
/// lengths or sets table: on the activity page its first `maxRows` rows, then Show all (`showAll`).
struct MetricCardRows: View {
    let card: MetricCard
    let charts: ActivityCharts
    let missingZones: Bool
    var caption: (any AppText)?
    /// How many of its headline figures to leave out: the activity page's header row (`CardHeaderRow`) shows the first two.
    var shownHeadline: Int = 0
    var maxRows: Int = .max
    var showAll: (any AppText)?
    var openAll: () -> Void = {}
    let setThresholds: () -> Void

    @Environment(\.stats) private var stats

    var body: some View {
        let headline = Array(card.headline.elements(as: Figure.self).dropFirst(shownHeadline))
        let lines = CardChartsCache.lines(card, charts, stats.units)
        let zones = ZoneTimeRows.shared.of(card: card)
        // On an open page only its figures' rows are split.
        if let caption {
            Text(caption).font(.footnote).foregroundStyle(.secondary).openQuiet()
        }
        if !headline.isEmpty {
            HStack(alignment: .top, spacing: 12) {
                ForEach(Array(headline.enumerated()), id: \.offset) { _, figure in
                    FigureBlock(figure: figure, font: .title3, unitFont: .footnote)
                }
            }
            .openQuiet()
        }
        ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
            VStack(alignment: .leading, spacing: 8) {
                if line.title != nil || line.detail != nil {
                    HStack(alignment: .firstTextBaseline) {
                        if let title = line.title { Text(title).font(.subheadline.weight(.semibold)) }
                        Spacer(minLength: 8)
                        if let detail = line.detail { Text(detail).font(.caption).foregroundStyle(.secondary) }
                    }
                }
                LineChartView(chart: line.chart).chartPanel()
            }
            .padding(.vertical, 4)
            .openQuiet()
        }
        if !zones.isEmpty {
            ZoneTimesView(heading: ZoneTimeRows.shared.heading(section: card.section), rows: zones).openQuiet()
        } else if card.asksThresholds(missingZones: missingZones) {
            HStack(spacing: 12) {
                Text(ZoneTimeRows.shared.missing).font(.footnote).foregroundStyle(.secondary).frame(
                    maxWidth: .infinity, alignment: .leading)
                AppTextButton(ZoneTimeRows.shared.setThresholds, action: setThresholds)
            }
            .openQuiet()
        }
        ForEach(Array(card.rows.elements(as: Figure.self).enumerated()), id: \.offset) { _, figure in FigureRowView(figure: figure) }
        if let table = StructureTableTexts.shared.of(section: card.section, charts: charts, units: stats.units) {
            LapTableView(table: table, maxRows: maxRows).openQuiet()
        }
        if let showAll {
            AppTextButton(showAll, action: openAll).openQuiet()
        }
    }
}

/// A card's first row on the activity page (feed/activity-page-layout), the same height open or closed so a list animating the change
/// never draws its two states out of line: its title, its first headline figure with the second muted under it, and a chevron that
/// turns; while it is closed (a strip, as the shared `MetricStrip` draws it) also its sparkline (`CardLines.spark`) and its zones as a
/// thin bar, which fade as it opens. A tap toggles it (`toggle`); a table, always open, has none.
struct CardHeaderRow: View {
    let card: MetricCard
    let charts: ActivityCharts
    let open: Bool
    let toggle: (() -> Void)?

    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let headline = card.headline.elements(as: Figure.self)
        let spark = CardChartsCache.spark(card, charts, stats.units)
        let zones = card.zones == nil ? [] : ZoneTimeRows.shared.of(card: card)
        FigureStripHeader(
            open: open, toggle: toggle, spoken: Text(verbatim: spoken), hint: Text(FigureTexts.shared.cardToggle(open: open)),
            showsGlance: spark != nil || !zones.isEmpty
        ) {
            StripPair {
                Text(FigureTexts.shared.cardTitle(card: card)).font(.headline)
            } second: {
                MarkBadge(mark: card.mark)
            }
        } figures: {
            figures(headline)
        } glance: {
            if let spark {
                LineChartView(chart: spark, height: 28, interactive: false)
            }
            if !zones.isEmpty {
                ZoneStripBar(rows: zones)
            }
        }
    }

    /// The first headline's value large with its label after it, then the second's label and value under them, muted.
    @ViewBuilder private func figures(_ headline: [Figure]) -> some View {
        if let first = headline.first {
            // The first two, as the strip shows them; an open card lists any more under this row (`MetricCardRows.shownHeadline`).
            VStack(alignment: .leading, spacing: 2) {
                StripPair(alignment: .firstTextBaseline, spacing: 6) {
                    FigureRuns.text(value(first), font: .title3.weight(.semibold), unitFont: .footnote)
                        .monospacedDigit()
                        .fixedSize()
                } second: {
                    Text(FigureTexts.shared.label(figure: first)).font(.caption).foregroundStyle(.secondary).lineLimit(labelLines)
                }
                if headline.count > 1 {
                    let second = headline[1]
                    (Text(FigureTexts.shared.label(figure: second)) + Text(verbatim: " ") + Text(verbatim: value(second)))
                        .font(.caption).foregroundStyle(.secondary).monospacedDigit().lineLimit(labelLines)
                }
            }
        }
    }

    /// A label is one line, but wraps rather than being cut at an accessibility text size.
    private var labelLines: Int? { typeSize.isAccessibilitySize ? nil : 1 }

    private func value(_ figure: Figure) -> String {
        FigureValueText.string(figure.value, units: stats.units, clock: clock)
    }

    /// The row read as one sentence: its title, then each headline figure's label and value (`FigureTexts.cardSpoken`).
    private var spoken: String {
        clock.string(FigureTexts.shared.cardSpoken(card: card, units: stats.units, now: clock.now, zone: clock.kotlinZone))
    }
}

/// A card's table (laps, legs, lengths or sets): a header row naming each column and its unit, then a row per lap, each read as one
/// sentence. Cells are bare numbers at one size, each column as wide as its widest cell. The table takes the first layout that fits the
/// row: wide gaps, then narrower ones, then each unit under its name (`DetailTable.stackedHeaders`), which fits a ride's seven columns on
/// a phone; when none fits, it scrolls sideways, fading at the edge it continues past, instead of shrinking or wrapping its numbers.
struct LapTableView: View {
    let table: DetailTable
    /// How many rows it shows: the activity page shows the first few (`TABLE_PREVIEW_ROWS`), All data all of them.
    var maxRows: Int = .max

    /// The narrowest a column is drawn while the table scrolls, and the width a name wraps at while it doesn't.
    static let minColumn: CGFloat = 64

    var body: some View {
        let headers = table.headers.elements(as: (any AppText).self)
        let stacked = table.stackedHeaders.elements(as: (any AppText).self)
        // Every cell is drawn at its own size, so what `ViewThatFits` measures is what it draws.
        ViewThatFits(in: .horizontal) {
            grid(headers, spacing: 48, scrolls: false)
            grid(headers, spacing: 32, scrolls: false)
            grid(headers, spacing: 24, scrolls: false)
            grid(headers, spacing: 16, scrolls: false)
            grid(stacked, spacing: 16, scrolls: false)
            grid(stacked, spacing: 8, scrolls: false)
            if table.wideColumn == 0 {
                // A wide name first (a ski day's lifts) would leave the rest no room, so the whole table scrolls.
                ScrollView(.horizontal, showsIndicators: false) {
                    grid(headers, spacing: 8, scrolls: true)
                }
                .sidewaysEdgeFades()
            } else {
                // The first column (lap, leg, length or set) stays while the rest scroll beside it (feed/activity-page-layout "A wide
                // table keeps its first column"). Every cell is one line, so the two grids' rows stay level.
                HStack(alignment: .top, spacing: 8) {
                    grid(headers, spacing: 8, scrolls: false, columns: .first)
                        .accessibilityHidden(true)
                    ScrollView(.horizontal, showsIndicators: false) {
                        grid(headers, spacing: 8, scrolls: true, columns: .rest)
                    }
                    .sidewaysEdgeFades()
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
    }

    /// Which of a table's columns a grid draws: all of them, only the first (kept in place), or the rest (scrolled beside it).
    private enum Columns { case all, first, rest }

    private func grid(_ headers: [any AppText], spacing: CGFloat, scrolls: Bool, columns: Columns = .all) -> some View {
        let rows = Array(table.rows.elements(as: TableRow.self).prefix(maxRows))
        let wide = Int(table.wideColumn)
        let oneLine = columns != .all
        func drawn(_ index: Int) -> Bool {
            switch columns {
            case .all: true
            case .first: index == 0
            case .rest: index > 0
            }
        }
        return Grid(alignment: .leadingFirstTextBaseline, horizontalSpacing: spacing, verticalSpacing: 6) {
            GridRow(alignment: .lastTextBaseline) {
                ForEach(Array(headers.enumerated()).filter { drawn($0.offset) }, id: \.offset) { _, header in
                    cell(Text(header).font(.caption2).foregroundStyle(.secondary), scrolls: scrolls, oneLine: oneLine)
                }
            }
            .accessibilityHidden(true)
            ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                GridRow {
                    ForEach(
                        Array(row.cells.elements(as: (any AppText).self).enumerated()).filter { drawn($0.offset) }, id: \.offset
                    ) { column, value in
                        let text = Text(value).font(.footnote).monospacedDigit()
                        if column == wide && oneLine {
                            text.lineLimit(1).fixedSize().frame(minWidth: Self.minColumn, alignment: .leading)
                        } else if column == wide {
                            // A name may wrap to a second line; a number stays whole on one.
                            text.lineLimit(2).fixedSize(horizontal: false, vertical: true)
                                .frame(
                                    minWidth: Self.minColumn, idealWidth: Self.minColumn,
                                    maxWidth: scrolls ? 140 : Self.minColumn, alignment: .leading)
                        } else {
                            cell(text, scrolls: scrolls, oneLine: oneLine)
                        }
                    }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(row.spoken))
            }
        }
    }

    /// A cell drawn whole at its own size, at least `minColumn` wide while the table scrolls, and on one line (`oneLine`) when its
    /// row is split between a kept and a scrolled grid, so the two stay level.
    private func cell(_ text: some View, scrolls: Bool, oneLine: Bool = false) -> some View {
        text.lineLimit(oneLine ? 1 : 2).fixedSize().frame(minWidth: scrolls ? Self.minColumn : nil, alignment: .leading)
    }
}

/// The avg/max table, in All data: a row per metric with its average and maximum, and a Min column when a row has a minimum.
struct AvgMaxSection: View {
    let rows: [AvgMaxRow]
    var anchor: PageAnchor?

    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock

    init(rows: [AvgMaxRow], anchor: PageAnchor? = nil) {
        self.rows = rows
        self.anchor = anchor
    }

    init(content: ActivityPageContent) {
        self.init(rows: content.avgMax.elements(as: AvgMaxRow.self))
    }

    var body: some View {
        if !rows.isEmpty {
            let texts = FigureTexts.shared
            let showsMin = texts.showsMin(rows: rows)
            PageGroup {
                Grid(alignment: .trailing, horizontalSpacing: 12, verticalSpacing: 8) {
                    GridRow {
                        Color.clear.frame(height: 1).gridCellUnsizedAxes(.vertical)
                        Text(texts.avgColumn)
                        if showsMin { Text(texts.minColumn) }
                        Text(texts.maxColumn)
                    }
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                        GridRow {
                            Text(texts.avgMax(metric: row.metric)).frame(maxWidth: .infinity, alignment: .leading)
                            Text(verbatim: text(row.avg))
                            if showsMin { Text(verbatim: row.min.map { text($0) } ?? "") }
                            Text(verbatim: text(row.max))
                        }
                        .font(.subheadline)
                        .monospacedDigit()
                    }
                }
                .anchored(anchor)
            } heading: {
                SectionHeader(Text(texts.avgMaxHeading))
            }
        }
    }

    private func text(_ value: (any FigureValue)?) -> String {
        guard let value else { return AppStrings.string(StatText.shared.missing) }
        return FigureValueText.string(value, units: stats.units, clock: clock)
    }
}

/// The training load card, for a viewer served it: its figures as rows.
struct TrainingLoadSection: View {
    let figures: [Figure]

    var body: some View {
        if !figures.isEmpty {
            PageGroup {
                ForEach(Array(figures.enumerated()), id: \.offset) { _, figure in FigureRowView(figure: figure) }
            } heading: {
                SectionHeader(Text(FigureTexts.shared.trainingLoad))
            }
        }
    }
}

/// Every figure, a group at a time under its name; a gear item's row opens its page. `titled` false leaves out the list's own heading,
/// for a page whose section bar already names it (All data).
struct StatsSections: View {
    let groups: [StatsGroup]
    /// All data's mark on its first row, for its section bar.
    var anchor: PageAnchor?
    var titled = true
    let openGear: (String) -> Void
    @Environment(\.openEdges) private var edges

    var body: some View {
        ForEach(Array(groups.enumerated()), id: \.offset) { index, group in
            PageGroup {
                ForEach(Array(group.rows.elements(as: Figure.self).enumerated()), id: \.offset) { row, figure in
                    FigureRowView(figure: figure, openGear: openGear).anchored(index == 0 && row == 0 ? anchor : nil)
                }
            } heading: {
                VStack(alignment: .leading, spacing: 4) {
                    // The list's heading goes over its first group.
                    if titled && index == 0 { SectionHeader(FigureTexts.shared.allStats) }
                    if edges != nil {
                        SectionHeader(FigureTexts.shared.group(kind: group.kind))
                    } else {
                        Text(FigureTexts.shared.group(kind: group.kind))
                    }
                }
            }
        }
    }
}

/// A card's charts as Kotlin makes them (`CardLines`), kept while its card and charts are the same objects: the presenter keeps both across
/// states (`rememberPage`), so a page's update, such as a card opening, reuses them rather than formatting every point's readout again,
/// and each `LineChartView` sees the same chart and isn't drawn again.
@MainActor
enum CardChartsCache {
    private struct Entry<Value> {
        let card: MetricCard
        let charts: ActivityCharts
        let units: String
        let value: Value
    }

    private static var lines: [ObjectIdentifier: Entry<[CardLine]>] = [:]
    private static var sparks: [ObjectIdentifier: Entry<LineChart?>] = [:]
    /// More than any page's cards, so a page keeps all of its own; past it the oldest page's are dropped with the rest.
    private static let limit = 64

    static func lines(_ card: MetricCard, _ charts: ActivityCharts, _ units: UnitSystem) -> [CardLine] {
        cached(&lines, card, charts, units) { CardLines.shared.of(card: card, charts: charts, units: units) }
    }

    static func spark(_ card: MetricCard, _ charts: ActivityCharts, _ units: UnitSystem) -> LineChart? {
        cached(&sparks, card, charts, units) { CardLines.shared.spark(card: card, charts: charts, units: units) }
    }

    private static func cached<Value>(
        _ store: inout [ObjectIdentifier: Entry<Value>], _ card: MetricCard, _ charts: ActivityCharts, _ units: UnitSystem,
        make: () -> Value
    ) -> Value {
        let unit = "\(units)"
        // The entry holds its card, so the identifier can't be reused by another while it is kept.
        if let entry = store[ObjectIdentifier(card)], entry.charts === charts, entry.units == unit { return entry.value }
        if store.count >= limit { store.removeAll() }
        let value = make()
        store[ObjectIdentifier(card)] = Entry(card: card, charts: charts, units: unit, value: value)
        return value
    }
}

/// A climb's Routes card (climbing/route-ticks), after its Crag card, as the shared `RoutesCard`: Routes, Hardest send and New as Stat
/// Blocks, the owner's Ticks mark when Ticks is narrower than the activity, then a row per tick, hardest first (`SitesReachedTexts.routes`):
/// the grade chip, the route, its felt grade and note, and its result chip trailing; a row opens its route. Nothing when the viewer is
/// served no ticks.
struct ActivityRoutesSection: View {
    let page: ActivityDetailPage
    /// Marks its first row, which a climb's effort picture scrolls to.
    var anchor: PageAnchor?

    var body: some View {
        let texts = SitesReachedTexts.shared
        let ticks = texts.routes(activity: page.activity)
        if !ticks.isEmpty {
            OpenGroup {
                VStack(alignment: .leading, spacing: 8) {
                    FigureRow(texts.routeFigures(activity: page.activity), spacing: 0, font: .headline).padding(.vertical, 4)
                    if let lock = ActivityPageTexts.shared.ticksLock(page: page) {
                        LockLabel(lock).font(.caption).foregroundStyle(.secondary)
                    }
                }
                .anchored(anchor)
                ForEach(Array(ticks.enumerated()), id: \.offset) { _, tick in
                    RouteRow(
                        route: tick.route, line: RouteTexts.shared.cardLine(tick: tick), badge: RouteTexts.shared.cardBadge(tick: tick),
                        opens: { page.eventSink(ActivityDetailEvent.OpenRoute(uri: tick.route.uri)) }
                    ) {
                        ResultChip(result: tick.tick.result, boulder: RouteTexts.shared.isBoulder(route: tick.route))
                    }
                    .disclosed()
                }
            } heading: {
                SectionHeader(Text(texts.routesTitle))
            }
        }
    }
}

/// The races the athlete's own activity finished (segments/race-boards, design 3B), as the shared `RaceCards`: under a "Race" heading, a
/// group per race, its first row naming the race and the time ("Finished in 1:58:30") and opening the race page, its second "Show me on
/// this race's results", the same choice as the race page's RSVP bar and the board's notice. While the session can't make the choice, the
/// sign-in-again note sits over the cards and the switches don't take a tap. Nothing on anyone else's activity (`shownRaces`).
struct ActivityRaceSections: View {
    let page: ActivityDetailPage

    var body: some View {
        let races = page.shownRaces.elements(as: ActivityRaceCard.self)
        if let first = races.first {
            if let notice = page.raceSignInNotice {
                OpenGroup(top: PageRhythm.groupGap) {
                    SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(ActivityDetailEvent.SignInAgain.shared) }
                } heading: {
                    SectionHeader(first.heading)
                }
            }
            ForEach(Array(races.enumerated()), id: \.element.event) { index, race in
                let titled = index == 0 && page.raceSignInNotice == nil
                OpenGroup(top: PageRhythm.groupGap, titled: titled) {
                    AppItemRow(
                        Text(verbatim: race.name), lines: [Text(race.finished)],
                        opens: { send(ActivityDetailEvent.OpenRace(event: race.event)) })
                    SettingSwitchRow(title: Text(race.showMe), isOn: race.shown, enabled: page.canSwitch(race: race), note: nil) {
                        send(ActivityDetailEvent.ShowOnResults(event: race.event, shown: $0))
                    }
                    if index == races.count - 1, let error = page.raceError { ErrorMessage(error, layout: .row).openQuiet() }
                } heading: {
                    SectionHeader(race.heading)
                }
            }
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}
