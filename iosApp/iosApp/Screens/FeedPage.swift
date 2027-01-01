import SwiftUI

/// The feed (feed/feed-filter, feed/posts, feed/import-cards, data/outbox), the Feed tab's root, drawn from the states `FeedPresenter`
/// publishes: one open page of the filter bar (the host's sub-screen, `FeedFilterBar`), the upload rows opening the queue, a
/// refresh's failure and a failed action, the athlete's Your week card on their own feed, the segments and grouping prompts, and the timeline as native activity, import and post items
/// in its order under day headings, a hairline between two of a day (`FeedDays`), or the empty message, with Clear filters when the filters left nothing. Until the first answer the bar stays and the
/// load's progress or failure shows under it. Its title is the page's own name, since the scope shows once, in the chip leading the filters that
/// alone chooses it (a large title shows no menu, and a title naming the scope would repeat the chip); Add sits in the bar, unless the tab bar's accessory
/// shows the feed's pill (iOS 26.1, `feedPillShows`), which holds it then; the list pulls to refresh. Every word and condition is Kotlin's (`FeedTexts`, `ImportCardTexts`, `FeedState`), shared with the Compose feed.
///
/// Once a side pane fits (`SidePane`), `FeedSideView` stands beside the timeline: Coming up in the athlete's clubs and Find athletes,
/// which load only once it shows (`FeedEvent.SideShown`).
///
/// The quote sheet is the posts' (`quoteSheet`), and the report sheet shows once a post's Report sends `ReportingEvent.Open`
/// (`reporting(_:)`), which a post card's menu offers on someone else's post while reporting is available. The feed loads one page,
/// on every platform, so it asks for no more.
struct FeedPage: View {
    let state: FeedState
    /// The filter bar's state where no host runs it (previews and snapshots); never given in the app.
    var filterSample: FeedFilterState?
    @Environment(\.hostRecord) private var record
    @Environment(\.clock) private var clock
    /// Whether the tab bar's accessory shows the feed's pill (iOS 26.1), which then holds Add in place of the bar.
    @Environment(\.feedPillShows) private var pillShows
    /// Whether the page has room for the side pane beside the timeline (`SidePane.fits`), as the shared feed's Expanded.
    @State private var wide = false
    /// The feed opens in the sky as the tab's first page (ui/phone-sky), its ranges the athlete's weeks.
    @Environment(\.tabRoot) private var inSky
    @State private var sky = TabSky()

    var body: some View {
        Group {
            if wide {
                // One sky over both columns, so it stays above them rather than scrolling away with one: a low one, with the title in the
                // bar over it.
                VStack(spacing: 0) {
                    if inSky { skyRow(title: nil, height: 76).scenePadding(.horizontal) }
                    SidePaneStack(paneEdge: .trailing, divided: false) {
                        FeedSideView(side: state.side, send: send)
                    } main: {
                        timeline
                    }
                }
            } else {
                timeline
            }
        }
        .tabSky(sky, shows: inSky, ground: Color(.systemBackground))
        .onGeometryChange(for: Bool.self) {
            SidePane.fits($0.size)
        } action: {
            wide = $0
        }
        // The pane's events and clubs load only once it shows, so a phone never asks for them (feed/feed-cards).
        .onChange(of: wide, initial: true) { _, now in
            if now {
                send(FeedEvent.SideShown(shown: true))
            }
        }
        .pageTitle(Text(FeedTexts.shared.pageTitle), titleShown: !inSky || wide || sky.titleGone, onSky: inSky) {
            AppIconButton(.findPeople, label: FeedSideTexts.shared.findAthletes()) { send(FeedEvent.OpenFind.shared) }
            if !pillShows {
                addMenu
            }
        }
        .quoteSheet(state.quote)
        .reporting(state.reporting)
    }

    /// The timeline's list: the bar, the rows about the load, and the feed once it has loaded.
    private var timeline: some View {
        let shown = ContentShown.Companion.shared.of(state: state.content, errorKind: .LoadFeed)
        return List {
            if inSky, !wide {
                TabSkyRow { skyRow(title: Text(FeedTexts.shared.pageTitle), height: 148, inset: $0) }
            }
            Section {
                filterBar.listStatusRow()
                ContentStateRows(shown, retry: refresh) { statusRows }
            }
            .listSectionSeparator(.hidden)
            if shown.showsContent {
                loaded
            }
        }
        .openPage()
        // Under the fixed sky the timeline starts level with the side pane.
        .contentMargins(.top, inSky && wide ? 0 : nil, for: .scrollContent)
        .followsTabSky(sky)
        .pullToRefresh(refreshing: refreshing(shown)) { refresh() }
    }

