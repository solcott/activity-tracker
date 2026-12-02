import IosShell
import SwiftUI

/// The Search tab's root (segments/segment-browse), drawn from the states `AthleteSearchPresenter` publishes: Athletes, Segments and Dive
/// sites as a segmented choice, the list's first row; in Athletes mode the system's search field over the matching accounts, a page at a time,
/// under You follow and Others with their counts, each a `PersonRow` with its follow action (graph/people-lists), the recent searches
/// (graph/recent-searches) or else the prompt while nothing is typed, and the message when nothing matched; in Segments mode the native segment browse (`SegmentBrowseView`), and in
/// Dive sites mode the native dive site browse (`DiveSiteBrowseView`), each of which the host runs as a screen this page's record embeds, so what it opens goes on the Search tab. What it says that follows a rule is Kotlin's (`AthleteSearchTexts`), shared with the Compose page. The query, the mode
/// and the results are the presenter's, so they are kept while the athlete visits other tabs.
struct AthleteSearchView: View {
    let state: AthleteSearchState
    /// The query as typed, held here so the field follows each keystroke; it edits the state's field and follows it back.
    @State private var query: TextFieldModel
    /// Where segment browse's map was left, kept with this page, so switching modes back and forth reopens it there, as the shared tab
    /// does; its query and lists are kept by the host with this page's record.
    @State private var browseMap = SegmentsMapMemory()
    /// Where dive site browse's map was left, kept the same way (dive-sites/site-browse).
    @State private var sitesMap = SegmentsMapMemory()
    @Environment(\.hostRecord) private var record
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    init(state: AthleteSearchState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        content
            .pageTitle(Text(AthleteSearchTexts.shared.title(mode: state.mode)))
    }

    @ViewBuilder private var content: some View {
        switch state.mode {
        case .Segments:
            browse {
                EmbeddedScreenView($0, screen: SegmentBrowseScreen.shared) { (browse: SegmentBrowseState) in
                    SegmentBrowseView(state: browse, memory: browseMap)
                }
            }
        case .DiveSites:
            browse {
                EmbeddedScreenView($0, screen: DiveSiteBrowseScreen.shared) { (browse: DiveSiteBrowseState) in
                    DiveSiteBrowseView(state: browse, memory: sitesMap)
                }
            }
        default:
            athletes
        }
    }

    /// A browse mode: the choice over the browse screen this page's record embeds, with no list to scroll.
    private func browse(@ViewBuilder _ screen: @escaping (HostRecord) -> some View) -> some View {
        VStack(spacing: 0) {
            modes.padding(.horizontal, 16).padding(.vertical, 8)
            if let record {
                screen(record)
            } else {
                // Outside the host, as in a preview or a snapshot, there is no record to run browse in; its own previews show it.
                Spacer()
            }
        }
    }

    /// Athletes, Segments and Dive sites, in the order Kotlin declares them.
    private var modes: some View {
        Picker(selection: Binding(get: { state.mode }, set: { send(AthleteSearchEvent.ModeChanged(mode: $0)) })) {
            ForEach(SearchMode.allCases, id: \.self) { mode in
                Text(AthleteSearchTexts.shared.mode(mode: mode)).tag(mode)
            }
        } label: {
            Text(.searchTabTitle)
        }
        .pickerStyle(.segmented)
    }

    private var athletes: some View {
        PagedList(
            state.results, of: ProfileViewBasic.self, errorKind: .SearchAthletes, id: { $0.did.value }, keepsTop: true,
            sections: { _ in sections }, retry: { send(AthleteSearchEvent.Retry.shared) },
            loadMore: { send(AthleteSearchEvent.LoadMore.shared) }
        ) {
            // The choice is the list's first row, scrolling under the large title as the feed's filters do.
            modes.listStatusRow()
            if let error = state.actionError {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
            if state.showsRecent {
                recent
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
    }

    /// The results under You follow and Others, each in the search's order, as Kotlin sections them.
    private var sections: [PagedSection<ProfileViewBasic>] {
        state.sections.elements(as: PeopleGroup.self).map { group in
            PagedSection(id: group.section.description, title: Text(group.title), items: group.accounts.elements(as: ProfileViewBasic.self))
        }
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
            HStack {
                SectionHeader(Text(AthleteSearchTexts.shared.recent))
                Spacer()
                Button {
                    send(AthleteSearchEvent.ClearRecent.shared)
                } label: {
                    Text(AthleteSearchTexts.shared.clearRecent).textCase(nil)
                }
                .font(.subheadline)
            }
        }
    }

    private func send(_ event: any AthleteSearchEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Search") {
        SamplePages(Samples.athleteSearch) { state in
            NavigationStack { AthleteSearchView(state: state).environment(\.tabRoot, true) }.environment(\.clock, Samples.clock)
        }
    }

    #Preview("Search, blank, no match and Segments") {
        SamplePages(Samples.athleteSearchVariants) { state in
            NavigationStack { AthleteSearchView(state: state).environment(\.tabRoot, true) }.environment(\.clock, Samples.clock)
        }
    }
#endif
