package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.launchOrSignInAgain
import io.github.solcott.activitytracker.app.rememberRankBoard
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.BoardFilterEvent
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.RaceBoardFilters
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.LeaderboardWeightClass
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.uistate.Page
import kotlinx.collections.immutable.persistentListOf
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
    // While a new board loads, the type control shows the type asked for among the last types answered, so it neither blinks nor steps
    // back.
    var lastTypes by rememberRetained { mutableStateOf<RaceBoardMeta?>(null) }
    SideEffect { entries.meta?.let { lastTypes = it } }
    val types = entries.meta ?: lastTypes
    val shownType = entries.meta?.board ?: filters.requested ?: lastTypes?.board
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
                boards = types?.boards ?: persistentListOf(),
                scope = filters.scope,
                ageGroup = filters.ageGroup,
                weightClass = filters.weightClass,
                gender = filters.gender,
            ) {
                filters.onEvent(it, shownType, types?.boards.orEmpty())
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

/**
 * A race board's choices: the type asked for, the scope and the brackets (segments/leaderboard-brackets), saved across recreation. Each
 * `choose` ignores a value the board doesn't know, as the segment board's do.
 */
@Stable
internal class RaceBoardChoices(requested: String?, scope: String, ageGroup: String?, weightClass: String?, gender: String?) {
    var requested by mutableStateOf(requested)
        private set

    var scope by mutableStateOf(scope)
        private set

    var ageGroup by mutableStateOf(ageGroup)
        private set

    var weightClass by mutableStateOf(weightClass)
        private set

    var gender by mutableStateOf(gender)
        private set

    /** Every choice, for keying the board: each is its own list. */
    val key: List<String?>
        get() = listOf(requested, scope, ageGroup, weightClass, gender)

    /** The choices as the board is read with them. */
    val asked: RaceBoardFilters
        get() = RaceBoardFilters(requested, scope == LeaderboardScope.FOLLOWING, ageGroup, weightClass, gender)

    fun onEvent(event: BoardFilterEvent, shown: String?, listed: List<String>) {
        when (event) {
            // The race's window is its only range.
            is BoardFilterEvent.PeriodChanged -> Unit
            is BoardFilterEvent.ScopeChanged -> if (event.scope in LeaderboardScope.all) scope = event.scope
            is BoardFilterEvent.BoardChanged -> if (event.board != shown && event.board in listed) requested = event.board
            is BoardFilterEvent.AgeGroupChanged ->
                if (event.ageGroup == null || event.ageGroup in LeaderboardAgeGroup.all) ageGroup = event.ageGroup
            is BoardFilterEvent.WeightClassChanged ->
                if (event.weightClass == null || event.weightClass in LeaderboardWeightClass.all) weightClass = event.weightClass
            is BoardFilterEvent.GenderChanged -> if (event.gender == null || event.gender in LeaderboardGender.all) gender = event.gender
            // A race board lists only its race's finishes: it offers no race efforts chip.
            is BoardFilterEvent.RaceEffortsChanged -> Unit
        }
    }
}

@Composable
internal fun rememberRaceBoardFilters(): RaceBoardChoices =
    rememberSaveable(
        saver =
            listSaver(
                save = { listOf(it.requested, it.scope, it.ageGroup, it.weightClass, it.gender) },
                restore = { RaceBoardChoices(it[0], it[1] ?: LeaderboardScope.EVERYONE, it[2], it[3], it[4]) },
            ),
    ) {
        RaceBoardChoices(null, LeaderboardScope.EVERYONE, null, null, null)
    }
