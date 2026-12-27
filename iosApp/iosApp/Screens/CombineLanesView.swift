import SwiftUI

/// This activity and a candidate on one axis (`CombineLane`), as two thin tonal tracks: this one in muted ink, the candidate in the
/// accent, the athlete's choice. Hidden from accessibility: the words under it say the same,
/// unless a page gives it a label of its own (Compare's lanes, feed/duplicate-compare).
struct CombineLanesView: View {
    let lanes: CombineLane

    private nonisolated static let lane: CGFloat = 5
    private nonisolated static let gap: CGFloat = 4

    var body: some View {
        Canvas { context, size in
            func bar(top: CGFloat, from: Double, to: Double, color: Color) {
                let track = Path(
                    roundedRect: CGRect(x: 0, y: top, width: size.width, height: Self.lane), cornerRadius: Self.lane / 2)
                context.fill(track, with: .color(Color(.tertiarySystemFill)))
                let width = max((to - from) * size.width, Self.lane)
                let filled = Path(
                    roundedRect: CGRect(x: from * size.width, y: top, width: width, height: Self.lane), cornerRadius: Self.lane / 2)
                context.fill(filled, with: .color(color))
            }
            bar(top: 0, from: lanes.ownStart, to: lanes.ownEnd, color: .secondary)
            bar(top: Self.lane + Self.gap, from: lanes.otherStart, to: lanes.otherEnd, color: .accentColor)
        }
        .frame(height: Self.lane * 2 + Self.gap)
        .accessibilityHidden(true)
    }
}
