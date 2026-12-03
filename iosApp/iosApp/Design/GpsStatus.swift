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

    // Shapes, not a Canvas: a Canvas is one recorded drawing, and at an accessibility size its curves' edges came out a level or
    // three apart depending on what the process had drawn before, where shapes draw the same every time (dev/ios-snapshot-tests).
    var body: some View {
        ZStack {
            // The target: a ring, dashed while searching, with a dot at its centre once there is a fix.
            GlyphPart.ring.stroke(colour, style: StrokeStyle(lineWidth: height * GlyphPart.stroke, dash: dash))
            if state != .searching {
                GlyphPart.dot.fill(colour)
            }
            // The bars, rising after the target: the lit ones in the glyph's colour, the rest faint.
            ForEach(0..<GlyphPart.bars, id: \.self) { index in
                GlyphPart.bar(index).fill(index < lit ? colour : Color(.separator))
            }
            if state == .lost {
                GlyphPart.slash.stroke(colour, style: StrokeStyle(lineWidth: height * GlyphPart.stroke, lineCap: .round))
            }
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
        case .good: GlyphPart.bars
        }
    }

    private var dash: [CGFloat] {
        state == .searching ? [height * 0.16, height * 0.16] : []
    }

    private static let widthRatio: CGFloat = 1.9
}

/// One part of the GPS glyph, laid out in the glyph's whole frame from its height.
nonisolated private enum GlyphPart: Shape {
    case ring
    case dot
    case bar(Int)
    case slash

    static let bars = 3
    /// The ring's and the slash's line width, as a share of the height.
    static let stroke: CGFloat = 0.11

    func path(in rect: CGRect) -> Path {
        let side = rect.height
        let inset = side * Self.stroke
        switch self {
        case .ring:
            return Path(ellipseIn: CGRect(x: inset, y: inset, width: side - inset * 2, height: side - inset * 2))
        case .dot:
            let radius = side * 0.14
            return Path(ellipseIn: CGRect(x: side / 2 - radius, y: side / 2 - radius, width: radius * 2, height: radius * 2))
        case .bar(let index):
            let barWidth = side * 0.16
            let gap = side * 0.1
            let barHeight = side * CGFloat(index + 1) / CGFloat(Self.bars)
            let bar = CGRect(
                x: side + gap * 2 + CGFloat(index) * (barWidth + gap), y: side - barHeight, width: barWidth, height: barHeight)
            return Path(roundedRect: bar, cornerRadius: barWidth / 2)
        case .slash:
            var slash = Path()
            slash.move(to: CGPoint(x: inset, y: side - inset))
            slash.addLine(to: CGPoint(x: rect.width - inset, y: inset))
            return slash
        }
    }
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
