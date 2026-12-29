import SwiftUI

/// The athlete's gear (ui/settings-layout, gear-redesign), drawn from the states `GearListPresenter` publishes: their collections with
/// New collection, then their active items by type as `GearItemRow`s (thumbnail, name, kind and audience, the main total as value over
/// unit), then More: Retired, a row naming the retired items that opens to them in place, and Ignored devices with its count. The words,
/// the figures and when the collections show are Kotlin's (`GearTexts`, `GearListTexts`, `GearLists`), shared with the Compose page.
/// Each is a group on the open page (`openPage`), alone or beside Settings' list. Everything it opens (an item, a collection, a new one, Ignored devices) opens full width over Settings.
struct GearListView: View {
    let state: GearListState
    @Environment(\.stats) private var stats
    @State private var retiredOpen = false

    var body: some View {
        ContentStateView(state.content, as: GearLists.self, errorKind: .LoadGear, retry: { send(GearListEvent.Retry.shared) }) { lists in
            list(lists)
        }
        .pageTitle(Text(.gearTitle)) { actions }
    }

    private func list(_ lists: GearLists) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadGear) { send(GearListEvent.Retry.shared) }.listStatusRow()
            if lists.isEmpty {
                VStack(spacing: 16) {
                    Text(.gearEmpty).multilineTextAlignment(.center)
                    AppSecondaryButton(.gearAdd) { send(GearListEvent.Add.shared) }
                }
                .frame(maxWidth: .infinity)
                .openRow(top: 24, bottom: 24)
            } else {
                if lists.showsCollections {
                    collections(lists)
                }
                let active = lists.active.elements(as: GearGroup.self)
                ForEach(active, id: \.type) { group in
                    let first = !lists.showsCollections && group.type == active.first?.type
                    OpenGroup(top: PageRhythm.top(first: first, titled: true)) {
                        items(group.items.elements(as: GearRow.self), showRetired: false)
                    } heading: {
                        SectionHeader(Text(GearListTexts.shared.section(type: group.type)))
                    }
                }
                more(lists, first: !lists.showsCollections && active.isEmpty)
            }
        }
        .openPage()
    }

    /// The athlete's collections with their counts, then New collection as an action; while there are none, what collections are.
    private func collections(_ lists: GearLists) -> some View {
        PageGroup(top: PageRhythm.top(first: true, titled: true)) {
            ForEach(lists.collections.elements(as: GearCollectionRow.self), id: \.rkey) { row in
                AppListRow(
                    Text(verbatim: row.name), summary: Text(GearListTexts.shared.collectionCount(row: row)),
                    opens: { send(GearListEvent.OpenCollection(rkey: row.rkey)) })
            }
            AddRow(.gearCollectionNew) { send(GearListEvent.AddCollection.shared) }
        } heading: {
            SectionHeader(Text(.gearCollections))
        } footer: {
            if lists.explainsCollections {
                Text(.gearCollectionsHelp)
            }
        }
    }

    /// Retired, naming the retired items and opening to them in place, and Ignored devices with its count.
    private func more(_ lists: GearLists, first: Bool) -> some View {
        OpenGroup(top: PageRhythm.top(first: first, titled: true)) {
            let retired = lists.retired.elements(as: GearRow.self)
            if let summary = GearListTexts.shared.retiredSummary(retired: lists.retired.elements(as: GearRow.self)) {
                DisclosureGroup(isExpanded: $retiredOpen) {
                    items(retired, showRetired: true)
                } label: {
                    StripLabel(Text(.gearRetired), summary: Text(summary))
                }
            }
            AppListRow(
                Text(.gearIgnoredSensors),
                summary: GearListTexts.shared.ignoredCount(count: lists.ignoredSensors).map { Text($0) },
                opens: { send(GearListEvent.OpenIgnoredSensors.shared) })
        } heading: {
            SectionHeader(Text(.gearMore))
        }
    }

    private func items(_ rows: [GearRow], showRetired: Bool) -> some View {
        ForEach(rows, id: \.rkey) { row in
            GearListRow(row: row, showRetired: showRetired, units: stats.units) { send(GearListEvent.Open(rkey: row.rkey)) }
        }
    }

    /// Add, as the shared page's bar has it.
    @ViewBuilder private var actions: some View {
        AppIconButton(.add, label: .gearAdd) { send(GearListEvent.Add.shared) }
    }

    private func send(_ event: any GearListEvent) {
        state.eventSink(event)
    }
}

/// A `GearRow` as a `GearItemRow`: its kind, audience and main total in the athlete's units, from `GearListTexts`.
struct GearListRow<Trailing: View>: View {
    let row: GearRow
    var showRetired = false
    let units: UnitSystem
    var opens: (() -> Void)?
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        let total = GearListTexts.shared.totalParts(row: row, units: units)
        GearItemRow(
            name: row.name, type: row.type, kind: Text(GearListTexts.shared.kind(row: row)), photoUrl: row.photoUrl, photoAlt: row.photoAlt,
            visibility: row.visibility, retired: showRetired && row.retired,
            total: total.map { (value: Text($0.value), unit: Text($0.unit)) }, opens: opens, trailing: trailing)
    }
}

extension GearListRow where Trailing == EmptyView {
    init(row: GearRow, showRetired: Bool = false, units: UnitSystem, opens: (() -> Void)? = nil) {
        self.init(row: row, showRetired: showRetired, units: units, opens: opens) { EmptyView() }
    }
}

#if DEBUG
    #Preview("Gear") {
        SamplePages(Samples.gearList) { state in NavigationStack { GearListView(state: state) } }
    }

    #Preview("Gear beside the list", traits: .landscapeLeft) {
        if let settings = Samples.settings["loaded"], let gearList = Samples.gearList["loaded"] {
            NavigationStack {
                SettingsColumns(
                    list: {
                        SettingsView(state: settings).environment(\.settingsLayout, .beside(SettingsRows.gear))
                    },
                    page: GearListView(state: gearList).environment(\.inPane, true))
            }
        }
    }
#endif
