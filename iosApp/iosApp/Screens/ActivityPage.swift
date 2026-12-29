import SwiftUI

/// An activity's page (feed/activity-page-layout), drawn from the states `ActivityDetailPresenter` publishes: an open page under a violet
/// header (`ActivityHeaderView`: the route or photos, who, when and what, the hero figures and the story), then groups on the page's own
/// ground: the owner's lines about the recording, likes and comments in brief (`CommentsPreviewRows`, which open the Comments screen),
/// Together with, the training load, the cards in the sport's order (the lead open with its native charts, zones and figures, the rest as
/// one-row strips that open them, each table's first rows with Show all), the segment efforts, lifts and lap tracks, and a last row
/// opening All data (`ActivityDataView`). The owner's menu and Report on someone else's activity are in the bar (`ActivityPageMenu`), the
/// report sheet over it (`reporting(_:)`). Its bar is the header's dusk while the header is under it, the system's after.
/// Once a side pane fits (`SidePane`: 840 points wide and 500 tall) the likes and comments, group, training load and the All data row (or
/// All data itself) stand in a 400-point trailing column that stays in view once the header has scrolled away, as the shared page lays it
/// out when Expanded, while it has cards or may still get them (`panesCards`): with none, one column 720 points wide, centred; narrower,
/// the section bar stays under the bar once the header's title has scrolled away. Every word and condition is Kotlin's
/// (`ActivityPageTexts`, `FigureTexts`, `CardLines`, `ActivityCardContent`, `MediaMosaic`, `ActivityDataTexts`), shared with the Compose page.
///
/// Named `ActivityPage` because `ActivityView` is the lexicon class it shows. Every chart and table the shared page draws is drawn
/// natively; a combined activity's cards name their sources, and its owner edits the combination in a native sheet
/// (`EditCombinationSheet`).
struct ActivityPage: View {
    let state: ActivityDetailState

    @State private var exporting = false
    /// The header's title has scrolled under the bar, which then names the page.
    @State private var titleGone = false
    /// The whole header has, so the bar is the system's again. Until then, and before the page has loaded, it is the header's.
    @State private var headerGone = false

    var body: some View {
        let page = state.content.data as? ActivityDetailPage
        // The header's title names the page while it shows (the Headline Names The Page Rule); behind the hidden warning there is none.
        let headed = page.map { !ActivityPageTexts.shared.waitsHidden(page: $0) } ?? false
        let shown = !headed || titleGone
        let onHeader = !(headed && headerGone)
        ContentStateView(state.content, as: ActivityDetailPage.self, errorKind: .LoadActivity, retry: retry) { page in
            ActivityPageBody(
                page: page, content: state.content, exporting: $exporting, titleGone: $titleGone, headerGone: $headerGone, retry: retry)
        }
        .headerBar(shows: onHeader)
        // Named for the activity, with its sport under it, once the header's title has gone, so the bar keeps saying what the page is.
        .pageTitle(
            Text(page.map { ActivityPageTexts.shared.heading(activity: $0.activity) } ?? ActivityPageTexts.shared.title),
            // Set throughout, so the page under the bar isn't rebuilt when the title comes and goes; it goes with the title.
            subtitle: page.flatMap { ActivityPageTexts.shared.typeLine(activity: $0.activity) }.map { Text($0) },
            titleShown: shown, onSky: onHeader
        ) {
            if let page {
                // Share before the page's menu (ui/share-link).
                ActivityShare(page: page)
                ActivityPageMenu(page: page, exporting: $exporting)
            }
        }
    }

    private func retry() {
        state.eventSink(ActivityDetailEvent.Retry.shared)
    }
}

/// Share in the page's bar: one button, or the owner's menu with the Bluesky row under the share row (feed/bluesky-cross-post), which
/// opens the composer or, once posted, the post.
private struct ActivityShare: View {
    let page: ActivityDetailPage

    @Environment(\.openURL) private var openURL

    var body: some View {
        if let row = page.blueskyPost {
            ShareLinkMenu(link: page.shareLink) {
                Button {
                    if let posted = row as? BlueskyPostRow.Posted {
                        if let url = URL(string: posted.url) { openURL(url) }
                    } else if row is BlueskyPostRow.Offer {
                        page.eventSink(ActivityDetailEvent.PostToBluesky.shared)
                    }
                } label: {
                    Text(BlueskyComposeTexts.shared.shareRow(row: row))
                }
                .disabled(row is BlueskyPostRow.Pending)
            }
        } else {
            ShareLinkButton(link: page.shareLink)
        }
    }
}

/// That an activity no longer Public is still posted to Bluesky (feed/bluesky-cross-post), with Delete post (or Sign in again) and Open.
private struct StillPostedNotice: View {
    let url: String
    let manage: ActivityManage
    let send: (any ActivityDetailEvent) -> Void

    @Environment(\.openURL) private var openURL

    var body: some View {
        let texts = BlueskyComposeTexts.shared
        VStack(alignment: .leading, spacing: 8) {
            Text(texts.stillPostedTitle).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader)
            Text(texts.stillPostedLine(manage: manage)).font(.subheadline)
            HStack(spacing: 12) {
                if manage.canDeletePost {
                    AppSecondaryButton(texts.deletePost) { send(ActivityDetailEvent.DeleteBlueskyPost.shared) }
                        .disabled(manage.busy)
                } else {
                    AppSecondaryButton(texts.signInAgain) { send(ActivityDetailEvent.SignInAgain.shared) }
                }
                AppTextButton(texts.openPost) {
                    if let url = URL(string: url) { openURL(url) }
                }
            }
        }
        .insetTile()
        .padding(.top, 4)
    }
}

/// The loaded page: behind the hidden warning, or laid out by width, with its sheets and the combine prompt.
private struct ActivityPageBody: View {
    let page: ActivityDetailPage
    let content: KotlinContentState
    @Binding var exporting: Bool
    @Binding var titleGone: Bool
    @Binding var headerGone: Bool
    let retry: () -> Void

    @Environment(\.clock) private var clock
    @State private var openings = CardOpenings()
    @State private var memo = PageMemo()

