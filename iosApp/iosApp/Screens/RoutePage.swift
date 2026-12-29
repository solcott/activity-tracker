import SwiftUI

/// A climbing route's page (climbing/route-records, climbing/route-ticks; DESIGN.md "Place page"), drawn from the states `RoutePresenter`
/// publishes, laid out as the crag's page is (`PlacePageLayout`): the crag's ring on the native map filling the page, and over it a sheet
/// headed by the route's sign (the crag's sandstone with the route's grade in the tile, "Sport route · 25 m", the name and its Proposed
/// badge, "Left Flank · Red River Gorge" opening the crag, Ascents and Climbers), on a wider window the sign and the list in a column beside
/// the map. The sheet's list: the Grade card as its lead (`GradeBarsView`), then the Ascents the viewer may see as the boards' rows without
/// ranks, their own first in the "you" tint, newest first, page by page, each opening its activity. The bar shows no title, since the sign
/// names the page. Its back button is the stack's own, naming the crag when the crag's page or its routes are under it, which give
/// it the crag's name (`backButtonTitle`). Every word is Kotlin's (`RouteTexts`, `RouteState`).
struct RoutePage: View {
    let state: RouteState
    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClimbingRoute, retry: retry) {
            if let sign = state.sign(units: stats.units) {
                PlacePageLayout(sign: sign, routeMap: state.routeMap) { list }
                    .subtitleOpens { send(RouteEvent.OpenCrag.shared) }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        // Never shown, as on the shared bar: the sign names the page, and while it loads the crag's name would title the route's page.
        .pageTitle(Text(verbatim: state.route?.record.name ?? state.backTitle ?? ""), titleShown: false)
    }

    private var list: some View {
        PagedList(
            state.ascents, of: AscentView.self, errorKind: .LoadClimbingRoute, id: { state.keyOf(ascent: $0) }, keepsTop: true,
            // The viewer's own ascents first, then the rest as served.
            sections: { _ in [PagedSection(id: "ascents", items: state.shownAscentList)] }, open: true,
            retry: { send(RouteEvent.RetryAscents.shared) },
            loadMore: { send(RouteEvent.LoadMoreAscents.shared) }
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadClimbingRoute, retry: retry).listStatusRow()
            if let card = state.gradeCard {
                OpenGroup(top: PlacePage.firstTop) {
                    // Marked on the row, never the group's Section (see `SiteConditionsSection`).
                    GradeBarsView(card: card).mapSheetLead().openInsets(vertical: 0)
                } heading: {
                    SectionHeader(Text(.routeGradeCard))
                }
            }
            // The ascents' heading, over them or that there are none.
            OpenGroup(top: PlacePage.top(first: state.gradeCard == nil)) {
            } heading: {
                SectionHeader(Text(.routeAscentsCard))
            }
        } row: { ascent in
            RankRow(
                athlete: ascent.athlete, detail: state.ascentDetail(ascent: ascent), own: state.isOwn(ascent: ascent),
                note: state.ascentNote(ascent: ascent), opens: { send(RouteEvent.OpenAscent(ascent: ascent)) }
            ) {
                ResultChip(result: ascent.tick.result, boulder: state.boulder)
            }
        } empty: {
            EmptyMessage(.routeAscentsNone)
        }
    }

    private func retry() {
        send(RouteEvent.Retry.shared)
    }

    private func send(_ event: any RouteEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Route") {
        SamplePages(Samples.route) { state in NavigationStack { RoutePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Route, beyond loading") {
        SamplePages(Samples.routeVariants) { state in NavigationStack { RoutePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
