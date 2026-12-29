import SwiftUI

/// A dive site's page (DESIGN.md "Place page"; sites/site-records, site-conditions, site-regulars, site-names), drawn from the states
/// `SitePresenter` publishes, laid out as the segment page is (ui/card-pages): its centre and radius on the native route map filling
/// the page, and over it a sheet (`MapSheetLayout`) headed by the site's place sign (`PlacePageLayout`, `PlaceSignView`: navy with the diver-down flag, "Dive
/// site", its name and status, Deepest, Dives and Water, and "originally" its old name), on a wider window the sign and the list in a
/// 380-point column beside the map. The sheet's list: the Conditions card (water, visibility and typical depth, and the months or ranges
/// under them), photos from the dives here (the last saying how many more, each opening full screen in its dive's photos), Top regular
/// and Your dives side by side for an active site, what's nearby (`AmenitySection`, places/amenities), one grouped section of strips (Names with `PlaceNamesSection` inside, About with the
/// credit and status) opening in place one at a time from `state.openStrip`, then the dives the viewer may see as native activity cards,
/// page by page. The bar shows no title, since the sign names the page; the title stays for VoiceOver. Every word and condition is
/// Kotlin's (`SitePageTexts`, `SiteTexts`, `PlaceNameTexts`, `SiteState` and its `sign`), shared with the Compose page. The
/// place-name sheet and its delete confirmation show over it (`placeNames(_:)`).
///
/// Named `SitePage` because `SiteView` is the lexicon class it shows.
struct SitePage: View {
    let state: SiteState

    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadDiveSite, retry: retry) {
            // The site is read from the typed getter, never from the content's erased value.
            if let site = state.site, let sign = state.sign(units: stats.units) {
                PlacePageLayout(
                    sign: sign, routeMap: state.routeMap, lineArrowAt: state.lineArrowAt, amenities: state.amenities.map(MapAmenities.init)
                ) { list(site) }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .pageTitle(
            Text(verbatim: state.site.map { PlaceNameTexts.shared.currentName(site: $0) } ?? ""), titleShown: state.site == nil
        )
        // A route opened from a crag's Routes card goes back to the crag by name, even while the sign hides the bar's title.
        .backButtonTitle(state.site.map { PlaceNameTexts.shared.currentName(site: $0) })
        .placeNames(state.names)
        // A crag's report sheet and its steward's status sheet (sites/crags).
        .trailReportSheet(state.reports)
        .trailStatusSheet(state.status)
    }

    /// The sheet's or column's list, which a snapshot draws whole.
    func list(_ site: SiteView) -> some View {
        PagedList(
            state.dives, of: ActivityView.self, errorKind: .LoadDiveSiteDives, id: { $0.uri.value }, keepsTop: true,
            sections: { dives in PagedSection.each(dives) { $0.uri.value } }, open: true, retry: retryDives,
            loadMore: { send(SiteEvent.LoadMoreDives.shared) }
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadDiveSite, retry: retry).listStatusRow()
            // The middle detent shows the sign and this card (ui/card-pages); each card marks its own row as the lead.
            if state.hasReports {
                // Its official or steward band first, then climbers' or the water's word (sites/crags, sites/water-spots).
                if let card = state.reports.card {
                    TrailConditionsSection(fields: state.reports, card: card, lead: true, top: PlacePage.firstTop)
                }
            } else if state.isSummitOrPass || state.isVenue {
                // A summit's or pass's log, or Your sessions here at a venue (sites/venues).
                if let visits = state.yourVisits { SiteYourVisitsSection(state: state, visits: visits) }
            } else {
                SiteConditionsSection(state: state)
            }
            let photos = state.shownPhotos
            if !photos.isEmpty {
                OpenGroup {
                    SitePhotos(photos: photos, more: state.morePhotos) { send(SiteEvent.OpenPhoto(photo: $0)) }.openRow(picture: true)
                } heading: {
                    SectionHeader(Text(SitePageTexts.shared.photosTitle))
                }
            }
            // A venue's Sports here, its sport choice, then one Regulars card for the chosen sport (sites/venues).
            if state.isVenue {
                VenueSportsSection(state: state, send: send)
            } else if let regulars = state.regulars {
                // The blocks are headed as groups are, so they stand as far from what is over them.
                OpenGroup(top: PageRhythm.sectionGap) {
                    SiteLeaders(regulars: regulars, kind: state.kind) { send(SiteEvent.OpenRegulars.shared) }.openInsets(vertical: 0)
                }
            }
            // A crag's routes, after Top regular and Your visits (sites/crags, climbing/route-records).
            if let routes = state.routes {
                CragRoutesSection(card: routes, send: send)
            }
            // A dive site's dive centres, or a summit's, pass's or crag's trailheads and parking (places/amenities), before the strips.
            if let amenities = state.amenities {
                AmenitySection(list: amenities)
            }
            SiteStrips(state: state, site: site, first: stripsFirst, send: send)
            // The dives' heading, over them.
            OpenGroup {
            } heading: {
                SectionHeader(Text(SiteTexts.shared.visitsHeading(kind: state.kind)))
            }
        } row: { dive in
            card(dive)
        } empty: {
            EmptyMessage(SiteTexts.shared.noVisits(kind: state.kind))
        }
    }

    /// Whether nothing stands between the sign and the strips.
    private var stripsFirst: Bool {
        !state.hasReports && state.isSummitOrPass && state.yourVisits == nil && state.shownPhotos.isEmpty && state.regulars == nil
            && state.routes == nil && state.amenities == nil
    }

    /// A dive as the shared page shows it: no author link and no Like, its photos opening the dive as the card does.
    private func card(_ dive: ActivityView) -> some View {
        ActivityCardView(
            activity: dive,
            viewerDid: state.viewerDid,
            revealed: state.revealed,
            authorClickable: false,
            showsActions: false
        ) { event in
            if event is ActivityListEvent.Open || event is ActivityListEvent.OpenMedia {
                send(SiteEvent.OpenDive(uri: dive.uri))
            }
        }
    }

    private func retry() {
        send(SiteEvent.Retry.shared)
    }

    private func retryDives() {
        send(SiteEvent.RetryDives.shared)
    }

    private func send(_ event: any SiteEvent) {
        state.eventSink(event)
    }
}

