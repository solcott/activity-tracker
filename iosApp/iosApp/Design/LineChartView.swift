import Charts
import SwiftUI
import UIKit

/// A line chart drawn with Swift Charts from Kotlin's `LineChart` (`:app-common-api`), the value the shared chart draws too: its points
/// over its x range, the line filled beneath, the y axis Kotlin chose with a labelled gridline at each step, Kotlin's labels along the
/// bottom, no line or fill across a gap, its average dashed where it has one, and the bands it is tinted by (an elevation profile's
/// grade, `GradeColors`); in steps when Kotlin says so (a threshold holds until it changes), with Kotlin's dots, filled or hollow, and
/// their labels over them; a backdrop (the elevation behind an effort line, which Kotlin scaled onto this chart's axis) faintly behind
/// everything, more lines on the same scale in their own colours (a pair's right leg, another tank, a dive's ceiling), marked moments
/// with their labels (a gas switch, or a warning in red along the bottom), and a fill above the line instead of below (a dive's depth,
/// filled up to the surface), and stretches marked along the bottom in their rating colours, a selected one shaded over the chart (a
/// trail's segments along its profile), and where the line breaks a faint hatched band with its label at the top ("Paused 4:12", "No
/// heart rate"), bands too close to label apart sharing one label centred over them (`LineChart.breakLabels`, the shared chart's rule).
/// Tapping or dragging sideways across it marks the nearest point and shows Kotlin's readout for it over the chart, staying where the
/// finger left it, or inside a band the band's own ("Paused 4:12 · 56:20–1:00:32"); a mostly vertical drag scrolls the page instead and
/// hides it (`ChartScrub`, through a UIKit pan that begins only sideways, since a
/// SwiftUI drag over a list row takes the list's scroll). VoiceOver reads it as one element, Kotlin's description, and its swipe up
/// and down steps along the line reading each point's readout.
///
/// Everything it shows is the value's; this only lays it out, so a page passes a chart and a height and nothing else.
struct LineChartView: View, Equatable {
    let chart: LineChart
    let height: CGFloat
    let interactive: Bool
    let inset: CGFloat
    let onScrub: ((Double?) -> Void)?

