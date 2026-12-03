import SwiftUI

/// Invite people (clubs/club-invites, design D9), drawn from the states `ClubInvitePeoplePresenter` publishes: the search and an
/// optional message, the athletes found with Invite, then the invites sent from this account with Revoke. Without a session as the
/// club, the page says where it can invite instead. What it says is Kotlin's.
struct ClubInvitePeopleView: View {
    let state: ClubInvitePeopleState
    @State private var query: TextFieldModel
    @State private var message: TextFieldModel

    init(state: ClubInvitePeopleState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
        _message = State(initialValue: TextFieldModel(state.message))
    }

    var body: some View {
        List {
            if !state.canInvite {
                ClubSignInRows(signingIn: state.signingIn) { send(ClubInvitePeopleEvent.SignInAsClub.shared) }
            } else {
                Section {
                    AppTextField(label: .clubInviteSearchHint, model: query, state: state.query, layout: .row)
                    AppTextField(label: .clubInviteMessage, model: message, state: state.message, layout: .multiline)
                }
                if let error = state.error {
                    ErrorMessage(error).listStatusRow()
                }
                if let empty = state.emptyText {
                    EmptyMessage(empty).listStatusRow()
                }
                let results = state.results.elements(as: ProfileViewBasic.self)
                if !results.isEmpty {
                    Section {
                        ForEach(results, id: \.did.value) { athlete in
                            AccountRow(athlete) {
                                AppButton(.clubInviteSend, small: true) { send(ClubInvitePeopleEvent.Invite(did: athlete.did.value)) }
                                    .disabled(state.isBusy(did: athlete.did.value))
                            }
                        }
                    }
                }
                let sent = state.sent.elements(as: SentClubInvite.self)
                if let title = state.sentTitle, !sent.isEmpty {
                    Section {
                        ForEach(sent, id: \.rkey) { invite in
                            AccountRow(invite.invitee) {
                                AppTextButton(.clubInviteRevoke) { send(ClubInvitePeopleEvent.Revoke(did: invite.invitee.did.value)) }
                                    .disabled(state.isBusy(invite: invite))
                            }
                        }
                    } header: {
                        Text(title)
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle(Text(.clubInvitePeople))
        .navigationBarTitleDisplayMode(.inline)
    }

    private func send(_ event: any ClubInvitePeopleEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Invite people") {
        SamplePages(Samples.clubInvitePeople) { state in NavigationStack { ClubInvitePeopleView(state: state) } }
    }
#endif
