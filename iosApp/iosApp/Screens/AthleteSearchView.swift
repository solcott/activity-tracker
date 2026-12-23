import IosShell
import SwiftUI

/// Find athletes (graph/people-lists), opened from Feed and You and drawn from the states `AthleteSearchPresenter` publishes: the system's
/// search field over the matching accounts, a page at a time, under You follow and Others with their counts, each a `PersonRow` with its
/// follow action, the recent searches (graph/recent-searches) or else the prompt while nothing is typed, and the message when nothing
/// matched. What it says that follows a rule is Kotlin's (`AthleteSearchTexts`), shared with the Compose page. The query and the results
/// are the presenter's, so they are kept under a profile opened from here.
struct AthleteSearchView: View {
    let state: AthleteSearchState
    /// The query as typed, held here so the field follows each keystroke; it edits the state's field and follows it back.
    @State private var query: TextFieldModel
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    init(state: AthleteSearchState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        PagedList(
            state.results, of: ProfileViewBasic.self, errorKind: .SearchAthletes, id: { $0.did.value }, keepsTop: true,
            sections: { _ in sections }, retry: { send(AthleteSearchEvent.Retry.shared) },
            loadMore: { send(AthleteSearchEvent.LoadMore.shared) }
        ) {
            ListErrorRow(state.actionError)
            if state.showsRecent {
                recent
            }
            // People the athlete follows on Bluesky, after Recent before typing (graph/bluesky-suggestions).
            if state.beforeTyping {
                BlueskyGlimpseSection(glimpse: state.bluesky)
            }
            // What to type, before anything is and with no recent searches: a search that hasn't run has nothing else to show.
            if let prompt = AthleteSearchTexts.shared.prompt(state: state) {
                EmptyMessage(prompt)
                    .padding(.vertical, 24).listStatusRow()
            }
        } row: { account in
            PersonRow(
                account, badge: PeopleTexts.shared.searchBadge(account: account, viewer: state.follows.viewer),
                activity: PeopleTexts.shared.latestActivity(account: account, now: clock.now, units: stats.units),
                opens: { send(AthleteSearchEvent.Open(did: account.did)) }
            ) {
                PersonFollowButton(account: account, follows: state.follows)
            }
        } empty: {
            if let empty = AthleteSearchTexts.shared.empty(state: state) {
                EmptyMessage(empty)
            }
        }
        .searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.searchLabel))
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .follows(query, state: state.query)
        .pageTitle(Text(AthleteSearchTexts.shared.title))
    }

    /// The results under You follow and Others, each in the search's order, as Kotlin sections them.
    private var sections: [PagedSection<ProfileViewBasic>] {
        PagedSection.people(state.sections)
    }

    /// The accounts opened from Search lately (graph/recent-searches), before typing: person rows without an activity line under Recent
    /// with Clear, each with its remove.
    private var recent: some View {
        Section {
            ForEach(state.recent.elements(as: ProfileViewBasic.self), id: \.did.value) { account in
                PersonRow(account, opens: { send(AthleteSearchEvent.Open(did: account.did)) }) {
                    AppIconButton(.close, label: AthleteSearchTexts.shared.removeRecent(account: account)) {
                        send(AthleteSearchEvent.RemoveRecent(did: account.did))
                    }
                }
            }
        } header: {
            SectionHeader(
                AthleteSearchTexts.shared.recent,
                trailing: {
                    Button {
                        send(AthleteSearchEvent.ClearRecent.shared)
                    } label: {
                        Text(AthleteSearchTexts.shared.clearRecent)
                    }
                    .font(.subheadline)
                })
        }
    }

    private func send(_ event: any AthleteSearchEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Find athletes") {
        SamplePages(Samples.athleteSearch) { state in
            NavigationStack { AthleteSearchView(state: state) }.environment(\.clock, Samples.clock)
        }
    }

    #Preview("Find athletes, blank, recent and no match") {
        SamplePages(Samples.athleteSearchVariants) { state in
            NavigationStack { AthleteSearchView(state: state) }.environment(\.clock, Samples.clock)
        }
    }
#endif
