import IosShell
import SwiftUI
import UniformTypeIdentifiers

/// Importing activities (feed/batch-import, feed/import-duplicates), drawn from the states `ImportActivityPresenter` publishes. Files are
/// picked with the system's document picker, several at once and of any type (iOS has no type for `.fit`; the presenter checks them), and
/// reach Kotlin as sources it reads a range at a time (`IosApp.importSources`, `FilesPicked`). Then one of: the after-import panel; a
/// saved batch's result with its combine suggestions; a batch's summary, filters, rows by month and settings, with an opened row in a
/// sheet (`ImportBatchSections`); or one activity's preview (its page as it would publish, drawn with the activity page's pieces) and
/// form, with Save in the publish bar at the bottom (`SaveBar(publishes:)`: what it saves, or why it waits). Once a side pane fits
/// (`SidePane`) the preview and the form sit side by side, the bar atop the pane, as the shared screen lays them out when Expanded. Every word and condition is Kotlin's (`ImportActivityTexts`, the state's `canSave` and `saveEvent`), shared with
/// the Compose screen. Opened with `combineInto` ("Add a recording…" on the activity page) it names the activity and shows no
/// visibility choices.
struct ImportActivityView: View {
    let state: ImportActivityState

    @State private var picking = false
    /// Whether a side pane fits, once measured: a batch pushes Compare only once it knows the pane doesn't, so a wide one never
    /// pushes it on its first draw.
    @State private var wide: Bool?

    private var texts: ImportActivityTexts { ImportActivityTexts.shared }

    var body: some View {
        content
            // Compare is a page of the import (D2), pushed from its state; the stack's back sends CloseCompare. A wide batch holds it in
            // its side pane instead (D9).
            .onGeometryChange(for: Bool.self) {
                SidePane.fits($0.size)
            } action: {
                wide = $0
            }
            .navigationDestination(
                isPresented: .shown(state.compare != nil && (state.panel != .Batch || wide == false)) {
                    send(ImportActivityEvent.CloseCompare.shared)
                }
            ) {
                if let compare = state.compare {
                    DuplicateCompareView(compare: compare, send: send)
                }
            }
            .fileImporter(isPresented: $picking, allowedContentTypes: [.item], allowsMultipleSelection: true) { result in
                guard case .success(let urls) = result, !urls.isEmpty else { return }
                let sources = IosApp.shared.importSources(urls: urls.map(\.absoluteString))
                if !sources.isEmpty {
                    state.eventSink(ImportActivityEvent.FilesPicked(sources: sources))
                }
            }
            .pageTitle(Text(texts.title(addsRecording: state.addsRecording)))
    }

