import SwiftUI

/// The mark of a row the athlete hasn't seen (a club's discussion, an Inbox comment), the shared `AppUnreadDot`: a small dot in the text's
/// own ink, before its first words. Decorative: the row says it's new in what VoiceOver reads.
/// On a row aligned by its first baseline it sits at the middle of that line's small letters, however many lines follow.
struct UnreadDot: View {
    @ScaledMetric(relativeTo: .body) private var overBaseline: CGFloat = 5

    var body: some View {
        Circle().fill(Color.primary).frame(width: 6, height: 6)
            .alignmentGuide(.firstTextBaseline) { [overBaseline] in $0[VerticalAlignment.center] + overBaseline }
    }
}