    /// The athlete's week: its figures over its ranges, `height` tall.
    private func skyRow(title: Text?, height: CGFloat, inset: CGFloat = 0) -> some View {
        TabSkyScene(sky: sky, title: title, height: height, inset: inset) {
            WeekSkyHead(week: state.week)
        } ranges: {
            if let week = state.week, !SkyWeekTexts.shared.shows(week: week) {
                // Two weeks with nothing in them: the default ranges, not flat ground.
                RidgeRanges()
            } else {
                WeekSkyRanges(week: state.week, sky: sky)
            }
        }
    }

    // MARK: The bar

    @ViewBuilder private var filterBar: some View {
        if let record {
            SubScreenView(record, screen: state.filterScreen, outerEvent: filterChanged) { (bar: FeedFilterState) in
                FeedFilterBar(state: bar, leading: AnyView(scopeChip))
            }
        } else if let filterSample {
            FeedFilterBar(state: filterSample, leading: AnyView(scopeChip))
        }
    }

    /// The scopes as a chip leading the filters, the one place the scope is chosen (feed/feed-filter): a large title shows no menu, and
    /// the title doesn't name it again (`FeedTexts.pageTitle`). It never fills, since a scope chooses whose activities rather than narrowing them.
    private var scopeChip: some View {
        let options = FeedTexts.shared.scopes(state: state)
        return AppMenuChip(
            nil, filled: false, selection: Binding(get: { state.scope }, set: { send(FeedEvent.SetScope(scope: $0)) }),
            options: options.map(\.scope)
        ) { scope in
            options.first { $0.scope == scope }.map { AppStrings.string($0.label) } ?? ""
        }
    }

    private func filterChanged(_ event: any SubCircuitOuterEvent) {
        if let changed = event as? FeedFilterOuterEvent.Changed {
            send(FeedEvent.FilterChanged(filter: changed.filter))
        }
    }

    private var addMenu: some View {
        Menu {
            ForEach(Array(FeedTexts.shared.addChoices(state: state, recordInMenu: true).enumerated()), id: \.offset) { _, choice in
                Button {
                    send(choice.event)
                } label: {
                    Label {
                        Text(choice.label)
                    } icon: {
                        Image(ShellAddMenu<EmptyView>.icon(choice.kind))
                    }
                }
            }
        } label: {
            AppIconLabel(.add)
        }
        .accessibilityLabel(Text(FeedTexts.shared.add()))
    }

    // MARK: The list

    /// The rows under the filters once the feed has loaded: the uploads, a failed refresh and a failed action.
    @ViewBuilder private var statusRows: some View {
        FeedUploadRow(uploads: state.uploads) { send(FeedEvent.OpenUploads.shared) }
        // The pull's own spinner shows a refresh running; a failed one says why here, with Retry.
        RefreshStatusView(state: state.content, errorKind: .LoadFeed, showsProgress: false, retry: refresh).listStatusRow()
        ListErrorRow(state.error)
    }

