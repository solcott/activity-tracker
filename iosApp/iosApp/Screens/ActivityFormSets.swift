import SwiftUI

/// A workout's sets as a strip of the form (feed/set-editor; the shared `ActivityFormSetsStrip`): the count and total weight on its line
/// ("8 sets · 3,950 kg"), opening to a row per exercise, each opening its sheet (`SetSheetView`), then Add exercise, which opens the
/// exercise list (`ExercisePickerView`) in the same sheet, so a pick turns the list into the exercise's sheet. Sets that couldn't be read
/// leave a line saying so, which opens nothing. What each says is Kotlin's (`SetsTexts`, `ExerciseSets`).
struct ActivityFormSetsStrip: View {
    let field: SetsField
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        let texts = SetsTexts.shared
        let label = StripLabel(Text(texts.title), summary: Text(texts.summary(field: field)))
        if field.unreadable {
            label.accessibilityElement(children: .combine)
        } else {
            DisclosureGroup(isExpanded: $isOpen) {
                ForEach(Array(field.rows.elements(as: ExerciseSets.self).enumerated()), id: \.offset) { index, row in
                    AppListRow(opens: { send(SetsEvent.OpenExercise(index: Int32(index))) }) {
                        StripLabel(Text(row.name), summary: Text(row.summary(units: field.units)))
                    }
                }
                .disabled(!enabled)
                if field.full {
                    Text(texts.full).font(.footnote).foregroundStyle(.secondary)
                } else {
                    Button {
                        send(SetsEvent.AddExercise.shared)
                    } label: {
                        Label {
                            Text(texts.addExercise)
                        } icon: {
                            Image(.add)
                        }
                    }
                    .disabled(!enabled)
                }
            } label: {
                // The sheet is the label's, the one row that is always there (see `ActivityFormTicksStrip`).
                label.sheet(isPresented: .shown(field.sheet != nil || field.picker != nil) { send(SetsEvent.Cancel.shared) }) {
                    if let sheet = field.sheet {
                        SetSheetView(sheet: sheet, picker: field.picker, send: send)
                    } else if let picker = field.picker {
                        ExercisePickerView(picker: picker, send: send)
                    }
                }
            }
        }
    }

    private func send(_ event: any SetsEvent) {
        field.eventSink(event)
    }
}

/// One exercise's sheet (feed/set-editor; the shared `SetSheetContent`), committing from its bar: Cancel, the exercise, Add or Done.
/// Reps or Time, then a row per set under the columns' names, removed by swiping, with what is wrong or missing under them; Add set beside
/// what it copies; Change exercise, which opens the exercise list over the sheet; and Remove exercise in a group of its own. A drag down
/// doesn't close it, since that would drop what was typed: Cancel does.
struct SetSheetView: View {
    let sheet: SetSheet
    /// The exercise list while Change exercise has it open.
    var picker: ExercisePicker?
    let send: (any SetsEvent) -> Void
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = SetsTexts.shared
        let sets = sheet.sets.elements(as: SetEntry.self)
        NavigationStack {
            Form {
                Section {
                    Picker(selection: Binding(get: { sheet.timed }, set: { send(SetsEvent.TimedChanged(timed: $0)) })) {
                        Text(texts.reps).tag(false)
                        Text(texts.time).tag(true)
                    } label: {
                        EmptyView()
                    }
                    .pickerStyle(.segmented)
                }
                Section {
                    ForEach(sets, id: \.id) { set in
                        SetEntryRow(set: set, sheet: sheet)
                    }
                    .onDelete { offsets in
                        for offset in offsets { send(SetsEvent.RemoveSet(id: sets[offset].id)) }
                    }
                    if sheet.canAdd {
                        addSet
                    } else {
                        Text(texts.full).font(.footnote).foregroundStyle(.secondary)
                    }
                } header: {
                    // Each field names itself at an accessibility size, where a set's fields stack.
                    if !typeSize.isAccessibilitySize && !sets.isEmpty { SetColumnHeadings(sheet: sheet) }
                } footer: {
                    if let problem = sheet.problem {
                        Text(problem).foregroundStyle(.error)
                    } else if let needs = sheet.needs {
                        Text(needs)
                    }
                }
                Section {
                    Button {
                        send(SetsEvent.ChangeExercise.shared)
                    } label: {
                        Text(texts.changeExercise)
                    }
                }
                if !sheet.isNew {
                    Section {
                        Button(role: .destructive) {
                            send(SetsEvent.RemoveExercise.shared)
                        } label: {
                            Text(texts.removeExercise)
                        }
                    }
                }
            }
            .navigationTitle(Text(sheet.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(SetsEvent.Cancel.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        send(SetsEvent.Confirm.shared)
                    } label: {
                        Text(sheet.confirmLabel)
                    }
                    .disabled(!sheet.canConfirm)
                }
            }
        }
        .interactiveDismissDisabled()
        .sheet(isPresented: .shown(picker != nil) { send(SetsEvent.ClosePicker.shared) }) {
            if let picker {
                ExercisePickerView(picker: picker, send: send)
            }
        }
    }

    private var addSet: some View {
        Button {
            send(SetsEvent.AddSet.shared)
        } label: {
            HStack(spacing: 12) {
                Label {
                    Text(SetsTexts.shared.addSet)
                } icon: {
                    Image(.add)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if let copies = sheet.copies {
                    // The label's colour, not the button's faded tint, which is too pale to read.
                    Text(copies).font(.footnote).foregroundStyle(Color(.secondaryLabel))
                }
            }
        }
    }
}

/// How wide the set numbers' column is, which the headings and the rows share.
private enum SetColumns {
    static let number: CGFloat = 28
    static let spacing: CGFloat = 12
}

