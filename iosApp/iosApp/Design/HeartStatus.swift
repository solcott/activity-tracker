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

/// The heart rate status beside the GPS status in the status pill, in ink as The Status Is Ink Rule asks: outlined when no sensor is
/// paired, with three muted dots while connecting, filled with the rate in tabular figures (so the pill's width doesn't jump) when
/// connected, and slashed and muted when lost. It has no name of its own: the pill it sits in is one button named for all it shows.
struct HeartStatus: View {
    let state: HeartGlyph
    let rate: String?
    @ScaledMetric(relativeTo: .body) private var size: CGFloat = 17

    init(_ state: HeartGlyph, rate: String? = nil, size: CGFloat? = nil) {
        self.state = state
        self.rate = rate
        if let size { _size = ScaledMetric(wrappedValue: size, relativeTo: .body) }
    }

    var body: some View {
        HStack(spacing: 4) {
            Image(state == .lost ? .heartRateLost : .heartRate, filled: state == .connected)
                .font(.system(size: size, weight: .semibold))
                .foregroundStyle(state == .lost ? Color.secondary : .primary)
            switch state {
            case .connecting:
                Image(.connecting)
                    .font(.system(size: size, weight: .semibold))
                    .foregroundStyle(.secondary)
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
