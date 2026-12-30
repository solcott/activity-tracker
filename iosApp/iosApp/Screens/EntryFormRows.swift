import SwiftUI

/// A manual entry's date and figures as rows of a grouped form (record/manual-entry; DESIGN.md "Activity form"): Add activity's figures card,
/// and Edit activity's When and Figures strips, also a recording's (feed/time-correction, feed/figure-corrections). The labels, limits,
/// summaries and what is wrong are Kotlin's (`EntryTexts`, `StartMoveTexts`), shared with the Compose form; the date and start are the system's pickers, the duration its wheels, and each figure's value sits at the trailing edge.

/// Add activity's figures card: the units, when, how long and how far, with the rest under More figures.
struct EntryFormSection: View {
    let fields: EntryFields
    var enabled = true

    var body: some View {
        Section {
            EntryUnitsRow(fields: fields)
            EntryWhenRows(fields: fields)
            EntryDurationRow(fields: fields)
            EntryFigureRows(fields: fields, figures: EntryFigureRows.main.filter { fields.offers(figure: $0) })
            Button {
                withAnimation { fields.eventSink(EntryEvent.MoreChanged(open: !fields.moreOpen)) }
            } label: {
                Text(fields.moreOpen ? EntryTexts.shared.less : EntryTexts.shared.more)
            }
            if fields.moreOpen {
                EntryFigureRows(fields: fields, figures: EntryFigureRows.more)
            }
        } footer: {
            EntryEndsLine(fields: fields)
        }
        .disabled(!enabled)
    }
}

/// Edit activity's When strip: a manual entry's date and start, or how a recording's are corrected (feed/time-correction).
struct EntryWhenStrip: View {
    let fields: EntryFields
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        EntryStrip(
            title: EntryTexts.shared.whenTitle, summary: EntryTexts.shared.whenSummary(fields: fields), fields: fields,
            unreadable: fields.whenUnreadable, isOpen: $isOpen, enabled: enabled
        ) {
            if let move = fields.move {
                MoveRows(fields: fields, move: move, enabled: enabled)
            } else {
                EntryWhenRows(fields: fields)
                EntryFootLines(fields: fields)
            }
        }
    }
}

/// Edit activity's Figures strip: every figure of a manual entry, or those a recording's athlete may type and why not the rest.
struct EntryFiguresStrip: View {
    let fields: EntryFields
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        EntryStrip(
            title: EntryTexts.shared.figuresTitle, summary: EntryTexts.shared.figuresSummary(fields: fields), fields: fields,
            unreadable: fields.unreadable, isOpen: $isOpen, enabled: enabled
        ) {
            EntryUnitsRow(fields: fields)
            if fields.offersTimes {
                EntryDurationRow(fields: fields)
            }
            EntryFigureRows(
                fields: fields, figures: (EntryFigureRows.main + EntryFigureRows.more).filter { fields.offers(figure: $0) })
            EntryFootLines(fields: fields)
        }
    }
}

/// A strip of an entry's fields. One that couldn't be read says so and opens nothing.
private struct EntryStrip<Rows: View>: View {
    let title: any AppText
    let summary: any AppText
    let fields: EntryFields
    let unreadable: Bool
    @Binding var isOpen: Bool
    let enabled: Bool
    @ViewBuilder let rows: () -> Rows

    @Environment(\.clock) private var clock

    var body: some View {
        let label = StripLabel(Text(title), summary: clock.text(summary))
        if unreadable {
            label.accessibilityElement(children: .combine)
        } else {
            DisclosureGroup(isExpanded: $isOpen) {
                Group { rows() }.disabled(!enabled)
            } label: {
                label
            }
        }
    }
}

/// Under a strip's fields, when it ends and its pace, and what stays as recorded.
private struct EntryFootLines: View {
    let fields: EntryFields

    var body: some View {
        EntryEndsLine(fields: fields)
            .font(.footnote)
            .foregroundStyle(.secondary)
        EntryKeptLines(fields: fields)
    }
}

/// A recording's date and start, or how far off its clock was, with what was recorded to restore; its time zone, and which was right once a
/// zone changes the clock; and what the correction does.
private struct MoveRows: View {
    let fields: EntryFields
    let move: StartMove
    let enabled: Bool

    @Environment(\.clock) private var clock

