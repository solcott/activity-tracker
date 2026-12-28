package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityForm
import io.github.solcott.activitytracker.app.ui.ActivityFormSport
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.FormScaffold
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.UnitSystemPicker
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.manual_duration_label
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
        // The shared activity form (ui/card-pages): the typed figures in its figures card, then Photos and the strips.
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
            sets = state.sets,
            enabled = !state.saving,
            figureFields = {
                UnitSystemPicker(state.units, { state.eventSink(ManualActivityEvent.UnitsChanged(it)) }, Modifier.fillMaxWidth())
                AppTextField(
                    state.distance,
                    label = ManualActivityTexts.distanceLabel(state.units).string(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    state.durationMinutes,
                    label = stringResource(Res.string.manual_duration_label),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    state.temperature,
                    label = ManualActivityTexts.temperatureLabel(state.units).string(),
                    // Not Decimal: some numeric keyboards have no minus key.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
}
