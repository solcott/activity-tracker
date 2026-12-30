import SwiftUI

/// A recorded swim's lengths as a strip of the form (feed/length-editor; the shared `ActivityFormLengthsStrip`): "62 × 25 m · 2 to check"
/// on its line, opening to the pools, what looks miscounted with the button that puts each right, a row opening every length
/// (`LengthsSheetView`), what they come to, and what was recorded once it's corrected. Lengths that couldn't be loaded leave a line saying
/// so, which opens nothing. What each says is Kotlin's (`LengthsTexts`, `LengthCheck`).
struct ActivityFormLengthsStrip: View {
    let field: LengthsField
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        let texts = LengthsTexts.shared
        let label = StripLabel(Text(texts.title), summary: Text(texts.summary(field: field)))
        if field.unreadable {
            label.accessibilityElement(children: .combine)
        } else {
            DisclosureGroup(isExpanded: $isOpen) {
                Group {
                    PoolChoiceRows(field: field.pool, named: true)
                    checks
                    AppListRow(opens: { send(LengthsEvent.OpenSheet.shared) }) {
                        StripLabel(Text(texts.all(field: field)), summary: Text(texts.allSummary))
                    }
                    if let sum = PoolTexts.shared.sum(field: field.pool) {
                        Text(sum).font(.footnote).foregroundStyle(.secondary)
                    }
                    if let recorded = texts.recorded(field: field) {
                        RecordedRow(recorded: Text(recorded), spoken: texts.restoreSpoken) { send(LengthsEvent.Restore.shared) }
                    }
                }
                .disabled(!enabled)
            } label: {
                // The sheet is the label's, the one row that is always there (see `ActivityFormTicksStrip`).
                label.sheet(isPresented: .shown(field.sheet != nil) { send(LengthsEvent.Cancel.shared) }) {
                    if let sheet = field.sheet { LengthsSheetView(sheet: sheet, send: send) }
                }
            }
        }
    }

    @ViewBuilder private var checks: some View {
        let checks = field.shownChecks.elements(as: LengthCheck.self)
        if !checks.isEmpty {
            Text(LengthsTexts.shared.checkThese).font(.footnote).foregroundStyle(.secondary).accessibilityAddTraits(.isHeader)
            ForEach(checks, id: \.index) { check in
                LengthCheckRow(check: check) { send(check.event) }
            }
        }
    }

    private func send(_ event: any LengthsEvent) {
        field.eventSink(event)
    }
}

/// A place that looks miscounted, why, and the button that puts it right: beside them, or under them at an accessibility size.
private struct LengthCheckRow: View {
    let check: LengthCheck
    let fix: () -> Void
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 4) {
                words
                button
            }
        } else {
            HStack(spacing: 12) {
                words.frame(maxWidth: .infinity, alignment: .leading)
                button
            }
        }
    }

    private var words: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(check.title).monospacedDigit()
            Text(check.reason).font(.footnote).foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .combine)
    }

    private var button: some View {
        Button(action: fix) {
            // A finger's height to tap, without making the row taller.
            Text(check.action).padding(.vertical, 11).contentShape(Rectangle())
        }
        .padding(.vertical, -11)
        .buttonStyle(.borderless)
        .accessibilityLabel(Text(check.spokenAction))
    }
}

/// Every length and rest of the swim (feed/length-editor; the shared `LengthsSheetContent`), committing from its bar: Cancel, Lengths,
/// Done. A tap opens a length to what can be done to it, and a swipe removes it; Select several puts the list in the system's edit mode,
/// where a drag down the circles selects many, to change their stroke from the bottom bar. A drag down doesn't close it, since that would
/// drop what was changed: Cancel does.
struct LengthsSheetView: View {
    let sheet: LengthsSheet
    let send: (any LengthsEvent) -> Void

    var body: some View {
        let texts = LengthsTexts.shared
        let lines = sheet.rows.elements(as: LengthLine.self)
        NavigationStack {
            List(selection: selection(lines)) {
                Section {
                    ForEach(lines, id: \.index) { line in
                        LengthLineRow(line: line, sheet: sheet, send: send)
                            .selectionDisabled(line.number == nil)
                            .swipeActions(edge: .trailing) {
                                if !sheet.selecting { swipe(line) }
                            }
                    }
                } header: {
                    if let sum = PoolTexts.shared.sum(field: sheet.pool) {
                        Text(sum).font(.subheadline).textCase(nil)
                    }
                } footer: {
                    Text(texts.splitNote)
                }
            }
            .environment(\.editMode, .constant(sheet.selecting ? .active : .inactive))
            .navigationTitle(Text(texts.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(LengthsEvent.Cancel.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(.actionDone) { send(LengthsEvent.Confirm.shared) }
                }
                ToolbarItemGroup(placement: .bottomBar) {
                    Button {
                        withAnimation { send(LengthsEvent.SelectSeveral(on: !sheet.selecting)) }
                    } label: {
                        Text(sheet.selecting ? texts.stopSelecting : texts.selectSeveral)
                    }
                    if sheet.selecting {
                        Spacer()
                        StrokeMenu(sheet: sheet, label: Text(texts.changeStroke), send: send)
                            .accessibilityValue(Text(sheet.selectedText))
                    }
                }
            }
        }
        .interactiveDismissDisabled()
    }

    @ViewBuilder private func swipe(_ line: LengthLine) -> some View {
        let actions = line.actions.elements(as: LengthAction.self)
        if let action = actions.first(where: { $0.removes || line.removed }) {
            // Not a destructive role: the row stays, as a rest or a length again.
            Button {
                send(action.event)
            } label: {
                Text(action.name)
            }
            .tint(line.removed ? .accentColor : .red)
        }
    }

    /// The lengths selected in edit mode; what the list adds or takes off is sent for each.
    private func selection(_ lines: [LengthLine]) -> Binding<Set<Int32>> {
        let selected = Set(lines.filter(\.selected).map(\.index))
        return Binding(
            get: { selected },
            set: { chosen in
                guard sheet.selecting else { return }
                for index in LengthSelection.changed(from: selected, to: chosen) {
                    send(LengthsEvent.Select(index: index, extend: false))
                }
            })
    }
}

/// Which lengths the list's selection adds or takes off, in their order.
enum LengthSelection {
    static func changed(from selected: Set<Int32>, to chosen: Set<Int32>) -> [Int32] {
        selected.symmetricDifference(chosen).sorted()
    }
}

/// The strokes to give the opened length or those selected; off while none are.
private struct StrokeMenu: View {
    let sheet: LengthsSheet
    let label: Text
    let send: (any LengthsEvent) -> Void

