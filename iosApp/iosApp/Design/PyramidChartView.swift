import SwiftUI

/// An athlete's sends as a pyramid (climbing/route-ticks, DESIGN.md "Pyramid chart"), as the shared `PyramidBars` draws Kotlin's
/// `PyramidChart`: centred bars, hardest on top, in the chart violet alone, each as wide as its share of the widest with the grade before
/// it and the count after it. With `onGrade` a bar with a grade is a button listing its routes, the `selected` grade's label bold and the
/// other bars dimmed; without one the whole chart reads as one sentence (`PyramidChart.spoken`). `compact` is the profile's still
/// mini-pyramid: thin bars, no labels.
struct PyramidChartView: View {
    let chart: PyramidChart
    var selected: String?
    var compact = false
    var onGrade: ((String) -> Void)?

    var body: some View {
        let bars = (0..<Int(chart.barCount)).map { chart.barAt(index: Int32($0)) }
        let rows = VStack(spacing: compact ? 3 : 6) {
            ForEach(Array(bars.enumerated()), id: \.offset) { _, bar in
                row(bar, all: bars)
            }
        }
        if onGrade == nil {
            rows
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(chart.spoken))
        } else {
            rows
        }
    }

    /// A bar's row. The grade and count columns are as wide as their widest text, bold included, so every bar starts and ends in line
    /// at any text size, as the shared chart measures them.
    @ViewBuilder private func row(_ bar: PyramidBar, all bars: [PyramidBar]) -> some View {
        let content = HStack(spacing: 0) {
            if !compact {
                ZStack(alignment: .trailing) {
                    ForEach(Array(bars.enumerated()), id: \.offset) { _, other in
                        Text(other.label).font(.subheadline.weight(.bold)).hidden()
                    }
                    Text(bar.label).font(.subheadline.weight(bar.grade != nil && bar.grade == selected ? .bold : .regular))
                }
                .lineLimit(1)
                .fixedSize()
                .padding(.trailing, 8)
            }
            Bar(fraction: bar.fraction, dimmed: selected != nil && bar.grade != selected)
                .frame(height: compact ? 8 : 20)
            if !compact {
                ZStack(alignment: .leading) {
                    ForEach(Array(bars.enumerated()), id: \.offset) { _, other in
                        Text(other.countText).hidden()
                    }
                    Text(bar.countText).foregroundStyle(.chartMuted)
                }
                .font(.caption.monospacedDigit())
                .lineLimit(1)
                .fixedSize()
                .padding(.leading, 8)
            }
        }
        if let onGrade, let grade = bar.grade {
            Button {
                onGrade(grade)
            } label: {
                content.contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(bar.spoken))
            .accessibilityAddTraits(.isButton)
            .accessibilityAddTraits(bar.grade == selected ? .isSelected : [])
        } else {
            content
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(bar.spoken))
        }
    }

    /// One bar centred in its row, at least a sliver wide so a grade with one route still shows.
    private struct Bar: View {
        let fraction: Double
        let dimmed: Bool

        var body: some View {
            GeometryReader { geometry in
                RoundedRectangle(cornerRadius: 3, style: .continuous)
                    .fill(Color.accentColor.opacity(dimmed ? 0.45 : 1))
                    .frame(width: geometry.size.width * min(max(fraction, 0.04), 1))
                    .frame(maxWidth: .infinity)
            }
        }
    }
}

/// A route's Grade card body (climbing/route-ticks), as the shared `GradeBars` draws Kotlin's `GradeCard`: a bar per grade climbers said,
/// in the system's order, the given grade bold, the most said in the chart violet and the rest grey, each with its count ("7 say"); then
/// the line naming it ("Most say 5.11c, as given"), or that line alone under three climbers.
struct GradeBarsView: View {
    let card: GradeCard

    @ScaledMetric(relativeTo: .subheadline) private var labelWidth: CGFloat = 48

    var body: some View {
        let bars = (0..<Int(card.barCount)).map { card.barAt(index: Int32($0)) }
        VStack(alignment: .leading, spacing: 6) {
            ForEach(Array(bars.enumerated()), id: \.offset) { _, bar in
                HStack(spacing: 8) {
                    Text(verbatim: bar.grade)
                        .font(.subheadline.weight(bar.given ? .bold : .regular))
                        .lineLimit(1)
                        .frame(minWidth: labelWidth, alignment: .leading)
                    GeometryReader { geometry in
                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                            .fill(bar.most ? Color.accentColor : Color(.systemGray4))
                            .frame(width: geometry.size.width * min(max(bar.fraction, 0.04), 1))
                    }
                    .frame(height: 12)
                    Text(bar.count).font(.caption).foregroundStyle(.secondary).fixedSize()
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(bar.spoken))
            }
            Text(card.line).font(.subheadline).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
