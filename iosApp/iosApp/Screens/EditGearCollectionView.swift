import SwiftUI

/// The collection form (ui/settings-layout, gear-redesign), drawn from the states `EditGearCollectionPresenter` publishes, as the
/// Compose form's cards: About it (a Name and notes strip, open for a new collection or when the name is missing) and Items, in order,
/// dragged to reorder and removed in place, then Add items. The form keeps the system's edit mode on, so each item has its handle and
/// its delete control; VoiceOver also has Move up, Move down and Remove in the shared form's words. What it says and offers is Kotlin's
/// (`EditGearCollectionState`'s getters, `EditGearTexts`, `EditGearLimits`, `GearListTexts`), shared with the Compose form. Save sits in
/// `SaveBar`, naming what changed, at the bottom, and Cancel leads the bar, since leaving asks first when something changed.
struct EditGearCollectionView: View {
    let state: EditGearCollectionState
    @Environment(\.stats) private var stats

    @State private var name: TextFieldModel
    @State private var notes: TextFieldModel
    @State private var nameOpen: Bool
    @State private var adding = false

    init(state: EditGearCollectionState) {
        self.state = state
        let limits = EditGearLimits.shared
        _name = State(initialValue: TextFieldModel(state.name, rules: TextFieldRules(maxLength: Int(limits.collectionName))))
        _notes = State(initialValue: TextFieldModel(state.notes, rules: TextFieldRules(maxLength: Int(limits.collectionNotes))))
        _nameOpen = State(initialValue: state.opensName)
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadGearCollection, retry: { send(EditGearCollectionEvent.Retry.shared) }) {
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if state.showsSave {
                        SaveBar(
                            title: Text(state.changesTitle), line: Text(state.changesLine),
                            saveLabel: LabelText.shared.save(saving: state.saving), enabled: state.canSave
                        ) {
                            send(EditGearCollectionEvent.Save.shared)
                        }
                    }
                }
        }
        .pageTitle(Text(state.title), canGoBack: false)
        .appToolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(.actionCancel) { send(EditGearCollectionEvent.Back.shared) }
            }
        }
        .onChange(of: state.nameMissing) { _, missing in
            if missing { nameOpen = true }
        }
        .alert(
            Text(.editDiscardTitle),
            isPresented: .shown(state.confirmDiscard) { send(EditGearCollectionEvent.KeepEditing.shared) }
        ) {
            Button(.editDiscard, role: .destructive) { send(EditGearCollectionEvent.Discard.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.editDiscardMessage)
        }
        .sheet(isPresented: $adding) {
            AddItemsSheet(others: state.others.elements(as: GearRow.self)) { rkeys in
                send(EditGearCollectionEvent.Add(rkeys: rkeys))
            }
        }
    }

    private var form: some View {
        let members = state.members.elements(as: GearRow.self)
        return Form {
            FormErrorSection(state.error)
            Section {
                DisclosureGroup(isExpanded: $nameOpen) {
                    AppTextField(
                        label: .gearCollectionName, model: name, state: state.name, layout: .row,
                        supportingText: state.nameMissing ? String(localized: .gearCollectionNameRequired) : nil, isError: state.nameMissing
                    )
                    AppTextField(label: .gearCollectionNotes, model: notes, state: state.notes, layout: .multiline)
                } label: {
                    StripLabel(Text(.gearChangeName), summary: Text(EditGearTexts.shared.nameSummary(name: name.text, notes: notes.text)))
                }
            } header: {
                SectionHeader(Text(EditGearTexts.shared.aboutTitle))
            } footer: {
                Text(.gearCollectionsHelp)
            }
            Section {
                if members.isEmpty {
                    Text(.gearCollectionEmpty).foregroundStyle(.secondary)
                }
                ForEach(Array(members.enumerated()), id: \.element.rkey) { index, row in
                    member(row, at: index, of: members.count)
                }
                .onMove { source, destination in
                    if let move = MemberMove.of(source: source, destination: destination) {
                        send(EditGearCollectionEvent.Move(from: Int32(move.from), to: Int32(move.to)))
                    }
                }
                .onDelete { offsets in
                    for rkey in offsets.map({ members[$0].rkey }) {
                        send(EditGearCollectionEvent.Remove(rkey: rkey))
                    }
                }
                if state.canAdd {
                    Button {
                        adding = true
                    } label: {
                        Label {
                            Text(.gearCollectionAddItems)
                        } icon: {
                            Image(.add)
                        }
                    }
                } else {
                    Text(.gearCollectionFull).foregroundStyle(.secondary)
                }
            } header: {
                SectionHeader(Text(.gearCollectionItems))
            }
        }
        .environment(\.editMode, .constant(state.enabled ? .active : .inactive))
        .disabled(!state.enabled)
    }

    private func member(_ row: GearRow, at index: Int, of count: Int) -> some View {
        GearListRow(row: row, showRetired: true, units: stats.units)
            .accessibilityActions {
                if index > 0 {
                    Button(.gearCollectionMoveUp(row.name)) {
                        send(EditGearCollectionEvent.Move(from: Int32(index), to: Int32(index - 1)))
                    }
                }
                if index < count - 1 {
                    Button(.gearCollectionMoveDown(row.name)) {
                        send(EditGearCollectionEvent.Move(from: Int32(index), to: Int32(index + 1)))
                    }
                }
                Button(.gearCollectionRemove(row.name)) { send(EditGearCollectionEvent.Remove(rkey: row.rkey)) }
            }
    }

    private func send(_ event: any EditGearCollectionEvent) {
        state.eventSink(event)
    }
}

/// The collection form's Add items: the athlete's other items, ticked in any order and added at the end in the order ticked
/// (`TickedItems`), or "All your gear is in this collection." when there are none.
struct AddItemsSheet: View {
    let others: [GearRow]
    let add: ([String]) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var ticked = TickedItems()

    var body: some View {
        NavigationStack {
            AddItemsList(others: others, ticked: $ticked)
                .navigationTitle(Text(.gearCollectionAddItems))
                .navigationBarTitleDisplayMode(.inline)
                .appToolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(.actionCancel) { dismiss() } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(.gearCollectionAddItemsDone) {
                            add(ticked.rkeys)
                            dismiss()
                        }
                        .disabled(ticked.rkeys.isEmpty)
                    }
                }
        }
    }
}

/// The list in Add items, apart so it can be previewed and snapshotted.
struct AddItemsList: View {
    let others: [GearRow]
    @Binding var ticked: TickedItems

    var body: some View {
        List {
            if others.isEmpty {
                Text(.gearCollectionNoMoreItems).foregroundStyle(.secondary)
            }
            ForEach(others, id: \.rkey) { row in
                AppCheckRow(checked: ticked.isTicked(row.rkey), spacing: 12) {
                    ticked.toggle(row.rkey)
                } label: {
                    AppItemRow(Text(verbatim: row.name), lines: [Text(GearListTexts.shared.detail(row: row, showRetired: true))]) {
                        Thumbnail(url: row.photoUrl)
                    }
                }
            }
        }
    }
}

#if DEBUG
    #Preview("Collection form") {
        SamplePages(Samples.editGearCollection) { state in NavigationStack { EditGearCollectionView(state: state) } }
    }

    #Preview("Collection form, beyond loading") {
        SamplePages(Samples.editGearCollectionVariants) { state in NavigationStack { EditGearCollectionView(state: state) } }
    }

    #Preview("Add items") {
        if let editGearCollection = Samples.editGearCollection["loaded"] {
            AddItemsSheet(others: editGearCollection.others.elements(as: GearRow.self)) { _ in }
        }
    }
#endif
