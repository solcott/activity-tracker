import SwiftUI

/// The GPS signal's four states, as `AppGpsStatus` draws them in the shared UI (DESIGN.md "GPS status").
enum GpsGlyph: CaseIterable {
    /// No fix yet: a dashed target, no bars.
    case searching
    /// A fix too old or too rough to trust: muted, one bar.
    case weak
    /// A recent, accurate fix: ink, three bars.
    case good
    /// The fix is gone: red, slashed. The only state in the error colour (DESIGN.md "The Status Is Ink Rule").
    case lost

    /// What a screen reader says for the glyph, and what the sheet says once when the signal turns weak or lost.
    var name: LocalizedStringResource {
        switch self {
        case .searching: .gpsStatusSearching
        case .weak: .gpsStatusWeak
        case .good: .gpsStatusGood
        case .lost: .gpsStatusLost
        }
    }
}

/// The GPS status glyph: a target with three signal bars, drawn rather than a symbol so the bars scale with it. Ink when good, muted when
/// weak, a dashed outline while searching and red, slashed, when lost; never the accent or the like colour. It reads as its state's name.
struct GpsStatus: View {
    let state: GpsGlyph
    @ScaledMetric(relativeTo: .body) private var height: CGFloat = 18

    init(_ state: GpsGlyph, height: CGFloat? = nil) {
        self.state = state
        if let height { _height = ScaledMetric(wrappedValue: height, relativeTo: .body) }
    }

    var body: some View {
        Canvas { context, size in
            draw(in: &context, size: size)
        }
        .frame(width: height * Self.widthRatio, height: height)
        .accessibilityElement()
        .accessibilityLabel(Text(state.name))
    }

    private var colour: Color {
        switch state {
        case .searching, .weak: .secondary
        case .good: .primary
        case .lost: .error
        }
    }

    private var lit: Int {
        switch state {
        case .searching, .lost: 0
        case .weak: 1
        case .good: Self.bars
        }
    }

    private func draw(in context: inout GraphicsContext, size: CGSize) {
        let side = size.height
        let stroke = side * 0.11
        let colour = GraphicsContext.Shading.color(colour)
        // The target: a ring, dashed while searching, with a dot at its centre once there is a fix.
        let ring = Path(ellipseIn: CGRect(x: stroke, y: stroke, width: side - stroke * 2, height: side - stroke * 2))
        let dash: [CGFloat] = state == .searching ? [side * 0.16, side * 0.16] : []
        context.stroke(ring, with: colour, style: StrokeStyle(lineWidth: stroke, dash: dash))
        if state != .searching {
            let dot = side * 0.14
            context.fill(Path(ellipseIn: CGRect(x: side / 2 - dot, y: side / 2 - dot, width: dot * 2, height: dot * 2)), with: colour)
        }
        // The bars, rising after the target: the lit ones in the glyph's colour, the rest faint.
        let barWidth = side * 0.16
        let gap = side * 0.1
        for index in 0..<Self.bars {
            let barHeight = side * CGFloat(index + 1) / CGFloat(Self.bars)
            let rect = CGRect(
                x: side + gap * 2 + CGFloat(index) * (barWidth + gap), y: side - barHeight, width: barWidth, height: barHeight)
            let shading = index < lit ? colour : GraphicsContext.Shading.color(Color(.separator))
            context.fill(Path(roundedRect: rect, cornerRadius: barWidth / 2), with: shading)
        }
        if state == .lost {
            var slash = Path()
            slash.move(to: CGPoint(x: stroke, y: side - stroke))
            slash.addLine(to: CGPoint(x: size.width - stroke, y: stroke))
            context.stroke(slash, with: colour, style: StrokeStyle(lineWidth: stroke, lineCap: .round))
        }
    }

    private static let bars = 3
    private static let widthRatio: CGFloat = 1.9
}

/// The capsule that floats over a live map's top edge holding statuses (DESIGN.md "Live capture"): the GPS glyph first, then any sensor
/// beside it, on the background colour with a small shadow so it reads over any map.
struct StatusPill<Content: View>: View {
    private let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        HStack(spacing: 8) { content }
            .padding(.horizontal, 12)
            .frame(minHeight: 36)
            .background(Color(.systemBackground), in: Capsule())
            .shadow(color: .black.opacity(0.12), radius: 3, y: 1)
            .accessibilityElement(children: .combine)
    }
}
