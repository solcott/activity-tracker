import SwiftUI

// The club page's Events (clubs/club-events, design "Ride notice board"), as the shared view lays it out: New event for organisers, then
// Upcoming as event cards a page at a time, a weekly series once at its next date with its "7 more dates" opening the series' dates in a
// sheet, then Past once Upcoming has ended. A club without events says so, with Turn on events for its owners and admins (signing in as
// the club first when their session here predates events). What it says is Kotlin's (`ClubEventTexts`, `ClubState.eventsNote`).
extension ClubPage {
    @ViewBuilder
    func eventsList(compact: Bool) -> some View {
        if let note = state.eventsNote {
            List {
                topRows(compact: compact)
                eventsOff(note)
            }
            .listStyle(.insetGrouped)
        } else {
            PagedList(
                // The identity row and the picker stay over a first load or failure, so the other views are always one tap away.
                state.events, of: ClubEventView.self, errorKind: .LoadClubEvents, id: { "up-" + $0.uri.value }, keepsTop: true,
                sections: { events in PagedSection.each(events) { "up-" + $0.uri.value } },
                retry: { send(ClubEvent.RetryEvents.shared) }, loadMore: { send(ClubEvent.LoadMoreEvents.shared) }
            ) {
                topRows(compact: compact)
                eventsTop
            } row: { event in
                ClubEventCardView(
                    event: event, moreDates: event.seriesId.map { id in { send(ClubEvent.OpenSeries(seriesId: id)) } }
                ) {
                    send(ClubEvent.OpenEvent(uri: event.uri.value))
                }
            } after: {
                ClubPastEvents(state: state, send: send)
            } empty: {
                EmptyMessage(ClubEventTexts.shared.empty)
            }
            .cardSpacing()
        }
    }

    /// New event for organisers, signing in as the club first when their session predates events; then Upcoming's heading.
    @ViewBuilder
    private var eventsTop: some View {
        if state.eventsNeedClubSignIn {
            ClubSignInRows(signingIn: state.signingInAsClub) { send(ClubEvent.SignInAsClub.shared) }
        } else if state.offersNewEvent {
            AppButton(ClubEventTexts.shared.newEvent) { send(ClubEvent.NewEvent.shared) }.listStatusRow()
        }
        Section {
        } header: {
            SectionHeader(ClubEventTexts.shared.upcoming)
        }
    }

    /// A member's line for a club without events, or an owner's or admin's with Turn on events.
    @ViewBuilder
    private func eventsOff(_ note: any AppText) -> some View {
        Text(note).foregroundStyle(.secondary).listStatusRow()
        if state.canTurnOnEvents {
            if state.eventsNeedClubSignIn {
                ClubSignInRows(signingIn: state.signingInAsClub) { send(ClubEvent.SignInAsClub.shared) }
            } else {
                AppButton(ClubEventTexts.shared.turnOn, wide: true) { send(ClubEvent.TurnOnEvents.shared) }
                    .disabled(state.turningOnEvents)
                    .listStatusRow()
            }
        }
    }
}

/// Past, once every upcoming event has loaded: each date its own muted card, the next page asked for as the last shows while more can
/// load, and a failed page said with Retry.
private struct ClubPastEvents: View {
    let state: ClubState
    let send: (any ClubEvent) -> Void
    @State private var lastShown = false

    var body: some View {
        if state.showsPastEvents {
            let past = state.pastEventItems
            // What the past list shows around its cards: a failed refresh above, a failed next page or its spinner below, as the shared
            // list's `pagedFooter` lays them out.
            let shown = PagedShown.Companion.shared.of(state: state.pastEvents, errorKind: .LoadClubEvents)
            // The heading rides on the first card's section (or the empty line's), a heading's gap above it.
            ForEach(Array(past.enumerated()), id: \.element.uri.value) { (index: Int, event: ClubEventView) in
                Section {
                    ClubEventCardView(event: event, past: true) { send(ClubEvent.OpenEvent(uri: event.uri.value)) }
                        .onAppear { if event.uri.value == past.last?.uri.value { lastShown = true } }
                        .onDisappear { if event.uri.value == past.last?.uri.value { lastShown = false } }
                } header: {
                    if index == 0 { SectionHeader(ClubEventTexts.shared.past) }
                }
            }
            if past.isEmpty {
                Section {
                    if state.pastEventsEmpty {
                        EmptyMessage(ClubEventTexts.shared.pastEmpty).listStatusRow()
                    }
                } header: {
                    SectionHeader(ClubEventTexts.shared.past)
                }
            }
            if let above = shown.above {
                PagedStatusRow(status: above, layout: .row) { send(ClubEvent.RetryEvents.shared) }
            }
            if let below = shown.below {
                PagedStatusRow(status: below, layout: .row) { send(ClubEvent.RetryEvents.shared) }
            }
            // Asked for again whenever more can load while the last card shows, so a page that leaves it on screen asks for the next.
            Color.clear.frame(height: 0).listStatusRow()
                .onChange(of: lastShown && state.pastEvents.canLoadMore, initial: true) { _, wants in
                    if wants { send(ClubEvent.LoadMoreEvents.shared) }
                }
        }
    }
}

extension View {
    /// Shows a series' dates in a sheet while the club page's state has one open, SwiftUI's own, closing it on a swipe down.
    func clubSeriesSheet(_ state: ClubState) -> some View {
        sheet(isPresented: .shown(state.openSeries != nil) { state.eventSink(ClubEvent.CloseSeries.shared) }) {
            if let series = state.openSeries {
                ClubSeriesSheet(state: state, series: series)
            }
        }
    }
}

/// A weekly series' upcoming dates (clubs/club-events "Weekly series"): each date a row opening its event, a page at a time.
private struct ClubSeriesSheet: View {
    let state: ClubState
    let series: ClubEventView

    var body: some View {
        NavigationStack {
            PagedList(
                state.seriesDates, of: ClubEventView.self, errorKind: .LoadClubEvents, id: { $0.uri.value },
                retry: { state.eventSink(ClubEvent.RetryEvents.shared) },
                loadMore: { state.eventSink(ClubEvent.LoadMoreSeries.shared) }
            ) {
                EmptyView()
            } row: { event in
                ClubEventDateRow(event: event) { state.eventSink(ClubEvent.OpenEvent(uri: event.uri.value)) }
            } empty: {
                EmptyMessage(ClubEventTexts.shared.empty)
            }
            .navigationTitle(Text(verbatim: series.name))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        state.eventSink(ClubEvent.CloseSeries.shared)
                    } label: {
                        Text(.actionDone)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}
