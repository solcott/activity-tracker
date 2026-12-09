import SwiftUI

/// The default zones' form (ui/settings-layout), drawn from the states `ZonesPresenter` publishes: the thresholds, each with whether
/// imports may update it, under the Thresholds heading, then the heart rate and power zones, each folded to its model and opening to its
/// picker, bar and zones. What it says, limits and enables is Kotlin's
/// (`ZoneThreshold`, `ZoneTexts`, the state's getters), shared with the Compose form. Save is in a bottom `SaveBar` naming what changed,
/// a failed save shows at the top, and a save that succeeds returns to Training zones. Leaving with changes asks first (`unsavedEditor`).
///
/// Beside Settings' list it is the column's second page, with a back button to Training zones.
struct ZonesView: View {
    let state: ZonesState

    @State private var thresholdHeartRate: TextFieldModel
    @State private var maxHeartRate: TextFieldModel
    @State private var restingHeartRate: TextFieldModel
    @State private var power: TextFieldModel
    @State private var open: ZoneKind? = .HeartRate

    init(state: ZonesState) {
        self.state = state
        _thresholdHeartRate = State(initialValue: ThresholdFields.model(state.thresholdHeartRate, .ThresholdHeartRate))
        _maxHeartRate = State(initialValue: ThresholdFields.model(state.maxHeartRate, .MaxHeartRate))
        _restingHeartRate = State(initialValue: ThresholdFields.model(state.restingHeartRate, .RestingHeartRate))
        _power = State(initialValue: ThresholdFields.model(state.functionalThresholdPower, .Power))
    }

    var body: some View {
        // Read so that each keystroke redraws the save bar, whose lines and condition read the Kotlin fields SwiftUI doesn't observe.
        let _ = (thresholdHeartRate.text, maxHeartRate.text, restingHeartRate.text, power.text)
        ContentStateView(state.content, errorKind: .LoadProfile, retry: { send(ZonesEvent.Retry.shared) }) {
            form
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    SaveBar(changes: state) { send(ZonesEvent.Save.shared) }
                }
        }
        .unsavedEditor(
            title: Text(.zonesDefaultTitle), confirmingDiscard: state.confirmDiscard, back: { send(ZonesEvent.Back.shared) },
            discard: { send(ZonesEvent.Discard.shared) }, keepEditing: { send(ZonesEvent.KeepEditing.shared) }
        )
    }

    private var form: some View {
        Form {
            FormErrorSection(state.error)
            Section {
                threshold(.ThresholdHeartRate, label: .zonesThresholdHeartRate, model: thresholdHeartRate, field: state.thresholdHeartRate)
                threshold(.MaxHeartRate, label: .zonesMaxHeartRate, model: maxHeartRate, field: state.maxHeartRate)
                threshold(.RestingHeartRate, label: .zonesRestingHeartRate, model: restingHeartRate, field: state.restingHeartRate)
                threshold(.Power, label: .zonesFtp, model: power, field: state.functionalThresholdPower)
            } header: {
                SectionHeader(.zonesThresholdsHeading, help: .zonesDefaultHelp)
            } footer: {
                Text(.zonesAutoUpdateHelp)
            }
            Section {
                ZoneRows.KindGroup(
                    kind: .HeartRate, model: state.heartRateModel, models: state.heartRateModels.elements(as: ZoneModel.self),
                    zones: state.heartRateZones?.elements(as: Zone.self), paceUnit: .PerKilometer, enabled: state.loaded,
                    isExpanded: .strip(.HeartRate, of: $open)
                ) { send(ZonesEvent.HeartRateModelChanged(token: $0)) }
                ZoneRows.KindGroup(
                    kind: .Power, model: state.powerModel, models: state.powerModels.elements(as: ZoneModel.self),
                    zones: state.powerZones?.elements(as: Zone.self), paceUnit: .PerKilometer, enabled: state.loaded,
                    isExpanded: .strip(.Power, of: $open)
                ) { send(ZonesEvent.PowerModelChanged(token: $0)) }
            } header: {
                SectionHeader(.zonesSetsHeading)
            }
        }
        .disabled(state.saving)
    }

    /// A threshold's row, in the error colour with what it takes under it while its text isn't a value it takes, and whether imports may
    /// update it.
    @ViewBuilder private func threshold(
        _ threshold: ZoneThreshold, label: LocalizedStringResource, model: TextFieldModel, field: KotlinTextFieldState
    ) -> some View {
        AppTextField(
            label: label, model: model, state: field, layout: .row, options: ThresholdFields.options(threshold),
            supportingText: state.problem(threshold: threshold, text: model.text).map { AppStrings.string($0) },
            isError: !state.isValid(threshold: threshold, text: model.text))
        Toggle(
            isOn: Binding(
                get: { state.autoUpdates(threshold: threshold) },
                set: { send(ZonesEvent.AutoUpdateChanged(threshold: threshold.token, enabled: $0)) })
        ) {
            Text(.zonesAutoUpdate)
        }
        // Named by its threshold, so VoiceOver tells the four switches apart.
        .accessibilityLabel(Text(ZoneTexts.shared.autoUpdateName(threshold: threshold)))
        .disabled(!state.loaded)
    }

    private func send(_ event: any ZonesEvent) {
        state.eventSink(event)
    }
}

/// How the zones forms' threshold fields take text, from Kotlin's `ZoneThreshold`: digits only and at most three or four for heart
/// rates and power, on the number pad; a pace as `m:ss` on the numbers-and-punctuation keyboard.
enum ThresholdFields {
    static func rules(_ threshold: ZoneThreshold) -> TextFieldRules {
        TextFieldRules(digitsOnly: threshold.digitsOnly, maxLength: Int(threshold.maxLength))
    }

    static func model(_ field: KotlinTextFieldState, _ threshold: ZoneThreshold) -> TextFieldModel {
        TextFieldModel(field, rules: rules(threshold))
    }

    static func options(_ threshold: ZoneThreshold) -> TextFieldOptions {
        TextFieldOptions(
            keyboard: threshold.digitsOnly ? .numberPad : .numbersAndPunctuation, capitalization: .never, autocorrection: false)
    }
}

#if DEBUG
    #Preview("Default zones") {
        SamplePages(Samples.zones) { state in NavigationStack { ZonesView(state: state) } }
    }

    #Preview("Default zones, beyond the shared samples") {
        SamplePages(Samples.zonesVariants) { state in NavigationStack { ZonesView(state: state) } }
    }
#endif
