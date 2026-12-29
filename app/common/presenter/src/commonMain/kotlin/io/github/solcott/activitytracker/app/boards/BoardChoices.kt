package io.github.solcott.activitytracker.app.boards

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.segment.BoardFilterEvent
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.LeaderboardWeightClass

/**
 * The choices a segment's boards and a race's board share: the type asked for, the scope and the brackets (segments/leaderboard-brackets).
 * Each `choose` ignores a value the boards don't know. A race board has these alone, its window being its only date range; a segment's
 * board adds its own.
 */
@Stable
open class BoardChoices(
    requested: String?,
    scope: String = LeaderboardScope.EVERYONE,
    ageGroup: String? = null,
    weightClass: String? = null,
    gender: String? = null,
) {
    /** The board type asked for; the one shown is the AppView's answer ([rememberBoardTypes]). */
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
    open val key: List<String?>
        get() = listOf(requested, scope, ageGroup, weightClass, gender)

    /** Takes the choice [event] makes; the date range and race efforts aren't among these, so theirs are ignored. */
    open fun onEvent(event: BoardFilterEvent, types: BoardTypes) {
        when (event) {
            is BoardFilterEvent.ScopeChanged -> chooseScope(event.scope)
            is BoardFilterEvent.BoardChanged -> chooseBoard(event.board, types)
            is BoardFilterEvent.AgeGroupChanged -> chooseAgeGroup(event.ageGroup)
            is BoardFilterEvent.WeightClassChanged -> chooseWeightClass(event.weightClass)
            is BoardFilterEvent.GenderChanged -> chooseGender(event.gender)
            is BoardFilterEvent.PeriodChanged,
            is BoardFilterEvent.RaceEffortsChanged -> Unit
        }
    }

    fun chooseScope(value: String) {
        if (value in LeaderboardScope.all) scope = value
    }

    /** Asks for [value] when [types] admits it. */
    fun chooseBoard(value: String, types: BoardTypes) {
        if (types.admits(value)) requested = value
    }

    fun chooseAgeGroup(value: String?) {
        if (value == null || value in LeaderboardAgeGroup.all) ageGroup = value
    }

    fun chooseWeightClass(value: String?) {
        if (value == null || value in LeaderboardWeightClass.all) weightClass = value
    }

    fun chooseGender(value: String?) {
        if (value == null || value in LeaderboardGender.all) gender = value
    }
}
