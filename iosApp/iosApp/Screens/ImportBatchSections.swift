import SwiftUI

/// Several activities to import (feed/batch-import): what was read (counts, each export's note, a zone per zone-less file, the duplicate
/// banner, what was skipped, left out or too large), All / New / Duplicates with the selected count, Select all and an action for every
/// shown duplicate, then the rows shown by month (a tick selects one, a tap opens it), the batch's gear, devices and visibility, and Save
/// with its progress. What each says is Kotlin's (`ImportActivityTexts`).
struct ImportBatchSections: View {
    let state: ImportActivityState
    let batch: ImportBatch
    /// Whether the grid stands in the side pane beside the list, from a regular width of 840 points; else it's in the list.
    var gridInPane = false

    @State private var beforeSaveOpen = false
    @Environment(\.stats) private var stats

    private var texts: ImportActivityTexts { ImportActivityTexts.shared }

    var body: some View {
        let enabled = !state.saving
        summary
        if let banner = BatchCalendar.shared.duplicatesBanner(batch: batch) {
            Section {
                HStack {
                    Text(banner).font(.body.weight(.medium))
                    Spacer()
                    AppTextButton(BatchCalendar.shared.review) { send(ImportActivityEvent.ReviewDuplicates.shared) }
                        .disabled(!enabled)
                }
            }
            .listRowBackground(Color.secondaryContainer)
        }
        DuplicateBannerSection(
            banner: state.duplicateCheck == .Done ? nil : texts.batchDuplicateBanner(state: state, batch: batch),
            check: state.duplicateCheck
        ) {
            send(ImportActivityEvent.RetryDuplicateCheck.shared)
        }
        beforeYouSave(enabled: enabled)
        if !gridInPane {
            Section { BatchGridView(state: state, batch: batch) }
        }
        filters.disabled(!enabled)
        if batch.filter == .Duplicates {
            ForEach(batch.shown.elements(as: ImportRow.self), id: \.index) { row in
                Section { DecisionCardView(row: row, batch: batch, enabled: enabled, send: send) }
            }
        } else {
            ForEach(Array(texts.months(batch: batch).enumerated()), id: \.offset) { _, month in
                Section {
                    ForEach(month.rows.elements(as: ImportRow.self), id: \.index) { row in
                        ImportBatchRowView(row: row, batch: batch, enabled: enabled, send: send)
                    }
                } header: {
                    SectionHeader(Text(month.heading))
                }
            }
        }
    }

    /// Before you save, one strip for the whole batch: each file's time zone and the gear inside it, then while it's open the new devices
    /// and who sees them.
    @ViewBuilder private func beforeYouSave(enabled: Bool) -> some View {
        Section {
            DisclosureGroup(isExpanded: $beforeSaveOpen) {
                ForEach(batch.clocks.elements(as: FileClock.self), id: \.key) { file in
                    TimeZoneRows(notice: texts.zoneNotice(clock: file.clock, fileName: file.fileName), clock: file.clock, enabled: enabled)
                    {
                        id in
                        send(ImportActivityEvent.FileZoneChanged(key: file.key, id: id))
                    }
                }
                if let gear = state.gear {
                    GearFieldRow(field: gear, enabled: enabled)
                    ForEach(Array(gear.conflicts.elements(as: GearConflict.self).enumerated()), id: \.offset) { _, conflict in
                        Text(texts.gearConflict(conflict: conflict)).font(.footnote).foregroundStyle(.error)
                    }
                }
            } label: {
                StripLabel(Text(texts.beforeSaveTitle), summary: Text(texts.beforeSaveSummary(state: state, batch: batch)))
            }
        } footer: {
            if beforeSaveOpen {
                VStack(alignment: .leading, spacing: 4) {
                    Text(texts.detailsHint)
                    if let size = texts.originalsSize(batch: batch, mobile: true) { Text(size) }
                }
            }
        }
        .stripMotion(beforeSaveOpen)
        if beforeSaveOpen {
            NewDevicesSections(fields: state.newDevices, enabled: enabled)
            ActivityPrivacySection(fields: state.visibility, label: AppStrings.string(texts.batchVisibilityHeading), enabled: enabled)
        }
    }

