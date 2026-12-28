package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.edit.ActivityTextLimits
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.textfield.TextFieldState

/** Log an activity without GPS (also handy for testing on web and simulators). */
@CircuitSerializable(SessionScope::class) data object ManualActivityScreen : Screen

@Immutable
data class ManualActivityState(
    val type: ActivityTypeField,
    val title: TextFieldState,
    /** What the athlete writes about it (blank saves none) and its photos, as the shared activity form takes them. */
    val details: ActivityDetailsFields,
    /** In kilometers or miles, per [units]. */
    val distance: TextFieldState,
    val durationMinutes: TextFieldState,
    /** In °C or °F, per [units]. Optional. */
    val temperature: TextFieldState,
    /** Units for this form's entries; starts at the athlete's preference. */
    val units: UnitSystem,
    val saving: Boolean,
    val error: UiError?,
    /** Who may see the activity and each detail category; starts at the athlete's defaults. */
    val visibility: VisibilityFields = VisibilityFields(),
    /** The gear used; starts at the athlete's defaults for the type. */
    val gear: GearField = GearField(),
    /** The sets typed so far, in [units] (feed/set-editor); null for a sport without sets while there are none. */
    val sets: SetsField? = null,
    /**
     * A duration above zero is entered. The presenter fills it from [durationMinutes] as it changes, so a new state follows typing (a
     * native Save redraws only on one).
     */
    val durationEntered: Boolean = (parseDecimal(durationMinutes.text.toString()) ?: 0.0) > 0,
    /**
     * The title and description fit their limits ([ActivityTextLimits]). The presenter fills it from them as they change, so a new state
     * follows typing over or back under a limit (a native Save redraws only on one).
     */
    val textsFit: Boolean = ActivityTextLimits.fits(title.text.toString(), details.description.text.toString()),
    val eventSink: (ManualActivityEvent) -> Unit,
) : CircuitUiState, PublishesNew {
    /** A save refused for a permission the session lacks, as a notice with Sign in again ([ManualActivityEvent.SignInAgain]); else null. */
    val signInAgainNotice: SignInAgainNotice?
        get() = SignInAgainNotice.forFailure(error)

    val valid: Boolean
        get() = durationEntered && textsFit

    /** Save can be pressed: a duration is entered, the title and description fit, and nothing is saving. */
    val canSave: Boolean
        get() = valid && !saving

    /** The description, for Swift, whose export leaves out a member named `description` (dev/ios-swift-interop). */
    val about: TextFieldState
        get() = details.about

    /** The bar (DESIGN.md "Save bar"): "Saves to your log". */
    override val publishTitle: AppText
        get() = ActivityFormTexts.publishTitle

    /** The sport, who sees it and how many photos, or, until a duration is entered, that one is needed. */
    override val publishLine: AppText
        get() =
            if (durationEntered) {
                ActivityFormTexts.publishLine(type.selected, visibility.activity, details.media.size)
            } else {
                ManualActivityTexts.needsDuration
            }

    override val publishLabel: AppText
        get() = LabelText.save(saving)

    override val publishing: Boolean
        get() = saving

    override val canPublish: Boolean
        get() = canSave
}

/** What manual entry says (dev/shared-display-text), chosen here for the shared and the native form. */
object ManualActivityTexts {
    /** Why Save waits: "Enter a duration to save". */
    val needsDuration: AppText
        get() = AppText.named("manual_publish_needs_duration")

    /** The distance field's label, in kilometers or miles. */
    fun distanceLabel(units: UnitSystem): AppText =
        when (units) {
            UnitSystem.Metric -> AppText.named("manual_distance_label_km")
            UnitSystem.Imperial -> AppText.named("manual_distance_label_mi")
        }

    /** The temperature field's label, in °C or °F. */
    fun temperatureLabel(units: UnitSystem): AppText =
        when (units) {
            UnitSystem.Metric -> AppText.named("manual_temperature_label_c")
            UnitSystem.Imperial -> AppText.named("manual_temperature_label_f")
        }
}

sealed interface ManualActivityEvent {
    /** Sign in again, from the notice a refused save shows. */
    data object SignInAgain : ManualActivityEvent

    data class UnitsChanged(val value: UnitSystem) : ManualActivityEvent

    data object Save : ManualActivityEvent

    data object Back : ManualActivityEvent
}