/// The columns' names over the sets; hidden from VoiceOver, since each field says its set and what it holds.
private struct SetColumnHeadings: View {
    let sheet: SetSheet
    @ScaledMetric private var number = SetColumns.number

    var body: some View {
        let texts = SetsTexts.shared
        HStack(alignment: .bottom, spacing: SetColumns.spacing) {
            Text(texts.setNumber).fixedSize().frame(width: number, alignment: .leading)
            Text(sheet.timed ? texts.time : texts.reps).frame(maxWidth: .infinity, alignment: .leading)
            Text(texts.weight(units: sheet.units)).frame(maxWidth: .infinity, alignment: .leading)
        }
        .font(.footnote)
        .textCase(nil)
        .accessibilityHidden(true)
    }
}

/// A set's row: its number, its reps or time, and its weight, with its recorded time under them (or, on Time, in the time's place, since
/// it can't be edited). At an accessibility size the fields stack, each under its own label.
private struct SetEntryRow: View {
    let set: SetEntry
    let sheet: SetSheet
    @State private var reps: TextFieldModel
    @State private var time: TextFieldModel
    @State private var weight: TextFieldModel
    @ScaledMetric private var number = SetColumns.number
    @Environment(\.dynamicTypeSize) private var typeSize

    init(set: SetEntry, sheet: SetSheet) {
        self.set = set
        self.sheet = sheet
        _reps = State(initialValue: TextFieldModel(set.reps))
        _time = State(initialValue: TextFieldModel(set.time))
        _weight = State(initialValue: TextFieldModel(set.weight))
    }

    var body: some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 12) {
                amount(.stacked)
                weightField(.stacked)
                recorded
            }
            .padding(.vertical, 4)
        } else {
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: SetColumns.spacing) {
                    Text(set.numberText).monospacedDigit().frame(width: number, alignment: .leading).accessibilityHidden(true)
                    amount(.bare)
                    weightField(.bare)
                }
                recorded.padding(.leading, number + SetColumns.spacing)
            }
        }
    }

    @ViewBuilder private func amount(_ layout: AppTextField.Layout) -> some View {
        if !sheet.timed {
            AppTextField(
                label: set.repsLabel, model: reps, state: set.reps, layout: layout, options: TextFieldOptions(keyboard: .numberPad),
                isError: set.repsWrong)
        } else if let recordedTime = set.recordedTime, let label = set.recordedLabel {
            Text(recordedTime).foregroundStyle(.secondary).monospacedDigit().frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityLabel(Text(label))
        } else {
            // Not a number pad: none has a colon.
            AppTextField(
                label: set.timeLabel, model: time, state: set.time, layout: layout,
                options: TextFieldOptions(keyboard: .numbersAndPunctuation, autocorrection: false), hint: Text(SetsTexts.shared.timeHint),
                isError: set.timeWrong)
        }
    }

    private func weightField(_ layout: AppTextField.Layout) -> some View {
        AppTextField(
            label: set.weightLabel(units: sheet.units), model: weight, state: set.weight, layout: layout,
            options: TextFieldOptions(keyboard: .decimalPad), isError: set.weightWrong)
    }

    @ViewBuilder private var recorded: some View {
        if !sheet.timed, let line = set.recordedLine, let label = set.recordedLabel {
            Text(line).font(.footnote).foregroundStyle(.secondary).accessibilityLabel(Text(label))
        }
    }
}

/// The exercise list (feed/set-editor; the shared `ExercisePickerContent`): the system's search over what the athlete did lately and every
/// exercise, or the search's results, a whole category among them. Choosing one opens or changes the exercise's sheet.
struct ExercisePickerView: View {
    let picker: ExercisePicker
    let send: (any SetsEvent) -> Void
    @State private var query: TextFieldModel

    init(picker: ExercisePicker, send: @escaping (any SetsEvent) -> Void) {
        self.picker = picker
        self.send = send
        _query = State(initialValue: TextFieldModel(picker.query))
    }

    var body: some View {
        let texts = SetsTexts.shared
        NavigationStack {
            List {
                if picker.noResults {
                    Text(texts.noResults).foregroundStyle(.secondary)
                } else if picker.searching {
                    choices(picker.results.elements(as: ExerciseChoice.self))
                } else {
                    let recent = picker.recent.elements(as: ExerciseChoice.self)
                    if !recent.isEmpty {
                        Section {
                            choices(recent)
                        } header: {
                            SectionHeader(Text(texts.recent))
                        }
                    }
                    Section {
                        choices(picker.all.elements(as: ExerciseChoice.self))
                    } header: {
                        SectionHeader(Text(texts.allExercises))
                    }
                }
            }
            .searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(texts.search))
            .autocorrectionDisabled()
            .follows(query, state: picker.query)
            .navigationTitle(Text(picker.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(SetsEvent.ClosePicker.shared) }
                }
            }
        }
    }

    private func choices(_ choices: [ExerciseChoice]) -> some View {
        ForEach(choices, id: \.id) { choice in
            let name = AppStrings.string(choice.name)
            let line = AppStrings.string(choice.line)
            Button {
                send(choice.pick)
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: name)
                    // An exercise named as its category is ("Deadlift") says it once.
                    if line != name { Text(verbatim: line).font(.footnote).foregroundStyle(.secondary) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
    }
}

#if DEBUG
    #Preview("Sets strip") {
        Form { ActivityFormSetsStrip(field: Samples.sets, isOpen: .constant(true)) }
    }

    #Preview("Exercise's sheet") {
        if let sheet = Samples.setSheets["recorded"] { SetSheetView(sheet: sheet) { _ in } }
    }

    #Preview("Exercise list") {
        if let picker = Samples.exercisePickers["list"] { ExercisePickerView(picker: picker) { _ in } }
    }
#endif
