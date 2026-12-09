import SwiftUI

/// A dive site's page (DESIGN.md "Place page"; dive-sites/site-records, site-conditions, site-regulars, site-names), drawn from the states
/// `DiveSitePresenter` publishes, laid out as the segment page is (ui/card-pages): its centre and radius on the native route map filling
/// the page, and over it a sheet (`MapSheetLayout`) headed by the site's place sign (`PlaceSignView`: navy with the diver-down flag, "Dive
/// site", its name and status, Deepest, Dives and Water, and "originally" its old name), on a wider window the sign and the list in a
/// 380-point column beside the map. The sheet's list: the Conditions card (water, visibility and typical depth, and the months or ranges
/// under them), photos from the dives here (the last saying how many more, each opening full screen in its dive's photos), Top regular
/// and Your dives side by side for an active site, one grouped section of strips (Names with `PlaceNamesSection` inside, About with the
/// credit and status) opening in place one at a time from `state.openStrip`, then the dives the viewer may see as native activity cards,
/// page by page. The bar shows no title, since the sign names the page; the title stays for VoiceOver. Every word and condition is
/// Kotlin's (`DiveSitePageTexts`, `DiveSiteTexts`, `PlaceNameTexts`, `DiveSiteState` and its `sign`), shared with the Compose page. The
/// place-name sheet and its delete confirmation show over it (`placeNames(_:)`).
///
/// Named `DiveSitePage` because `DiveSiteView` is the lexicon class it shows.
struct DiveSitePage: View {
    let state: DiveSiteState

    @Environment(\.stats) private var stats
    /// Whether the sign and list are a column beside the map (`SidePane`'s rule), rather than a sheet over it.
    @State private var wide = false
    /// Where the sheet rests over the map on a phone.
    @State private var detent = MapSheetDetent.middle

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadDiveSite, retry: retry) {
            // The site is read from the typed getter, never from the content's erased value.
            if let site = state.site, let sign = state.sign(units: stats.units) {
                loaded(site, sign: sign)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .onGeometryChange(for: Bool.self) {
            SidePane.fits($0.size)
        } action: {
            wide = $0
        }
        .cardSpacing()
        .pageTitle(
            Text(verbatim: state.site.map { PlaceNameTexts.shared.currentName(site: $0) } ?? ""), titleShown: state.site == nil
        )
        .placeNames(state.names)
    }

    @ViewBuilder private func loaded(_ site: DiveSiteView, sign: PlaceSign) -> some View {
        if wide {
            HStack(spacing: 0) {
                VStack(spacing: 0) {
                    signView(sign)
                    list(site)
                }
                .frame(width: PlacePage.paneWidth)
                .frame(maxHeight: .infinity, alignment: .top)
                Divider()
                map(coveredTop: 0, coveredBottom: 0)
            }
        } else {
            MapSheetLayout(detent: $detent, grabberColor: PlaceSignStyle.of(sign.look).muted) { top, bottom in
                map(coveredTop: top, coveredBottom: bottom)
            } sheet: {
                list(site)
            } head: {
                signView(sign)
            }
        }
    }

    private func signView(_ sign: PlaceSign) -> some View {
        PlaceSignView(sign: sign) {
            if let original = state.originalName {
                Text(PlaceNameTexts.shared.originally(original: original))
                    .font(.subheadline)
                    .foregroundStyle(PlaceSignStyle.of(sign.look).muted)
                    .padding(.top, 4)
            }
        }
    }

    /// The site's centre and radius filling the page, framed between the bars and the sheet where it opens.
    @ViewBuilder private func map(coveredTop: CGFloat, coveredBottom: CGFloat) -> some View {
        if let map = state.routeMap {
            RouteMapView(map: map, height: nil, interactive: true, overlayTop: coveredTop, overlayBottom: coveredBottom)
        } else {
            Color(.secondarySystemBackground)
        }
    }

    private func list(_ site: DiveSiteView) -> some View {
        PagedList(
            state.dives, of: ActivityView.self, errorKind: .LoadDiveSiteDives, id: { $0.uri.value }, keepsTop: true,
            sections: { dives in PagedSection.each(dives) { $0.uri.value } }, retry: retryDives,
            loadMore: { send(DiveSiteEvent.LoadMoreDives.shared) }
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadDiveSite, retry: retry).listStatusRow()
            // The middle detent shows the sign and this card (ui/card-pages).
            DiveSiteConditionsSection(state: state).mapSheetLead()
            let photos = state.shownPhotos
            if !photos.isEmpty {
                Section {
                    DiveSitePhotos(photos: photos, more: state.morePhotos) { send(DiveSiteEvent.OpenPhoto(photo: $0)) }
                        .listRowInsets(EdgeInsets())
                } header: {
                    SectionHeader(Text(DiveSitePageTexts.shared.photosTitle))
                }
                .listRowBackground(Color.clear)
            }
            if let regulars = state.regulars {
                Section {
                    DiveSiteLeaders(regulars: regulars) { send(DiveSiteEvent.OpenRegulars.shared) }
                }
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }
            DiveSiteStrips(state: state, site: site, send: send)
            // The dives' heading, over their cards.
            Section {
            } header: {
                SectionHeader(Text(DiveSiteTexts.shared.dives))
            }
        } row: { dive in
            card(dive)
        } empty: {
            EmptyMessage(DiveSiteTexts.shared.noDives)
        }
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
                send(DiveSiteEvent.OpenDive(uri: dive.uri))
            }
        }
    }

    private func retry() {
        send(DiveSiteEvent.Retry.shared)
    }

    private func retryDives() {
        send(DiveSiteEvent.RetryDives.shared)
    }

    private func send(_ event: any DiveSiteEvent) {
        state.eventSink(event)
    }
}

