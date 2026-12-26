import SwiftUI
import UIKit

/// A club's page (clubs/club-page, clubs/club-feed), drawn from the states `ClubPresenter` publishes, as the shared page lays it out
/// (redesign-club-page D1 to D9). Non-members, and anyone on About, get the full header: the cover and home-area mosaic with the club's
/// avatar overlapping it, the name, its sports, place and members on one muted line, the visibility badge, and the main action. A member
/// on any other view gets the header folded into one identity row with the Member menu, then This week at the club (the next ride, the
/// week's strip with its event days ringed, the week's totals), then the view row, which pins under the bar once scrolled away. About,
/// Rules and Members are cards. Discussions lists the members' threads (`ClubDiscussions.swift`), and Our trails a steward's trails
/// (`ClubTrails.swift`). On a wide window the header, the main
/// action and This week stay in a 400-point pane beside the view. What it says is Kotlin's (`ClubTexts`, `ClubPageTexts`,
/// `ClubDiscussionTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState
    @Environment(\.stats) private var shownStats
    @Environment(\.clock) private var clock
    @State private var confirmingLeave = false
    /// Whether the header or identity row has scrolled out of view, when the bar takes the club's name.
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
        .trailStatusSheet(state.statusSheet)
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
                ScrollView { sidePane(club).padding(16) }.frame(width: SidePane.width)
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
            } else if state.tab == .Trails {
                trailsList(compact: compact)
            } else if state.tab == .Members {
                List {
                    topRows(compact: compact)
                    VouchedOrganizationRows(
                        members: state.organizations, retry: { send(ClubEvent.RetryOrganizations.shared) },
                        loadMore: { send(ClubEvent.LoadMoreOrganizations.shared) },
                        open: { send(ClubEvent.OpenOrganization(did: $0, isClub: $1)) })
                }
                .listStyle(.insetGrouped)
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

    /// The rows over either list: a member's identity row or everyone else's full header with the main action, what failed and the
    /// access note, This week at the club, then the view row.
    @ViewBuilder
    func topRows(compact: Bool) -> some View {
        if compact {
            if state.foldsHeader {
                identityRow.listStatusRow()
            } else if let club = state.view {
                header(club.basic).listStatusRow()
                mainAction.listStatusRow()
                visitorGoals.listStatusRow()
            }
            ListErrorRow(state.error)
            if let note = state.accessNote {
                Text(note).font(.footnote).foregroundStyle(.secondary).listStatusRow()
            }
            if state.showsWeek(wide: false) {
                weekCard.listStatusRow()
            }
            tabPicker
                .onScrollVisibilityChange(threshold: 0.99) { visible in pickerGone = !visible }
                .listStatusRow()
        } else {
            ListErrorRow(state.error)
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

    /// A member's header folded into one row: the club's avatar, name and place with its members, the Member menu at its end.
    @ViewBuilder
    private var identityRow: some View {
        if let basic = state.view?.basic {
            ClubIdentityRow(
                club: basic, line: ClubPageTexts.shared.compactLine(state: state),
                spoken: ClubPageTexts.shared.identitySpoken(state: state),
                domain: state.compactDomain, steward: state.stewardBadge
            ) {
                mainAction.controlSize(.small)
            }
            // The bar takes the name once this row has scrolled out of view.
            .onScrollVisibilityChange(threshold: 0.01) { visible in headerGone = !visible }
        }
    }

    /// This week at the club (design D3): under its heading, one card holding the next ride as the Events view's card, then the week's
    /// strip with its ringed event days and the week line, each only when it has something to show.
    @ViewBuilder
    private var weekCard: some View {
        if let week = state.week {
            let line = ClubPageTexts.shared.weekLine(total: week.total, sport: week.sport, units: shownStats.units)
            VStack(alignment: .leading, spacing: 8) {
                SectionHeader(ClubPageTexts.shared.weekHeading)
                VStack(alignment: .leading, spacing: 0) {
                    if let next = week.next {
                        ClubEventCardView(event: next) { send(ClubEvent.OpenEvent(uri: next.uri.value)) }.padding(16)
                        if week.showsStrip || line != nil {
                            Divider().padding(.leading, 16)
                        }
                    }
                    if week.showsStrip || line != nil {
                        VStack(alignment: .leading, spacing: 12) {
                            if week.showsStrip {
                                WeekStrip(
                                    days: state.weekDays.elements(as: WeekDay.self),
                                    spoken: AppStrings.string(ClubPageTexts.shared.weekSpoken(week: week))
                                ) { day in
                                    if let event = state.weekDayEvent(day: day.date) { send(event) }
                                }
                            }
                            if let line {
                                Text(line).font(.subheadline).foregroundStyle(.secondary)
                            }
                        }
                        .padding(16)
                    }
                    let above = week.next != nil || week.showsStrip || line != nil
                    let goals = week.goals.elements(as: ClubGoalView.self)
                    ForEach(Array(goals.enumerated()), id: \.element.uri.value) { index, goal in
                        if above || index > 0 { Divider().padding(.leading, 16) }
                        goalRow(goal, today: week.today)
                    }
                    if week.offersSetGoal {
                        if above { Divider().padding(.leading, 16) }
                        // The card's list of goals ends with its add row (DESIGN.md "Create actions"), as the shared card does.
                        AddRow(ClubPageTexts.shared.setGoal) { send(ClubEvent.NewGoal.shared) }.buttonStyle(.borderless).padding(16)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .appCardBackground()
            }
        }
    }

    /// A club goal in progress (goals/club-goals): its name, "3,920 km · 1 day ahead · 38 joined", its bar with even pace marked, and Join
    /// or Joined; the row opens the goal's page.
    private func goalRow(_ goal: ClubGoalView, today: KotlinLocalDate) -> some View {
        let joined = state.isJoined(goal: goal)
        return HStack(spacing: 12) {
            Button {
                send(ClubEvent.OpenGoal(uri: goal.uri.value))
            } label: {
                VStack(alignment: .leading, spacing: 6) {
                    Text(goal.record.name).font(.subheadline.weight(.semibold)).foregroundStyle(Color(.label))
                    Text(ClubPageTexts.shared.goalRow(goal: goal, today: today, units: shownStats.units))
                        .font(.subheadline).foregroundStyle(.secondary)
                    GoalBar(
                        share: ClubPageTexts.shared.goalShare(goal: goal),
                        pace: ClubPageTexts.shared.goalPaceShare(goal: goal, today: today))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            AppSecondaryButton(ClubPageTexts.shared.joinLabel(joined: joined), small: true) {
                send(ClubEvent.JoinGoal(uri: goal.uri.value))
            }
            .disabled(joined)
        }
        .padding(16)
    }

    /// A Public club's goals in progress for a non-member (goals/club-goals): a card each with its span's kicker, name, total and pace,
    /// bar, and where the total comes from; no Join, riders or joined count.
    @ViewBuilder
    private var visitorGoals: some View {
        if let today = state.today {
            ForEach(state.visitorGoals.elements(as: ClubGoalView.self), id: \.uri.value) { goal in
                Button {
                    send(ClubEvent.OpenGoal(uri: goal.uri.value))
                } label: {
                    AppCard {
                        VStack(alignment: .leading, spacing: 6) {
                            GoalKicker(text: ClubPageTexts.shared.visitorKicker(goal: goal))
                            Text(goal.record.name).font(.headline).foregroundStyle(Color(.label))
                            Text(ClubPageTexts.shared.visitorLine(goal: goal, today: today, units: shownStats.units))
                                .font(.subheadline).foregroundStyle(Color(.label))
                            GoalBar(
                                share: ClubPageTexts.shared.goalShare(goal: goal),
                                pace: ClubPageTexts.shared.goalPaceShare(goal: goal, today: today))
                            Text(ClubPageTexts.shared.visitorFrom(goal: goal)).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                }
                .buttonStyle(.plain)
            }
        }
    }

    /// The Feed, Events, Discussions, Stats and About choice as a row of capsules that scrolls sideways when they don't fit, the chosen
    /// one scrolled into view (as the shared `AppViewRow`), Discussions counting what's new; none when no view but About is offered.
    @ViewBuilder
    private var tabPicker: some View {
        let tabs = ClubTab.allCases.filter { state.offers(tab: $0) }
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
                ScrollView { sidePane(club).padding(16) }.frame(width: SidePane.width)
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

    /// A wide window's side pane: the full header and main action, then This week for members.
    private func sidePane(_ club: ClubView) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            identity(club)
            if state.showsWeek(wide: true) {
                weekCard
            }
        }
    }

    private func identity(_ club: ClubView) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubEvent.Retry.shared) }
            header(club.basic)
            mainAction
            visitorGoals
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
                AppCard {
                    MentionedText(text: about, selectable: true) { send(ClubEvent.OpenMention(target: $0)) }
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            if !rules.isEmpty {
                // A card of numbered rule rows split by hairlines (design D5).
                SectionHeader(.clubRules)
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(rules.enumerated()), id: \.offset) { index, rule in
                        if index > 0 { Divider() }
                        ClubRuleLines(rule: rule, index: index).frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 12)
                    }
                }
                .padding(.horizontal, 16)
                .appCardBackground()
            }
            if !members.isEmpty {
                // "Members (37)" over a card of person rows, the first eight, then All 37 opening the rest in place.
                SectionHeader(ClubPageTexts.shared.membersHeading(count: state.memberCount))
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(members.enumerated()), id: \.element.actor.did.value) { index, member in
                        if index > 0 { Divider() }
                        memberRow(member).padding(.vertical, 10)
                    }
                    if state.offersAllMembers {
                        Divider()
                        AppTextButton(ClubPageTexts.shared.allMembers(count: state.memberCount)) {
                            send(ClubEvent.ShowAllMembers.shared)
                        }
                        .padding(.vertical, 10)
                    }
                }
                .padding(.horizontal, 16)
                .appCardBackground()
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
                if state.offersNewGoal {
                    Button {
                        send(ClubEvent.NewGoal.shared)
                    } label: {
                        Text(ClubPageTexts.shared.newGoal)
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

    /// The full header (design D2): the cover and home-area mosaic with the club's avatar overlapping its bottom edge, ringed in the
    /// page's colour; the name; its sports, place and members on one muted line; and the visibility badge. Without a mosaic, the avatar
    /// alone heads it.
    private func header(_ club: ClubViewBasic) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if let mosaic = state.mosaic {
                ZStack(alignment: .bottomLeading) {
                    ClubHeaderMosaic(mosaic: mosaic).padding(.bottom, Self.avatarSize / 2)
                    ClubAvatar(club: club, size: Self.avatarSize)
                        .overlay {
                            ClubAvatar.shape(Self.avatarSize).strokeBorder(Color(.systemGroupedBackground), lineWidth: Self.avatarRing)
                        }
                        .padding(.leading, 16)
                }
            } else {
                ClubAvatar(club: club, size: Self.avatarSize)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(verbatim: club.displayName).font(.title2.weight(.semibold)).accessibilityAddTraits(.isHeader).selectable()
                if let line = ClubPageTexts.shared.headerLine(state: state) {
                    Text(line).font(.subheadline).foregroundStyle(.secondary)
                }
                // The visibility badge, an approved steward's "Steward of 14 trails" and its verified domain (clubs/trail-stewards).
                ClubBadges(
                    visibility: ClubTexts.shared.visibility(club: club),
                    steward: state.stewardBadge,
                    domain: state.domain,
                    organizationClass: state.organizationClass,
                    marks: state.identityMarks,
                    name: club.displayName,
                    onOpen: { did, isClub in state.eventSink(ClubEvent.OpenOrganization(did: did, isClub: isClub)) }
                )
                // "Staff of Salt Lake County ✓ slco.gov" for a club linked to an organization account (clubs/organization-accounts).
                if let staff = state.staffOf {
                    Button {
                        if let open = state.openStaffOf { send(open) }
                    } label: {
                        FlowRow(spacing: 6, lineSpacing: 4) {
                            Text(staff).font(.subheadline).foregroundStyle(.tint)
                            if let domain = state.staffOfDomain {
                                DomainBadge(domain: domain, organizationClass: state.staffOfClass)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                    .disabled(state.openStaffOf == nil)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        // The bar takes the name once the header has scrolled out of view.
        .onScrollVisibilityChange(threshold: 0.01) { visible in headerGone = !visible }
    }

    private static let avatarSize: CGFloat = 64
    private static let avatarRing: CGFloat = 3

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
            YourPlaceSection { boardRow(own, sport: sport) }
        }
        if state.notListed {
            NotListedRow(
                text: ClubStatsTexts.shared.notListed,
                onListMe: state.canListHere ? { send(ClubEvent.SetListedHere(listed: true)) } : nil
            )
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

    #Preview("This week") {
        SamplePages(Samples.clubWeek) { state in NavigationStack { ClubPage(state: state) } }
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
                withMotion { proxy.scrollTo(now, anchor: .center) }
            }
        }
    }
}