    @State private var selected: Int32?
    /// The x the finger is at while it's inside a break, and that break's index: the readout is the break's there.
    @State private var inBreak: BreakSelection?
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.onChartPanel) private var onChartPanel

    /// `selected` marks a point from the start, for a gallery or snapshot showing the readout. A chart that isn't `interactive` (a
    /// sparkline in a tile) shows no readout and leaves every touch to what holds it. `onScrub` hears the x of the point the readout
    /// marks as it moves, and nil when it goes (a trail's profile marking the map, segments/path-profile).
    /// `selectedBreak` shows the readout inside that break from the start, at its middle. `inset` is the room kept at each end, half a
    /// label's by default, as the shared chart keeps, so a label at either end isn't cut off; a chart with no labels may take none.
    init(
        chart: LineChart, height: CGFloat = 140, selected: Int32? = nil, interactive: Bool = true,
        selectedBreak: Int32? = nil, inset: CGFloat = 18, onScrub: ((Double?) -> Void)? = nil
    ) {
        self.chart = chart
        self.height = height
        self.interactive = interactive
        self.inset = inset
        self.onScrub = onScrub
        _selected = State(initialValue: selected)
        _inBreak = State(
            initialValue: selectedBreak.flatMap { index in
                guard index >= 0, index < chart.breakCount else { return nil }
                let mark = chart.breakAt(index: index)
                return BreakSelection(index: index, x: (mark.from + mark.to) / 2)
            })
    }

    /// The same chart object at the same size draws the same, so a page's update that hands it back again (a card's charts kept across
    /// states) skips laying out every mark again. A new `onScrub` is taken only with a new chart, so one should send to the same place.
    static func == (a: LineChartView, b: LineChartView) -> Bool {
        a.chart === b.chart && a.height == b.height && a.interactive == b.interactive && a.inset == b.inset
            && (a.onScrub == nil) == (b.onScrub == nil)
    }

    var body: some View {
        let points = chart.points.elements(as: LinePoint.self)
        let axis = chart.axis
        let labels = ChartLabels(chart: chart)
        // Each layer is its own typed builder: one builder holding them all took the type checker seconds, past CI's limit.
        Chart {
            backdropMarks()
            if interactive { breakMarks() }
            shadeMarks()
            lineMarks(points)
            otherLineMarks()
            momentMarks()
            guideMarks()
            dotMarks(points)
            spanMarks()
            selectionMarks(points)
        }
        .chartXScale(
            domain: chart.xMin...max(chart.xMax, chart.xMin + 1e-9),
            range: .plotDimension(startPadding: inset, endPadding: endInset(labels))
        )
        .chartYScale(domain: axis.min...axis.max)
        .chartYAxis {
            AxisMarks(position: .leading, values: labels.yValues) { value in
                AxisGridLine(stroke: StrokeStyle(lineWidth: 1)).foregroundStyle(Color(.label).opacity(0.05))
                AxisValueLabel { Text(verbatim: labels.y(value.as(Double.self))).font(.caption2).foregroundStyle(.chartMuted) }
            }
        }
        .chartXAxis {
            AxisMarks(values: labels.xValues) { value in
                AxisValueLabel(anchor: .top, collisionResolution: .disabled) {
                    Text(verbatim: labels.x(value.as(Double.self))).font(.caption2).foregroundStyle(.chartMuted)
                }
            }
        }
        .chartOverlay { proxy in
            GeometryReader { geometry in
                ChartMarkLabelsView(chart: chart, proxy: proxy, geometry: geometry)
            }
            .allowsHitTesting(false)
        }
        .chartOverlay { proxy in
            // A sparkline draws no bands, as the shared chart draws none on one.
            if interactive {
                GeometryReader { geometry in
                    ChartBreakLabelsView(chart: chart, proxy: proxy, geometry: geometry)
                }
                .allowsHitTesting(false)
            }
        }
        .chartOverlay { proxy in
            if interactive {
                GeometryReader { geometry in
                    Rectangle().fill(.clear).contentShape(Rectangle())
                        .onTapGesture(coordinateSpace: .local) { location in select(location, proxy: proxy, geometry: geometry) }
                        // A UIKit pan that begins only on a sideways drag, so a vertical one is the list's scroll.
                        .gesture(
                            ChartScrubGesture(
                                moved: { location in select(location, proxy: proxy, geometry: geometry) },
                                scrolled: {
                                    selected = nil
                                    inBreak = nil
                                }))
                }
            }
        }
        // Inside a break there's no point to follow, so a page following the scrub hears nil there.
        .onChange(of: inBreak == nil ? selected : nil) { _, index in
            onScrub?(index.flatMap { Int($0) < points.count ? points[Int($0)].x : nil })
        }
        .frame(height: height)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(chart.spoken))
        // VoiceOver's swipe up and down steps along the line, reading each point's readout, as a tap or drag shows it.
        .accessibilityValue(Text(verbatim: spokenReadout(points)))
        .accessibilityAdjustableAction { direction in
            guard interactive else { return }
            step(direction, count: points.count)
        }
    }

    /// The room at the line's end: more than `inset` on a panel when the last label is long ("Jan 31, 2027"), so it ends inside the panel.
    private func endInset(_ labels: ChartLabels) -> CGFloat {
        guard onChartPanel, let end = labels.xValues.last, end >= chart.xMax else { return inset }
        let font = UIFont.preferredFont(
            forTextStyle: .caption2,
            compatibleWith: UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(dynamicTypeSize)))
        return max(inset, ChartBreakLabelsView.width(labels.x(end), font) / 2 - ChartPanelStyle.padding + 4)
    }

    /// The marked point's readout, for VoiceOver to read after the description; empty until one is marked.
    private func spokenReadout(_ points: [LinePoint]) -> String {
        guard let selected, Int(selected) < points.count else { return "" }
        return AppStrings.string(chart.readouts.elements(as: (any AppText).self)[Int(selected)])
    }

    /// Moves the marked point a twentieth of the line along (at least one point), from its start or end when none is marked yet.
    private func step(_ direction: AccessibilityAdjustmentDirection, count: Int) {
        guard count > 0 else { return }
        let distance = max(1, count / ChartAccessibility.steps)
        let current = selected.map { Int($0) }
        let next: Int
        switch direction {
        case .increment: next = current.map { min(count - 1, $0 + distance) } ?? 0
        case .decrement: next = current.map { max(0, $0 - distance) } ?? count - 1
        @unknown default: return
        }
        inBreak = nil
        selected = Int32(next)
    }

    private enum ChartAccessibility {
        /// How many steps VoiceOver takes from one end of the line to the other.
        static let steps = 20
    }

    private var shape: InterpolationMethod { chart.steps ? .stepEnd : .linear }

    /// The backdrop, drawn first so everything else is drawn over it.
    @ChartContentBuilder
    private func backdropMarks() -> some ChartContent {
        let bottom = chart.axis.min
        let pieces: [[LinePoint]] = ChartPieces.of(chart.backdrop.elements(as: LinePoint.self))
        ForEach(Array(pieces.enumerated()), id: \.offset) { index, piece in
            let series = "backdrop \(index)"
            ForEach(Array(piece.enumerated()), id: \.offset) { _, point in
                AreaMark(x: .value("x", point.x), yStart: .value("y", bottom), yEnd: .value("y", point.y), series: .value("piece", series))
                    .foregroundStyle(Color(.label).opacity(0.12))
            }
        }
    }

    /// Each break as a faint band hatched at 45° over the chart's whole height, under the line, as the shared chart draws it.
    @ChartContentBuilder
    private func breakMarks() -> some ChartContent {
        let breaks: [ChartBreakMark] = (0..<chart.breakCount).map { chart.breakAt(index: $0) }
        let hatch = ChartHatch.paint(dark: colorScheme == .dark)
        ForEach(Array(breaks.enumerated()), id: \.offset) { _, mark in
            RectangleMark(
                xStart: .value("x", mark.from), xEnd: .value("x", mark.to),
                yStart: .value("y", chart.axis.min), yEnd: .value("y", chart.axis.max)
            )
            .foregroundStyle(hatch)
        }
    }

    /// The selected stretch shaded over the chart's whole height, under the line, as the shared chart shades it.
    @ChartContentBuilder
    private func shadeMarks() -> some ChartContent {
        if let span = chart.selectedSpan {
            RectangleMark(
                xStart: .value("x", span.from), xEnd: .value("x", span.to),
                yStart: .value("y", chart.axis.min), yEnd: .value("y", chart.axis.max)
            )
            .foregroundStyle(Color(.label).opacity(0.10))
        }
    }

    /// Each stretch marked along the bottom in its rating's colour on its casing (segments/path-profile), as the map draws its line.
    @ChartContentBuilder
    private func spanMarks() -> some ChartContent {
        let spans: [ChartSpan] = (0..<chart.spanCount).map { chart.spanAt(index: $0) }
        let bottom = chart.axis.min
        let height = (chart.axis.max - chart.axis.min) * 0.06
        // A casing under each bar, a little larger, so a white or black bar reads on either background.
        let inX = (chart.xMax - chart.xMin) * 0.002
        let inY = height * 0.18
        ForEach(Array(spans.enumerated()), id: \.offset) { _, span in
            RectangleMark(
                xStart: .value("x", span.from), xEnd: .value("x", span.to),
                yStart: .value("y", bottom), yEnd: .value("y", bottom + height)
            )
            .foregroundStyle(TrailRatingStyle.casing(span.rating))
            RectangleMark(
                xStart: .value("x", span.from + inX), xEnd: .value("x", max(span.from + inX, span.to - inX)),
                yStart: .value("y", bottom + inY), yEnd: .value("y", bottom + height - inY)
            )
            .foregroundStyle(TrailRatingStyle.line(span.rating))
        }
    }

    /// The chart's own line, filled below it (or above it, up to the top).
    @ChartContentBuilder
    private func lineMarks(_ points: [LinePoint]) -> some ChartContent {
        let pieces: [[LinePoint]] = ChartPieces.of(points)
        let style = ChartTint(chart: chart)
        let shape = self.shape
        let fillTo = chart.fillAbove ? chart.axis.max : chart.axis.min
        ForEach(Array(pieces.enumerated()), id: \.offset) { index, piece in
            let series = "line \(index)"
            ForEach(Array(piece.enumerated()), id: \.offset) { _, point in
                AreaMark(x: .value("x", point.x), yStart: .value("y", fillTo), yEnd: .value("y", point.y), series: .value("piece", series))
                    .foregroundStyle(style.area)
                    .interpolationMethod(shape)
                LineMark(x: .value("x", point.x), y: .value("y", point.y), series: .value("piece", series))
                    .interpolationMethod(shape)
                    .foregroundStyle(style.line)
                    .lineStyle(StrokeStyle(lineWidth: 1.5, lineCap: .round, lineJoin: .round))
            }
        }
    }

    /// The other lines on the same scale, each in its colour, or dashed in ink for a reference line (a goal's even pace).
    @ChartContentBuilder
    private func otherLineMarks() -> some ChartContent {
        let others: [ChartLine] = (0..<chart.otherCount).map { chart.otherAt(index: $0) }
        ForEach(Array(others.enumerated()), id: \.offset) { line, other in
            otherLineMarks(other, line: line)
        }
    }

    @ChartContentBuilder
    private func otherLineMarks(_ other: ChartLine, line: Int) -> some ChartContent {
        let color: Color = other.dashed ? Color(.secondaryLabel) : ChartOtherColors.color(Int(other.tone))
        let stroke =
            other.dashed
            ? StrokeStyle(lineWidth: 1, lineCap: .butt, dash: [4, 3])
            : StrokeStyle(lineWidth: 1.5, lineCap: .round, lineJoin: .round)
        let shape = other.dashed ? InterpolationMethod.linear : self.shape
        let pieces: [[LinePoint]] = ChartPieces.of(other.points.elements(as: LinePoint.self))
        ForEach(Array(pieces.enumerated()), id: \.offset) { index, piece in
            let series = "other \(line) \(index)"
            ForEach(Array(piece.enumerated()), id: \.offset) { _, point in
                LineMark(x: .value("x", point.x), y: .value("y", point.y), series: .value("piece", series))
                    .interpolationMethod(shape)
                    .foregroundStyle(color)
                    .lineStyle(stroke)
            }
        }
    }

    /// Each marked moment's line; `ChartMarkLabelsView` draws their labels over the plot, clear of every line.
    @ChartContentBuilder
    private func momentMarks() -> some ChartContent {
        let marks: [ChartMark] = (0..<chart.markCount).map { chart.markAt(index: $0) }
        ForEach(Array(marks.enumerated()), id: \.offset) { _, mark in
            RuleMark(x: .value("x", mark.x))
                .foregroundStyle(mark.lineColor)
                .lineStyle(StrokeStyle(lineWidth: 1))
        }
    }

    /// The average, dashed across the chart where the chart has one (an activity card's line), and the bottom axis's line, which the
    /// shared chart draws as its baseline.
    @ChartContentBuilder
    private func guideMarks() -> some ChartContent {
        if let average = chart.average {
            RuleMark(y: .value("y", average))
                .foregroundStyle(Color(.secondaryLabel))
                .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 3]))
        }
        RuleMark(y: .value("y", chart.axis.min)).foregroundStyle(Color(.separator)).lineStyle(StrokeStyle(lineWidth: 1))
    }

    /// Kotlin's dots, filled or hollow, with their labels over them.
    @ChartContentBuilder
    private func dotMarks(_ points: [LinePoint]) -> some ChartContent {
        let dots: [ChartDot] = chart.dots.elements(as: ChartDot.self)
        ForEach(dots, id: \.index) { dot in
            if Int(dot.index) < points.count {
                let point = points[Int(dot.index)]
                let labelStyle: AnyShapeStyle = dot.filled ? AnyShapeStyle(.primary) : AnyShapeStyle(.chartMuted)
                PointMark(x: .value("x", point.x), y: .value("y", point.y))
                    .symbol { ChartDotSymbol(filled: dot.filled) }
                    .annotation(position: .top, spacing: 4, overflowResolution: .init(x: .fit(to: .chart), y: .fit(to: .chart))) {
                        if let label = dot.label {
                            Text(label).font(.caption2.weight(.semibold)).foregroundStyle(labelStyle).fixedSize()
                        }
                    }
            }
        }
    }

    /// The marked point, with Kotlin's readout for it over the chart; inside a break, the guideline at the finger with the break's.
    @ChartContentBuilder
    private func selectionMarks(_ points: [LinePoint]) -> some ChartContent {
        if let inBreak {
            let readout: String = AppStrings.string(chart.breakAt(index: inBreak.index).readout)
            RuleMark(x: .value("x", inBreak.x)).foregroundStyle(Color(.secondaryLabel)).lineStyle(StrokeStyle(lineWidth: 1))
            PointMark(x: .value("x", inBreak.x), y: .value("y", (chart.axis.min + chart.axis.max) / 2))
                .symbolSize(0)
                .annotation(position: .top, spacing: 0, overflowResolution: .init(x: .fit(to: .chart), y: .fit(to: .chart))) {
                    ChartReadoutLabel(text: readout)
                }
        } else if let selected, Int(selected) < points.count {
            let point = points[Int(selected)]
            let readout: String = AppStrings.string(chart.readouts.elements(as: (any AppText).self)[Int(selected)])
            RuleMark(x: .value("x", point.x)).foregroundStyle(Color(.secondaryLabel)).lineStyle(StrokeStyle(lineWidth: 1))
            PointMark(x: .value("x", point.x), y: .value("y", point.y))
                .foregroundStyle(Color(.accent))
                .symbolSize(48)
                .annotation(position: .top, spacing: 6, overflowResolution: .init(x: .fit(to: .chart), y: .fit(to: .chart))) {
                    ChartReadoutLabel(text: readout)
                }
        }
    }

    /// Marks the point nearest the finger at `location`, or none.
    private func select(_ location: CGPoint?, proxy: ChartProxy, geometry: GeometryProxy) {
        guard let location, let plot = proxy.plotFrame else {
            selected = nil
            inBreak = nil
            return
        }
        let origin = geometry[plot].origin
        guard let x: Double = proxy.value(atX: location.x - origin.x) else { return }
        selected = chart.nearest(x: x)
        let index = chart.breakIndexAt(x: x)
        inBreak = index >= 0 ? BreakSelection(index: index, x: x) : nil
    }
}

