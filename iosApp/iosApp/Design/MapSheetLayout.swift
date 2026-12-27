import SwiftUI

/// Where a phone map page's sheet rests (`MapSheetLayout`): low with only its top showing above the tab bar, over half the screen
/// (where it opens), or up to the bars over the whole map.
enum MapSheetDetent: CaseIterable {
    case peek, middle, full

    /// How tall the sheet stands at this detent, from the screen's bottom, on a screen [height] points tall whose bars take [top] and
    /// [bottom] of it; [peek] is what shows at the lowest, the sheet's head when it has one. [lead] is how far a place page's lead card
    /// reaches below the sheet's top, head included (ui/card-pages): the middle detent then shows it and the top of what follows, between
    /// the lowest detent and three quarters of the screen, so the map keeps a quarter (nearly half on a screen under 500 points, a phone held sideways); without one it's half the screen.
    func height(in height: CGFloat, top: CGFloat, bottom: CGFloat, peek: CGFloat = MapSheetStyle.peek, lead: CGFloat? = nil) -> CGFloat {
        switch self {
        case .peek: peek + bottom
        case .middle:
            if let lead {
                min(max(lead + MapSheetStyle.leadGap, peek + bottom), height * (1 - MapSheetStyle.mapShare(height: height)))
            } else {
                height * MapSheetStyle.middleShare
            }
        case .full: height - top
        }
    }
}

/// The sheet drawn as the system's own sheet is, measured from a `UISheetPresentationController` sheet at an undimmed detent: the top
/// corners' continuous radius, the edge shadow (iOS 18 draws a thin one, iOS 26 none), and the background a presented sheet resolves
/// `systemBackground` to, the elevated level's (white in light, a lifted grey in dark rather than black).
enum MapSheetStyle {
    static let peek: CGFloat = 96
    /// How far below the sheet's top edge the grabber sits over a head, in the top margin the head leaves for it.
    static let headGrabberTop: CGFloat = 8
    /// How much of the screen's height the sheet takes where it opens, when nothing in it is marked `mapSheetLead()`.
    static let middleShare: CGFloat = 0.5
    /// How much of what follows a lead card the middle detent shows: the list's gap and the next card's top edge, which says there is more.
    static let leadGap: CGFloat = 60
    /// The least share of the screen the map keeps above a middle sheet sized to its lead card.
    static let minMapShare: CGFloat = 0.25
    /// The share the map keeps on a short screen (a phone held sideways, under `shortScreen` points), where a quarter would leave only a
    /// strip under the bars.
    static let shortMapShare: CGFloat = 0.45
    static let shortScreen: CGFloat = 500

    /// The least share of a screen [height] points tall the map keeps above the middle detent.
    static func mapShare(height: CGFloat) -> CGFloat { height < shortScreen ? shortMapShare : minMapShare }
    /// How far past the list's top a pull goes before the sheet follows it down.
    static let pullSlack: CGFloat = 4
    static var cornerRadius: CGFloat {
        if #available(iOS 26, *) { 38 } else { 10 }
    }
    static var shape: UnevenRoundedRectangle {
        UnevenRoundedRectangle(topLeadingRadius: cornerRadius, topTrailingRadius: cornerRadius, style: .continuous)
    }
    static let background = Color(
        uiColor: UIColor { traits in
            UIColor.systemBackground.resolvedColor(with: traits.modifyingTraits { $0.userInterfaceLevel = .elevated })
        })
    /// A place page's sheet (ui/card-pages): the page's own grouped background, not the elevated level's, whose dark grey is the cards'
    /// own, so the cards in its list read apart from it as on any grouped page.
    static let groupedBackground = Color(uiColor: .systemGroupedBackground)
    /// The system sheet's shadow: none on iOS 26; on iOS 18 a 2-point one in black at 10% in light and 24% in dark.
    static let shadow = Color(
        uiColor: UIColor { traits in
            if #available(iOS 26, *) { return .clear }
            return UIColor.black.withAlphaComponent(traits.userInterfaceStyle == .dark ? 0.24 : 0.1)
        })
    static let shadowRadius: CGFloat = 2
}

/// The bar that says a sheet can be dragged, in the system's size.
struct SheetGrabber: View {
    var color: Color?

    var body: some View {
        Capsule().fill(color ?? Color(.tertiaryLabel)).frame(width: 36, height: 5)
    }
}

