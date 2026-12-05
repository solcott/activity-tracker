import SwiftUI

/// The Clubs tab (clubs/club-page, redesign-clubs-home design D1, D8), drawn from the states `ClubsHomePresenter` publishes: the large
/// title with Search in the bar, a segmented picker between Your clubs and Discover leading each view's grouped list.
/// - **Your clubs:** the invite row as a section of its own while any invite waits (opening the Inbox), Coming up's place (filled by
///   add-club-events), "Your clubs (n)" over the athlete's clubs with those asked to join last, marked Pending, then Create club.
/// - **Discover:** club search, the host's sub-screen (`ClubDiscoverView`, which the search page draws too), then Create club.
///
/// A new athlete's views lead with a notice on what clubs are, and a session that must sign in again shows that notice instead, with no
/// Create club (design D6, D7). What each row says is Kotlin's (`ClubTexts`, `ClubsHomeState`), shared with the Compose tab.
struct ClubsHomeView: View {
    let state: ClubsHomeState
    /// Discover's state where no host runs it (previews and snapshots); never given in the app.
    var discoverSample: ClubDiscoverState?
    @Environment(\.hostRecord) private var record

    var body: some View {
        Group {
            switch state.view {
            case .Discover: discover
            default: yours
            }
        }
        .pageTitle(Text(.clubsTitle)) {
            AppIconButton(.search, label: .clubsSearchAction) { send(ClubsHomeEvent.Search.shared) }
        }
    }

    // MARK: The views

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
        .pickerStyle(.segmented)
        .listStatusRow()
    }

    /// What leads each view under the picker: signing in again, or what clubs are for a new athlete.
    @ViewBuilder private var intro: some View {
        picker
        if let notice = state.signInNotice {
            SignInAgainNoticeRow(notice: notice) { send(ClubsHomeEvent.SignInAgain.shared) }.listStatusRow()
        } else if state.isNew {
            NoticeCard(title: Text(.clubsTitle), line: Text(.clubsEmpty)) { EmptyView() }.listStatusRow()
        }
    }

    /// Your clubs: one list whose picker stays while the first load runs or fails (ui/content-loading), as the feed keeps its filters.
    private var yours: some View {
        let shown = ContentShown.Companion.shared.of(state: state.content, errorKind: .LoadClubs)
        let retry = { send(ClubsHomeEvent.Retry.shared) }
        return List {
            intro
            switch shown.sealedType() {
            case .progress:
                FirstLoadStatus(error: nil, inList: true, retry: retry)
            case .failure(let failure):
                FirstLoadStatus(error: failure.value.error, inList: true, retry: retry)
            case .content:
                // The clubs are read from the state's typed getters, never from the content's erased value.
                RefreshStatusView(state: state.content, errorKind: .LoadClubs, retry: retry).listStatusRow()
                if let title = state.inviteTitle {
                    Section { InviteRow(state: state, title: title) { send(ClubsHomeEvent.OpenInvites.shared) } }
                }
                // Coming up (add-club-events, design D4) takes its place here, between the invites and the athlete's clubs.
                yourClubs
                if state.canCreate {
                    CreateClubRow { send(ClubsHomeEvent.Create.shared) }
                }
            }
        }
        .listStyle(.insetGrouped)
        // Reloads the clubs, invites and requests: an invite or an approval arrives from someone else.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClubs), refresh: retry)
    }

    /// "Your clubs (n)": the athlete's clubs with their role, then those asked to join, marked Pending.
    @ViewBuilder private var yourClubs: some View {
        if let heading = state.yoursHeading {
            Section {
                ForEach(state.clubs.elements(as: ClubViewBasic.self), id: \.did.value) { club in
                    ClubRow(club: club, kind: .Member) { open(club) }
                }
                ForEach(state.requested.elements(as: ClubViewBasic.self), id: \.did.value) { club in
                    ClubRow(club: club, kind: .Requested) { open(club) }
                }
            } header: {
                SectionHeader(heading)
            }
        }
    }

    @ViewBuilder private var discover: some View {
        if let record {
            SubScreenView(record, screen: state.discover, outerEvent: discovered) { (discover: ClubDiscoverState) in
                discoverView(discover)
            }
        } else if let discoverSample {
            discoverView(discoverSample)
        }
    }

    private func discoverView(_ discover: ClubDiscoverState) -> some View {
        ClubDiscoverView(state: discover, focus: state.focusSearch, focused: { send(ClubsHomeEvent.SearchFocused.shared) }) {
            intro
        }
    }

    private func discovered(_ event: any SubCircuitOuterEvent) {
        if let open = event as? ClubDiscoverOuterEvent.Open {
            send(ClubsHomeEvent.Open(club: open.club))
        } else if event is ClubDiscoverOuterEvent.Create {
            send(ClubsHomeEvent.Create.shared)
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
        .listRowBackground(Color.accentColor.opacity(0.12))
    }

    /// One club's avatar, or up to three overlapped, each ringed in the row's background so the edges read.
    @ViewBuilder private var avatars: some View {
        let clubs = state.inviteClubs.elements(as: ClubViewBasic.self)
        if clubs.count == 1, let club = clubs.first {
            ClubAvatar(club: club)
        } else {
            HStack(spacing: -8) {
                ForEach(clubs, id: \.did.value) { club in
                    ClubAvatar(club: club, size: 32)
                        .overlay(
                            RoundedRectangle(cornerRadius: 32 * 0.3, style: .continuous).stroke(Color(.systemBackground), lineWidth: 2))
                }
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