/// Where the finger is inside a break: the break's index and the x it's at.
private struct BreakSelection: Equatable {
    let index: Int32
    let x: Double
}

/// The labels over a chart's breaks at the top of its plot, placed and grouped by Kotlin's rule (`LineChart.breakLabels`): each band's
/// own, or one centred over a cluster of bands too close to label apart ("3 pauses · 6:40").
private struct ChartBreakLabelsView: View {
    let chart: LineChart
    let proxy: ChartProxy
    let geometry: GeometryProxy
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        if chart.breakCount > 0, let plot = proxy.plotFrame {
            // Measured at the text size the labels draw at, which follows Dynamic Type.
            let font = UIFont.preferredFont(
                forTextStyle: .caption2,
                compatibleWith: UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(dynamicTypeSize)))
            let frame = geometry[plot]
            let marks: [ChartBreakMark] = (0..<chart.breakCount).map { chart.breakAt(index: $0) }
            let texts = marks.map { AppStrings.string($0.label) }
            let bands: [PixelSpan] = marks.map { mark in
                let a = (proxy.position(forX: mark.from) ?? 0) + frame.minX
                let b = (proxy.position(forX: mark.to) ?? 0) + frame.minX
                return PixelSpan(from: Float(min(a, b)), to: Float(max(a, b)))
            }
            // A cluster is spaced by the width of the label it draws ("3 pauses · 6:40"), as the shared chart measures it.
            let labels = chart.breakLabels(
                bandsPx: bands, labelWidths: texts.map { Float(Self.width($0, font)) }, gapPx: 8,
                clusterWidth: { first, last in
                    Float(Self.width(AppStrings.string(chart.breakCluster(first: first, last: last)), font))
                })
            ForEach(Array(labels.enumerated()), id: \.offset) { _, label in
                let text =
                    label.first == label.last
                    ? texts[Int(label.first)] : AppStrings.string(chart.breakCluster(first: label.first, last: label.last))
                let half = Self.width(text, font) / 2
                Text(verbatim: text)
                    .font(.caption2)
                    .foregroundStyle(.chartMuted)
                    .fixedSize()
                    .position(
                        x: min(max(CGFloat(label.centre), frame.minX + half), frame.maxX - half),
                        y: frame.minY + 2 + font.lineHeight / 2)
            }
        }
    }

    static func width(_ text: String, _ font: UIFont) -> CGFloat {
        ceil((text as NSString).size(withAttributes: [.font: font]).width)
    }
}

