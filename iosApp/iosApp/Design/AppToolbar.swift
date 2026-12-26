import SwiftUI

extension View {
    /// A bar's items, as `.toolbar` places them, on the system's shared glass where it is live (`\.liveGlass`) and on none where it
    /// isn't. Snapshots turn it off: the glass blurs a backdrop the render server captures apart from the draw, so the capsule behind a
    /// bar's button came out a few levels apart from run to run, a whole capsule now and then (dev/ios-snapshot-tests). Every bar item
    /// goes through this, never `.toolbar` itself.
    ///
    /// `onSky` puts them straight on a violet bar (ui/phone-sky), where the glass turns a lilac their white icons don't read on.
    func appToolbar(onSky: Bool = false, @ToolbarContentBuilder _ content: () -> some ToolbarContent) -> some View {
        modifier(AppToolbar(items: content(), onSky: onSky))
    }
}

private struct AppToolbar<Items: ToolbarContent>: ViewModifier {
    let items: Items
    let onSky: Bool
    @Environment(\.liveGlass) private var liveGlass

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.toolbar { items.sharedBackgroundVisibility(liveGlass && !onSky ? .automatic : .hidden) }
        } else {
            content.toolbar { items }
        }
    }
}
