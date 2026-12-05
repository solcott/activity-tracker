import SwiftUI
import UIKit

/// A club's page (clubs/club-page, clubs/club-feed), drawn from the states `ClubPresenter` publishes, as the shared page lays it out
/// (design D9). About: its cover and home-area mosaic, then its avatar, name, sports and place, member count with faces and how to join,
/// then About, Rules and Members as cards. Feed, where members land: the header folded into one identity row, the Feed and About picker
/// under it (pinning under the bar once scrolled away), and the members' activities the viewer may see as native cards a page at a
/// time. Discussions lists the members' threads (`ClubDiscussions.swift`). A club the AppView reads only in part says so. What it says is
/// Kotlin's (`ClubTexts`, `ClubPageTexts`, `ClubDiscussionTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState
    @Environment(\.stats) private var shownStats
    @Environment(\.clock) private var clock
    @State private var confirmingLeave = false
    /// Whether the header card has scrolled out of view, when the bar takes the club's name.
    @State private var headerGone = false
    /// Whether Feed's own Feed and About row has scrolled away, when a copy pins under the bar.
    @State private var pickerGone = false
    /// The page's size, for whether a side pane fits.
    @State private var size: CGSize = .zero

    /// Whether the identity shows in a pane beside the page (`SidePane.fits`), as the shared page's Expanded.
    private var wide: Bool { SidePane.fits(size) }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubEvent.Retry.shared) }) {
            if let club = state.view {
                if state.tab != .About {
                    listPage(club)
                } else {
                    page(club)
                }
            }
        }
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: {
            size = $0
        }
        // An approval, a new role or a member joining happens elsewhere; pulling reloads the club and the viewer's standing.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClub)) { send(ClubEvent.Retry.shared) }
        .clubThreadSheet(state.compose)
        .clubSeriesSheet(state)
        // The club's rules to agree to before joining (clubs/club-moderation).
        .sheet(isPresented: .shown(state.rulesOpen) { send(ClubEvent.CloseRules.shared) }) { ClubRulesSheet(state: state) }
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
        // Asked once, on first being a member of a club that shows its members; each answer closes it.
        .alert(
            Text(ClubPageTexts.shared.listingAskTitle),
            isPresented: Binding(get: { state.askingListing }, set: { _ in })
        ) {
            Button {
                send(ClubEvent.AnswerListing(show: true))
            } label: {
                Text(ClubPageTexts.shared.listingAskShow)
            }
            Button(role: .cancel) {
                send(ClubEvent.AnswerListing(show: false))
            } label: {
                Text(ClubPageTexts.shared.listingAskNotNow)
            }
        } message: {
            Text(ClubPageTexts.shared.listingAskBody(state: state))
        }
    }

    /// The bar's title: empty while the header card shows the name, the name once it has scrolled away, and Club before it loads.
    private var title: String {
        guard let name = state.view?.basic.displayName else { return String(localized: .clubTitle) }
        return headerGone ? name : ""
    }

    /// Feed, Discussions and Stats: a list under the folded header, the picker pinned under the bar; on a wide window the full identity stays in a
    /// 400-point pane beside it, as on About.
    @ViewBuilder
    private func listPage(_ club: ClubView) -> some View {
        if wide {
            HStack(alignment: .top, spacing: 8) {
                ScrollView { identity(club).padding(16) }.frame(width: SidePane.width)
                tabList(compact: false).frame(maxWidth: 640)
            }
            .frame(maxWidth: .infinity)
            .background(Color(.systemGroupedBackground))
        } else {
            tabList(compact: true)
        }
    }

    /// The shown view's list, with the picker pinned under the bar beside the identity pane, or once its own row has scrolled away.
    @ViewBuilder
    private func tabList(compact: Bool) -> some View {
        Group {
            if state.tab == .Stats {
                statsList(compact: compact)
            } else if state.tab == .Discussions {
                discussionsList(compact: compact)
            } else if state.tab == .Events {
                eventsList(compact: compact)
            } else {
                feedList(compact: compact)
            }
        }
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

    /// The rows over either list: folded, the identity row, the picker, the main action, what failed and the access note.
    @ViewBuilder
    func topRows(compact: Bool) -> some View {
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
    }

    private func feedList(compact: Bool) -> some View {
        PagedList(
            // The identity row and the picker stay over a first load or failure, so About is always one tap away.
            state.feed, of: ActivityView.self, errorKind: .LoadClubFeed, id: { $0.uri.value }, keepsTop: true,
            retry: { send(ClubEvent.RetryFeed.shared) }, loadMore: { send(ClubEvent.LoadMoreFeed.shared) }
        ) {
            topRows(compact: compact)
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

    /// The Feed, Events, Discussions, Stats and About choice as a row of capsules that scrolls sideways when they don't fit, the chosen
    /// one scrolled into view (as the shared `AppViewRow`), Discussions counting what's new; none when no view but About is offered.
    @ViewBuilder
    private var tabPicker: some View {
        let tabs = [ClubTab.Feed, ClubTab.Events, ClubTab.Discussions, ClubTab.Stats, ClubTab.About].filter { state.offers(tab: $0) }
        if !tabs.isEmpty {
            ClubViewRow(
                titles: tabs.map { AppStrings.string(state.tabLabel(tab: $0)) }, selected: tabs.firstIndex(of: state.tab) ?? 0
            ) { send(ClubEvent.SelectTab(tab: tabs[$0])) }
        }
    }

    /// One column, or on a wide window the identity and main action in a 400-point pane beside About, Rules and Members, as the shared
    /// page lays them out.
    @ViewBuilder
    private func page(_ club: ClubView) -> some View {
        if wide {
            HStack(alignment: .top, spacing: 8) {
                ScrollView { identity(club).padding(16) }.frame(width: SidePane.width)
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
                            ClubRuleLines(rule: rule, index: index)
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
        case .Banned:
            // Banned by the club (clubs/club-moderation): a muted note, and neither Join nor Leave.
            Text(ClubModerationTexts.shared.banned).foregroundStyle(.secondary)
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
                // Whether this club's stats list the member, saved at once (clubs/club-stats).
                if let listed = state.listedHere {
                    Toggle(isOn: Binding(get: { listed }, set: { send(ClubEvent.SetListedHere(listed: $0)) })) {
                        Text(ClubStatsTexts.shared.listMeHere)
                    }
                }
                // Whether non-members see the member in the list of a club that shows its members (clubs/club-membership).
                if let shown = state.shownToNonMembers {
                    Toggle(isOn: Binding(get: { shown }, set: { send(ClubEvent.SetShownToNonMembers(shown: $0)) })) {
                        Text(ClubPageTexts.shared.showMeToNonMembers)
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
                // Ringed in the card's colour, so each face reads apart from the one it overlaps.
                AvatarStack(
                    faces, id: \.actor.did.value, overlap: Self.faceTuck, ring: Circle(),
                    ringColor: Color(.secondarySystemGroupedBackground)
                ) { member in
                    Avatar(url: member.actor.avatar, name: AppPackage.getShownName(member.actor), size: Self.faceSize)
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

    func send(_ event: any ClubEvent) {
        state.eventSink(event)
    }
}

// The club's Stats (clubs/club-stats, design D9): the sport, period and ranking menus, the totals card, and the leaderboard as one
// card of rows with the viewer's own place under it, as the shared view lays them out. What it says is Kotlin's (`ClubStatsTexts`).
extension ClubPage {
    /// The board under the stats once the club has counted an activity; before that, the stats' first load or why the view is empty.
    @ViewBuilder
    fileprivate func statsList(compact: Bool) -> some View {
        if let content = state.statsContent, content.everCounted {
            PagedList(
                state.board, of: ClubLeaderEntry.self, errorKind: .LoadClubLeaderboard, id: { $0.actor.did.value }, keepsTop: true,
                sections: { [PagedSection(id: "board", title: Text(ClubStatsTexts.shared.leaderboard), items: $0)] },
                retry: { send(ClubEvent.RetryBoard.shared) }, loadMore: { send(ClubEvent.LoadMoreBoard.shared) }
            ) {
                topRows(compact: compact)
                statsHead(content)
            } row: { entry in
                boardRow(entry, sport: content.sport)
            } after: {
                boardFoot
            } empty: {
                EmptyMessage(ClubStatsTexts.shared.empty(period: state.statsPeriod))
            }
            .cardSpacing()
        } else {
            List {
                topRows(compact: compact)
                statsStatus
            }
            .listStyle(.insetGrouped)
        }
    }

    /// Until the stats first load, their progress or failure; loaded with nothing ever counted, the line saying so.
    @ViewBuilder
    private var statsStatus: some View {
        let retry = { send(ClubEvent.RetryStats.shared) }
        ContentStateRows(state.stats, errorKind: .LoadClubStats, retry: retry) {
            RefreshStatusView(state: state.stats, errorKind: .LoadClubStats, retry: retry).listStatusRow()
            EmptyMessage(ClubStatsTexts.shared.never).listStatusRow()
        }
    }

    /// The menus in a row that wraps, then the totals card: the period and its days, the sport's figures, and who counted.
    @ViewBuilder
    private func statsHead(_ content: ClubStatsContent) -> some View {
        RefreshStatusView(state: state.stats, errorKind: .LoadClubStats) { send(ClubEvent.RetryStats.shared) }.listStatusRow()
        BoardFilters {
            EmptyView()
        } menus: {
            let choices = state.statsChoices.elements(as: BoardChoice.self)
            ForEach(choices.indices, id: \.self) { index in
                BoardMenu(choices[index]) { send(statsEvent(index, $0)) }
            }
        }
        Section {
            let figures = ClubStatsTexts.shared.figures(total: content.total, sport: content.sport, units: shownStats.units)
                .elements(as: LabeledText.self)
            VStack(alignment: .leading, spacing: 12) {
                Text(ClubStatsTexts.shared.span(period: state.statsPeriod, now: clock.now, zone: clock.kotlinZone))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.secondary)
                FigureRow(figures)
                Text(ClubStatsTexts.shared.summary(total: content.total)).font(.footnote).foregroundStyle(.secondary)
            }
            .padding(.vertical, 4)
        }
    }

    /// The chip at `index` (sport, period, then ranking) choosing `value`.
    private func statsEvent(_ index: Int, _ value: String?) -> any ClubEvent {
        switch index {
        case 0: ClubEvent.SelectStatsSport(sport: value)
        case 1: ClubEvent.SelectStatsPeriod(period: value)
        default: ClubEvent.SelectRankBy(rankBy: value)
        }
    }

    private func boardRow(_ entry: ClubLeaderEntry, sport: String) -> some View {
        let texts = ClubStatsTexts.shared
        return RankRow(
            rank: texts.rank(entry: entry), accented: texts.isPodium(entry: entry), athlete: entry.actor,
            detail: texts.entryDetail(entry: entry, sport: sport, rankBy: state.rankBy, units: shownStats.units),
            value: AppStrings.string(texts.entryValue(entry: entry, rankBy: state.rankBy, units: shownStats.units)),
            own: state.isOwn(entry: entry), opens: { send(ClubEvent.OpenMember(did: entry.actor.did.value)) })
    }

    /// Under the board: the viewer's own row while it isn't among the rows loaded, or that they aren't listed (with List me when it
    /// can), then what counts.
    @ViewBuilder
    private var boardFoot: some View {
        if let own = state.pinnedOwnEntry, let sport = state.statsSport {
            Section {
                boardRow(own, sport: sport)
            } header: {
                SectionHeader(.leaderboardYourPlace)
            }
        }
        if state.notListed {
            HStack {
                Text(ClubStatsTexts.shared.notListed).foregroundStyle(.secondary)
                Spacer(minLength: 8)
                if state.canListHere {
                    AppTextButton(ClubStatsTexts.shared.listMe) { send(ClubEvent.SetListedHere(listed: true)) }
                }
            }
            .listStatusRow()
        }
        Text(ClubStatsTexts.shared.footer(member: state.isMember)).font(.footnote).foregroundStyle(.secondary).listStatusRow()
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

    #Preview("Stats") {
        SamplePages(Samples.clubStats.merging(Samples.clubBoard) { a, _ in a }.merging(Samples.clubStatsVariants) { a, _ in a }) { state in
            NavigationStack { ClubPage(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Discussions") {
        SamplePages(Samples.clubDiscussions.merging(Samples.clubDiscussionsVariants) { a, _ in a }) { state in
            NavigationStack { ClubPage(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Limited and private") {
        SamplePages(Samples.clubVariants) { state in NavigationStack { ClubPage(state: state) } }
    }
#endif

/// The club page's views as capsules in one row (DESIGN.md "A page's views", the more-than-four row): the chosen one on Dusk Slate Container with a check, as Android's filter chip, the row
/// scrolling sideways when the capsules don't fit, with the chosen one kept in view and a fade at an edge with more beyond it.
struct ClubViewRow: View {
    let titles: [String]
    let selected: Int
    let onSelect: (Int) -> Void

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(titles.indices, id: \.self) { index in
                        let chosen = index == selected
                        Button {
                            onSelect(index)
                        } label: {
                            HStack(spacing: 4) {
                                if chosen { Image(.check).imageScale(.small).accessibilityHidden(true) }
                                Text(verbatim: titles[index])
                            }
                            .font(.subheadline.weight(chosen ? .semibold : .regular))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 7)
                            .foregroundStyle(Color.primary)
                            .background(Capsule().fill(chosen ? Color.secondaryContainer : Color(.tertiarySystemFill)))
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(chosen ? [.isSelected] : [])
                        .id(index)
                    }
                }
                .scrollTargetLayout()
            }
            .sidewaysEdgeFades()
            .onAppear { proxy.scrollTo(selected, anchor: .center) }
            .onChange(of: selected) { _, now in
                withAnimation { proxy.scrollTo(now, anchor: .center) }
            }
        }
    }
}
