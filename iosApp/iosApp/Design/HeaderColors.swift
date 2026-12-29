import SwiftUI

/// The colours of the activity page's violet header (feed/activity-page-layout, DESIGN.md "Activity header"), as the shared `HeaderColors`:
/// white and muted white on the app's dusk, with the dark appearance's light violet marks, the same in light and dark.
nonisolated enum HeaderColors {
    /// The light dusk everywhere, since the bar on it is drawn dark and would take the dark one.
    @MainActor static let ground = Color(UIColor(resource: .shellDusk).resolvedColor(with: UITraitCollection(userInterfaceStyle: .light)))
    static let ink = Color.white
    static let mutedOpacity = 0.8
    static let badgeOpacity = 0.16
    static let muted = Color.white.opacity(mutedOpacity)
    static let badge = Color.white.opacity(badgeOpacity)
}

extension View {
    /// Draws this view on the violet header: `.primary` white, `.secondary` muted white and the system's colours their dark ones. The caller
    /// paints the dusk outside it.
    func onHeader() -> some View {
        foregroundStyle(HeaderColors.ink, HeaderColors.muted)
            .tint(Color(.accent))
            .environment(\.colorScheme, .dark)
            .environment(\.onHeader, true)
    }

    /// Puts what belongs to the page, such as a map on its basemap, back in the page's own `scheme` inside the header.
    func offHeader(_ scheme: ColorScheme) -> some View {
        foregroundStyle(Color(.label), Color(.secondaryLabel))
            .environment(\.onHeader, false)
            .environment(\.colorScheme, scheme)
    }

    /// The page's own ground with the header's violet behind the bar and behind a pull while `header` is under the bar (`shows`).
    func headerBehind(_ header: ListHeadline, shows: Bool) -> some View {
        scrollContentBackground(.hidden)
            .background {
                ZStack {
                    Color(.systemBackground)
                    if shows { HeaderBehind(header: header) }
                }
                .ignoresSafeArea()
            }
    }

    /// The page's bar as the header's while the header is under it (`shows`): dusk, with everything on it and the status bar white; the
    /// system's own after.
    func headerBar(shows: Bool) -> some View {
        toolbarBackground(shows ? AnyShapeStyle(HeaderColors.ground) : AnyShapeStyle(.bar), for: .navigationBar)
            .toolbarBackgroundVisibility(shows ? .visible : .automatic, for: .navigationBar)
            .toolbarColorScheme(shows ? .dark : nil, for: .navigationBar)
    }
}

/// `.secondary`, or on the violet header its muted white, where `.secondary` would be the system's dark grey.
nonisolated struct MutedStyle: ShapeStyle {
    func resolve(in environment: EnvironmentValues) -> AnyShapeStyle {
        environment.onHeader ? AnyShapeStyle(HeaderColors.muted) : AnyShapeStyle(.secondary)
    }
}

nonisolated extension ShapeStyle where Self == MutedStyle {
    static var muted: MutedStyle { MutedStyle() }
}

nonisolated extension EnvironmentValues {
    /// Whether a view is drawn on the violet header.
    @Entry var onHeader = false
}

/// The violet from the screen's top to a little above the header's foot, both measured on screen. Its own view, so a scroll redraws this
/// alone.
private struct HeaderBehind: View {
    let header: ListHeadline
    @State private var top: CGFloat = 0

    var body: some View {
        HeaderColors.ground
            .frame(height: max(0, (header.maxY ?? 0) - top - 1))
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .onGeometryChange(for: CGFloat.self) {
                $0.frame(in: .global).minY
            } action: {
                top = $0
            }
    }
}
