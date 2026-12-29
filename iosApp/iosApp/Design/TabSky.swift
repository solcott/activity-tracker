import SwiftUI
import UIKit

/// What a tab's sky remembers while its page lives (ui/phone-sky): where its foot is on screen, and the week's heights as last seen, so a
/// week that changed while the page was covered moves from what the athlete last saw. The page holds it, since a list drops a row, and the
/// row's own state with it, once it scrolls away.
@MainActor
@Observable final class TabSky {
    /// Where the sky's foot and the page's top are on screen; the violet runs from one up to the other, however far the list is pulled.
    fileprivate(set) var foot: CGFloat = 0
    fileprivate(set) var pageTop: CGFloat = 0
    fileprivate(set) var pageWidth: CGFloat = 0
    /// Where the scene's title ends, down from the top of the list's content, and whether it, or the name under the sky, has scrolled
    /// away, so the bar shows it instead.
    fileprivate(set) var titleBottom: CGFloat = 0
    var titleGone = false
    /// The heights the ranges draw, this week's and last week's.
    fileprivate(set) var thisWeek = DayShares.zero
    fileprivate(set) var lastWeek = DayShares.zero
    /// The day whose label shows.
    var day: Int?
    /// Counts the times today's peak grew, for its tap.
    fileprivate(set) var landings = 0
    private var clearing: Task<Void, Never>?

    /// Draws `week`: rising from the ground the first time, then from the heights last shown. Today's taller peak shows its label a moment.
    /// All at once when not `animated`.
    func show(_ week: WeekSummary, animated: Bool = true) {
        let days = SkyWeekTexts.shared.thisWeek(week: week)
        let now = DayShares(days: days.map { $0.toCome ? 0 : Double($0.share) })
        let before = thisWeek
        let last = DayShares(days: SkyWeekTexts.shared.lastWeek(week: week).map { Double($0.share) })
        guard now != before || last != lastWeek else { return }
        let first = before.days.isEmpty
        guard animated else {
            thisWeek = now
            lastWeek = last
            return
        }
        if first {
            thisWeek = DayShares(days: now.days.map { _ in 0 })
            lastWeek = DayShares(days: last.days.map { _ in 0 })
        }
        withMotion(first ? .timingCurve(0.05, 0.7, 0.1, 1, duration: 0.6) : .snappy(duration: 0.6)) {
            thisWeek = now
            lastWeek = last
        }
        if !first, let today = days.firstIndex(where: { $0.today }), now.days[today] > before.days[today] {
            landings += 1
            day = today
            clearDay(after: .seconds(2.5))
        }
    }

    /// The label stays a moment after the finger lifts.
    func clearDay(after wait: Duration = .seconds(1.5)) {
        clearing?.cancel()
        clearing = Task {
            try? await Task.sleep(for: wait)
            if !Task.isCancelled { withMotion(.easeOut(duration: 0.2)) { day = nil } }
        }
    }

    func keepDay() { clearing?.cancel() }
}

/// What a tab's page opens with (ui/phone-sky): its `title` as a heading, `head`, then the ranges down to the page, from edge to edge of
/// the screen though the list insets what it holds. The violet over it, under the bar and behind a pull, is the page's
/// (`tabSky(_:shows:)`). A grouped list shows it with `TabSkySection`, an open page with `TabSkyRow`.
struct TabSkyScene<Head: View, Ranges: View>: View {
    let sky: TabSky
    /// Nil where the page names itself under the sky, as You does.
    let title: Text?
    var height: CGFloat = 88
    /// How far the title and head keep from the scene's edges, where the scene is a row as wide as its list (an open page's).
    var inset: CGFloat = 0
    @ViewBuilder let head: () -> Head
    @ViewBuilder let ranges: () -> Ranges
    @State private var width: CGFloat = 0

