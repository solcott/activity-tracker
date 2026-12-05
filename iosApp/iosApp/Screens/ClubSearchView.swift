import SwiftUI

/// Club search as a page of its own (clubs/club-search), drawn from the states `ClubSearchPresenter` publishes: the Discover sub-screen
/// the Clubs tab draws too (`ClubDiscoverView`), under the stack's bar, its field focused when the page opens.
struct ClubSearchView: View {
    let state: ClubSearchState
    /// Discover's state where no host runs it (previews and snapshots); never given in the app.
    var discoverSample: ClubDiscoverState?
    @Environment(\.hostRecord) private var record

    var body: some View {
        discover.pageTitle(Text(.clubsFind))
    }

    @ViewBuilder private var discover: some View {
        if let record {
            SubScreenView(record, screen: state.discover, outerEvent: outer) { (discover: ClubDiscoverState) in
                ClubDiscoverView(state: discover)
            }
        } else if let discoverSample {
            ClubDiscoverView(state: discoverSample)
        }
    }

    private func outer(_ event: any SubCircuitOuterEvent) {
        if let open = event as? ClubDiscoverOuterEvent.Open {
            state.eventSink(ClubSearchEvent.Open(club: open.club))
        } else if event is ClubDiscoverOuterEvent.Create {
            state.eventSink(ClubSearchEvent.Create.shared)
        }
    }
}

#if DEBUG
    #Preview("Club search") {
        SamplePages(Samples.clubSearch) { state in
            NavigationStack { ClubSearchView(state: state, discoverSample: Samples.clubDiscover["LOADED"]) }
        }
    }
#endif