    var body: some View {
        let texts = StartMoveTexts.shared
        if move.byAmount {
            MoveAmountRows(fields: fields, move: move)
        } else {
            EntryWhenRows(fields: fields)
        }
        if let recorded = texts.recorded(fields: fields) {
            RecordedRow(recorded: clock.text(recorded), spoken: texts.restoreSpoken) {
                fields.eventSink(EntryEvent.RestoreStart.shared)
            }
        }
        TimeZoneRow(
            value: texts.zone(move: move), chosen: move.zone?.id, zones: { texts.zones(move: move, query: $0) }, enabled: enabled
        ) {
            fields.eventSink(EntryEvent.ZonePicked(id: $0))
        }
        if let question = move.question {
            Text(texts.question).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader)
            answer(texts.moment(question: question), chosen: !question.keepsClock, keepsClock: false)
            answer(texts.clock(question: question), chosen: question.keepsClock, keepsClock: true)
        }
        Button {
            withAnimation { fields.eventSink(EntryEvent.ByAmountChanged(value: !move.byAmount)) }
        } label: {
            Text(move.byAmount ? texts.byTime : texts.byAmount)
        }
        if let line = texts.line(fields: fields) {
            Text(line).font(.footnote).foregroundStyle(.secondary)
        }
    }

    private func answer(_ text: any AppText, chosen: Bool, keepsClock: Bool) -> some View {
        AppCheckRow(checked: chosen) {
            fields.eventSink(EntryEvent.KeepsClockChanged(value: keepsClock))
        } label: {
            clock.text(text)
        }
    }
}

/// Earlier or later than recorded, by how many hours and minutes, and the start that gives.
private struct MoveAmountRows: View {
    let fields: EntryFields
    let move: StartMove

    @State private var hours: TextFieldModel
    @State private var minutes: TextFieldModel
    @Environment(\.clock) private var clock

    init(fields: EntryFields, move: StartMove) {
        self.fields = fields
        self.move = move
        _hours = State(initialValue: TextFieldModel(move.hours))
        _minutes = State(initialValue: TextFieldModel(move.minutes))
    }

    var body: some View {
        let texts = StartMoveTexts.shared
        Picker(selection: Binding(get: { move.later }, set: { fields.eventSink(EntryEvent.LaterChanged(value: $0)) })) {
            Text(texts.earlier).tag(false)
            Text(texts.later).tag(true)
        } label: {
            EmptyView()
        }
        .segmentedChoice()
        field(EntryTexts.shared.hours, model: hours, state: move.hours)
        field(EntryTexts.shared.minutes, model: minutes, state: move.minutes)
        EntryProblem(problem: fields.startProblem)
        if let result = texts.result(fields: fields) {
            clock.text(result).font(.footnote).foregroundStyle(.secondary)
        }
    }

    private func field(_ label: any AppText, model: TextFieldModel, state: KotlinTextFieldState) -> some View {
        AppTextField(
            label: label, model: model, state: state, layout: .row, options: TextFieldOptions(keyboard: .numberPad, wrapsLabel: true),
            hint: Text(verbatim: "0"), isError: fields.startProblem != nil)
    }
}

/// When it ends and its pace or speed; nothing while there is nothing to say.
private struct EntryEndsLine: View {
    let fields: EntryFields

    @Environment(\.clock) private var clock

    var body: some View {
        if let line = EntryTexts.shared.endsLine(fields: fields) {
            clock.text(line)
        }
    }
}

/// Under a recording's fields, why the others aren't there and who sees that these were typed; nothing for a manual entry.
private struct EntryKeptLines: View {
    let fields: EntryFields

    var body: some View {
        if let kept = EntryTexts.shared.keptLine(fields: fields), let marked = EntryTexts.shared.markedLine(fields: fields) {
            VStack(alignment: .leading, spacing: 4) {
                Text(kept)
                Text(marked)
            }
            .font(.footnote)
            .foregroundStyle(.secondary)
        }
    }
}

/// What the device recorded and the button that puts it back, which VoiceOver calls `spoken`.
private struct RecordedRow: View {
    let recorded: Text
    let spoken: any AppText
    let onRestore: () -> Void

    var body: some View {
        // Beside each other, or the button under in the largest text sizes.
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 12) {
                recorded.foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading)
                restore
            }
            VStack(alignment: .leading, spacing: 4) {
                recorded.foregroundStyle(.secondary)
                restore
            }
        }
        .font(.subheadline)
    }

    private var restore: some View {
        Button(action: onRestore) {
            // A finger's height to tap, without making the row taller.
            Text(EntryTexts.shared.restore).padding(.vertical, 13).contentShape(Rectangle())
        }
        .padding(.vertical, -13)
        // Its own button, not the whole row's.
        .buttonStyle(.borderless)
        .accessibilityLabel(Text(spoken))
    }
}