    /// The panel Kotlin's `ImportActivityState.panel` names.
    @ViewBuilder private var content: some View {
        if state.panel == .AfterImport, let after = state.afterImport {
            AfterImportList(after: after, send: send)
        } else if state.panel == .Saved {
            SavedImportList(state: state)
        } else if state.panel == .Batch, let batch = state.batch {
            SidePaneReader { wide in
                // Once a side pane fits the grid stands in a 400-point pane beside the list (DESIGN.md "Wide windows").
                HStack(spacing: 0) {
                    List {
                        ImportPickSections(state: state) { picking = true }
                        ImportBatchSections(state: state, batch: batch, gridInPane: wide)
                    }
                    .openPage()
                    if wide {
                        // Compare stands in the grid's place while it's open (D9).
                        if let compare = state.compare {
                            DuplicateComparePane(compare: compare, send: send).frame(width: SidePane.width)
                        } else {
                            ScrollView { BatchGridView(state: state, batch: batch).padding(16) }
                                .frame(width: SidePane.width)
                        }
                    }
                }
            }
            .safeAreaInset(edge: .bottom) { BatchSaveBar(state: state, batch: batch) }
            .sheet(
                isPresented: .shown(state.batch?.preview != nil) { send(ImportActivityEvent.ItemClosed.shared) }
            ) {
                if let item = state.batch?.preview {
                    ImportItemSheet(state: state, item: item).id(item.index)
                }
            }
        } else if state.panel == .Preview, let preview = state.preview {
            SidePaneReader { wide in
                if wide {
                    SidePaneStack(paneWidth: Self.paneWidth, paneEdge: .trailing) {
                        // The publish bar atop the side pane (DESIGN.md "Save bar"), over what saving also does.
                        VStack(spacing: 0) {
                            if state.showsSave {
                                if let descriptions = state.details?.descriptions {
                                    PhotoReminderNote(descriptions: descriptions).padding([.horizontal, .top], 16)
                                }
                                SaveBar(publishes: state, inPane: true, save: save).padding([.horizontal, .top], 16)
                            }
                            List { ImportExtraSections(state: state) }
                                .listStyle(.insetGrouped)
                        }
                        .background(Color(.systemGroupedBackground))
                    } main: {
                        List {
                            ImportPickSections(state: state) { picking = true }
                            ImportPreviewSections(state: state, preview: preview, wide: true)
                            ImportFormSections(state: state, preview: preview)
                            ImportPageSections(preview: preview, page: state.page, wide: true, kept: state.trimKept, lead: false)
                        }
                        .listStyle(.insetGrouped)
                        .formFoot(state.details?.mentions)
                        .frame(maxWidth: 900)
                    }
                } else {
                    List {
                        ImportPickSections(state: state) { picking = true }
                        ImportPreviewSections(state: state, preview: preview, wide: false)
                        ImportFormSections(state: state, preview: preview)
                        ImportExtraSections(state: state)
                        ImportPageSections(preview: preview, page: state.page, wide: false, kept: state.trimKept, lead: false)
                    }
                    .listStyle(.insetGrouped)
                    .saveBar(
                        publishes: state, shown: state.showsSave, descriptions: state.details?.descriptions,
                        mentions: state.details?.mentions,
                        save: save)
                }
            }
        } else {
            List { ImportPickSections(state: state) { picking = true } }
                .openPage()
        }
    }

    /// The side pane's width beside the preview on a wide window, as the shared page's.
    private static let paneWidth: CGFloat = 380

    private func send(_ event: any ImportActivityEvent) {
        state.eventSink(event)
    }

    /// The one file's Save, with its default title in the catalog's words.
    private func save() {
        state.eventSink(state.saveEvent(source: CatalogText.shared))
    }
}

/// Picking files, and how reading them went: the hint, Choose files, reading's progress with Cancel, a failure before anything was read,
/// a batch save under way that this screen didn't start, and each stopped import with Dismiss.
struct ImportPickSections: View {
    let state: ImportActivityState
    let pick: () -> Void

    var body: some View {
        if let shared = state.shared {
            SharedImportSection(state: state, shared: shared)
        } else {
            pickSections
        }
    }

