import SwiftUI

/// A sport's own zones form (ui/settings-layout), drawn from the states `SportZonesPresenter` publishes: the thresholds its zone kinds
/// use, each blank one showing the default it falls back to, each kind's model with its zones, and Remove for a sport that has its
/// own. What it says, limits and enables is Kotlin's (`SportZonesTexts`, `ZoneThreshold`, `ZoneTexts`, the state's getters), shared
/// with the Compose form. Save is in a bottom `SaveBar` naming what changed, or the field to fix while one holds it back; a failed save
/// shows at the top, and saving or removing (after a confirm saying the sport goes back to the defaults) returns to Training zones. Leaving with changes asks first (`unsavedEditor`).
struct SportZonesView: View {
    let state: SportZonesState

    @State private var pace: TextFieldModel
    @State private var thresholdHeartRate: TextFieldModel
    @State private var maxHeartRate: TextFieldModel
    @State private var power: TextFieldModel
    /// The open kind of zone, or none: the first the sport offers when the page opens (pace where it has pace zones).
    @State private var open: ZoneKind?

    init(state: SportZonesState) {
        self.state = state
        _pace = State(initialValue: ThresholdFields.model(state.thresholdPace, .Pace))
        _thresholdHeartRate = State(initialValue: ThresholdFields.model(state.thresholdHeartRate, .ThresholdHeartRate))
        _maxHeartRate = State(initialValue: ThresholdFields.model(state.maxHeartRate, .MaxHeartRate))
        _power = State(initialValue: ThresholdFields.model(state.functionalThresholdPower, .Power))
        _open = State(initialValue: state.offers(kind: .Speed) ? .Speed : .HeartRate)
    }

    var body: some View {
        // Read so that each keystroke redraws the save bar, whose lines and condition read the Kotlin fields SwiftUI doesn't observe.
        let _ = (pace.text, thresholdHeartRate.text, maxHeartRate.text, power.text)
        ContentStateView(state.content, errorKind: .LoadProfile, retry: { send(SportZonesEvent.Retry.shared) }) {
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    SaveBar(changes: state) { send(SportZonesEvent.Save.shared) }
                }
        }
        .alert(
            Text(SportZonesTexts.shared.removeTitle(sport: state.sport)),
            isPresented: .shown(state.confirmRemove) { send(SportZonesEvent.ConfirmRemove(yes: false)) }
        ) {
            Button(role: .destructive) {
                send(SportZonesEvent.ConfirmRemove(yes: true))
            } label: {
                Text(SportZonesTexts.shared.removeConfirm)
            }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(SportZonesTexts.shared.removeBody(sport: state.sport))
        }
        .unsavedEditor(
            title: Text(SportZonesTexts.shared.title(sport: state.sport)), confirmingDiscard: state.confirmDiscard,
            back: { send(SportZonesEvent.Back.shared) }, discard: { send(SportZonesEvent.Discard.shared) },
            keepEditing: { send(SportZonesEvent.KeepEditing.shared) }
        )
    }

    private var form: some View {
        Form {
            FormErrorSection(state.error)
            Section {
                if state.offers(kind: .Speed) {
                    AppTextField(
                        label: SportZonesTexts.shared.paceLabel(unit: state.paceUnit), model: pace, state: state.thresholdPace,
                        layout: .row, options: ThresholdFields.options(.Pace),
                        supportingText: problem(.Pace, text: pace.text), isError: !state.isValid(threshold: .Pace, text: pace.text))
                }
                field(.ThresholdHeartRate, label: .zonesThresholdHeartRate, model: thresholdHeartRate, state: state.thresholdHeartRate)
                field(.MaxHeartRate, label: .zonesMaxHeartRate, model: maxHeartRate, state: state.maxHeartRate)
                if state.offers(kind: .Power) {
                    field(.Power, label: .sportZonesThresholdPower, model: power, state: state.functionalThresholdPower)
                }
            } header: {
                SectionHeader(.zonesThresholdsHeading, help: SportZonesTexts.shared.help(sport: state.sport))
            }
            Section {
                if state.offers(kind: .Speed) {
                    kind(.Speed, model: state.speedModel, models: state.speedModels.elements(as: ZoneModel.self), zones: state.speedZones) {
                        send(SportZonesEvent.SpeedModelChanged(token: $0))
                    }
                }
                kind(
                    .HeartRate, model: state.heartRateModel, models: state.heartRateModels.elements(as: ZoneModel.self),
                    zones: state.heartRateZones
                ) { send(SportZonesEvent.HeartRateModelChanged(token: $0)) }
                if state.offers(kind: .Power) {
                    kind(.Power, model: state.powerModel, models: state.powerModels.elements(as: ZoneModel.self), zones: state.powerZones) {
                        send(SportZonesEvent.PowerModelChanged(token: $0))
                    }
                }
            } header: {
                SectionHeader(.zonesSetsHeading)
            }
            if state.saved {
                Section {
                    Button(role: .destructive) {
                        send(SportZonesEvent.Remove.shared)
                    } label: {
                        Text(SportZonesTexts.shared.remove(sport: state.sport))
                    }
                }
            }
        }
        .disabled(state.saving)
    }

    /// A heart rate or power row, blank showing the default it falls back to, in the error colour while its text isn't a value it takes.
    private func field(
        _ threshold: ZoneThreshold, label: LocalizedStringResource, model: TextFieldModel, state field: KotlinTextFieldState
    ) -> some View {
        AppTextField(
            label: label, model: model, state: field, layout: .row, options: ThresholdFields.options(threshold), hint: hint(threshold),
            supportingText: problem(threshold, text: model.text), isError: !state.isValid(threshold: threshold, text: model.text))
    }

    /// What `threshold` takes, under its field while `text` isn't a value it takes.
    private func problem(_ threshold: ZoneThreshold, text: String) -> String? {
        state.problem(threshold: threshold, text: text).map { AppStrings.string($0) }
    }

    /// "Default: 190", what a blank `threshold` falls back to.
    private func hint(_ threshold: ZoneThreshold) -> Text? {
        SportZonesTexts.shared.defaultHint(state: state, threshold: threshold).map { Text($0) }
    }

    /// A kind of zone folded to its model: open, its picker, bar and zones, pace zones per the sport's pace unit. One is open at a time,
    /// the first the sport offers when the page opens, as the shared form does.
    private func kind(
        _ kind: ZoneKind, model: ZoneModel, models: [ZoneModel], zones: (any KotlinCollection)?, onPick: @escaping (String) -> Void
    ) -> some View {
        ZoneRows.KindGroup(
            kind: kind, model: model, models: models, zones: zones?.elements(as: Zone.self), paceUnit: state.paceUnit,
            enabled: state.loaded,
            isExpanded: .strip(kind, of: $open), onPick: onPick)
    }

    private func send(_ event: any SportZonesEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("A sport's zones") {
        SamplePages(Samples.sportZones) { state in NavigationStack { SportZonesView(state: state) } }
    }

    #Preview("A sport's zones, beyond the shared samples") {
        SamplePages(Samples.sportZonesVariants) { state in NavigationStack { SportZonesView(state: state) } }
    }
#endif