/// The Conditions card (dive-sites/site-conditions): water, visibility and typical depth as Stat Blocks, then how many dives they come
/// from and a row per month when more than one month has dives, else the ranges; "No conditions yet" without any.
private struct DiveSiteConditionsSection: View {
    let state: DiveSiteState
    @Environment(\.stats) private var stats

    var body: some View {
        let texts = DiveSitePageTexts.shared
        let figures = state.conditionFigures(units: stats.units)
        Section {
            if let conditions = state.conditions, !figures.isEmpty {
                HStack(alignment: .top, spacing: 0) {
                    ForEach(figures.indices, id: \.self) { index in
                        StatBlock(
                            value: Text(figures[index].value), label: Text(figures[index].label), alignment: .leading, font: .headline
                        )
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                .padding(.vertical, 4)
                DiveSiteConditionsDetail(conditions: conditions)
            } else {
                Text(texts.conditionsNone).foregroundStyle(.secondary)
            }
        } header: {
            SectionHeader(Text(texts.conditionsTitle))
        }
    }
}

/// Photos from the dives loaded here, newest first, in a row that scrolls sideways; the last says how many more. A tap opens one full
/// screen in its dive's photos.
private struct DiveSitePhotos: View {
    let photos: [DiveSitePhoto]
    let more: (any AppText)?
    let open: (DiveSitePhoto) -> Void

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
                                if let more, index == photos.count - 1 {
                                    ZStack {
                                        Color.black.opacity(0.45)
                                        Text(more).font(.title3.weight(.semibold)).foregroundStyle(.white)
                                    }
                                }
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text(LabelText.shared.photoDescription(alt: photo.alt)))
                    .accessibilityAddTraits(.isImage)
                }
            }
        }
    }
}

/// For an active site, Top regular and Your dives as two cards side by side, one under the other when too narrow.
private struct DiveSiteLeaders: View {
    let regulars: RegularsSummary
    let open: () -> Void

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .top, spacing: 12) { cards }.fixedSize(horizontal: false, vertical: true)
            VStack(spacing: 12) { cards }
        }
    }

    @ViewBuilder private var cards: some View {
        let texts = DiveSitePageTexts.shared
        LeaderCardView(
            title: texts.topRegular, leader: regulars.leader?.athlete,
            value: regulars.leader.map { DiveSiteRegularsTexts.shared.visits(entry: $0) }, none: DiveSiteTexts.shared.regularsNone,
            own: nil, stacked: true, open: open
        )
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(minWidth: 150, maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .appCardBackground()
        LeaderCardView(
            title: texts.yourDives, leader: regulars.viewer?.athlete, value: texts.yourDivesValue(viewer: regulars.viewer),
            none: texts.yourDivesNone, own: texts.yourRank(viewer: regulars.viewer), stacked: true, open: open
        )
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(minWidth: 150, maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .appCardBackground()
    }
}

/// Names and About as disclosure rows of one grouped section, opened from `state.openStrip`, one at a time.
private struct DiveSiteStrips: View {
    let state: DiveSiteState
    let site: DiveSiteView
    let send: (any DiveSiteEvent) -> Void

    var body: some View {
        let texts = DiveSitePageTexts.shared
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
        Section {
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
                DiveSiteAbout(site: site) { send(DiveSiteEvent.OpenOriginal.shared) }
            } label: {
                StripLabel(Text(texts.aboutTitle), summary: Text(texts.aboutSummary(site: site)))
            }
        }
        .stripMotion(state.openStrip)
    }

    private func binding(_ strip: DiveSiteStrip) -> Binding<Bool> {
        .strip(isOpen: { state.isOpen(strip: strip) }, toggle: { send(DiveSiteEvent.ToggleStrip(strip: strip)) })
    }
}

/// The conditions' detail under their figures (dive-sites/site-conditions): how many dives they come from, then a row per month (month, water, visibility,
/// dives) when more than one month has dives, else the ranges.
private struct DiveSiteConditionsDetail: View {
    let conditions: DiveSiteConditions

    @Environment(\.stats) private var stats

    var body: some View {
        Text(DiveSiteTexts.shared.conditionsFrom(conditions: conditions)).font(.footnote).foregroundStyle(.secondary)
        let months = DiveSitePageTexts.shared.months(conditions: conditions, units: stats.units)
        if months.isEmpty {
            ForEach(Array(DiveSiteTexts.shared.conditionLines(conditions: conditions, units: stats.units).enumerated()), id: \.offset) {
                _, line in Text(line)
            }
        } else {
            VStack(spacing: 6) {
                monthRow(DiveSitePageTexts.shared.monthColumns, header: true).accessibilityHidden(true)
                ForEach(Array(months.enumerated()), id: \.offset) { _, month in
                    monthRow(month, header: false).accessibilityElement(children: .combine)
                }
            }
        }
    }
}

extension DiveSiteConditionsDetail {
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
private struct DiveSiteAbout: View {
    let site: DiveSiteView
    let openOriginal: () -> Void

    @Environment(\.stats) private var stats

    var body: some View {
        let texts = DiveSiteTexts.shared
        VStack(alignment: .leading, spacing: 4) {
            Text(texts.radius(site: site, units: stats.units))
            Text(texts.createdBy(site: site)).font(.subheadline).foregroundStyle(.secondary)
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
        SamplePages(Samples.diveSite) { state in NavigationStack { DiveSitePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Dive site, beyond loading") {
        SamplePages(Samples.diveSiteVariants) { state in NavigationStack { DiveSitePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
