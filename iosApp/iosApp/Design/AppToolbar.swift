import SwiftUI

extension View {
    /// A bar's items, as `.toolbar` places them, on the system's shared glass where it is live (`\.liveGlass`) and on none where it
    /// isn't. Snapshots turn it off: the glass blurs a backdrop the render server captures apart from the draw, so the capsule behind a
    /// bar's button came out a few levels apart from run to run, a whole capsule now and then (dev/ios-snapshot-tests). Every bar item
    /// goes through this, never `.toolbar` itself.
    func appToolbar(@ToolbarContentBuilder _ content: () -> some ToolbarContent) -> some View {
        modifier(AppToolbar(items: content()))
    }
}

private struct AppToolbar<Items: ToolbarContent>: ViewModifier {
    let items: Items
    @Environment(\.liveGlass) private var liveGlass

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.toolbar { items.sharedBackgroundVisibility(liveGlass ? .automatic : .hidden) }
        } else {
            content.toolbar { items }
        }
    }
}
