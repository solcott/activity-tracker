package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.subcircuit.SubCircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.ClubRowsCard
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.OpenNewResultsAtTop
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.clubs_create
import io.github.solcott.activitytracker.composeApp.resources.clubs_search_hint
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * Club search (clubs/club-search, design D5 of redesign-clubs-home), the Clubs tab's Discover view and the search page's content: the
 * field, choice chips (Near me first, then each sport group), then the results under "Near you (n)" or "Clubs (n)" as club rows in one
 * card, paged, then Create club. Rows carry no Join, so joining happens on the club's page, after reading its rules; ranked Near me, each
 * says how far away its club is.
 */
@SubCircuitInject(ClubDiscoverSubScreen::class, SessionScope::class)
@Composable
fun ClubDiscoverUi(state: ClubDiscoverState, modifier: Modifier = Modifier) {
    val frame = LocalClubDiscoverFrame.current
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.results.canLoadMore) { state.eventSink(ClubDiscoverEvent.LoadMore) }
    OpenNewResultsAtTop(listState, state.results.items.firstOrNull()?.did?.value)
    val retry = { state.eventSink(ClubDiscoverEvent.Retry) }
    ReadableList(listState, modifier.fillMaxSize(), frame.contentPadding, minSidePadding = 0.dp) { listPadding ->
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = listPadding + PaddingValues(bottom = 16.dp)) {
            frame.lead(this)
            item(key = "field") {
                SearchField(
                    state.query,
                    stringResource(Res.string.clubs_search_hint),
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    autoFocus = state.focusOnOpen || frame.focus,
                )
                SideEffect(frame.focus) { if (frame.focus) frame.onFocused() }
            }
            item(key = "chips") { Chips(state) }
            pagedRefreshStatus(state.results, UiError.Kind.SearchClubs, retry)
            ClubSearchTexts.heading(state)?.let { heading ->
                item(key = "results") {
                    val clubs = state.results.items
                    ClubRowsCard(heading.string(), clubs.size) { index ->
                        val club = clubs[index]
                        ClubRow(
                            club,
                            ClubRowKind.Result,
                            onClick = { state.eventSink(ClubDiscoverEvent.Open(club.did.value)) },
                            ranked = state.ranked,
                        )
                    }
                }
            }
            pagedFooter(state.results, UiError.Kind.SearchClubs, retry) { ClubSearchTexts.empty(state)?.let { Message(it.string()) } }
            ClubSearchTexts.prompt(state)?.let { prompt -> item(key = "prompt") { Message(prompt.string()) } }
            if (state.canCreate) item(key = "create") { CreateClubButton(onClick = { state.eventSink(ClubDiscoverEvent.Create) }) }
        }
    }
}

/** Near me when the app knows where the athlete goes, then a chip per sport group. */
@Composable
private fun Chips(state: ClubDiscoverState) {
    FlexBox(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(8.dp)
        },
    ) {
        if (state.offersNearMe) {
            AppFilterChip(
                selected = state.nearMe,
                onClick = { state.eventSink(ClubDiscoverEvent.NearMeChanged(!state.nearMe)) },
                label = { Text(ClubSearchTexts.place(nearMe = true).string()) },
            )
        }
        state.sports.forEach { sport ->
            val selected = state.sport == sport
            AppFilterChip(
                selected = selected,
                // Tapping the chosen sport's chip again goes back to any sport.
                onClick = { state.eventSink(if (selected) ClubDiscoverEvent.ClearSport else ClubDiscoverEvent.SportChosen(sport)) },
                label = { Text(ClubSearchTexts.sportChoice(sport).string()) },
            )
        }
    }
}

/** Create club at the end of a view (design D7): an outlined pill with a violet label, centred. */
@Composable
internal fun CreateClubButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        AppSecondaryButton(onClick = onClick) { Text(stringResource(Res.string.clubs_create)) }
    }
}

/** What the view says with nothing listed, muted and centred as a list's empty line. */
@Composable
private fun Message(text: String) = EmptyListText(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
