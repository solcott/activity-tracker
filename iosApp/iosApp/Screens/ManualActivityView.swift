import SwiftUI

/// Logging an activity by hand (feed/activity-visibility, ui/card-pages), the shared activity form (`ActivityFormSections`) over the states
/// `ManualActivityPresenter` publishes: the date, start and figures in their card (`EntryFormSection`), the sport with
/// the strips it brings (a climb's crag and routes, a venue, a swim's pool, a dive's site and figures, sets), Photos, then title and description, gear and who sees it, with a failed save at the top and Save in the publish bar at the bottom (`SaveBar(publishes:)`),
/// held back until a duration is entered and every figure can be saved, which its lines then ask for (`ManualActivityState.canPublish`).
/// What follows a rule is Kotlin's (`EntryTexts`), shared with the Compose form.
struct ManualActivityView: View {
    let state: ManualActivityState

    var body: some View {
        let enabled = !state.saving
        Form {
            FormFailureSection(state.error, notice: state.signInAgainNotice) { state.eventSink(ManualActivityEvent.SignInAgain.shared) }
            // The typed figures lead the shared activity form (ui/card-pages): then the sport with its strips, Photos and the rest.
            EntryFormSection(fields: state.entry, enabled: enabled)
            ActivityFormSections(
                title: state.title, titleHint: nil, details: state.details,
                sport: ActivityFormSport(summary: LabelText.shared.activityType(type: state.type.selected), type: state.type.selected) {
                    ActivityTypeRow(field: state.type, enabled: enabled)
                },
                crag: state.crag, ticks: state.ticks, venue: state.venue, sets: state.sets, dive: state.entry.dive, pool: state.entry.pool,
                gear: state.gear, visibility: state.visibility,
                enabled: enabled)
        }
        // The publish bar (DESIGN.md "Save bar"): what it saves over the sport, audience and photos, or that a duration is needed.
        .saveBar(publishes: state, descriptions: state.details.descriptions, mentions: state.details.mentions) {
            send(ManualActivityEvent.Save.shared)
        }
        .pageTitle(Text(.manualTitle))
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
