package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The signed-in athlete's account and preferences: a grouped list whose rows open Settings' pages (ui/settings-layout). On a wide window
 * the navigation shell lays it out beside the page it opened.
 */
@CircuitSerializable(SessionScope::class) data object SettingsScreen : Screen

@Immutable
data class SettingsState(
    /** The signed-in handle, the Account row's title. */
    val handle: String,
    /** The Account page would offer Sign in again: the row says so. */
    val needsSignIn: Boolean,
    val units: UnitSystem,
    val saving: Boolean,
    val error: UiError?,
    /** Who new activities are shown to unless the athlete chooses otherwise, a `Visibility` value; null until read. */
    val defaultActivityVisibility: String? = null,
    /** How many privacy zones the athlete keeps; null until read. */
    val privacyZoneCount: Int? = null,
    /** Whether the start and end of every route are hidden. */
    val hidesRouteEnds: Boolean = false,
    /** Whether segment matching is on; null while it's unknown (not read yet, or unreadable). */
    val segmentMatching: Boolean? = null,
    /** Whether new activities start shown in club feeds (clubs/club-feed); null while it's unknown (not read yet, or unreadable). */
    val clubsShownByDefault: Boolean? = null,
    /** AI use's row summary (profile/ai-preference): Allowed, Not allowed, Mixed or No preference; null until read. */
    val aiUse: AppText? = null,
    /** Organization's row summary (clubs/organization-accounts): its kind, or "Not an organization"; null until the profile is read. */
    val organization: AppText? = null,
    /**
     * Sensors' row summary, the sensors paired on this phone (record/sensors); null where the phone reads none (desktop and web), which
     * leaves the row and its search entry out.
     */
    val sensors: AppText? = null,
    /** The athlete is a moderator or admin on the app's labeler team: desktop and web offer Moderation. */
    val canModerate: Boolean = false,
    /**
     * Whether the athlete's Public activities and posts open for people who aren't signed in (profile/signed-out-visibility); null while
     * unknown, when the switch isn't shown.
     */
    val signedOutShown: Boolean? = null,
    /** Whether their Bluesky profile's `!no-unauthenticated` self-label hides them signed out whatever the switch says. */
    val bskyHidesSignedOut: Boolean = false,
    val savingSignedOut: Boolean = false,
    /**
     * Who can mention the athlete (graph/mention-policy), drawn as the choice it is and changed with [SettingsEvent.Choose]; null while
     * unknown, when the row isn't shown.
     */
    val mentions: SettingsMatch.Choice? = null,
    /** Whether sign-in on this device also searches Bluesky (auth/handle-typeahead); null until read. */
    val blueskySearch: Boolean? = null,
    /** The athlete's display name, the account card's title; null until read, or without one (the card shows the handle). */
    val displayName: String? = null,
    /** The athlete's avatar, on the account card. */
    val avatar: String? = null,
    /** What is typed in Search settings (ui/settings-search). */
    val search: TextFieldState = textFieldStateOf(),
    /**
     * The settings matching [search], grouped by page in the list's order; null while nothing is typed, when the list shows, and empty when
     * nothing matches.
     */
    val results: ImmutableList<SettingsResultGroup>? = null,
    /** Why the privacy choices kept in the athlete's profile couldn't be read, which leaves them out; Retry reads them again. */
    val readError: UiError? = null,
    val eventSink: (SettingsEvent) -> Unit,
) : CircuitUiState {
    /** The account card's title: the display name, else the handle. */
    val accountName: String
        get() = shownName(displayName, handle)
}

sealed interface SettingsEvent {
    data object Back : SettingsEvent

    /** Reads the settings again after a failed read. */
    data object Retry : SettingsEvent

    data class UnitsChanged(val units: UnitSystem) : SettingsEvent

    /** A row: opens [page] in place of whichever page Settings has open. */
    data class Open(val page: SettingsPage) : SettingsEvent

    data object OpenModeration : SettingsEvent

    /** The "Show to people who aren't signed in" switch, flipped. */
    data class SignedOutShownChanged(val shown: Boolean) : SettingsEvent

    /** The "Search Bluesky when signing in" switch, flipped (auth/handle-typeahead). */
    data class BlueskySearchChanged(val on: Boolean) : SettingsEvent

    /**
     * The shown words of [SettingsIndex.searchTexts], resolved by the UI in order, which typed words are matched against; sent again when
     * the language changes.
     */
    @Immutable
    class SearchWords(words: List<String>) : SettingsEvent {
        // A plain list in, so Swift can pass its array; kept immutable, as a contract's fields are.
        val words: ImmutableList<String> = words.toImmutableList()
    }

    /** Opens the page a [SettingsMatch.Page] with [key] names. */
    data class OpenMatch(val key: String) : SettingsEvent

    /** Turns the switch a [SettingsMatch.Toggle] with [key] is [on] or off, as its page does. */
    data class Toggle(val key: String, val on: Boolean) : SettingsEvent

    /**
     * Chooses [choice] (one of its options' keys) for the [SettingsMatch.Choice] with [key], as its page does: one a search found, or the
     * list's own [SettingsState.mentions].
     */
    data class Choose(val key: String, val choice: String) : SettingsEvent

    /** Empties Search settings, showing the list again. */
    data object ClearSearch : SettingsEvent
}
