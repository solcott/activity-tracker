import SwiftUI

/// A whitewater section's flow at the head of its Conditions card, after any official status (segments/path-page, DESIGN.md's
/// Conditions), as the shared `RiverFlowBlock`: the verdict word (semibold), the figure (bold; secondary once stale) and the trend in the
/// secondary colour at the trailing end, then the range bar (a quiet track, the runnable range a deeper grey, the reading an ink marker
/// with a gap cut around it) with Low, the range and High under it, then the secondary gauge line, which opens the gauge's USGS page.
/// Low, Runnable and High are words: nothing in it is red, amber, green or violet. What it says is Kotlin's (`RiverFlowBlock`).
struct RiverFlowView: View {
    let block: RiverFlowBlock
    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if block.hasFigure {
                HStack(alignment: .lastTextBaseline, spacing: 8) {
                    if let word = block.word {
                        Text(word).font(.headline.weight(.semibold)).foregroundStyle(.primary)
                    }
                    if let figure = block.figure {
                        Text(figure).font(.title2.weight(.bold)).foregroundStyle(block.stale ? .secondary : .primary)
                    }
                    Spacer(minLength: 8)
                    if let trend = block.trend {
                        Text(trend).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .accessibilityElement(children: .combine)
            }
            if let bar = block.bar {
                FlowRangeBar(bar: bar)
            }
            gaugeLine
        }
        .padding(.vertical, 4)
    }

    @ViewBuilder private var gaugeLine: some View {
        let line = Text(block.line).font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.leading)
        if let url = block.gaugeUrl.flatMap(URL.init(string:)) {
            // Borderless, so in a list row only the line takes the tap.
            Button {
                openURL(url)
            } label: {
                line
            }
            .buttonStyle(.borderless)
            // Muted, as a quiet link: never the accent colour a borderless button takes.
            .tint(.secondary)
            .foregroundStyle(.secondary)
            .accessibilityAddTraits(.isLink)
        } else {
            line
        }
    }
}

/// Where the reading sits in its runnable range: the bar, read as the range, and Low, the range and High under it.
private struct FlowRangeBar: View {
    let bar: FlowBar

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Canvas { context, size in
                let track: CGFloat = 10
                let top = (size.height - track) / 2
                context.fill(
                    Path(roundedRect: CGRect(x: 0, y: top, width: size.width, height: track), cornerRadius: track / 2),
                    with: .color(Color(.tertiarySystemFill)))
                let start = size.width * CGFloat(bar.rangeStart)
                let end = size.width * CGFloat(bar.rangeEnd)
                context.fill(
                    Path(roundedRect: CGRect(x: start, y: top, width: end - start, height: track), cornerRadius: 2),
                    with: .color(Color(.systemGray3)))
                let ring: CGFloat = 2
                let width: CGFloat = 4
                let x = min(max(size.width * CGFloat(bar.marker), width / 2 + ring), size.width - width / 2 - ring)
                // The gap around the marker shows the card's own ground, whatever it is.
                var cut = context
                cut.blendMode = .clear
                cut.fill(
                    Path(
                        roundedRect: CGRect(x: x - width / 2 - ring, y: 0, width: width + ring * 2, height: size.height),
                        cornerRadius: width / 2 + ring), with: .color(.black))
                context.fill(
                    Path(
                        roundedRect: CGRect(x: x - width / 2, y: ring, width: width, height: size.height - ring * 2),
                        cornerRadius: width / 2), with: .color(.primary))
            }
            .frame(height: 18)
            .accessibilityElement()
            .accessibilityLabel(Text(bar.range))
            HStack {
                Text(bar.low)
                Spacer(minLength: 4)
                Text(bar.range)
                Spacer(minLength: 4)
                Text(bar.high)
            }
            .font(.caption2)
            .foregroundStyle(.secondary)
            .accessibilityHidden(true)
        }
    }
}
