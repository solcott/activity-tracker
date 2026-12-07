import SwiftUI

/// A dive site's page (DESIGN.md "Place page"; dive-sites/site-records, site-conditions, site-regulars, site-names), drawn from the states
/// `DiveSitePresenter` publishes, opened as the segment page is: its centre and radius on the native route map, "Dive site · Active" over
/// its name, a figures row (Radius, Dives, Deepest), and for an active site Top regular and Your dives side by side; then one grouped
/// section of strips (Conditions, Names with `PlaceNamesSection` inside, About with the credit and status) opening in place one at a time
/// from `state.openStrip`; then the dives the viewer may see as native activity cards, page by page. Every word and condition is Kotlin's
/// (`DiveSitePageTexts`, `DiveSiteTexts`, `PlaceNameTexts`, `DiveSiteState`), shared with the Compose page. The place-name sheet and its
/// delete confirmation show over it (`placeNames(_:)`).
///
/// Named `DiveSitePage` because `DiveSiteView` is the lexicon class it shows.
struct DiveSitePage: View {
    let state: DiveSiteState

    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadDiveSite, retry: retry) {
            // The site is read from the typed getter, never from the content's erased value.
            if let site = state.site {
                // Wide, one centred column at a readable width, the figures and leader cards on one row (DESIGN.md "Place page").
                SidePaneReader { wide in
                    if wide {
                        loaded(site, wide: true)
                            .frame(maxWidth: 720)
                            .frame(maxWidth: .infinity)
                            .background(Color(.systemGroupedBackground))
                    } else {
                        loaded(site, wide: false)
                    }
                }
            }
        }
        .cardSpacing()
        .pageTitle(Text(verbatim: state.site.map { PlaceNameTexts.shared.currentName(site: $0) } ?? ""))
        .placeNames(state.names)
    }

    private func loaded(_ site: DiveSiteView, wide: Bool) -> some View {
        let texts = DiveSitePageTexts.shared
        return PagedList(
            state.dives, of: ActivityView.self, errorKind: .LoadDiveSiteDives, id: { $0.uri.value }, keepsTop: true,
            sections: { dives in PagedSection.each(dives) { $0.uri.value } }, retry: retryDives,
            loadMore: { send(DiveSiteEvent.LoadMoreDives.shared) }
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadDiveSite, retry: retry).listStatusRow()
            if let map = state.routeMap {
                Section {
                    RouteMapView(map: map).listRowInsets(EdgeInsets())
                }
            }
            Section {
                DiveSiteHeading(state: state, site: site)
            }
            Section {
                DiveSiteSummary(
                    figures: texts.figures(site: site, conditions: state.conditions, units: stats.units), regulars: state.regulars,
                    wide: wide
                ) { send(DiveSiteEvent.OpenRegulars.shared) }
            }
            .listRowBackground(Color.clear)
            .listRowInsets(EdgeInsets())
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
            likeable: false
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

/// "Dive site · Active" over the site's current name, and "originally" its old one when renamed, as the segment page's heading.
private struct DiveSiteHeading: View {
    let state: DiveSiteState
    let site: DiveSiteView

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(DiveSitePageTexts.shared.eyebrow(site: site)).font(.subheadline).foregroundStyle(.secondary)
            Text(verbatim: PlaceNameTexts.shared.currentName(site: site)).font(.title2.weight(.bold))
            if let original = state.originalName {
                Text(PlaceNameTexts.shared.originally(original: original)).font(.subheadline).foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 2)
        .accessibilityElement(children: .combine)
    }
}

/// The figures card and, for an active site, Top regular and Your dives as two cards of their own: the leader cards side by side under the
/// figures (one under the other when too narrow), or `wide`, all three on one row.
private struct DiveSiteSummary: View {
    let figures: [SegmentFigure]
    let regulars: RegularsSummary?
    let wide: Bool
    let open: () -> Void

    var body: some View {
        if wide, let regulars {
            HStack(alignment: .top, spacing: 12) {
                figuresCard
                cards(regulars)
            }
            .fixedSize(horizontal: false, vertical: true)
        } else {
            VStack(spacing: 12) {
                figuresCard
                if let regulars {
                    ViewThatFits(in: .horizontal) {
                        HStack(alignment: .top, spacing: 12) { cards(regulars) }.fixedSize(horizontal: false, vertical: true)
                        VStack(spacing: 12) { cards(regulars) }
                    }
                }
            }
        }
    }

    private var figuresCard: some View {
        FigureRow(
            figures: figures.map { FigureRow.Figure(value: Text($0.value), label: Text($0.label)) }, columns: 3, font: .headline
        )
        .padding(16)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .appCardBackground()
    }

    @ViewBuilder private func cards(_ regulars: RegularsSummary) -> some View {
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

/// Conditions, Names and About as disclosure rows of one grouped section, opened from `state.openStrip`, one at a time.
private struct DiveSiteStrips: View {
    let state: DiveSiteState
    let site: DiveSiteView
    let send: (any DiveSiteEvent) -> Void

    @Environment(\.stats) private var stats

    var body: some View {
        let texts = DiveSitePageTexts.shared
        let proposals = state.proposals.elements(as: SegmentNameProposalView.self)
        let history = state.history.elements(as: SegmentNameAdoption.self)
        let conditionsLabel = StripLabel(
            Text(texts.conditionsTitle), summary: Text(texts.conditionsSummary(conditions: state.conditions, units: stats.units)))
        let namesLabel = StripLabel(
            Text(texts.namesTitle),
            summary: Text(
                PlaceNameTexts.shared.summary(
                    currentName: PlaceNameTexts.shared.currentName(site: site), proposals: Int32(proposals.count),
                    canPropose: state.canPropose)))
        let namesOpen = PlaceNameTexts.shared.shows(
            proposals: Int32(proposals.count), history: Int32(history.count), canPropose: state.canPropose, fields: state.names)
        Section {
            if let conditions = state.conditions, state.offersConditionsStrip {
                DisclosureGroup(isExpanded: binding(.Conditions)) {
                    DiveSiteConditionsDetail(conditions: conditions)
                } label: {
                    conditionsLabel
                }
            } else {
                conditionsLabel.accessibilityElement(children: .combine)
            }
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

/// The conditions opened (dive-sites/site-conditions): how many dives they come from, then a row per month (month, water, visibility,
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
