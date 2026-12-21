import SwiftUI

/// Everyone the athlete follows on Bluesky who uses the app (graph/bluesky-suggestions), opened from See all: a page at a time, each a
/// `PersonRow` with its latest activity and Follow, as the Compose page draws them.
struct BlueskySuggestionsView: View {
    let state: BlueskySuggestionsState
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        PagedList(
            state.suggestions, of: ProfileViewBasic.self, errorKind: .LoadBlueskySuggestions, id: { $0.did.value },
            retry: { send(BlueskySuggestionsEvent.Retry.shared) }, loadMore: { send(BlueskySuggestionsEvent.LoadMore.shared) }
        ) {
            ListErrorRow(state.actionError)
        } row: { account in
            PersonRow(
                account, activity: PeopleTexts.shared.latestActivity(account: account, now: clock.now, units: stats.units),
                opens: { send(BlueskySuggestionsEvent.Open(did: account.did)) }
            ) {
                PersonFollowButton(account: account, follows: state.follows)
            }
        } empty: {
            EmptyMessage(.blueskySuggestionsEmpty)
        }
        .navigationTitle(Text(.blueskySuggestionsTitle))
    }

    private func send(_ event: any BlueskySuggestionsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("People you follow on Bluesky") {
        SamplePages(Samples.blueskySuggestions) { state in NavigationStack { BlueskySuggestionsView(state: state) } }
    }
#endif