    var body: some View {
        let texts = ActivityPageTexts.shared
        Group {
            if texts.waitsHidden(page: page) {
                // Opened by URI: lists never show it, so the page waits behind a warning.
                VStack(alignment: .leading, spacing: 8) {
                    Text(texts.hiddenTitle).font(.headline)
                    Text(texts.hiddenMessage).font(.subheadline)
                    AppSecondaryButton(texts.hiddenShow) { page.revealed.eventSink(texts.hiddenKey(page: page)) }
                }
                .padding(24)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            } else {
                // Made once per state, not on every measure.
                let logbook = LogbookTexts.shared.of(page: page, now: clock.now, zone: clock.kotlinZone)
                GeometryReader { geometry in
                    ActivityScroll(
                        page: page, layout: PageLayout(size: geometry.size, panesCards: page.panesCards), openings: openings, memo: memo,
                        logbook: logbook, content: content, titleGone: $titleGone, headerGone: $headerGone, retry: retry)
                }
            }
        }
        .onChange(of: PageCard.openKey(page, openings: nil)) { openings.settle(page) }
        .reporting(page.reporting)
        .blueskyComposer(
            page.composer,
            closed: { send(ActivityDetailEvent.Composer(event: BlueskyComposeOuterEvent.Closed.shared)) },
            outerEvent: { send(ActivityDetailEvent.Composer(event: $0)) }
        )
        .sheet(isPresented: $exporting) {
            if let export = page.export {
                ActivityExportSheet(export: export, send: send)
            }
        }
        // The presenter built the file: offer it, then say it was handed off, whatever came of it. A file that couldn't be written for
        // the share sheet is never offered: the sheet stays open and says so.
        .task(id: page.export?.file?.name) {
            guard let file = page.export?.file else { return }
            if await ActivityExportHandOff.share(file) {
                exporting = false
                send(ActivityDetailEvent.ExportHandedOff.shared)
            } else {
                send(ActivityDetailEvent.ExportShareFailed.shared)
            }
        }
        .alert(
            Text(page.combineSuggestion.map { texts.combineCue(cue: $0.cue) } ?? texts.title),
            isPresented: .shown(page.combineSuggestion?.asPrompt == true) { send(ActivityDetailEvent.NotNowSuggestion.shared) }
        ) {
            Button {
                send(ActivityDetailEvent.CombineSuggested.shared)
            } label: {
                Text(texts.combine)
            }
            Button(role: .cancel) {
                send(ActivityDetailEvent.NotNowSuggestion.shared)
            } label: {
                Text(texts.notNow)
            }
        } message: {
            if let suggestion = page.combineSuggestion {
                clock.text(texts.combineMessage(suggestion: suggestion, now: clock.now, zone: clock.kotlinZone))
            }
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}

/// How the page is laid out at a size: `paned`, with its trailing column, once a side pane fits and there are cards to stand beside it.
private struct PageLayout: Equatable {
    let width: CGFloat
    let paned: Bool

    /// The paned page's widest cards: the shared page's `CardsMaxWidth`, less its padding.
    private static let cardsWidth: CGFloat = 1_008
    /// The cards' side's width from which its strips go two to a row: the shared page's `TwoUpCardsMinWidth`.
    private static let twoColumns: CGFloat = 640

    init(size: CGSize, panesCards: Bool) {
        width = size.width
        paned = panesCards && SidePane.fits(size)
    }

    /// Where the groups' text starts and ends: short of the trailing column on a paned page.
    var edges: OpenEdges {
        paned ? .of(width: width, readable: Self.cardsWidth, column: SidePane.width) : .of(width: width)
    }

    /// Where the header's words start and its picture ends: across the page, the column too.
    var headerEdges: OpenEdges {
        paned ? .of(width: width, readable: Self.cardsWidth + SidePane.width) : edges
    }

    /// How far the trailing column stands from the page's end, so its text ends where the header's does.
    var columnInset: CGFloat { max(0, headerEdges.trailing - PageRhythm.gutter) }

    /// The header's picture beside its words.
    var beside: Bool { width >= OpenEdges.wide }

    /// How many strips go to a row.
    var columns: Int { (paned ? width - SidePane.width >= Self.twoColumns : width >= OpenEdges.wide) ? 2 : 1 }
}

/// The page's one list, the same at every width so turning an iPad keeps its place: the header across it, then its groups in the shared
/// page's order. On a paned page the social groups and All data leave it for the column laid over its trailing side (`TrailingColumn`),
/// and its rows end short of that. On any other, once the header's title has scrolled away, the page's section bar (`SectionBar`, over
/// `ActivityPageTexts.jumps`) stays under the bar: choosing a section scrolls to it, opening the strip it names, and the bar names the
/// first section on screen.
private struct ActivityScroll: View {
    let page: ActivityDetailPage
    let layout: PageLayout
    @Environment(\.stats) private var stats
    @Environment(\.opensAtJump) private var opensAtJump
    let openings: CardOpenings
    let memo: PageMemo
    let logbook: ActivityLogbook
    let content: KotlinContentState
    @Binding var titleGone: Bool
    @Binding var headerGone: Bool
    let retry: () -> Void

    /// Where the header's title ends in the list, which titles the bar once it has scrolled away, and where the header itself does.
    @State private var headline = ListHeadline()
    @State private var header = ListHeadline()
    /// Which section the bar names: the first on screen, or the one last jumped to until the reader scrolls themselves.
    @State private var follow = SectionFollow()
    /// The section a story item or the bar asked for, until the list has scrolled it on screen.
    @State private var pending: String?

    /// What follows the header on a paned page, which a jump into the column scrolls to, so the column stands under the bar.
    private static let pastHeader = "pastHeader"

    var body: some View {
        let sections = ActivitySections(
            page: page, units: stats.units, openings: openings, memo: memo, logbook: logbook, jump: { jump(key: $0) },
            titlePlaced: headline.placed(maxY:), headerPlaced: header.placed(maxY:)
        ) { key, seen in
            follow.seen(key, seen)
        }
        let jumps = self.jumps
        // The section bar shows once the header's title has gone under the bar.
        let pinned = titleGone && !layout.paned
        ScrollViewReader { proxy in
            List {
                sections.header(layout.headerEdges, beside: layout.beside, paned: layout.paned)
                RefreshStatusView(state: content, errorKind: .LoadActivity, retry: retry).listStatusRow()
                sections.notices
                if layout.paned {
                    JumpTarget(Self.pastHeader) {
                        Section { Color.clear.frame(height: 8).openRow().accessibilityHidden(true) }.listSectionSeparator(.hidden)
                    }
                } else {
                    sections.social
                }
                sections.cards(inPane: layout.paned, columns: layout.columns)
                sections.segments
                if !layout.paned { sections.allData(inPane: false) }
            }
            .openPage(edges: layout.edges)
            .contentMargins(.bottom, 24, for: .scrollContent)
            .stripMotion(PageCard.openKey(page, openings: openings))
            .pendingScroll($pending, proxy: proxy) { follow.shows($0) }
            // The section bar comes in as a jump scrolls, which stops a section too near the end to reach the top the bar's height short of
            // the page's end; the list would go the rest of the way when the reader came back from another tab. So the jump is aimed again
            // once the bar has taken its room, unless the reader has scrolled since.
            .onScrollGeometryChange(for: CGFloat.self) { scroll in
                scroll.contentInsets.top
            } action: { before, now in
                if now > before, let key = follow.chosen { proxy.scrollTo(key, anchor: .top) }
            }
            .onScrollPhaseChange { _, phase in
                follow.scrollPhase(phase)
            }
            .listHeadlineTitle($titleGone, headline)
            .listHeadlineTitle($headerGone, header)
            .headerBehind(header, shows: !headerGone)
            .task { if let opensAtJump { jump(key: opensAtJump) } }
            .onChange(of: pending) { _, key in
                if layout.paned, key == PageJump.Companion.shared.GROUP { withMotion { proxy.scrollTo(Self.pastHeader, anchor: .top) } }
            }
            .safeAreaInset(edge: .top, spacing: 0) {
                if pinned && jumps.count > 1 {
                    SectionBar(labels: jumps.map(\.label), selected: follow.selected(in: jumps.map(\.key))) { index in
                        jump(key: jumps[index].key)
                    }
                    .transition(.move(edge: .top).combined(with: .opacity))
                }
            }
            .motionAnimation(.easeInOut(duration: 0.2), value: pinned)
        }
        .overlay(alignment: .topTrailing) {
            if layout.paned {
                TrailingColumn(page: page, sections: sections, pending: $pending) { follow.shows($0) }
                    .frame(width: SidePane.width)
                    .modifier(UnderHeader(header: header))
                    .padding(.trailing, layout.columnInset)
            }
        }
    }

    private var jumps: [PageJump] { ActivityPageTexts.shared.jumps(page: page) }

    /// Scrolls to the section a story item or the bar names, first opening the strip its jump names: `pending` until its row is on
    /// screen, and named by the bar until the reader scrolls.
    private func jump(key: String) {
        openings.open(jumpingTo: key, on: page)
        pending = key
        follow.choose(key)
    }
}

/// A paned page's trailing column: likes and comments, Together with, training load and the All data row, or All data itself once opened
/// there, scrolling on its own.
private struct TrailingColumn: View {
    let page: ActivityDetailPage
    let sections: ActivitySections
    @Binding var pending: String?
    let reached: (String) -> Bool

    var body: some View {
        if page.allData != nil {
            ActivityDataList(data: page.data, openGear: { page.eventSink(ActivityDetailEvent.OpenGear(uri: $0)) }) {
                EmptyView()
            } header: {
                PageBar(
                    title: Text(ActivityDataTexts.shared.title),
                    actions: AnyView(
                        AppIconButton(.close, label: ActivityDataTexts.shared.close) {
                            page.eventSink(ActivityDetailEvent.CloseAllData.shared)
                        })
                )
            }
            // Afresh for each section it opens at.
            .id(page.allData?.description)
        } else {
            ScrollViewReader { proxy in
                List {
                    sections.social
                    sections.allData(inPane: true)
                }
                .openPage(edges: OpenEdges())
                .contentMargins(.bottom, 24, for: .scrollContent)
                .pendingScroll($pending, proxy: proxy, reached: reached)
            }
        }
    }
}

/// Starts a view at the header's foot, or at the page's top once the header has scrolled away; not drawn until the header is placed. Its own
/// modifier, so a scroll lays this alone out again.
private struct UnderHeader: ViewModifier {
    let header: ListHeadline

    @State private var top: CGFloat = 0

    func body(content: Content) -> some View {
        content
            .padding(.top, max(0, (header.maxY ?? 0) - top))
            .frame(maxHeight: .infinity, alignment: .top)
            .opacity(header.maxY == nil ? 0 : 1)
            .onGeometryChange(for: CGFloat.self) {
                $0.frame(in: .global).minY
            } action: {
                top = $0
            }
    }
}

extension CardOpenings {
    /// Opens the strip the page's jump at `key` names (`ActivityPageTexts.jumps`), if it is shut, before the page scrolls to it; nothing
    /// for a key no jump has, or a jump to no card.
    fileprivate func open(jumpingTo key: String, on page: ActivityDetailPage) {
        guard let section = ActivityPageTexts.shared.jumps(page: page).first(where: { $0.key == key })?.card,
            let card = page.page.cards.elements(as: MetricCard.self).first(where: { $0.section == section }),
            !isOpen(card, on: page)
        else { return }
        toggle(card, on: page)
    }
}

extension View {
    /// Scrolls to the row `pending` names, tried again while an opening card moves the rows, since a list scrolls only to a row it has
    /// placed, until `reached` says it is on screen or four seconds pass; then clears `pending`.
    fileprivate func pendingScroll(
        _ pending: Binding<String?>, proxy: ScrollViewProxy, reached: @escaping (String) -> Bool
    ) -> some View {
        task(id: pending.wrappedValue) {
            guard let key = pending.wrappedValue else { return }
            for _ in 0..<40 {
                withMotion { proxy.scrollTo(key, anchor: .top) }
                try? await Task.sleep(for: .milliseconds(100))
                // Another jump has taken over, and `pending` is its own.
                if Task.isCancelled { return }
                if reached(key) { break }
            }
            pending.wrappedValue = nil
        }
    }
}

/// A section a jump scrolls to, by its key: a list scrolls to the identity of a section, not to an id on a row inside one.
private struct JumpTarget<Content: View>: View {
    private let key: String
    private let content: Content

    init(_ key: String, @ViewBuilder content: () -> Content) {
        self.key = key
        self.content = content()
    }

    var body: some View {
        ForEach([key], id: \.self) { _ in content }
    }
}

extension EnvironmentValues {
    /// The section the activity page jumps to as it opens, for a test, which can't tap; nil everywhere else.
    @Entry var opensAtJump: String?
}

/// What the page draws that Kotlin takes a while to make, made once per route and activity rather than on every update: the route smoothed
/// for the map, and the activity's card content (which smooths it too). A card opening updates the page twice, once for the tap and once
/// for the presenter's state, and smoothing a long route each time held the main thread through the card's motion.
final class PageMemo {
    private var route: (key: RouteKey?, map: RouteMap?)?
    private var content: (activity: ActivityView, viewer: String?, card: ActivityCardContent)?

    /// A route by what it draws, since each state carries a new `ShownRoute` of the same line.
    private struct RouteKey: Equatable {
        let polyline: String
        let gaps: [Int32]?
        let ends: RouteEnds?

        init(_ route: ShownRoute) {
            polyline = route.polyline
            gaps = route.gaps?.elements(as: Int32.self)
            ends = route.ends
        }

        static func == (a: RouteKey, b: RouteKey) -> Bool { a.polyline == b.polyline && a.gaps == b.gaps && a.ends === b.ends }
    }

    func routeMap(_ page: ActivityDetailPage) -> RouteMap? {
        let key = page.route.map(RouteKey.init)
        if let route, route.key == key { return route.map }
        let map = ActivityPageTexts.shared.routeMap(page: page)
        route = (key, map)
        return map
    }

    func card(_ page: ActivityDetailPage) -> ActivityCardContent {
        let viewer = page.viewerDid.value
        if let content, content.activity === page.activity, content.viewer == viewer { return content.card }
        let card = ActivityCardContent.Companion.shared.of(activity: page.activity, viewerDid: viewer)
        content = (page.activity, viewer, card)
        return card
    }
}

/// The cards a tap has just opened or closed, shown so at once, in the same update as the tap, while the presenter's state follows a few
/// frames later; each is dropped once the state agrees, so the state stays what decides.
@Observable
final class CardOpenings {
    private var shown: [String: Bool] = [:]

    func isOpen(_ card: MetricCard, on page: ActivityDetailPage) -> Bool {
        shown[card.section.description] ?? page.isOpen(card: card)
    }

    /// Opens or closes `card` now, and asks the presenter to.
    func toggle(_ card: MetricCard, on page: ActivityDetailPage) {
        shown[card.section.description] = !isOpen(card, on: page)
        page.eventSink(ActivityDetailEvent.ToggleCard(section: card.section))
    }

    /// Forgets what `page`'s state now agrees with.
    func settle(_ page: ActivityDetailPage) {
        let cards = page.page.cards.elements(as: MetricCard.self)
        shown = shown.filter { key, open in cards.first { $0.section.description == key }.map { page.isOpen(card: $0) != open } ?? false }
    }
}

/// The page's cards in the sport's order, each in a section of its own keyed by its card (`PageJump.card`), so opening or closing one
/// changes rows inside its section rather than moving them between sections; "More charts" heads the first closed card after an open one.
private struct PageCard {
    let card: MetricCard
    let open: Bool
    let heading: Bool

    var id: String { PageJump.Companion.shared.card(section: card.section) }

    /// Which cards show open, as one value the list animates its changes on; with no `openings`, which the presenter has open.
    static func openKey(_ page: ActivityDetailPage, openings: CardOpenings?) -> String {
        page.page.cards.elements(as: MetricCard.self)
            .filter { openings?.isOpen($0, on: page) ?? page.isOpen(card: $0) }
            .map { $0.section.description }
            .joined(separator: ",")
    }

    /// The cards in rows of up to `columns` strips, as Kotlin's `ActivityPageCards.rows` lays them out for the shared page's grid too:
    /// an open card or a table takes a row of its own, and the strips between them fill rows in order, "More charts" over the first.
    static func rows(_ page: ActivityDetailPage, openings: CardOpenings, columns: Int) -> [[PageCard]] {
        ActivityPageCards.shared.rows(content: page.page, columns: Int32(columns)) { openings.isOpen($0, on: page) }
            .elements(as: CardRow.self)
            .map { row in
                row.cards.elements(as: MetricCard.self).map { PageCard(card: $0, open: row.open, heading: row.heading) }
            }
            .filter { !$0.isEmpty }
    }
}

/// What stands over a row of cards: a hairline between a strip and the row before or after it, "More charts" over the first strips after an
/// open card, else a group's gap (less before the first card beside the trailing column, whose rows start level with it).
private enum CardTop: View {
    case line, heading
    case gap(CGFloat)

    static func of(_ row: [PageCard], after before: [PageCard]?, first inPane: Bool) -> CardTop {
        if row.contains(where: \.heading) { return .heading }
        guard let before else { return .gap(inPane ? 0 : gapHeight) }
        // A table is a group of its own, whatever comes before it.
        let table = [row, before].contains { $0.first.map { DetailPackage.getIsTable($0.card.section) } ?? false }
        let strip = row.first?.open == false || before.first?.open == false
        return !table && strip ? .line : .gap(gapHeight)
    }

    /// The card's title row keeps the rest of the section gap over it.
    private static let gapHeight = PageRhythm.sectionGap - 11

    var body: some View {
        switch self {
        case .line: Hairline().openRow().accessibilityHidden(true)
        case .heading:
            SectionHeader(Text(ActivityPageTexts.shared.moreCharts)).environment(\.onOpenPage, true)
                .openRow(top: PageRhythm.sectionGap).transition(.opacity)
        case .gap(let height): Color.clear.frame(height: height).openRow().accessibilityHidden(true)
        }
    }
}

/// The page's sections, each placed by the layout above. `jump` scrolls to a story item's section; `titlePlaced` and `headerPlaced` hear
/// where the header's title and the header end on screen (`ListHeadline`); `seen` hears which of the section bar's sections are on screen.
private struct ActivitySections {
    let page: ActivityDetailPage
    let units: UnitSystem
    let openings: CardOpenings
    let memo: PageMemo
    let logbook: ActivityLogbook
    let jump: (String) -> Void
    let titlePlaced: (CGFloat) -> Void
    let headerPlaced: (CGFloat) -> Void
    var seen: ((String, Bool) -> Void)?

    private var texts: ActivityPageTexts { ActivityPageTexts.shared }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }

    private func anchor(_ key: String) -> PageAnchor {
        PageAnchor(key: key) { seen?(key, $0) }
    }

    private var card: ActivityCardContent { memo.card(page) }

    private var mosaic: MediaMosaic? {
        MediaMosaic.Companion.shared.of(
            hasRoute: memo.routeMap(page) != nil, photoCount: Int32(card.media.elements(as: MediaPhoto.self).count),
            hasEffort: picture != nil)
    }

    /// The picture the page opens with when it shows no route, before its charts load (feed/effort-pictures).
    private var picture: EffortPicture? { page.picture(units: units) }

    /// Scrolls to the section the picture is drawn from, opening its strip; nil while the page has none.
    private var openPicture: (() -> Void)? {
        page.pictureJump.map { section in { jump(section.key) } }
    }

    /// The violet header, from edge to edge of the list.
    func header(_ edges: OpenEdges, beside: Bool, paned: Bool) -> some View {
        JumpTarget(PageJump.Companion.shared.OVERVIEW) {
            Section {
                ActivityHeaderView(
                    page: page, card: card, logbook: logbook, map: memo.routeMap(page), mosaic: mosaic, picture: picture, beside: beside,
                    paned: paned, leading: edges.leading, trailing: edges.trailing, jump: jump, openPicture: openPicture,
                    titlePlaced: titlePlaced,
                    placed: headerPlaced
                )
                // Marked before the row's insets and background, which an id would otherwise keep from reaching the list.
                .anchored(anchor(PageJump.Companion.shared.OVERVIEW))
                .listRowInsets(EdgeInsets())
                // Under the safe area at a phone's sides too, once it is turned.
                .listRowBackground(HeaderColors.ground)
                .listRowSeparator(.hidden)
            }
            .listSectionSeparator(.hidden)
        }
    }

    /// Why the activity is labelled, right under the header.
    @ViewBuilder var notices: some View {
        let notices = card.notices()
        if !notices.isEmpty {
            FlowRow { NoticeChips(notices: notices) }.openRow(top: 12)
        }
    }

    /// What follows the header, in the page's one column or its trailing one: the races, the owner's lines about the recording, the likes
    /// and comments, who it was done with and the training load.
    @ViewBuilder var social: some View {
        races
        manage
        likesAndComments
        group
        trainingLoad
    }

    /// On the athlete's own activity, the races it finished, right under the header (segments/race-boards, design 3B).
    private var races: some View { ActivityRaceSections(page: page) }

    /// The other recordings and members, the combine banner, what an action reported and the notices, right after the header; nothing
    /// when there are none.
    @ViewBuilder private var manage: some View {
        if texts.showsManageLines(page: page) {
            OpenGroup(top: 12) { ActivityManageRows(page: page) }
        }
    }

    /// Everything social about the activity in one section: its counts and likers, then its comments in brief. Another app's shared
    /// activity (feed/formy-activities) has none here: the section names the app it came from, with a link to its page there. On the
    /// owner's own it says the copy is read-only here and leads with Bring into the app, the link a text action under it
    /// (feed/formy-adoption).
    @ViewBuilder private var likesAndComments: some View {
        if let from = page.sharedFrom {
            OpenGroup(top: 12) {
                Text(from).openQuiet()
                if page.canBringIn {
                    Text(ActivityPageTexts.shared.bringInExplained).font(.footnote).foregroundStyle(.secondary)
                        .openQuiet()
                    AppButton(ActivityPageTexts.shared.bringIn, wide: true) { send(ActivityDetailEvent.BringIn.shared) }.openQuiet()
                }
                if let link = page.sharedLink.flatMap(URL.init(string:)), let label = page.openShared {
                    Link(destination: link) { Text(label) }
                }
            }
        } else {
            // The action row's own touch height keeps it off what is above.
            OpenGroup(top: 0) {
                ActivityLikes(page: page).openQuiet()
                CommentsPreviewRows(preview: page.comments)
            }
        }
    }

    @ViewBuilder private var group: some View {
        if page.showsGroup {
            JumpTarget(PageJump.Companion.shared.GROUP) {
                ActivityTogether(page: page, anchor: anchor(PageJump.Companion.shared.GROUP))
            }
        }
    }

    /// A group's efforts; the first group's first row marks the Segments section for its chip.
    private func effortGroup(_ group: SegmentEffortGroup, first: Bool) -> some View {
        let rows: [SegmentEffortRow] = group.rows.elements(as: SegmentEffortRow.self)
        // Every bar in a group starts past its deepest indent, so the bars share one axis and their spans line up.
        let deepest: Int = rows.map { Int($0.depth) }.max() ?? 0
        let barIndent: CGFloat = CGFloat(deepest) * EffortGuides.indent
        return ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
            effortRow(row, barIndent: barIndent, first: first && index == 0)
        }
    }