    @ViewBuilder private var loaded: some View {
        // Outside a tab's first page, which holds the week in its sky, the week is a card of its own (ui/app-shell).
        if let week = state.week, !inSky {
            YourWeekCard(week: week).openRow(top: 8)
        }
        if state.goals.showsAny {
            FeedGoalTiles(
                goals: state.goals, onAll: { send(FeedEvent.OpenGoals.shared) }, onGoal: { send(FeedEvent.OpenGoal(uri: $0)) },
                onMetPlayed: { send(FeedEvent.GoalMetPlayed(uri: $0)) })
            // The tiles end at their edge, so the band takes the whole gap over it.
            Section { ItemBand(top: 16) }.listSectionSeparator(.hidden)
        }
        if state.askSegments {
            SegmentsPrompt(send: send).insetTile().openRow(top: PageRhythm.groupGap)
        }
        if state.askGroups {
            GroupsPrompt(send: send).insetTile().openRow(top: PageRhythm.groupGap)
        }
        let days = state.days(now: clock.now, zone: clock.kotlinZone)
        let items = self.items
        let underGoals = state.goals.showsAny && !state.askSegments && !state.askGroups
        ForEach(items, id: \.key) { entry in
            let first = entry.key == items.first?.key
            let row = row(entry.item, underItsDay: days.isUnderOwnDay(key: entry.key))
            if let day = days.header(key: entry.key) {
                if !first {
                    Section { ItemBand() }.listSectionSeparator(.hidden)
                }
                // The first day's heading sits close under the filters (feed/feed-cards), one under a band takes the band's gap.
                OpenGroup(top: first && !underGoals ? 16 : 0) {
                    row
                } heading: {
                    SectionHeader(day)
                }
            } else {
                OpenItem(divided: !first) { row }
            }
        }
        if let empty = FeedTexts.shared.empty(state: state) {
            VStack(spacing: 8) {
                EmptyMessage(empty)
                if FeedTexts.shared.emptyOffersFind(state: state) {
                    AppTextButton(.feedSideFindAthletes) { send(FeedEvent.OpenFind.shared) }
                }
                if FeedTexts.shared.emptyOffersClear(state: state) {
                    AppTextButton(.actionClearFilters) { send(FeedEvent.ClearFilters.shared) }
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 24)
            .listStatusRow()
            // People the athlete follows on Bluesky, under the empty Following feed's message (graph/bluesky-suggestions).
            if FeedTexts.shared.emptyOffersFind(state: state) {
                BlueskyGlimpseSection(glimpse: state.bluesky)
            }
        }
    }

    /// The timeline's items with the keys both UIs give them, leaving out kinds this version can't show.
    private var items: [(key: String, item: Any)] {
        state.items.elements(as: Any.self).compactMap { item in
            guard let item = item as? any TimelineItem, !(item is TimelineItem.Unknown) else { return nil }
            return (state.keyOf(item: item), item)
        }
    }

    @ViewBuilder private func row(_ item: Any, underItsDay: Bool) -> some View {
        if let activity = item as? ActivityView {
            ActivityCardView(
                activity: activity,
                viewerDid: state.viewerDid,
                revealed: state.revealed,
                underItsDay: underItsDay
            ) { send(FeedEvent.Activity(event: $0)) }
        } else if let card = item as? ImportCardView {
            FeedImportCard(card: card) { send(FeedEvent.OpenImportBatch(card: card)) }
        } else if let post = item as? PostView {
            PostCardView(
                content: PostCardContent.Companion.shared.of(post: post, viewerDid: state.viewerDid, reason: nil),
                send: { send(FeedEvent.Post(event: $0)) }, canReport: state.reporting.available, underItsDay: underItsDay)
        } else if let repost = item as? RepostedPostView {
            PostCardView(
                content: PostCardContent.Companion.shared.of(
                    post: repost.post, viewerDid: state.viewerDid, reason: repost.reason),
                send: { send(FeedEvent.Post(event: $0)) }, canReport: state.reporting.available)
        }
    }

    private func refresh() {
        send(FeedEvent.Refresh.shared)
    }

    private func send(_ event: any FeedEvent) {
        state.eventSink(event)
    }
}

/// The upload row over the timeline (data/outbox), which opens the upload queue: the changes the server refused first, marked with a
/// warning sign, then what is uploading with the imports' and the server's pauses under it, and "Review" or "View" at its end.
struct FeedUploadRow: View {
    let uploads: UploadSummary
    let open: () -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        if let action = FeedUploadTexts.shared.action(uploads: uploads) {
            let refused = FeedUploadTexts.shared.refused(uploads: uploads)
            // The label's own colours, since a button's label takes its tint for primary and secondary.
            Button(action: open) {
                HStack(spacing: 12) {
                    if refused != nil {
                        Image(AppIcon.warning).foregroundStyle(Color.error).accessibilityHidden(true)
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        if let refused {
                            Text(refused).font(.subheadline).foregroundStyle(Color(.label))
                        }
                        if let uploading = FeedUploadTexts.shared.uploading(uploads: uploads) {
                            Text(uploading)
                                .font(refused == nil ? .subheadline : .footnote)
                                .foregroundStyle(Color(refused == nil ? .label : .secondaryLabel))
                        }
                        if let paused = FeedUploadTexts.shared.importsPaused(uploads: uploads) {
                            Text(paused).font(.footnote).foregroundStyle(Color(.secondaryLabel))
                        }
                        if let until = FeedUploadTexts.shared.pausedUntil(uploads: uploads, now: clock.now, zone: clock.kotlinZone) {
                            clock.text(until).font(.footnote).foregroundStyle(Color(.secondaryLabel))
                        }
                    }
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Text(action).font(.subheadline)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.borderless)
            .listStatusRow()
        }
    }
}

/// An athlete's batch import in the timeline (feed/import-cards): the author line with its months, how many, the sports and distance,
/// and up to four route sketches. No likes or comments; a tap opens the batch, which is also its VoiceOver action.
struct FeedImportCard: View {
    let card: ImportCardView
    let open: () -> Void
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            CardAuthorLine(
                avatar: card.author.avatar, name: ImportCardTexts.shared.author(card: card),
                blurred: ImportCardTexts.shared.avatarBlurred(card: card)
            ) {
                Text(ImportCardTexts.shared.range(card: card, zone: clock.kotlinZone))
            }
            Text(ImportCardTexts.shared.title(card: card)).font(.headline)
            Text(ImportCardTexts.shared.summary(card: card, units: stats.units)).font(.subheadline)
            let routes = ImportCardTexts.shared.routes(card: card)
            if !routes.isEmpty {
                HStack(spacing: 8) {
                    ForEach(Array(routes.enumerated()), id: \.offset) { _, route in
                        RouteSketch { size in
                            RouteShape.Companion.shared.of(
                                polyline: route.polyline, gaps: route.polylineGaps, width: size.width, height: size.height, pad: 8)
                        }
                        .frame(height: 72)
                        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .onTapGesture(perform: open)
        .openInsets(vertical: 0)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(named: Text(ImportCardTexts.shared.open()), open)
    }
}

/// Asks once whether to turn segment matching on (segments/segment-track); either answer is saved, so it isn't asked again.
struct SegmentsPrompt: View {
    let send: (any FeedEvent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(.feedSegmentsTitle).font(.headline)
            Text(.feedSegmentsBody).font(.subheadline)
            HStack(spacing: 12) {
                Spacer()
                AppTextButton(.feedSegmentsNotNow) { send(FeedEvent.AnswerSegments(on: false)) }
                AppButton(.feedSegmentsTurnOn) { send(FeedEvent.AnswerSegments(on: true)) }
            }
        }
        .padding(.vertical, 4)
    }
}

/// Asks once whose activities the athlete's may be grouped with (feed/group-activities); any answer is saved, so it isn't asked again.
/// The three answers wrap under one another where they don't fit on a line.
struct GroupsPrompt: View {
    let send: (any FeedEvent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(.feedGroupsTitle).font(.headline)
            Text(.feedGroupsBody).font(.subheadline)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 12) {
                    Spacer()
                    answers
                }
                VStack(alignment: .trailing, spacing: 8) { answers }.frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
        .padding(.vertical, 4)
    }

    @ViewBuilder private var answers: some View {
        AppTextButton(.feedSegmentsNotNow) { send(FeedEvent.AnswerGroups(choice: GroupChoice.OFF)) }
        AppSecondaryButton(.settingsGroupsConnected) { send(FeedEvent.AnswerGroups(choice: GroupChoice.CONNECTED)) }
        AppButton(.settingsGroupsAnyone) { send(FeedEvent.AnswerGroups(choice: GroupChoice.ANYONE)) }
    }
}

#if DEBUG
    #Preview("Feed") {
        SamplePages(Samples.feed) { state in
            NavigationStack { FeedPage(state: state, filterSample: Samples.feedFilterBar(for: state)).environment(\.tabRoot, true) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Mine, empty, prompts and pauses") {
        SamplePages(Samples.feedVariants) { state in
            NavigationStack { FeedPage(state: state, filterSample: Samples.feedFilterBar(for: state)).environment(\.tabRoot, true) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif
