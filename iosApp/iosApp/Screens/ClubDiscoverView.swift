import SwiftUI

/// Club search (clubs/club-search, redesign-clubs-home design D5), drawn from the states `ClubDiscoverPresenter` publishes: the system's
/// search field over the results a page at a time, a sport and Near me as menu chips, the prompt while nothing is searched, the results
/// headed "Near you (n)" or "Clubs (n)" as club rows, and Create club after them. The Clubs tab's Discover view and the search page
/// (`ClubSearchView`) both draw it. What it says is Kotlin's (`ClubSearchTexts`, `ClubRowTexts.rowLine`).
///
/// `top` leads the list (the tab's view picker and notice). The field takes the focus when first shown if the state asks
/// (`focusOnOpen`), or whenever `focus` turns true, after which `focused` tells the page it has.
struct ClubDiscoverView<Top: View>: View {
    let state: ClubDiscoverState
    var focus = false
    var focused: () -> Void = {}
    private let top: Top
    @State private var query: TextFieldModel
    @State private var searching = false

    init(state: ClubDiscoverState, focus: Bool = false, focused: @escaping () -> Void = {}, @ViewBuilder top: () -> Top) {
        self.state = state
        self.focus = focus
        self.focused = focused
        self.top = top()
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        let texts = ClubSearchTexts.shared
        PagedList(
            state.results, of: ClubViewBasic.self, errorKind: .SearchClubs, id: { $0.did.value }, keepsTop: true,
            sections: { clubs in
                [PagedSection(id: "results", title: texts.heading(state: state).map { Text($0) }, items: clubs)]
            },
            retry: { send(ClubDiscoverEvent.Retry.shared) }, loadMore: { send(ClubDiscoverEvent.LoadMore.shared) }
        ) {
            top
            filters.listStatusRow()
            if let prompt = texts.prompt(state: state) {
                EmptyMessage(prompt).padding(.vertical, 24).listStatusRow()
            }
        } row: { club in
            ClubRow(club: club, kind: .Result, ranked: state.ranked) { send(ClubDiscoverEvent.Open(club: club.did.value)) }
        } after: {
            if state.canCreate {
                CreateClubRow { send(ClubDiscoverEvent.Create.shared) }
            }
        } empty: {
            if let empty = texts.empty(state: state) {
                EmptyMessage(empty)
            }
        }
        .searchable(
            text: query.binding, isPresented: $searching, placement: .navigationBarDrawer(displayMode: .always),
            prompt: Text(.clubsSearchHint)
        )
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .follows(query, state: state.query)
        .onAppear {
            if state.focusOnOpen { searching = true }
        }
        .onChange(of: focus, initial: true) { _, wants in
            guard wants else { return }
            searching = true
            focused()
        }
    }

    /// The sport, any by default, and Near me when the app knows where the athlete goes.
    private var filters: some View {
        let sports: [String?] = [nil] + state.sports.elements(as: String.self).map { Optional($0) }
        return FlowRow(spacing: 8) {
            AppMenuChip(
                nil, filled: state.sport != nil,
                // A closure, not the method itself: Swift 6.3's IR generation crashes on the method's reabstraction thunk.
                selection: Binding(get: { state.sport }, set: { chooseSport($0) }),
                options: sports
            ) { sport in
                AppStrings.string(ClubSearchTexts.shared.sportChoice(sport: sport))
            }
            if state.offersNearMe {
                AppMenuChip(
                    nil, filled: state.nearMe,
                    selection: Binding(get: { state.nearMe }, set: { send(ClubDiscoverEvent.NearMeChanged(on: $0)) }),
                    options: [false, true]
                ) { near in
                    AppStrings.string(ClubSearchTexts.shared.place(nearMe: near))
                }
            }
        }
    }

    /// Narrows to the sport chosen, or back to any sport for Any sport.
    private func chooseSport(_ sport: String?) {
        if let sport {
            send(ClubDiscoverEvent.SportChosen(sport: sport))
        } else {
            send(ClubDiscoverEvent.ClearSport.shared)
        }
    }

    private func send(_ event: any ClubDiscoverEvent) {
        state.eventSink(event)
    }
}

/// Create club, an outlined button centred under a list's last section, as the shared tab ends its views.
struct CreateClubRow: View {
    let create: () -> Void

    var body: some View {
        Section {
            AppSecondaryButton(.clubsCreate, action: create).frame(maxWidth: .infinity)
        }
        .listRowBackground(Color.clear)
        .listRowInsets(EdgeInsets())
    }
}

/// Where a page draws Discover (`ClubDiscoverSubScreen`): the host's sub-screen for its record, or `sample` where no host runs it
/// (previews and snapshots), drawn by `content`. Discover's outer events go to the page's own: opening a club (its DID) and Create club.
/// The Clubs tab and the search page both place it.
struct ClubDiscoverHost<Content: View>: View {
    let screen: ClubDiscoverSubScreen
    let sample: ClubDiscoverState?
    let open: (String) -> Void
    let create: () -> Void
    @ViewBuilder let content: (ClubDiscoverState) -> Content
    @Environment(\.hostRecord) private var record

    var body: some View {
        if let record {
            SubScreenView(record, screen: screen, outerEvent: outer) { (discover: ClubDiscoverState) in
                content(discover)
            }
        } else if let sample {
            content(sample)
        }
    }

    private func outer(_ event: any SubCircuitOuterEvent) {
        if let open = event as? ClubDiscoverOuterEvent.Open {
            self.open(open.club)
        } else if event is ClubDiscoverOuterEvent.Create {
            create()
        }
    }
}

extension ClubDiscoverView where Top == EmptyView {
    init(state: ClubDiscoverState, focus: Bool = false, focused: @escaping () -> Void = {}) {
        self.init(state: state, focus: focus, focused: focused) { EmptyView() }
    }
}

#if DEBUG
    #Preview("Club search") {
        SamplePages(Samples.clubDiscover) { state in NavigationStack { ClubDiscoverView(state: state) } }
    }

    #Preview("Blank and Near me") {
        SamplePages(Samples.clubDiscoverVariants) { state in NavigationStack { ClubDiscoverView(state: state) } }
    }
#endif
