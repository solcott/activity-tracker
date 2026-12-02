import SwiftUI

/// The athlete's club invites (clubs/club-invites, design D9), drawn from the states `ClubInvitesPresenter` publishes: each the club's
/// row, its message and expiry, with Decline and Accept, the primary. An invite doesn't name who sent it, so the row names the club only.
/// A failed answer shows at the top and the invite stays. What it says is Kotlin's (`ClubInvitesTexts`).
struct ClubInvitesView: View {
    let state: ClubInvitesState
    @Environment(\.clock) private var clock

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClubInvites, retry: { send(ClubInvitesEvent.Retry.shared) }) {
            list(state.invites.elements(as: ClubInvite.self))
        }
        .navigationTitle(Text(.clubsInvitesTitle))
        .navigationBarTitleDisplayMode(.inline)
    }

    private func list(_ invites: [ClubInvite]) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadClubInvites) { send(ClubInvitesEvent.Retry.shared) }
                .listStatusRow()
            if let notice = state.notice {
                SignInAgainNoticeRow(notice: notice) { send(ClubInvitesEvent.SignInAgain.shared) }.listStatusRow()
            }
            if invites.isEmpty {
                EmptyMessage(.clubsInvitesEmpty).listStatusRow()
            }
            ForEach(invites, id: \.uri) { invite in
                Section { row(invite) }
            }
        }
        .listStyle(.insetGrouped)
    }

    private func row(_ invite: ClubInvite) -> some View {
        let texts = ClubInvitesTexts.shared
        let busy = state.answering != nil
        return VStack(alignment: .leading, spacing: 8) {
            ClubRow(club: invite.club, open: { send(ClubInvitesEvent.Open(club: invite.club.did.value)) }) { EmptyView() }
            if let message = texts.message(invite: invite) {
                Text(message)
            }
            if let expiry = texts.expiry(invite: invite, zone: clock.kotlinZone) {
                Text(expiry).font(.footnote).foregroundStyle(.secondary)
            }
            HStack(spacing: 8) {
                Spacer()
                AppSecondaryButton(.clubInviteDecline, small: true) { send(ClubInvitesEvent.Decline(uri: invite.uri)) }
                    .disabled(busy)
                if state.canAccept {
                    AppButton(.clubInviteAccept, small: true) { send(ClubInvitesEvent.Accept(uri: invite.uri)) }
                        .disabled(busy)
                }
            }
        }
    }

    private func send(_ event: any ClubInvitesEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Invites") {
        SamplePages(Samples.clubInvites) { state in NavigationStack { ClubInvitesView(state: state) } }
    }
#endif
