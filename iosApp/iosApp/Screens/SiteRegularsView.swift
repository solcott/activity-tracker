import SwiftUI

/// A dive site's Regulars board (sites/site-regulars), drawn from the states `SiteRegularsPresenter` publishes, a page at a
/// time: the scope as a segmented choice and the window as a filter menu, each diver with their rank, picture, name, the day they reached
/// their count and their dives, opening their profile, the viewer's own marked, and the viewer's own place pinned at the bottom when it
/// isn't among those loaded. What each choice
/// offers and says, which rank is accented and how an entry reads are Kotlin's (`SiteRegularsTexts`, `SiteRegularsState`), shared
/// with the Compose page. It is pushed over the dive site page.
struct SiteRegularsView: View {
    let state: SiteRegularsState

    var body: some View {
        PagedList(
            state.entries, of: SiteRegularEntry.self, errorKind: .LoadRegulars, id: { $0.athlete.did.value }, keepsTop: true, open: true,
            retry: { send(SiteRegularsEvent.Retry.shared) }, loadMore: { send(SiteRegularsEvent.LoadMore.shared) }
        ) {
            BoardFilters {
                BoardSegments(state.scopeChoice) { if let scope = $0 { send(SiteRegularsEvent.ScopeChanged(scope: scope)) } }
            } menus: {
                BoardMenu(state.periodChoice) { if let period = $0 { send(SiteRegularsEvent.PeriodChanged(period: period)) } }
            }
        } row: { entry in
            if let leader = state.leader, leader.athlete.did.value == entry.athlete.did.value {
                WinnerBand(leader: leader) { send(SiteRegularsEvent.OpenAthlete(did: entry.athlete.did)) }
            } else {
                row(entry)
            }
        } empty: {
            EmptyMessage(state.empty)
        }
        .pinnedPlace(state.viewerEntry != nil, open: true) {
            if let own = state.viewerEntry { row(own) }
        }
        .pageTitle(Text(.diveSiteRegularsTitle(state.name)))
    }

    private func row(_ entry: SiteRegularEntry) -> some View {
        RankRow(
            rank: RankBoardTexts.shared.rank(rank: entry.rank), accented: state.accents(entry: entry), athlete: entry.athlete,
            detail: SiteRegularsTexts.shared.reached(entry: entry),
            value: AppStrings.string(state.visits(entry: entry)), own: state.isOwn(entry: entry),
            opens: { send(SiteRegularsEvent.OpenAthlete(did: entry.athlete.did)) })
    }

    private func send(_ event: any SiteRegularsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Regulars") {
        SamplePages(Samples.diveSiteRegulars) { state in NavigationStack { SiteRegularsView(state: state) } }
    }

    #Preview("Last year, beyond loading") {
        SamplePages(Samples.diveSiteRegularsVariants) { state in NavigationStack { SiteRegularsView(state: state) } }
    }
#endif
