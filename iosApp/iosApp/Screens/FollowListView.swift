import SwiftUI

/// Who follows an athlete, or who they follow (graph/follow-requests, graph/people-lists), drawn from the states `FollowListPresenter`
/// publishes, a page at a time: the accounts by their relationship to the viewer (Mutual, Follows you, You follow, Others), each section
/// with how many of its accounts are loaded, each account a `PersonRow` opening its profile, with Follow, Following or Requested at its
/// trailing edge, and Remove beside it on the athlete's own followers while they approve followers. The sections, the words, the load
/// error and when a write is in flight are Kotlin's (`FollowListState.sections`, `FollowListTexts`, `RowFollows`), shared with the
/// Compose page, so a row followed here stays in its section until the list loads again. It is pushed over the profile it was opened from.
struct FollowListView: View {
    let state: FollowListState
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        PagedList(
            state.accounts, of: ProfileViewBasic.self, errorKind: state.loadErrorKind, id: { $0.did.value },
            sections: { _ in sections }, retry: { send(FollowListEvent.Retry.shared) },
            loadMore: { send(FollowListEvent.LoadMore.shared) }
        ) {
            // Why the last removal or follow failed, over the accounts, which stay.
            if let error = state.actionError {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
        } row: { account in
            row(account)
        } empty: {
            EmptyMessage(FollowListTexts.shared.empty(kind: state.kind))
        }
        .pageTitle(
            Text(FollowListTexts.shared.title(kind: state.kind)),
            subtitle: FollowListTexts.shared.subtitle(subject: state.subject).map { Text($0) })
    }

    /// The relationship sections Kotlin made of the loaded accounts, each under its heading and count.
    private var sections: [PagedSection<ProfileViewBasic>] {
        state.sections.elements(as: PeopleGroup.self).map { group in
            PagedSection(id: group.section.description, title: Text(group.title), items: group.accounts.elements(as: ProfileViewBasic.self))
        }
    }

    private func row(_ account: ProfileViewBasic) -> some View {
        PersonRow(
            account, activity: PeopleTexts.shared.latestActivity(account: account, now: clock.now, units: stats.units),
            opens: { send(FollowListEvent.Open(did: account.did)) }
        ) {
            HStack(spacing: 8) {
                PersonFollowButton(account: account, follows: state.follows)
                if state.canRemove {
                    AppIconButton(.close, label: FollowListTexts.shared.remove(account: account)) {
                        send(FollowListEvent.Remove(did: account.did))
                    }
                    .disabled(state.isRemoving(account: account))
                }
            }
        }
    }

    private func send(_ event: any FollowListEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Followers") {
        SamplePages(Samples.followList) { state in NavigationStack { FollowListView(state: state) }.environment(\.clock, Samples.clock) }
    }

    #Preview("Following and removing, beyond loading") {
        SamplePages(Samples.followListVariants) { state in
            NavigationStack { FollowListView(state: state) }.environment(\.clock, Samples.clock)
        }
    }
#endif
