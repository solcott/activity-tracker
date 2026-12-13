import SwiftUI

/// A climbing route's page (climbing/route-records, climbing/route-ticks; DESIGN.md "Place page"), drawn from the states `RoutePresenter`
/// publishes, laid out as the crag's page is (`PlacePageLayout`): the crag's ring on the native map filling the page, and over it a sheet
/// headed by the route's sign (the crag's sandstone with the route's grade in the tile, "Sport route · 25 m", the name and its Proposed
/// badge, "Left Flank · Red River Gorge" opening the crag, Ascents and Climbers), on a wider window the sign and the list in a column beside
/// the map. The sheet's list: the Grade card as its lead (`GradeBarsView`), then the Ascents the viewer may see as the boards' rows without
/// ranks, their own first in the "you" tint, newest first, page by page, each opening its activity. The bar shows no title, since the sign
/// names the page, and its back button names the crag (`RouteState.backTitle`). Every word is Kotlin's (`RouteTexts`, `RouteState`).
struct RoutePage: View {
    let state: RouteState

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClimbingRoute, retry: retry) {
            if let sign = state.sign {
                PlacePageLayout(sign: sign, routeMap: state.routeMap) { list }
                    .subtitleOpens { send(RouteEvent.OpenCrag.shared) }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .cardSpacing()
        .pageTitle(
            Text(verbatim: state.route?.record.name ?? state.backTitle ?? ""), canGoBack: false, titleShown: state.route == nil
        )
        .appToolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button {
                    send(RouteEvent.Back.shared)
                } label: {
                    HStack(spacing: 4) {
                        Image(.chevronBack).fontWeight(.semibold)
                        if let back = state.backTitle {
                            Text(verbatim: back).lineLimit(1)
                        }
                    }
                }
                .accessibilityLabel(state.backTitle.map { Text(verbatim: $0) } ?? Text(.actionBack))
            }
        }
    }

    private var list: some View {
        PagedList(
            state.ascents, of: AscentView.self, errorKind: .LoadClimbingRoute, id: { state.keyOf(ascent: $0) }, keepsTop: true,
            // The viewer's own ascents first, then the rest as served.
            sections: { _ in [PagedSection(id: "ascents", title: Text(.routeAscentsCard), items: state.shownAscentList)] },
            retry: { send(RouteEvent.RetryAscents.shared) },
            loadMore: { send(RouteEvent.LoadMoreAscents.shared) }
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadClimbingRoute, retry: retry).listStatusRow()
            if let card = state.gradeCard {
                Section {
                    // Marked on the row, never the Section (see `SiteConditionsSection`).
                    GradeBarsView(card: card).padding(.vertical, 4).mapSheetLead()
                } header: {
                    SectionHeader(Text(.routeGradeCard))
                }
            }
        } row: { ascent in
            RankRow(
                rank: AppText.Companion.shared.written(text: ""), accented: false, athlete: ascent.athlete, detail: state.ascentDetail(ascent: ascent),
                value: AppStrings.string(state.ascentResult(ascent: ascent)), own: state.isOwn(ascent: ascent),
                note: state.ascentNote(ascent: ascent), showsRank: false
            ) {
                send(RouteEvent.OpenAscent(ascent: ascent))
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
