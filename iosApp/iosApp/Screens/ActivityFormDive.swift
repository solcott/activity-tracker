import SwiftUI

/// A dive's figures as a strip of the form (feed/dive-editor; the shared `ActivityFormDiveStrip`): "30.2 m · 26° · 2 tanks" on its
/// line, opening to the common figures, the rest under More dive figures, then a row per tank, which opens its sheet (`TankSheetView`) and
/// is removed by swiping, Add tank, and the air use they give. A recorded dive has only the figures its computer left out or was set for,
/// each with what it said and Restore, and names what stays. What each says, and what is wrong, is Kotlin's (`DiveTexts`).
struct ActivityFormDiveStrip: View {
    let field: DiveField
    @Binding var isOpen: Bool
    var enabled = true

    private static let main: [DiveFigure] = [.MaxDepth, .AvgDepth, .WaterTemp, .Visibility]
    private static let more: [DiveFigure] = [.BottomTime, .DiveNumber]
    private static let recorded: [DiveFigure] = [.Visibility, .DiveNumber, .WaterTemp]

    var body: some View {
        let texts = DiveTexts.shared
        DisclosureGroup(isExpanded: $isOpen) {
            Group {
                if field.groupsMore {
                    figures(Self.main)
                    Button {
                        withAnimation { send(DiveEvent.MoreChanged(open: !field.moreOpen)) }
                    } label: {
                        Text(field.moreOpen ? texts.less : texts.more)
                    }
                    if field.moreOpen {
                        figures(Self.more.filter { field.offers(figure: $0) })
                        water
                    }
                } else {
                    figures(Self.recorded.filter { field.offers(figure: $0) })
                    if field.offersWater { water }
                }
                if field.offersTanks { tanks }
                if let kept = texts.kept(field: field) {
                    Text(kept).font(.footnote).foregroundStyle(.secondary)
                }
            }
            .disabled(!enabled)
        } label: {
            // The sheet is the label's, the one row that is always there (see `ActivityFormTicksStrip`).
            StripLabel(Text(texts.title), summary: Text(texts.summary(field: field)))
                .sheet(isPresented: .shown(field.sheet != nil) { send(DiveEvent.Cancel.shared) }) {
                    if let sheet = field.sheet { TankSheetView(sheet: sheet, send: send) }
                }
        }
    }

    private func figures(_ figures: [DiveFigure]) -> some View {
        ForEach(figures, id: \.self) { figure in
            TypedFigureRow(
                label: DiveTexts.shared.label(figure: figure, units: field.units),
                spoken: DiveTexts.shared.spokenLabel(figure: figure, field: field), field: field.field(figure: figure),
                keyboard: keyboard(figure))
            if let recorded = DiveTexts.shared.recorded(field: field, figure: figure) {
                RecordedRow(recorded: Text(recorded), spoken: DiveTexts.shared.restoreSpoken(figure: figure)) {
                    send(DiveEvent.RestoreFigure(figure: figure))
                }
            }
        }
    }

    private func keyboard(_ figure: DiveFigure) -> UIKeyboardType {
        switch figure {
        case .BottomTime, .DiveNumber: .numberPad
        // Not the decimal pad: some have no minus key.
        case .WaterTemp: .numbersAndPunctuation
        default: .decimalPad
        }
    }

    @ViewBuilder private var water: some View {
        let choices = field.waters.elements(as: WaterChoice.self)
        AppPickerRow(
            name: AppStrings.string(DiveTexts.shared.water),
            selection: Binding(get: { choices.firstIndex(where: \.selected) ?? 0 }, set: { send(choices[$0].pick) }),
            options: Array(choices.indices), optionLabel: { AppStrings.string(choices[$0].name) }
        ) {
            Text(DiveTexts.shared.water)
        }
    }

    @ViewBuilder private var tanks: some View {
        let texts = DiveTexts.shared
        Text(texts.tanks).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader)
        ForEach(Array(field.tanks.elements(as: TankRow.self).enumerated()), id: \.offset) { index, tank in
            AppListRow(opens: { send(DiveEvent.OpenTank(index: Int32(index))) }) {
                StripLabel(Text(tank.title), summary: tank.summary(units: field.units).map { Text($0) })
            }
            .swipeActions(edge: .trailing) {
                if tank.canRemove {
                    Button(role: .destructive) {
                        send(DiveEvent.RemoveTank(index: Int32(index)))
                    } label: {
                        Text(texts.removeTank)
                    }
                    .accessibilityLabel(Text(tank.removeLabel))
                }
            }
        }
        if field.canAddTank {
            Button {
                send(DiveEvent.AddTank.shared)
            } label: {
                Label {
                    Text(texts.addTank)
                } icon: {
                    Image(.add)
                }
            }
        }
        if let airUse = texts.airUse(field: field) {
            Text(airUse).font(.footnote).foregroundStyle(.secondary)
        }
    }

    private func send(_ event: any DiveEvent) {
        field.eventSink(event)
    }
}

