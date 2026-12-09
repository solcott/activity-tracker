import SwiftUI

/// When a page's headline has scrolled away (ui/card-pages): the rule `pageTitle(titleShown:)` follows on a page that shows its own name
/// at the top of its scrolling content, as the shared bar follows `rememberHeadlineGone`. A page whose name stays on screen (a place
/// sign at a map sheet's head) needs none: its bar stays untitled.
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
}
