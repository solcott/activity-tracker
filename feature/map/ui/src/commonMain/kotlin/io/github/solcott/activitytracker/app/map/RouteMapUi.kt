package io.github.solcott.activitytracker.app.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowsFooter
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

/** The activity's route on a map the viewer pans, zooms and recenters, over a card of its feed card's figures, left with back. */
@CircuitInject(RouteMapScreen::class, SessionScope::class)
@Composable
fun RouteMapUi(state: RouteMapState, modifier: Modifier = Modifier) {
    // A full-window map: no site footer under it (ui/web-shell).
    CompositionLocalProvider(LocalShowsFooter provides false) {
        val title = RouteMapTexts.title(state.content.data).string()
        AppScaffold(
            modifier = modifier,
            topBar = { AppTopBar(title, onBack = { state.eventSink(RouteMapEvent.Back) }) },
        ) { padding ->
            ContentStateLayout(
                state.content,
                UiError.Kind.LoadActivity,
                onRetry = { state.eventSink(RouteMapEvent.Retry) },
                contentPadding = padding,
            ) { content ->
                val figures = state.figures(LocalUnitSystem.current)
                Column(Modifier.fillMaxSize().padding(padding)) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        content?.route?.let { route ->
                            ActivityMap(
                                route.polyline,
                                Modifier.fillMaxSize(),
                                // A height clamps to the box it is in, so this fills it.
                                height = Dp.Infinity,
                                gaps = route.gaps,
                                ends = route.ends,
                                interactive = true,
                            )
                        }
                        RefreshStatus(
                            state.content,
                            UiError.Kind.LoadActivity,
                            onRetry = { state.eventSink(RouteMapEvent.Retry) },
                            Modifier.align(Alignment.TopCenter).padding(8.dp),
                        )
                    }
                    // The feed card's three figures under the map (feed/route-map-viewer); none when the viewer may see none of them.
                    if (figures.isNotEmpty()) {
                        AppCard(Modifier.padding(16.dp).testTag(TestTags.MAP_FIGURES)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                                for (figure in figures) AppStat(figure.value.string(), figure.label.string(), Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