/// One tank's sheet (feed/dive-editor; the shared `TankSheetContent`), committing from its bar: Cancel, Tank, Add or Done. Its gas and its
/// size as the system's inline choices, a mix or a size of its own typed under them, its pressures, and Remove tank in a group of its own.
/// Of a tank a dive computer recorded, the pressures it has are text and it can't be removed.
/// A drag down doesn't close it, since that would drop what was typed: Cancel does.
struct TankSheetView: View {
    let sheet: TankSheet
    let send: (any DiveEvent) -> Void

    var body: some View {
        let texts = DiveTexts.shared
        NavigationStack {
            Form {
                Section {
                    gases
                    if sheet.typesGas {
                        row(texts.oxygen, texts.oxygenSpoken, sheet.oxygen, .numberPad)
                        row(texts.helium, texts.heliumSpoken, sheet.helium, .numberPad)
                    }
                    if let recorded = texts.recordedGas(sheet: sheet) {
                        RecordedRow(recorded: Text(recorded), spoken: texts.restoreGas) { send(DiveEvent.RestoreGas.shared) }
                    }
                } header: {
                    SectionHeader(Text(texts.gas))
                }
                Section {
                    sizes
                    if sheet.typesCubicFeet {
                        row(texts.cubicFeet, texts.cubicFeetSpoken, sheet.cubicFeet)
                        row(texts.ratedPressure, texts.ratedPressureSpoken, sheet.ratedPressure)
                    } else if sheet.typesSize {
                        row(texts.liters, texts.litersSpoken, sheet.liters)
                    }
                    if let recorded = texts.recordedSize(sheet: sheet) {
                        RecordedRow(recorded: Text(recorded), spoken: texts.restoreSize) { send(DiveEvent.RestoreSize.shared) }
                    }
                } header: {
                    SectionHeader(Text(texts.size))
                }
                Section {
                    if let recorded = texts.recordedPressures(sheet: sheet) { Text(recorded) }
                    if sheet.typesStart {
                        row(texts.startLabel(units: sheet.units), texts.startSpoken(units: sheet.units), sheet.start)
                    }
                    if sheet.typesEnd {
                        row(texts.endLabel(units: sheet.units), texts.endSpoken(units: sheet.units), sheet.end)
                    }
                } header: {
                    SectionHeader(Text(texts.pressure))
                }
                if sheet.offersRemove {
                    Section {
                        Button(role: .destructive) {
                            send(DiveEvent.Remove.shared)
                        } label: {
                            Text(texts.removeTank)
                        }
                    }
                }
            }
            .navigationTitle(Text(sheet.title))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(DiveEvent.Cancel.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        send(DiveEvent.Confirm.shared)
                    } label: {
                        Text(sheet.confirmLabel)
                    }
                    .disabled(!sheet.canConfirm)
                }
            }
        }
        .interactiveDismissDisabled()
    }

    private var gases: some View {
        let choices = sheet.gases.elements(as: TankGasChoice.self)
        return inline(DiveTexts.shared.gas, choices.map(\.name), chosen: choices.firstIndex(where: \.selected)) {
            send(choices[$0].pick)
        }
    }

    private var sizes: some View {
        let choices = sheet.sizes.elements(as: TankSizeChoice.self)
        return inline(DiveTexts.shared.size, choices.map(\.name), chosen: choices.firstIndex(where: \.selected)) {
            send(choices[$0].pick)
        }
    }

    private func inline(
        _ name: any AppText, _ choices: [any AppText], chosen: Int?, pick: @escaping (Int) -> Void
    ) -> some View {
        Picker(selection: Binding(get: { chosen }, set: { if let index = $0 { pick(index) } })) {
            ForEach(choices.indices, id: \.self) { Text(choices[$0]).tag(Int?.some($0)) }
        } label: {
            Text(name)
        }
        .pickerStyle(.inline)
        // The section's header names it.
        .labelsHidden()
    }

    private func row(
        _ label: any AppText, _ spoken: any AppText, _ field: EntryFigureField, _ keyboard: UIKeyboardType = .decimalPad
    ) -> some View {
        TypedFigureRow(label: label, spoken: spoken, field: field, keyboard: keyboard)
    }
}

#if DEBUG
    #Preview("Dive strip") {
        if let field = Samples.diveStrips["more"] {
            Form { ActivityFormDiveStrip(field: field, isOpen: .constant(true)) }
        }
    }

    #Preview("Tank's sheet") {
        if let sheet = Samples.tankSheets["existing"] { TankSheetView(sheet: sheet) { _ in } }
    }
#endif
