import AppCommonApi
import SwiftUI

/// The wide layout's side pane (ui/window-layout, DESIGN.md "Wide windows"): a page lays one beside its content only when the size its
/// root is given has room, by Kotlin's `sidePaneFits`, the rule the shared UI's Expanded width follows (840 points wide and 500 tall, so
/// a phone on its side keeps one column however wide it is).
enum SidePane {
    /// The pane's usual width.
    nonisolated static let width: CGFloat = 400

    /// Whether a page of this size lays a side pane beside its content.
    nonisolated static func fits(_ size: CGSize) -> Bool {
        AppPackage.sidePaneFits(width: Double(size.width), height: Double(size.height))
    }

    /// Whether a page of this size, too short for a sheet, lists beside its map instead: a phone on its side.
    static func listFits(_ size: CGSize) -> Bool {
        AppPackage.sideListFits(width: Double(size.width), height: Double(size.height))
    }

    /// How wide that list is.
    static func listWidth(_ size: CGSize) -> CGFloat { CGFloat(AppPackage.sideListWidth(width: Double(size.width))) }
}

/// Reads the size the page is given and lays its content out for it: `wide` once a side pane fits (`SidePane.fits`).
struct SidePaneReader<Content: View>: View {
    @ViewBuilder let content: (_ wide: Bool) -> Content

    var body: some View {
        GeometryReader { geometry in content(SidePane.fits(geometry.size)) }
    }
}

/// A side pane of a fixed width and the page's main content beside it, divided by a hairline unless both are open pages, the pair centred in a wider window.
struct SidePaneStack<Pane: View, Main: View>: View {
    var paneWidth: CGFloat = SidePane.width
    /// Which side the pane stands on.
    var paneEdge: HorizontalEdge = .leading
    var divided = true
    @ViewBuilder let pane: () -> Pane
    @ViewBuilder let main: () -> Main

    var body: some View {
        HStack(spacing: 0) {
            if paneEdge == .leading {
                pane().frame(width: paneWidth)
                if divided { Divider() }
                main()
            } else {
                main()
                if divided { Divider() }
                pane().frame(width: paneWidth)
            }
        }
        .frame(maxWidth: .infinity)
    }
}

/// Starts a trailing column under a header that runs across its page (an activity's, a club's): at the header's foot, or at the page's top once the header has scrolled away; not drawn until the header is placed. Its own
/// modifier, so a scroll lays this alone out again.
struct UnderHeader: ViewModifier {
    let header: ListHeadline

    @State private var top: CGFloat = 0

    func body(content: Content) -> some View {
        content
            .padding(.top, max(0, (header.maxY ?? 0) - top))
            .frame(maxHeight: .infinity, alignment: .top)
            .opacity(header.maxY == nil ? 0 : 1)
            .onGeometryChange(for: CGFloat.self) {
                $0.frame(in: .global).minY
            } action: {
                top = $0
            }
    }
}