    @ViewBuilder private var summary: some View {
        Section {
            Text(texts.found(batch: batch)).font(.headline)
            ForEach(Array(batch.exports.elements(as: BatchExport.self).enumerated()), id: \.offset) { _, export in
                Text(texts.exportNote(export: export)).font(.subheadline)
            }
            if let skipped = texts.skipped(batch: batch) {
                Text(skipped).font(.footnote).foregroundStyle(.error)
            }
            if let ignored = texts.ignored(batch: batch) {
                Text(ignored).font(.footnote).foregroundStyle(.secondary)
            }
            if let tooLarge = texts.originalsTooLarge(batch: batch) {
                Text(tooLarge).font(.footnote).foregroundStyle(.secondary)
            }
        }
    }

    @ViewBuilder private var filters: some View {
        Section {
            Picker(selection: Binding(get: { batch.filter }, set: { send(ImportActivityEvent.FilterChanged(filter: $0)) })) {
                ForEach(texts.filters, id: \.filter) { choice in
                    Text(texts.filter(filter: choice.filter)).tag(choice.filter)
                }
            } label: {
                Text(texts.filter(filter: batch.filter))
            }
            .pickerStyle(.segmented)
            .listRowBackground(Color.clear)
            .listRowInsets(EdgeInsets())
        }
        Section {
            if let range = batch.pick.range {
                RangeChipRow(range: range, shown: BatchCalendar.shared.shownCount(batch: batch)) {
                    send(ImportActivityEvent.RangeCleared.shared)
                }
            }
            HStack(spacing: 12) {
                Text(texts.selected(batch: batch)).font(.subheadline.weight(.medium)).frame(maxWidth: .infinity, alignment: .leading)
                if let selectAll = texts.selectAll(batch: batch) {
                    AppTextButton(selectAll) {
                        send(ImportActivityEvent.AllShownSelected(selected: !batch.allShownSelected))
                    }
                    .fixedSize()
                }
            }
            if texts.offersBulkActions(batch: batch) {
                VStack(alignment: .leading, spacing: 8) {
                    Text(texts.bulkHeading).font(.footnote).foregroundStyle(.secondary)
                    // Buttons, not segments: the shown duplicates can each be set differently, so none is chosen.
                    FlowRow {
                        ForEach(texts.bulkChoices, id: \.action) { choice in
                            AppChip(filled: false) {
                                send(ImportActivityEvent.ShownDuplicatesAction(action: choice.action))
                            } label: {
                                Text(texts.action(action: choice.action)).font(.subheadline)
                            }
                        }
                    }
                }
                .padding(.vertical, 4)
            }
        }
    }

    private func send(_ event: any ImportActivityEvent) {
        state.eventSink(event)
    }
}

/// The batch's month grid (feed/batch-import): a dot on each new activity's day, a diamond on a duplicate's, two taps narrowing the list.
struct BatchGridView: View {
    let state: ImportActivityState
    let batch: ImportBatch

    var body: some View {
        let calendar = BatchCalendar.shared
        if let month = calendar.month(batch: batch) {
            MonthGridView(
                title: MonthGrid.shared.title(month: month),
                cells: calendar.cells(batch: batch).elements(as: GridCell.self),
                tapped: { state.eventSink(ImportActivityEvent.DayTapped(day: $0)) },
                previous: calendar.step(batch: batch, forward: false).map { step in
                    { state.eventSink(ImportActivityEvent.MonthShown(month: step)) }
                },
                next: calendar.step(batch: batch, forward: true).map { step in
                    { state.eventSink(ImportActivityEvent.MonthShown(month: step)) }
                },
                showsDiamond: batch.duplicateCount > 0)
        }
    }
}