    @ViewBuilder private var pickSections: some View {
        let texts = ImportActivityTexts.shared
        let picked = state.picked
        PageGroup(top: 16) {
            // Before anything is picked, choosing files is the screen's one act, with what it reads under it; after, Save is, so
            // choosing others steps back to outlined (DESIGN.md "Create actions").
            VStack(alignment: .leading, spacing: 8) {
                if picked {
                    AppSecondaryButton(texts.pick(picked: picked), wide: true, action: pick)
                } else {
                    AppButton(texts.pick(picked: picked), wide: true, action: pick)
                    Text(texts.hint).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            .disabled(state.reading || state.saving)
            // No hairline to the note under it, in the form's grouped list too.
            .listRowSeparator(.hidden)
            if state.reading {
                ProgressLine(Text(texts.reading(progress: state.readProgress)).font(.subheadline).foregroundStyle(.secondary), small: true)
                    .openQuiet()
                ActionRow(texts.cancel) { state.eventSink(ImportActivityEvent.CancelReading.shared) }
            }
            // Once files are read, errors are saving's, shown with the form.
            if !picked, let error = state.error {
                ErrorMessage(error, layout: .row).openQuiet()
            }
            if picked && state.originalTooLarge {
                Text(texts.originalTooLarge).font(.footnote).foregroundStyle(.secondary).listRowSeparator(.hidden)
            }
        } heading: {
            EmptyView()
        }
        if !picked {
            if let saving = state.savingImport {
                VStack(alignment: .leading, spacing: 4) {
                    Text(texts.savingTitle).font(.headline)
                    Text(texts.savingProgress(saving: saving)).font(.subheadline)
                    AppTextButton(texts.viewUploads) { state.eventSink(ImportActivityEvent.Saved.ViewUploads.shared) }.padding(.top, 4)
                }
                .insetTile()
                .openRow(top: PageRhythm.groupGap)
            }
            ForEach(state.stoppedImports.elements(as: StoppedImport.self), id: \.batchId) { stopped in
                VStack(alignment: .leading, spacing: 8) {
                    Text(texts.stopped(stopped: stopped)).font(.subheadline).fixedSize(horizontal: false, vertical: true)
                    AppTextButton(texts.stoppedDismiss) {
                        state.eventSink(ImportActivityEvent.StoppedImportDismissed(batchId: stopped.batchId))
                    }
                }
                .insetTile()
                .openRow(top: PageRhythm.groupGap)
            }
        }
    }
}

/// Another app's shared workout being brought in, in place of picking files (feed/formy-adoption): the app it came from, what bringing
/// it in does, why it holds only its summary when it does, and reading it or why it couldn't be read, with Retry.
struct SharedImportSection: View {
    let state: ImportActivityState
    let shared: SharedImport

    var body: some View {
        let texts = ImportActivityTexts.shared
        PageGroup(top: 16) {
            VStack(alignment: .leading, spacing: 4) {
                Text(texts.sharedFrom(shared: shared)).font(.headline)
                Text(texts.sharedExplained).font(.subheadline)
            }
            .openQuiet()
            if let note = shared.note {
                Text(texts.sharedNote(note: note)).font(.footnote).foregroundStyle(.secondary).openQuiet()
            }
            if shared.loading {
                ProgressLine(Text(texts.sharedReading).font(.subheadline).foregroundStyle(.secondary), small: true).openQuiet()
            }
            // Once it's read, errors are saving's, shown with the form.
            if state.preview == nil, let error = state.error {
                ErrorMessage(error, layout: .row) { state.eventSink(ImportActivityEvent.RetryShared.shared) }.openQuiet()
            }
        } heading: {
            EmptyView()
        }
    }
}

/// One activity read from a file: its name and time zone, the duplicate search and what to do with a duplicate, the activity a recording
/// is added to, then what its page will show.
struct ImportPreviewSections: View {
    let state: ImportActivityState
    let preview: ImportPreview
    let wide: Bool
    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ImportActivityTexts.shared
        let enabled = !state.saving
        // Where it comes from: the file, its device and its start (ui/card-pages, Importing a file).
        Section {
            StripLabel(Text(texts.fromTitle), summary: Text(texts.fromLine(preview: preview, shared: state.shared)))
            if let start = state.page?.start {
                Text(verbatim: FigureValueText.string(start.value, units: stats.units, clock: clock)).font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        Section {
            if let clock = preview.clock {
                TimeZoneRows(notice: texts.zoneNotice(clock: clock, fileName: nil), clock: clock, enabled: enabled) { id in
                    state.eventSink(ImportActivityEvent.TimeZoneChanged(id: id))
                }
            }
        }
        DuplicateBannerSection(banner: texts.duplicateBanner(state: state), check: state.duplicateCheck) {
            state.eventSink(ImportActivityEvent.RetryDuplicateCheck.shared)
        }
        if let duplicate = preview.duplicate {
            Section {
                DuplicateWarningView(
                    info: duplicate, inFileNumber: nil, enabled: enabled,
                    onCompare: { state.eventSink(ImportActivityEvent.OpenCompare(index: 0)) }
                ) { action in
                    state.eventSink(ImportActivityEvent.DuplicateActionChanged(index: 0, action: action))
                }
            }
        }
        if let target = state.addingTo {
            Section {
                Text(texts.addingTo(target: target)).font(.subheadline)
                if state.tooFarFromTarget {
                    ErrorMessage(texts.tooFar, layout: .row, font: .footnote)
                }
                CompareStrip(target: target) { state.eventSink(ImportActivityEvent.OpenCompare(index: 0)) }
            }
        }
        if let trim = state.trim {
            Section {
                AppListRow(Text(.trimOffer), summary: trim.summary(units: stats.units).map { Text($0) }, icon: .trim) {
                    state.eventSink(ImportActivityEvent.Trim.shared)
                }
                .disabled(!enabled)
            }
        }
    }
}

/// What the activity's page will show once saved, read-only, with the activity page's own pieces: its start, hero, map, avg/max table
/// (beside the form only, as the shared screen shows it from 600dp), training load, cards and stats; a spinner until it's built.
struct ImportPageSections: View {
    let preview: ImportPreview
    let page: ActivityPageContent?
    let wide: Bool
    /// The kept part of a trim chosen before saving, which the map draws over the cut (feed/activity-trim).
    var kept: String?
    /// Whether it leads with the start, the hero figures and the map; false under the shared form, which shows them itself.
    var lead = true

    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        let texts = ImportActivityTexts.shared
        if let page {
            if lead {
                if let start = page.start {
                    Section {
                        HStack(spacing: 8) {
                            Text(verbatim: FigureValueText.string(start.value, units: stats.units, clock: clock)).font(.footnote)
                                .foregroundStyle(.secondary)
                            MarkBadge(mark: start.mark)
                        }
                    }
                }
                let hero = page.hero.elements(as: Figure.self)
                if !hero.isEmpty {
                    Section { HeroFigures(figures: hero).padding(.vertical, 4) }
                }
            }
            let map = lead ? texts.routeMap(preview: preview, kept: kept) : nil
            let lock = texts.mapLock(page: page)
            let picture = lead && map == nil ? page.picture(units: stats.units) : nil
            if map != nil || lock != nil || picture != nil {
                Section {
                    if let map { RouteMapView(map: map, cut: kept != nil).listRowInsets(EdgeInsets()) }
                    if let picture { EffortPictureView(picture: picture, height: 120).padding(.vertical, 4) }
                    if let lock {
                        LockLabel(Text(lock), spoken: texts.mapLockDescription(page: page).map { Text($0) } ?? Text(lock))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            if wide {
                AvgMaxSection(content: page)
            }
            TrainingLoadSection(figures: page.trainingLoad.elements(as: Figure.self))
            if let charts = page.charts {
                ForEach(Array(page.cards.elements(as: MetricCard.self).enumerated()), id: \.offset) { _, card in
                    MetricCardSection(card: card, charts: charts, missingZones: false, caption: nil, setThresholds: {})
                }
            }
            StatsSections(groups: page.stats.elements(as: StatsGroup.self)) { _ in }
        } else {
            FormProgressSection()
        }
    }
}

/// One activity's form (ui/card-pages): a failed save, then the shared activity form, its map over the hero figures, Photos, and the
/// sport, title and description, gear and who sees it strips (who sees it left out for a recording added to an activity, which takes
/// that activity's); the title alone while the file has no details.
struct ImportFormSections: View {
    let state: ImportActivityState
    let preview: ImportPreview
    @Environment(\.stats) private var stats

    var body: some View {
        let texts = ImportActivityTexts.shared
        let enabled = !state.saving
        FormFailureSection(state.error, notice: state.signInAgainNotice) { state.eventSink(ImportActivityEvent.SignInAgain.shared) }
        let hint = state.defaultTitle.map { texts.defaultTitle(title: $0) }
        if let details = state.details {
            ActivityFormSections(
                title: state.title, titleHint: hint, details: details,
                sport: ActivityFormSport(summary: LabelText.shared.activityType(type: state.type.selected), type: state.type.selected) {
                    ActivityTypeRow(field: state.type, enabled: enabled)
                },
                gear: state.gear, visibility: state.addsRecording ? nil : state.visibility, enabled: enabled
            ) {
                if let map = texts.routeMap(preview: preview, kept: state.trimKept) {
                    RouteMapView(map: map, cut: state.trimKept != nil).listRowInsets(EdgeInsets())
                } else if let picture = state.page?.picture(units: stats.units) {
                    EffortPictureView(picture: picture, height: 120).padding(.vertical, 4)
                }
                if let hero = state.page?.hero.elements(as: Figure.self), !hero.isEmpty {
                    HeroFigures(figures: hero).padding(.vertical, 4)
                }
            } more: {
                EmptyView()
            }
        } else {
            Section { ActivityTypeRow(field: state.type, enabled: enabled) }
            ImportTitleSection(title: state.title, hint: hint, enabled: enabled)
        }
        if state.saving {
            FormProgressSection()
        }
    }
}

/// What saving also does beyond the form: threshold changes, gear the sensors matched twice, and the new devices.
struct ImportExtraSections: View {
    let state: ImportActivityState

    var body: some View {
        let texts = ImportActivityTexts.shared
        let enabled = !state.saving
        let changes = state.thresholdChanges.elements(as: ThresholdChange.self)
        if !changes.isEmpty {
            Section {
                ForEach(Array(changes.enumerated()), id: \.offset) { _, change in
                    Text(texts.thresholdChange(change: change)).font(.subheadline)
                }
            } header: {
                SectionHeader(Text(texts.thresholdsHeading))
            }
        }
        if let gear = state.gear, !gear.conflicts.elements(as: GearConflict.self).isEmpty {
            Section { GearConflictRows(gear: gear) }
        }
        NewDevicesSections(fields: state.newDevices, enabled: enabled)
    }
}

/// The title alone, for an activity with no details form.
struct ImportTitleSection: View {
    @State private var model: TextFieldModel
    private let title: KotlinTextFieldState
    private let hint: (any AppText)?
    private let enabled: Bool

    init(title: KotlinTextFieldState, hint: (any AppText)?, enabled: Bool) {
        self.title = title
        self.hint = hint
        self.enabled = enabled
        _model = State(initialValue: TextFieldModel(title))
    }

    var body: some View {
        Section {
            AppTextField(label: .fieldTitle, model: model, state: title, layout: .row, hint: hint.map { Text($0) })
                .disabled(!enabled)
        }
    }
}

/// The sensors that matched more than one item of a type, a red footnote each (`ImportActivityTexts.gearConflict`).
struct GearConflictRows: View {
    let gear: GearField

    var body: some View {
        ForEach(Array(gear.conflicts.elements(as: GearConflict.self).enumerated()), id: \.offset) { _, conflict in
            ErrorMessage(ImportActivityTexts.shared.gearConflict(conflict: conflict), layout: .row, font: .footnote)
        }
    }
}

/// The duplicate search's progress, its failure with Retry, or (for a batch) how many duplicates it found; nothing when there's nothing
/// to say.
struct DuplicateBannerSection: View {
    let banner: (any AppText)?
    let check: DuplicateCheck
    let retry: () -> Void

    var body: some View {
        if let banner {
            PageGroup {
                Text(banner).font(.subheadline).openQuiet()
                if ImportActivityTexts.shared.offersRetry(check: check) {
                    ActionRow(ImportActivityTexts.shared.retry, action: retry)
                }
            } heading: {
                EmptyView()
            }
        }
    }
}

/// Why an activity looks like a duplicate, what to do with it as segments (Combine left out while the logged activity uploads), and
/// what the chosen action does.
struct DuplicateWarningView: View {
    let info: DuplicateInfo
    let inFileNumber: Int32?
    let enabled: Bool
    /// Opens Compare (feed/duplicate-compare), as a link trailing the reason.
    var onCompare: (() -> Void)?
    let onAction: (DuplicateAction) -> Void

    var body: some View {
        let texts = ImportActivityTexts.shared
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                // A status, not a failure (The Status Is Ink Rule): secondary after an icon.
                Label {
                    Text(texts.duplicateWarning(info: info, inFileNumber: inFileNumber ?? info.inBatchIndex.map { $0 + 1 }))
                } icon: {
                    Image(.info)
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
                if let onCompare {
                    Spacer()
                    CompareLink(action: onCompare).disabled(!enabled)
                }
            }
            DuplicateActionPicker(info: info, onAction: onAction).disabled(!enabled)
            if let explained = texts.duplicateExplained(info: info) {
                Text(explained).font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.vertical, 4)
    }
}

/// What to do with a duplicate (`ImportActivityTexts.duplicateChoices`) as segments, or, at accessibility sizes where the segments
/// would crush their words, as a menu naming the chosen action.
struct DuplicateActionPicker: View {
    let info: DuplicateInfo
    let onAction: (DuplicateAction) -> Void

    var body: some View {
        let texts = ImportActivityTexts.shared
        let selection = Binding(get: { info.action }, set: { onAction($0) })
        Picker(selection: selection) {
            choices
        } label: {
            Text(texts.action(action: info.action))
        }
        .segmentedChoice()
    }

    private var choices: some View {
        let texts = ImportActivityTexts.shared
        return ForEach(texts.duplicateChoices(info: info), id: \.action) { choice in
            Text(texts.action(action: choice.action)).tag(choice.action)
        }
    }
}

/// A zone-less file's notice, and its time zone as a row that opens a searchable list of zones.
struct TimeZoneRows: View {
    let notice: any AppText
    let clock: ImportClock
    let enabled: Bool
    let onPick: (String) -> Void

    var body: some View {
        let texts = ImportActivityTexts.shared
        Text(notice).font(.footnote).foregroundStyle(.secondary)
        TimeZoneRow(
            value: texts.zone(zone: clock.zone), chosen: clock.zone.id, zones: { texts.zones(clock: clock, query: $0) }, enabled: enabled,
            onPick: onPick)
    }
}

/// A time zone as a row that opens a searchable list of zones: `value` is what it reads, `chosen` the zone checked in the list, if one is.
struct TimeZoneRow: View {
    let value: any AppText
    let chosen: String?
    let zones: (String) -> [TimeZoneOption]
    let enabled: Bool
    let onPick: (String) -> Void

    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var choosing = false

    var body: some View {
        Group {
            if typeSize.isAccessibilitySize {
                // The zone under its label, since beside it an offset would break inside.
                AppListRow(opens: { choosing = true }) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(TimeZoneTexts.shared.label)
                        Text(value).foregroundStyle(.secondary)
                    }
                }
            } else {
                AppListRow(Text(TimeZoneTexts.shared.label), summary: Text(value), opens: { choosing = true })
            }
        }
        .disabled(!enabled)
        .sheet(isPresented: $choosing) {
            TimeZoneSheet(chosen: chosen, zones: zones, onPick: onPick)
        }
    }
}

/// Every zone to pick one from, found by part of its city or its offset (`TimeZoneTexts.find`, the shared rule), the chosen one checked.
/// Picking closes the sheet.
struct TimeZoneSheet: View {
    let chosen: String?
    let zones: (String) -> [TimeZoneOption]
    let onPick: (String) -> Void

    @State private var query: String
    @Environment(\.dismiss) private var dismiss

    init(chosen: String?, zones: @escaping (String) -> [TimeZoneOption], query: String = "", onPick: @escaping (String) -> Void) {
        self.chosen = chosen
        self.zones = zones
        self.onPick = onPick
        _query = State(initialValue: query)
    }

    var body: some View {
        let texts = TimeZoneTexts.shared
        NavigationStack {
            List(zones(query), id: \.id) { zone in
                AppCheckRow(checked: zone.id == chosen) {
                    onPick(zone.id)
                    dismiss()
                } label: {
                    Text(texts.option(zone: zone)).foregroundStyle(.primary)
                }
            }
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always))
            .navigationTitle(Text(texts.label))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) { Button(.actionCancel) { dismiss() } }
            }
        }
    }
}

