import SwiftUI

/// The one row of social actions (DESIGN.md "Action row", feed/feed-cards) on a card, a subject page's social section, a comment and a
/// club thread, as the shared `CardActionRow` lays it out: each an icon and its count, never a filled button, always in this order:
/// `like`, `comment` (a comment's Reply in its place), `repost`, `quote`, then `menu` at the far end. A surface leaves out what it doesn't
/// offer and can't reorder the rest. Its first icon lines up with the text above it. Where the actions don't fit on one line (a large text
/// size) they wrap, rather than squeezing their numbers.
struct CardActionRow<Menu: View>: View {
    let like: CardAction?
    let comment: CardAction?
    var repost: CardAction?
    var quote: CardAction?
    let menu: Menu

    init(
        like: CardAction?,
        comment: CardAction?,
        repost: CardAction? = nil,
        quote: CardAction? = nil,
        @ViewBuilder menu: () -> Menu
    ) {
        self.like = like
        self.comment = comment
        self.repost = repost
        self.quote = quote
        self.menu = menu()
    }

    var body: some View {
        HStack(spacing: 0) {
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 4) { actions }
                FlowRow(spacing: 4, lineSpacing: 0) { actions }
            }
            Spacer(minLength: 0)
            menu
        }
        // Pulled back by an action's own inset, so its icon starts under the text above it.
        .padding(.leading, -CardAction.inset)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder private var actions: some View {
        if let like { like }
        if let comment { comment }
        if let repost { repost }
        if let quote { quote }
    }
}

extension CardActionRow where Menu == EmptyView {
    init(like: CardAction?, comment: CardAction?, repost: CardAction? = nil, quote: CardAction? = nil) {
        self.init(like: like, comment: comment, repost: repost, quote: quote) { EmptyView() }
    }
}

/// The "⋯" menu at the end of a `CardActionRow` (a post's Delete or Report, a comment's items), quiet as the row's other actions are,
/// read as `label`; `size` keeps it no taller than the actions beside it.
struct CardActionMenu<Items: View>: View {
    let label: any AppText
    var size: CGFloat = 44
    @ViewBuilder let items: Items

    var body: some View {
        Menu {
            items
        } label: {
            AppIconLabel(.more, size: size)
        }
        .tint(.secondary)
        .accessibilityLabel(Text(label))
    }
}

/// A count on a subject's page that opens its list (who liked it, the quotes): what a tap does ("Show likes") and the tap.
struct CountTap {
    let label: any AppText
    let action: () -> Void
}

/// One action in a `CardActionRow`, as the shared `CardAction`: `icon`, then `text` (a comment's "Reply") or `count`'s number, which is
/// nil at zero so the icon stands alone. It reads as its name and its count ("Like, 3 likes"), selected once `given`. With `action` it is a
/// button; without, it only informs (the like count on the viewer's own activity). With `countTap` (a subject's page) the number is a
/// button of its own, which opens its list, and the icon alone acts. `given` fills the icon and tints it and its number in the like colour
/// (a given like or repost); everything else stays secondary, never the accent.
struct CardAction: View {
    let icon: AppIcon
    let count: CardCount?
    let label: any AppText
    var given = false
    var countTap: CountTap?
    var text: (any AppText)?
    let action: (() -> Void)?

    /// Around each action, so it is a comfortable touch target while the row stays quiet.
    static let inset: CGFloat = 8

    /// A Like, as the shared `LikeAction`: a button while `toggle` is given (someone else's), its count alone without (the viewer's own),
    /// filled in the like colour once `liked`.
    static func like(
        count: CardCount?, label: any AppText, liked: Bool, countTap: CountTap? = nil, toggle: (() -> Void)?
    ) -> CardAction {
        CardAction(icon: .like, count: count, label: label, given: liked, countTap: countTap, action: toggle)
    }

    var body: some View {
        if let countTap, let count {
            HStack(spacing: 0) {
                acting(symbol.padding(.leading, Self.inset).padding(.trailing, 3).padding(.vertical, 8))
                Button(action: countTap.action) {
                    number(count).padding(.leading, 3).padding(.trailing, Self.inset).padding(.vertical, 8).contentShape(Rectangle())
                }
                .buttonStyle(.borderless)
                .accessibilityLabel(Text(count.spoken))
                .accessibilityHint(Text(countTap.label))
            }
        } else {
            acting(
                HStack(spacing: 6) {
                    symbol
                    if let text {
                        Text(text).font(.subheadline.weight(.medium)).likeTint(given)
                    } else if let count {
                        number(count)
                    }
                }
                .padding(.horizontal, Self.inset)
                .padding(.vertical, 8)
            )
        }
    }

    /// `face` as one control: a button when there's an `action`, read as the action's name and count.
    @ViewBuilder private func acting(_ face: some View) -> some View {
        if let action {
            Button(action: action) { face.contentShape(Rectangle()) }
                .buttonStyle(.borderless)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(named)
                .accessibilityAddTraits(given ? [.isButton, .isSelected] : .isButton)
        } else {
            face
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(count.map { Text($0.spoken) } ?? Text(label))
        }
    }

    /// "Like, 3 likes": the action's name, then its count when it has one.
    private var named: Text {
        guard let count, text == nil else { return Text(label) }
        return Text(label) + Text(verbatim: ", ") + Text(count.spoken)
    }

    // At the body size, so it grows with the count at a larger text size.
    private var symbol: some View {
        Image(icon, filled: given).font(.body).likeTint(given)
    }

    private func number(_ count: CardCount) -> some View {
        Text(count.value).font(.subheadline.weight(.medium)).monospacedDigit().likeTint(given)
    }
}