    var body: some View {
        // The list insets both sides evenly, so half of what is left over is the way out to each edge.
        let bleed = width > 0 && sky.pageWidth > width ? (sky.pageWidth - width) / 2 : 0
        VStack(alignment: .leading, spacing: 0) {
            if let title {
                title.font(.largeTitle.bold())
                    .accessibilityAddTraits(.isHeader)
                    .padding(.bottom, 8)
                    .padding(.horizontal, inset)
                    .onGeometryChange(for: CGFloat.self) {
                        // The scene is the first thing in the list, so its title's height is its place in the content. A header says
                        // nothing reliable about where it is on screen once the list has taken it back.
                        $0.size.height
                    } action: {
                        sky.titleBottom = $0
                    }
            }
            head().padding(.horizontal, inset)
            ranges().frame(height: height).padding(.horizontal, -bleed)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .foregroundStyle(SkyColors.onSky)
        .textCase(nil)
        .onGeometryChange(for: CGRect.self) {
            $0.frame(in: .global)
        } action: {
            width = $0.width
            sky.foot = $0.maxY
        }
    }
}

extension TabSkyScene where Ranges == RidgeRanges {
    init(sky: TabSky, title: Text?, height: CGFloat = 88, @ViewBuilder head: @escaping () -> Head = { EmptyView() }) {
        self.init(sky: sky, title: title, height: height, head: head, ranges: { RidgeRanges() })
    }
}

/// The scene at the top of an inset grouped list: a section's header, since the list cuts a row to its card's rounded corners.
struct TabSkySection<Scene: View>: View {
    @ViewBuilder let scene: () -> Scene

    var body: some View {
        Section {
        } header: {
            // A header is otherwise read as one heading, without the week in it.
            scene().accessibilityElement(children: .contain).listRowInsets(EdgeInsets())
        }
        .listSectionSpacing(CardSpacing.gap)
    }
}

/// The scene at the top of an open page's list: a row across it, since a plain list pins a section's header; `scene` gets how far to keep
/// its words from the edges.
struct TabSkyRow<Scene: View>: View {
    @ViewBuilder let scene: (CGFloat) -> Scene
    @Environment(\.openEdges) private var edges

    var body: some View {
        scene(edges?.leading ?? PageRhythm.gutter)
            .accessibilityElement(children: .contain)
            .listRowInsets(EdgeInsets())
            .listRowSeparator(.hidden)
            .listRowBackground(Color.clear)
            .listSectionSeparator(.hidden)
    }
}

extension View {
    /// The violet behind a tab's first page and its bar, whose title, buttons and status bar are white on it, wherever the page is
    /// scrolled. Nothing when it doesn't show: a page pushed over the first keeps the system's bar.
    /// `ground` is the page's own under the scene.
    func tabSky(_ sky: TabSky, shows: Bool, ground: Color = Color(.systemGroupedBackground)) -> some View {
        modifier(TabSkyPage(sky: sky, shows: shows, ground: ground))
    }

    /// On the list a sky heads: the bar takes the page's title once the sky's own has scrolled away.
    func followsTabSky(_ sky: TabSky) -> some View {
        headlineTitle(Binding(get: { sky.titleGone }, set: { sky.titleGone = $0 }), headlineBottom: sky.titleBottom)
    }

    /// The stack's bar on the sky: violet, with everything on it white.
    func skyBar() -> some View { modifier(SkyBar()) }
}

private struct TabSkyPage: ViewModifier {
    let sky: TabSky
    let shows: Bool
    let ground: Color

    func body(content: Content) -> some View {
        if shows {
            content
                .scrollContentBackground(.hidden)
                .background {
                    ZStack(alignment: .top) {
                        ground
                        SkyBehind(sky: sky)
                    }
                    .ignoresSafeArea()
                }
                .onGeometryChange(for: CGRect.self) {
                    let frame = $0.frame(in: .global)
                    return CGRect(x: 0, y: frame.minY - $0.safeAreaInsets.top, width: frame.width, height: 0)
                } action: {
                    sky.pageWidth = $0.width
                    sky.pageTop = $0.minY
                }
                .skyBar()
        } else {
            content
        }
    }
}

private struct SkyBar: ViewModifier {
    @Environment(\.colorScheme) private var scheme

    func body(content: Content) -> some View {
        // The bar is drawn dark for its white title and status bar, which would also pick the sky's dark colour in light mode.
        let sky = UIColor(resource: .skyGround).resolvedColor(with: UITraitCollection(userInterfaceStyle: scheme == .dark ? .dark : .light))
        content
            .toolbarBackground(Color(sky), for: .navigationBar)
            .toolbarBackgroundVisibility(.visible, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
    }
}

/// The violet from the screen's top to a little above the sky's foot, where the scene's own ranges take over. Its own view, so a scroll
/// redraws this alone.
private struct SkyBehind: View {
    let sky: TabSky

    var body: some View {
        SkyColors.sky.frame(height: max(0, sky.foot - sky.pageTop - WeekFrame.foot))
    }
}
