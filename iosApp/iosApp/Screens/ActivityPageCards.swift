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

/// A label over its value, the value large with its unit smaller: the hero's and a card's headline.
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
        let label = Text(FigureTexts.shared.label(figure: figure)).font(.caption).foregroundStyle(.secondary)
        VStack(alignment: .leading, spacing: 2) {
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
            FigureRuns.text(
                FigureValueText.string(figure.value, units: stats.units, clock: clock), font: font.weight(.semibold), unitFont: unitFont
            )
            .monospacedDigit()
            .fixedSize(horizontal: oneLine, vertical: false)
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
        let row = HStack(alignment: .firstTextBaseline, spacing: 12) {
            HStack(spacing: 6) {
                Text(FigureTexts.shared.label(figure: figure))
                MarkBadge(mark: figure.mark)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Text(verbatim: value).fontWeight(.medium).multilineTextAlignment(.trailing).monospacedDigit()
        }
        .accessibilityElement(children: .combine)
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

/// A narrower category's badge (Followers, Mutuals, Only me) on the owner's page; nothing for none.
struct MarkBadge: View {
    let mark: String?

    var body: some View {
        if let badge = ActivityPageTexts.shared.mark(mark: mark) {
            Text(badge)
                .font(.caption2)
                .padding(.horizontal, 6)
                .padding(.vertical, 2)
                .background(Color(.secondarySystemFill), in: RoundedRectangle(cornerRadius: 4, style: .continuous))
                .accessibilityLabel(ActivityPageTexts.shared.markDescription(mark: mark).map { Text($0) } ?? Text(badge))
        }
    }
}

/// The hero, as the shared `HeroRow` lays it out: three figures or fewer on one row, set larger while every value fits its column on one
/// line, else at the usual size, so a short page reads as a short post and a unit never wraps under a line sized for the larger figures;
/// four two by two, so none sits alone on a row; more three to a row. A label wraps rather than being cut.
struct HeroFigures: View {
    let figures: [Figure]

    var body: some View {
        if figures.count <= 3 {
            ViewThatFits(in: .horizontal) {
                EqualColumns(spacing: 12) {
                    ForEach(figures.indices, id: \.self) { index in
                        FigureBlock(figure: figures[index], font: .title, unitFont: .headline, oneLine: true)
                    }
                }
                grid(columns: max(figures.count, 1), font: .title3, unitFont: .footnote)
            }
        } else {
            grid(columns: figures.count == 4 ? 2 : 3, font: .title3, unitFont: .footnote)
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

/// Cells side by side in equal columns, as the shared hero's weighted row lays them out. Its ideal width is the widest cell's times the
/// number of columns, so a `ViewThatFits` takes it only when every cell fits its equal share.
private struct EqualColumns: Layout {
    var spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard !subviews.isEmpty else { return .zero }
        let count = CGFloat(subviews.count)
        let gaps = spacing * (count - 1)
        let widest = subviews.map { $0.sizeThatFits(.unspecified).width }.max() ?? 0
        let width = proposal.width ?? widest * count + gaps
        let column = (width - gaps) / count
        let height = subviews.map { $0.sizeThatFits(ProposedViewSize(width: column, height: nil)).height }.max() ?? 0
        return CGSize(width: width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let count = CGFloat(subviews.count)
        let column = (bounds.width - spacing * (count - 1)) / count
        for (index, subview) in subviews.enumerated() {
            subview.place(
                at: CGPoint(x: bounds.minX + CGFloat(index) * (column + spacing), y: bounds.minY), anchor: .topLeading,
                proposal: ProposedViewSize(width: column, height: nil))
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
        Section {
            MetricCardRows(card: card, charts: charts, missingZones: missingZones, caption: caption, setThresholds: setThresholds)
        } header: {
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
        if let caption {
            Text(caption).font(.footnote).foregroundStyle(.secondary)
        }
        if !headline.isEmpty {
            HStack(alignment: .top, spacing: 12) {
                ForEach(Array(headline.enumerated()), id: \.offset) { _, figure in
                    FigureBlock(figure: figure, font: .title3, unitFont: .footnote)
                }
            }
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
                LineChartView(chart: line.chart)
            }
            .padding(.vertical, 4)
        }
        if !zones.isEmpty {
            ZoneTimesView(heading: ZoneTimeRows.shared.heading(section: card.section), rows: zones)
        } else if missingZones, card.section == .HeartRate || card.section == .Power {
            HStack(spacing: 12) {
                Text(ZoneTimeRows.shared.missing).font(.footnote).foregroundStyle(.secondary).frame(
                    maxWidth: .infinity, alignment: .leading)
                AppTextButton(ZoneTimeRows.shared.setThresholds, action: setThresholds)
            }
        }
        ForEach(Array(card.rows.elements(as: Figure.self).enumerated()), id: \.offset) { _, figure in FigureRowView(figure: figure) }
        if let table = StructureTableTexts.shared.of(section: card.section, charts: charts, units: stats.units) {
            LapTableView(table: table, maxRows: maxRows)
        }
        if let showAll {
            Button(action: openAll) { Text(showAll) }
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

    var body: some View {
        if let toggle {
            Button(action: toggle) { row.contentShape(Rectangle()) }
                .buttonStyle(.plain)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(verbatim: spoken))
                .accessibilityHint(Text(FigureTexts.shared.cardToggle(open: open)))
                .accessibilityAddTraits(open ? [.isButton, .isHeader] : .isButton)
        } else {
            row.accessibilityElement(children: .combine).accessibilityAddTraits(.isHeader)
        }
    }

    private var row: some View {
        let headline = card.headline.elements(as: Figure.self)
        let spark = CardChartsCache.spark(card, charts, stats.units)
        let zones = card.zones == nil ? [] : ZoneTimeRows.shared.of(card: card)
        return HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 8) {
                    Text(FigureTexts.shared.cardTitle(card: card)).font(.headline)
                    MarkBadge(mark: card.mark)
                }
                figures(headline)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if spark != nil || !zones.isEmpty {
                VStack(spacing: 4) {
                    if let spark {
                        LineChartView(chart: spark, height: 28, interactive: false)
                    }
                    if !zones.isEmpty {
                        ZoneStripBar(rows: zones)
                    }
                }
                .frame(width: 104)
                // Kept in the layout, so the title and figures don't move as it fades.
                .opacity(open ? 0 : 1)
                .accessibilityHidden(open)
            }
            if toggle != nil {
                Image(.chevronDown)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .rotationEffect(.degrees(open ? 180 : 0))
            }
        }
    }

    /// The first headline's value large with its label after it, then the second's label and value under them, muted.
    @ViewBuilder private func figures(_ headline: [Figure]) -> some View {
        if let first = headline.first {
            // The first two, as the strip shows them; an open card lists any more under this row (`MetricCardRows.shownHeadline`).
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    FigureRuns.text(value(first), font: .title3.weight(.semibold), unitFont: .footnote)
                        .monospacedDigit()
                        .fixedSize()
                    Text(FigureTexts.shared.label(figure: first)).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                }
                if headline.count > 1 {
                    let second = headline[1]
                    (Text(FigureTexts.shared.label(figure: second)) + Text(verbatim: " ") + Text(verbatim: value(second)))
                        .font(.caption).foregroundStyle(.secondary).monospacedDigit().lineLimit(1)
                }
            }
        }
    }

    private func value(_ figure: Figure) -> String {
        FigureValueText.string(figure.value, units: stats.units, clock: clock)
    }

    /// The row read as one sentence: its title, then each headline figure's label and value.
    private var spoken: String {
        let title = AppStrings.string(FigureTexts.shared.cardTitle(card: card))
        let figures = card.headline.elements(as: Figure.self).prefix(2).map {
            "\(AppStrings.string(FigureTexts.shared.label(figure: $0))) \(value($0))"
        }
        return ([title] + figures).joined(separator: ", ")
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
            ScrollView(.horizontal, showsIndicators: false) {
                grid(headers, spacing: 8, scrolls: true)
            }
            .sidewaysEdgeFades()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
    }

    private func grid(_ headers: [any AppText], spacing: CGFloat, scrolls: Bool) -> some View {
        let rows = Array(table.rows.elements(as: TableRow.self).prefix(maxRows))
        let wide = Int(table.wideColumn)
        return Grid(alignment: .leadingFirstTextBaseline, horizontalSpacing: spacing, verticalSpacing: 6) {
            GridRow(alignment: .lastTextBaseline) {
                ForEach(Array(headers.enumerated()), id: \.offset) { _, header in
                    cell(Text(header).font(.caption2).foregroundStyle(.secondary), scrolls: scrolls)
                }
            }
            .accessibilityHidden(true)
            ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                GridRow {
                    ForEach(Array(row.cells.elements(as: (any AppText).self).enumerated()), id: \.offset) { column, value in
                        let text = Text(value).font(.footnote).monospacedDigit()
                        if column == wide {
                            // A name may wrap to a second line; a number stays whole on one.
                            text.lineLimit(2).fixedSize(horizontal: false, vertical: true)
                                .frame(
                                    minWidth: Self.minColumn, idealWidth: Self.minColumn,
                                    maxWidth: scrolls ? 140 : Self.minColumn, alignment: .leading)
                        } else {
                            cell(text, scrolls: scrolls)
                        }
                    }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(row.spoken))
            }
        }
    }

    /// A cell drawn whole at its own size, at least `minColumn` wide while the table scrolls.
    private func cell(_ text: some View, scrolls: Bool) -> some View {
        text.lineLimit(2).fixedSize().frame(minWidth: scrolls ? Self.minColumn : nil, alignment: .leading)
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
            Section {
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
            } header: {
                Text(texts.avgMaxHeading)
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
            Section {
                ForEach(Array(figures.enumerated()), id: \.offset) { _, figure in FigureRowView(figure: figure) }
            } header: {
                Text(FigureTexts.shared.trainingLoad)
            }
        }
    }
}

/// Every figure, a group at a time under its name; a gear item's row opens its page.
struct StatsSections: View {
    let groups: [StatsGroup]
    /// All data's mark on its first row, for its chips.
    var anchor: PageAnchor?
    let openGear: (String) -> Void

    var body: some View {
        ForEach(Array(groups.enumerated()), id: \.offset) { index, group in
            Section {
                ForEach(Array(group.rows.elements(as: Figure.self).enumerated()), id: \.offset) { row, figure in
                    FigureRowView(figure: figure, openGear: openGear).anchored(index == 0 && row == 0 ? anchor : nil)
                }
            } header: {
                VStack(alignment: .leading, spacing: 4) {
                    // The list's heading goes over its first group.
                    if index == 0 { Text(FigureTexts.shared.allStats).font(.headline).foregroundStyle(.primary).textCase(nil) }
                    Text(FigureTexts.shared.group(kind: group.kind))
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