/// One duplicate as a decision (DESIGN.md "Decisions lead"): why it's a duplicate, this import beside what it repeats, and Ignore, Import
/// anyway or Combine as a segmented picker, or a menu at accessibility sizes, where three segments don't fit.
struct DecisionCardView: View {
    let row: ImportRow
    let batch: ImportBatch
    let enabled: Bool
    let send: (any ImportActivityEvent) -> Void

    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if let duplicate = row.duplicate {
            let texts = ImportActivityTexts.shared
            let choices = texts.duplicateChoices(info: duplicate)
            VStack(alignment: .leading, spacing: 8) {
                Text(BatchCalendar.shared.reason(info: duplicate)).font(.subheadline.weight(.semibold))
                HStack(alignment: .top, spacing: 16) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(texts.compareThis).font(.caption).foregroundStyle(.secondary)
                        Text(texts.rowTitle(row: row)).font(.subheadline)
                        Text(texts.rowDetails(row: row, units: stats.units)).font(.caption).foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(BatchCalendar.shared.repeats(info: duplicate)).font(.caption).foregroundStyle(.secondary)
                        Text(texts.duplicateWarning(info: duplicate, inFileNumber: texts.inFileNumber(batch: batch, row: row)))
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                let selection = Binding(
                    get: { duplicate.action },
                    set: { send(ImportActivityEvent.DuplicateActionChanged(index: row.index, action: $0)) })
                if typeSize.isAccessibilitySize {
                    Menu {
                        Picker(selection: selection) {
                            ForEach(choices, id: \.action) { Text(texts.action(action: $0.action)).tag($0.action) }
                        } label: {
                            EmptyView()
                        }
                    } label: {
                        Text(texts.action(action: duplicate.action))
                    }
                } else {
                    Picker(selection: selection) {
                        ForEach(choices, id: \.action) { Text(texts.action(action: $0.action)).tag($0.action) }
                    } label: {
                        EmptyView()
                    }
                    .pickerStyle(.segmented)
                }
            }
            .padding(.vertical, 4)
            .disabled(!enabled)
        }
    }
}

/// The bar under the batch: what saving will do, "13 to save · 11 new · 2 combined · 1 ignored", a save that stopped short, and Save.
struct BatchSaveBar: View {
    let state: ImportActivityState
    let batch: ImportBatch

    var body: some View {
        let texts = ImportActivityTexts.shared
        VStack(spacing: 0) {
            Divider()
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(BatchCalendar.shared.saveSummary(batch: batch)).font(.subheadline)
                    if let failure = texts.saveFailure(state: state, batch: batch) {
                        Text(failure).font(.footnote).foregroundStyle(.error)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                AppButton(texts.saveBatch(state: state, batch: batch)) {
                    state.eventSink(state.saveBatchEvent(source: CatalogText.shared))
                }
                .lineLimit(1)
                .fixedSize()
                .disabled(!state.canSaveBatch)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .background(.bar)
    }
}

/// One of a batch's activities: a tick that selects it, then its title, what it is, its file and any narrowing by its export, which
/// opens it; a duplicate says what it repeats and offers what to do with it.
struct ImportBatchRowView: View {
    let row: ImportRow
    let batch: ImportBatch
    let enabled: Bool
    let send: (any ImportActivityEvent) -> Void

    @Environment(\.stats) private var stats

    var body: some View {
        let texts = ImportActivityTexts.shared
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .top, spacing: 12) {
                Button {
                    send(ImportActivityEvent.ItemToggled(index: row.index))
                } label: {
                    SelectionMark(row.selected ? .all : .none, emptyStyle: .secondary)
                        .font(.title3)
                }
                .buttonStyle(.borderless)
                .accessibilityLabel(Text(texts.rowTitle(row: row)))
                .accessibilityAddTraits(row.selected ? .isSelected : [])
                Button {
                    send(ImportActivityEvent.ItemOpened(index: row.index))
                } label: {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(texts.rowTitle(row: row)).foregroundStyle(.primary)
                        Text(texts.rowDetails(row: row, units: stats.units)).font(.footnote).foregroundStyle(.secondary)
                        Text(verbatim: row.fileName).font(.footnote).foregroundStyle(.secondary)
                        if let narrowed = texts.narrowed(row: row) {
                            Text(narrowed).font(.footnote)
                        }
                    }
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            if let duplicate = row.duplicate {
                DuplicateWarningView(info: duplicate, inFileNumber: texts.inFileNumber(batch: batch, row: row), enabled: enabled) {
                    action in
                    send(ImportActivityEvent.DuplicateActionChanged(index: row.index, action: action))
                }
                .padding(.leading, 36)
            }
        }
        .disabled(!enabled)
    }
}

/// One of a batch's activities opened: its type and title, the only things to change here, a duplicate beside what it repeats, then its
/// page as it would publish. Done or a swipe down closes it.
struct ImportItemSheet: View {
    let state: ImportActivityState
    let item: ImportItemPreview

