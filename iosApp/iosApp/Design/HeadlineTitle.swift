import SwiftUI

/// When a page's headline has scrolled away (ui/card-pages): the rule `pageTitle(titleShown:)` follows on a page that shows its own name
/// at the top of its scrolling content. A page whose name stays on screen (a place sign at a map sheet's head) needs none: its bar
/// stays untitled.
enum HeadlineTitle {
    /// Whether the headline, reaching [headlineBottom] points down the content, is wholly above the content's visible top: the scroll
    /// view's [offset] (`contentOffset.y`, `-topInset` at rest) past its [topInset] (the bar's). A headline partly under the bar still
    /// counts as on screen, so the bar never shows the name beside it.
    static func gone(headlineBottom: CGFloat, offset: CGFloat, topInset: CGFloat) -> Bool {
        headlineBottom > 0 && offset + topInset >= headlineBottom
    }

}

extension View {
    /// Keeps [gone] true while the headline, reaching [headlineBottom] points down this scroll view's content, is scrolled out of view
    /// (`HeadlineTitle.gone`), for the page's `pageTitle(titleShown:)`.
    func headlineTitle(_ gone: Binding<Bool>, headlineBottom: CGFloat) -> some View {
        onScrollGeometryChange(for: Bool.self) { scroll in
            HeadlineTitle.gone(headlineBottom: headlineBottom, offset: scroll.contentOffset.y, topInset: scroll.contentInsets.top)
        } action: { _, now in
            gone.wrappedValue = now
        }
    }

    /// Tells [placed] where this view ends on screen, whenever it moves: a page's headline or header, for `ListHeadline`.
    func reportsBottom(_ placed: @escaping (CGFloat) -> Void) -> some View {
        onGeometryChange(for: CGFloat.self) {
            $0.frame(in: .global).maxY
        } action: {
            placed($0)
        }
    }

    /// On a list whose headline is in a row: keeps [gone] true while the headline is scrolled out of view, as `headlineTitle` does,
    /// from where [headline] says it ends in the content.
    func listHeadlineTitle(_ gone: Binding<Bool>, _ headline: ListHeadline) -> some View {
        onGeometryChange(for: CGFloat.self) { proxy in
            // A list starts under its bar, with the bar's height still in its insets; one that ignores the safe area starts at the top.
            max(proxy.frame(in: .global).minY, proxy.safeAreaInsets.top)
        } action: { now in
            headline.barBottom = now
        }
        .onScrollGeometryChange(for: CGFloat.self) { scroll in
            scroll.contentOffset.y + scroll.contentInsets.top
        } action: { _, now in
            headline.scrolled = now
        }
        .headlineTitle(gone, headlineBottom: headline.bottom)
    }
}

/// Where a headline in a list's row ends in the list's content, for `listHeadlineTitle`: a list doesn't give a row's place in its
/// content, so the row reports where it is on screen (`placed`), which, with how far the list has scrolled and where its bar ends,
/// gives the headline's bottom in the content.
@Observable final class ListHeadline {
    /// The headline's bottom in the content, once it and the bar have been placed; 0 before. Never less than a point after: a row a jump
    /// scrolls away may say where it is before the list says how far it scrolled, which would put its bottom above the content.
    var bottom: CGFloat {
        guard let placed, barBottom > 0 else { return 0 }
        return max(1, placed.maxY - barBottom + placed.scrolled)
    }

    /// Where it ends on screen now, wherever the list has scrolled since it was placed; nil before.
    var maxY: CGFloat? { placed.map { $0.maxY + $0.scrolled - scrolled } }

    /// Where the list's bar ends on screen, and how far the list has scrolled, as it last said.
    var barBottom: CGFloat = 0
    var scrolled: CGFloat = 0
    /// Where the headline last ended on screen, and how far the list had scrolled then.
    private var placed: (maxY: CGFloat, scrolled: CGFloat)?

    /// The headline's bottom is at [maxY] on screen.
    func placed(maxY: CGFloat) {
        placed = (maxY, scrolled)
    }
}
