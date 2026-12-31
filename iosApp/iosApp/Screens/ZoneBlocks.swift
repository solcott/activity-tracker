import SwiftUI

/// A closed set of zones as a band of colour blocks, one per zone, each with its number and whole range (DESIGN.md "Zone blocks"), as the
/// shared `ZoneBlocks` draws it. Which zones show, each block's words, the rows and the ink are Kotlin's (`ZoneSummary.bandKind`,
/// `ZoneTexts.bandRange`, `ZoneBand`). Read by the kind of zone it shows; the open set reads the zones one by one.
struct ZoneBlocks: View {
    let zones: [Zone]
    let kind: ZoneKind
    let paceUnit: PaceUnit
    @Environment(\.colorScheme) private var scheme
    @ScaledMetric(relativeTo: .title2) private var numberSize: CGFloat = 22
    @ScaledMetric(relativeTo: .subheadline) private var rangeSize: CGFloat = 14
    @ScaledMetric(relativeTo: .subheadline) private var smallRangeSize: CGFloat = 13

    private static let narrowInset: CGFloat = 4

    var body: some View {
        Group {
            if zones.count == 5 {
                // Five zones keep one row on a phone by setting their ranges a step smaller, then by narrowing the space beside them
                // (the grouped card is narrower than the screen), before they wrap.
                ViewThatFits(in: .horizontal) {
                    band(rangeSize: rangeSize)
                    band(rangeSize: smallRangeSize)
                    band(rangeSize: smallRangeSize, sideInset: Self.narrowInset)
                    band(rangeSize: rangeSize)
                }
            } else {
                band(rangeSize: rangeSize)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(ZoneTexts.shared.heading(kind: kind)))
    }

    private func band(rangeSize: CGFloat, sideInset: CGFloat = CGFloat(ZoneBand.shared.INSET)) -> some View {
        ZoneBandLayout {
            ForEach(Array(zones.enumerated()), id: \.element.label) { index, zone in
                let tone = ZoneBar.shared.tone(index: Int32(index), count: Int32(zones.count))
                VStack(alignment: .leading, spacing: 4) {
                    Text(verbatim: zone.label).font(.system(size: numberSize, weight: .bold))
                    Spacer(minLength: 0)
                    Text(ZoneTexts.shared.bandRange(zone: zone, kind: kind, paceUnit: paceUnit))
                        .font(.system(size: rangeSize, weight: .semibold))
                }
                .monospacedDigit()
                .lineLimit(1)
                .foregroundStyle(ZoneColors.ink(tone, scheme))
                .padding(.vertical, CGFloat(ZoneBand.shared.INSET))
                .padding(.horizontal, sideInset)
                .frame(maxWidth: .infinity, minHeight: CGFloat(ZoneBand.shared.HEIGHT), maxHeight: .infinity, alignment: .topLeading)
                .background(ZoneColors.color(tone))
            }
        }
    }
}

/// Equal blocks in Kotlin's rows (`ZoneBand`), each row filling the width. Asked for no width, it is one row of blocks as wide as the
/// widest, which is what `ViewThatFits` measures.
private struct ZoneBandLayout: Layout {
    private let gap = CGFloat(ZoneBand.shared.GAP)

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let cell = cellSize(subviews)
        let count = subviews.count
        guard let width = proposal.width, width.isFinite else {
            return CGSize(width: CGFloat(count) * cell.width + CGFloat(max(count - 1, 0)) * gap, height: cell.height)
        }
        let rows = rowCount(count, width: width, cell: cell)
        return CGSize(width: width, height: CGFloat(rows) * cell.height + CGFloat(max(rows - 1, 0)) * gap)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let cell = cellSize(subviews)
        let rows = rowCount(subviews.count, width: bounds.width, cell: cell)
        var index = 0
        for row in 0..<rows {
            let size = Int(ZoneBand.shared.rowSize(count: Int32(subviews.count), rows: Int32(rows), row: Int32(row)))
            let width = (bounds.width - CGFloat(size - 1) * gap) / CGFloat(size)
            let top = bounds.minY + CGFloat(row) * (cell.height + gap)
            for column in 0..<size {
                subviews[index].place(
                    at: CGPoint(x: bounds.minX + CGFloat(column) * (width + gap), y: top),
                    proposal: ProposedViewSize(width: width, height: cell.height))
                index += 1
            }
        }
    }

    /// The widest and the tallest block at its own size.
    private func cellSize(_ subviews: Subviews) -> CGSize {
        subviews.reduce(into: CGSize.zero) { cell, subview in
            let size = subview.sizeThatFits(.unspecified)
            cell.width = max(cell.width, size.width)
            cell.height = max(cell.height, size.height)
        }
    }

    private func rowCount(_ count: Int, width: CGFloat, cell: CGSize) -> Int {
        Int(
            ZoneBand.shared.rowCount(
                count: Int32(count), bandWidth: Double(width), textWidth: Double(cell.width) - 2 * Double(ZoneBand.shared.INSET)))
    }
}
