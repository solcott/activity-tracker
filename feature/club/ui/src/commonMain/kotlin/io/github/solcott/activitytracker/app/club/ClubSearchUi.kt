package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.clubs_find
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/** Club search as a page (clubs/club-search): the Discover sub-screen under a back bar, its field focused when opened. */
@CircuitInject(ClubSearchScreen::class, SessionScope::class)
@Composable
fun ClubSearchUi(state: ClubSearchState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.clubs_find),
                onBack = { state.eventSink(ClubSearchEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        CompositionLocalProvider(LocalClubDiscoverFrame provides remember(padding) { ClubDiscoverFrame(contentPadding = padding) }) {
            SubCircuitContent(
                state.discover,
                modifier = Modifier.fillMaxSize(),
                outerEventSink = { event ->
                    when (event) {
                        is ClubDiscoverOuterEvent.Open -> state.eventSink(ClubSearchEvent.Open(event.club))
                        ClubDiscoverOuterEvent.Create -> state.eventSink(ClubSearchEvent.Create)
                    }
                },
            )
        }
    }
}
