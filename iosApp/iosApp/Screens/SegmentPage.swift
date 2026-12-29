import SwiftUI

/// A segment's page (segments/segment-page, segments/segment-efforts, segments/segment-elevation, segments/segment-names,
/// segments/segment-mayors, segments/segment-leaderboards), drawn from the states `SegmentPresenter` publishes, as the shared page lays it
/// out (ui/card-pages): its line on the native route map filling the page, and over it a sheet (`MapSheetLayout`) headed by the segment's
/// place sign (`PlacePageLayout`, `PlaceSignView`: what it is, its name, its status and figures, "originally" its old name and the trails it lies on), on a
/// wider window the sign and the list in a 380-point column beside the map. The sheet's list, in the shared page's order: who looks after
/// it, the segment group's choices, the Leaderboard and Mayor blocks for an active run, the viewer's efforts, its Conditions
/// (`TrailConditionsSection`, segments/trail-reports, with the report sheet over the page), the native elevation chart (`LineChartView`)
/// headed Elevation over its high and low points, a river segment's Rapids and what's along it (`AmenitySection`, places/amenities, their discs on the map), its Trail details (`TrailDetailsSection`), the names (`PlaceNamesSection`, not for a
/// lift), then who created it, its data's credit and licence, and the status of a segment that isn't active with Open the original. The
/// bar shows Star and no title, since the sign names the page; the title stays for VoiceOver. Every word and condition is Kotlin's
/// (`SegmentPageTexts`, `TrailReportTexts`, `EffortTexts`, `PlaceTexts`, `SegmentState`'s getters and `sign`), shared with the Compose
/// page. The place-name sheet and its delete confirmation show over it (`placeNames(_:)`).
///
/// Named `SegmentPage` because `SegmentView` is the lexicon class it shows.
struct SegmentPage: View {
    let state: SegmentState
    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadSegment, retry: retry) {
            // The segment is read from the typed getter, never from the content's erased value.
            if let segment = state.segment, let sign = state.sign(units: stats.units) {
                PlacePageLayout(sign: sign, routeMap: state.routeMap, amenities: mapAmenities, downstream: state.downstream) {
                    SegmentSignLines(state: state, style: PlaceSignStyle.of(sign.look)) { send(SegmentEvent.OpenTrail(uri: $0)) }
                } list: {
                    list(segment)
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .pageTitle(
            Text(verbatim: state.segment.map { PlaceNameTexts.shared.currentName(segment: $0) } ?? ""), titleShown: state.segment == nil
        ) {
            ShareLinkButton(link: state.shareLink)
            if state.segment != nil, let starred = state.starred {
                AppIconButton(.star, label: SegmentPageTexts.shared.star(starred: starred), filled: starred) {
                    send(SegmentEvent.ToggleStar.shared)
                }
            }
        }
        .placeNames(state.names)
        .trailSheets(state.trail)
        .trailReportSheet(state.reports)
    }

    /// The sheet's or column's list, which a snapshot draws whole.
    func list(_ segment: SegmentView) -> some View {
        let texts = SegmentPageTexts.shared
        let lift = state.isLift
        let stewards = [state.landManager, state.raceOrganizer, state.steward].compactMap { $0 }
        let grouped = state.group?.offered == true
        // Which part is the first under the sign, close to it.
        let boardsFirst = stewards.isEmpty && !grouped
        let effortsFirst = boardsFirst && !state.showsBoards
        let conditionsFirst = effortsFirst && !state.showsEfforts
        let detailsFirst =
            conditionsFirst && state.reports.card == nil && state.profile == nil && state.rapids == nil && state.amenities == nil
            && state.trail.quickCheck == nil
        // The parts in the order segments/segment-page gives them, as the shared page lays them out.
        return ScrollViewReader { proxy in
            List {
                RefreshStatusView(state: state.content, errorKind: .LoadSegment, showsProgress: state.showsRefreshProgress, retry: retry)
                    .listStatusRow()
                // Who manages and looks after it (clubs/organization-accounts, segments/trail-updates), a race organizer's line between
                // them while its course grant counts here.
                StewardLines(lines: stewards, top: PlacePage.top(first: true, titled: false) - 8) { send(SegmentEvent.OpenClub(did: $0)) }
                if let group = state.group, group.offered {
                    OpenGroup(top: PlacePage.top(first: stewards.isEmpty, titled: false)) {
                        GroupChoices(group: group, send: send).openInsets(vertical: 0)
                    }
                }
                if state.showsBoards {
                    // The blocks are headed as groups are, so they stand as far from what is over them.
                    OpenGroup(top: PlacePage.top(first: boardsFirst)) {
                        // The middle detent shows the sign and the boards, or the first effort without them (ui/card-pages).
                        SegmentBoards(state: state, send: send).mapSheetLead().openInsets(vertical: 0)
                    }
                }
                // No efforts part on a sled run, which no activity type matches yet (segments/segment-page).
                if state.showsEfforts {
                    OpenGroup(top: PlacePage.top(first: effortsFirst)) {
                        let efforts = state.efforts.elements(as: EffortView.self)
                        if state.saysNoEfforts {
                            Text(texts.noEfforts).foregroundStyle(.secondary).leadUnless(state.showsBoards).openQuiet()
                        }
                        ForEach(efforts, id: \.self) { effort in
                            EffortRowView(effort: effort) { send(SegmentEvent.OpenActivity(uri: effort.activity)) }
                                .leadUnless(state.showsBoards || effort != efforts.first)
                        }
                        // A snowmobile segment's rides, or an unranked track's sessions, are listed but never ranked.
                        if let note = state.unrankedNote(units: stats.units) {
                            Text(note).foregroundStyle(.secondary).leadUnless(state.showsBoards || !efforts.isEmpty).openQuiet()
                        }
                        // The athlete's time goal here, or Set a time goal, ending the efforts (goals/goal-marks).
                        if let goal = state.timeGoal {
                            AppListRow(Text(goal.line)) { send(SegmentEvent.TimeGoal.shared) }
                        }
                    } heading: {
                        SectionHeader(Text(state.effortsHeading))
                    }
                }
                // What riders say it's like now (segments/trail-reports).
                if let card = state.reports.card {
                    TrailConditionsSection(
                        fields: state.reports, card: card, openWorkday: { send(SegmentEvent.OpenWorkday(uri: $0)) },
                        top: PlacePage.top(first: conditionsFirst))
                }
                if let profile = state.profile, let chart = state.chart(units: stats.units) {
                    OpenGroup {
                        LineChartView(chart: chart).chartPanel().openInsets(vertical: 0)
                    } heading: {
                        SectionHeader(texts.profileTitle, help: texts.extremes(profile: profile, units: stats.units))
                    }
                }
                // A river segment's rapids in its direction (segments/segment-page), then what's along it (places/amenities), after
                // the profile.
                if let rapids = state.rapids {
                    AmenitySection(list: rapids)
                }
                if let amenities = state.amenities {
                    AmenitySection(list: amenities)
                }
                // After a recent ride, the details riders check (segments/trail-detail-suggestions).
                if let check = state.trail.quickCheck {
                    QuickCheckSection(check: check, send: state.trail.eventSink)
                }
                TrailDetailsSection(
                    groups: state.trailGroups(), title: state.trailTitle, lastConfirmed: state.trailLastConfirmed,
                    top: PlacePage.top(first: detailsFirst),
                    open: { state.trail.eventSink(TrailEvent.Open(key: $0)) })
                if state.invitesTrailDetails || state.offersMissingDetail {
                    MissingDetailsSection(fields: state.trail, invite: state.invitesTrailDetails)
                }
                if !lift {
                    PlaceNamesSection(
                        fields: state.names, proposals: segment.nameProposals, history: segment.nameHistory,
                        canPropose: state.canPropose, canVote: state.canVote)
                }
                OpenGroup {
                    SegmentFooter(state: state, segment: segment, openOriginal: { send(SegmentEvent.OpenOriginal.shared) })
                        .openInsets(vertical: 4)
                        .openQuiet()
                }
            }
            .openPage()
            // An amenity or rapid selected on the map scrolls its open row into view.
            .onChange(of: state.rapids?.selected ?? state.amenities?.selected) { _, selected in
                guard let selected else { return }
                withMotion { proxy.scrollTo(selected, anchor: .center) }
            }
        }
    }

    /// The map's discs: a river segment's rapids' numerals and what's along it, sharing one selection; none with neither.
    private var mapAmenities: MapAmenities? {
        guard state.rapids != nil || state.amenities != nil else { return nil }
        return MapAmenities(
            marks: state.amenityMarks.elements(as: AmenityMark.self), selected: state.rapids?.selected ?? state.amenities?.selected,
            focus: state.amenityFocus, select: { state.selectMark(id: $0) })
    }

    private func retry() {
        send(SegmentEvent.Retry.shared)
    }

    private func send(_ event: any SegmentEvent) {
        state.eventSink(event)
    }
}

/// The sign's own line under the name (segments/segment-page): "on" the trails it lies on, each opening its Trail page, underlined in the
/// sign's ink.
private struct SegmentSignLines: View {
    let state: SegmentState
    let style: PlaceSignStyle
    let openTrail: (AtUri) -> Void

    var body: some View {
        let trails = state.shownTrails
        if !trails.isEmpty {
            FlowRow(spacing: 6, lineSpacing: 4) {
                Text(SegmentPageTexts.shared.onTrails).font(.subheadline).foregroundStyle(style.muted)
                ForEach(trails, id: \.self) { trail in
                    Button {
                        openTrail(trail.uri)
                    } label: {
                        Text(verbatim: trail.name).font(.subheadline.weight(.medium)).underline().foregroundStyle(style.ink)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.top, 4)
        }
    }
}

/// The segment group's sport groups as a menu chip and the shown group's directions as a segmented choice (segments/segment-groups); choosing one
/// sends the event Kotlin builds, which replaces the page with that segment's. A one-way sport group's one direction is a disabled choice.
private struct GroupChoices: View {
    let group: GroupSwitcher
    let send: (any SegmentEvent) -> Void

    var body: some View {
        let directions = group.directions
        VStack(alignment: .leading, spacing: 8) {
            if group.showsSports {
                AppMenuChip(
                    nil, filled: true,
                    selection: Binding(
                        get: { group.currentSport }, set: { sport in if let event = group.sportEvent(sport: sport) { send(event) } }),
                    options: group.sports,
                    optionLabel: { AppStrings.string(GroupSwitcherTexts.shared.sport(sport: $0)) })
            }
            if group.oneWay, let direction = directions.first {
                // A one-way sport group's one direction (segments/segment-direction): the choice, shown but not changeable.
                Picker(selection: .constant(0)) {
                    Text(GroupSwitcherTexts.shared.oneWay(direction: direction)).tag(0)
                } label: {
                    EmptyView()
                }
                .segmentedChoice()
                .disabled(true)
            } else if directions.count > 1 {
                Picker(
                    selection: .chosenIndex(in: directions, isChosen: { group.isCurrent(direction: $0) }) {
                        if let event = group.directionEvent(direction: $0) { send(event) }
                    }
                ) {
                    ForEach(directions.indices, id: \.self) { index in
                        Text(GroupSwitcherTexts.shared.direction(direction: directions[index])).tag(index)
                    }
                } label: {
                    EmptyView()
                }
                .segmentedChoice()
            }
        }
    }
}

/// The boards row (segments/segment-page): the Leaderboard and the Mayor side by side, one under the other when the row is too
/// narrow, and the Leaderboard alone when the Mayor isn't shown. The Leaderboard shows its title alone until its board loads.
private struct SegmentBoards: View {
    let state: SegmentState
    let send: (any SegmentEvent) -> Void

    var body: some View {
        let texts = SegmentPageTexts.shared
        let board = state.leaderboard
        LeaderCardsRow {
            LeaderCardView(
                title: state.leaderboardTitle, leader: board?.leader?.athlete,
                value: board?.leader.map { texts.leaderboardValue(entry: $0) }, none: board.map { _ in texts.leaderboardNone },
                own: state.showsOwnPlace ? board?.viewer.map { texts.leaderboardYours(entry: $0) } : nil,
                stacked: true
            ) { send(SegmentEvent.OpenLeaderboard.shared) }
            if state.showsMayor, let mayor = state.mayor {
                LeaderCardView(
                    title: texts.mayorTitle, leader: mayor.leader?.athlete, value: mayor.leader.map { texts.mayorValue(entry: $0) },
                    none: texts.mayorNone, own: mayor.viewer.map { texts.mayorYours(entry: $0) }, stacked: true
                ) { send(SegmentEvent.OpenMayors.shared) }
            }
        }
    }
}

/// The footer (segments/segment-page): who created it, its data's credit and licence, and the status of a segment that isn't active with
/// what it means and Open the original.
private struct SegmentFooter: View {
    let state: SegmentState
    let segment: SegmentView
    let openOriginal: () -> Void

    var body: some View {
        let texts = SegmentPageTexts.shared
        Text(PlaceTexts.shared.createdBy(handle: segment.creator.handle.value)).font(.subheadline).foregroundStyle(.secondary)
        if let credit = state.credit {
            CreditLines(credit: credit)
        }
        if let help = texts.statusHelp(segment: segment) {
            PlaceStatusHelp(
                status: PlaceTexts.shared.status(status: segment.status), help: help,
                offersOriginal: texts.offersOriginal(segment: segment), openOriginal: openOriginal)
        }
    }
}

/// One of the viewer's efforts as a row: its date, why leaderboards don't rank it and e-bike under it, then its marks (Best on
/// their fastest, PR on one that was, its place), and its time; a tap opens its activity. Its words are Kotlin's (`EffortTexts`), as the
/// shared row's are.
struct EffortRowView: View {
    let effort: EffortView
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            EffortLine(
                effort: effort, label: Text(EffortTexts.shared.date(effort: effort)),
                marks: EffortTexts.shared.marksOnSegment(effort: effort).elements(as: EffortMark.self)
            )
            .foregroundStyle(.primary)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}

/// An effort's line, as a segment's efforts and an activity's list it: `label` (its date, or the segment's name) with why leaderboards
/// don't rank it and e-bike under it (a track session's laps and time on the track first), then its `marks`, and its time
/// (on a lap track its best lap or time on the track, named under it). Its words are Kotlin's
/// (`EffortTexts`), as the shared rows' are.
struct EffortLine: View {
    let effort: EffortView
    let label: Text
    let marks: [EffortMark]

    var body: some View {
        let texts = EffortTexts.shared
        // On a lap track, its best lap or time on the track named under it (segments/lap-tracks).
        let valueLabel = TrackTexts.shared.isTrack(effort: effort) ? Text(TrackTexts.shared.valueLabel(effort: effort)) : nil
        StatTableRow(value: Text(verbatim: texts.time(effort: effort)), valueLabel: valueLabel, alignment: .center) {
            VStack(alignment: .leading, spacing: 2) {
                label
                ForEach(
                    Array(
                        [texts.track(effort: effort), texts.notRanked(effort: effort), texts.eBike(effort: effort)].compactMap { $0 }
                            .enumerated()), id: \.offset
                ) {
                    _, note in Text(note).font(.footnote).foregroundStyle(.secondary)
                }
                EffortMarks(marks: marks)
            }
        }
    }
}

#if DEBUG
    #Preview("Segment") {
        SamplePages(Samples.segment) { state in NavigationStack { SegmentPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Segment, beyond loading") {
        SamplePages(Samples.segmentVariants) { state in NavigationStack { SegmentPage(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
