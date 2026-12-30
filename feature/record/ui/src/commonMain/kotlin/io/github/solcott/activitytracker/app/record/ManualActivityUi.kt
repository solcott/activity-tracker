package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityForm
import io.github.solcott.activitytracker.app.ui.ActivityFormSport
import io.github.solcott.activitytracker.app.ui.EntryFigures
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.FormScaffold
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.manual_title
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

@CircuitInject(ManualActivityScreen::class, SessionScope::class)
@Composable
fun ManualActivityUi(state: ManualActivityState, modifier: Modifier = Modifier) {
    FormScaffold(
        title = stringResource(Res.string.manual_title),
        onBack = { state.eventSink(ManualActivityEvent.Back) },
        publishes = state,
        onPublish = { state.eventSink(ManualActivityEvent.Save) },
        modifier = modifier,
        descriptions = state.details.descriptions,
        mentions = state.details.mentions,
    ) {
        // A failed save at the top, as every form says one (DESIGN.md "Save bar").
        // A save refused for a permission the session lacks offers Sign in again; any other failure is the error's text.
        state.signInAgainNotice?.let { SignInAgainNoticeUi(it, { state.eventSink(ManualActivityEvent.SignInAgain) }) }
            ?: state.error?.let { ErrorText(it) }
        // The shared activity form (ui/card-pages): the typed figures in its figures card, then the sport with the strips it brings, Photos
        // and the rest.
        ActivityForm(
            title = state.title,
            titlePlaceholder = null,
            details = state.details,
            sport =
                ActivityFormSport(LabelText.activityType(state.type.selected), type = state.type.selected) {
                    ActivityTypePicker(state.type, enabled = !state.saving)
                },
            gear = state.gear,
            visibility = state.visibility,
            crag = state.crag,
            ticks = state.ticks,
            venue = state.venue,
            sets = state.sets,
            dive = state.entry.dive,
            pool = state.entry.pool,
            enabled = !state.saving,
            figureFields = { EntryFigures(state.entry, enabled = !state.saving) },
        )
    }
}
