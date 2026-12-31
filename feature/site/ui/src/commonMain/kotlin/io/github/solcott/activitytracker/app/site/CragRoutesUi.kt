package io.github.solcott.activitytracker.app.site

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.segment.RouteBand
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BoardChipRow
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.RouteRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.uistate.LoadStatus
import kotlinx.collections.immutable.ImmutableList

/**
 * Every route at a crag (climbing/route-records): a name search, style chips at a crag of two or more styles, then the routes easiest first
 * under a heading per grade band, a page at a time; while searching, the crag's matches in place of the bands.
 */
@CircuitInject(CragRoutesScreen::class, SessionScope::class)
@Composable
fun CragRoutesUi(state: CragRoutesState, modifier: Modifier = Modifier) {
    val open = { route: RouteViewBasic -> state.eventSink(CragRoutesEvent.OpenRoute(route)) }
    ListScreen(
        title = state.title.string(),
        onBack = { state.eventSink(CragRoutesEvent.Back) },
        modifier = modifier,
        canLoadMore = !state.searching && state.routes.canLoadMore,
        onLoadMore = { state.eventSink(CragRoutesEvent.LoadMore) },
        header = {
            // As wide as the routes under it, and at their edge: the field pads itself, which only the web takes off by its inset.
            val max = if (contentAlignment() is ContentAlignment.Start) ReadableMaxWidth else ReadableMaxWidth + PageRhythm.Gutter * 2
            Column(Modifier.readableWidth(max, inset = PageRhythm.Gutter).fillMaxWidth()) {
                AppTextField(
                    state.query,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag(CragRoutesTags.SEARCH),
                    label = AppText.named("route_crag_search").string(),
                    placeholder = AppText.named("route_crag_search_hint").string(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                if (!state.searching) {
                    StyleChips(state.chips, state::isChosen, onChoose = { state.eventSink(CragRoutesEvent.StyleChosen(it)) })
                }
            }
        },
    ) {
        val results = state.results
        if (results != null) {
            item { RefreshStatus(results, UiError.Kind.LoadCragRoutes, onRetry = { state.eventSink(CragRoutesEvent.RetrySearch) }) }
            items(state.shownResults, key = { it.uri.value }, contentType = { "route" }) { route -> ServedRouteRow(route, open) }
            if (results.data.isEmpty() && results.status !is LoadStatus.Loading) {
                item { EmptyListText(AppText.named("route_crag_no_results").string(), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else {
            pagedRefreshStatus(state.routes, UiError.Kind.LoadCragRoutes) { state.eventSink(CragRoutesEvent.Retry) }
            routeBands(state.bands, state::viewOf, open)
            pagedFooter(state.routes, UiError.Kind.LoadCragRoutes, onRetry = { state.eventSink(CragRoutesEvent.Retry) }) {
                EmptyListText(AppText.named("route_crag_none").string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A crag's style chips: All, then each style with its count, the chosen one selected; nothing at a crag of one style. */
@Composable
internal fun StyleChips(
    chips: ImmutableList<StyleChip>,
    isChosen: (StyleChip) -> Boolean,
    onChoose: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (chips.isEmpty()) return
    BoardChipRow(modifier.testTag(CragRoutesTags.CHIPS)) {
        chips.forEach { chip ->
            AppFilterChip(selected = isChosen(chip), onClick = { onChoose(chip.style) }, label = { Text(chip.label.string()) })
        }
    }
}

/** [bands] as a list's items: each band's heading, then its routes' rows. */
internal fun LazyListScope.routeBands(
    bands: ImmutableList<RouteBand>,
    viewOf: (RouteViewBasic) -> RouteView?,
    onOpen: (RouteViewBasic) -> Unit,
) {
    bands.forEach { band ->
        item(key = "band ${band.routes.first().uri.value}") {
            AppGroupHeader(band.heading.string(), Modifier.testTag(CragRoutesTags.BAND), top = PageRhythm.GroupGap, inset = 0.dp)
        }
        itemsIndexed(band.routes, key = { _, route -> route.uri.value }, contentType = { _, _ -> "route" }) { index, route ->
            val view = viewOf(route)
            AppGroupRow(first = index == 0, inset = 0.dp) {
                RouteRow(
                    route,
                    onClick = { onOpen(route) },
                    best = view?.viewer?.best,
                    ascents = view?.ascents,
                    modifier = Modifier.testTag(CragRoutesTags.ROW),
                )
            }
        }
    }
}

/** A served route's row: its grade chip, name, style and length with the viewer's best, and its ascents. */
@Composable
internal fun ServedRouteRow(route: RouteView, onOpen: (RouteViewBasic) -> Unit) {
    val basic = RouteTexts.basic(route)
    RouteRow(
        basic,
        onClick = { onOpen(basic) },
        best = route.viewer?.best,
        ascents = route.ascents,
        modifier = Modifier.testTag(CragRoutesTags.ROW),
    )
}

/** Where tests find a crag's routes' parts, on its page and its Routes card. */
internal object CragRoutesTags {
    const val SEARCH = "crag-routes-search"
    const val CHIPS = "crag-routes-chips"
    const val BAND = "crag-routes-band"
    const val ROW = "crag-route-row"
    const val CARD = "crag-routes-card"
    const val ALL = "crag-routes-all"
}
