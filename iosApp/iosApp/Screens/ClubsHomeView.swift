import SwiftUI

/// The Clubs tab (clubs/club-page, design D9), drawn from the states `ClubsHomePresenter` publishes: an Invites row while any wait,
/// the athlete's clubs as rows (or one line on what clubs are when they have none and no invites), Find clubs, the clubs near them, and
/// Create club as the toolbar's `+`. What each row says is Kotlin's (`ClubTexts`), shared with the Compose tab.
struct ClubsHomeView: View {
    let state: ClubsHomeState

    var body: some View {
        // The clubs are read from the state's typed `clubs`, never from the content's erased value.
        ContentStateView(state.content, errorKind: .LoadClubs, retry: { send(ClubsHomeEvent.Retry.shared) }) {
            list(state.clubs.elements(as: ClubViewBasic.self), nearby: state.nearby.elements(as: ClubViewBasic.self))
        }
        // Reloads the clubs, invites and requests: an invite or an approval arrives from someone else.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClubs)) { send(ClubsHomeEvent.Retry.shared) }
        .pageTitle(Text(.clubsTitle)) {
            // Create club, the tab's one primary action, in the toolbar as iOS places it (design D9); not before signing in again.
            if state.canCreate {
                AppIconButton(.add, label: .clubsCreate) { send(ClubsHomeEvent.Create.shared) }
            }
        }
    }

    private func list(_ clubs: [ClubViewBasic], nearby: [ClubViewBasic]) -> some View {
        let requested = state.requested.elements(as: ClubViewBasic.self)
        return List {
            RefreshStatusView(state: state.content, errorKind: .LoadClubs) { send(ClubsHomeEvent.Retry.shared) }
                .listStatusRow()
            if let notice = state.signInNotice {
                SignInAgainNoticeRow(notice: notice) { send(ClubsHomeEvent.SignInAgain.shared) }.listStatusRow()
            }
            if let invites = state.invitesText {
                Section {
                    // While any invite waits: a plain row with its count and a disclosure mark, as the shared tab draws it.
                    AppListRow(Text(.clubsInvitesTitle), summary: Text(invites)) {
                        send(ClubsHomeEvent.OpenInvites.shared)
                    }
                }
            }
            if state.isNew {
                EmptyMessage(.clubsEmpty).listStatusRow()
            } else if !clubs.isEmpty || !requested.isEmpty {
                // Only with something under it: with just invites waiting, no empty "Your clubs" heading (as the shared page does).
                Section {
                    ForEach(clubs, id: \.did.value) { club in ClubRow(club: club) { send(ClubsHomeEvent.Open(club: club.did.value)) } }
                    // Clubs asked to join, marked Pending until the club answers.
                    ForEach(requested, id: \.did.value) { club in
                        ClubRow(club: club) {
                            send(ClubsHomeEvent.Open(club: club.did.value))
                        } trailing: {
                            MarkBadge(.clubPending)
                        }
                    }
                } header: {
                    SectionHeader(.clubsYours)
                }
            }
            Section {
                AppListRow(Text(.clubsSearchHint), icon: .search) { send(ClubsHomeEvent.Search.shared) }
            } header: {
                SectionHeader(.clubsFind)
            }
            if !nearby.isEmpty {
                rows(nearby, header: .clubsNear)
            }
        }
        .listStyle(.insetGrouped)
    }

    private func rows(_ clubs: [ClubViewBasic], header: LocalizedStringResource) -> some View {
        Section {
            ForEach(clubs, id: \.did.value) { club in ClubRow(club: club) { send(ClubsHomeEvent.Open(club: club.did.value)) } }
        } header: {
            SectionHeader(header)
        }
    }

    private func send(_ event: any ClubsHomeEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Clubs") {
        SamplePages(Samples.clubsHome) { state in NavigationStack { ClubsHomeView(state: state) } }
    }
#endif
