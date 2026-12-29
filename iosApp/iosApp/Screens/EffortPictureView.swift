import SwiftUI

/// The picture drawn from an activity's own data (feed/effort-pictures), as the shared `EffortPictureUi` draws it, from Kotlin's
/// `EffortPicture`, which chooses and measures it: its title with its caption beside it, then a workout's exercises as rows of blocks, a
/// swim's lengths or a day's runs as tinted bars, a climb's routes as lines up to their grades, or a chart. VoiceOver reads it as one
/// image, its kind and caption. A drawing sits on a chart's panel (`chartPanel`), under its title; a workout's rows on the page.
struct EffortPictureView: View {
    let picture: EffortPicture
    /// The drawing's height under its title; a workout's rows take what they need instead.
    let height: CGFloat

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(picture.title).font(.subheadline.weight(.semibold))
                if let caption = picture.caption {
                    Text(caption).font(.footnote).foregroundStyle(.muted)
                        .multilineTextAlignment(.trailing)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                }
            }
            if let sets = picture.sets { ExerciseRows(sets: sets) }
            if let bars = picture.bars { EffortBars(picture: bars, solid: false).frame(height: height).chartPanel() }
            if let routes = picture.routes { EffortRoutes(picture: routes, labelled: true).frame(height: height).chartPanel() }
            if let chart = picture.chart {
                LineChartView(chart: chart, height: height, interactive: false, inset: 0).chartPanel()
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .readAsImage(picture)
    }
}

/// `picture` as a mosaic's small tile beside photos: its title and the drawing alone, a workout's sets as bars since names don't fit.
struct EffortPictureTile: View {
    let picture: EffortPicture

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(picture.title).font(.subheadline.weight(.semibold))
            if let bars = picture.tileBars { EffortBars(picture: bars, solid: picture.sets != nil) }
            if let routes = picture.routes { EffortRoutes(picture: routes, labelled: false) }
            if let chart = picture.chart {
                GeometryReader { LineChartView(chart: chart, height: $0.size.height, interactive: false, inset: 0) }
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Color(.tertiarySystemFill))
        .readAsImage(picture)
    }
}

extension View {
    /// One image to VoiceOver, its label the picture's kind and caption, in place of its texts and drawings.
    fileprivate func readAsImage(_ picture: EffortPicture) -> some View {
        accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(picture.spoken))
            .accessibilityAddTraits(.isImage)
    }

    /// Opens the section a picture is drawn from when tapped, once the page has one.
    @ViewBuilder func opensPicture(_ open: (() -> Void)?) -> some View {
        if let open {
            contentShape(Rectangle())
                .onTapGesture(perform: open)
                .accessibilityAddTraits(.isButton)
                .accessibilityAction(.default, open)
        } else {
            self
        }
    }
}

/// A row per exercise: its name, wrapping when long, its blocks starting at the same place in every row, and what its sets came to. At
/// the largest text sizes the blocks go under the name, since the three don't fit side by side.
private struct ExerciseRows: View {
    let sets: SetsPicture
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var width: CGFloat = 0

    private var stacked: Bool { typeSize >= .xxxLarge }

    /// The blocks' column on a phone's card, and once the rows are as wide as a tablet's.
    private var blocks: CGFloat { sets.blocksWidth(width: width) }

