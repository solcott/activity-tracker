import Charts
import SwiftUI

/// A gear item's page (gear/gear-usage, gear/gear-components, gear/gear-sensors, gear-redesign), drawn from the states `GearPresenter`
/// publishes: who it is, the ledger led by its main total (`GearLedger`: the hero over its note, three figures, the rest as rows), its
/// years as bars (Swift Charts) whose selection names a year's share in the hero's note, its sports, On it now with the owner's menus,
/// Mount a component and Previous, what it is mounted on, the owner's collections and links under Yours only, then the activities
/// counted, newest first, page by page, as native cards. From a regular width of 840 points the identity, By sport, On it now and Yours
/// only stand in a 400-point pane beside the ledger, the years and the activities, as the shared page lays it out. Edit is in the bar on
/// the owner's page. Every line and condition is Kotlin's (`GearLedger`, `GearPageTexts`, `LinkedSensorTexts`, getters on `GearState`).
/// The mount sheet and the unmount calendar present over it (`GearItemSheets.swift`).
///
/// The view is `GearItemView` because `GearView` is the lexicon class it shows.
struct GearItemView: View {
    let state: GearState
    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock
    @Environment(\.horizontalSizeClass) private var sizeClass
    /// The year whose share the hero's note names, by its index in `GearLedger.years`; UI state, never saved.
    @State private var selectedYear: Int?
    @State private var previousOpen = false
    @State private var collectionsOpen = false
    @State private var linksOpen = false

    var body: some View {
        content
            .cardSpacing()
            .pageTitle(Text(verbatim: state.title)) {
                if state.showsEdit {
                    AppTextButton(.gearPageEdit) { send(GearEvent.Edit.shared) }
                }
            }
            .sheet(
                isPresented: .shown(state.picker != nil) { send(GearEvent.DismissMount.shared) }
            ) {
                if let picker = state.picker {
                    MountSheet(picker: picker, send: send)
                }
            }
            .sheet(
                isPresented: .shown(state.unmounting != nil) { send(GearEvent.DismissUnmount.shared) }
            ) {
                if let firstDay = state.unmountFirstDay(zone: clock.kotlinZone) {
                    UnmountSheet(
                        firstDay: firstDay, initialDay: state.unmountInitialDay(now: clock.now, zone: clock.kotlinZone) ?? firstDay,
                        send: send)
                }
            }
    }

    @ViewBuilder private var content: some View {
        if state.notFound {
            // An item the viewer can't see says so, with nothing to retry.
            Text(.gearNotFound)
                .foregroundStyle(.secondary)
                .padding(24)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        } else {
            // The item is read from `page`, typed, never from the content's erased value.
            ContentStateView(state.content, errorKind: .LoadGearItem, retry: retry) {
                if let page = state.page {
                    loaded(page)
                }
            }
        }
    }

    @ViewBuilder private func loaded(_ page: GearPage) -> some View {
        let ledger = GearLedger.Companion.shared.of(page: page, units: stats.units)
        GeometryReader { geometry in
            if sizeClass == .regular && geometry.size.width >= 840 && Self.hasPaneContent(page) {
                HStack(spacing: 0) {
                    List {
                        Section { GearIdentity(page: page, wide: true) }
                        paneSections(page, ledger)
                    }
                    .listStyle(.insetGrouped)
                    .cardSpacing()
                    .frame(width: 400)
                    Divider()
                    activities(page, ledger, paned: true).frame(maxWidth: 720)
                }
                .frame(maxWidth: .infinity)
            } else {
                activities(page, ledger, paned: false)
            }
        }
    }

    /// Whether the item has anything for a pane beside its ledger, as the shared page asks.
    private static func hasPaneContent(_ page: GearPage) -> Bool {
        page.usage.totals.activities > 0 || page.usage.starting != nil || !page.components.elements(as: GearComponent.self).isEmpty
            || !page.mounts.elements(as: GearMountView.self).isEmpty
    }

