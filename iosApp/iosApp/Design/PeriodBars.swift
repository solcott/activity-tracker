import SwiftUI

/// A repeating goal's periods as bars (DESIGN.md "Period bars"), drawn from Kotlin's `PeriodBarChart` as the shared `PeriodBars` draws
/// it: oldest first against a dashed target line, met in the accent, missed in grey, skipped hatched, paused a flat stub, the current one
/// lighter. The chart reads as one sentence, its `description`; its two ends are labelled under it when `labelled`. A `Canvas`, not Swift
/// Charts: the bars are fixed shapes with no axis, and Charts has no hatched fill.
struct PeriodBars: View {
    let chart: PeriodBarChart
    var height: CGFloat = 96
    var labelled = true

    var body: some View {
        let bars: [PeriodBar] = (0..<chart.barCount).map { chart.barAt(index: $0) }
        VStack(spacing: 4) {
            Canvas { context, size in
                guard !bars.isEmpty else { return }
                let slot = size.width / CGFloat(bars.count)
                let width = slot * PeriodBarStyle.barShare
                for (index, bar) in bars.enumerated() {
                    let barHeight =
                        bar.kind == .Paused
                        ? PeriodBarStyle.stub : max(CGFloat(bar.fraction) * size.height, PeriodBarStyle.stub)
                    let rect = CGRect(
                        x: CGFloat(index) * slot + (slot - width) / 2, y: size.height - barHeight, width: width, height: barHeight)
                    PeriodBarStyle.draw(bar.kind, in: rect, context: &context)
                }
                let y = size.height - CGFloat(chart.target) * size.height
                var line = Path()
                line.move(to: CGPoint(x: 0, y: y))
                line.addLine(to: CGPoint(x: size.width, y: y))
                context.stroke(line, with: .color(Color(.secondaryLabel)), style: StrokeStyle(lineWidth: 1, dash: [4, 3]))
            }
            .frame(height: height)
            if labelled, chart.first != nil || chart.last != nil {
                HStack {
                    if let first = chart.first { Text(first) }
                    Spacer()
                    if let last = chart.last { Text(last) }
                }
                .font(.caption2)
                .foregroundStyle(.chartMuted)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(chart.spoken))
    }
}

/// A legend's mark for a kind of period, drawn as `PeriodBars` draws its bar, so the legend reads without colour too.
struct PeriodBarSwatch: View {
    let kind: PeriodBarKind

    var body: some View {
        Canvas { context, size in
            let rect =
                kind == .Paused
                ? CGRect(x: 0, y: size.height - PeriodBarStyle.stub, width: size.width, height: PeriodBarStyle.stub)
                : CGRect(origin: .zero, size: size)
            PeriodBarStyle.draw(kind, in: rect, context: &context)
        }
        .frame(width: 8, height: 12)
        .accessibilityHidden(true)
    }
}

/// How each kind of period bar is drawn, shared by the chart and its legend.
enum PeriodBarStyle {
    static let barShare: CGFloat = 0.62
    static let stub: CGFloat = 3
    static let radius: CGFloat = 3
    static let hatch: CGFloat = 5

    static func draw(_ kind: PeriodBarKind, in rect: CGRect, context: inout GraphicsContext) {
        let shape = Path(roundedRect: rect, cornerRadius: min(radius, rect.height / 2))
        switch kind {
        case .Met: context.fill(shape, with: .color(.accentColor))
        case .Current: context.fill(shape, with: .color(.accentColor.opacity(0.6)))
        case .Missed: context.fill(shape, with: .color(Color(.systemGray2)))
        case .Paused: context.fill(shape, with: .color(Color(.secondaryLabel)))
        default: hatched(shape, rect: rect, context: &context)
        }
    }

    /// A skipped period: an outline with diagonal hatching, so it reads apart from a missed one without colour.
    private static func hatched(_ shape: Path, rect: CGRect, context: inout GraphicsContext) {
        let ink = Color(.secondaryLabel)
        context.stroke(shape, with: .color(ink), lineWidth: 1)
        var lines = Path()
        var x = rect.minX - rect.height
        while x < rect.maxX {
            lines.move(to: CGPoint(x: x, y: rect.maxY))
            lines.addLine(to: CGPoint(x: x + rect.height, y: rect.minY))
            x += hatch
        }
        var clipped = context
        clipped.clip(to: shape)
        clipped.stroke(lines, with: .color(ink), lineWidth: 1)
    }
}
