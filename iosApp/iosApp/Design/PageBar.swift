import SwiftUI

extension View {
    /// The page's title (ui/ios-design-system): in the stack's own bar when the page is its stack's destination, and in a header at the
    /// top of its column (`PageBar`) when it is drawn beside another screen, under a bar that isn't its own (`\.inPane`). A page's
    /// navigation title never shows in a column: the bar over both columns keeps the title of the screen it belongs to (the roadmap's
    /// phase 4 probes, settings pages). A native page sets this in place of `.navigationTitle`.
    ///
    /// `subtitle` is a second, smaller line under the title, such as whose list the page is: the system's navigation subtitle on iOS 26,
    /// a two-line title before it, and a second line in a column header. Nil draws the title alone.
    ///
    /// `back` is the page's own way back, as the shared top bar's `onBack` is, for a page that can be opened deeper than the column's
    /// first (`\.paneRoot`): its header shows a back button for it there. A page that is only ever a column's first page needs none.
    /// `canGoBack` false, as for a running leave, shows no back button anywhere: neither the header's nor, alone, the stack's, whose
    /// edge swipe goes with it.
    func pageTitle(
        _ title: Text, subtitle: Text? = nil, back: (() -> Void)? = nil, canGoBack: Bool = true, titleShown: Bool = true
    ) -> some View {
        modifier(
            PageTitle(
                title: title, subtitle: subtitle, back: canGoBack ? back : nil, canGoBack: canGoBack, actions: nil, titleShown: titleShown))
    }

    /// The page's title with its `actions` (such as Add, or a menu) at the trailing end of the stack's bar alone, and of its header
    /// in a column.
    ///
    /// `titleShown` false leaves the bar's title empty for a page whose own headline names it (a place page's sign, ui/card-pages): the
    /// bar's title is removed, while the navigation title stays set for VoiceOver, the back button's menu and the app switcher, as the
    /// shared bar's `titleShown` keeps it as the pane title. It may change as the page scrolls (`headlineTitle`).
    ///
    /// `onSky` for a tab's first page under the sky (ui/phone-sky), whose title is a heading in the scene: the bar's is inline.
    func pageTitle(
        _ title: Text, subtitle: Text? = nil, back: (() -> Void)? = nil, canGoBack: Bool = true, titleShown: Bool = true,
        onSky: Bool = false, @ViewBuilder actions: () -> some View
    ) -> some View {
        modifier(
            PageTitle(
                title: title, subtitle: subtitle, back: canGoBack ? back : nil, canGoBack: canGoBack, actions: AnyView(actions()),
                titleShown: titleShown, onSky: onSky))
    }
}

private struct PageTitle: ViewModifier {
    let title: Text
    let subtitle: Text?
    let back: (() -> Void)?
    let canGoBack: Bool
    let actions: AnyView?
    var titleShown = true
    var onSky = false
    @Environment(\.inPane) private var inPane
    @Environment(\.paneRoot) private var paneRoot
    @Environment(\.tabRoot) private var tabRoot

    func body(content: Content) -> some View {
        if inPane {
            // The first page of its column has no back button: the screen beside it is where to go back to, and it stays.
            content.pageBar { PageBar(title: title, subtitle: subtitle, back: paneRoot ? nil : back, actions: actions) }
        } else {
            content
                .navigationTitle(title)
                .pageSubtitle(subtitle, under: title)
                // A tab's first page has a large title, as iOS titles a tab's root and the shared page does: an inline one at a tab
                // root doesn't show on an iPad, whose tabs share the bar.
                .navigationBarTitleDisplayMode(tabRoot && !onSky ? .large : .inline)
                // The stack's back button pops the Kotlin stack itself; a page that can't go back hides it, and its edge swipe with it.
                .navigationBarBackButtonHidden(!canGoBack)
                // The title's place, left empty while the page's headline names it. Removing the bar's title, rather than covering it
                // with an empty principal item, comes back when the headline scrolls away: a principal item, once set, stays.
                .toolbar(removing: titleShown ? nil : .title)
                .appToolbar(onSky: onSky) {
                    if let actions {
                        ToolbarItemGroup(placement: .topBarTrailing) { actions }
                    }
                }
        }
    }
}

/// A page's title over its column, set as a navigation bar sets an inline title: centred, in the bar's weight, at least a bar's
/// height. The column's top safe area ends under the bar over both columns, so the header sits right beneath it.
/// A back button sits at its leading end and the page's actions at its trailing end, as a bar's do, and the title keeps clear of both.
struct PageBar: View {
    let title: Text
    var subtitle: Text?
    var back: (() -> Void)?
    var actions: AnyView?

