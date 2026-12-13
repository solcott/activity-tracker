package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.Reload
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

/**
 * The wide feed's side column (feed/feed-cards): Coming up and the athlete's clubs, read only once a UI has said it shows the column
 * ([shown]), so a phone makes no request, and kept from then on, so a column that goes and comes back with the window shows at once.
 */
internal class FeedSideHolder(val state: FeedSide, private val wanted: MutableState<Boolean>, private val reload: Reload) {
    /** Says whether a UI shows the column now; the first time it does, the loads start. */
    fun shown(shown: Boolean) {
        if (shown) wanted.value = true
    }

    /** Reads both again, from Coming up's Retry or the feed's Refresh; nothing while the column has never shown. */
    fun retry() {
        if (wanted.value) reload.retry()
    }
}

@Composable
internal fun rememberFeedSide(clubs: ClubRepository, events: ClubEventRepository): FeedSideHolder {
    val wanted = rememberRetained { mutableStateOf(false) }
    val reload = rememberReload()
    val find = rememberTextFieldState()
    val load = wanted.value
    val upcoming =
        produceRetainedContentState<ImmutableList<UpcomingClubEvent>>(persistentListOf(), load, reload.key) {
            if (!load) emptyFlow()
            else events.upcoming().map { outcome -> outcome.mapData { it.take(FeedSideTexts.COMING_UP).toImmutableList() } }
        }
    val clubList =
        produceRetainedContentState<ImmutableList<ClubViewBasic>>(persistentListOf(), load, reload.key) {
            if (!load) emptyFlow() else clubs.myClubsOutcome().map { outcome -> outcome.mapData { it.toImmutableList() } }
        }
    return FeedSideHolder(FeedSide(upcoming, clubList, find), wanted, reload)
}