    /// An effort's row, opening its segment.
    private func effortRow(_ row: SegmentEffortRow, barIndent: CGFloat, first: Bool) -> some View {
        let mark: PageAnchor? = first ? anchor(PageJump.Companion.shared.SEGMENTS) : nil
        let open: () -> Void = { send(texts.openEffort(effort: row.effort)) }
        return SegmentEffortRowView(row: row, barIndent: barIndent, anchor: mark, open: open)
    }

    private var trainingLoad: some View {
        TrainingLoadSection(figures: page.page.trainingLoad.elements(as: Figure.self))
    }

    /// The cards in the sport's order, each in its own section: its header row, and once open the rest of it (a table's first rows,
    /// then Show all). A closed card is a strip that opens it.
    @ViewBuilder func cards(inPane: Bool, columns: Int) -> some View {
        if let charts = page.page.charts {
            let rows = PageCard.rows(page, openings: openings, columns: columns)
            ForEach(Array(rows.enumerated()), id: \.element[0].id) { index, row in
                let top = CardTop.of(row, after: index > 0 ? rows[index - 1] : nil, first: inPane)
                Section {
                    top
                    if row.count > 1 {
                        strips(row, charts: charts)
                    } else if let item = row.first {
                        cardRows(item, charts: charts, inPane: inPane)
                    }
                }
                .listSectionSeparator(.hidden)
            }
        }
    }