    /// The paged list: the ledger and the years (and on a phone everything else) over the activity cards.
    private func activities(_ page: GearPage, _ ledger: GearLedger, paned: Bool) -> some View {
        PagedList(
            state.activities, of: ActivityView.self, errorKind: .LoadGearActivities, id: { $0.uri.value }, keepsTop: true,
            sections: { activities in PagedSection.each(activities) { $0.uri.value } }, retry: retry,
            loadMore: { send(GearEvent.LoadMore.shared) }
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadGearItem, retry: retry).listStatusRow()
            if !paned {
                Section { GearIdentity(page: page, wide: false) }
            }
            ledgerSection(ledger)
            if ledger.showsYears {
                years(ledger)
            }
            if !paned {
                paneSections(page, ledger)
            }
            // The activities' heading, with why the last action failed (a like, a collection change, an unlink) under it.
            Section {
                if let error = state.activitiesError {
                    ErrorMessage(error, layout: .row).listStatusRow()
                }
            } header: {
                SectionHeader(Text(.gearPageActivities))
            }
        } row: { activity in
            card(activity)
        } empty: {
            EmptyMessage(.gearPageNoActivities)
        }
    }

    /// By sport, On it now (or Mounted on) and Yours only: the pane's sections in a wide window, under the years on a phone.
    @ViewBuilder private func paneSections(_ page: GearPage, _ ledger: GearLedger) -> some View {
        if ledger.showsSports {
            sports(ledger)
        }
        if state.showsComponents {
            components(page)
        }
        mounts(page)
        yoursOnly
    }

    /// The ledger, with no heading: the hero at display size over its note (the selected year's share while one is), the three
    /// figures in thirds, then the rest as label-and-value rows.
    private func ledgerSection(_ ledger: GearLedger) -> some View {
        Section {
            VStack(alignment: .leading, spacing: 16) {
                StatBlock(
                    value: Text(ledger.hero),
                    label: Text(ledger.yearNoteAt(index: Int32(selectedYear ?? -1))),
                    alignment: .leading, font: .largeTitle)
                HStack(alignment: .top, spacing: 12) {
                    ForEach(Array(ledger.figures.elements(as: GearFigure.self).enumerated()), id: \.offset) { _, figure in
                        StatBlock(value: Text(figure.value), label: Text(figure.label), alignment: .leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
            }
            .padding(.vertical, 4)
            ForEach(Array(ledger.table.elements(as: GearFigure.self).enumerated()), id: \.offset) { _, figure in
                // DESIGN.md "Stat Block": a table's value in ink at body size and medium weight, not LabeledContent's muted value.
                LabeledContent {
                    Text(figure.value).fontWeight(.medium).monospacedDigit().foregroundStyle(.primary)
                } label: {
                    Text(figure.label)
                }
            }
        }
    }

    /// By year (DESIGN.md "Year bars"): a violet bar per year sized against the busiest, the year and its value under it; a tap names
    /// that year's share under the hero until it is tapped again. VoiceOver reads each bar as one button.
    private func years(_ ledger: GearLedger) -> some View {
        let bars = ledger.years.elements(as: GearYearBar.self)
        return Section {
            VStack(spacing: 6) {
                // One category a bar (its index as text), so `.ratio` sizes each bar against its own band.
                Chart(Array(bars.enumerated()), id: \.offset) { index, bar in
                    BarMark(x: .value("Year", String(index)), y: .value("Share", max(Double(bar.fraction), 0.04)), width: .ratio(0.7))
                        .foregroundStyle(Color.accentColor)
                        .clipShape(UnevenRoundedRectangle(topLeadingRadius: 4, topTrailingRadius: 4))
                }
                .chartXScale(domain: bars.indices.map { String($0) })
                .chartYScale(domain: 0...1)
                .chartXAxis(.hidden)
                .chartYAxis(.hidden)
                .frame(height: 112)
                .chartOverlay { proxy in
                    GeometryReader { geometry in
                        Rectangle().fill(.clear).contentShape(Rectangle())
                            .onTapGesture { location in
                                guard let plot = proxy.plotFrame else { return }
                                let x = location.x - geometry[plot].origin.x
                                if let value: String = proxy.value(atX: x), let index = Int(value) {
                                    select(index, of: bars.count)
                                }
                            }
                    }
                }
                HStack(spacing: 8) {
                    ForEach(Array(bars.enumerated()), id: \.offset) { index, bar in
                        VStack(spacing: 0) {
                            Text(bar.label).font(.caption)
                            Text(bar.value).font(.caption2)
                        }
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(
                            selectedYear == index ? Color(.tertiarySystemFill) : .clear, in: RoundedRectangle(cornerRadius: 6)
                        )
                        .frame(maxWidth: .infinity)
                        .contentShape(Rectangle())
                        .onTapGesture { select(index, of: bars.count) }
                    }
                }
            }
            .padding(.vertical, 4)
            .accessibilityRepresentation {
                HStack {
                    ForEach(Array(bars.enumerated()), id: \.offset) { index, bar in
                        Button(AppStrings.string(bar.spoken)) { select(index, of: bars.count) }
                            .accessibilityAddTraits(selectedYear == index ? .isSelected : [])
                    }
                }
            }
        } header: {
            SectionHeader(Text(.gearPageByYear))
        }
    }

    private func select(_ index: Int, of count: Int) {
        guard index >= 0 && index < count else { return }
        selectedYear = selectedYear == index ? nil : index
    }

    /// By sport: each activity type with its total over its activity count, trailing.
    private func sports(_ ledger: GearLedger) -> some View {
        Section {
            ForEach(Array(ledger.sports.elements(as: GearSportRow.self).enumerated()), id: \.offset) { _, row in
                HStack {
                    Text(row.label)
                    Spacer()
                    VStack(alignment: .trailing, spacing: 0) {
                        Text(row.value).font(.headline).monospacedDigit()
                        Text(row.count).font(.caption).foregroundStyle(.secondary)
                    }
                }
                .accessibilityElement(children: .combine)
            }
        } header: {
            SectionHeader(Text(.gearLedgerBySport))
        }
    }

    /// On it now: what is mounted on the item, a failed mount change, Mount a component, and Previous, opening to what was mounted
    /// before.
    @ViewBuilder private func components(_ page: GearPage) -> some View {
        Section {
            ForEach(page.components.elements(as: GearComponent.self), id: \.gear.uri.value) { component in
                AppItemRow(
                    Text(verbatim: component.gear.name).fontWeight(.semibold),
                    lines: componentLines(component),
                    opens: { send(GearEvent.OpenGear(uri: component.gear.uri.value)) }
                ) {
                    EmptyView()
                } trailing: {
                    if state.managesComponents {
                        componentMenu(component)
                    }
                }
            }
            if let error = state.componentsError {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
            if state.managesComponents {
                Button {
                    send(GearEvent.Mount.shared)
                } label: {
                    Label {
                        Text(.gearComponentsMount)
                    } icon: {
                        Image(.add)
                    }
                }
                .disabled(!state.mountEnabled)
            }
            let previous = page.previous.elements(as: GearComponent.self)
            if !previous.isEmpty {
                DisclosureGroup(isExpanded: $previousOpen) {
                    ForEach(Array(previous.enumerated()), id: \.offset) { _, component in
                        gearRow(component.gear, lines: componentLines(component))
                    }
                } label: {
                    StripLabel(
                        Text(.gearComponentsPrevious),
                        summary: Text(GearPageTexts.shared.previousSummary(previous: page.previous.elements(as: GearComponent.self))))
                }
            }
        } header: {
            SectionHeader(Text(.gearLedgerOnIt))
        }
    }

    private func componentLines(_ component: GearComponent) -> [Text] {
        [
            Text(GearPageTexts.shared.componentLine(component: component, units: stats.units)),
            Text(GearPageTexts.shared.componentDates(component: component, zone: clock.kotlinZone)),
        ]
    }

    /// What the item itself was mounted on, oldest first.
    @ViewBuilder private func mounts(_ page: GearPage) -> some View {
        let mounts = page.mounts.elements(as: GearMountView.self)
        if !mounts.isEmpty {
            Section {
                ForEach(Array(mounts.enumerated()), id: \.offset) { _, mount in
                    gearRow(
                        mount.parent,
                        lines: [
                            Text(GearPageTexts.shared.kindLine(gear: mount.parent)),
                            Text(GearPageTexts.shared.mountDates(mount: mount, zone: clock.kotlinZone)),
                        ])
                }
            } header: {
                SectionHeader(Text(.gearMountedOn))
            }
        }
    }

    /// Another item, opened by a tap.
    private func gearRow(_ gear: LexiconGearView, lines: [Text]) -> some View {
        AppItemRow(Text(verbatim: gear.name).fontWeight(.semibold), lines: lines, opens: { send(GearEvent.OpenGear(uri: gear.uri.value)) })
        {
            EmptyView()
        }
    }

    /// Replace and Unmount for a component mounted now, waiting while a mount change saves.
    private func componentMenu(_ component: GearComponent) -> some View {
        let uri = component.gear.uri.value
        return Menu {
            Button(.gearComponentReplace) { send(GearEvent.Replace(uri: uri)) }
            Button(.gearComponentUnmount) { send(GearEvent.Unmount(uri: uri)) }
        } label: {
            AppIconLabel(.more).imageScale(.large)
        }
        .accessibilityLabel(Text(GearPageTexts.shared.componentActions(component: component)))
        .disabled(!state.mountEnabled)
    }

    /// Yours only (the owner's page): Collections, opening to the athlete's collections ticked in place, and the linked devices and
    /// profiles, opening to their rows with Unlink. Only the athlete sees these.
    @ViewBuilder private var yoursOnly: some View {
        let sensors = state.linkedSensors.elements(as: LinkedSensor.self)
        let profiles = state.linkedProfiles.elements(as: String.self)
        let links = GearPageTexts.shared.linksSummary(
            sensors: state.linkedSensors.elements(as: LinkedSensor.self), profiles: state.linkedProfiles.elements(as: String.self))
        if state.showsCollections || links != nil {
            Section {
                if state.showsCollections {
                    DisclosureGroup(isExpanded: $collectionsOpen) {
                        ForEach(state.collections.elements(as: GearCollectionChoice.self), id: \.rkey) { choice in
                            AppCheckRow(checked: choice.member) {
                                send(GearEvent.ToggleCollection(rkey: choice.rkey))
                            } label: {
                                Text(verbatim: choice.name)
                            }
                        }
                    } label: {
                        StripLabel(
                            Text(.gearCollections),
                            summary: Text(
                                GearPageTexts.shared.collectionsSummary(
                                    collections: state.collections.elements(as: GearCollectionChoice.self))))
                    }
                }
                if let links {
                    DisclosureGroup(isExpanded: $linksOpen) {
                        ForEach(sensors, id: \.id) { sensor in
                            LinkedSensorRow(
                                sensor: sensor, action: .gearUnlink, actionLabel: LinkedSensorTexts.shared.unlink(sensor: sensor)
                            ) {
                                send(GearEvent.UnlinkSensor(id: sensor.id))
                            }
                        }
                        ForEach(profiles, id: \.self) { name in
                            AppItemRow(Text(verbatim: name)) {
                                EmptyView()
                            } trailing: {
                                AppSecondaryButton(.gearUnlink, small: true) { send(GearEvent.UnlinkProfile(name: name)) }
                                    .accessibilityLabel(Text(.gearUnlinkNamed(name)))
                            }
                        }
                    } label: {
                        StripLabel(Text(.gearLinkedSensors), summary: Text(links))
                    }
                }
            } header: {
                SectionHeader(Text(.gearLedgerYoursOnly))
            } footer: {
                Text(.gearLedgerYoursOnlyFooter)
            }
        }
    }

    private func card(_ activity: ActivityView) -> some View {
        ActivityCardView(
            activity: activity,
            viewerDid: state.viewerDid,
            revealed: state.revealed,
            authorClickable: state.authorClickable
        ) { send(GearEvent.Activity(event: $0)) }
    }

    private func retry() {
        send(GearEvent.Retry.shared)
    }

    private func send(_ event: any GearEvent) {
        state.eventSink(event)
    }
}

/// Who the item is: its 96-point photo (the pane's width in a wide window) or its type's tile, its name, maker · kind, and the owner's
/// audience mark with Retired as a small badge.
private struct GearIdentity: View {
    let page: GearPage
    let wide: Bool

    var body: some View {
        // The pane leads with the photo at its width; with none, the type's tile stays beside the name, as on a phone.
        if wide && page.gear.photo != nil {
            VStack(alignment: .leading, spacing: 12) {
                photo
                    .frame(maxWidth: .infinity)
                    .aspectRatio(4 / 3, contentMode: .fit)
                lines
            }
            .padding(.vertical, 4)
        } else {
            HStack(spacing: 16) {
                photo.frame(width: 96, height: 96)
                lines.frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.vertical, 4)
        }
    }

    @ViewBuilder private var photo: some View {
        if let url = page.gear.photo {
            RemoteImage(url, maxSize: CGSize(width: 400, height: 300)) { Color(.secondarySystemFill) }
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .accessibilityHidden(true)
        } else {
            SportIcon(KotlinActivityType(sport: GearTexts.shared.iconSport(type: page.gear.type), subSport: nil), size: 36)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .accessibilityHidden(true)
        }
    }

    private var lines: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(verbatim: page.gear.name).font(.title2.weight(.semibold))
            Text(GearPageTexts.shared.identityLine(gear: page.gear)).font(.subheadline).foregroundStyle(.secondary)
            if (page.isOwner && page.visibility != nil) || page.retired {
                HStack(spacing: 8) {
                    if page.isOwner, let visibility = page.visibility {
                        AudienceMark(
                            audience: VisibilityTexts.shared.mark(visibility: visibility),
                            description: VisibilityTexts.shared.markDescription(visibility: visibility),
                            icon: VisibilityTexts.shared.markIcon(visibility: visibility))
                    }
                    if page.retired {
                        MarkBadge(.gearRetired)
                    }
                }
            }
        }
        .accessibilityElement(children: .combine)
    }
}

#if DEBUG
    #Preview("Gear item") {
        SamplePages(Samples.gear) { state in NavigationStack { GearItemView(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Gear item, beyond loading") {
        SamplePages(Samples.gearVariants) { state in NavigationStack { GearItemView(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
