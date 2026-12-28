import SwiftUI

/// Logging an activity by hand (feed/activity-visibility, ui/card-pages), the shared activity form (`ActivityFormSections`) over the states
/// `ManualActivityPresenter` publishes: the units, distance, duration and temperature in its figures card, Photos, then the sport, title
/// and description, gear and who sees it strips, with a failed save at the top and Save in the publish bar at the bottom (`SaveBar(publishes:)`),
/// held back until a duration is entered, which its line then asks for (`ManualActivityState.canPublish`).
/// What follows a rule is Kotlin's (`ManualActivityTexts`), shared with the Compose form.
struct ManualActivityView: View {
    let state: ManualActivityState

    @State private var distance: TextFieldModel
    @State private var duration: TextFieldModel
    @State private var temperature: TextFieldModel

    init(state: ManualActivityState) {
        self.state = state
        _distance = State(initialValue: TextFieldModel(state.distance))
        _duration = State(initialValue: TextFieldModel(state.durationMinutes))
        _temperature = State(initialValue: TextFieldModel(state.temperature))
    }

    var body: some View {
        let enabled = !state.saving
        Form {
            FormFailureSection(state.error, notice: state.signInAgainNotice) { state.eventSink(ManualActivityEvent.SignInAgain.shared) }
            // The shared activity form (ui/card-pages): the typed figures in its figures card, then Photos and the strips.
            ActivityFormSections(
                title: state.title, titleHint: nil, details: state.details,
                sport: ActivityFormSport(summary: LabelText.shared.activityType(type: state.type.selected), type: state.type.selected) {
                    ActivityTypeRow(field: state.type, enabled: enabled)
                },
                sets: state.sets, gear: state.gear, visibility: state.visibility, enabled: enabled
            ) {
                figureFields
            } more: {
                EmptyView()
            }
        }
        // The publish bar (DESIGN.md "Save bar"): what it saves over the sport, audience and photos, or that a duration is needed.
        .saveBar(publishes: state, descriptions: state.details.descriptions, mentions: state.details.mentions) {
            send(ManualActivityEvent.Save.shared)
        }
        .pageTitle(Text(.manualTitle))
    }

    /// The figures the athlete types: the units, then distance, duration and temperature with the units in their labels.
    @ViewBuilder private var figureFields: some View {
        let enabled = !state.saving
        Picker(selection: Binding(get: { state.units }, set: { send(ManualActivityEvent.UnitsChanged(value: $0)) })) {
            UnitSystemChoices()
        } label: {
            EmptyView()
        }
        .pickerStyle(.segmented)
        .disabled(!enabled)
        AppTextField(
            label: ManualActivityTexts.shared.distanceLabel(units: state.units), model: distance, state: state.distance,
            layout: .row, options: TextFieldOptions(keyboard: .decimalPad)
        )
        .disabled(!enabled)
        AppTextField(
            label: .manualDurationLabel, model: duration, state: state.durationMinutes, layout: .row,
            options: TextFieldOptions(keyboard: .decimalPad)
        )
        .disabled(!enabled)
        // Not the decimal pad: some have no minus key.
        AppTextField(
            label: ManualActivityTexts.shared.temperatureLabel(units: state.units), model: temperature,
            state: state.temperature, layout: .row, options: TextFieldOptions(keyboard: .numbersAndPunctuation)
        )
        .disabled(!enabled)
    }

    private func send(_ event: any ManualActivityEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Manual entry") {
        SamplePages(Samples.manualActivity) { state in NavigationStack { ManualActivityView(state: state) } }
    }

    #Preview("Manual entry, beyond these") {
        SamplePages(Samples.manualActivityVariants) { state in NavigationStack { ManualActivityView(state: state) } }
    }
#endif