    var body: some View {
        let rows = Array(sets.rows.elements(as: ExerciseRow.self).enumerated())
        VStack(alignment: .leading, spacing: stacked ? 12 : 8) {
            if stacked {
                ForEach(rows, id: \.offset) { _, row in
                    VStack(alignment: .leading, spacing: 4) {
                        name(row)
                        SetBlocks(row: row, sets: sets, width: max(width, 1))
                        summary(row)
                    }
                }
            } else {
                ExerciseColumns(sets: sets, blocks: blocks) {
                    ForEach(rows, id: \.offset) { _, row in
                        name(row)
                        SetBlocks(row: row, sets: sets, width: blocks)
                        summary(row).multilineTextAlignment(.trailing)
                    }
                    ForEach(rows.dropLast(), id: \.offset) { _ in Divider() }
                }
            }
            if let more = sets.more {
                Text(more).font(.footnote).foregroundStyle(.muted)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
    }

    private func name(_ row: ExerciseRow) -> some View {
        Text(row.name).font(.subheadline).fixedSize(horizontal: false, vertical: true)
    }

    private func summary(_ row: ExerciseRow) -> some View {
        Text(row.summary).font(.footnote).foregroundStyle(.muted).fixedSize(horizontal: false, vertical: true)
    }
}

/// The rows in three columns, a line between two rows, as the shared card lays them out: the names as wide as the widest, the blocks right
/// after them, and the summaries at the end, names and summaries wrapping as Kotlin's `SetsPicture.columns` has them. Its views are each
/// row's three, then the lines. A `Grid` shares spare width between the names and the blocks instead, so a name wraps beside empty space.
private struct ExerciseColumns: Layout {
    let sets: SetsPicture
    let blocks: CGFloat
    private var gap: CGFloat { sets.columnGap }
    private let space: CGFloat = 6
    private let line: CGFloat = 1

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.replacingUnspecifiedDimensions(by: CGSize(width: 320, height: 0)).width
        let heights = measured(width, subviews).heights
        return CGSize(width: width, height: heights.reduce(0, +) + CGFloat(max(heights.count - 1, 0)) * (space * 2 + line))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let (names, summaries, heights) = measured(bounds.width, subviews)
        var y = bounds.minY
        for (row, height) in heights.enumerated() {
            let middle = y + height / 2
            let name = ProposedViewSize(width: names, height: nil)
            let summary = ProposedViewSize(width: summaries, height: nil)
            subviews[row * 3].place(at: CGPoint(x: bounds.minX, y: middle), anchor: .leading, proposal: name)
            subviews[row * 3 + 1].place(at: CGPoint(x: bounds.minX + names + gap, y: middle), anchor: .leading, proposal: .unspecified)
            subviews[row * 3 + 2].place(at: CGPoint(x: bounds.maxX, y: middle), anchor: .trailing, proposal: summary)
            y += height + space
            if row < heights.count - 1 {
                let rule = ProposedViewSize(width: bounds.width, height: line)
                subviews[heights.count * 3 + row].place(at: CGPoint(x: bounds.minX, y: y), anchor: .topLeading, proposal: rule)
            }
            y += line + space
        }
    }

    /// The names' and the summaries' columns and each row's height, where the rows have `width`.
    private func measured(_ width: CGFloat, _ subviews: Subviews) -> (names: CGFloat, summaries: CGFloat, heights: [CGFloat]) {
        let rows = (subviews.count + 1) / 4
        let widest = { (part: Int) in (0..<rows).map { subviews[$0 * 3 + part].sizeThatFits(.unspecified).width.rounded(.up) }.max() ?? 0 }
        let columns = sets.columns(width: width, blocks: blocks, gap: gap, names: widest(0), summaries: widest(2))
        let heights = (0..<rows).map { row in
            max(
                subviews[row * 3].sizeThatFits(ProposedViewSize(width: columns.names, height: nil)).height,
                subviews[row * 3 + 1].sizeThatFits(.unspecified).height,
                subviews[row * 3 + 2].sizeThatFits(ProposedViewSize(width: columns.summaries, height: nil)).height)
        }
        return (columns.names, columns.summaries, heights)
    }
}

/// An exercise's sets as blocks, each as long as its weight or reps on the scale every row shares.
private struct SetBlocks: View {
    let row: ExerciseRow
    let sets: SetsPicture
    let width: CGFloat

    var body: some View {
        let unit = sets.blockUnit(width: width)
        let gap = sets.blockGap(width: width)
        Canvas { context, size in
            var x = 0.0
            for block in row.blocks.elements(as: SetBlock.self) {
                let length = max(block.length * unit, 1)
                context.block(CGRect(x: x, y: 0, width: length, height: size.height), outlined: block.outlined)
                x += length + gap
            }
        }
        .frame(width: width, height: 12)
    }
}

/// Bars standing on a line: tinted under a solid edge, or `solid`, as a workout's blocks are.
private struct EffortBars: View {
    let picture: BarsPicture
    let solid: Bool