    /// Strips side by side, each opening in place (to a row of its own) when tapped.
    private func strips(_ row: [PageCard], charts: ActivityCharts) -> some View {
        EqualColumns(columns: 2, spacing: 32) {
            ForEach(row, id: \.id) { item in
                CardHeaderRow(card: item.card, charts: charts, open: false) { openings.toggle(item.card, on: page) }
                    .anchored(anchor(item.id))
            }
        }
        .openInsets()
        .openQuiet()
    }

    @ViewBuilder private func cardRows(_ item: PageCard, charts: ActivityCharts, inPane: Bool) -> some View {
        let card = item.card
        let section = card.section
        let toggle: (() -> Void)? = DetailPackage.getIsTable(section) ? nil : { openings.toggle(card, on: page) }
        let table: DataSection? = DataSection.Companion.shared.of(section: section)
        let openAll: () -> Void = { send(ActivityDetailEvent.OpenAllData(section: table, inPane: inPane)) }
        Group {
            CardHeaderRow(card: card, charts: charts, open: item.open, toggle: toggle)
                .anchored(anchor(item.id))
                .openQuiet()
            if item.open {
                MetricCardRows(
                    card: card, charts: charts, missingZones: page.chartsMissingZones,
                    caption: texts.sourceCaption(page: page, section: section),
                    shownHeadline: 2,
                    maxRows: Int(DetailPackage.TABLE_PREVIEW_ROWS),
                    showAll: ActivityDataTexts.shared.showAll(section: section, charts: charts),
                    openAll: openAll,
                    setThresholds: { send(ActivityDetailEvent.OpenTrainingZones.shared) })
            }
        }
        .openInsets()
    }