extension ChartMark {
    fileprivate var lineColor: Color { warning ? Color.error : rule ? Color(.secondaryLabel) : Color(.systemTeal) }
}

/// The labels beside a chart's marked moments, inside the plot: a switch at the top, a warning in red at the bottom, a rule (a goal's
/// Today) in ink at the top. Each is on the page's ground, and Kotlin places them clear of the other moments' lines and labels
/// (`LineChart.markLabels`), as the shared chart does.
private struct ChartMarkLabelsView: View {
    let chart: LineChart
    let proxy: ChartProxy
    let geometry: GeometryProxy
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private static var padding: CGFloat { 3 }

    var body: some View {
        if chart.markCount > 0, let plot = proxy.plotFrame {
            let sized = UIFont.preferredFont(
                forTextStyle: .caption2,
                compatibleWith: UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(dynamicTypeSize)))
            let font = UIFont.systemFont(ofSize: sized.pointSize, weight: .semibold)
            let frame = geometry[plot]
            let marks: [ChartMark] = (0..<chart.markCount).map { chart.markAt(index: $0) }
            let texts = marks.map { AppStrings.string($0.label) }
            let widths = texts.map { ChartBreakLabelsView.width($0, font) + Self.padding * 2 }
            let places = chart.markLabels(
                linesPx: marks.map { Float((proxy.position(forX: $0.x) ?? 0) + frame.minX) }, labelWidths: widths.map { Float($0) },
                from: Float(frame.minX), to: Float(frame.maxX), gapPx: 2)
            let height = ceil(font.lineHeight)
            ForEach(Array(marks.enumerated()), id: \.offset) { index, mark in
                let place = places[index]
                let inset = (CGFloat(place.row) + 0.5) * height
                Text(verbatim: texts[index])
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(mark.rule && !mark.warning ? AnyShapeStyle(.chartMuted) : AnyShapeStyle(mark.lineColor))
                    .fixedSize()
                    .frame(width: widths[index], height: height)
                    .background(Color(.systemBackground).opacity(0.85), in: RoundedRectangle(cornerRadius: 4))
                    .position(
                        x: CGFloat(place.left) + widths[index] / 2, y: mark.warning ? frame.maxY - inset : frame.minY + inset)
            }
        }
    }
}

