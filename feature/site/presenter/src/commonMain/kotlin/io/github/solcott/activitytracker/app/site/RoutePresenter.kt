package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.AscentView
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.coroutines.flow.flow

@CircuitInject(RouteScreen::class, SessionScope::class)
@Composable
fun RoutePresenter(
    screen: RouteScreen,
    navigator: Navigator,
    routes: RouteRepository,
    sites: SiteRepository,
    names: SegmentNames,
): RouteState {
    val uri = AtUri(screen.uri)
    val reload = rememberReload()
    val content = produceRetainedContentState<RouteView?>(null, reload.key) { routes.routeOutcome(uri) }
    val route = content.data
    // The crag's ring under the sheet: extra, so a failed read leaves the page without a map, never an error.
    val cragUri = route?.crag?.uri
    val crag =
        rememberRetainedExtra(cragUri, enabled = cragUri != null) { cragUri?.let { runSuspendCatching { sites.site(it) }.getOrNull() } }
    val outline = remember(crag?.record) { crag?.record?.let { siteOutline(it.lat, it.lng, it.radius) } }
    val ascents =
        rememberRetainedPaging(uri, idOf = { ascent: AscentView -> RouteState.ascentKey(ascent) }) { cursor ->
            flow { emit(routes.ascentsPage(uri, cursor)) }
        }

    return RouteState(
        content = content,
        outline = outline,
        ascents = ascents.state,
        viewerDid = names.self.value,
        cragName = screen.cragName,
    ) { event ->
        when (event) {
            RouteEvent.Back -> navigator.pop()
            RouteEvent.Retry -> {
                reload.retry()
                ascents.retry()
            }
            RouteEvent.OpenCrag -> route?.let { navigator.goTo(SiteScreen(it.crag.uri.value)) }
            is RouteEvent.OpenAscent -> navigator.goTo(ActivityDetailScreen(event.ascent.activity.value))
            RouteEvent.LoadMoreAscents -> ascents.loadMore()
            RouteEvent.RetryAscents -> ascents.retry()
            RouteEvent.OpenOriginal -> route?.duplicateOf?.let { navigator.goTo(RouteScreen(it.value, route.crag.name)) }
        }
    }
}
