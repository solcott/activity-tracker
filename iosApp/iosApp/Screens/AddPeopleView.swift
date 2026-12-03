import SwiftUI

/// The people the athlete added to their own activity, and adding more of their followers (feed/activity-invites), drawn from the states
/// `AddPeoplePresenter` publishes: the explanation of what people added can see, On this activity with each one added (picture, name and
/// handle, Pending or Joined, and Cancel or Remove), then a search over Your followers and each one it finds with Add, a line and Clear
/// search when it finds none, and the notes and notices the shared page shows. What each says, which followers the search finds and when
/// a button can be used are Kotlin's (`AddPeopleState`, `AddPeopleTexts`, `SignInAgainNotice`), shared with the Compose page. It is pushed
/// over the athlete's own activity.
struct AddPeopleView: View {
    let state: AddPeopleState

    /// The search's text, kept on the presenter's field so it filters the followers there.
    @State private var query: TextFieldModel

    init(state: AddPeopleState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        // The lists are read from the state's typed getters, never from the content's erased value.
        ContentStateView(state.content, errorKind: .LoadInvitees, retry: { send(AddPeopleEvent.Retry.shared) }) {
            let followers = state.followers.elements(as: ProfileViewBasic.self)
            let list = list(
                invitees: state.invitees.elements(as: InviteeView.self),
                followers: followers,
                shown: state.shownFollowers.elements(as: ProfileViewBasic.self))
            if followers.isEmpty {
                list
            } else {
                list.searchable(
                    text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.addPeopleSearch))
            }
        }
        .follows(query, state: state.query)
        .pageTitle(Text(.addPeopleTitle))
    }

    private func list(invitees: [InviteeView], followers: [ProfileViewBasic], shown: [ProfileViewBasic]) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadInvitees) { send(AddPeopleEvent.Retry.shared) }
                .listStatusRow()
            // What adding someone shares, first, as the shared page puts it, so it reads before either list.
            Explanation(line: Text(.addPeopleNotice), more: Text(.addPeopleNoticeMore)).listStatusRow()
            if let notice = state.notice {
                SignInAgainNoticeRow(notice: notice) { send(AddPeopleEvent.SignInAgain.shared) }.listStatusRow()
            }
            if !invitees.isEmpty {
                Section {
                    ForEach(invitees, id: \.invitee.did.value) { invitee in inviteeRow(invitee) }
                } header: {
                    SectionHeader(Text(.addPeopleOnActivity))
                }
            }
            Section {
                if followers.isEmpty {
                    Text(.addPeopleNoFollowers).foregroundStyle(.secondary)
                } else if state.noMatch {
                    HStack {
                        Text(AddPeopleTexts.shared.noMatch(searched: state.searched)).foregroundStyle(.secondary)
                        Spacer(minLength: 8)
                        AppTextButton(.searchClear) { query.edit("") }
                    }
                }
                ForEach(shown, id: \.did.value) { follower in followerRow(follower) }
            } header: {
                SectionHeader(Text(.addPeopleFollowers))
            } footer: {
                if state.full {
                    Text(.addPeopleFull)
                }
            }
        }
        .listStyle(.insetGrouped)
    }

    /// Someone added: Pending or Joined, before Cancel or Remove. The row opens nothing, as the shared one.
    private func inviteeRow(_ invitee: InviteeView) -> some View {
        let texts = AddPeopleTexts.shared
        return AccountRow(invitee.invitee) {
            HStack(spacing: 8) {
                Text(texts.status(invitee: invitee)).font(.subheadline).foregroundStyle(.secondary)
                AppSecondaryButton(texts.remove(invitee: invitee), small: true) { send(AddPeopleEvent.Remove(invitee: invitee)) }
                    .disabled(!state.canRemove(invitee: invitee))
            }
        }
    }

    private func followerRow(_ follower: ProfileViewBasic) -> some View {
        AccountRow(follower) {
            AppSecondaryButton(.addPeopleAdd, small: true) { send(AddPeopleEvent.Add(did: follower.did)) }
                .disabled(!state.canAdd(follower: follower))
        }
    }

    private func send(_ event: any AddPeopleEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Add people") {
        SamplePages(Samples.addPeople) { state in NavigationStack { AddPeopleView(state: state) } }
    }

    #Preview("Pending, busy, full and notices, beyond loading") {
        SamplePages(Samples.addPeopleVariants) { state in NavigationStack { AddPeopleView(state: state) } }
    }
#endif