/// The 45° hatch a break's band is filled with: faint lines in the separator's colour, as the shared chart's `outlineVariant`.
enum ChartHatch {
    private static let light = tile(dark: false)
    private static let dark = tile(dark: true)

    static func paint(dark isDark: Bool) -> ImagePaint { ImagePaint(image: Image(uiImage: isDark ? dark : light), scale: 1) }

    private static func tile(dark: Bool) -> UIImage {
        let size = CGSize(width: 6, height: 6)
        let color = UIColor.separator.resolvedColor(with: UITraitCollection(userInterfaceStyle: dark ? .dark : .light))
        return UIGraphicsImageRenderer(size: size).image { context in
            let path = UIBezierPath()
            // A line from the bottom left to the top right, and the corners' pieces, so the tiles join into unbroken diagonals.
            path.move(to: CGPoint(x: 0, y: size.height))
            path.addLine(to: CGPoint(x: size.width, y: 0))
            path.move(to: CGPoint(x: -1, y: 1))
            path.addLine(to: CGPoint(x: 1, y: -1))
            path.move(to: CGPoint(x: size.width - 1, y: size.height + 1))
            path.addLine(to: CGPoint(x: size.width + 1, y: size.height - 1))
            path.lineWidth = 1
            color.setStroke()
            path.stroke()
            _ = context
        }
    }
}

