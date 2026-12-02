import SwiftUI

/// Club search (clubs/club-search), drawn from the states `ClubSearchPresenter` publishes: the system's search field over the
/// results a page at a time, with a sport and Near me as menu chips (the shared page's chips, in iOS's filter idiom), the prompt while
/// nothing is searched and the message when nothing matched. Rows carry no Join; ranked Near me, each says how far away the club is.
/// What it says is Kotlin's (`ClubSearchTexts`).
struct ClubSearchView: View {
    let state: ClubSearchState
    @State private var query: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: ClubSearchState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        let texts = ClubSearchTexts.shared
        PagedList(
            state.results, of: ClubViewBasic.self, errorKind: .SearchClubs, id: { $0.did.value }, keepsTop: true,
            retry: { send(ClubSearchEvent.Retry.shared) }, loadMore: { send(ClubSearchEvent.LoadMore.shared) }
        ) {
            filters.listStatusRow()
            if let prompt = texts.prompt(state: state) {
                EmptyMessage(prompt).padding(.vertical, 24).listStatusRow()
            }
        } row: { club in
            if state.nearMe, let distance = texts.distance(club: club, units: stats.units) {
                ClubRow(club: club, open: { open(club) }) {
                    Text(distance).font(.footnote).foregroundStyle(.secondary)
                }
            } else {
                ClubRow(club: club) { open(club) }
            }
        } empty: {
            if let empty = texts.empty(state: state) {
                EmptyMessage(empty)
            }
        }
        .searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.clubsSearchHint))
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .follows(query, state: state.query)
        .navigationTitle(Text(.clubsFind))
        .navigationBarTitleDisplayMode(.inline)
    }

    /// The sport, any by default, and Near me when the app knows where the athlete goes.
    private var filters: some View {
        let sports: [String?] = [nil] + state.sports.elements(as: String.self).map { Optional($0) }
        return FlowRow(spacing: 8) {
            AppMenuChip(
                nil, filled: state.sport != nil,
                selection: Binding(get: { state.sport }, set: { send(ClubSearchEvent.SportChosen(sport: $0 ?? state.sport)) }),
                options: sports
            ) { sport in
                sport.map { AppStrings.string(ClubSearchTexts.shared.sport(sport: $0)) } ?? String(localized: .clubSearchAnySport)
            }
            if state.offersNearMe {
                AppMenuChip(
                    nil, filled: state.nearMe,
                    selection: Binding(get: { state.nearMe }, set: { send(ClubSearchEvent.NearMeChanged(on: $0)) }),
                    options: [false, true]
                ) { near in
                    String(localized: near ? .clubSearchNear : .clubSearchAnywhere)
                }
            }
        }
    }

    private func open(_ club: ClubViewBasic) {
        send(ClubSearchEvent.Open(club: club.did.value))
    }

    private func send(_ event: any ClubSearchEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Club search") {
        SamplePages(Samples.clubSearch) { state in NavigationStack { ClubSearchView(state: state) } }
    }

    #Preview("Blank and Near me") {
        SamplePages(Samples.clubSearchVariants) { state in NavigationStack { ClubSearchView(state: state) } }
    }
#endif
