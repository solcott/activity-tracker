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
import io.github.solcott.activitytracker.textfield.TextFieldState

/** Log an activity without GPS (also handy for testing on web and simulators). */
@CircuitSerializable(SessionScope::class) data object ManualActivityScreen : Screen

@Immutable
data class ManualActivityState(
    val type: ActivityTypeField,
    val title: TextFieldState,
    /** What the athlete writes about it (blank saves none) and its photos, as the shared activity form takes them. */
    val details: ActivityDetailsFields,
    /** When it happened and its figures; its units start at the athlete's preference (record/manual-entry). */
    val entry: EntryFields,
    val saving: Boolean,
    val error: UiError?,
    /** Who may see the activity and each detail category; starts at the athlete's defaults. */
    val visibility: VisibilityFields = VisibilityFields(),
    /** The gear used; starts at the athlete's defaults for the type. */
    val gear: GearField = GearField(),
    /** The sets typed so far, in [units] (feed/set-editor); null for a sport without sets while there are none. */
    val sets: SetsField? = null,
    /** The crag of a climb (sites/crags); null for another sport. */
    val crag: CragField? = null,
    /** The routes climbed (climbing/route-ticks); null for a sport that takes no ticks. */
    val ticks: TicksField? = null,
    /** The venue of an indoor session (sites/venues); null for a sport no venue facility admits. */
    val venue: VenueField? = null,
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
        get() = entry.complete && textsFit

    /** Save can be pressed: a duration is entered and every figure fits, the title and description fit, and nothing is saving. */
    val canSave: Boolean
        get() = valid && !saving && !visibility.mustChoose

    /** The description, for Swift, whose export leaves out a member named `description` (dev/ios-swift-interop). */
    val about: TextFieldState
        get() = details.about

    /** The bar (DESIGN.md "Save bar"): "Saves to your log", or "Can't save yet" while a figure can't be saved as typed. */
    override val publishTitle: AppText
        get() = if (entry.hasProblem) EntryTexts.cantSave else ActivityFormTexts.publishTitle(visibility)

    /** The sport, who sees it and how many photos, or what to check or enter first. */
    override val publishLine: AppText
        get() = entry.blocked ?: ActivityFormTexts.publishLine(type.selected, visibility, details.media.size)

    override val publishLabel: AppText
        get() = LabelText.save(saving)

    override val publishing: Boolean
        get() = saving

    override val canPublish: Boolean
        get() = canSave
}

sealed interface ManualActivityEvent {
    /** Sign in again, from the notice a refused save shows. */
    data object SignInAgain : ManualActivityEvent

    data object Save : ManualActivityEvent

    data object Back : ManualActivityEvent
}
