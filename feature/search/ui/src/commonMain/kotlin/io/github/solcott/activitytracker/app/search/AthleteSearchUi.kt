package io.github.solcott.activitytracker.app.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.PopResult
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.segment.SegmentBrowseScreen
import io.github.solcott.activitytracker.app.site.SiteBrowseScreen
import io.github.solcott.activitytracker.app.ui.BlueskyGlimpseCard
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.OpenNewResultsAtTop
import io.github.solcott.activitytracker.app.ui.PeopleCard
import io.github.solcott.activitytracker.app.ui.PersonFollowButton
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedPeople
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.search_label
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toPersistentList
import org.jetbrains.compose.resources.stringResource

@CircuitInject(AthleteSearchScreen::class, SessionScope::class)
@Composable
fun AthleteSearchUi(state: AthleteSearchState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.results.canLoadMore) { state.eventSink(AthleteSearchEvent.LoadMore) }
    OpenNewResultsAtTop(listState, state.results.items.firstOrNull()?.did?.value)

    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = AthleteSearchTexts.title(state.mode).string(),
                onBack = { state.eventSink(AthleteSearchEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            AppSegmentedControl(
                SearchMode.entries.map { AthleteSearchTexts.mode(it).string() }.toPersistentList(),
                selected = state.mode.ordinal,
                onSelect = { state.eventSink(AthleteSearchEvent.ModeChanged(SearchMode.entries[it])) },
                modifier = Modifier.readableWidth(inset = 16.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when (state.mode) {
                SearchMode.Athletes -> Unit
                SearchMode.Segments -> {
                    BrowseMode(state, SegmentBrowseScreen, Modifier.fillMaxSize())
                    return@AppScaffold
                }
                SearchMode.DiveSites -> {
                    BrowseMode(state, SiteBrowseScreen, Modifier.fillMaxSize())
                    return@AppScaffold
                }
            }
            SearchField(
                state.query,
                stringResource(Res.string.search_label),
                // Full width of the readable column, aligned with the mode buttons and the cards; a text field alone keeps its own width.
                Modifier.readableWidth(inset = 16.dp).padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                autoFocus = true,
            )
            // On the web the site footer closes the page, so no gap under the list (ui/web-shell).
            val footer = showsWebFooter()
            ReadableList(listState, Modifier.fillMaxSize(), minSidePadding = 0.dp) { listPadding ->
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = listPadding + PaddingValues(bottom = if (footer) 0.dp else 8.dp),
                ) {
                    errorItem(state.actionError, key = "action-error")
                    if (state.showsRecent) {
                        item(key = "recent") { Recent(state) }
                    } else {
                        pagedPeople(
                            state.results,
                            state.sections,
                            UiError.Kind.SearchAthletes,
                            onRetry = { state.eventSink(AthleteSearchEvent.Retry) },
                            empty = state.empty(),
                        ) { account ->
                            PersonRow(
                                account,
                                onClick = { state.eventSink(AthleteSearchEvent.Open(account.did)) },
                                // You follow and Others don't say who's a mutual or follows back; the badge does.
                                badge = PeopleTexts.searchBadge(account, state.follows.viewer),
                                activity = PeopleTexts.latestActivity(account, LocalClock.current.now(), LocalUnitSystem.current),
                            ) {
                                PersonFollowButton(account, state.follows)
                            }
                        }
                    }
                    // People the athlete follows on Bluesky, after Recent (graph/bluesky-suggestions).
                    if (state.beforeTyping && state.bluesky.shows) item(key = "bluesky") { BlueskyGlimpseCard(state.bluesky) }
                    AthleteSearchTexts.prompt(state)?.let { prompt -> item { Message(prompt.string()) } }
                    if (footer) webFooterItem(listState, 8.dp, listPadding)
                }
            }
        }
    }
}

/**
 * A browse [screen] (segments or dive sites), in place of athlete search. What it opens goes on this tab's back stack, through this
 * screen's presenter, as if it were the tab's own screen.
 */
@Composable
private fun BrowseMode(state: AthleteSearchState, screen: Screen, modifier: Modifier = Modifier) {
    // The sink is a new lambda on each of the tab presenter's recompositions; reading the latest keeps the navigator, and with it the
    // browse presenter CircuitContent keys on it, the same.
    val sink by rememberUpdatedState(state.eventSink)
    val navigator = remember {
        object : Navigator by Navigator.NoOp {
            override fun goTo(screen: Screen): Boolean {
                sink(AthleteSearchEvent.GoTo(screen))
                return true
            }

            override fun pop(result: PopResult?): Screen? {
                sink(AthleteSearchEvent.Back)
                return null
            }
        }
    }
    CircuitContent(screen, modifier = modifier, navigator = navigator)
}

/**
 * The recent searches before typing (graph/recent-searches): person rows without an activity line under Recent with Clear, each with its
 * remove.
 */
@Composable
private fun Recent(state: AthleteSearchState) {
    PeopleCard(
        AthleteSearchTexts.recent.string(),
        state.recent,
        trailing = {
            AppTextButton(onClick = { state.eventSink(AthleteSearchEvent.ClearRecent) }) { Text(AthleteSearchTexts.clearRecent.string()) }
        },
    ) { account ->
        PersonRow(account, onClick = { state.eventSink(AthleteSearchEvent.Open(account.did)) }) {
            AppIconButton(
                AppIcon.Close,
                AthleteSearchTexts.removeRecent(account).string(),
                onClick = { state.eventSink(AthleteSearchEvent.RemoveRecent(account.did)) },
            )
        }
    }
}

/** What the results say when empty: that nothing matched; none before a query, which shows the prompt instead. */
private fun AthleteSearchState.empty(): (@Composable () -> Unit)? =
    AthleteSearchTexts.empty(this)?.let { text ->
        val message: @Composable () -> Unit = { Message(text.string()) }
        message
    }

@Composable
private fun Message(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