    var body: some View {
        let strokes = sheet.strokes.elements(as: StrokeChoice.self)
        let chosen = strokes.firstIndex(where: \.selected)
        Menu {
            Picker(selection: Binding(get: { chosen }, set: { if let index = $0 { send(strokes[index].pick) } })) {
                ForEach(strokes.indices, id: \.self) { index in
                    Text(strokes[index].name).tag(Int?.some(index))
                }
            } label: {
                EmptyView()
            }
            .pickerStyle(.inline)
        } label: {
            label
        }
        .disabled(strokes.isEmpty)
    }
}

/// A length's row: its number, its stroke with what's noted under it, its time and strokes; opened, the buttons for what can be done to it.
/// One element for VoiceOver, with those as its actions. A rest the watch recorded only reads.
private struct LengthLineRow: View {
    let line: LengthLine
    let sheet: LengthsSheet
    let send: (any LengthsEvent) -> Void
    @ScaledMetric private var number: CGFloat = 34
    @ScaledMetric private var strokes: CGFloat = 28
    /// What edit mode's circle moves a length in by, which a rest, with no circle, isn't.
    @ScaledMetric(relativeTo: .largeTitle) private var circle: CGFloat = 40
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let actions = line.actions.elements(as: LengthAction.self)
        VStack(alignment: .leading, spacing: 12) {
            if line.opens && !sheet.selecting {
                Button {
                    withAnimation { send(LengthsEvent.Toggle(index: line.index)) }
                } label: {
                    read.contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(line.spoken))
                .accessibilityAddTraits(line.opened ? [.isButton, .isSelected] : .isButton)
                .accessibilityAction { send(LengthsEvent.Toggle(index: line.index)) }
                .accessibilityActions {
                    ForEach(actions.indices, id: \.self) { index in
                        Button {
                            send(actions[index].event)
                        } label: {
                            Text(actions[index].name)
                        }
                    }
                }
                if line.opened { buttons(actions) }
            } else {
                read
                    .padding(.leading, sheet.selecting && line.number == nil ? circle : 0)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(line.spoken))
            }
        }
    }

    @ViewBuilder private var read: some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 12) {
                    if line.number != nil { Text(line.numberText).foregroundStyle(.secondary) }
                    name
                }
                HStack(spacing: 16) {
                    time
                    if let count = line.strokesText { Text(count).foregroundStyle(.secondary) }
                }
            }
            .monospacedDigit()
            .frame(maxWidth: .infinity, alignment: .leading)
        } else {
            HStack(spacing: 12) {
                Text(line.numberText).foregroundStyle(.secondary).frame(width: number, alignment: .leading)
                name.frame(maxWidth: .infinity, alignment: .leading)
                time
                // Its column stays where a rest has no strokes.
                Group {
                    if let count = line.strokesText { Text(count) } else { Color.clear.frame(height: 1) }
                }
                .foregroundStyle(.secondary).frame(width: strokes, alignment: .trailing)
            }
            .monospacedDigit()
        }
    }

    private var time: some View {
        Text(line.time).foregroundStyle(line.number == nil ? .secondary : .primary)
    }

    private var name: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(line.name).foregroundStyle(line.number == nil ? .secondary : .primary)
            if let note = line.note { Text(note).font(.footnote).foregroundStyle(.secondary) }
        }
    }

    private func buttons(_ actions: [LengthAction]) -> some View {
        FlowRow(spacing: 20, lineSpacing: 0) {
            ForEach(actions.indices, id: \.self) { index in
                Button(role: actions[index].removes ? .destructive : nil) {
                    send(actions[index].event)
                } label: {
                    Text(actions[index].name).frame(minHeight: 44).contentShape(Rectangle())
                }
            }
            if line.number != nil {
                StrokeMenu(sheet: sheet, label: Text(LengthsTexts.shared.changeStroke), send: send).frame(minHeight: 44)
            }
        }
        // Each its own button, not the whole row's.
        .buttonStyle(.borderless)
    }
}

#if DEBUG
    #Preview("Lengths strip") {
        if let field = Samples.lengthsStrips["toCheck"] {
            Form { ActivityFormLengthsStrip(field: field, isOpen: .constant(true)) }
        }
    }

    #Preview("Every length") {
        if let sheet = Samples.lengthsSheets["opened"] { LengthsSheetView(sheet: sheet) { _ in } }
    }
#endif