    @State private var title: TextFieldModel
    @Environment(\.stats) private var stats

    init(state: ImportActivityState, item: ImportItemPreview) {
        self.state = state
        self.item = item
        _title = State(initialValue: TextFieldModel(item.title))
    }

    var body: some View {
        let texts = ImportActivityTexts.shared
        let enabled = !state.saving
        let row = state.batch?.rows.elements(as: ImportRow.self).first { $0.index == item.index }
        NavigationStack {
            List {
                Section {
                    ActivityTypeRow(field: item.type, enabled: enabled)
                    AppTextField(
                        label: texts.itemTitleLabel, model: title, state: item.title, layout: .row,
                        hint: Text(texts.defaultTitle(title: item.defaultTitle))
                    )
                    .disabled(!enabled)
                }
                FormErrorSection(item.error)
                if let row, let matched = item.matched, let duplicate = row.duplicate {
                    Section {
                        ImportComparison(row: row, matched: matched, duplicate: duplicate)
                    } header: {
                        if duplicate.exactCopy { SectionHeader(Text(texts.compareExact)) }
                    }
                }
                if let preview = item.preview {
                    Section { Text(verbatim: preview.fileName).font(.headline) }
                    ImportPageSections(preview: preview, page: item.page, wide: false)
                } else if item.error == nil {
                    FormProgressSection()
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle(Text(texts.itemTitle))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        state.eventSink(ImportActivityEvent.ItemClosed.shared)
                    } label: {
                        Text(texts.itemDone)
                    }
                }
            }
        }
    }
}

/// A duplicate beside what it repeats: sport, start, length, distance and device, a column each.
struct ImportComparison: View {
    let row: ImportRow
    let matched: ExistingActivityPreview
    let duplicate: DuplicateInfo

    @Environment(\.stats) private var stats

    var body: some View {
        let texts = ImportActivityTexts.shared
        HStack(alignment: .top, spacing: 16) {
            column(texts.compareThis, texts.compareRow(row: row, units: stats.units))
            column(texts.compareOther(duplicate: duplicate), texts.compareMatched(matched: matched, units: stats.units))
        }
        .padding(.vertical, 4)
    }