    var body: some View {
        TitleLines(title: title, subtitle: subtitle)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
            // Clear of whatever is at either end, the same on both sides, so the title stays centred over the column.
            .padding(.horizontal, actions != nil ? 104 : back != nil ? 52 : 16)
            .frame(maxWidth: .infinity, minHeight: 44)
            .overlay(alignment: .leading) {
                if let back {
                    Button(action: back) {
                        Image(.chevronBack)
                            .font(.title3.weight(.semibold))
                            .frame(width: 44, height: 44)
                            .contentShape(Rectangle())
                    }
                    .accessibilityLabel(Text(.actionBack))
                    .padding(.leading, 4)
                }
            }
            .overlay(alignment: .trailing) {
                if let actions {
                    HStack(spacing: 4) { actions }.padding(.trailing, 8)
                }
            }
    }
}

/// A bar's title in its weight, with the subtitle under it, each on one line. As iOS 26's bar draws a navigation subtitle, a title with
/// one is a size smaller (the subheadline's, semibold) over the subtitle in the caption's size, secondary (the roadmap's phase 4 probes,
/// follow lists).
private struct TitleLines: View {
    let title: Text
    let subtitle: Text?

    var body: some View {
        VStack(spacing: 0) {
            if let subtitle {
                title.font(.subheadline.weight(.semibold)).lineLimit(1)
                subtitle.font(.caption).foregroundStyle(.secondary).lineLimit(1)
            } else {
                title.font(.headline).lineLimit(1)
            }
        }
    }
}

extension View {
    /// The page's subtitle under its title in the stack's bar: the system's own on iOS 26; before it, the bar's title drawn as two lines,
    /// with the navigation title kept for the back button and the app switcher. Nothing when there is no subtitle.
    @ViewBuilder fileprivate func pageSubtitle(_ subtitle: Text?, under title: Text) -> some View {
        if let subtitle {
            if #available(iOS 26.0, *) {
                navigationSubtitle(subtitle)
            } else {
                toolbar {
                    ToolbarItem(placement: .principal) {
                        TitleLines(title: title, subtitle: subtitle).accessibilityElement(children: .combine)
                    }
                }
            }
        } else {
            self
        }
    }

    /// Places `bar` over the top (or, given `.bottom`, under the bottom) of this view's scrolling content, which scrolls under it as it
    /// does under the system's bars: with the scroll edge effect on iOS 26, and over the bar material with a hairline between them
    /// before, as bars of those versions look. A page's title bar, a board's chips, a composer or controls fixed to the bottom.
    ///
    /// Over content with `selectable()` text, say so: on iOS 27 no text in a list under a `safeAreaBar` can be selected (seen on 27.1), so
    /// it takes the bar material there too.
    @ViewBuilder func pageBar(edge: VerticalEdge = .top, overSelectable: Bool = false, @ViewBuilder _ bar: () -> some View) -> some View {
        if #available(iOS 27.0, *), overSelectable {
            materialBar(edge: edge, bar)
        } else if #available(iOS 26.0, *) {
            safeAreaBar(edge: edge, spacing: 0, content: bar)
        } else {
            materialBar(edge: edge, bar)
        }
    }

    private func materialBar(edge: VerticalEdge, @ViewBuilder _ bar: () -> some View) -> some View {
        safeAreaInset(edge: edge, spacing: 0) {
            bar()
                .background { Rectangle().fill(.bar).ignoresSafeArea(edges: edge == .top ? [.top, .horizontal] : [.bottom, .horizontal]) }
                .overlay(alignment: edge == .top ? .bottom : .top) { Divider().ignoresSafeArea(edges: .horizontal) }
        }
    }
}

extension EnvironmentValues {
    /// Whether the screen is drawn in a column beside another, under a navigation bar that belongs to that one (`SettingsColumns`).
    @Entry var inPane = false

    /// Whether the screen is the first page in its column beside another (`HostRecord.paneRoot`), which has no back button: the screen
    /// beside it is where to go back to. Only read in a column.
    @Entry var paneRoot = true

    /// Whether the screen is the first page of a tab's stack, which titles itself large (`pageTitle`). The pages pushed over it don't
    /// see it: the stack's destinations take their environment from the stack, not from its root.
    @Entry var tabRoot = false
}
