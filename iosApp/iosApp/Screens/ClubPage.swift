import SwiftUI
import UIKit

/// A club's page (clubs/club-page, clubs/club-feed), drawn from the states `ClubPresenter` publishes, as the shared page lays it out
/// (redesign-club-page D1 to D9). Non-members, and anyone on About, get the full header: the cover and home-area mosaic with the club's
/// avatar overlapping it, the name, its sports, place and members on one muted line, the visibility badge, and the main action. A member
/// on any other view gets the header folded into one identity row with the Member menu, then This week at the club (the next ride, the
/// week's strip with its event days ringed, the week's totals), then the view row, which pins under the bar once scrolled away. About,
/// Rules and Members are groups. Every view is one list on the open page (`openPage`). Discussions lists the members' threads (`ClubDiscussions.swift`), and Our trails a steward's trails
/// (`ClubTrails.swift`). On a wide window the header, the main action and This week stay in a 400-point pane beside the view. What it says is Kotlin's (`ClubTexts`, `ClubPageTexts`,
/// `ClubDiscussionTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState
    @Environment(\.stats) private var shownStats
    @Environment(\.clock) private var clock
    @State private var confirmingLeave = false
    /// Whether the header or identity row has scrolled out of view, when the bar takes the club's name.
    @State private var headerGone = false
    /// Whether the list's own view row has scrolled away, when a copy pins under the bar.
    @State private var pickerGone = false
    /// The page's size, for whether a side pane fits.
    @State private var size: CGSize = .zero

    /// Whether the identity shows in a pane beside the page (`SidePane.fits`), as the shared page's Expanded.
    private var wide: Bool { SidePane.fits(size) }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubEvent.Retry.shared) }) {
            if state.view != nil { page }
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

    /// The shown view's list under the header or a member's folded one, the picker pinned under the bar once its row has scrolled away; on a
    /// wide window the full identity stays in a 400-point pane beside it.
    @ViewBuilder
    private var page: some View {
        if wide {
            SidePaneStack(divided: false) {
                List {
                    identity
                    if state.showsWeek(wide: true) { weekGroup(top: PageRhythm.sectionGap) }
                }
                .openPage(edges: OpenEdges())
            } main: {
                tabList(compact: false)
            }
        } else {
            tabList(compact: true)
        }
    }

    /// The shown view's list, with the picker pinned under the bar beside the identity pane, or once its own row has scrolled away.
    @ViewBuilder
    private func tabList(compact: Bool) -> some View {
        Group {
            switch state.tab {
            case .About: aboutList(compact: compact)
            case .Stats: statsList(compact: compact)
            case .Discussions: discussionsList(compact: compact)
            case .Events: eventsList(compact: compact)
            case .Trails: trailsList(compact: compact)
            case .Members:
                List {
                    topRows(compact: compact)
                    VouchedOrganizationRows(
                        members: state.organizations, retry: { send(ClubEvent.RetryOrganizations.shared) },
                        loadMore: { send(ClubEvent.LoadMoreOrganizations.shared) },
                        open: { send(ClubEvent.OpenOrganization(did: $0, isClub: $1)) })
                }
                .openPage()
            default: feedList(compact: compact)
            }
        }
        // Beside the identity pane the picker heads the list; folded, it follows the identity row and a copy pins under the bar once it
        // scrolls away, over the list so nothing moves.
        .safeAreaInset(edge: .top, spacing: 0) {
            if !compact {
                pinnedPicker(top: Self.headerTop).background(Color(.systemBackground))
            }
        }
        .overlay(alignment: .top) {
            if compact && pickerGone {
                pinnedPicker(top: 8).background(.bar)
            }
        }
    }

    /// The rows over every view: a member's identity row or everyone else's full header with the main action, what failed and the access
    /// note, This week at the club, then the view row.
    @ViewBuilder
    func topRows(compact: Bool) -> some View {
        if compact {
            let week = state.showsWeek(wide: false)
            if state.foldsHeader {
                identityRow.openRow(top: Self.headerTop)
                notes
            } else {
                identity
            }
            if week { weekGroup(top: PageRhythm.groupGap) }
            tabPicker
                .onScrollVisibilityChange(threshold: 0.99) { visible in pickerGone = !visible }
                .openRow(top: week ? PageRhythm.groupGap : PageRhythm.gutter, bottom: Self.pickerFoot(state.tab))
        } else if state.tab == .Feed || state.tab == .Stats {
            // The bar the picker is in brings the rest of the space.
            Color.clear.frame(height: 8).openRow().accessibilityHidden(true)
        }
    }

    /// What failed, and what the club shows a viewer who isn't in it.
    @ViewBuilder private var notes: some View {
        ListErrorRow(state.error)
        if let note = state.accessNote {
            Text(note).font(.footnote).foregroundStyle(.secondary).openRow(top: 12)
        }
    }

    /// Under the view row: Feed's first activity has no space of its own over it, every other view's first group has.
    private static func pickerFoot(_ tab: ClubTab) -> CGFloat {
        switch tab {
        case .Feed: PageRhythm.gutter
        // Its menus, which sit closer than a group.
        case .Stats: 8
        default: 4
        }
    }

    /// Over the header, and beside it over the view row.
    private static let headerTop: CGFloat = 12

    private func feedList(compact: Bool) -> some View {
        PagedList(
            // The identity row and the picker stay over a first load or failure, so About is always one tap away.
            state.feed, of: ActivityView.self, errorKind: .LoadClubFeed, id: { $0.uri.value }, keepsTop: true,
            sections: { PagedSection.each($0) { $0.uri.value } }, open: true,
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
    }

    /// The view row over the list, on the edges of its text.
    private func pinnedPicker(top: CGFloat) -> some View {
        tabPicker
            .openBarEdges()
            .padding(.top, top)
            .padding(.bottom, 8)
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

    /// This week at the club (design D3): under its heading, the next ride as the Events view's row, then the week's strip with its ringed
    /// event days and the week line, then the club's goals, each only when it has something to show.
    @ViewBuilder
    private func weekGroup(top: CGFloat) -> some View {
        if let week = state.week {
            let line = ClubPageTexts.shared.weekLine(total: week.total, sport: week.sport, units: shownStats.units)
            OpenGroup(top: top) {
                if let next = week.next {
                    ClubEventCardView(event: next) { send(ClubEvent.OpenEvent(uri: next.uri.value)) }
                        .openQuiet()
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
                    .openQuiet()
                }
                ForEach(week.goals.elements(as: ClubGoalView.self), id: \.uri.value) { goalRow($0, today: week.today) }
                if let error = week.goalsError {
                    ErrorMessage(error, layout: .row) { send(ClubEvent.Retry.shared) }
                        .openQuiet()
                }
                if week.offersSetGoal {
                    // The list of goals ends with its add row (DESIGN.md "Create actions"), as the shared page's does.
                    AddRow(ClubPageTexts.shared.setGoal) { send(ClubEvent.NewGoal.shared) }
                }
            } heading: {
                SectionHeader(ClubPageTexts.shared.weekHeading)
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
    }

    /// A Public club's goals in progress for a non-member (goals/club-goals): a row each with its span's kicker, name, total and pace,
    /// bar, and where the total comes from; no Join, riders or joined count.
    @ViewBuilder
    private var visitorGoals: some View {
        let goals = state.visitorGoals.elements(as: ClubGoalView.self)
        if let today = state.today, !goals.isEmpty {
            OpenGroup {
                ForEach(goals, id: \.uri.value) { goal in
                    Button {
                        send(ClubEvent.OpenGoal(uri: goal.uri.value))
                    } label: {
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
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    /// The Feed, Events, Discussions, Stats and About choice as the system's segmented control, scrolling sideways when it doesn't
    /// fit with the chosen one in view, Discussions counting what's new; none when no view but About is offered.
    @ViewBuilder
    private var tabPicker: some View {
        let tabs = ClubTab.allCases.filter { state.offers(tab: $0) }
        if !tabs.isEmpty {
            ClubViewRow(
                titles: tabs.map { AppStrings.string(state.tabLabel(tab: $0)) }, selected: tabs.firstIndex(of: state.tab) ?? 0
            ) { send(ClubEvent.SelectTab(tab: tabs[$0])) }
        }
    }

    /// The full header with the main action, then a visitor's goals: over About and an outsider's views, and a wide window's side pane.
    @ViewBuilder private var identity: some View {
        RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubEvent.Retry.shared) }.listStatusRow()
        if let club = state.view {
            header(club.basic).openRow(top: Self.headerTop)
            mainAction.openRow(top: 12)
        }
        notes
        visitorGoals
    }

    /// About, Rules and Members (design D5): the club's words, its numbered rules, and "Members (37)" over the first eight, then All 37
    /// opening the rest in place.
    private func aboutList(compact: Bool) -> some View {
        let rules = state.rules.elements(as: ClubRuleView.self)
        let members = state.members.elements(as: ClubMemberView.self)
        let first = PageRhythm.top(first: true, titled: true)
        return List {
            topRows(compact: compact)
            if let about = state.about {
                OpenGroup(top: first) {
                    MentionedText(text: about, selectable: true) { send(ClubEvent.OpenMention(target: $0)) }.openInsets(vertical: 0)
                } heading: {
                    SectionHeader(.clubAbout)
                }
            }
            if !rules.isEmpty {
                OpenGroup(top: state.about == nil ? first : PageRhythm.sectionGap) {
                    ForEach(Array(rules.enumerated()), id: \.offset) { ClubRuleLines(rule: $1, index: $0) }
                } heading: {
                    SectionHeader(.clubRules)
                }
            }
            if !members.isEmpty {
                OpenGroup(top: state.about == nil && rules.isEmpty ? first : PageRhythm.sectionGap) {
                    ForEach(members, id: \.actor.did.value) { memberRow($0) }
                    if state.offersAllMembers {
                        AppTextButton(ClubPageTexts.shared.allMembers(count: state.memberCount)) {
                            send(ClubEvent.ShowAllMembers.shared)
                        }
                        .openQuiet()
                    }
                } heading: {
                    SectionHeader(ClubPageTexts.shared.membersHeading(count: state.memberCount))
                }
            }
        }
        .openPage()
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
                            ClubAvatar.shape(Self.avatarSize).strokeBorder(Color(.systemBackground), lineWidth: Self.avatarRing)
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

// The club's Stats (clubs/club-stats, design D9): the sport, period and ranking menus, the period's totals, and the leaderboard as open
// rows with the viewer's own place under it, as the shared view lays them out. What it says is Kotlin's (`ClubStatsTexts`).
extension ClubPage {
    /// The board under the stats once the club has counted an activity; before that, the stats' first load or why the view is empty.
    @ViewBuilder
    fileprivate func statsList(compact: Bool) -> some View {
        if let content = state.statsContent, content.everCounted {
            PagedList(
                state.board, of: ClubLeaderEntry.self, errorKind: .LoadClubLeaderboard, id: { $0.actor.did.value }, keepsTop: true,
                sections: {
                    [
                        PagedSection(
                            id: "board", title: Text(ClubStatsTexts.shared.leaderboard), top: PageRhythm.sectionGap, items: $0)
                    ]
                }, open: true,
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
        } else {
            List {
                topRows(compact: compact)
                statsStatus
            }
            .openPage()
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

    /// The menus in a row that wraps, then the totals under the period and its days: the sport's figures, and who counted.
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
        OpenGroup(top: PageRhythm.top(first: true, titled: true)) {
            let figures = ClubStatsTexts.shared.figures(total: content.total, sport: content.sport, units: shownStats.units)
                .elements(as: LabeledText.self)
            VStack(alignment: .leading, spacing: 12) {
                FigureRow(figures)
                Text(ClubStatsTexts.shared.summary(total: content.total)).font(.footnote).foregroundStyle(.secondary)
            }
            .openInsets(vertical: 0)
        } heading: {
            SectionHeader(ClubStatsTexts.shared.span(period: state.statsPeriod, now: clock.now, zone: clock.kotlinZone))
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
        Text(ClubStatsTexts.shared.footer(member: state.isMember)).font(.footnote).foregroundStyle(.secondary).openRow(top: 16, bottom: 16)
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

/// The club page's views in the system's segmented control (DESIGN.md "A page's views"), scrolling sideways when it doesn't fit, with
/// the chosen one kept in view and a fade at an edge with more beyond it. At accessibility text sizes it is the system's menu.
struct ClubViewRow: View {
    let titles: [String]
    let selected: Int
    let onSelect: (Int) -> Void
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if typeSize.isAccessibilitySize {
            picker.segmentedChoice()
        } else {
            ViewThatFits(in: .horizontal) {
                picker.pickerStyle(.segmented).fixedSize().frame(maxWidth: .infinity, alignment: .leading)
                scrolling
            }
        }
    }

    private var scrolling: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                picker.pickerStyle(.segmented).fixedSize().id(Self.control)
                    // Again once a name grows (an unread count read late), which pushes the chosen one out of sight.
                    .onGeometryChange(for: CGFloat.self) {
                        $0.size.width
                    } action: { _ in
                        proxy.scrollTo(Self.control, anchor: place(of: selected))
                    }
            }
            .sidewaysEdgeFades()
            .onAppear { proxy.scrollTo(Self.control, anchor: place(of: selected)) }
            .onChange(of: selected) { _, now in
                withMotion { proxy.scrollTo(Self.control, anchor: place(of: now)) }
            }
        }
    }

    private var picker: some View {
        Picker(selection: Binding(get: { selected }, set: { onSelect($0) })) {
            ForEach(titles.indices, id: \.self) { Text(verbatim: titles[$0]).tag($0) }
        } label: {
            EmptyView()
        }
    }

    /// The segments aren't views to scroll to, so the control scrolls to how far along it the view sits: the first at its start, the
    /// last at its end.
    private func place(of index: Int) -> UnitPoint {
        UnitPoint(x: titles.count > 1 ? CGFloat(index) / CGFloat(titles.count - 1) : 0, y: 0.5)
    }

    private static let control = "views"
}