    /// The page's last row, opening All data: in the side pane on a wide window (`inPane`), else as its own page.
    @ViewBuilder func allData(inPane: Bool) -> some View {
        let data = page.data
        if ActivityDataTexts.shared.offered(data: data) {
            JumpTarget(PageJump.Companion.shared.ALL_DATA) {
                OpenGroup {
                    AppListRow(Text(ActivityDataTexts.shared.rowTitle), summary: Text(ActivityDataTexts.shared.rowSummary(data: data))) {
                        send(ActivityDetailEvent.OpenAllData(section: nil, inPane: inPane))
                    }
                    .anchored(anchor(PageJump.Companion.shared.ALL_DATA))
                }
            }
        }
    }

    @ViewBuilder var segments: some View {
        let groups = page.segments.elements(as: SegmentEffortGroup.self)
        if !groups.isEmpty {
            JumpTarget(PageJump.Companion.shared.SEGMENTS) {
                OpenGroup {
                    ForEach(Array(groups.enumerated()), id: \.offset) { groupIndex, group in
                        effortGroup(group, first: groupIndex == 0)
                    }
                } heading: {
                    SectionHeader(Text(texts.segmentsHeading), help: nil) {
                        if let summary = texts.segmentsSummary(groups: groups) {
                            Text(summary).font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel))
                        }
                    }
                }
            }
        }
        CragSection(page: page)
        // The routes ticked on it, under the crag, or alone when the viewer may see the ticks but not the map (climbing/route-ticks).
        JumpTarget(PageJump.Companion.shared.ROUTES) {
            ActivityRoutesSection(page: page, anchor: anchor(PageJump.Companion.shared.ROUTES))
        }
        SpotSection(page: page)
        // The indoor venue a session was at, above the summits and passes (sites/venues).
        VenueSection(page: page)
        JumpTarget(PageJump.Companion.shared.SITES) {
            SitesReachedSection(page: page, anchor: anchor(PageJump.Companion.shared.SITES))
        }
        let lifts = page.lifts.elements(as: LiftRides.self)
        if !lifts.isEmpty {
            OpenGroup {
                ForEach(Array(lifts.enumerated()), id: \.offset) { _, lift in
                    Button {
                        send(texts.openLift(lift: lift))
                    } label: {
                        StatTableRow(value: Text(verbatim: texts.liftTime(lift: lift)), alignment: .center) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(verbatim: lift.name)
                                Text(texts.liftRides(lift: lift)).font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                        .foregroundStyle(.primary)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits(.isButton)
                }
            } heading: {
                SectionHeader(Text(texts.liftsHeading))
            }
        }
        TracksSection(page: page)
    }

}