/// A dot on a chart's point: filled on the current value, hollow (the page's background inside the line's colour) on the others.
private struct ChartDotSymbol: View {
    let filled: Bool

    var body: some View {
        let size: CGFloat = filled ? 12 : 9
        Circle()
            .fill(filled ? AnyShapeStyle(Color(.accent)) : AnyShapeStyle(Color(.systemBackground)))
            .overlay(Circle().strokeBorder(Color(.accent), lineWidth: 2))
            .frame(width: size, height: size)
    }
}

/// The colours of a chart's other lines, in turn, in the shared chart's order: amber (the like colour, its tertiary), teal in place of
/// its secondary, then red. None is violet, so no other line reads as the main one in the accent colour.
enum ChartOtherColors {
    static let all: [Color] = [Color(.like), Color(.systemTeal), Color(.systemRed)]

    static func color(_ tone: Int) -> Color { all[((tone % all.count) + all.count) % all.count] }
}

/// The readout over a chart: Kotlin's text for the marked point, on the page's background with a hairline.
private struct ChartReadoutLabel: View {
    let text: String

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 6, style: .continuous)
        Text(verbatim: text)
            .font(.caption.weight(.medium))
            .foregroundStyle(Color(.label))
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(Color(.systemBackground), in: shape)
            .overlay(shape.strokeBorder(Color(.separator), lineWidth: 0.5))
            .fixedSize()
    }
}