/// The Conditions card (sites/site-conditions): water, visibility and typical depth as Stat Blocks, then how many dives they come
/// from and a row per month when more than one month has dives, else the ranges; "No conditions yet" without any.
private struct SiteConditionsSection: View {
    let state: SiteState
    @Environment(\.stats) private var stats

    var body: some View {
        let texts = SitePageTexts.shared
        let figures = state.conditionFigures(units: stats.units)
        OpenGroup(top: PlacePage.firstTop) {
            // One row, marked as the map sheet's lead: the mark goes on the row, never on the group's Section, which it would fold into
            // one centred cell.
            VStack(alignment: .leading, spacing: 8) {
                if let conditions = state.conditions, !figures.isEmpty {
                    FigureRow(figures, spacing: 0, font: .headline).padding(.bottom, 4)
                    SiteConditionsDetail(conditions: conditions)
                } else {
                    Text(texts.conditionsNone).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .mapSheetLead()
            .openInsets(vertical: 0)
        } heading: {
            SectionHeader(Text(texts.conditionsTitle))
        }
    }
}

/// The viewer's own log at a summit or pass (sites/summits), as the shared `YourVisitsCard`: how many times, the first and the latest as
/// Stat Blocks in thirds, and their first this year under them when they have been this year.
private struct SiteYourVisitsSection: View {
    let state: SiteState
    let visits: SiteViewerVisits

    var body: some View {
        let texts = SitePageTexts.shared
        OpenGroup(top: PlacePage.firstTop) {
            // One row, marked as the map sheet's lead on the row rather than the Section (see `SiteConditionsSection`).
            VStack(alignment: .leading, spacing: 8) {
                FigureRow(state.shownYourVisitFigures, spacing: 0, font: .headline).padding(.bottom, 4)
                if let first = texts.firstThisYear(visits: visits) {
                    Text(first).font(.footnote).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .mapSheetLead()
            .openInsets(vertical: 0)
        } heading: {
            SectionHeader(Text(state.yourVisitsTitle))
        }
    }
}

/// A venue's Sports here, the sport choice and its Regulars (sites/venues), as the shared page: each sport's icon, its name over the
/// facility it is done on and its visits trailing; then All and each sport, segmented for two to four sports, a menu for more and nothing
/// for one; then one Regulars block for the chosen sport, its top regular and the viewer's place, opening the whole board.
private struct VenueSportsSection: View {
    let state: SiteState
    let send: (any SiteEvent) -> Void

    var body: some View {
        let texts = VenuePageTexts.shared
        let rows = state.shownSportRows
        if !rows.isEmpty {
            // First under the sign for an athlete with no session here yet.
            OpenGroup(top: PlacePage.top(first: state.yourVisits == nil && state.shownPhotos.isEmpty)) {
                ForEach(rows.indices, id: \.self) { index in
                    let row = rows[index]
                    HStack(spacing: 12) {
                        SportIcon(row.icon).foregroundStyle(.secondary)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(row.title)
                            if let line = row.line { Text(line).font(.footnote).foregroundStyle(.secondary) }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Text(row.visits).monospacedDigit().lineLimit(1).fixedSize()
                    }
                    .accessibilityElement(children: .combine)
                }
            } heading: {
                SectionHeader(Text(texts.sportsTitle))
            }
        }
        if let choice = state.sportChoice {
            OpenGroup {
                BoardFilters {
                    if state.sportSegmented { BoardSegments(choice) { send(SiteEvent.SportChosen(sport: $0)) } }
                } menus: {
                    if !state.sportSegmented { BoardMenu(choice) { send(SiteEvent.SportChosen(sport: $0)) } }
                }
            }
        }
        if let regulars = state.regulars {
            // Close under the choice that says whose regulars these are.
            OpenGroup(top: state.sportChoice == nil ? PageRhythm.sectionGap : PageRhythm.groupGap) {
                LeaderCardView(
                    title: texts.regularsTitle(sport: state.sport), leader: regulars.leader?.athlete,
                    value: SitePageTexts.shared.regularValue(entry: regulars.leader, kind: state.kind),
                    none: texts.regularsNone, own: SitePageTexts.shared.yourRank(viewer: regulars.viewer)
                ) { send(SiteEvent.OpenRegulars.shared) }
                .openInsets(vertical: 0)
            }
        }
    }
}

/// Photos from the dives loaded here, newest first, in a row that scrolls sideways; the last says how many more. A tap opens one full
/// screen in its dive's photos.
private struct SitePhotos: View {
    let photos: [SitePhoto]
    let more: (any AppText)?
    let open: (SitePhoto) -> Void
    @Environment(\.openEdges) private var edges

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(spacing: 6) {
                ForEach(photos.indices, id: \.self) { index in
                    let photo = photos[index]
                    Button {
                        open(photo)
                    } label: {
                        RemoteImage(photo.url, maxSize: CGSize(width: 88, height: 88)) { Color.clear }
                            .frame(width: 88, height: 88)
                            .background(Color(.secondarySystemFill))
                            .overlay {
                                if let more, index == photos.count - 1 { MorePhotosOverlay(more: more) }
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(
                        Text(PhotoLabels.shared.of(alt: photo.alt, index: Int32(index), count: Int32(photos.count), subject: nil))
                    )
                    .accessibilityAddTraits(.isImage)
                }
            }
        }
        // The row runs to the list's edges, its first photo on the gutter.
        .contentMargins(.horizontal, edges?.bleeds == true ? PageRhythm.gutter : 0, for: .scrollContent)
    }
}

/// For an active site, Top regular and Your dives side by side, one under the other when too narrow.
private struct SiteLeaders: View {
    let regulars: RegularsSummary
    let kind: String
    let open: () -> Void

    var body: some View {
        let texts = SitePageTexts.shared
        LeaderCardsRow {
            LeaderCardView(
                title: texts.topRegular, leader: regulars.leader?.athlete,
                value: texts.regularValue(entry: regulars.leader, kind: kind),
                none: SiteTexts.shared.regularsNone(kind: kind),
                own: nil, stacked: true, open: open
            )
            LeaderCardView(
                title: texts.yourBoardTitle(kind: kind), leader: regulars.viewer?.athlete,
                value: texts.regularValue(entry: regulars.viewer, kind: kind),
                none: texts.yourDivesNone, own: texts.yourRank(viewer: regulars.viewer), stacked: true, open: open
            )
        }
    }
}

/// A crag's Routes (climbing/route-records), as the shared `RoutesCard`: style chips at a crag of two or more styles, its first
/// routes easiest first under a heading per grade band, each opening the route, then "All 64 routes" opening the Crag routes page.
struct CragRoutesSection: View {
    let card: CragRoutesCard
    let send: (any SiteEvent) -> Void

    var body: some View {
        OpenGroup {
            CragRouteStyleChips(chips: card.summary.chips.elements(as: StyleChip.self), isChosen: { card.isChosen(chip: $0) }) {
                send(SiteEvent.RouteStyleChosen(style: $0))
            }
            .openInsets(vertical: 0)
            .openQuiet()
            RouteBandRows(bands: card.bands.elements(as: RouteBand.self)) { route in
                let view = card.viewOf(route: route)
                RouteRow(route: route, best: view?.viewer?.best, ascents: view?.ascents) {
                    send(SiteEvent.OpenRoute(route: route))
                }
            }
            AppListRow(Text(card.allText)) { send(SiteEvent.OpenCragRoutes.shared) }
        } heading: {
            SectionHeader(Text(.routeCragRoutes))
        }
    }
}

/// Names and About as disclosure rows of one group, split by a hairline, opened from `state.openStrip`, one at a time.
private struct SiteStrips: View {
    let state: SiteState
    let site: SiteView
    /// Whether they are the first group under the sign (a summit no one has logged).
    let first: Bool
    let send: (any SiteEvent) -> Void

    var body: some View {
        let texts = SitePageTexts.shared
        let proposals = state.proposals.elements(as: SegmentNameProposalView.self)
        let history = state.history.elements(as: SegmentNameAdoption.self)
        let namesLabel = StripLabel(
            Text(texts.namesTitle),
            summary: Text(
                PlaceNameTexts.shared.summary(
                    currentName: PlaceNameTexts.shared.currentName(site: site), proposals: Int32(proposals.count),
                    canPropose: state.canPropose)))
        let namesOpen = PlaceNameTexts.shared.shows(
            proposals: Int32(proposals.count), history: Int32(history.count), canPropose: state.canPropose, fields: state.names)
        OpenGroup(top: first ? PlacePage.firstTop - 8 : PageRhythm.groupGap) {
            if namesOpen {
                DisclosureGroup(isExpanded: binding(.Names)) {
                    PlaceNamesRows(
                        fields: state.names, proposals: proposals, history: history, canPropose: state.canPropose, canVote: state.canVote)
                } label: {
                    namesLabel
                }
            } else {
                namesLabel.accessibilityElement(children: .combine)
            }
            DisclosureGroup(isExpanded: binding(.About)) {
                SiteAbout(site: site, spotAbout: state.shownSpotAbout) { send(SiteEvent.OpenOriginal.shared) }
                    .openInsets(vertical: 4)
                    .openQuiet()
            } label: {
                StripLabel(Text(texts.aboutTitle), summary: Text(texts.aboutSummary(site: site)))
            }
        }
        .stripMotion(state.openStrip)
    }

    private func binding(_ strip: SiteStrip) -> Binding<Bool> {
        .strip(isOpen: { state.isOpen(strip: strip) }, toggle: { send(SiteEvent.ToggleStrip(strip: strip)) })
    }
}

/// The conditions' detail under their figures (sites/site-conditions): how many dives they come from, then a row per month (month, water, visibility,
/// dives) when more than one month has dives, else the ranges.
private struct SiteConditionsDetail: View {
    let conditions: DiveSiteConditions

    @Environment(\.stats) private var stats

    var body: some View {
        Text(SiteTexts.shared.conditionsFrom(conditions: conditions)).font(.footnote).foregroundStyle(.secondary)
        let months = SitePageTexts.shared.months(conditions: conditions, units: stats.units)
        if months.isEmpty {
            ForEach(Array(SiteTexts.shared.conditionLines(conditions: conditions, units: stats.units).enumerated()), id: \.offset) {
                _, line in Text(line)
            }
        } else {
            VStack(spacing: 6) {
                monthRow(SitePageTexts.shared.monthColumns, header: true).accessibilityHidden(true)
                ForEach(Array(months.enumerated()), id: \.offset) { _, month in
                    monthRow(month, header: false).accessibilityElement(children: .combine)
                }
            }
        }
    }
}

extension SiteConditionsDetail {
    /// One month's row, or with `header` the columns' labels over them, muted and small.
    fileprivate func monthRow(_ row: DiveSiteMonthRow, header: Bool) -> some View {
        HStack {
            Text(row.month).frame(maxWidth: .infinity, alignment: .leading)
            Text(row.water).frame(maxWidth: .infinity, alignment: .trailing)
            Text(row.visibility).frame(maxWidth: .infinity, alignment: .trailing)
            Text(row.dives).font(.footnote).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .trailing)
        }
        .font(header ? .caption.weight(.semibold) : .body)
        .foregroundStyle(header ? .secondary : .primary)
        .monospacedDigit()
    }
}

/// How far the site reaches from its centre, who created it, its data credit and licence, and for a site that isn't active its status with
/// what it means and Open the original.
private struct SiteAbout: View {
    let site: SiteView
    /// A spot's break or water, and its sports (sites/water-spots).
    let spotAbout: [any AppText]
    let openOriginal: () -> Void

    @Environment(\.stats) private var stats

    var body: some View {
        let texts = SiteTexts.shared
        VStack(alignment: .leading, spacing: 4) {
            Text(texts.radius(site: site, units: stats.units))
            // A crag's rock and styles, and OpenStreetMap's own count of its routes (sites/crags).
            if let rock = CragTexts.shared.rock(climbing: site.record.climbing) { Text(rock) }
            if let styles = CragTexts.shared.styles(climbing: site.record.climbing) { Text(styles) }
            if let source = CragTexts.shared.routesSource(climbing: site.record.climbing, activeRoutes: site.activeRoutes) { Text(source) }
            ForEach(Array(spotAbout.enumerated()), id: \.offset) { Text($0.element) }
            Text(texts.createdBy(site: site)).font(.subheadline).foregroundStyle(.secondary)
            if let access = texts.access(site: site) { Text(access) }
        }
        .padding(.vertical, 2)
        .accessibilityElement(children: .combine)
        CreditLines(lines: texts.credit(site: site))
        if let help = texts.statusHelp(site: site) {
            PlaceStatusHelp(
                status: texts.status(site: site), help: help, offersOriginal: texts.offersOriginal(site: site),
                openOriginal: openOriginal)
        }
    }
}

#if DEBUG
    #Preview("Dive site") {
        SamplePages(Samples.diveSite) { state in NavigationStack { SitePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Dive site, beyond loading") {
        SamplePages(Samples.diveSiteVariants) { state in NavigationStack { SitePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
