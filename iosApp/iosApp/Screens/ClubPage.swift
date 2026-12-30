import SwiftUI
import UIKit

/// A club's page (clubs/club-page, clubs/club-feed), drawn from the states `ClubPresenter` publishes. One header leads every view for every
/// viewer (`ClubHeaderView`): the club's own colour, its avatar and name, a member's figures for the week or anyone else's main action, and
/// its ridge or cover photo. A member's menu is in the bar. Under the header a member gets the club's week (the next ride, the week's strip
/// with its event days ringed, the goals), then everyone the view row, which pins under the bar once scrolled away. About, Rules, Home area
/// and Members are groups. Every view is one list on the open page (`openPage`). Discussions lists the members' threads
/// (`ClubDiscussions.swift`), and Our trails a steward's trails (`ClubTrails.swift`). Once a side pane fits (`SidePane`) the header runs
/// across the page over two columns: the view row and its view, and the week or a visitor's goals at the trailing side. What it says is Kotlin's (`ClubTexts`,
/// `ClubPageTexts`, `ClubDiscussionTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState
    @Environment(\.stats) private var shownStats
    @Environment(\.clock) private var clock
    @State private var confirmingLeave = false
    /// The club's name has scrolled under the bar, which then names the page.
    @State private var titleGone = false
    /// The whole header has, so the bar is the system's again. Until then, and before the club has loaded, it is the club's colour.
    @State private var headerGone = false
    /// A phone's cover photo has scrolled under the bar, which then takes the club's colour.
    @State private var coverGone = false
    @State private var headline = ListHeadline()
    @State private var header = ListHeadline()
    /// Whether the sun has risen this visit.
    @State private var sunRisen = false
    /// Whether the list's own view row has scrolled away, when a copy pins under the bar.
    @State private var pickerGone = false
    /// Where the view row starts, so it is known gone however fast it was flung away.
    @State private var pickerTop = ListHeadline()
    @State private var size: CGSize = .zero
    /// How far under the screen's top the page starts, below its bar.
    @State private var topInset: CGFloat = 0
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubEvent.Retry.shared) }) {
            if state.view != nil { page }
        }
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: {
            size = $0
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.safeAreaInsets.top
        } action: {
            topInset = $0
        }
        // An approval, a new role or a member joining happens elsewhere; pulling reloads the club and the viewer's standing.
        .pullToRefresh(refreshing: refreshing(state.content, .LoadClub)) { send(ClubEvent.Retry.shared) }
        .clubThreadSheet(state.compose)
        .clubSeriesSheet(state)
        .trailStatusSheet(state.statusSheet)
        // The club's rules to agree to before joining (clubs/club-moderation).
        .sheet(isPresented: .shown(state.rulesOpen) { send(ClubEvent.CloseRules.shared) }) { ClubRulesSheet(state: state) }
        .headerBar(shows: !headerGone, ground: colors.ground, clear: coverUnderBar)
        .pageTitle(
            Text(verbatim: state.view?.basic.displayName ?? String(localized: .clubTitle)), titleShown: state.view == nil || titleGone,
            // Never the glass, which turns light over a bright photo under the menu's white label: over a photo it has its own backing.
            onSky: !headerGone
        ) {
            if state.view != nil && state.action == .Member { memberMenu }
        }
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

    private var colors: ClubColors { ClubColors(did: state.club, dark: scheme == .dark) }

    /// From 600 points a cover stands beside the header's words.
    private var beside: Bool { size.width >= OpenEdges.wide }

    /// Whether the week or a visitor's goals stand in a column of their own beside the views.
    private var paned: Bool { state.hasTrailingColumn && SidePane.fits(size) }

    /// The views' widest text, as every open page's.
    private static let readable: CGFloat = 720

    /// Where the views' text starts and ends beside the column; nil without one, when each list centres its own.
    private var viewEdges: OpenEdges? {
        paned ? .of(width: size.width, readable: Self.readable, column: SidePane.width) : nil
    }

    /// Where the header's words start and its cover ends: across the page, the column too.
    private var headerEdges: OpenEdges {
        paned ? .of(width: size.width, readable: Self.readable + SidePane.width) : .of(width: size.width)
    }

    /// A phone's cover, which runs from the screen's top under the bar.
    private var topCover: String? { beside ? nil : state.cover }

    private var coverUnderBar: Bool { topCover != nil && !coverGone && !headerGone }

    /// The ridge's height: less in a wide window, and least where the words need the room.
    private var ridgeHeight: CGFloat {
        if typeSize.isAccessibilitySize || (size.height > 0 && size.height < 500) { return 64 }
        return beside ? 120 : 156
    }

    /// The shown view's list under the header, with a copy of the view row under the bar once its own has scrolled away, over the list so
    /// nothing moves.
    private var page: some View {
        Group {
            switch state.tab {
            case .About: aboutList()
            case .Stats: statsList()
            case .Discussions: discussionsList()
            case .Events: eventsList()
            case .Trails: trailsList()
            case .Members:
                List {
                    topRows
                    VouchedOrganizationRows(
                        members: state.organizations, retry: { send(ClubEvent.RetryOrganizations.shared) },
                        loadMore: { send(ClubEvent.LoadMoreOrganizations.shared) },
                        open: { send(ClubEvent.OpenOrganization(did: $0, isClub: $1)) })
                }
                .openPage()
            default: feedList()
            }
        }
        .environment(\.pageEdges, viewEdges)
        .listHeadlineTitle($titleGone, headline)
        .listHeadlineTitle($headerGone, header)
        .listHeadlineTitle($pickerGone, pickerTop)
        .onScrollGeometryChange(for: Bool.self) { scroll in
            scroll.contentOffset.y > ClubCoverBehind.height - 2 * scroll.contentInsets.top
        } action: { _, gone in
            coverGone = gone
        }
        .headerBehind(header, shows: !headerGone, ground: colors.ground) {
            if let topCover { ClubCoverBehind(url: topCover, colors: colors, header: header) }
        }
        .overlay(alignment: .top) {
            if pickerGone { pinnedPicker }
        }
        .overlay(alignment: .topTrailing) {
            if paned {
                List {
                    visitorGoals
                    if state.showsWeekRows(wide: true) { weekGroup }
                }
                .openPage(edges: OpenEdges())
                .contentMargins(.bottom, 24, for: .scrollContent)
                .frame(width: SidePane.width)
                .modifier(UnderHeader(header: header))
                .padding(.trailing, max(0, headerEdges.trailing - PageRhythm.gutter))
            }
        }
    }

    /// The rows over every view: the header, what failed and the access note, a visitor's goals or a member's week, then the view row.
    @ViewBuilder var topRows: some View {
        if let club = state.view?.basic {
            Section {
                ClubHeaderView(
                    state: state, club: club, colors: colors, edges: headerEdges, beside: beside, paned: paned,
                    coverRoom: max(0, ClubCoverBehind.height - topInset), ridgeHeight: ridgeHeight, sunRisen: $sunRisen,
                    titlePlaced: headline.placed(maxY:), placed: header.placed(maxY:)
                ) {
                    mainAction
                }
                .listRowInsets(EdgeInsets())
                // Clear, so the page's own ground or photo behind it shows through where the row draws none.
                .listRowBackground(Color.clear)
                .listRowSeparator(.hidden)
            }
            .listSectionSeparator(.hidden)
        }
        RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubEvent.Retry.shared) }.listStatusRow()
        notes
        if !paned {
            visitorGoals
            if state.showsWeekRows(wide: false) { weekGroup }
        }
        tabPicker
            .onGeometryChange(for: CGFloat.self) {
                $0.frame(in: .global).minY
            } action: {
                pickerTop.placed(maxY: $0)
            }
            .openRow(top: PageRhythm.groupGap, bottom: Self.pickerFoot(state.tab))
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

    private func feedList() -> some View {
        PagedList(
            // The header and the picker stay over a first load or failure, so About is always one tap away.
            state.feed, of: ActivityView.self, errorKind: .LoadClubFeed, id: { $0.uri.value }, keepsTop: true,
            sections: { PagedSection.each($0) { $0.uri.value } }, open: true,
            retry: { send(ClubEvent.RetryFeed.shared) }, loadMore: { send(ClubEvent.LoadMoreFeed.shared) }
        ) {
            topRows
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
    @ViewBuilder
    private var pinnedPicker: some View {
        if let edges = viewEdges {
            // Only over the views, since the column beside them scrolls on its own; under the bar it runs across the page, so no end shows.
            tabPicker
                .padding(.leading, edges.leading)
                .padding(.trailing, PageRhythm.gutter)
                .padding(.vertical, 8)
                .background(.bar, ignoresSafeAreaEdges: [])
                .padding(.trailing, edges.trailing - PageRhythm.gutter)
                .background(alignment: .top) { Color.clear.frame(maxWidth: .infinity).frame(height: 0).background(.bar) }
        } else {
            tabPicker
                .openBarEdges()
                .padding(.vertical, 8)
                .background(.bar)
        }
    }

    /// The club's week: the next ride as the Events view's row, the week's strip with its ringed event days, then the club's goals, each
    /// only when it has something to show. Its heading is only read out: the header's figures already say "This week".
    @ViewBuilder
    private var weekGroup: some View {
        if let week = state.week {
            Color.clear.frame(height: PageRhythm.groupGap)
                .accessibilityElement()
                .accessibilityLabel(Text(ClubPageTexts.shared.weekHeading))
                .accessibilityAddTraits(.isHeader)
                .openRow()
            OpenGroup(top: 0) {
                if let next = week.next {
                    ClubEventCardView(event: next) { send(ClubEvent.OpenEvent(uri: next.uri.value)) }
                        .openInsets(top: 0, bottom: 11)
                        .openQuiet()
                }
                if week.showsStrip {
                    WeekStrip(
                        days: state.weekDays.elements(as: WeekDay.self),
                        spoken: AppStrings.string(ClubPageTexts.shared.weekSpoken(week: week))
                    ) { day in
                        if let event = state.weekDayEvent(day: day.date) { send(event) }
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

    /// About, Rules, Home area and Members: the club's words, its numbered rules, the map of where it meets, and "Members (37)" over the first eight, then All 37
    /// opening the rest in place.
    private func aboutList() -> some View {
        let rules = state.rules.elements(as: ClubRuleView.self)
        let members = state.members.elements(as: ClubMemberView.self)
        let first = PageRhythm.top(first: true, titled: true)
        return List {
            topRows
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
            if let area = state.homeArea {
                OpenGroup(top: state.about == nil && rules.isEmpty ? first : PageRhythm.sectionGap) {
                    RouteMapView(map: area, height: 200, area: true)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(
                            state.view?.basic.homeLocation.map { Text(verbatim: $0.name) } ?? Text(ClubPageTexts.shared.homeAreaHeading)
                        )
                        .accessibilityAddTraits(.isImage)
                        .openInsets(vertical: 0)
                        .openQuiet()
                } heading: {
                    SectionHeader(ClubPageTexts.shared.homeAreaHeading)
                }
            }
            if !members.isEmpty {
                OpenGroup(top: state.about == nil && rules.isEmpty && state.homeArea == nil ? first : PageRhythm.sectionGap) {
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

    /// Someone else's way in, in the header, by membership (design D9): Join or Request to join as the primary; Requested with Cancel; a
    /// muted note for an invite-only club; or Accept invite and Decline. A member has the bar's menu instead (`memberMenu`).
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
                Text(.clubRequestedNote).font(.footnote).foregroundStyle(.muted)
            }
        case .InviteOnly:
            Text(.clubInviteOnlyNote).foregroundStyle(.muted)
        case .Banned:
            // Banned by the club (clubs/club-moderation): a muted note, and neither Join nor Leave.
            Text(ClubModerationTexts.shared.banned).foregroundStyle(.muted)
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
        default:
            EmptyView()
        }
    }

    /// The Member menu in the page's bar, on every view and however far it is scrolled: Invite people and Manage club for owners, admins and
    /// moderators, New club goal, what the club shows of the member, and Leave.
    private var memberMenu: some View {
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
            // The title then a small chevron, as the shared menu button reads.
            HStack(spacing: 4) {
                Text(.clubMember)
                Image(.chevronDown).imageScale(.small).accessibilityHidden(true)
            }
            .padding(.horizontal, coverUnderBar ? 14 : 0)
            .frame(minHeight: coverUnderBar ? 40 : nil)
            .background(coverUnderBar ? ClubColors.overPhoto : .clear, in: Capsule())
        }
        .disabled(state.acting)
        // White on the club's colour and its photo, never the app's violet; the system bar's own after.
        .tint(headerGone ? nil : HeaderColors.ink)
    }

    func send(_ event: any ClubEvent) {
        state.eventSink(event)
    }
}

// The club's Stats (clubs/club-stats, design D9): the sport, period and ranking menus, the period's totals, and the leaderboard as open
// rows with the viewer's own place under it, as the shared view lays them out. What it says is Kotlin's (`ClubStatsTexts`).
extension ClubPage {
    /// The board under the stats once the club has counted an activity; before that, the stats' first load or why the view is empty.
    @ViewBuilder
    fileprivate func statsList() -> some View {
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
                topRows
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
                topRows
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

    #Preview("Header") {
        SamplePages(Samples.clubHeader) { state in NavigationStack { ClubPage(state: state) } }
            .environment(\.clock, Samples.clock)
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
