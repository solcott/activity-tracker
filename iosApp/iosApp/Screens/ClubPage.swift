import SwiftUI

/// A club's page (clubs/club-page, clubs/club-feed), drawn from the states `ClubPresenter` publishes, as the shared page lays it out
/// (design D9). About: its cover and home-area mosaic, then its avatar, name, sports and place, member count with faces and how to join,
/// then About, Rules and Members as cards. Feed, where members land: the header folded into one identity row, the Feed and About picker
/// under it (pinning under the bar once scrolled away), and the members' activities the viewer may see as native cards a page at a
/// time. A club the AppView reads only in part says so. What it says is Kotlin's (`ClubTexts`, `ClubPageTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var confirmingLeave = false
    /// Whether the header card has scrolled out of view, when the bar takes the club's name.
    @State private var headerGone = false
    /// Whether Feed's own Feed and About row has scrolled away, when a copy pins under the bar.
    @State private var pickerGone = false
    /// The page's width, for the 840-point breakpoint the shared page lays out by.
    @State private var width: CGFloat = 0

    /// Whether the identity shows in a pane beside the page: a regular width of 840 points or more, as the shared page's Expanded.
    private var wide: Bool { sizeClass == .regular && width >= 840 }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubEvent.Retry.shared) }) {
            if let club = state.view {
                if state.tab == .Feed {
                    feedPage(club)
                } else {
                    page(club)
                }
            }
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
        // An approval, a new role or a member joining happens elsewhere; pulling reloads the club and the viewer's standing.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClub)) { send(ClubEvent.Retry.shared) }
        .navigationTitle(title)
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

    /// The bar's title: empty while the header card shows the name, the name once it has scrolled away, and Club before it loads.
    private var title: String {
        guard let name = state.view?.basic.displayName else { return String(localized: .clubTitle) }
        return headerGone ? name : ""
    }

    /// Feed: a list of the members' activities under the folded header, the picker pinned under the bar; on a wide window the full
    /// identity stays in a 400-point pane beside it, as on About.
    @ViewBuilder
    private func feedPage(_ club: ClubView) -> some View {
        if wide {
            HStack(alignment: .top, spacing: 8) {
                ScrollView { identity(club).padding(16) }.frame(width: 400)
                feedList(compact: false).frame(maxWidth: 640)
            }
            .frame(maxWidth: .infinity)
            .background(Color(.systemGroupedBackground))
        } else {
            feedList(compact: true)
        }
    }

    private func feedList(compact: Bool) -> some View {
        PagedList(
            // The identity row and the picker stay over a first load or failure, so About is always one tap away.
            state.feed, of: ActivityView.self, errorKind: .LoadClubFeed, id: { $0.uri.value }, keepsTop: true,
            retry: { send(ClubEvent.RetryFeed.shared) }, loadMore: { send(ClubEvent.LoadMoreFeed.shared) }
        ) {
            if compact {
                compactHeader.listStatusRow()
                tabPicker
                    .onScrollVisibilityChange(threshold: 0.99) { visible in pickerGone = !visible }
                    .listStatusRow()
                if state.action != .Member {
                    mainAction.listStatusRow()
                }
                if let error = state.error {
                    ErrorMessage(error, layout: .row).listStatusRow()
                }
                if let note = state.accessNote {
                    Text(note).font(.footnote).foregroundStyle(.secondary).listStatusRow()
                }
            } else if let error = state.error {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
        } row: { activity in
            ActivityCardView(activity: activity, viewerDid: state.viewerDid, revealed: state.revealed) {
                send(ClubEvent.Activity(event: $0))
            }
        } after: {
            EmptyView()
        } empty: {
            EmptyMessage(ClubPageTexts.shared.feedEmpty)
        }
        .cardSpacing()
        // Beside the identity pane the picker heads the list; folded, it follows the identity row and a copy pins under the bar once it
        // scrolls away, over the list so nothing moves.
        .safeAreaInset(edge: .top, spacing: 0) {
            if !compact {
                pinnedPicker
            }
        }
        .overlay(alignment: .top) {
            if compact && pickerGone {
                pinnedPicker
            }
        }
    }

    private var pinnedPicker: some View {
        tabPicker
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity)
            .background(.bar)
    }

    /// The header folded for Feed: the avatar, the name and the place with the member count on one row, the Member menu at its end.
    private var compactHeader: some View {
        HStack(spacing: 12) {
            if let basic = state.view?.basic {
                Avatar(url: basic.avatar, name: basic.displayName, size: Self.compactAvatarSize)
                VStack(alignment: .leading, spacing: 2) {
                    Text(basic.displayName).font(.headline).lineLimit(2)
                    if let line = ClubPageTexts.shared.compactLine(state: state) {
                        Text(line).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                // The name and its line take the room first; the menu stays one compact line at the trailing edge.
                .frame(maxWidth: .infinity, alignment: .leading)
                .layoutPriority(1)
                if state.action == .Member {
                    mainAction.controlSize(.small).fixedSize()
                }
            }
        }
        // The bar takes the name once this row has scrolled out of view.
        .onScrollVisibilityChange(threshold: 0.01) { visible in headerGone = !visible }
    }

    /// The Feed and About choice, a segmented picker as the profile's; none when Feed isn't offered.
    @ViewBuilder
    private var tabPicker: some View {
        if state.canReadFeed {
            Picker(selection: Binding(get: { state.tab }, set: { send(ClubEvent.SelectTab(tab: $0)) })) {
                ForEach([ClubTab.Feed, ClubTab.About], id: \.self) { tab in
                    Text(ClubPageTexts.shared.tab(tab: tab)).tag(tab)
                }
            } label: {
                EmptyView()
            }
            .pickerStyle(.segmented)
        }
    }

    /// One column, or on a wide window the identity and main action in a 400-point pane beside About, Rules and Members, as the shared
    /// page lays them out.
    @ViewBuilder
    private func page(_ club: ClubView) -> some View {
        if wide {
            HStack(alignment: .top, spacing: 8) {
                ScrollView { identity(club).padding(16) }.frame(width: 400)
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        tabPicker
                        details
                    }
                    .padding(16)
                }
                .frame(maxWidth: 640)
            }
            .frame(maxWidth: .infinity)
            .background(Color(.systemGroupedBackground))
        } else {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    identity(club)
                    tabPicker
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
                                Text(ClubPageTexts.shared.ruleHeading(index: Int32(index), title: rule.title)).font(
                                    .subheadline.weight(.semibold))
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
        PersonRow(
            member.actor, badge: state.memberRole(member: member),
            opens: { send(ClubEvent.OpenMember(did: member.actor.did.value)) })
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
                // Whether this club's feed shows the member's activities, saved at once (clubs/club-feed).
                if let shown = state.shownHere {
                    Toggle(isOn: Binding(get: { shown }, set: { send(ClubEvent.SetShownHere(show: $0)) })) {
                        Text(ClubPageTexts.shared.showMineHere)
                    }
                }
                Button(role: .destructive) {
                    confirmingLeave = true
                } label: {
                    Text(.clubLeave)
                }
            } label: {
                // The title then a small chevron, as the shared menu button reads, so the folded identity row keeps its room.
                HStack(spacing: 4) {
                    Text(.clubMember)
                    Image(.chevronDown).imageScale(.small).accessibilityHidden(true)
                }
            }
            .buttonStyle(.bordered)
            .disabled(busy)
        default:
            EmptyView()
        }
    }

    /// The cover and home-area mosaic, then a card with the avatar beside the name, sports and place, member count with up to five
    /// members' faces, how to join and the visibility; without a mosaic, the card alone, as the shared header lays it out.
    private func header(_ club: ClubViewBasic) -> some View {
        let texts = ClubTexts.shared
        return VStack(alignment: .leading, spacing: 8) {
            if let mosaic = state.mosaic {
                ClubHeaderMosaic(mosaic: mosaic)
            }
            AppCard {
                HStack(alignment: .top, spacing: 16) {
                    Avatar(url: club.avatar, name: club.displayName, size: Self.avatarSize)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(club.displayName).font(.title2.weight(.semibold))
                        if let summary = texts.summary(club: club) {
                            Text(summary).foregroundStyle(.secondary)
                        }
                        if let members = state.membersText {
                            memberCount(members)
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
            // The bar takes the name once this card has scrolled out of view.
            .onScrollVisibilityChange(threshold: 0.01) { visible in headerGone = !visible }
        }
    }

    /// The member count with the first members' faces, up to five, overlapping beside it. The faces are decorative: the count says it.
    private func memberCount(_ count: any AppText) -> some View {
        let faces = Array(state.members.elements(as: ClubMemberView.self).prefix(Self.maxFaces))
        return HStack(spacing: 8) {
            if !faces.isEmpty {
                HStack(spacing: -Self.faceTuck) {
                    ForEach(faces, id: \.actor.did.value) { member in
                        Avatar(url: member.actor.avatar, name: AppPackage.getShownName(member.actor), size: Self.faceSize)
                            // Ringed in the card's colour, so each face reads apart from the one it overlaps.
                            .overlay(Circle().stroke(Color(.secondarySystemGroupedBackground), lineWidth: 2))
                    }
                }
                .accessibilityHidden(true)
            }
            Text(count)
        }
    }

    private static let maxFaces = 5
    private static let faceSize: CGFloat = 28
    private static let faceTuck: CGFloat = 6
    private static let avatarSize: CGFloat = 64
    private static let compactAvatarSize: CGFloat = 40

    private func send(_ event: any ClubEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Club") {
        SamplePages(Samples.club) { state in NavigationStack { ClubPage(state: state) } }
    }

    #Preview("Feed") {
        SamplePages(Samples.clubFeed) { state in NavigationStack { ClubPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Limited and private") {
        SamplePages(Samples.clubVariants) { state in NavigationStack { ClubPage(state: state) } }
    }
#endif
