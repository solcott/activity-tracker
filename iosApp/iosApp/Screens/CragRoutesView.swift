import SwiftUI

/// Every route at a crag (climbing/route-records), pushed over its page from "All 64 routes", drawn from the states `CragRoutesPresenter`
/// publishes: a name search, and at a crag of two or more styles the style chips (`CragRouteStyleChips`); then the routes easiest first
/// under a heading per grade band (5.10, 5.11; V3; 6a), page by page, or while two characters or more are typed the search's matches at
/// the crag. Each row is `RouteRow`, opening the route. Titled "Routes at Left Flank". Every word is Kotlin's (`CragRouteTexts`,
/// `RouteTexts`).
struct CragRoutesView: View {
    let state: CragRoutesState
    @State private var query: TextFieldModel

    init(state: CragRoutesState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        PagedList(
            state.routes, of: RouteView.self, errorKind: .LoadCragRoutes, id: { $0.uri.value }, keepsTop: true,
            sections: { _ in sections }, showsStatus: !state.searching, retry: { send(CragRoutesEvent.Retry.shared) },
            loadMore: {
                if !state.searching { send(CragRoutesEvent.LoadMore.shared) }
            }
        ) {
            Section {
                AppTextField(
                    label: .routeCragSearch, model: query, state: state.query, layout: .row, hint: Text(.routeCragSearchHint))
                if !state.searching {
                    CragRouteStyleChips(chips: state.chips.elements(as: StyleChip.self), isChosen: { state.isChosen(chip: $0) }) {
                        send(CragRoutesEvent.StyleChosen(style: $0))
                    }
                }
            }
            if let results = state.results {
                RefreshStatusView(state: results, errorKind: .LoadCragRoutes, retry: { send(CragRoutesEvent.RetrySearch.shared) })
                    .listStatusRow()
                if state.noResults {
                    Text(.routeCragNoResults).foregroundStyle(.secondary).listStatusRow()
                }
            }
        } row: { route in
            RouteRow(served: route) { send(CragRoutesEvent.OpenRoute(route: $0)) }
        } empty: {
            EmptyMessage(.routeCragNone)
        }
        .pageTitle(Text(state.title))
        // A route opened from here goes back to "Left Flank", not to the page's longer title.
        .backButtonTitle(state.cragName.isEmpty ? nil : state.cragName)
    }

    /// The search's matches while it searches, else the loaded routes under their grade bands' headings.
    private var sections: [PagedSection<RouteView>] {
        if state.searching {
            return [PagedSection(id: "results", items: state.shownResultList)]
        }
        return state.bands.elements(as: RouteBand.self).map { band in
            let routes = band.routes.elements(as: RouteViewBasic.self)
            return PagedSection(
                id: "band " + (routes.first?.uri.value ?? ""), title: Text(band.heading),
                items: routes.compactMap { state.viewOf(route: $0) })
        }
    }

    private func send(_ event: any CragRoutesEvent) {
        state.eventSink(event)
    }
}

/// A crag's style chips (climbing/route-records), as the shared `StyleChips`: All, then each style with its count ("Sport 58"), the
/// chosen one filled, wrapping; nothing at a crag of one style.
struct CragRouteStyleChips: View {
    let chips: [StyleChip]
    let isChosen: (StyleChip) -> Bool
    let choose: (String?) -> Void

    var body: some View {
        if !chips.isEmpty {
            FlowRow {
                ForEach(Array(chips.enumerated()), id: \.offset) { _, chip in
                    AppChip(filled: isChosen(chip)) {
                        choose(chip.style)
                    } label: {
                        Text(chip.label)
                    }
                    .accessibilityAddTraits(isChosen(chip) ? .isSelected : [])
                }
            }
            .padding(.vertical, 4)
        }
    }
}

#if DEBUG
    #Preview("Crag routes") {
        SamplePages(Samples.cragRoutes) { state in NavigationStack { CragRoutesView(state: state) } }
    }

    #Preview("Crag routes, beyond loading") {
        SamplePages(Samples.cragRoutesVariants) { state in NavigationStack { CragRoutesView(state: state) } }
    }
#endif
