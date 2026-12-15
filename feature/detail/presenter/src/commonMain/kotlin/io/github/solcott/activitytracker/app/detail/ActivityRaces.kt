package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The Race cards on the athlete's own activity (segments/race-boards, design 3B): the races it finished, each with the choice to be shown
 * on its results, written through the same [RaceOptInRepository] as the race page's RSVP bar and the board's notice.
 */
internal class ActivityRaces(
    val cards: ImmutableList<ActivityRaceCard>,
    val refused: Boolean,
    val canChoose: Boolean,
    val error: UiError?,
    val on: (ActivityDetailEvent) -> Unit,
)

/**
 * [activity]'s races when it's the viewer's [own] (the AppView serves `viewer.races` to its author alone, and nothing here shows them to
 * anyone else), each shown as this session last chose it or as served. A choice refused for the session's scope undoes itself and shows the
 * sign-in-again note; any other failure is [ActivityRaces.error].
 */
@Composable
@Suppress("LongParameterList") // The activity, whose it is, and what the cards act through.
internal fun rememberActivityRaces(
    activity: ActivityView?,
    own: Boolean,
    races: RaceOptInRepository,
    auth: AuthRepository,
    flights: SingleFlight,
    navigator: Navigator,
): ActivityRaces {
    val served = activity?.viewer?.races.orEmpty().takeIf { own }.orEmpty()
    // Read so a choice made here, or on the race page or its board, shows at once.
    val choices by races.choices.collectAsState()
    var refused by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val shown = served.map { race ->
        choices.let { race to races.shownOn(race.event, race.shownOnResults, race.optIn) }
    }
    val cards = shown.map { (race, choice) ->
        ActivityRaceCard(race, choice.shown, choosing = flights.isRunning(RaceChoosing(race.event.value)))
    }
    val on: (ActivityDetailEvent) -> Unit = { event ->
        when (event) {
            is ActivityDetailEvent.OpenRace ->
                AtUri(event.event).let { uri -> uri.rkey?.let { navigator.goTo(ClubEventScreen(uri.authority, it)) } }

            is ActivityDetailEvent.ShowOnResults -> {
                val current = shown.firstOrNull { (race, _) -> race.event.value == event.event }
                if (current != null) {
                    refused = false
                    error = null
                    flights.launch(RaceChoosing(event.event)) {
                        runSuspendCatching { races.setShown(current.first.event, event.shown, current.second.record) }
                            .onFailure { failure ->
                                val shownError = uiErrorOf(UiError.Kind.SaveRaceChoice, failure)
                                if (shownError.kind == UiError.Kind.SignInAgain) refused = true else error = shownError
                            }
                    }
                }
            }

            ActivityDetailEvent.SignInAgain -> flights.launch(ActivityDetailEvent.SignInAgain) { auth.signInAgain() }

            else -> Unit
        }
    }
    return ActivityRaces(cards.toImmutableList(), refused, races.canChoose, error, on)
}

/** A choice to be shown on [event]'s results on its way. */
private data class RaceChoosing(val event: String)