private struct EntryUnitsRow: View {
    let fields: EntryFields

    var body: some View {
        Picker(selection: Binding(get: { fields.units }, set: { fields.eventSink(EntryEvent.UnitsChanged(value: $0)) })) {
            UnitSystemChoices()
        } label: {
            EmptyView()
        }
        .segmentedChoice()
    }
}

/// The day and the time of day it started, as the system's pickers. They read on the entry's own clock, so both work on a calendar with no
/// zone's rules in it: a time the device's clocks skip can still be picked, and Kotlin moves it.
private struct EntryWhenRows: View {
    let fields: EntryFields

    @Environment(\.clock) private var clock

    /// The Gregorian calendar at UTC, which has every time of every day.
    private static let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.locale = .autoupdatingCurrent
        calendar.timeZone = .gmt
        return calendar
    }()

    var body: some View {
        let calendar = Self.calendar
        Group {
            DatePicker(
                selection: .day(fields.date, in: calendar) { fields.eventSink(EntryEvent.DatePicked(date: $0)) },
                in: .days(
                    from: EntryFields.Companion.shared.EPOCH, through: CalendarDay(fields.today).date(in: calendar), in: calendar),
                displayedComponents: .date
            ) {
                Text(EntryTexts.shared.date)
            }
            .accessibilityLabel(spoken(EntryTexts.shared.date))
            VStack(alignment: .leading, spacing: 4) {
                DatePicker(selection: start, displayedComponents: .hourAndMinute) {
                    Text(EntryTexts.shared.started).entryLabel(wrong: fields.startProblem != nil)
                }
                .accessibilityLabel(spoken(EntryTexts.shared.started))
                EntryProblem(problem: fields.startProblem)
            }
        }
        .environment(\.calendar, calendar)
        .environment(\.timeZone, .gmt)
    }

    /// `label`, with what was recorded while a recording's start is another.
    private func spoken(_ label: any AppText) -> Text {
        clock.text(StartMoveTexts.shared.spoken(label: label, fields: fields))
    }

    private var start: Binding<Date> {
        let calendar = Self.calendar
        let minutes = TimeInterval((Int(fields.hour) * 60 + Int(fields.minute)) * 60)
        return Binding(
            get: { CalendarDay(fields.date).date(in: calendar).addingTimeInterval(minutes) },
            set: {
                let picked = calendar.dateComponents([.hour, .minute], from: $0)
                fields.eventSink(EntryEvent.TimePicked(hour: Int32(picked.hour ?? 0), minute: Int32(picked.minute ?? 0)))
            })
    }
}

/// The duration on one row, opening to wheels of hours, minutes and seconds.
private struct EntryDurationRow: View {
    let fields: EntryFields

    @State private var isOpen = false

    var body: some View {
        let texts = EntryTexts.shared
        Button {
            withAnimation { isOpen.toggle() }
        } label: {
            VStack(alignment: .leading, spacing: 4) {
                // Not `LabeledContent`, which drops the value under its label in the largest text sizes.
                HStack(spacing: 12) {
                    Text(texts.duration)
                        .entryLabel(wrong: fields.durationProblem != nil)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(texts.durationValue(fields: fields))
                        .foregroundStyle(isOpen ? AnyShapeStyle(.tint) : AnyShapeStyle(Color.secondary))
                        .fixedSize()
                }
                EntryProblem(problem: fields.durationProblem)
            }
        }
        .accessibilityAddTraits(isOpen ? .isSelected : [])
        if isOpen {
            let names: [any AppText] = [texts.hours, texts.minutes, texts.seconds]
            VStack(spacing: 4) {
                HStack(spacing: 0) {
                    ForEach(names.indices, id: \.self) { Text(names[$0]).frame(maxWidth: .infinity) }
                }
                .font(.caption)
                // The wheels' numbers don't grow with the text, and a name grown past its wheel would break.
                .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
                .foregroundStyle(.secondary)
                .accessibilityHidden(true)
                // Over the wheels, which the system insets.
                .padding(.horizontal, DurationWheels.inset)
                DurationWheels(seconds: fields.durationSeconds, names: names.map(AppStrings.string)) {
                    fields.eventSink(EntryEvent.DurationPicked(seconds: $0))
                }
                .frame(height: 120)
            }
            // Else the line under it starts at the first wheel's name.
            .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
        }
    }
}