/// A chart's points split where the samples have gaps, so each piece is a series of its own and nothing is drawn across a gap.
enum ChartPieces {
    static func of(_ points: [LinePoint]) -> [[LinePoint]] {
        var pieces: [[LinePoint]] = []
        for point in points {
            if point.gapBefore || pieces.isEmpty { pieces.append([]) }
            pieces[pieces.count - 1].append(point)
        }
        return pieces.filter { !$0.isEmpty }
    }
}

/// The y and x tick labels in the catalog's words, looked up by the value Swift Charts asks about.
private struct ChartLabels {
    let yValues: [Double]
    let xValues: [Double]
    private let yTexts: [String]
    private let xTexts: [String]

    init(chart: LineChart) {
        let y = chart.yTicks.elements(as: ChartTick.self)
        let x = chart.xTicks.elements(as: ChartTick.self)
        yValues = y.map(\.value)
        xValues = x.map(\.value)
        yTexts = y.map { AppStrings.string($0.label) }
        xTexts = x.map { AppStrings.string($0.label) }
    }

    func y(_ value: Double?) -> String { Self.text(value, values: yValues, texts: yTexts) }
    func x(_ value: Double?) -> String { Self.text(value, values: xValues, texts: xTexts) }

    private static func text(_ value: Double?, values: [Double], texts: [String]) -> String {
        guard let value, let index = values.firstIndex(where: { abs($0 - value) < 1e-6 }) else { return "" }
        return texts[index]
    }
}

/// How a chart's line and area are painted: the accent colour, or across the chart by its bands.
private struct ChartTint {
    let line: AnyShapeStyle
    let area: AnyShapeStyle

