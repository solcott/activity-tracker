import SwiftUI

/// A club's page (clubs/club-page), drawn from the states `ClubPresenter` publishes: its cover and home-area mosaic, its avatar, name, sports and place, member count
/// and how to join, then About and Rules as cards, as the shared page lays them out (design D9). A club the AppView reads only in part
/// says so. What it says is Kotlin's (`ClubTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var confirmingLeave = false

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubEvent.Retry.shared) }) {
            if let club = state.view {
                page(club)
            }
        }
        // An approval, a new role or a member joining happens elsewhere; pulling reloads the club and the viewer's standing.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClub)) { send(ClubEvent.Retry.shared) }
        .navigationTitle(state.view?.basic.displayName ?? String(localized: .clubTitle))
        .navigationBarTitleDisplayMode(.inline)
        .alert(Text(.clubLeaveTitle(state.view?.basic.displayName ?? "")), isPresented: $confirmingLeave) {
            Button(role: .destructive) {
                send(ClubEvent.Leave.shared)
            } label: {
                Text(.clubLeave)
            }
            Button(role: .cancel) {
            } label: {
                Text(.actionCancel)
            }
        } message: {
            Text(.clubLeaveBody)
        }
    }

    /// One column, or on a wide window the identity and main action in a 400-point pane beside About, Rules and Members, as the shared
    /// page lays them out.
    @ViewBuilder
    private func page(_ club: ClubView) -> some View {
        if sizeClass == .regular {
            HStack(alignment: .top, spacing: 8) {
                ScrollView { identity(club).padding(16) }.frame(width: 400)
                ScrollView { details.padding(16) }.frame(maxWidth: 640)
            }
            .frame(maxWidth: .infinity)
            .background(Color(.systemGroupedBackground))
        } else {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    identity(club)
                    details
                }
                .padding(16)
            }
            .background(Color(.systemGroupedBackground))
        }
    }

    private func identity(_ club: ClubView) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubEvent.Retry.shared) }
            header(club.basic)
            mainAction
            if let error = state.error {
                ErrorMessage(error)
            }
            if let note = state.accessNote {
                Text(note).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 4)
            }
        }
    }

    private var details: some View {
        let rules = state.rules.elements(as: ClubRuleView.self)
        let members = state.members.elements(as: ClubMemberView.self)
        return VStack(alignment: .leading, spacing: 12) {
            if let about = state.about {
                SectionHeader(.clubAbout)
                AppCard { Text(about).frame(maxWidth: .infinity, alignment: .leading) }
            }
            if !rules.isEmpty {
                SectionHeader(.clubRules)
                AppCard {
                    VStack(alignment: .leading, spacing: 12) {
                        ForEach(Array(rules.enumerated()), id: \.offset) { index, rule in
                            VStack(alignment: .leading, spacing: 2) {
                                Text(verbatim: "\(index + 1). \(rule.title)").font(.subheadline.weight(.semibold))
                                Text(rule.text).foregroundStyle(.secondary)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            if !members.isEmpty {
                SectionHeader(.clubMembersTitle)
                AppCard {
                    VStack(alignment: .leading, spacing: 12) {
                        ForEach(members, id: \.actor.did.value) { member in memberRow(member) }
                    }
                }
            }
        }
    }

    /// A member: their picture, name and handle, opening their profile, with their role's badge.
    private func memberRow(_ member: ClubMemberView) -> some View {
        let name = AppPackage.getShownName(member.actor)
        return Button {
            send(ClubEvent.OpenMember(did: member.actor.did.value))
        } label: {
            HStack(spacing: 12) {
                Avatar(url: member.actor.avatar, name: name, size: 40)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: name).foregroundStyle(.primary)
                    Text(LabelText.shared.handle(handle: member.actor.handle.value)).font(.footnote).foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                if let role = state.memberRole(member: member) {
                    MarkBadge(text: role)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    /// The one way in or out, by membership (design D9): Join or Request to join as the primary; Requested with Cancel; a muted note
    /// for an invite-only club; Accept invite and Decline; or a member's quiet Member menu holding Leave, after Invite people and
    /// Manage club for owners, admins and moderators.
    @ViewBuilder
    private var mainAction: some View {
        let busy = state.acting
        switch state.action {
        case .Join:
            AppButton(.clubJoin, wide: true) { send(ClubEvent.Join.shared) }.disabled(busy)
        case .Request:
            AppButton(.clubRequest, wide: true) { send(ClubEvent.Join.shared) }.disabled(busy)
        case .Requested:
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(.clubRequested).font(.headline)
                    Spacer()
                    AppSecondaryButton(.clubCancelRequest) { send(ClubEvent.CancelRequest.shared) }.disabled(busy)
                }
                Text(.clubRequestedNote).font(.footnote).foregroundStyle(.secondary)
            }
        case .InviteOnly:
            Text(.clubInviteOnlyNote).foregroundStyle(.secondary)
        case .Invited:
            HStack(spacing: 8) {
                AppButton(.clubAcceptInvite, wide: true) { send(ClubEvent.AcceptInvite.shared) }
                AppTextButton(.clubInviteDecline) { send(ClubEvent.DeclineInvite.shared) }
            }
            .disabled(busy)
        case .SignInAgain:
            // A session from before clubs: why it can't join, with Sign in again in the action's place.
            if let notice = state.signInNotice {
                SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(ClubEvent.SignInAgain.shared) }.disabled(busy)
            }
        case .Member:
            Menu {
                if state.canInvite {
                    Button {
                        send(ClubEvent.InvitePeople.shared)
                    } label: {
                        Text(.clubInvitePeople)
                    }
                }
                if state.canManage {
                    Button {
                        send(ClubEvent.Manage.shared)
                    } label: {
                        Text(.clubManage)
                    }
                }
                Button(role: .destructive) {
                    confirmingLeave = true
                } label: {
                    Text(.clubLeave)
                }
            } label: {
                Label {
                    Text(.clubMember)
                } icon: {
                    Image(.chevronDown)
                }
                .labelStyle(.titleAndIcon)
            }
            .buttonStyle(.bordered)
            .disabled(busy)
        default:
            EmptyView()
        }
    }

    /// The cover and home-area mosaic with the avatar over its lower edge, then the name and the rest in a card; without a mosaic the
    /// avatar sits beside the name, as the shared header lays it out.
    private func header(_ club: ClubViewBasic) -> some View {
        let texts = ClubTexts.shared
        let mosaic = state.mosaic
        return VStack(alignment: .leading, spacing: 8) {
            if let mosaic {
                ClubHeaderMosaic(mosaic: mosaic)
                    .padding(.bottom, Self.avatarOverlap)
                    .overlay(alignment: .bottomLeading) {
                        Avatar(url: club.avatar, name: club.displayName, size: Self.avatarSize)
                            .overlay(Circle().stroke(Color(.systemBackground), lineWidth: 3))
                            .padding(.leading, 16)
                    }
            }
            AppCard {
                HStack(alignment: .top, spacing: 16) {
                    if mosaic == nil {
                        Avatar(url: club.avatar, name: club.displayName, size: Self.avatarSize)
                    }
                    VStack(alignment: .leading, spacing: 4) {
                        Text(club.displayName).font(.title2.weight(.semibold))
                        if let summary = texts.summary(club: club) {
                            Text(summary).foregroundStyle(.secondary)
                        }
                        if let members = state.membersText {
                            Text(members)
                        }
                        FlowRow(spacing: 6) {
                            if let role = state.viewerRole { MarkBadge(text: role) }
                            MarkBadge(text: texts.joinPolicy(club: club))
                            if let visibility = texts.visibility(club: club) { MarkBadge(text: visibility) }
                        }
                    }
                    Spacer(minLength: 0)
                }
            }
        }
    }

    private static let avatarSize: CGFloat = 64
    private static let avatarOverlap: CGFloat = 32

    private func send(_ event: any ClubEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Club") {
        SamplePages(Samples.club) { state in NavigationStack { ClubPage(state: state) } }
    }

    #Preview("Limited and private") {
        SamplePages(Samples.clubVariants) { state in NavigationStack { ClubPage(state: state) } }
    }
#endif
