import SwiftUI

/// One of the athlete's gear collections (ui/settings-layout, gear-redesign), drawn from the states `GearCollectionPresenter` publishes:
/// its notes under the Items heading, then its items in the athlete's order as `GearItemRow`s, retired ones badged. Edit is in the bar
/// and Delete collection, outlined in red (`AppDestructiveButton`), at the end, asking first in the system's alert. The title, the lines and when Edit and Delete show and can be
/// used are Kotlin's (`GearCollectionState`, `GearListTexts`), shared with the Compose page. It opens full width over Settings, and so
/// does an item opened from it.
struct GearCollectionView: View {
    let state: GearCollectionState
    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(
            state.content, as: GearCollectionDetail.self, errorKind: .LoadGearCollection, retry: { send(GearCollectionEvent.Retry.shared) }
        ) { detail in
            list(detail)
        }
        .pageTitle(Text(state.title)) { actions }
        .alert(
            Text(.gearCollectionDeleteTitle),
            isPresented: .shown(state.confirmingDelete) { send(GearCollectionEvent.DismissDelete.shared) }
        ) {
            Button(.gearCollectionDelete, role: .destructive) { send(GearCollectionEvent.ConfirmDelete.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.gearCollectionDeleteMessage)
        }
    }

    private func list(_ detail: GearCollectionDetail) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadGearCollection) { send(GearCollectionEvent.Retry.shared) }
                .listStatusRow()
            // Why the delete failed, over the items, which stay.
            if let error = state.error {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
            let members = detail.members.elements(as: GearRow.self)
            Section {
                if members.isEmpty {
                    Text(.gearCollectionEmpty).foregroundStyle(.secondary)
                }
                ForEach(members, id: \.rkey) { row in
                    GearListRow(row: row, showRetired: true, units: stats.units, opens: { send(GearCollectionEvent.Open(rkey: row.rkey)) })
                }
            } header: {
                if let notes = detail.notes {
                    SectionHeader(Text(.gearCollectionItems)) {
                        Text(verbatim: notes).textSelection(.enabled)
                    }
                } else {
                    SectionHeader(Text(.gearCollectionItems))
                }
            }
            if state.showsActions {
                Section {
                    AppDestructiveButton(.gearCollectionDelete) { send(GearCollectionEvent.Delete.shared) }
                        .disabled(!state.actionsEnabled)
                }
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets(top: 0, leading: 0, bottom: 0, trailing: 0))
            }
        }
        .listStyle(.insetGrouped)
    }

    /// Edit, as the shared page's bar has it, once the collection's name is known; not while it is being deleted. Delete collection is
    /// at the end of the list.
    @ViewBuilder private var actions: some View {
        if state.showsActions {
            AppBarAction(.gearPageEdit, enabled: state.actionsEnabled) { send(GearCollectionEvent.Edit.shared) }
        }
    }

    private func send(_ event: any GearCollectionEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Gear collection") {
        SamplePages(Samples.gearCollection) { state in NavigationStack { GearCollectionView(state: state) } }
    }

    #Preview("Gear collection, beyond loading") {
        SamplePages(Samples.gearCollectionVariants) { state in NavigationStack { GearCollectionView(state: state) } }
    }
#endif
