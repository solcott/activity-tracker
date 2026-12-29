import SwiftUI

/// Trimming an activity's start or end (feed/activity-trim), an open page (`openPage`) over the states `TrimPresenter` publishes, in the shared
/// screen's order: the native map with the cut dashed and the kept part over it (`TrimEditor.routeMap`), the totals before and after in a
/// tile over its foot; the Time | Distance choice, the profile with the cut parts shaded (`TrimTexts.profile`) over a two-thumb slider
/// whose thumbs read as "Trim start" and "Trim end"; the two ends side by side (a tap on a readout opens its exact value); the suggestion
/// with Apply; the totals and the efforts it removes. Trim (Done for an unsaved activity) is in `SaveBar` at the bottom, beside what the
/// cut removes; a saved activity's asks first. Every word is Kotlin's, shared with the Compose screen.
struct TrimActivityView: View {
    let state: TrimState
    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadTrim, retry: { send(TrimEvent.Retry.shared) }) {
            if state.notSent {
                EmptyMessage(.trimNotSent, fillsPage: true)
            } else if let editor = state.editor {
                TrimForm(state: state, editor: editor)
                    .safeAreaInset(edge: .bottom, spacing: 0) {
                        SaveBar(
                            title: Text(TrimTexts.shared.cutSummary(editor: editor, units: stats.units)), line: nil,
                            saveLabel: state.saveLabel, enabled: state.canSave
                        ) {
                            send(TrimEvent.Save.shared)
                        }
                    }
            }
        }
        .pageTitle(Text(.trimTitle))
        .alert(Text(.trimConfirmTitle), isPresented: confirming) {
            Button(role: .destructive) {
                send(TrimEvent.Confirm.shared)
            } label: {
                Text(.trimSave)
            }
            Button(role: .cancel) {
                send(TrimEvent.CancelConfirm.shared)
            } label: {
                Text(.actionCancel)
            }
        } message: {
            if let editor = state.editor { Text(TrimTexts.shared.confirm(editor: editor)) }
        }
        .sheet(isPresented: exactOpen) {
            if let exact = state.exact, let editor = state.editor {
                TrimExactSheet(exact: exact, editor: editor, send: send)
            }
        }
    }

    private var confirming: Binding<Bool> {
        .shown(state.confirming) { send(TrimEvent.CancelConfirm.shared) }
    }

    private var exactOpen: Binding<Bool> {
        .shown(state.exact != nil) { send(TrimEvent.CancelExact.shared) }
    }

    private func send(_ event: any TrimEvent) {
        state.eventSink(event)
    }
}

/// The trim's page: the map, the profile and handles with the readouts, the suggestion, the totals and the notes.
private struct TrimForm: View {
    let state: TrimState
    let editor: TrimEditor
    @Environment(\.stats) private var stats
    /// The share of full speed a slowed handle follows at, while one does.
    @State private var scrub: Double?
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = TrimTexts.shared
        let units = stats.units
        List {
            FormErrorSection(state.error)
            if let map = editor.routeMap {
                RouteMapView(map: map, cut: editor.kept != nil)
                    .overlay(alignment: .bottomLeading) {
                        Text(texts.beforeAfter(editor: editor, units: units))
                            .font(.subheadline.weight(.medium))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                            .padding(12)
                    }
                    .openRow(picture: true)
            }
            // One control, so nothing splits its parts.
            Group {
                Picker(selection: byDistance) {
                    Text(.trimModeTime).tag(false)
                    Text(.trimModeDistance).tag(true)
                } label: {
                    EmptyView()
                }
                .segmentedChoice()
                .disabled(!editor.offersDistance)
                .openRow(top: 16)
                if !editor.offersDistance {
                    Text(.trimDistanceUnavailable).font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
                        .openRow(top: 8)
                }
                if let chart = texts.profile(editor: editor, units: units) {
                    LineChartView(chart: chart, interactive: false).chartPanel().openRow(top: 12)
                }
                RangeSlider(
                    lower: Double(editor.from), upper: Double(editor.to), bounds: 0...Double(max(editor.elapsed, 1)),
                    lowerLabel: Text(.trimStartHandle), upperLabel: Text(.trimEndHandle),
                    value: { value in
                        Text(texts.handleValue(editor: editor, start: abs(value - Double(editor.from)) < 0.5, units: units))
                    },
                    precision: { texts.scrubFactor(offset: Double($0)) },
                    onPrecision: { scrub = $0 }
                ) { from, to in
                    state.eventSink(TrimEvent.Moved(from: Int32(from.rounded()), to: Int32(to.rounded())))
                }
                .frame(height: 44)
                // In by the panel's padding, so the slider keeps its place under the profile.
                .padding(.horizontal, ChartPanelStyle.padding)
                .disabled(state.saving)
                .openRow(top: 8)
                // One line either way, so the page never moves while the handle slows: the hint, or how fast the handle follows.
                Group {
                    if let share = scrub, let speed = texts.scrubLabel(factor: share) {
                        Text(speed).foregroundStyle(Color.accentColor)
                    } else {
                        Text(.trimScrubHint).foregroundStyle(.secondary)
                    }
                }
                .font(.footnote)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .frame(maxWidth: .infinity)
                .openRow(top: 4)
                if editor.changed {
                    AppTextButton(.trimReset) { state.eventSink(TrimEvent.Reset.shared) }.openRow(top: 12)
                }
            }
            // The two ends side by side, each at its own edge as its handle is.
            HStack(alignment: .top, spacing: 12) {
                TrimEnd(editor: editor, start: true, send: state.eventSink)
                    .frame(maxWidth: .infinity, alignment: .leading)
                TrimEnd(editor: editor, start: false, send: state.eventSink)
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
            .disabled(state.saving)
            .openRow(top: 16)
            if let suggestion = editor.suggestion, let text = texts.suggestion(suggestion: suggestion, units: units) {
                // An info banner over the work it is about (DESIGN.md "Banners"), its one action trailing.
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Image(AppIcon.info).foregroundStyle(.tint)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(.trimSuggestTitle).font(.subheadline.weight(.semibold))
                        Text(text).font(.subheadline)
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if editor.suggestionApplied {
                        AppTextButton(.trimSuggestUndo) { state.eventSink(TrimEvent.Reset.shared) }
                    } else {
                        AppTextButton(.trimSuggestApply) { state.eventSink(TrimEvent.ApplySuggestion.shared) }
                    }
                }
                .padding(12)
                .background(Color.accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .openRow(top: PageRhythm.groupGap)
            }
            OpenGroup(top: 12) {
                ForEach(Array(texts.totals(editor: editor, units: units).enumerated()), id: \.offset) { _, row in
                    LabeledContent {
                        // Under its label at accessibility sizes, so from the label's edge.
                        VStack(alignment: typeSize.isAccessibilitySize ? .leading : .trailing) {
                            Text(row.value).font(.headline)
                            if let was = row.was { Text(was).font(.footnote).foregroundStyle(.secondary) }
                        }
                    } label: {
                        Text(row.label)
                    }
                }
            }
            ForEach(Array(texts.effortNotes(editor: editor).enumerated()), id: \.offset) { _, note in
                ErrorMessage(note, layout: .row, font: .footnote).openRow(top: 8)
            }
            Color.clear.frame(height: 16).openRow().accessibilityHidden(true)
        }
        .openPage()
    }