/// A phone map page laid out as Apple Maps' is: the map filling the page and the list in a sheet over it, which drags between its
/// detents (`MapSheetDetent`) by its grabber or its content. Below the top detent a drag on the list moves the sheet and the list stays
/// put; at the top the list scrolls, and a pull down from the list's top brings the sheet down. The map and the sheet run on under the
/// bars, the list's last rows scrolling up from under the tab bar. [map] is told how much of its top the bars cover and of its bottom the
/// sheet where it opens, to frame what it shows between them.
///
/// A place page (ui/card-pages) gives the sheet a [head], its place sign as a board: drawn at the sheet's top, the grabber in its top
/// margin (in [grabberColor] when given), staying put while the list scrolls under it, and setting the lowest detent to its own height, so
/// the sign alone shows there. Its first card, marked `mapSheetLead()`, sizes the middle detent to the sign and that card. Its sheet takes
/// the grouped background, so its list's cards read as cards.
///
/// Explore's (places/explore) asks for three things more: what floats over the map's top, which a full sheet stops under
/// ([floatingTop]); the grouped background with no head ([grouped]); and the map told where the sheet rests now, not only where it
/// opened, a full one counting as a middle one ([followsRest]). While something takes its place it slides away ([away]), keeping its
/// list where it was.
struct MapSheetLayout<Map: View, Sheet: View, Head: View>: View {
    @Binding var detent: MapSheetDetent
    let map: (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map
    let sheet: Sheet
    let head: Head?
    var grabberColor: Color?
    var floatingTop: CGFloat = 0
    var grouped = false
    var followsRest = false
    var away = false

    /// The head's height once measured, which the lowest detent shows.
    @State private var headHeight: CGFloat = 0
    /// How far the lead card's bottom is below the body's top, measured while the list is at its top; 0 until it's laid out.
    @State private var leadBottom: CGFloat = 0
    /// Where the sheet's body (under the head) starts on screen, which the lead card's place is measured from.
    @State private var bodyTop: CGFloat = 0

    /// How far the current drag has moved the sheet up (negative) or down.
    @State private var dragged: CGFloat = 0
    /// Whether this drag moves the sheet, decided when it starts.
    @State private var moving: Bool?
    /// Whether the list is scrolled to its top.
    @State private var listAtTop = true

    var body: some View {
        // The bars' heights from the safe area's frame within the whole screen's, which the search field under the bar is part of.
        GeometryReader { safe in
            GeometryReader { geometry in
                let safeFrame = safe.frame(in: .global)
                let screen = geometry.frame(in: .global)
                let height = geometry.size.height
                let top = max(safeFrame.minY - screen.minY, 0) + floatingTop
                let bottom = max(screen.maxY - safeFrame.maxY, 0)
                let peek = head != nil && headHeight > 0 ? headHeight : MapSheetStyle.peek
                let lead = head != nil && leadBottom > 0 ? headHeight + leadBottom : nil
                let detentHeight = { (detent: MapSheetDetent) in
                    detent.height(in: height, top: top, bottom: bottom, peek: peek, lead: lead)
                }
                let shown = min(max(detentHeight(detent) - dragged, detentHeight(.peek)), detentHeight(.full))
                ZStack(alignment: .bottom) {
                    map(top, detentHeight(followsRest && detent == .peek ? .peek : .middle))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    VStack(spacing: 0) {
                        if let head {
                            // The head under the grabber, which sits in its top margin.
                            head
                                .onGeometryChange(for: CGFloat.self) {
                                    $0.size.height
                                } action: {
                                    headHeight = $0
                                }
                                .overlay(alignment: .top) { grabber.padding(.top, MapSheetStyle.headGrabberTop - 6) }
                        } else {
                            grabber
                        }
                        // The sheet's own background shows through a list in it, as in a system sheet.
                        sheet
                            .onGeometryChange(for: CGFloat.self) {
                                $0.frame(in: .global).minY
                            } action: {
                                bodyTop = $0
                            }
                            .environment(
                                \.mapSheetLead,
                                MapSheetLeadMeasure(
                                    leadBottom: $leadBottom, bodyTop: $bodyTop, dragged: $dragged, moving: $moving, listAtTop: $listAtTop)
                            )
                            .scrollContentBackground(.hidden)
                            .scrollDisabled(detent != .full || moving == true)
                            .onScrollGeometryChange(for: Bool.self) { scroll in
                                scroll.contentOffset.y <= -scroll.contentInsets.top + MapSheetStyle.pullSlack
                            } action: { _, atTop in
                                listAtTop = atTop
                            }
                    }
                    .frame(height: max(shown, 0), alignment: .top)
                    .frame(maxWidth: .infinity)
                    // The content clipped to the rounded top, the background left whole to run on under the tab bar.
                    .clipShape(MapSheetStyle.shape)
                    .mapSheetBackground(head == nil && !grouped ? MapSheetStyle.background : MapSheetStyle.groupedBackground)
                    .offset(y: away ? shown + bottom : 0)
                    .stripMotion(away)
                    .accessibilityHidden(away)
                    .simultaneousGesture(drag(detentHeight))
                }
            }
            // The whole screen, so the map shows under the bars and the list scrolls on under the tab bar, which still insets its end.
            .ignoresSafeArea(.container)
        }
    }

    private var grabber: some View {
        SheetGrabber(color: grabberColor)
            .padding(.vertical, 6)
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
            .accessibilityElement()
            .accessibilityLabel(Text(.mapSheetHandle))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { cycle() }
    }

    private func drag(_ detentHeight: @escaping (MapSheetDetent) -> CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 8, coordinateSpace: .global)
            .onChanged { value in
                if moving == nil {
                    let vertical = abs(value.translation.height) > abs(value.translation.width)
                    // At the top detent the list scrolls; only a pull down from its top moves the sheet.
                    moving = vertical && (detent != .full || (listAtTop && value.translation.height > 0))
                }
                if moving == true { dragged = value.translation.height }
            }
            .onEnded { value in
                defer { moving = nil }
                guard moving == true else { return }
                let landing = detentHeight(detent) - value.predictedEndTranslation.height
                let next = MapSheetDetent.allCases.min { abs(detentHeight($0) - landing) < abs(detentHeight($1) - landing) }
                withMotion(.snappy) {
                    detent = next ?? detent
                    dragged = 0
                }
            }
    }

