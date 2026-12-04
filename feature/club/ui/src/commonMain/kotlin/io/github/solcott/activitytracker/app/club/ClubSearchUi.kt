package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.OpenNewResultsAtTop
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.pagedRows
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_search_near
import io.github.solcott.activitytracker.composeApp.resources.clubs_find
import io.github.solcott.activitytracker.composeApp.resources.clubs_search_hint
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * Club search (clubs/club-search): the search box, sport chips and Near me over the results. Rows carry no Join, so joining happens on the
 * club's page, after reading its rules; ranked Near me, each says how far away the club is.
 */
@CircuitInject(ClubSearchScreen::class, SessionScope::class)
@Composable
fun ClubSearchUi(state: ClubSearchState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    OpenNewResultsAtTop(listState, state.results.items.firstOrNull()?.did?.value)
    val units = LocalUnitSystem.current
    ListScreen(
        title = stringResource(Res.string.clubs_find),
        onBack = { state.eventSink(ClubSearchEvent.Back) },
        modifier = modifier,
        listState = listState,
        edgeToEdge = true,
        canLoadMore = state.results.canLoadMore,
        onLoadMore = { state.eventSink(ClubSearchEvent.LoadMore) },
        header = {
            Column {
                SearchField(
                    state.query,
                    stringResource(Res.string.clubs_search_hint),
                    Modifier.readableWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    autoFocus = true,
                )
                FlexBox(
                    Modifier.readableWidth().padding(horizontal = 16.dp),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                    },
                ) {
                    if (state.offersNearMe) {
                        AppFilterChip(
                            selected = state.nearMe,
                            onClick = { state.eventSink(ClubSearchEvent.NearMeChanged(!state.nearMe)) },
                            label = { Text(stringResource(Res.string.club_search_near)) },
                        )
                    }
                    state.sports.forEach { sport ->
                        AppFilterChip(
                            selected = state.sport == sport,
                            onClick = { state.eventSink(ClubSearchEvent.SportChosen(sport)) },
                            label = { Text(ClubSearchTexts.sport(sport).string()) },
                        )
                    }
                }
            }
        },
    ) {
        pagedRows(
            state.results,
            UiError.Kind.SearchClubs,
            onRetry = { state.eventSink(ClubSearchEvent.Retry) },
            key = { it.did.value },
            empty = ClubSearchTexts.empty(state)?.let { text -> { Message(text.string()) } },
        ) { club ->
            val distance = ClubSearchTexts.distance(club, units).takeIf { state.nearMe }
            ClubRow(
                club,
                onClick = { state.eventSink(ClubSearchEvent.Open(club.did.value)) },
                trailing =
                    distance?.let { text ->
                        {
                            Text(
                                text.string(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
            )
        }
        ClubSearchTexts.prompt(state)?.let { prompt -> item { Message(prompt.string()) } }
    }
}

@Composable
private fun Message(text: String) = EmptyListText(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
