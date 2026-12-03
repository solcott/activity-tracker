package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Whether the athlete's activities show in club feeds (clubs/club-feed): a page of Settings holding the default new activities start from,
 * then a switch per club the athlete is in. Each is saved at once, and a failed save shows the earlier value with what failed.
 */
@CircuitSerializable(SessionScope::class) data object ClubsSettingsScreen : SettingsPage

/** One of the athlete's clubs, and whether its feed shows their activities. */
@Immutable data class ClubFeedChoiceRow(val did: String, val name: String, val avatar: String?, val shown: Boolean)

@Immutable
data class ClubsSettingsState(
    /** The athlete's clubs, each with its switch as chosen now (a save running shows its new value). */
    val clubs: ContentState<ImmutableList<ClubFeedChoiceRow>> = ContentState(persistentListOf()),
    /** Whether new activities start shown in club feeds; null while it's unknown (not read yet, or unreadable). */
    val showByDefault: Boolean? = null,
    /** Whether this session can save the choices: false for one signed in before its `space:` grant listed them. */
    val canUse: Boolean = true,
    /** Whether a save of any choice is running: one at a time, so a failure can show the value before it. */
    val saving: Boolean = false,
    /** Why the last save failed; the switch it was about is back at its earlier value. */
    val error: UiError? = null,
    val eventSink: (ClubsSettingsEvent) -> Unit = {},
) : CircuitUiState {
    /**
     * The loaded clubs, typed: Swift reads them here (dev/ios-swift-interop). Through [clubs]' erased value a list reaches Swift as a Swift
     * array, and an empty one can't be read at all.
     */
    val rows: ImmutableList<ClubFeedChoiceRow>
        get() = clubs.data

    /** The default's switch: on unless the athlete keeps activities off club feeds, so on too while the choice is unknown. */
    val defaultSwitchOn: Boolean
        get() = showByDefault != false

    /** Whether the default can be changed now: a session that can use it, the choice read, and no save running. */
    val canChangeDefault: Boolean
        get() = canUse && showByDefault != null && !saving

    /**
     * Whether a club's switch can be changed now: as [canChangeDefault]. Until the choices are read, a switch shows on whatever another
     * device saved, so it isn't offered.
     */
    val canChangeClubs: Boolean
        get() = canChangeDefault
}

sealed interface ClubsSettingsEvent {
    data object Back : ClubsSettingsEvent

    /** Starts new activities shown in club feeds, or kept off them. */
    data class ShowByDefaultChanged(val show: Boolean) : ClubsSettingsEvent

    /** Shows the athlete's activities, past and future, in [club]'s feed, or keeps all of them off it. */
    data class ClubShownChanged(val club: String, val show: Boolean) : ClubsSettingsEvent

    /** Loads the clubs again after a failed load. */
    data object Retry : ClubsSettingsEvent
}

/** What Settings → Clubs says (clubs/club-feed). */
object ClubsSettingsTexts {
    val title: AppText = AppText.named("settings_clubs")
    val defaultTitle: AppText = AppText.named("settings_clubs_default")
    val defaultExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_clubs_default_line"), AppText.named("settings_clubs_default_more"))

    val clubsHeading: AppText = AppText.named("settings_clubs_yours")
    val clubsNote: AppText = AppText.named("settings_clubs_yours_note")
    val noClubs: AppText = AppText.named("settings_clubs_none")

    /** What stands in for the default's explanation while it applies: to sign in again, or that it is saving; else null. */
    fun status(state: ClubsSettingsState): AppText? =
        when {
            !state.canUse -> AppText.named("settings_clubs_sign_in_again")
            state.saving -> AppText.named("settings_saving")
            else -> null
        }

    /** The Settings list's line under Clubs: whether new activities start shown in club feeds; null while unknown. */
    fun summary(showByDefault: Boolean?): AppText? = showByDefault?.let {
        AppText.named(if (it) "settings_clubs_summary_shown" else "settings_clubs_summary_hidden")
    }
}
