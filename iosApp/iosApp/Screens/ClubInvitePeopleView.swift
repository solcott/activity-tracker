import SwiftUI

/// Invite people (clubs/club-invites, redesign-club-management D6), drawn from the states `ClubInvitePeoplePresenter` publishes: the
/// search (the system's, in the bar) and an optional message, then the people the athlete follows, or the search's matches, in
/// relationship sections, each with an outlined Invite that turns to Invited, or why they can't be invited in its place (Member, No
/// inbox). Without a session as the club, the page says where it can invite instead. What it says is Kotlin's.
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
        Group {
            if state.canInvite {
                list.searchable(
                    text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.clubInviteSearchHint))
            } else {
                List {
                    ClubSignInRows(signingIn: state.signingIn) { send(ClubInvitePeopleEvent.SignInAsClub.shared) }
                }
                .openPage()
            }
        }
        .follows(query, state: state.query)
        .pageTitle(Text(ClubInvitePeopleTexts.shared.title(clubName: state.clubName)))
    }

    private var list: some View {
        PagedList(
            state.results, of: ProfileViewBasic.self, errorKind: .SearchAthletes, id: { $0.did.value }, keepsTop: true,
            sections: { _ in sections }, open: true, retry: { send(ClubInvitePeopleEvent.Retry.shared) },
            loadMore: { send(ClubInvitePeopleEvent.LoadMore.shared) }
        ) {
            AppTextField(label: .clubInviteMessage, model: message, state: state.message, layout: .multiline)
                .fieldBox()
                .openRow(top: 12)
            if let error = state.error {
                ErrorMessage(error).listStatusRow()
            }
        } row: { athlete in
            PersonRow(athlete) { action(athlete) }
        } empty: {
            EmptyMessage(state.emptyText)
        }
    }

    /// The relationship groups, the first as far under the message as each is under the one before.
    private var sections: [PagedSection<ProfileViewBasic>] {
        var sections = PagedSection.people(state.sections)
        if !sections.isEmpty { sections[0].top = PageRhythm.sectionGap }
        return sections
    }

    /// Invite while it can be sent; Invited, Member or Needs to open Clubs first in its place otherwise.
    @ViewBuilder private func action(_ athlete: ProfileViewBasic) -> some View {
        let action = state.action(account: athlete)
        let label = ClubInvitePeopleTexts.shared.action(action: action)
        if action == .Invite {
            AppSecondaryButton(label, small: true) { send(ClubInvitePeopleEvent.Invite(did: athlete.did.value)) }
                .disabled(state.isBusy(did: athlete.did.value))
        } else {
            Text(label).personRowStatus().multilineTextAlignment(.trailing)
        }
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
