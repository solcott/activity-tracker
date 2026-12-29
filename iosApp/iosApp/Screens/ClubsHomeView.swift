import SwiftUI

/// The Clubs tab (clubs/club-page, redesign-clubs-home design D1, D8), drawn from the states `ClubsHomePresenter` publishes: the large
/// title with Search in the bar, a segmented picker between Your clubs and Discover leading each view's list, on the open page (`openPage`).
/// - **Your clubs:** the invite row as a section of its own while any invite waits (opening the Inbox), Coming up (the next
///   events across the athlete's clubs, each naming its club), "Your clubs (n)" over the athlete's clubs with those asked to
///   join last, marked Pending.
/// - **Discover:** club search, the host's sub-screen (`ClubDiscoverView`, which the search page draws too).
///
/// Create club is the bar's add button beside Search, in both views.
///
/// A new athlete's views lead with a notice on what clubs are, and a session that must sign in again shows that notice instead, with no
/// Create club (design D6, D7). What each row says is Kotlin's (`ClubTexts`, `ClubsHomeState`), shared with the Compose tab.
struct ClubsHomeView: View {
    let state: ClubsHomeState
    /// Discover's state where no host runs it (previews and snapshots); never given in the app.
    var discoverSample: ClubDiscoverState?
    @Environment(\.tabRoot) private var inSky
    @State private var sky = TabSky()

    var body: some View {
        Group {
            switch state.view {
            case .Discover: discover
            default: yours
            }
        }
        .followsTabSky(sky)
        .tabSky(sky, shows: inSky, ground: Color(.systemBackground))
        .pageTitle(Text(.clubsTitle), titleShown: !inSky || sky.titleGone, onSky: inSky) {
            AppIconButton(.search, label: .clubsSearchAction) { send(ClubsHomeEvent.Search.shared) }
            // Creating a club is rare, so it waits in the bar, in reach however many clubs the list holds (DESIGN.md "Create actions").
            if state.canCreate {
                AppIconButton(.add, label: .clubsCreate) { send(ClubsHomeEvent.Create.shared) }
            }
        }
    }

    // MARK: The views

    private static let pickerFoot: CGFloat = 4

    /// The two views, Kotlin's labels in its order, leading each view's list in every load state, so the athlete can switch while Your
    /// clubs loads or after it failed.
    private var picker: some View {
        let views: [ClubsView] = [.Yours, .Discover]
        return Picker(
            selection: Binding(
                get: { state.view == .Discover ? 1 : 0 },
                set: { send(ClubsHomeEvent.ViewChosen(view: $0 == 1 ? .Discover : .Yours)) }
            )
        ) {
            ForEach(Array(views.enumerated()), id: \.offset) { index, view in
                Text(state.viewLabel(view: view)).tag(index)
            }
        } label: {
            EmptyView()
        }
        .segmentedChoice()
        .openRow(top: PageRhythm.gutter, bottom: Self.pickerFoot)
    }

    /// What leads each view under the picker: signing in again, or what clubs are for a new athlete.
    @ViewBuilder private var intro: some View {
        if inSky {
            TabSkyRow { TabSkyScene(sky: sky, title: Text(.clubsTitle), height: 88, inset: $0) }
        }
        picker
        if let notice = state.signInNotice {
            SignInAgainNoticeRow(notice: notice) { send(ClubsHomeEvent.SignInAgain.shared) }.listStatusRow()
        } else if state.isNew {
            NoticeCard(title: Text(.clubsTitle), line: Text(.clubsEmpty)) { EmptyView() }.listStatusRow()
        }
    }

    /// Coming up (add-club-events, design D4): the next events across the athlete's clubs, each naming its club; nothing with none.
    @ViewBuilder private var comingUp: some View {
        let events = state.comingUp.elements(as: UpcomingClubEvent.self)
        if !events.isEmpty {
            OpenGroup(top: PageRhythm.top(first: state.inviteTitle == nil, titled: true)) {
                ForEach(events, id: \.event.uri.value) { upcoming in
                    ClubEventCardView(event: upcoming.event, club: upcoming.club) {
                        send(state.openEvent(upcoming: upcoming))
                    }
                }
            } heading: {
                SectionHeader(ClubEventTexts.shared.comingUp)
            }
        }
    }

