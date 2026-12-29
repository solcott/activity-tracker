package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Where the athlete shows in their clubs (clubs/club-feed, clubs/club-stats): a page of Settings holding the default new activities start
 * from and whether club stats list them at all, then a strip per club the athlete is in with its Feed and Stats switches. Each is saved at
 * once, and a failed save shows the earlier value with what failed.
 */
@CircuitSerializable(SessionScope::class) data object ClubsSettingsScreen : SettingsPage

/**
 * One of the athlete's clubs: whether its feed shows their activities, whether its stats list them (when stats list them at all), and, for
 * a club that shows its members ([membersShown]), whether non-members see them in its member list ([toNonMembers]). [club] is the club as
 * the AppView lists it, whose avatar leads the strip as it leads the club's row everywhere else (redesign-club-management D7); null in rows
 * built without one.
 */
@Immutable
data class ClubFeedChoiceRow(
    val did: String,
    val name: String,
    val avatar: String?,
    val shown: Boolean,
    val listed: Boolean = true,
    val membersShown: Boolean = false,
    val toNonMembers: Boolean = false,
    val club: ClubViewBasic? = null,
)

@Immutable
data class ClubsSettingsState(
    /** The athlete's clubs, each with its switch as chosen now (a save running shows its new value). */
    val clubs: ContentState<ImmutableList<ClubFeedChoiceRow>> = ContentState(persistentListOf()),
    /** Whether new activities start shown in club feeds; null while it's unknown (not read yet, or unreadable). */
    val showByDefault: Boolean? = null,
    /** Whether club stats list the athlete at all; null while it's unknown. Off, no club's stats list them, whatever each club's switch. */
    val listedInStats: Boolean? = null,
    /** Whether this session can save the choices: false for one signed in before its `space:` grant listed them. */
    val canUse: Boolean = true,
    /** Whether a save of any choice is running: one at a time, so a failure can show the value before it. */
    val saving: Boolean = false,
    /** Why the last save failed; the switch it was about is back at its earlier value. */
    val error: UiError? = null,
    /** Whether a saved change is still waiting to upload: it shows here, and to the AppView once it's sent (data/outbox). */
    val saveWaiting: Boolean = false,
    /** Each club's Calendar feed (clubs/club-events). */
    val calendarFeeds: CalendarFeedFields = CalendarFeedFields(),
    /** Why the choices couldn't be read, which are then left out rather than shown off; RetryChoices reads them again. */
    val readError: UiError? = null,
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

    /** Whether "List me in club stats" can be changed now. */
    val canChangeStatsDefault: Boolean
        get() = canUse && listedInStats != null && !saving

    /** Whether each club's Stats switch can be changed now: not while stats list the athlete nowhere, which the switch says instead. */
    val canChangeClubStats: Boolean
        get() = canChangeClubs && listedInStats != false

    /** Whether [row]'s club stats list the athlete, counting the default: what its Stats switch and summary show. */
    fun listedIn(row: ClubFeedChoiceRow): Boolean = listedInStats != false && row.listed

    /** Whether [row]'s strip offers Show me to non-members: only for a club that shows its members. */
    fun offersNonMembers(row: ClubFeedChoiceRow): Boolean = row.membersShown
}

sealed interface ClubsSettingsEvent {
    data object Back : ClubsSettingsEvent

    /** Starts new activities shown in club feeds, or kept off them. */
    data class ShowByDefaultChanged(val show: Boolean) : ClubsSettingsEvent

    /** Shows the athlete's activities, past and future, in [club]'s feed, or keeps all of them off it. */
    data class ClubShownChanged(val club: String, val show: Boolean) : ClubsSettingsEvent

    /** Lists the athlete in every club's stats they haven't left one by one, or in none. */
    data class ListedInStatsChanged(val listed: Boolean) : ClubsSettingsEvent

    /** Lists the athlete in [club]'s totals and leaderboard, or leaves them out of both. */
    data class ClubListedChanged(val club: String, val listed: Boolean) : ClubsSettingsEvent

    /** Shows the athlete to non-members in [club]'s member list, or doesn't. */
    data class ClubNonMembersChanged(val club: String, val shown: Boolean) : ClubsSettingsEvent

    /** Loads the clubs again after a failed load. */
    data object Retry : ClubsSettingsEvent

    /** Reads the choices again after a failed read. */
    data object RetryChoices : ClubsSettingsEvent
}

/** What Settings → Clubs says (clubs/club-feed). */
object ClubsSettingsTexts {
    val title: AppText = AppText.named("settings_clubs")
    val defaultTitle: AppText = AppText.named("settings_clubs_default")
    val defaultExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_clubs_default_line"), AppText.named("settings_clubs_default_more"))

    val statsTitle: AppText = AppText.named("settings_clubs_stats_default")
    val statsExplanation: ExplanationText
        get() = ExplanationText(AppText.named("settings_clubs_stats_default_line"), AppText.named("settings_clubs_stats_default_more"))

    /** A club strip's switches. */
    val feedSwitch: AppText = AppText.named("settings_clubs_feed")
    val statsSwitch: AppText = AppText.named("settings_clubs_stats")
    val nonMembersSwitch: AppText = AppText.named("settings_clubs_listing")

    /** Under a club's Stats switch while stats list the athlete nowhere. */
    val statsOffEverywhere: AppText = AppText.named("settings_clubs_stats_off_everywhere")

    /** A club strip's summary, naming both choices: "In feed · In stats". */
    fun clubSummary(state: ClubsSettingsState, row: ClubFeedChoiceRow): AppText =
        AppText.dotted(
            AppText.named(if (row.shown) "settings_clubs_in_feed" else "settings_clubs_not_in_feed"),
            AppText.named(if (state.listedIn(row)) "settings_clubs_in_stats" else "settings_clubs_not_in_stats"),
        )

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