/// What follows the header about this activity's place among others: the other recordings or the activity it records, a combined
/// activity's members (with the owner's Edit) or the activity it is part of, the combine banner, what an action reported and the notices.
private struct ActivityManageRows: View {
    let page: ActivityDetailPage

    /// The owner's combination sheet is open; a split that leaves nothing combined closes it.
    @State private var editing = false

    var body: some View {
        let texts = ActivityPageTexts.shared
        VStack(alignment: .leading, spacing: 6) {
            recordings
            members
            if let suggestion = page.combineSuggestion, !suggestion.asPrompt {
                CombineBanner(suggestion: suggestion, send: send)
            }
            if let manage = page.manage, let url = manage.stillPosted {
                StillPostedNotice(url: url, manage: manage, send: send)
            }
            if let error = page.manage?.error { ErrorMessage(error, layout: .row) }
            if let error = page.routeError { ErrorMessage(error, layout: .row) }
            ForEach(Array(texts.notices(page: page).enumerated()), id: \.offset) { _, notice in
                Text(notice).font(.footnote).foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 4)
        .sheet(isPresented: Binding(get: { editing && CombinationTexts.shared.offersEdit(page: page) }, set: { editing = $0 })) {
            EditCombinationSheet(page: page)
        }
    }

    /// The other devices that recorded this activity, each opening its recording; or, on a recording, the activity it records.
    @ViewBuilder private var recordings: some View {
        let texts = RecordingTexts.shared
        let activity = page.activity
        if let recordingOf = activity.record.recordingOf {
            Text(texts.recordingOf).font(.subheadline)
            AppTextButton(texts.openRecorded) {
                send(ActivityDetailEvent.OpenActivity(uri: recordingOf))
            }
        } else if let recordings = activity.recordings, !recordings.isEmpty {
            Text(texts.recordings).font(.footnote.weight(.semibold)).foregroundStyle(.secondary)
            ForEach(Array(recordings.enumerated()), id: \.offset) { _, recording in
                AppTextButton(texts.recordingName(recording: recording, activityStart: activity.record.startedAt)) {
                    send(ActivityDetailEvent.OpenActivity(uri: recording.uri))
                }
            }
        }
    }

    /// A combined activity's members, each opening its page; or, on a member, the combined activity it's part of.
    @ViewBuilder private var members: some View {
        let texts = RecordingTexts.shared
        let activity = page.activity
        if let combinedInto = activity.combinedInto {
            Text(texts.memberOf).font(.subheadline)
            AppTextButton(texts.openCombined) {
                send(ActivityDetailEvent.OpenActivity(uri: combinedInto))
            }
        } else if let members = activity.members, !members.isEmpty {
            HStack {
                Text(texts.members).font(.footnote.weight(.semibold)).foregroundStyle(.secondary)
                Spacer(minLength: 8)
                if CombinationTexts.shared.offersEdit(page: page) {
                    AppTextButton(CombinationTexts.shared.edit) {
                        editing = true
                    }
                    .font(.footnote)
                    .accessibilityLabel(Text(CombinationTexts.shared.editDescription))
                }
            }
            ForEach(Array(members.enumerated()), id: \.offset) { _, member in
                AppTextButton(texts.memberName(member: member)) {
                    send(ActivityDetailEvent.OpenActivity(uri: member.uri))
                }
            }
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}

/// On the owner's page until they decide: Combine, or Don't combine, which stops suggesting the pair.
private struct CombineBanner: View {
    let suggestion: CombineSuggestionState
    let send: (any ActivityDetailEvent) -> Void

    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ActivityPageTexts.shared
        // A tile on the page (the design system's `insetTile`), as the shared page's.
        VStack(alignment: .leading, spacing: 8) {
            Text(texts.combineCue(cue: suggestion.cue)).font(.subheadline.weight(.semibold))
            clock.text(texts.combineMessage(suggestion: suggestion, now: clock.now, zone: clock.kotlinZone)).font(.subheadline)
            if let error = suggestion.error { ErrorMessage(error, layout: .row) }
            HStack(spacing: 12) {
                AppButton(texts.combine) { send(ActivityDetailEvent.CombineSuggested.shared) }
                    .disabled(suggestion.busy)
                AppTextButton(texts.dontCombine) {
                    send(ActivityDetailEvent.DontCombineSuggestion.shared)
                }
                .disabled(suggestion.busy)
            }
        }
        .insetTile()
        .padding(.top, 4)
    }
}

/// The action row (DESIGN.md "Action row": Like on someone else's, whose count shows or hides who liked it, and the comment icon and
/// count, which open the Comments screen), why a like couldn't be given, and who liked it once shown.
private struct ActivityLikes: View {
    let page: ActivityDetailPage

    var body: some View {
        let texts = ActivityPageTexts.shared
        let comments = page.comments
        let openComments = { comments.eventSink(CommentsPreviewEvent.OpenAll.shared) }
        CardActionRow(
            like: .like(
                count: texts.likes(page: page),
                label: texts.like,
                liked: page.liked,
                countTap: texts.showsLikesToggle(page: page)
                    ? CountTap(label: texts.likesToggle(shown: page.likesList != nil)) {
                        send(ActivityDetailEvent.ToggleLikesList.shared)
                    } : nil,
                toggle: page.offersLike ? { send(ActivityDetailEvent.ToggleLike.shared) } : nil
            ),
            comment: CardAction(
                icon: .comment, count: comments.cardCount, label: comments.openText,
                countTap: CountTap(label: comments.openText, action: openComments), action: openComments)
        )
        // The hairline under it runs the section's width, as under the rows that follow.
        .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
        if let error = page.likeError {
            ErrorMessage(error, layout: .row)
        }
        if let error = page.blockError {
            ErrorMessage(error, layout: .row)
        }
        if let likers = page.likesList {
            LikersList(list: likers) { send(ActivityDetailEvent.OpenProfile(did: $0.did)) }
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}

/// The athletes it was done together with, each opening their activity, and on the owner's page Leave or Rejoin group, Add people and,
/// on their copy of another's activity, Leave group.
private struct ActivityTogether: View {
    let page: ActivityDetailPage
    /// Marks the first partner's row, which the story's "with Bob" scrolls to.
    let anchor: PageAnchor

    var body: some View {
        let texts = ActivityPageTexts.shared
        let named = !page.partners.elements(as: GroupPartner.self).isEmpty
        OpenGroup(top: named ? PageRhythm.sectionGap : PageRhythm.groupGap, titled: named) {
            ForEach(Array(page.partners.elements(as: GroupPartner.self).enumerated()), id: \.offset) { index, partner in
                let name = AppStrings.string(LabelText.shared.name(account: partner.author))
                AppItemRow(Text(verbatim: name), opens: { send(ActivityDetailEvent.OpenActivity(uri: partner.uri)) }) {
                    Avatar(account: partner.author, name: name, size: 32)
                }
                .anchored(index == 0 ? anchor : nil)
            }
            if let own = page.ownGroup {
                if own.left { Text(texts.groupLeft).font(.footnote).foregroundStyle(.secondary) }
                Button {
                    send(texts.groupEvent(own: own))
                } label: {
                    Text(texts.groupButton(own: own))
                }
                .disabled(own.busy)
                if let error = own.error { ErrorMessage(error, layout: .row) }
            }
            if page.isOwnCopy {
                Button {
                    send(ActivityDetailEvent.LeaveCopyGroup.shared)
                } label: {
                    Text(texts.leaveCopyGroup)
                }
                .disabled(page.leavingCopyGroup)
                if let error = page.copyGroupError { ErrorMessage(error, layout: .row) }
            }
            if page.canAddPeople {
                Button {
                    send(ActivityDetailEvent.AddPeople.shared)
                } label: {
                    Text(texts.addPeople)
                }
            }
        } heading: {
            SectionHeader(Text(texts.togetherWith))
        }
    }

    private func send(_ event: any ActivityDetailEvent) {
        page.eventSink(event)
    }
}

/// One of the activity's efforts: its segment's name, indented under the effort it's nested in and joined to it by guide lines, why it
/// isn't ranked, e-bike and its marks under it, and its time, with a bar under it marking its span within its group when the group
/// has more than one; a tap opens its segment. Its words are Kotlin's (`EffortTexts`), as the shared row's are.
private struct SegmentEffortRowView: View {
    let row: SegmentEffortRow
    let barIndent: CGFloat
    /// The Segments chip's mark, on the first row.
    var anchor: PageAnchor?
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            VStack(alignment: .leading, spacing: 8) {
                EffortLine(
                    effort: row.effort, label: Text(verbatim: row.label),
                    marks: EffortTexts.shared.marks(effort: row.effort).elements(as: EffortMark.self)
                )
                .padding(.leading, CGFloat(row.depth) * EffortGuides.indent)
                if let start = row.spanStart, let end = row.spanEnd {
                    EffortSpanBar(start: CGFloat(start), end: CGFloat(end))
                        .padding(.leading, barIndent)
                }
            }
            .padding(.vertical, EffortGuides.padding)
            .background(alignment: .topLeading) { EffortGuides(row: row) }
            .foregroundStyle(.primary)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .anchored(anchor)
        .openInsets(vertical: 0)
        // A nested effort's guides run on from the row above, so no line parts them.
        .listRowSeparator(row.depth > 0 ? .hidden : .automatic, edges: .top)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}

/// A nested effort's guide lines in its indent, as the shared card draws them: each ancestor's that continues past it as a full-height
/// line, and its own from the top turning to meet its name, ending there when it's the last nested under its parent.
struct EffortGuides: View {
    let row: SegmentEffortRow

    /// How far each depth indents, with its guide line down the middle.
    static let indent: CGFloat = 20
    /// The row's padding above its name.
    static let padding: CGFloat = 10

    @ScaledMetric(relativeTo: .body) private var lineHeight: CGFloat = 22

    var body: some View {
        if row.depth > 0 {
            let guides = (0..<row.guideCount).map { row.guideAt(index: $0) }
            let depth = Int(row.depth)
            let meet = Self.padding + lineHeight / 2
            let last = row.lastChild
            Canvas { context, size in
                var path = Path()
                for (i, continues) in guides.enumerated() where continues {
                    let x = Self.indent * CGFloat(i) + Self.indent / 2
                    path.move(to: CGPoint(x: x, y: 0))
                    path.addLine(to: CGPoint(x: x, y: size.height))
                }
                let own = Self.indent * CGFloat(depth - 1) + Self.indent / 2
                path.move(to: CGPoint(x: own, y: 0))
                path.addLine(to: CGPoint(x: own, y: last ? meet : size.height))
                path.move(to: CGPoint(x: own, y: meet))
                path.addLine(to: CGPoint(x: Self.indent * CGFloat(depth) - 2, y: meet))
                context.stroke(path, with: .color(Color(.separator)), lineWidth: 1)
            }
            .environment(\.layoutDirection, .leftToRight)
            .flipsForRightToLeftLayoutDirection(true)
            .accessibilityHidden(true)
        }
    }
}

/// A thin track with the stretch from `start` to `end` (fractions of its width) filled.
struct EffortSpanBar: View {
    let start: CGFloat
    let end: CGFloat

    var body: some View {
        GeometryReader { geometry in
            let width = geometry.size.width
            Capsule().fill(Color(.secondarySystemFill))
                .overlay(alignment: .leading) {
                    Capsule().fill(Color(.secondaryLabel))
                        .frame(width: max(geometry.size.height, width * (end - start)))
                        .offset(x: width * start)
                }
        }
        .frame(height: 4)
        .clipShape(Capsule())
        .accessibilityHidden(true)
    }
}

#if DEBUG
    #Preview("Activity") {
        SamplePages(Samples.activityDetail) { state in NavigationStack { ActivityPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Activity, its mosaics") {
        SamplePages(Samples.activityDetailMosaics) { state in NavigationStack { ActivityPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Activity, beyond loading") {
        SamplePages(Samples.activityDetailVariants) { state in NavigationStack { ActivityPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Activity, its Race card") {
        SamplePages(Samples.activityDetailRaces) { state in NavigationStack { ActivityPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif

/// The crag a climb was at (sites/crags), above the summits and passes, as the shared `CragCard`: one place row with its sandstone mark
/// (a boulder field's boulder), its name, its kicker and area; the row opens the crag.
private struct CragSection: View {
    let page: ActivityDetailPage

    var body: some View {
        let texts = SitesReachedTexts.shared
        if let row = texts.crag(activity: page.activity) {
            ReachedPlaceSection(
                title: texts.cragTitle, rows: [row], mark: { _ in .crag(boulder: texts.isBoulderField(activity: page.activity)) },
                page: page)
        }
    }
}

/// The indoor venue a session was at (sites/venues), above the summits and passes, as the shared `VenueCard`: one place row with its steel
/// mark holding the lead facility's glyph, its name and its facilities, and for its athlete which of their sessions there it is trailing
/// ("14th" over "your session"); the row opens the venue. Absent where the viewer may not see the visit.
private struct VenueSection: View {
    let page: ActivityDetailPage

    var body: some View {
        let texts = SitesReachedTexts.shared
        if let row = texts.venue(activity: page.activity) {
            ReachedPlaceSection(
                title: texts.venueTitle, rows: [row], mark: { _ in .venue(glyph: texts.venueGlyph(activity: page.activity).drawable) },
                page: page)
        }
    }
}

/// The surf or swim spot a session was at (sites/water-spots), as the shared `SpotCard`: one place row with its sea-glass mark, its name,
/// its kicker and break or water, and the time inside trailing; the row opens the spot. With no spot, the owner of a session at a break no
/// spot covers sees the shared `SpotPromptCard`: Not at a spot yet, and Add spot.
private struct SpotSection: View {
    let page: ActivityDetailPage

    var body: some View {
        let texts = SitesReachedTexts.shared
        if let row = texts.spot(activity: page.activity) {
            ReachedPlaceSection(
                title: texts.spotTitle, rows: [row], mark: { _ in .water(glyph: texts.spotGlyph(activity: page.activity).drawable) },
                page: page)
        } else if page.canCreateSpot {
            let pageTexts = ActivityPageTexts.shared
            OpenGroup {
                VStack(alignment: .leading, spacing: 8) {
                    Text(pageTexts.spotPromptTitle).font(.headline)
                    Text(pageTexts.spotPromptLine(activity: page.activity)).font(.subheadline).foregroundStyle(.secondary)
                    AppSecondaryButton(pageTexts.addSpot) { page.eventSink(ActivityDetailEvent.CreateSpot.shared) }
                }
                .padding(.vertical, 4)
            }
        }
    }
}

/// The lap tracks the activity went round (segments/lap-tracks), after its lifts, as the shared `ActivityTracksCard`: a row per track,
/// its sign's swatch, its name and line ("Circuit · 15 laps · 14:31 on track"), its marks under them, and trailing its value over what it
/// is ("56.2" over "best lap"), opening the track's page. What each row says is Kotlin's (`TrackSession`).
private struct TracksSection: View {
    let page: ActivityDetailPage

    var body: some View {
        let tracks = page.tracks.elements(as: TrackSession.self)
        if !tracks.isEmpty {
            OpenGroup {
                ForEach(Array(tracks.enumerated()), id: \.offset) { _, track in
                    Button {
                        page.eventSink(track.open)
                    } label: {
                        StatTableRow(
                            value: Text(verbatim: track.value), valueLabel: Text(track.valueLabel), alignment: .center
                        ) {
                            HStack(alignment: .firstTextBaseline, spacing: 12) {
                                TrackSwatch(look: track.look)
                                    .alignmentGuide(.firstTextBaseline) { [raise = Self.swatchRaise] in
                                        $0[VerticalAlignment.center] + raise
                                    }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(verbatim: track.name)
                                    Text(track.line).font(.footnote).foregroundStyle(.secondary)
                                    EffortMarks(marks: track.marks.elements(as: EffortMark.self))
                                }
                            }
                        }
                        .foregroundStyle(.primary)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits(.isButton)
                }
            } heading: {
                SectionHeader(Text(ActivityPageTexts.shared.tracksHeading))
            }
        }
    }

    /// How far above the name's baseline the swatch is centred: half the body text's capital height, at the reader's text size.
    private static var swatchRaise: CGFloat { UIFont.preferredFont(forTextStyle: .body).capHeight / 2 }
}

/// The summits and passes the activity reached (sites/summits), after its segments, as the shared `SitesReachedCard`: a place row per
/// site in the order reached, with its granite mark, its name, what it is and how far in, and its elevation trailing; a row opens the site.
private struct SitesReachedSection: View {
    let page: ActivityDetailPage
    /// Marks its first row, which the header's first visits scroll to.
    let anchor: PageAnchor
    @Environment(\.stats) private var stats

    var body: some View {
        let rows = SitesReachedTexts.shared.rows(activity: page.activity, units: stats.units)
        if !rows.isEmpty {
            ReachedPlaceSection(
                title: SitesReachedTexts.shared.title, rows: rows, mark: { .summit(pass: $0.pass) }, page: page, anchor: anchor)
        }
    }
}

/// A card of places the activity was at or reached, under `title`: a place row per site with the mark `mark` gives it, its name, its line
/// and its figure trailing, each opening the site.
private struct ReachedPlaceSection: View {
    let title: any AppText
    let rows: [SiteReachedRow]
    let mark: (SiteReachedRow) -> PlaceMark
    let page: ActivityDetailPage
    /// Marks the first row, for a section the page jumps to.
    var anchor: PageAnchor?

    var body: some View {
        OpenGroup {
            ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
                PlaceRow(
                    mark: mark(row), name: Text(row.name), line: Text(row.line), value: row.elevation,
                    note: row.note,
                    opens: { page.eventSink(ActivityDetailEvent.OpenSite(uri: row.uri)) }
                )
                .anchored(index == 0 ? anchor : nil)
            }
        } heading: {
            SectionHeader(Text(title))
        }
    }
}
