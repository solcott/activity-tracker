import SwiftUI

// The club page's Events (clubs/club-events, design "Ride notice board"), as the shared view lays it out: New event for organisers, then
// Upcoming as event rows a page at a time, a weekly series once at its next date with its "7 more dates" opening the series' dates in a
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
            .openPage()
        } else {
            PagedList(
                // The identity row and the picker stay over a first load or failure, so the other views are always one tap away.
                state.events, of: ClubEventView.self, errorKind: .LoadClubEvents, id: { "up-" + $0.uri.value }, keepsTop: true,
                sections: { [PagedSection(id: "upcoming", title: Text(ClubEventTexts.shared.upcoming), items: $0)] }, open: true,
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
                EmptyView()
            }
        }
    }

    /// New event for organisers, signing in as the club first when their session predates events; then, with nothing upcoming, Upcoming
    /// saying so over Past.
    @ViewBuilder
    private var eventsTop: some View {
        if state.eventsNeedClubSignIn {
            ClubSignInRows(signingIn: state.signingInAsClub) { send(ClubEvent.SignInAsClub.shared) }
        } else if state.offersNewEvent {
            AppButton(ClubEventTexts.shared.newEvent) { send(ClubEvent.NewEvent.shared) }.listStatusRow()
        }
        if PagedShown.Companion.shared.of(state: state.events, errorKind: .LoadClubEvents).showsEmpty {
            OpenGroup(top: PageRhythm.top(first: true, titled: true)) {
                EmptyMessage(ClubEventTexts.shared.empty)
            } heading: {
                SectionHeader(ClubEventTexts.shared.upcoming)
            }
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

/// Past, once every upcoming event has loaded: each date a muted row under the Past heading, a page at a time (`PagedRows`), with
/// "No past events" once it answers with none.
private struct ClubPastEvents: View {
    let state: ClubState
    let send: (any ClubEvent) -> Void

    var body: some View {
        if state.showsPastEvents {
            PagedRows(
                state.pastEvents, items: state.pastEventItems, errorKind: .LoadClubEvents, id: { $0.uri.value },
                retry: { send(ClubEvent.RetryEvents.shared) }, loadMore: { send(ClubEvent.LoadMoreEvents.shared) }, rows: true
            ) {
                SectionHeader(ClubEventTexts.shared.past)
            } row: { event in
                ClubEventCardView(event: event, past: true) { send(ClubEvent.OpenEvent(uri: event.uri.value)) }
            } empty: {
                EmptyMessage(ClubEventTexts.shared.pastEmpty)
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
