import SwiftUI

/// The colours of the activity page's violet header (feed/activity-page-layout, DESIGN.md "Activity header"), as the shared `HeaderColors`:
/// white and muted white on the app's dusk, with the dark appearance's light violet marks, the same in light and dark.
nonisolated enum HeaderColors {
    /// The light dusk everywhere, since the bar on it is drawn dark and would take the dark one.
    @MainActor static let ground = Color(UIColor(resource: .shellDusk).resolvedColor(with: UITraitCollection(userInterfaceStyle: .light)))
    static let ink = Color.white
    /// The podium's gold on dusk (DESIGN.md "Winner's band"): the winner's figure, crown and "You" tag, and every medallion's fill, the
    /// same in light and dark; `onGold` is what is written on it.
    @MainActor static let gold = Color(.podiumGold)
    @MainActor static let onGold = Color(.onPodiumGold)
    static let mutedOpacity = 0.8
    static let badgeOpacity = 0.16
    static let muted = Color.white.opacity(mutedOpacity)
    static let badge = Color.white.opacity(badgeOpacity)

    /// The header's black-violet, for what darkens a photo: behind a button on it (`overPhoto`) and behind a portrait's words (`shade`,
    /// DESIGN.md "Profile portrait"), as the shared `OverPhoto` and `PortraitShade`.
    static let blackViolet = Color(red: 0.09, green: 0.06, blue: 0.16)
    static let overPhotoOpacity = 0.66
    static let shadeOpacity = 0.8
    static let overPhoto = blackViolet.opacity(overPhotoOpacity)
    static let shade = blackViolet.opacity(shadeOpacity)
    /// The initial standing on dusk where a portrait has no photo, as the shared `PortraitLetter`: decoration only.
    static let letter = Color(red: 0x4A / 255, green: 0x3A / 255, blue: 0x78 / 255)
}

extension View {
    /// Draws this view on a header: `.primary` white, `.secondary` muted white and the system's colours their dark ones. The caller paints
    /// the ground outside it. Its marks and buttons are the app's light violet on the activity's dusk, and white, a filled button's label in
    /// the ground's own colour, on any other `ground` (a club's), where violet reads as neither the app nor the club.
    func onHeader(ground: Color? = nil) -> some View {
        modifier(OnHeader(ground: ground))
    }

    /// Puts what belongs to the page, such as a map on its basemap, back in the page's own `scheme` inside the header.
    func offHeader(_ scheme: ColorScheme) -> some View {
        foregroundStyle(Color(.label), Color(.secondaryLabel))
            .environment(\.onHeader, false)
            .environment(\.headerGround, nil)
            .environment(\.colorScheme, scheme)
    }

    /// The page's own ground with the header's `color` behind the bar and behind a pull while `header` is under the bar (`shows`), and
    /// `picture` over that from the screen's top (a club's cover).
    func headerBehind(
        _ header: ListHeadline, shows: Bool, ground color: Color = HeaderColors.ground,
        @ViewBuilder picture: () -> some View = { EmptyView() }
    ) -> some View {
        scrollContentBackground(.hidden)
            .background {
                ZStack(alignment: .top) {
                    Color(.systemBackground)
                    if shows {
                        HeaderBehind(header: header, ground: color)
                        picture()
                    }
                }
                .ignoresSafeArea()
            }
    }

    /// The page's bar as the header's while the header is under it (`shows`): its `ground`, dusk unless given, with everything on it and the
    /// status bar white; the system's own after. `clear` leaves the ground out while a picture is under the bar.
    func headerBar(shows: Bool, ground: Color = HeaderColors.ground, clear: Bool = false) -> some View {
        toolbarBackground(shows ? AnyShapeStyle(ground) : AnyShapeStyle(.bar), for: .navigationBar)
            .toolbarBackgroundVisibility(shows ? (clear ? .hidden : .visible) : .automatic, for: .navigationBar)
            .toolbarColorScheme(shows ? .dark : nil, for: .navigationBar)
    }
}

private struct OnHeader: ViewModifier {
    let ground: Color?
    @Environment(\.colorScheme) private var scheme

    func body(content: Content) -> some View {
        content
            .foregroundStyle(HeaderColors.ink, HeaderColors.muted)
            .tint(ground == nil ? Color(.accent) : HeaderColors.ink)
            .environment(\.colorScheme, .dark)
            .environment(\.onHeader, true)
            .environment(\.headerGround, ground)
            .environment(\.schemeUnderHeader, scheme)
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

    /// The ground of a header whose marks are white (a club's), which a filled button's label takes; nil on the violet one and off a header.
    @Entry var headerGround: Color?

    /// The page's own appearance, for what a header opens over it (a chip's sheet).
    @Entry var schemeUnderHeader: ColorScheme?
}

/// The violet from the screen's top to a little above the header's foot, both measured on screen. Its own view, so a scroll redraws this
/// alone.
private struct HeaderBehind: View {
    let header: ListHeadline
    let ground: Color
    @State private var top: CGFloat = 0

    var body: some View {
        ground
            .frame(height: max(0, (header.maxY ?? 0) - top - 1))
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .onGeometryChange(for: CGFloat.self) {
                $0.frame(in: .global).minY
            } action: {
                top = $0
            }
    }
}