/// The import is saved: that its links weren't, and the offer to add the new gear to earlier imports with its progress, before leaving.
struct AfterImportList: View {
    let after: AfterImport
    let send: (any ImportActivityEvent) -> Void

    var body: some View {
        let texts = ImportActivityTexts.shared
        List {
            OpenGroup(top: 16) {
                if after.linksNotSaved {
                    ErrorMessage(texts.afterLinksNotSaved, layout: .row).font(.subheadline).openQuiet()
                }
                if let past = after.pastImports {
                    Text(texts.pastOffer(past: past)).font(.subheadline).openQuiet()
                    if past.applying {
                        ProgressLine(Text(texts.pastProgress(past: past)).font(.footnote).foregroundStyle(.secondary), small: true)
                            .openQuiet()
                    } else {
                        ActionRow(texts.pastApply) { send(ImportActivityEvent.After.ApplyToPast.shared) }
                        ActionRow(texts.pastSkip) { send(ImportActivityEvent.After.Done.shared) }
                    }
                } else {
                    ActionRow(texts.afterDone) { send(ImportActivityEvent.After.Done.shared) }
                }
            } heading: {
                SectionHeader(Text(texts.afterTitle))
            }
        }
        .openPage()
    }
}

/// A batch just saved: how many were saved and skipped and how they upload, then the activities that likely belong with ones already
/// logged, each opening its page to combine it, View uploads and Done.
struct SavedImportList: View {
    let state: ImportActivityState

    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ImportActivityTexts.shared
        let suggestions = state.savedSuggestions?.elements(as: SavedSuggestion.self) ?? []
        List {
            if let result = state.batchSaved {
                OpenGroup(top: 16) {
                    Text(texts.batchSaved(result: result, mobile: true)).font(.subheadline)
                } heading: {
                    SectionHeader(Text(texts.batchSavedTitle))
                }
            }
            if !suggestions.isEmpty {
                PageGroup(top: PageRhythm.top(first: state.batchSaved == nil, titled: true)) {
                    ForEach(suggestions, id: \.uri.value) { suggestion in
                        VStack(alignment: .leading, spacing: 6) {
                            Text(texts.suggestionCue(suggestion: suggestion)).font(.subheadline.weight(.semibold))
                            clock.text(texts.suggestionRow(suggestion: suggestion, now: clock.now, zone: clock.kotlinZone)).font(
                                .subheadline)
                            AppSecondaryButton(texts.suggestionCombine, small: true) {
                                send(ImportActivityEvent.Saved.Open(uri: suggestion.uri))
                            }
                        }
                        .padding(.vertical, 4)
                    }
                } heading: {
                    SectionHeader(Text(texts.suggestionsTitle))
                } footer: {
                    Text(texts.suggestionsExplained)
                }
            }
            OpenGroup {
                if state.batchSaved != nil {
                    ActionRow(texts.viewUploads) { send(ImportActivityEvent.Saved.ViewUploads.shared) }
                }
                ActionRow(Text(texts.savedDone).fontWeight(.semibold)) { send(ImportActivityEvent.Saved.Done.shared) }
            }
        }
        .openPage()
    }

    private func send(_ event: any ImportActivityEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Import") {
        SamplePages(Samples.importActivity) { state in NavigationStack { ImportActivityView(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Import, beyond these") {
        SamplePages(Samples.importActivityVariants) { state in NavigationStack { ImportActivityView(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
