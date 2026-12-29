import SwiftUI

/// The Trail page (segments/path-page), drawn from the states `PathPresenter` publishes: its place sign heading the sheet (`PlaceSignView`,
/// ui/card-pages: what it is, its name, its official status, length and segments, the trail's or the paved look by its surface; the bar
/// shows no title, kept for VoiceOver), its data credit ending the list, its Trail details folded to one line that unfolds their cards
/// (`TrailDetailsSection`), its line muted on the native map (`SegmentsMapView`) with each segment group's line over it, and the segment
/// groups longest first. On a phone the map fills the page under the list's sheet (`PlacePageLayout`, headed by the sign), as Apple Maps';
/// on a wider window the sign and list are in a column beside it, as the shared page lays them out. The map and the list share a selection
/// as browse's do: a tap on a line selects its row and scrolls to it, a tap on a row selects it, and a tap on the selected one opens its
/// segment (Kotlin decides which). Rows in one of the path's sections fold under a `DisclosureGroup`, expanded until collapsed, with an
/// Expand all or Collapse all button once there are two sections; Kotlin keeps which are collapsed and expands one when its line is
/// selected. The search (segments/path-filters) is the navigation bar's, and the sport chips, filters and sort are one toolbar menu, its
/// icon filled while a filter is on; which rows they leave, and what each offers, is Kotlin's (`PathFilter`). A trail with a terrain
/// profile (segments/path-profile) draws it at the top of the list (under the map beside the list when wide) with its rows' stretches
/// marked and the selected one shaded (`PathProfile`), and scrubbing it marks the spot on the map. Its conditions (segments/trail-reports)
/// head the list (`PathConditionsSection`), a closed segment's row says so under its name, and the map labels a closed line Closed. What it
/// says is Kotlin's (`PathTexts`, `TrailReportTexts`). What's along the trail (places/amenities) is a group after the description
/// (`AmenitySection`) and discs on the map, sharing the page's selection. A whitewater section (segments/whitewater-sections) has the water
/// sign with its class tile, its flow leading Conditions (`RiverFlowView`, on the environment's clock), and its Rapids card before Along
/// the way, their numeral discs on the map with the line's downstream chevrons. Named so because `PathView` is the lexicon's.
struct PathPage: View {
    let state: PathState
    @State private var memory = SegmentsMapMemory()
    /// Where the profile's readout is along its chart, which the map marks (segments/path-profile); nil while it isn't showing.
    @State private var scrubbed: Double?
    /// The query as typed, held here so the field follows each keystroke; it edits the state's field and follows it back.
    @State private var query: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: PathState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.query))
    }

    var body: some View {
        ContentStateView(state.content, as: PathContent.self, errorKind: .LoadPath, retry: retry) { _ in
            if let sign = state.sign(units: stats.units) {
                // Beside the map the profile docks under it; on a phone it is the list's first row, so everything under the map scrolls
                // together.
                PlacePageLayout(sign: sign, raisesSheet: state.selected?.value ?? state.rapids?.selected ?? state.amenities?.selected) {
                    top, bottom in
                    map(coveredTop: top, coveredBottom: bottom)
                } list: { wide in
                    list(wide: wide)
                } docked: {
                    profile
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(Color(.systemBackground))
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        // The sign names the page, so the bar shows no title; it stays for VoiceOver and the back menu (ui/card-pages).
        .pageTitle(state.path.map { Text(verbatim: $0.name) } ?? Text(PathTexts.shared.title), titleShown: state.path == nil)
        .modifier(PathSearch(searchable: state.searchable, query: query, field: state.query, prompt: Text(PathTexts.shared.search)))
        .appToolbar {
            ToolbarItem(placement: .primaryAction) { ShareLinkButton(link: state.shareLink) }
            if state.searchable || !state.sportOptions.isEmpty {
                ToolbarItem(placement: .primaryAction) { filterMenu }
            }
        }
    }

    /// The sport, difficulty, direction, length and sort choices in one menu, each part shown only while Kotlin offers it.
    private var filterMenu: some View {
        Menu {
            let sports = state.sportOptions
            if !sports.isEmpty {
                Picker(selection: .chosenIndex(in: sports, isChosen: { state.isChosen(sport: $0) }) { send(state.sportEvent(sport: $0)) }) {
                    ForEach(sports.indices, id: \.self) { index in
                        Text(sports[index].label).tag(index)
                    }
                } label: {
                    EmptyView()
                }
                .pickerStyle(.inline)
            }
            let levels = state.levels
            if !levels.isEmpty {
                Section(header: SectionHeader(Text(PathTexts.shared.difficulty))) {
                    ForEach(Array(levels.enumerated()), id: \.offset) { _, level in
                        Toggle(isOn: Binding(get: { state.isChosen(level: level) }, set: { _ in send(state.levelEvent(level: level)) })) {
                            Text(PathTexts.shared.level(option: level))
                        }
                    }
                }
            }
            let ways = state.ways
            if !ways.isEmpty {
                Section(header: SectionHeader(Text(PathTexts.shared.direction))) {
                    ForEach(Array(ways.enumerated()), id: \.offset) { _, way in
                        Toggle(isOn: Binding(get: { state.isChosen(way: way) }, set: { _ in send(state.wayEvent(way: way)) })) {
                            Text(PathTexts.shared.way(choice: way))
                        }
                    }
                }
            }
            let lengths = state.lengths
            if !lengths.isEmpty {
                Section(header: SectionHeader(Text(PathTexts.shared.length))) {
                    ForEach(Array(lengths.enumerated()), id: \.offset) { _, length in
                        Toggle(
                            isOn: Binding(get: { state.isChosen(length: length) }, set: { _ in send(state.lengthEvent(length: length)) })
                        ) {
                            Text(state.lengthText(option: length))
                        }
                    }
                }
            }
            if state.searchable {
                let sorts = state.sorts
                Picker(selection: .chosenIndex(in: sorts, isChosen: { state.isChosen(sort: $0) }) { send(state.sortEvent(sort: $0)) }) {
                    ForEach(Array(sorts.enumerated()), id: \.offset) { index, sort in
                        Text(PathTexts.shared.sort(option: sort)).tag(index)
                    }
                } label: {
                    Label {
                        Text(PathTexts.shared.sort)
                    } icon: {
                        Image(AppIcon.sort)
                    }
                }
                .pickerStyle(.menu)
            }
        } label: {
            Label {
                Text(PathTexts.shared.filters)
            } icon: {
                Image(.filter, filled: state.filtersActive)
            }
        }
    }

    /// The trail's line muted on the map with each segment group's line over it, framed between the bars and the sheet where it opens.
    private func map(coveredTop: CGFloat, coveredBottom: CGFloat) -> some View {
        SegmentsMapView(
            map: state.segmentsMap, camera: state.camera, memory: memory,
            onViewport: { send(PathEvent.ViewportChanged(viewport: $0)) },
            onSelect: { send(state.selectEvent(uri: $0)) },
            marker: state.profilePoint(x: scrubbed), closed: closedLines, coveredTop: coveredTop,
            coveredBottom: coveredBottom, amenityMarks: state.amenityMarks.elements(as: AmenityMark.self),
            onAmenity: { state.selectMark(id: $0) })
    }

    /// The lines the map marks Closed (segments/trail-reports).
    private var closedLines: Set<String> {
        Set(state.closedUris)
    }

    /// The trail's elevation profile under its title, nothing without one.
    @ViewBuilder private var profile: some View {
        if let chart = state.profileChart {
            VStack(alignment: .leading, spacing: PageRhythm.headingGap) {
                profileHeading.environment(\.onOpenPage, true)
                profileChart(chart)
            }
        }
    }

    /// The profile's title over how much the trail climbs, which the sign leaves to it (segments/path-profile).
    private var profileHeading: some View {
        SectionHeader(Text(state.profileTitle), help: state.climb(units: stats.units).map { Text($0) })
    }

    /// As tall with its panel as the profile's lead allows for, so the sheet's middle height still shows the conditions.
    private func profileChart(_ chart: LineChart) -> some View {
        LineChartView(chart: chart, height: 110 - 2 * ChartPanelStyle.padding, onScrub: { scrubbed = $0 }).chartPanel()
    }

    /// The sheet's or column's list, which a snapshot draws whole.
    func list(wide: Bool) -> some View {
        let stewards = [state.landManager, state.raceOrganizer, state.steward].compactMap { $0 }
        // Which part is the first under the sign, close to it.
        let stewardsFirst = wide || state.profileChart == nil
        let conditionsFirst = stewardsFirst && stewards.isEmpty
        let aboutFirst = conditionsFirst && !state.showsConditions
        let rapidsFirst = aboutFirst && !showsAbout
        let amenitiesFirst = rapidsFirst && state.rapids == nil
        let detailsFirst = amenitiesFirst && state.amenities == nil
        let listFirst = detailsFirst && !state.offersDetails
        return ScrollViewReader { proxy in
            List {
                if !wide, let chart = state.profileChart {
                    OpenGroup(top: PlacePage.firstTop) {
                        // The middle detent shows the sign and the conditions, or this profile without them (ui/card-pages).
                        profileChart(chart).leadUnless(state.showsConditions).openInsets(vertical: 0)
                    } heading: {
                        profileHeading
                    }
                }
                // Who looks after it (segments/trail-updates), a race organizer's line among theirs while its course grant counts here.
                StewardLines(lines: stewards, top: PlacePage.top(first: stewardsFirst, titled: false) - 8) {
                    send(PathEvent.OpenClub(did: $0))
                }
                // Its conditions next, so a closure always shows, a section's flow after its official status; then the land manager's
                // photo and description (segments/path-media) in the header. Its numbers are on the sign.
                if state.showsConditions {
                    PathConditionsSection(
                        card: state.conditions, flow: state.flow(now:units:),
                        open: { send(state.openSegmentEvent(uri: $0)) },
                        openPhoto: { send(PathEvent.OpenPhoto(index: Int32($0))) },
                        openWorkday: { send(PathEvent.OpenWorkday(uri: $0)) }, lead: true, top: PlacePage.top(first: conditionsFirst)
                    )
                }
                if showsAbout {
                    OpenGroup(top: PlacePage.top(first: aboutFirst, titled: false)) {
                        about.openInsets(vertical: 0)
                    }
                }
                RefreshStatusView(state: state.content, errorKind: .LoadPath, retry: retry).listStatusRow()
                // A section's rapids down the river (segments/path-page), then what's along the way (places/amenities), after the
                // description and before Trail details.
                if let rapids = state.rapids {
                    AmenitySection(list: rapids, top: PlacePage.top(first: rapidsFirst))
                }
                if let amenities = state.amenities {
                    AmenitySection(list: amenities, top: PlacePage.top(first: amenitiesFirst))
                }
                if state.offersDetails {
                    detailsFold(first: detailsFirst)
                }
                if !state.items.isEmpty {
                    OpenGroup(top: listFirst ? 0 : PageRhythm.groupGap) {
                        ForEach(state.items.map(Entry.init)) { entry in
                            if let section = entry.item as? PathListItem.Section {
                                sectionRow(section)
                            } else if let item = entry.item as? PathListItem.Group {
                                row(item.group).id(item.group.shown.uri.value)
                            }
                        }
                    }
                }
                if state.empty {
                    EmptyMessage(PathTexts.shared.noneHere).listStatusRow()
                }
                if state.noMatches {
                    VStack(spacing: 8) {
                        EmptyMessage(PathTexts.shared.noMatches)
                        AppTextButton(PathTexts.shared.clearFilters) { send(PathEvent.ClearFilters.shared) }
                    }
                    .frame(maxWidth: .infinity)
                    .listStatusRow()
                }
                // The data credit ends the sheet, as a segment page's does (segments/path-page): plain footnotes, as the photo's and
                // text's credit; the boxed chip is for over the map.
                // The path's own source first, then each other source of its pieces.
                if !state.credits.isEmpty {
                    VStack(alignment: .leading, spacing: 2) {
                        ForEach(Array(state.credits.enumerated()), id: \.offset) { _, credit in CreditLines(credit: credit, compact: true) }
                    }
                    .listStatusRow()
                    .padding(.top, PageRhythm.groupGap - 11)
                }
            }
            .openPage()
            .onChange(of: state.selected?.value) { _, selected in
                guard let selected else { return }
                // The layout raises the sheet from its lowest for it (`raisesSheet`), so its row shows.
                withMotion { proxy.scrollTo(selected, anchor: .center) }
            }
            .onChange(of: state.rapids?.selected ?? state.amenities?.selected) { _, selected in
                guard let selected else { return }
                withMotion { proxy.scrollTo(selected, anchor: .center) }
            }
        }
    }

    /// Whether the land manager's photo or description, or Expand all, shows (`about`).
    private var showsAbout: Bool { state.photo != nil || !state.paragraphs.isEmpty || state.offersAllSections }

    /// The land manager's photo and description (segments/path-media), then Expand all.
    private var about: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let photo = state.photo {
                OfficialPhotoRow(
                    photo: photo, label: state.photoLabel.map(AppStrings.string) ?? "", credit: state.photoCredit,
                    open: { send(PathEvent.OpenOfficialPhoto.shared) }
                )
            }
            if !state.paragraphs.isEmpty {
                OfficialDescription(
                    paragraphs: state.paragraphs, expanded: state.descriptionExpanded, credit: state.descriptionCredit,
                    toggle: { send(PathEvent.ToggleDescription.shared) })
            }
            if state.offersAllSections {
                AppTextButton(PathTexts.shared.allSections(allExpanded: state.allSectionsExpanded)) { send(state.allSectionsEvent) }
            }
        }
    }

    /// The Trail details folded to a strip (segments/trail-attributes, DESIGN.md "Strips"): a disclosure group whose label is the group's
    /// heading, Trail details over up to three values, opening the details under it.
    private func detailsFold(first: Bool) -> some View {
        // Less the strip's own room over its label.
        OpenGroup(top: max(PlacePage.top(first: first) - 11, 0)) {
            DisclosureGroup(isExpanded: .strip(isOpen: { state.detailsExpanded }, toggle: { send(PathEvent.ToggleDetails.shared) })) {
                TrailDetailsRows(
                    groups: state.trailGroups(), openSegment: { state.eventSink(state.openSegmentEvent(uri: $0)) })
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    SectionHeader(state.trailTitle).environment(\.onOpenPage, true)
                    if let summary = state.detailsSummary() {
                        Text(summary).font(.subheadline).foregroundStyle(.secondary)
                    }
                }
            }
            .accessibilityHint(Text(TrailTexts.shared.toggleLabel(expanded: state.detailsExpanded)))
        }
    }

    /// A segment group's row, as browse draws one: its name without the importer's direction, then its details line, marked while
    /// selected.
    private func row(_ group: SegmentGroupRow) -> some View {
        let selected = state.isSelected(group: group)
        let leader = state.leaderOf(group: group)
        // The viewer's own place reads in the row's text colour, apart from the grey details (segments/path-page).
        let yours = leader.flatMap { state.showsOwnPlace ? PathTexts.shared.yours(leader: $0) : nil }
            .map { Text($0).foregroundStyle(.primary) }
        // A closed segment says so under its name, in words as well as in red (segments/trail-reports).
        let closed = state.conditions?.closedLine(uri: group.shown.uri.value).map { Text($0).foregroundStyle(.error) }
        return AppItemRow(
            Text(PathTexts.shared.name(group: group)),
            lines: (closed.map { [$0] } ?? []) + [Text(PathTexts.shared.details(group: group, units: stats.units))]
                + (yours.map { [$0] } ?? []),
            opens: { send(state.tapRowEvent(group: group)) }
        ) {
            RatingSwatch(rating: group.rating)
        }
        .figure(
            leader.map {
                AppItemFigure(value: Text(PathTexts.shared.leaderTime(leader: $0)), caption: Text(PathTexts.shared.leaderName(leader: $0)))
            }
        )
        // Clear unless marked, so the list's ground shows: the page's beside the map, the sheet's over it.
        .listRowBackground(selected ? Color.selectedRow : Color.clear)
        // The marked row's shading stands alone, with no separator lines over or under it.
        .listRowSeparator(selected ? .hidden : .automatic)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityHint(Text(MapBrowseTexts.shared.rowAction(selected: selected, touch: true)))
    }

    /// A section (segments/path-page): its name and what it covers, its rows under it while expanded.
    private func sectionRow(_ section: PathListItem.Section) -> some View {
        let expanded = state.isExpanded(section: section)
        return DisclosureGroup(
            isExpanded: .strip(isOpen: { state.isExpanded(section: section) }, toggle: { send(state.toggleEvent(section: section)) })
        ) {
            if section.hasMedia {
                sectionMedia(section)
            }
            ForEach(section.rows.elements(as: SegmentGroupRow.self), id: \.shown.uri.value) { group in
                row(group).id(group.shown.uri.value)
            }
        } label: {
            VStack(alignment: .leading, spacing: 2) {
                Text(PathTexts.shared.name(section: section)).font(.headline)
                Text(PathTexts.shared.details(section: section, units: stats.units)).font(.subheadline).foregroundStyle(.secondary)
            }
        }
        .id(section.key)
        .accessibilityHint(Text(PathTexts.shared.toggleLabel(section: section, expanded: expanded)))
    }

    /// An expanded section's official photo and description (segments/path-media), from the trail folded into it, over its rows: a small
    /// square photo beside the description folded to 3 lines, then the credits, so its rows still show under it on a phone's sheet and the
    /// trail's own photo stays the page's one large picture.
    private func sectionMedia(_ section: PathListItem.Section) -> some View {
        HStack(alignment: .top, spacing: 12) {
            if let photo = section.photo {
                OfficialThumbnail(
                    photo: photo, label: section.photoLabel.map(AppStrings.string) ?? "",
                    open: { send(state.openPhotoEvent(section: section)) })
            }
            VStack(alignment: .leading, spacing: 4) {
                if !section.paragraphs.isEmpty {
                    OfficialDescription(
                        paragraphs: section.paragraphs, expanded: state.isTextExpanded(section: section),
                        credit: section.descriptionCredit, toggle: { send(state.toggleTextEvent(section: section)) }, lines: 3)
                }
                if let credit = section.photoCredit {
                    CreditLines(credit)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .openQuiet()
    }

    /// One of the list's items, identified by its key for `ForEach`.
    private struct Entry: Identifiable {
        let item: any PathListItem
        var id: String { item.key }
    }

    private func retry() {
        send(PathEvent.Retry.shared)
    }

    private func send(_ event: any PathEvent) {
        state.eventSink(event)
    }
}

/// The navigation bar's search field over the state's query, only while Kotlin offers it.
private struct PathSearch: ViewModifier {
    let searchable: Bool
    let query: TextFieldModel
    let field: KotlinTextFieldState
    let prompt: Text

    func body(content: Content) -> some View {
        if searchable {
            content
                .searchable(text: query.binding, prompt: prompt)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .follows(query, state: field)
        } else {
            content
        }
    }
}

#if DEBUG
    #Preview("Trail") {
        SamplePages(Samples.path) { state in PathPage(state: state) }
    }

    #Preview("Trail on an iPad", traits: .landscapeLeft) {
        if let path = Samples.path["selected"] {
            PathPage(state: path)
        }
    }