    init(chart: LineChart) {
        let stops = (0..<chart.bandCount).map { chart.bandAt(index: $0) }
        if stops.isEmpty {
            line = AnyShapeStyle(Color(.accent))
            area = AnyShapeStyle(Color(.accent).opacity(0.18))
        } else {
            let bands = stops.map { ChartBands.Stop(at: Double($0.at), band: Int($0.band)) }
            line = AnyShapeStyle(ChartBands.gradient(bands, colors: GradeColors.all))
            area = AnyShapeStyle(ChartBands.gradient(bands, colors: GradeColors.all.map { $0.opacity(0.45) }))
        }
    }
}

/// A horizontal gradient across a chart by its band stops: each band's colour held to the next stop and switching sharply there, as
/// the shared chart's brush paints it.
enum ChartBands {
    struct Stop: Equatable {
        let at: Double
        let band: Int
    }

    /// The gradient's stops: each change repeats its place, ending one colour and starting the next exactly there.
    static func stops(_ stops: [Stop], count: Int) -> [(location: Double, band: Int)] {
        guard let last = stops.last else { return [(0, 0), (1, 0)] }
        func band(_ value: Int) -> Int { min(max(value, 0), count - 1) }
        var result: [(location: Double, band: Int)] = []
        for (index, stop) in stops.enumerated() {
            if index > 0 { result.append((stop.at, band(stops[index - 1].band))) }
            result.append((stop.at, band(stop.band)))
        }
        result.append((1, band(last.band)))
        return result
    }

    static func gradient(_ bands: [Stop], colors: [Color]) -> LinearGradient {
        let stops = stops(bands, count: colors.count).map { Gradient.Stop(color: colors[$0.band], location: $0.location) }
        return LinearGradient(stops: stops, startPoint: .leading, endPoint: .trailing)
    }
}

/// Which drags across a chart scrub its readout: one that starts mostly sideways. One that starts mostly vertical is the page
/// scrolling, which hides the readout, as the shared chart's `ScrubGesture` decides.
enum ChartScrub {
    static func scrubs(velocity: CGPoint) -> Bool { abs(velocity.x) > abs(velocity.y) }
}

/// A pan over a chart that begins only when `ChartScrub` says the drag scrubs, reporting where the finger is (`moved`); any other drag
/// is left to the scroll view and reported as `scrolled`.
private struct ChartScrubGesture: UIGestureRecognizerRepresentable {
    let moved: (CGPoint) -> Void
    let scrolled: () -> Void

    func makeCoordinator(converter: CoordinateSpaceConverter) -> Coordinator { Coordinator(scrolled: scrolled) }

    func makeUIGestureRecognizer(context: Context) -> UIPanGestureRecognizer {
        let pan = UIPanGestureRecognizer()
        pan.delegate = context.coordinator
        return pan
    }

    func handleUIGestureRecognizerAction(_ recognizer: UIPanGestureRecognizer, context: Context) {
        if recognizer.state == .began || recognizer.state == .changed {
            moved(context.converter.localLocation)
        }
    }

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        let scrolled: () -> Void

        init(scrolled: @escaping () -> Void) {
            self.scrolled = scrolled
        }

        func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
            guard let pan = recognizer as? UIPanGestureRecognizer else { return true }
            let velocity = pan.velocity(in: pan.view)
            let scrubs = ChartScrub.scrubs(velocity: velocity)
            if !scrubs { scrolled() }
            return scrubs
        }

        /// A sideways drag that starts on the chart scrubs it rather than going back: iOS 26's back gesture, which begins on a drag
        /// to the right anywhere over the page, waits for this pan to fail. Scroll views' pans aren't held up, so a vertical drag still
        /// scrolls the list at once.
        func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool {
            other !== recognizer && other is UIPanGestureRecognizer && !(other.view is UIScrollView)
        }
    }
}

/// The five grade bands' colours, from flattest to steepest, as the shared chart's (`GradeBands`): darker on a light surface and
/// lighter on a dark one.
enum GradeColors {
    static let all: [Color] = [
        Color(.gradeBand0), Color(.gradeBand1), Color(.gradeBand2), Color(.gradeBand3), Color(.gradeBand4),
    ]
}

#if DEBUG
    #Preview("Line chart") {
        List { LineChartView(chart: Samples.profileChart) }
    }
#endif
