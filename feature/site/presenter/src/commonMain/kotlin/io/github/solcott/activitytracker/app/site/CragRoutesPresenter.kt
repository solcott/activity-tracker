package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SEARCH_DEBOUNCE
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

@CircuitInject(CragRoutesScreen::class, SessionScope::class)
@Composable
fun CragRoutesPresenter(
    screen: CragRoutesScreen,
    navigator: Navigator,
    routes: RouteRepository,
    sites: SiteRepository,
): CragRoutesState {
    val crag = AtUri(screen.crag)
    val reload = rememberReload()
    // The crag's grade system and name; extra, since the routes show without it, in the order served.
    val site = rememberRetainedExtra(crag, reload.key) { runSuspendCatching { sites.site(crag) }.getOrNull() }
    var style by rememberRetained { mutableStateOf<String?>(null) }
    val paging =
        rememberRetainedPaging(crag, style, idOf = { route: RouteView -> route.uri }) { cursor ->
            flow {
                val page = routes.cragRoutesPage(crag, style, cursor)
                emit(page.mapData { Page(it.items, CragRoutesSummary(it.meta.styleCounts.toImmutableList(), it.meta.total), it.next) })
            }
        }

    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val searching = trimmed.length >= CragRoutesState.MIN_QUERY
    // Retry after a failed search sends the same query again.
    val searchReload = rememberReload()
    // A new query keeps the last matches until it answers; the pause before it is sent lets typing replace it.
    val results =
        if (searching) {
            produceRetainedContentState<ImmutableList<RouteView>>(persistentListOf(), trimmed, searchReload.key) {
                flow {
                    delay(SEARCH_DEBOUNCE)
                    emitAll(
                        outcomeFlow { routes.search(trimmed, crag) }
                            .map { it.mapData { found -> CragRoutesState.atCrag(found, screen.crag) } },
                    )
                }
            }
        } else {
            null
        }

    return CragRoutesState(
        routes = paging.state,
        climbing = site?.record?.climbing,
        cragName = site?.currentName ?: screen.cragName.orEmpty(),
        style = style,
        query = query,
        results = results,
    ) { event ->
        when (event) {
            CragRoutesEvent.Back -> navigator.pop()
            CragRoutesEvent.Retry -> {
                reload.retry()
                paging.retry()
            }
            CragRoutesEvent.RetrySearch -> searchReload.retry()
            CragRoutesEvent.LoadMore -> paging.loadMore()
            is CragRoutesEvent.StyleChosen -> style = event.style
            is CragRoutesEvent.OpenRoute -> navigator.goTo(RouteScreen(event.route.uri.value, event.route.crag.name))
        }
    }
}
