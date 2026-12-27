package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.ui.CategoryLock
import io.github.solcott.activitytracker.app.ui.ResultChip
import io.github.solcott.activitytracker.app.ui.RouteRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.DetailCategory

/**
 * The Routes card (climbing/route-ticks), under the Crag card: Stat Blocks Routes, Hardest send and New, then a row per tick, hardest
 * first, each its grade chip, the route's name, the felt grade and note as its line, "New hardest send" under it on that one, and the
 * result chip trailing, opening the route. The owner sees the Ticks audience mark when Ticks is narrower than the activity. Nothing when
 * the viewer was served no ticks.
 */
@Composable
internal fun RoutesCard(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val ticks = remember(state.activity.ticks) { SitesReachedTexts.routes(state.activity) }
    if (ticks.isEmpty()) return
    val figures = remember(state.activity.ticks) { SitesReachedTexts.routeFigures(state.activity) }
    Column(modifier.fillMaxWidth().testTag(ROUTES_KEY)) {
        AppSectionHeader(SitesReachedTexts.routesTitle.string())
        AppCard {
            Column(Modifier.padding(horizontal = CARD_PADDING, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                }
                state.ticksMark?.let { CategoryLock(DetailCategory.TICKS, it) }
                Column {
                    ticks.forEachIndexed { i, tick ->
                        if (i > 0) AppStripDivider()
                        val boulder = RouteTexts.isBoulder(tick.route)
                        RouteRow(
                            tick.route,
                            onClick = { state.eventSink(ActivityDetailEvent.OpenRoute(tick.route.uri)) },
                            line = RouteTexts.cardLine(tick),
                            badge = RouteTexts.cardBadge(tick),
                            trailing = { ResultChip(tick.tick.result, boulder = boulder) },
                        )
                    }
                }
            }
        }
    }
}

/** Where the Routes card sits in the page's list, and where tests find it. */
internal const val ROUTES_KEY = PageJump.ROUTES
