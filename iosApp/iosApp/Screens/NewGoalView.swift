import SwiftUI

/// The new goal form, and Change the goal (goals/goals-page), drawn from the states `NewGoalPresenter` publishes as the shared `NewGoalUi`
/// lays it out: Kind, Sports, Measure, then the kind's fields (repeating every week, month or year or once between two dates; an event's
/// date, distance and time), the target with the line comparing it with the athlete's last periods, the name, and Who sees it, on Only me.
/// Add goal (or Save) sits in `SaveBar`, naming the goal and its audience, at the bottom; leaving with something entered asks first
/// (`unsavedEditor`). What it offers and says is Kotlin's (`NewGoalState`'s getters, `GoalTexts`).
struct NewGoalView: View {
    let state: NewGoalState

    @State private var target: TextFieldModel
    /// A mark's target over the same field: a time takes its colons, so it isn't digits only.
    @State private var markTarget: TextFieldModel
    @State private var eventDistance: TextFieldModel
    @State private var eventTime: TextFieldModel
    @State private var name: TextFieldModel

    init(state: NewGoalState) {
        self.state = state
        _target = State(initialValue: TextFieldModel(state.target, rules: TextFieldRules(digitsOnly: true, maxLength: 7)))
        _markTarget = State(initialValue: TextFieldModel(state.target, rules: TextFieldRules(maxLength: 8)))
        _eventDistance = State(initialValue: TextFieldModel(state.eventDistance))
        _eventTime = State(initialValue: TextFieldModel(state.eventTime))
        _name = State(initialValue: TextFieldModel(state.name))
    }

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadGoal, retry: { send(NewGoalEvent.Retry.shared) }) {
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    SaveBar(
                        title: Text(state.changesTitle), line: Text(state.changesLine), saveLabel: state.saveLabel, enabled: state.canSave,
                        busy: state.saving
                    ) { send(NewGoalEvent.Save.shared) }
                }
        }
        .unsavedEditor(title: Text(state.title), form: state)
    }

    private var form: some View {
        Form {
            FormErrorSection(state.error)
            if state.incomplete {
                Section { Text(state.changesTitle).foregroundStyle(Color.error) }
            }
            Section {
                segmented(state.kinds.elements(as: String.self), chosen: state.kind, enabled: state.canChangeKind, name: state.kindName) {
                    send(NewGoalEvent.KindChosen(kind: $0))
                }
            } header: {
                SectionHeader(Text(.goalKindLabel))
            }
            if state.showsSports { sportsSection }
            if state.showsMeasure {
                Section {
                    segmented(state.measures.elements(as: String.self), chosen: state.measure, name: state.measureName) {
                        send(NewGoalEvent.MeasureChosen(measure: $0))
                    }
                } header: {
                    SectionHeader(Text(.goalMeasureLabel))
                }
            }
            if state.showsMark {
                markFields
            } else if state.showsSpan {
                spanFields
            } else {
                eventFields
            }
            Section {
                if state.showsMark {
                    AppTextField(
                        label: state.targetLabel, model: markTarget, state: state.target, layout: .row,
                        options: TextFieldOptions(keyboard: .numbersAndPunctuation),
                        supportingText: state.markBestLine.map { AppStrings.string($0) })
                    if let line = state.markCountsLine {
                        Text(line).font(.footnote).foregroundStyle(.secondary)
                    }
                    dayRow(.goalMarkByLabel, shown: state.endShown, day: state.end) { send(NewGoalEvent.EndChanged(date: $0)) }
                } else if state.showsSpan {
                    AppTextField(
                        label: state.targetLabel, model: target, state: state.target, layout: .row,
                        options: TextFieldOptions(keyboard: .numberPad),
                        supportingText: state.historyLine.map { AppStrings.string($0) })
                }
                AppTextField(
                    label: .goalNameLabel, model: name, state: state.name, layout: .row,
                    supportingText: String(localized: .goalNameHint))
            }
            Section {
                ChoiceList(
                    Text(.goalWhoSees),
                    options: VisibilityTexts.shared.options(approvesFollowers: false, cap: nil, cappedReason: nil),
                    selected: state.visibility
                ) { send(NewGoalEvent.VisibilityChosen(visibility: $0)) }
            } header: {
                SectionHeader(Text(.goalWhoSees))
            }
            if state.offersSayWhenMet {
                Section {
                    SayWhenMetToggle(isOn: state.sayWhenMet, line: state.sayWhenMetLine) {
                        send(NewGoalEvent.SayWhenMetChanged(on: $0))
                    }
                }
            }
        }
        .disabled(state.saving)
    }

    /// Which sports count, as chips; "Every sport" while none is chosen.
    private var sportsSection: some View {
        Section {
            FlowRow {
                ForEach(state.sportOptions.elements(as: String.self), id: \.self) { sport in
                    let chosen = state.isSportChosen(sport: sport)
                    Button {
                        send(NewGoalEvent.SportToggled(sport: sport))
                    } label: {
                        Text(state.sportName(sport: sport))
                            .font(.subheadline)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .foregroundStyle(chosen ? Color(.onAccent) : Color(.label))
                            .background(chosen ? Color.accentColor : Color(.tertiarySystemFill), in: Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(chosen ? .isSelected : [])
                }
            }
            .padding(.vertical, 4)
        } header: {
            SectionHeader(Text(.goalSportsLabel))
        } footer: {
            Text(state.sportsLabel)
        }
    }

    /// A mark (goals/goal-marks): its subject, then a segment time's segment or a distance time's distance.
    private var markFields: some View {
        Section {
            segmented(
                state.subjects.elements(as: String.self), chosen: state.subject, enabled: state.canChangeKind, name: state.subjectName
            ) {
                send(NewGoalEvent.SubjectChosen(subject: $0))
            }
            if state.showsSegment {
                let segments = state.segments.elements(as: MarkSegment.self)
                if segments.isEmpty && state.segment == nil {
                    Text(.goalMarkSegmentsEmpty).font(.footnote).foregroundStyle(.secondary)
                } else {
                    let names = Dictionary(segments.map { ($0.uri, $0.name) }) { first, _ in first }
                    AppPickerRow(
                        String(localized: .goalMarkSegmentLabel),
                        selection: Binding(
                            get: { state.segment?.uri ?? "" },
                            set: { uri in
                                if let chosen = segments.first(where: { $0.uri == uri }) {
                                    send(NewGoalEvent.SegmentChosen(segment: chosen))
                                }
                            }),
                        options: (state.segment == nil ? [""] : []) + segments.map(\.uri),
                        optionLabel: { names[$0] ?? AppStrings.string(state.segmentShown) })
                }
            }
            if state.showsDistance {
                AppPickerRow(
                    String(localized: .goalMarkDistanceLabel),
                    selection: Binding(get: { state.distance }, set: { send(NewGoalEvent.DistanceChosen(meters: $0)) }),
                    options: state.distances.elements(as: Int32.self),
                    optionLabel: { AppStrings.string(state.distanceName(meters: $0)) })
            }
        } header: {
            SectionHeader(Text(.goalMarkSubjectLabel))
        }
    }

    /// A volume or sessions goal: repeating every week, month or year, or once between two dates.
    private var spanFields: some View {
        Section {
            Picker(selection: Binding(get: { state.span }, set: { send(NewGoalEvent.SpanChosen(span: $0)) })) {
                Text(.goalSpanRepeating).tag(GoalSpan.Repeating)
                Text(.goalSpanOnce).tag(GoalSpan.Once)
            } label: {
                Text(.goalSpanLabel)
            }
            .pickerStyle(.segmented)
            if state.span == .Repeating {
                LabeledContent {
                    segmented(state.everyOptions.elements(as: String.self), chosen: state.every, name: state.everyName) {
                        send(NewGoalEvent.EveryChosen(every: $0))
                    }
                } label: {
                    Text(.goalEveryLabel)
                }
            } else {
                dayRow(.goalStartLabel, shown: state.startShown, day: state.start) { send(NewGoalEvent.StartChanged(date: $0)) }
                dayRow(.goalEndLabel, shown: state.endShown, day: state.end) { send(NewGoalEvent.EndChanged(date: $0)) }
            }
        } header: {
            SectionHeader(Text(.goalSpanLabel))
        }
    }

    /// An event: its date, and an optional distance and target time.
    private var eventFields: some View {
        Section {
            dayRow(.goalEventDateLabel, shown: state.eventDateShown, day: state.eventDate) {
                send(NewGoalEvent.EventDateChanged(date: $0))
            }
            AppTextField(
                label: .goalEventDistanceLabel, model: eventDistance, state: state.eventDistance, layout: .row,
                options: TextFieldOptions(keyboard: .decimalPad))
            AppTextField(
                label: .goalEventTimeLabel, model: eventTime, state: state.eventTime, layout: .row,
                options: TextFieldOptions(keyboard: .numbersAndPunctuation))
        }
    }

    private func dayRow(
        _ label: LocalizedStringResource, shown: (any AppText)?, day: KotlinLocalDate?, pick: @escaping (KotlinLocalDate?) -> Void
    ) -> some View {
        OptionalDayRow(
            label: label, shown: shown, day: day, chooseLabel: .goalChooseDate, clearLabel: .goalClearDate, pick: { pick($0) },
            clear: { pick(nil) }, future: true)
    }

    /// A choice among a few, as a segmented picker of Kotlin's names for them.
    private func segmented(
        _ keys: [String], chosen: String, enabled: Bool = true, name: @escaping (String) -> any AppText, choose: @escaping (String) -> Void
    ) -> some View {
        Picker(selection: Binding(get: { chosen }, set: { choose($0) })) {
            ForEach(keys, id: \.self) { key in Text(name(key)).tag(key) }
        } label: {
            EmptyView()
        }
        .pickerStyle(.segmented)
        .labelsHidden()
        .disabled(!enabled)
    }

    private func send(_ event: any NewGoalEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("New goal") {
        SamplePages(Samples.newGoal.merging(Samples.newGoalVariants) { a, _ in a }) { state in NavigationStack { NewGoalView(state: state) }
        }
    }
#endif

/// The Say when it's met switch (goals/goal-met-marks): its label with `line` under it, on the form and a goal's page.
struct SayWhenMetToggle: View {
    let isOn: Bool
    let line: any AppText
    let changed: (Bool) -> Void

    var body: some View {
        Toggle(isOn: Binding(get: { isOn }, set: changed)) {
            VStack(alignment: .leading, spacing: 2) {
                Text(.goalSayWhenMet)
                Text(line).font(.footnote).foregroundStyle(.secondary)
            }
        }
    }
}
