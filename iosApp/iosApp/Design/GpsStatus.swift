import SwiftUI

/// The GPS signal's four states, as `AppGpsStatus` draws them in the shared UI (DESIGN.md "GPS status").
enum GpsGlyph: CaseIterable {
    /// No fix yet: an outlined arrow, no bars.
    case searching
    /// A fix too old or too rough to trust: muted, one bar.
    case weak
    /// A recent, accurate fix: ink, every bar.
    case good
    /// The fix is gone: red, the arrow crossed out, no bars. The only state in the error colour (DESIGN.md "The Status Is Ink Rule").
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

/// The GPS status: the system's location arrow with its signal bars after it. Ink when good, muted when weak, outlined while searching and
/// red and crossed out when lost; never the accent or the like colour. It reads as its state's name.
struct GpsStatus: View {
    let state: GpsGlyph
    @ScaledMetric(relativeTo: .body) private var size: CGFloat = 17

    init(_ state: GpsGlyph, size: CGFloat? = nil) {
        self.state = state
        if let size { _size = ScaledMetric(wrappedValue: size, relativeTo: .body) }
    }

    var body: some View {
        HStack(spacing: size * 0.2) {
            Image(icon).foregroundStyle(colour)
            // The unlit bars are a faint form of the bars' own colour, so they are never red.
            Image(.signalBars, value: strength).foregroundStyle(state == .good ? Color.primary : .secondary)
        }
        .font(.system(size: size, weight: .semibold))
        .accessibilityElement()
        .accessibilityLabel(Text(state.name))
    }

    private var icon: AppIcon {
        switch state {
        case .searching: .gpsSearching
        case .weak, .good: .gpsFixed
        case .lost: .gpsLost
        }
    }

    private var colour: Color {
        switch state {
        case .searching, .weak: .secondary
        case .good: .primary
        case .lost: .error
        }
    }

    /// How much of the bars is lit: one of the symbol's four when weak.
    private var strength: Double {
        switch state {
        case .searching, .lost: 0
        case .weak: 0.25
        case .good: 1
        }
    }
}

/// The capsule that floats over a live map's top edge holding statuses (DESIGN.md "Live capture"): the GPS status first, then any sensor
/// beside it, on the background colour with a small shadow so it reads over any map.
struct StatusPill<Content: View>: View {
    private let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        HStack(spacing: 8) { content }
            .padding(.horizontal, 12)
            // Keeps the icons off the capsule's edge once large text makes them taller than it.
            .padding(.vertical, 6)
            .frame(minHeight: 36)
            .background(Color(.systemBackground), in: Capsule())
            .shadow(color: .black.opacity(0.12), radius: 3, y: 1)
            .accessibilityElement(children: .combine)
    }
}
