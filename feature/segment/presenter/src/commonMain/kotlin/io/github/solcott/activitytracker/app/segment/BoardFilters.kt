package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.boards.BoardChoices
import io.github.solcott.activitytracker.app.boards.BoardTypes
import io.github.solcott.activitytracker.data.segments.LeaderboardBrackets
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardPeriod
import io.github.solcott.activitytracker.lexicon.app.MayorPeriod

/**
 * A board screen's choices (segments/segment-leaderboards, segments/segment-mayors): the shared [BoardChoices], on the board type [board],
 * plus its period, one of [kind]'s, and race efforts. It owns their events ([fields]).
 */
@Stable
internal class BoardFilters(private val kind: BoardKind, period: String, board: String?) : BoardChoices(board) {
    /** The periods offered, the same for both boards: never a value kept only for older clients. */
    private val periods: List<String> = BoardPeriod.all

    var period by mutableStateOf(period)
        private set

    /** Whether a raced segment's leaderboard hides race efforts (segments/segment-leaderboards); kept for the visit with the rest. */
    var raceEffortsHidden by mutableStateOf(false)
        private set

    val brackets: LeaderboardBrackets
        get() = LeaderboardBrackets(ageGroup, weightClass, gender)

    override val key: List<String?>
        get() = listOf(period, scope, requested, ageGroup, weightClass, gender, raceEffortsHidden.toString())

    /**
     * The choices as the state shows them, with [types] the board's type control and [raced] whether the segment offers the race efforts
     * chip; their events come back here.
     */
    fun fields(types: BoardTypes, raced: Boolean = false): BoardFilterFields =
        BoardFilterFields(
            kind,
            period,
            scope,
            types.shown,
            types.listed,
            ageGroup,
            weightClass,
            gender,
            raced = raced,
            raceEffortsHidden = raceEffortsHidden,
        ) {
            onEvent(it, types)
        }

    override fun onEvent(event: BoardFilterEvent, types: BoardTypes) {
        when (event) {
            is BoardFilterEvent.PeriodChanged -> choosePeriod(event.period)
            is BoardFilterEvent.RaceEffortsChanged -> chooseRaceEffortsHidden(event.hidden)
            else -> super.onEvent(event, types)
        }
    }

    fun choosePeriod(value: String) {
        if (value in periods) period = value
    }

    /** Hides race efforts or shows them; only a leaderboard has them. */
    fun chooseRaceEffortsHidden(hidden: Boolean) {
        if (kind == BoardKind.Leaderboard) raceEffortsHidden = hidden
    }
}

/**
 * [BoardFilters] for a [kind] board starting on its default period, every athlete, the board type [board] and no brackets, saved across
 * recreation.
 */
@Composable
internal fun rememberBoardFilters(kind: BoardKind, board: String?): BoardFilters =
    rememberSaveable(saver = boardFiltersSaver(kind)) { BoardFilters(kind, defaultPeriod(kind), board) }

/** The period a [kind] board opens on. */
private fun defaultPeriod(kind: BoardKind): String = if (kind == BoardKind.Mayors) MayorPeriod.LAST_90_DAYS else LeaderboardPeriod.ALL_TIME

private fun boardFiltersSaver(kind: BoardKind): Saver<BoardFilters, Any> =
    mapSaver(
        save = {
            mapOf(
                "period" to it.period,
                "scope" to it.scope,
                "requested" to it.requested,
                "ageGroup" to it.ageGroup,
                "weightClass" to it.weightClass,
                "gender" to it.gender,
                "raceEffortsHidden" to it.raceEffortsHidden,
            )
        },
        restore = { saved ->
            BoardFilters(kind, saved["period"] as String, saved["requested"] as String?).apply {
                chooseScope(saved["scope"] as String)
                chooseAgeGroup(saved["ageGroup"] as String?)
                chooseWeightClass(saved["weightClass"] as String?)
                chooseGender(saved["gender"] as String?)
                chooseRaceEffortsHidden(saved["raceEffortsHidden"] as Boolean? ?: false)
            }
        },
    )