    private var byDistance: Binding<Bool> {
        Binding(get: { editor.byDistance }, set: { state.eventSink(TrimEvent.ModeChanged(byDistance: $0)) })
    }
}

/// One end: its readout, which opens its exact value, over the buttons that nudge it earlier or later; holding one repeats it, and the
/// steps grow the longer it is held (`TrimTexts.nudgeSeconds`).
private struct TrimEnd: View {
    let editor: TrimEditor
    let start: Bool
    let send: (any TrimEvent) -> Void
    @Environment(\.stats) private var stats

    var body: some View {
        VStack(alignment: start ? .leading : .trailing, spacing: 4) {
            TrimReadout(editor: editor, start: start) { send(TrimEvent.EditExact(start: start, units: stats.units)) }
            HStack(spacing: 16) {
                ForEach([false, true], id: \.self) { later in
                    AppRepeatIconButton(
                        later ? .chevron : .chevronBack, label: TrimTexts.shared.nudgeLabel(start: start, later: later)
                    ) { count in
                        send(TrimEvent.Nudge(start: start, later: later, repeat: count, units: stats.units))
                    }
                    .font(.title3)
                }
            }
        }
    }
}

/// One end's readout: where it lands, its clock time and what it cuts, opening its exact value.
private struct TrimReadout: View {
    let editor: TrimEditor
    let start: Bool
    let open: () -> Void
    @Environment(\.stats) private var stats

    var body: some View {
        let texts = TrimTexts.shared
        Button(action: open) {
            VStack(alignment: start ? .leading : .trailing, spacing: 2) {
                Text(start ? .trimStart : .trimEnd).font(.caption).foregroundStyle(.secondary)
                Text(texts.position(editor: editor, start: start, units: stats.units)).font(.headline)
                Text(texts.clock(editor: editor, start: start)).font(.footnote)
                Text(texts.cut(editor: editor, start: start, units: stats.units)).font(.footnote).foregroundStyle(.secondary)
            }
        }
        .buttonStyle(.plain)
    }
}

/// The exact value of one end, typed or stepped earlier or later.
private struct TrimExactSheet: View {
    let exact: TrimExactValue
    let editor: TrimEditor
    let send: (any TrimEvent) -> Void
    @State private var model: TextFieldModel
    @Environment(\.stats) private var stats

    init(exact: TrimExactValue, editor: TrimEditor, send: @escaping (any TrimEvent) -> Void) {
        self.exact = exact
        self.editor = editor
        self.send = send
        _model = State(initialValue: TextFieldModel(exact.field))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    AppTextField(
                        label: TrimTexts.shared.exactLabel(editor: editor, units: stats.units), model: model, state: exact.field,
                        supportingText: exact.invalid ? String(localized: .trimExactInvalid) : nil, isError: exact.invalid,
                        onSubmit: { send(TrimEvent.ApplyExact(units: stats.units)) }
                    )
                }
                Section {
                    HStack {
                        AppSecondaryButton(inline: .trimExactEarlier) { send(TrimEvent.StepExact(later: false, units: stats.units)) }
                        Spacer()
                        AppSecondaryButton(inline: .trimExactLater) { send(TrimEvent.StepExact(later: true, units: stats.units)) }
                    }
                }
            }
            .navigationTitle(Text(exact.start ? .trimStart : .trimEnd))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        send(TrimEvent.CancelExact.shared)
                    } label: {
                        Text(.actionCancel)
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        send(TrimEvent.ApplyExact(units: stats.units))
                    } label: {
                        Text(.trimExactSet)
                    }
                }
            }
        }
        .presentationDetents([.medium])
    }
}

#if DEBUG
    #Preview("Trim") {
        SamplePages(Samples.trim) { state in NavigationStack { TrimActivityView(state: state) } }
    }
#endif