#endif

/// The Trail page's Conditions (segments/trail-reports): how many of its segments have reports in the last 14 days, each such segment
/// with its tags and riders, Closed ones first in red with their symbol, each opening its segment, and the trail's newest photos with
/// See all. Kotlin's `PathConditionsCard` says what each shows.
struct PathConditionsSection: View {
    /// The card's reports, status and photos; none on a section with nothing but its flow.
    let card: PathConditionsCard?
    /// A section's flow at a time in the units shown (segments/path-page), after any official status and before the reports.
    var flow: (KotlinInstant, UnitSystem) -> RiverFlowBlock? = { _, _ in nil }
    let open: (String) -> Void
    let openPhoto: (Int) -> Void
    var openWorkday: (String) -> Void = { _ in }
    /// Whether this card leads the path page's map sheet: each of its rows is marked (`mapSheetLead()`), never the `Section`, which the
    /// mark would fold, header and all, into one centred cell.
    var lead = false
    /// The space above its heading.
    var top: CGFloat = PageRhythm.sectionGap

    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        OpenGroup(top: top) {
            // What the trail's steward says leads the card (segments/trail-updates).
            if let steward = card?.steward {
                StewardCardRows(card: steward, openWorkday: openWorkday, lead: lead).openQuiet()
            }
            if let band = card?.official {
                OfficialBandView(band: band).leadUnless(!lead).openInsets(vertical: 6).openQuiet()
            }
            if let flow = flow(clock.now, stats.units) {
                RiverFlowView(block: flow).leadUnless(!lead).openInsets(vertical: 4).openQuiet()
            }
            ForEach(card?.shownSegments ?? [], id: \.uri) { row in
                AppListRow(opens: { open(row.uri) }) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: row.name).font(.body.weight(.medium))
                        if let official = row.officialClosed {
                            // Who closed it, in words as well as in red (segments/official-trail-status).
                            ConditionLead(text: official, closed: true, font: .subheadline.weight(.semibold))
                        }
                        if let steward = row.stewardClosed {
                            // "Closed per Draper Trail Alliance" (segments/trail-updates).
                            ConditionLead(text: steward, closed: true, font: .subheadline.weight(.semibold))
                        }
                        if let lead = row.lead {
                            ConditionLead(
                                text: lead, closed: row.ridersClosed, font: .subheadline.weight(row.ridersClosed ? .semibold : .regular)
                            )
                        }
                        if let riders = row.riders {
                            Text(riders).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                }
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isButton)
                .leadUnless(!lead)
            }
            if let card, !card.shownPhotos.isEmpty {
                TrailPhotoStrip(photos: card.shownPhotos, more: card.morePhotos, size: 72, open: openPhoto)
                    .leadUnless(!lead)
                    .openQuiet()
                if let seeAll = card.seeAll {
                    AppTextButton(seeAll) {
                        openPhoto(0)
                    }
                    .leadUnless(!lead)
                    .openInsets(vertical: 6)
                    .openQuiet()
                }
            }
        } heading: {
            // Its heading, with how many of its segments have reports under it.
            SectionHeader(Text(.trailConditionsTitle), help: card?.summary.map { Text($0) })
        }
    }
}