    /// Your clubs: one list whose picker stays while the first load runs or fails (ui/content-loading), as the feed keeps its filters.
    private var yours: some View {
        let retry = { send(ClubsHomeEvent.Retry.shared) }
        return List {
            intro
            ContentStateRows(state.content, errorKind: .LoadClubs, retry: retry) {
                // The clubs are read from the state's typed getters, never from the content's erased value.
                RefreshStatusView(state: state.content, errorKind: .LoadClubs, retry: retry).listStatusRow()
                if let title = state.inviteTitle {
                    // With the picker's own foot, a group's gap.
                    OpenGroup(top: PageRhythm.groupGap - Self.pickerFoot) {
                        InviteRow(state: state, title: title) { send(ClubsHomeEvent.OpenInvites.shared) }
                    }
                }
                comingUp
                yourClubs
            }
        }
        .openPage()
        // Reloads the clubs, invites and requests: an invite or an approval arrives from someone else.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClubs), refresh: retry)
    }

    /// "Your clubs (n)": the athlete's clubs with their role, then those asked to join, marked Pending.
    @ViewBuilder private var yourClubs: some View {
        if let heading = state.yoursHeading {
            let first = state.inviteTitle == nil && state.comingUp.elements(as: UpcomingClubEvent.self).isEmpty
            OpenGroup(top: PageRhythm.top(first: first, titled: true)) {
                ForEach(state.clubs.elements(as: ClubViewBasic.self), id: \.did.value) { club in
                    ClubRow(club: club, kind: .Member) { open(club) }
                }
                ForEach(state.requested.elements(as: ClubViewBasic.self), id: \.did.value) { club in
                    ClubRow(club: club, kind: .Requested) { open(club) }
                }
            } heading: {
                SectionHeader(heading)
            }
        }
    }

    private var discover: some View {
        ClubDiscoverHost(
            screen: state.discover, sample: discoverSample, open: { send(ClubsHomeEvent.Open(club: $0)) },
            content: discoverView
        )
    }

    private func discoverView(_ discover: ClubDiscoverState) -> some View {
        ClubDiscoverView(state: discover, focus: state.focusSearch, focused: { send(ClubsHomeEvent.SearchFocused.shared) }) {
            intro
        }
    }

    private func open(_ club: ClubViewBasic) {
        send(ClubsHomeEvent.Open(club: club.did.value))
    }

    private func send(_ event: any ClubsHomeEvent) {
        state.eventSink(event)
    }
}

/// The invites waiting (design D3), in the Inbox's quiet tint: one invite's club avatar, name, and sports and member count, or several
/// clubs' first three avatars overlapped and their count, with one filled View. It and the whole row open the Inbox, where invites are
/// answered, and it reads as one element ("Invite from Sandy Trail Runners, View").
private struct InviteRow: View {
    let state: ClubsHomeState
    let title: any AppText
    let open: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            avatars
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.body.weight(.semibold)).lineLimit(2)
                if let line = state.inviteLine {
                    Text(line).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            AppButton(state.inviteView, small: true, action: open)
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: open)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(state.inviteLabel.map { Text($0) } ?? Text(title))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(.default, open)
        .rowBand(Color.accentColor.opacity(0.12))
    }

    /// One club's avatar, or up to three overlapped, each ringed in the row's background so the edges read.
    @ViewBuilder private var avatars: some View {
        let clubs = state.inviteClubs.elements(as: ClubViewBasic.self)
        if clubs.count == 1, let club = clubs.first {
            ClubAvatar(club: club)
        } else {
            AvatarStack(
                clubs, id: \.did.value, overlap: 8, ring: ClubAvatar.shape(32),
                ringColor: Color(.systemBackground)
            ) { club in
                ClubAvatar(club: club, size: 32)
            }
        }
    }
}

#if DEBUG
    #Preview("Clubs") {
        SamplePages(Samples.clubsHome) { state in
            NavigationStack { ClubsHomeView(state: state, discoverSample: Samples.clubsDiscover).environment(\.tabRoot, true) }
        }
    }

    #Preview("Invites, a new athlete, Discover") {
        SamplePages(Samples.clubsHomeVariants) { state in
            NavigationStack { ClubsHomeView(state: state, discoverSample: Samples.clubsDiscover).environment(\.tabRoot, true) }
        }
    }
#endif
