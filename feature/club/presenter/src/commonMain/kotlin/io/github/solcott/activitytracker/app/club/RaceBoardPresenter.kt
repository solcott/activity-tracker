package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.boards.BoardChoices
import io.github.solcott.activitytracker.app.boards.BoardTypes
import io.github.solcott.activitytracker.app.boards.rememberBoardTypes
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.launchOrSignInAgain
import io.github.solcott.activitytracker.app.rememberRankBoard
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.RaceBoardFilters
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.uistate.Page
import kotlinx.collections.immutable.toImmutableList

/**
 * A race's board (segments/race-boards, design 2A): the racers who chose to be shown, fastest first, a page at a time, under the segment
 * board's chips (type, Following, brackets), each choice its own list; the viewer's own place pinned with its gap to first; and, for a
 * viewer with a finish who isn't shown, the notice whose Show me writes their choice through the outbox, shown at once.
 */
@CircuitInject(RaceBoardScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList") // Metro injects each repository.
fun RaceBoardPresenter(
    screen: RaceBoardScreen,
    navigator: Navigator,
    races: RaceOptInRepository,
    events: ClubEventRepository,
    clubs: ClubRepository,
    auth: AuthRepository,
): RaceBoardState {
    val uri = screen.uri
    val flights = rememberSingleFlight()
    val filters = rememberRaceBoardFilters()
    val board =
        rememberRankBoard(uri, filters.key, viewerOf = { _: RaceBoardMeta -> null }, athleteOf = RaceEntry::athlete) { cursor ->
            outcomeOf {
                val page = races.board(uri, filters.asked, cursor)
                Page(page.entries, RaceBoardMeta(page.viewer, page.board, page.boards.orEmpty().toImmutableList()), page.cursor)
            }
        }
    val entries = board.entries
    val types = rememberBoardTypes(entries.meta?.let { BoardTypes(it.board, it.boards) }, filters.requested)
    // A race with no finishes to list serves no type: the one asked for still shows.
    val shownType = types.shown ?: filters.requested
    val choices by races.choices.collectAsState()
    val served = entries.meta?.viewer
    val choice = choices.let { races.shownOn(uri, served?.shownOnResults == true, served?.optIn) }
    var refused by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }

    return RaceBoardState(
        name = rememberShownName(screen.name, uri) { events.event(uri).event.name },
        filters =
            RaceBoardFilterFields(
                board = shownType,
                boards = types.listed,
                scope = filters.scope,
                ageGroup = filters.ageGroup,
                weightClass = filters.weightClass,
                gender = filters.gender,
            ) {
                filters.onEvent(it, BoardTypes(shownType, types.listed))
            },
        entries = entries,
        viewerDid = clubs.athlete.value,
        shown = choice.shown,
        choosing = flights.isRunning(RaceBoardEvent.ShowMe),
        refused = refused,
        error = error,
        canChoose = races.canChoose,
    ) { event ->
        when (event) {
            RaceBoardEvent.Back -> navigator.pop()
            RaceBoardEvent.LoadMore -> board.loadMore()
            RaceBoardEvent.Retry -> board.retry()
            is RaceBoardEvent.OpenActivity -> navigator.goTo(ActivityDetailScreen(event.uri.value))
            RaceBoardEvent.ShowMe -> {
                refused = false
                error = null
                flights.launchOrSignInAgain(event, UiError.Kind.SaveRaceChoice, { refused = true }, { error = it }) {
                    races.setShown(uri, true, choice.record)
                }
            }
            RaceBoardEvent.SignInAgain -> flights.launch(RaceBoardEvent.SignInAgain) { auth.signInAgain() }
        }
    }
}

/** The choices as the board is read with them. */
private val BoardChoices.asked: RaceBoardFilters
    get() = RaceBoardFilters(requested, scope == LeaderboardScope.FOLLOWING, ageGroup, weightClass, gender)

/** A race board's choices, the shared [BoardChoices] alone, saved across recreation. */
@Composable
private fun rememberRaceBoardFilters(): BoardChoices =
    rememberSaveable(
        saver =
            listSaver(
                save = { listOf(it.requested, it.scope, it.ageGroup, it.weightClass, it.gender) },
                restore = { BoardChoices(it[0], it[1] ?: LeaderboardScope.EVERYONE, it[2], it[3], it[4]) },
            ),
    ) {
        BoardChoices(requested = null)
    }
