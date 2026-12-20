package io.github.solcott.activitytracker.app.site

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.segment.GradeCard
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.GradeBars
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.PlaceListPadding
import io.github.solcott.activitytracker.app.ui.PlacePageLayout
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ResultChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.lazyCardRow
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.rememberMapSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

/**
 * A climbing route (climbing/route-records, DESIGN.md "Place page"): its crag's ring on the map, the sheet headed by the route's sandstone
 * sign (its grade in the tile, the crag line opening the crag), then the Grade card leading the sheet and the Ascents as rank rows without
 * ranks, the viewer's own first in the "you" tint, each opening its activity. The bar holds back alone: the sign names it.
 */
@CircuitInject(RouteScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun RouteUi(state: RouteState, modifier: Modifier = Modifier) {
    RouteLayout(state, modifier)
}

/** [RouteUi] with its sheet resting at [sheet] on a phone, which tests and screenshots set. */
@Composable
fun RouteLayout(state: RouteState, modifier: Modifier = Modifier, sheet: MapSheetDetent = MapSheetDetent.Middle) {
    val retry = { state.eventSink(RouteEvent.Retry) }
    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = state.route?.record?.name ?: state.backTitle.orEmpty(),
                onBack = { state.eventSink(RouteEvent.Back) },
                titleShown = false,
            )
        },
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadClimbingRoute, onRetry = retry, contentPadding = padding) { route ->
            if (route != null) Loaded(state, padding, sheet, retry)
        }
    }
}

@Composable
private fun Loaded(state: RouteState, padding: PaddingValues, sheet: MapSheetDetent, onRetry: () -> Unit) {
    val sign = state.sign(LocalUnitSystem.current) ?: return
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.ascents.canLoadMore) { state.eventSink(RouteEvent.LoadMoreAscents) }
    PlacePageLayout(
        sign = sign,
        map = { m, covered -> CragMap(state, covered, m) },
        list = { m, _ ->
            LazyColumn(
                m,
                state = listState,
                contentPadding = PlaceListPadding,
            ) {
                // No arrangement spacing: the Ascents card is drawn a row at a time, so each item keeps its own gap instead.
                item { RefreshStatus(state.content, UiError.Kind.LoadClimbingRoute, onRetry) }
                state.gradeCard?.let { card -> item { GradeCardView(card, Modifier.mapSheetLead().padding(top = 12.dp)) } }
                ascents(state)
            }
        },
        modifier = Modifier.fillMaxSize().padding(padding),
        sheetState = rememberMapSheetState(sheet),
        onSubtitleClick = { state.eventSink(RouteEvent.OpenCrag) },
    )
}

/** The crag's ring on the map filling the space, framed above what the resting sheet covers. */
@Composable
private fun CragMap(state: RouteState, coveredBottom: Dp, modifier: Modifier = Modifier) {
    val outline = state.outline ?: return
    BoxWithConstraints(modifier) {
        ActivityMap(
            outline,
            Modifier.fillMaxSize(),
            height = maxHeight,
            ends = RouteEnds.HIDDEN,
            interactive = true,
            coveredBottom = coveredBottom,
        )
    }
}

/** The Grade card (climbing/route-ticks): the consensus bars and their line, or "Given 5.11c" alone. */
@Composable
private fun GradeCardView(card: GradeCard, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth().testTag(RouteTags.GRADE)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(AppText.named("route_grade_card").string(), style = MaterialTheme.typography.titleSmall)
            GradeBars(card)
        }
    }
}

/**
 * The Ascents card: the route's ascents the viewer may see, the viewer's own first, tinted, then the rest newest first, each with its
 * result chip; or that there are none. One card drawn a row at a time, so it pages.
 */
private fun LazyListScope.ascents(state: RouteState) {
    item { AppSectionHeader(AppText.named("route_ascents_card").string(), Modifier.padding(top = 20.dp), inset = 0.dp) }
    pagedRefreshStatus(state.ascents, UiError.Kind.LoadClimbingRoute) { state.eventSink(RouteEvent.RetryAscents) }
    val shown = state.shownAscents
    itemsIndexed(shown, key = { _, ascent -> state.keyOf(ascent) }) { index, ascent ->
        RankRow(
            rank = "",
            accented = false,
            athlete = ascent.athlete,
            detail = state.ascentDetail(ascent).string(),
            value = state.ascentResult(ascent).string(),
            onClick = { state.eventSink(RouteEvent.OpenAscent(ascent)) },
            modifier = Modifier.lazyCardRow(first = index == 0, last = index == shown.lastIndex, side = 0.dp).testTag(RouteTags.ASCENT),
            own = state.isOwn(ascent),
            note = state.ascentNote(ascent)?.string(),
            placement = HighlightPlacement.Fill,
            showsRank = false,
            trailing = { ResultChip(ascent.tick.result, boulder = state.boulder) },
        )
    }
    pagedFooter(state.ascents, UiError.Kind.LoadClimbingRoute, onRetry = { state.eventSink(RouteEvent.RetryAscents) }) {
        EmptyListText(AppText.named("route_ascents_none").string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Where tests find the route page's parts. */
internal object RouteTags {
    const val GRADE = "route-grade-card"
    const val ASCENT = "route-ascent"
}