    /// The grabber's action for VoiceOver: up a detent, and from the top back to the bottom.
    private func cycle() {
        withMotion(.snappy) {
            detent =
                switch detent {
                case .peek: .middle
                case .middle: .full
                case .full: .peek
                }
        }
    }
}

extension MapSheetLayout {
    /// A sheet headed by [head] (a place page's sign), its grabber in [grabberColor].
    init(
        detent: Binding<MapSheetDetent>, grabberColor: Color?,
        @ViewBuilder map: @escaping (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map,
        @ViewBuilder sheet: () -> Sheet, @ViewBuilder head: () -> Head
    ) {
        self.init(detent: detent, map: map, sheet: sheet(), head: head(), grabberColor: grabberColor)
    }
}

extension MapSheetLayout where Head == EmptyView {
    /// Explore's sheet: under what floats over the map's top, on the grouped background, the map following where it rests.
    init(
        detent: Binding<MapSheetDetent>, under floatingTop: CGFloat, away: Bool,
        @ViewBuilder map: @escaping (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map, @ViewBuilder sheet: () -> Sheet
    ) {
        self.init(
            detent: detent, map: map, sheet: sheet(), head: nil, grabberColor: nil, floatingTop: floatingTop, grouped: true,
            followsRest: true, away: away)
    }

    /// A sheet with no head (a list over the map).
    init(
        detent: Binding<MapSheetDetent>, @ViewBuilder map: @escaping (_ coveredTop: CGFloat, _ coveredBottom: CGFloat) -> Map,
        @ViewBuilder sheet: () -> Sheet
    ) {
        self.init(detent: detent, map: map, sheet: sheet(), head: nil, grabberColor: nil)
    }
}

extension EnvironmentValues {
    /// Told where a `MapSheetLayout`'s lead card lies on screen; nil outside a map sheet (a wide window's pane).
    @Entry var mapSheetLead: MapSheetLeadMeasure?
}

/// Measures a lead card for the `MapSheetLayout` holding it, on that layout's own state. Bindings rather than a closure, which SwiftUI
/// can't compare, so it would update every reader each time the layout does.
struct MapSheetLeadMeasure {
    @Binding var leadBottom: CGFloat
    @Binding var bodyTop: CGFloat
    @Binding var dragged: CGFloat
    @Binding var moving: Bool?
    @Binding var listAtTop: Bool

    /// Takes the frame of one of the lead's rows on screen: the lowest of them below the body's top, measured while the sheet rests and its
    /// list is at its top. Scrolled, the middle keeps the height its top gave.
    func report(_ frame: CGRect) {
        let top = frame.minY - bodyTop
        if listAtTop && moving == nil && dragged == 0 && top >= 0 {
            leadBottom = max(leadBottom, frame.maxY - bodyTop)
        }
    }
}

/// Reports a lead card's frame in its map sheet's body to the `MapSheetLayout` holding it; on a `Section`, each of its rows'.
private struct MapSheetLead: ViewModifier {
    @Environment(\.mapSheetLead) private var measure

    func body(content: Content) -> some View {
        if let measure {
            content.onGeometryChange(for: CGRect.self) {
                // On screen: a List row is hosted apart from the view tree, where neither a named space nor the scroll view's is found.
                $0.frame(in: .global)
            } action: {
                measure.report($0)
            }
        } else {
            content
        }
    }
}

extension View {
    /// Marks a place page's first card in a `MapSheetLayout`'s sheet, so the middle detent shows the sign and this card (ui/card-pages).
    /// Outside a map sheet it does nothing.
    func mapSheetLead() -> some View { modifier(MapSheetLead()) }

    /// `mapSheetLead()` unless [other], when another card leads.
    @ViewBuilder func leadUnless(_ other: Bool) -> some View {
        if other { self } else { mapSheetLead() }
    }
}

extension View {
    /// The ground of a sheet over a map: `color` in the sheet's shape with its shadow, running on under the tab bar.
    func mapSheetBackground(_ color: Color) -> some View {
        background {
            MapSheetStyle.shape
                .fill(color)
                .shadow(color: MapSheetStyle.shadow, radius: MapSheetStyle.shadowRadius)
                .ignoresSafeArea(edges: .bottom)
        }
    }
}