    private func column(_ heading: any AppText, _ values: [any AppText]) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(heading).font(.subheadline.weight(.semibold))
            ForEach(Array(values.enumerated()), id: \.offset) { _, value in
                Text(value).font(.footnote).foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

/// The devices an import names that aren't linked to gear yet, a section each with what to do with it (and, to add it, the new item's
/// name, type, kind, mount and collections), and the offer to link the activity profile.
struct NewDevicesSections: View {
    let fields: NewDevicesFields
    let enabled: Bool

    var body: some View {
        let texts = ImportActivityTexts.shared
        let cards = fields.cards.elements(as: NewDeviceCard.self)
        if !cards.isEmpty {
            Section {
                Text(texts.newDevicesHelp).font(.footnote).foregroundStyle(.secondary)
            } header: {
                SectionHeader(Text(texts.newDevicesTitle))
            }
            ForEach(cards, id: \.id) { card in
                NewDeviceSection(card: card, fields: fields, enabled: enabled)
            }
        }
        if let offer = fields.profileOffer {
            let options = offer.options.elements(as: GearOption.self)
            // Typed apart from the row: inline, the binding and the options array outran the type checker on CI.
            let uris: [String?] = [nil] + options.map { $0.uri.value }
            let link: Binding<String?> = Binding(
                get: { offer.chosen?.value },
                set: { uri in fields.eventSink(NewDeviceEvent.LinkProfile(uri: options.first { $0.uri.value == uri }?.uri)) }
            )
            Section {
                AppPickerRow(
                    name: AppStrings.string(texts.profileLinkTitle(offer: offer)),
                    selection: link,
                    options: uris,
                    optionLabel: { uri in AppStrings.string(texts.profileLinkChoice(offer: offer, uri: uri)) }
                ) {
                    Text(texts.profileLinkTitle(offer: offer))
                }
                .disabled(!enabled)
            } footer: {
                Text(texts.profileLinkHelp)
            }
        }
    }
}

/// One new device: its name and what's known of it, Later / Add as gear / Not gear, and the new item's fields while adding it.
struct NewDeviceSection: View {
    let card: NewDeviceCard
    let fields: NewDevicesFields
    let enabled: Bool

    @State private var name: TextFieldModel

    init(card: NewDeviceCard, fields: NewDevicesFields, enabled: Bool) {
        self.card = card
        self.fields = fields
        self.enabled = enabled
        _name = State(initialValue: TextFieldModel(card.name))
    }

    var body: some View {
        let texts = ImportActivityTexts.shared
        let send = fields.eventSink
        let id = card.id
        Section {
            VStack(alignment: .leading, spacing: 2) {
                Text(texts.deviceName(card: card)).font(.headline)
                if let about = texts.deviceAbout(card: card) {
                    Text(about).font(.footnote).foregroundStyle(.secondary)
                }
            }
            Picker(selection: Binding(get: { card.decision }, set: { send(NewDeviceEvent.Decide(id: id, decision: $0)) })) {
                ForEach(texts.deviceDecisions, id: \.decision) { choice in
                    Text(texts.decision(decision: choice.decision)).tag(choice.decision)
                }
            } label: {
                Text(texts.decision(decision: card.decision))
            }
            .pickerStyle(.segmented)
            if card.decision == .Add {
                AppTextField(label: texts.deviceNameLabel, model: name, state: card.name, layout: .row)
                AppPickerRow(
                    name: AppStrings.string(texts.deviceTypeLabel),
                    selection: Binding(get: { card.type }, set: { send(NewDeviceEvent.TypeChanged(id: id, type: $0)) }),
                    options: texts.gearTypes,
                    optionLabel: { AppStrings.string(GearTexts.shared.type(type: $0)) }
                ) {
                    Text(texts.deviceTypeLabel)
                }
                let kinds = texts.gearKinds(type: card.type)
                if !kinds.isEmpty {
                    AppPickerRow(
                        name: AppStrings.string(texts.deviceKindLabel),
                        selection: Binding(get: { card.kind }, set: { send(NewDeviceEvent.KindChanged(id: id, kind: $0)) }),
                        options: [nil] + kinds.map { Optional($0) },
                        optionLabel: { kind in AppStrings.string(texts.deviceKindChoice(type: card.type, kind: kind)) }
                    ) {
                        Text(texts.deviceKindLabel)
                    }
                }
                let mounts = fields.mountOptions.elements(as: GearOption.self)
                if !mounts.isEmpty {
                    // Typed apart from the row, as the profile link's are, for the type checker.
                    let uris: [String?] = [nil] + mounts.map { $0.uri.value }
                    let mountOn: Binding<String?> = Binding(
                        get: { card.mountOn?.value },
                        set: { uri in send(NewDeviceEvent.MountOn(id: id, uri: mounts.first { $0.uri.value == uri }?.uri)) }
                    )
                    AppPickerRow(
                        name: AppStrings.string(texts.deviceMountLabel),
                        selection: mountOn,
                        options: uris,
                        optionLabel: { uri in AppStrings.string(texts.deviceMountChoice(fields: fields, uri: uri)) }
                    ) {
                        Text(texts.deviceMountLabel)
                    }
                }
                let collections = fields.collections.elements(as: GearCollectionOption.self)
                if !collections.isEmpty {
                    let chosen = Set(card.collections.elements(as: String.self))
                    VStack(alignment: .leading, spacing: 8) {
                        Text(texts.deviceCollectionsLabel).font(.footnote).foregroundStyle(.secondary)
                        FlowRow {
                            ForEach(collections, id: \.rkey) { collection in
                                let selected = chosen.contains(collection.rkey)
                                AppChip(filled: selected) {
                                    send(NewDeviceEvent.ToggleCollection(id: id, rkey: collection.rkey))
                                } label: {
                                    Text(verbatim: collection.name)
                                }
                                .accessibilityAddTraits(selected ? .isSelected : [])
                            }
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
        }
        .disabled(!enabled)
    }
}
