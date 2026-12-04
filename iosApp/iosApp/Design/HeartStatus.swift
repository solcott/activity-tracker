import SwiftUI

/// The heart rate sensor's four states, as `AppHeartStatus` draws them in the shared UI (DESIGN.md "Heart rate status").
enum HeartGlyph: CaseIterable {
    /// No sensor paired: an outlined heart, the way into pairing.
    case notPaired
    /// Paired and connecting: an outlined heart with three muted dots.
    case connecting
    /// Connected: a filled heart and the rate.
    case connected
    /// It stopped answering: a slashed outlined heart, muted, never red, since the recording goes on.
    case lost
}

/// The heart rate status beside the GPS glyph in the status pill, in ink as The Status Is Ink Rule asks: outlined when no sensor is
/// paired, with three muted dots while connecting, filled with the rate in tabular figures (so the pill's width doesn't jump) when
/// connected, and slashed and muted when lost. It has no name of its own: the pill it sits in is one button named for all it shows.
struct HeartStatus: View {
    let state: HeartGlyph
    let rate: String?
    @ScaledMetric(relativeTo: .body) private var height: CGFloat = 18

    init(_ state: HeartGlyph, rate: String? = nil, height: CGFloat? = nil) {
        self.state = state
        self.rate = rate
        if let height { _height = ScaledMetric(wrappedValue: height, relativeTo: .body) }
    }

    var body: some View {
        HStack(spacing: 4) {
            ZStack {
                switch state {
                case .connected:
                    HeartPart.heart.fill(Color.primary)
                case .notPaired, .connecting:
                    HeartPart.heart.inset(by: height * HeartPart.stroke / 2)
                        .stroke(Color.primary, lineWidth: height * HeartPart.stroke)
                case .lost:
                    HeartPart.heart.inset(by: height * HeartPart.stroke / 2)
                        .stroke(Color.secondary, lineWidth: height * HeartPart.stroke)
                    // A gap in the background's colour under the slash, as SF Symbols' heart.slash cuts the outline.
                    HeartPart.slash.stroke(
                        Color(.systemBackground), style: StrokeStyle(lineWidth: height * HeartPart.stroke * 3, lineCap: .round))
                    HeartPart.slash.stroke(Color.secondary, style: StrokeStyle(lineWidth: height * HeartPart.stroke, lineCap: .round))
                }
            }
            .frame(width: height, height: height)
            switch state {
            case .connecting:
                HStack(spacing: height * 0.15) {
                    ForEach(0..<3, id: \.self) { _ in
                        Circle().fill(Color.secondary).frame(width: height * 0.18, height: height * 0.18)
                    }
                }
                .frame(width: height, height: height)
            case .connected:
                if let rate {
                    // As wide as three digits whatever the rate, so the pill keeps its width from 99 to 100.
                    ZStack(alignment: .trailing) {
                        Text(verbatim: "000").hidden()
                        Text(rate)
                    }
                    .font(.subheadline.weight(.semibold)).monospacedDigit()
                }
            case .notPaired, .lost:
                EmptyView()
            }
        }
        .accessibilityHidden(true)
    }
}

/// One part of the heart glyph, laid out in its square frame.
nonisolated private enum HeartPart: InsettableShape {
    case heart
    case slash
    indirect case inset(HeartPart, CGFloat)

    /// The outline's and the slash's line width, as a share of the height.
    static let stroke: CGFloat = 0.11

    func inset(by amount: CGFloat) -> HeartPart { .inset(self, amount) }

    func path(in rect: CGRect) -> Path {
        switch self {
        case .inset(let part, let amount):
            return part.path(in: rect.insetBy(dx: amount, dy: amount))
        case .heart:
            func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
                CGPoint(x: rect.minX + rect.width * x, y: rect.minY + rect.height * y)
            }
            var heart = Path()
            heart.move(to: point(0.5, 0.92))
            heart.addCurve(to: point(0.02, 0.32), control1: point(0.2, 0.7), control2: point(0.02, 0.52))
            heart.addCurve(to: point(0.29, 0.05), control1: point(0.02, 0.15), control2: point(0.15, 0.05))
            heart.addCurve(to: point(0.5, 0.19), control1: point(0.39, 0.05), control2: point(0.46, 0.11))
            heart.addCurve(to: point(0.71, 0.05), control1: point(0.54, 0.11), control2: point(0.61, 0.05))
            heart.addCurve(to: point(0.98, 0.32), control1: point(0.85, 0.05), control2: point(0.98, 0.15))
            heart.addCurve(to: point(0.5, 0.92), control1: point(0.98, 0.52), control2: point(0.8, 0.7))
            heart.closeSubpath()
            return heart
        case .slash:
            let inset = rect.height * Self.stroke
            var slash = Path()
            slash.move(to: CGPoint(x: rect.minX + inset, y: rect.maxY - inset))
            slash.addLine(to: CGPoint(x: rect.maxX - inset, y: rect.minY + inset))
            return slash
        }
    }
}

/// The status pill as one button (record/sensors): a tap anywhere opens Sensors, and VoiceOver reads it as `label` alone, "GPS good,
/// heart rate 142. Sensors".
struct StatusPillButton<Content: View>: View {
    let label: Text
    let action: () -> Void
    @ViewBuilder let content: () -> Content

    var body: some View {
        Button(action: action) {
            // The capsule stays 36 points tall; the tap reaches 44, the smallest touch target.
            StatusPill(content: content)
                .frame(minHeight: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label)
        .accessibilityAddTraits(.isButton)
    }
}
