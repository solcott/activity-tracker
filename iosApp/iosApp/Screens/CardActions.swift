import SwiftUI

/// A card's one quiet row of actions (feed/feed-cards), at its foot, as the shared `CardActionRow` lays it out: each an icon and its count,
/// never a filled button. Its first icon lines up with the card's text above it; a trailing menu goes after a `Spacer`. Where the actions
/// don't fit on one line (a large text size) they wrap, rather than squeezing their numbers.
struct CardActionRow<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 4) { content }
            FlowRow(spacing: 4, lineSpacing: 0) { content }
        }
        // Pulled back by an action's own inset, so its icon starts under the card's text.
        .padding(.leading, -CardAction.inset)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// One action in a `CardActionRow`, as the shared `CardAction`: `icon` and `count`'s number, read as the count ("3 likes"). With `action`
/// the two are one button named `label` (Like, Show comments); without, the count only informs (the like count on the viewer's own
/// activity). `given` fills the icon in the like colour (a given like or repost); everything else stays secondary. Without `count` (the
/// post page, whose social section counts) the icon stands alone, named `label`.
struct CardAction: View {
    let icon: AppIcon
    let count: CardCount?
    let label: any AppText
    var given = false
    let action: (() -> Void)?

    /// Around each action, so it is a comfortable touch target while the row stays quiet.
    static let inset: CGFloat = 8

    var body: some View {
        if let action {
            Button(action: action) { face.contentShape(Rectangle()) }
                .buttonStyle(.borderless)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(spoken)
                .accessibilityHint(count == nil ? Text(verbatim: "") : Text(label))
                .accessibilityAddTraits(given ? [.isButton, .isSelected] : .isButton)
        } else {
            face
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(spoken)
        }
    }

    private var spoken: Text {
        count.map { Text($0.spoken) } ?? Text(label)
    }

    private var face: some View {
        HStack(spacing: 6) {
            // At the body size, so it grows with the count at a larger text size.
            Image(icon, filled: given).font(.body)
            if let count {
                Text(count.value).font(.subheadline.weight(.medium)).monospacedDigit()
            }
        }
        .likeTint(given)
        .padding(.horizontal, Self.inset)
        .padding(.vertical, 8)
    }
}