/// `figures` in order, each a row with its value trailing.
private struct EntryFigureRows: View {
    let fields: EntryFields
    let figures: [EntryFigure]

    static let main: [EntryFigure] = [.Distance, .ElevationGain, .Temperature]
    static let more: [EntryFigure] = [.AvgHeartRate, .MaxHeartRate, .AvgPower, .Calories]

    var body: some View {
        ForEach(figures, id: \.self) { figure in
            if figure == .Distance && fields.locksDistance {
                EntryLockedDistanceRow(fields: fields)
            } else {
                EntryFigureRow(figure: figure, field: fields.field(figure: figure), fields: fields)
            }
            // Under a corrected distance; nothing while it's as recorded.
            if figure == .Distance, let recorded = EntryTexts.shared.recordedDistance(fields: fields) {
                RecordedRow(recorded: Text(recorded), spoken: EntryTexts.shared.restoreSpoken) {
                    fields.eventSink(EntryEvent.RestoreDistance.shared)
                }
            }
        }
    }
}

/// The distance a swim's lengths give, in its field's place: a value to read, not to type.
private struct EntryLockedDistanceRow: View {
    let fields: EntryFields

    var body: some View {
        let texts = EntryTexts.shared
        HStack(spacing: 12) {
            Text(texts.label(figure: .Distance, units: fields.units)).frame(maxWidth: .infinity, alignment: .leading)
            Text(texts.distanceValue(fields: fields)).foregroundStyle(.secondary).fixedSize()
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(texts.spokenLabel(figure: .Distance, fields: fields)))
        .accessibilityValue(Text(texts.distanceValue(fields: fields)))
    }
}

private struct EntryFigureRow: View {
    let figure: EntryFigure
    let field: EntryFigureField
    let fields: EntryFields

    var body: some View {
        TypedFigureRow(
            label: EntryTexts.shared.label(figure: figure, units: fields.units),
            spoken: EntryTexts.shared.spokenLabel(figure: figure, fields: fields), field: field, keyboard: keyboard,
            hint: EntryTexts.shared.hint(figure: figure, fields: fields))
    }

    private var keyboard: UIKeyboardType {
        switch figure {
        case .Distance: .decimalPad
        // Not the decimal pad: some have no minus key.
        case .Temperature: .numbersAndPunctuation
        default: .numberPad
        }
    }
}

/// A typed figure's row, its value trailing and what is wrong with it under them; a dive's figures and tanks use it too. `spoken` is what
/// VoiceOver calls it, its unit in full.
struct TypedFigureRow: View {
    let label: any AppText
    let spoken: any AppText
    let field: EntryFigureField
    let keyboard: UIKeyboardType
    let hint: (any AppText)?

    @State private var model: TextFieldModel

    init(label: any AppText, spoken: any AppText, field: EntryFigureField, keyboard: UIKeyboardType, hint: (any AppText)? = nil) {
        self.label = label
        self.spoken = spoken
        self.field = field
        self.keyboard = keyboard
        self.hint = hint
        _model = State(initialValue: TextFieldModel(field.text))
    }

    var body: some View {
        AppTextField(
            label: label, model: model, state: field.text, layout: .row,
            options: TextFieldOptions(keyboard: keyboard, spokenLabel: Text(spoken), wrapsLabel: true), hint: hint.map { Text($0) },
            supportingText: field.problem.map { AppStrings.string($0) },
            isError: field.problem != nil)
    }
}

extension View {
    /// A row's label, in the error colour while its value is `wrong`.
    fileprivate func entryLabel(wrong: Bool) -> some View {
        foregroundStyle(wrong ? AnyShapeStyle(.error) : AnyShapeStyle(Color.primary))
    }
}

/// What is wrong with the row it sits in.
private struct EntryProblem: View {
    let problem: (any AppText)?

    var body: some View {
        if let problem {
            Text(problem).font(.caption).foregroundStyle(.error)
        }
    }
}

#if DEBUG
    #Preview("Manual entry figures") {
        if let fields = Samples.entries["more"] { Form { EntryFormSection(fields: fields) } }
    }

    #Preview("Manual entry strips") {
        if let fields = Samples.entries["more"] {
            Form {
                EntryWhenStrip(fields: fields, isOpen: .constant(true))
                EntryFiguresStrip(fields: fields, isOpen: .constant(true))
            }
        }
    }

    #Preview("Moved recording") {
        if let fields = Samples.entries["zoneQuestion"] {
            Form { EntryWhenStrip(fields: fields, isOpen: .constant(true)) }
        }
    }
#endif