    var body: some View {
        Canvas { context, size in
            let spans = picture.place(width: size.width, gap: 8)
            for (bar, span) in zip(picture.bars.elements(as: PictureBar.self), spans) {
                let height = max(size.height * bar.height, 2)
                let rect = CGRect(x: span.x, y: size.height - height, width: span.width, height: height)
                if solid || bar.outlined {
                    context.block(rect, outlined: bar.outlined)
                } else {
                    context.fill(Path(rect), with: .color(Color(.accent).opacity(0.18)))
                    context.fill(Path(CGRect(x: rect.minX, y: rect.minY, width: rect.width, height: 2)), with: .color(Color(.accent)))
                }
            }
            context.ground(size, width: 1)
        }
    }
}

/// Routes from the ground up to a mark at their grade: a send's line solid and its mark filled, an attempt's dashed and hollow, so neither
/// depends on colour. Grades stand over their marks while each has room for its own, else over the hardest alone.
private struct EffortRoutes: View {
    let picture: RoutesPicture
    let labelled: Bool
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let lines = picture.lines.elements(as: EffortRouteLine.self)
        Canvas { context, size in
            let labels = lines.map { line in
                labelled ? line.label.map { context.resolve(Text($0).font(.caption.weight(.medium)).foregroundStyle(.primary)) } : nil
            }
            let sizes = labels.map { $0?.measure(in: size) ?? .zero }
            let slot = size.width / CGFloat(max(lines.count, 1))
            let fits = sizes.allSatisfy { $0.width <= slot }
            let hardest = lines.indices.max { lines[$0].height < lines[$1].height }
            let radius: CGFloat = labelled && lines.count <= 9 ? 7 : 5
            let tallest = sizes.map(\.height).max() ?? 0
            let head = radius + 2 + (tallest > 0 ? tallest + 4 : 0)
            for (index, line) in lines.enumerated() {
                let x = slot * (CGFloat(index) + 0.5)
                let y = size.height - (size.height - head) * line.height
                var stem = Path()
                stem.move(to: CGPoint(x: x, y: size.height))
                stem.addLine(to: CGPoint(x: x, y: y + radius))
                context.stroke(stem, with: .color(Color(.accent)), style: StrokeStyle(lineWidth: 3, dash: line.sent ? [] : [4, 4]))
                let mark = Path(ellipseIn: CGRect(x: x - radius, y: y - radius, width: radius * 2, height: radius * 2))
                if line.sent { context.fill(mark, with: .color(Color(.accent))) }
                context.stroke(mark, with: .color(Color(.accent)), lineWidth: 2)
                if let label = labels[index], fits || index == hardest {
                    let half = sizes[index].width / 2
                    let center = min(max(x, half), max(size.width - half, half))
                    context.draw(label, at: CGPoint(x: center, y: y - radius - 4), anchor: .bottom)
                }
            }
            context.ground(size, width: 2)
        }
        // Drawn again at a new text size, which a canvas doesn't notice for the text it resolves.
        .id(typeSize)
    }
}

extension GraphicsContext {
    /// A set: a filled block, or an outline for one with no weight among weighted sets.
    fileprivate func block(_ rect: CGRect, outlined: Bool) {
        let corner = min(3, rect.width / 2)
        if outlined {
            stroke(Path(roundedRect: rect.insetBy(dx: 0.75, dy: 0.75), cornerRadius: corner), with: .color(Color(.accent)), lineWidth: 1.5)
        } else {
            fill(Path(roundedRect: rect, cornerRadius: corner), with: .color(Color(.accent)))
        }
    }

    /// The line the bars and routes stand on.
    fileprivate func ground(_ size: CGSize, width: CGFloat) {
        fill(Path(CGRect(x: 0, y: size.height - width, width: size.width, height: width)), with: .color(Color(.secondaryLabel)))
    }
}
