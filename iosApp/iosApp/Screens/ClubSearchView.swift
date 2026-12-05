import SwiftUI

/// Club search as a page of its own (clubs/club-search), drawn from the states `ClubSearchPresenter` publishes: the Discover sub-screen
/// the Clubs tab draws too (`ClubDiscoverView`), under the stack's bar, its field focused when the page opens.
struct ClubSearchView: View {
    let state: ClubSearchState
    /// Discover's state where no host runs it (previews and snapshots); never given in the app.
    var discoverSample: ClubDiscoverState?

    var body: some View {
        ClubDiscoverHost(
            screen: state.discover, sample: discoverSample, open: { state.eventSink(ClubSearchEvent.Open(club: $0)) },
            create: { state.eventSink(ClubSearchEvent.Create.shared) }
        ) { discover in
            ClubDiscoverView(state: discover)
        }
        .pageTitle(Text(.clubsFind))
    }
}

#if DEBUG
    #Preview("Club search") {
        SamplePages(Samples.clubSearch) { state in
            NavigationStack { ClubSearchView(state: state, discoverSample: Samples.clubDiscover["LOADED"]) }
        }
    }
#endif
