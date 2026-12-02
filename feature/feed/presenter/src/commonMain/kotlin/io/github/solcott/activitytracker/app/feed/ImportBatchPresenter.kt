package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.calendar.RangePick
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate

@CircuitInject(ImportBatchScreen::class, SessionScope::class)
@Composable
fun ImportBatchPresenter(
    screen: ImportBatchScreen,
    navigator: Navigator,
    feed: FeedRepository,
    activities: ActivityRepository,
    profiles: ProfileRepository,
): ImportBatchState {
    val page =
        rememberRetainedPaging(screen, idOf = { activity: ActivityView -> activity.uri }) { cursor ->
            flow { emit(feed.importBatchPage(screen.actor, screen.batch, cursor)) }
        }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The pages aren't cached, so a like is laid over the listed activity once it's queued.
    val activityEvents =
        rememberActivityListEventSink(
            navigator,
            activities,
            onLike = { liked -> page.update { list -> list.map { if (it.uri == liked.uri) feed.withLocalChanges(it) else it } } },
        ) {
            error = it
        }
    val name = rememberShownName(screen.name, screen.actor) { profiles.profile(screen.actor).shownName }
    // The grid marks only days of loaded pages; a range reaching past them loads the next (feed/import-cards).
    var pick by rememberRetained { mutableStateOf(RangePick.None) }
    var month by rememberRetained { mutableStateOf<LocalDate?>(null) }
    val state = ImportBatchState(name, page.state, profiles.did.value, rememberRevealed(), error, pick, month, eventSink = {})
    val needsMore = ImportBatchTexts.needsMoreFor(state)
    DisposableEffect(needsMore, page.state.items.size) {
        if (needsMore) page.loadMore()
        onDispose {}
    }
    return state.copy(
        eventSink = { event ->
            when (event) {
                ImportBatchEvent.Back -> {
                    navigator.pop()
                }

                ImportBatchEvent.LoadMore -> {
                    page.loadMore()
                }

                ImportBatchEvent.Retry -> {
                    page.retry()
                }

                is ImportBatchEvent.Activity -> {
                    activityEvents(event.event)
                }

                is ImportBatchEvent.DayTapped -> {
                    pick = pick.tap(event.day)
                }

                ImportBatchEvent.RangeCleared -> {
                    pick = RangePick.None
                }

                is ImportBatchEvent.MonthShown -> {
                    month = event.month
                }
            }
        },
    )
}
