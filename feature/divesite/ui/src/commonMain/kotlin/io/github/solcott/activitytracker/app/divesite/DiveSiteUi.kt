@file:Suppress("TooManyFunctions") // The page's parts, one composable each, as the segment page's.

package io.github.solcott.activitytracker.app.divesite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.names.OriginalName
import io.github.solcott.activitytracker.app.names.PlaceNameDialogs
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.names.PlaceNames
import io.github.solcott.activitytracker.app.segment.CreatedBy
import io.github.solcott.activitytracker.app.segment.CreditLines
import io.github.solcott.activitytracker.app.segment.PlaceStatus
import io.github.solcott.activitytracker.app.segment.SegmentFigure
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LeaderCard
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveSiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A dive site (DESIGN.md "Place page"): opened as the trail page is, its map, "Dive site · Active" over its name, a figures card and, for
 * an active site, Top regular and Your dives side by side; then one card of strips (Conditions, Names, About) that open in place one at a
 * time; then the dives at it the viewer may see. Wide, the figures and leader cards share a row in the one centred column.
 */
@CircuitInject(DiveSiteScreen::class, SessionScope::class)
@Composable
fun DiveSiteUi(state: DiveSiteState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(DiveSiteEvent.Retry) }
    ListScreen(
        title = state.site?.currentName.orEmpty(),
        onBack = { state.eventSink(DiveSiteEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadDiveSite,
        onRetry = retry,
        modifier = modifier,
        canLoadMore = state.dives.canLoadMore,
        onLoadMore = { state.eventSink(DiveSiteEvent.LoadMoreDives) },
        verticalPadding = 12.dp,
    ) { site ->
        siteItems(state, site, retry)
    }
    PlaceNameDialogs(state.names)
}

private fun LazyListScope.siteItems(state: DiveSiteState, site: DiveSiteView, onRetry: () -> Unit) {
    item { RefreshStatus(state.content, UiError.Kind.LoadDiveSite, onRetry) }
    state.outline?.let { outline ->
        item { ActivityMap(outline, Modifier.fillMaxWidth().padding(bottom = 12.dp), height = MAP_HEIGHT, ends = RouteEnds.HIDDEN) }
    }
    item { Heading(state, site, Modifier.padding(bottom = 12.dp)) }
    item { Summary(state, site, Modifier.padding(bottom = 12.dp)) }
    item { Strips(state, site, Modifier.padding(bottom = 12.dp)) }
    dives(state)
}

/** "Dive site · Active" over the current name, and the original name when the community renamed it. */
@Composable
private fun Heading(state: DiveSiteState, site: DiveSiteView, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            DiveSitePageTexts.eyebrow(site).string(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(site.currentName, style = MaterialTheme.typography.headlineSmall)
        state.originalName?.let { OriginalName(it) }
    }
}

/**
 * The figures card and, for an active site, the two leader cards: on a phone the leader cards side by side under the figures; in a column
 * wide enough (the centred column of a wide window) all three on one row. Cards on one row share its height.
 */
@Composable
private fun Summary(state: DiveSiteState, site: DiveSiteView, modifier: Modifier = Modifier) {
    val figures = DiveSitePageTexts.figures(site, state.conditions, LocalUnitSystem.current).toImmutableList()
    val regulars = state.regulars
    WithWindowWidth(modifier) { width ->
        if (width != WindowWidth.Compact && regulars != null) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Figures(figures, Modifier.weight(FIGURES_WEIGHT).fillMaxHeight())
                TopRegularCard(regulars, state, Modifier.weight(1f).fillMaxHeight())
                YourDivesCard(regulars, state, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Figures(figures, Modifier.fillMaxWidth())
                regulars?.let {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TopRegularCard(it, state, Modifier.weight(1f).fillMaxHeight())
                        YourDivesCard(it, state, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

/** The figures card (DESIGN.md "Place page"): Radius, Dives and Deepest as Stat Blocks in thirds. */
@Composable
private fun Figures(figures: ImmutableList<SegmentFigure>, modifier: Modifier = Modifier) {
    AppCard(modifier.testTag(DIVE_SITE_FIGURES_TAG)) {
        Row(Modifier.fillMaxHeight().padding(vertical = 16.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            figures.forEach { figure ->
                AppStat(
                    figure.value.string(),
                    figure.label.string(),
                    Modifier.weight(1f),
                    valueStyle = MaterialTheme.typography.titleMedium,
                    horizontalAlignment = Alignment.CenterHorizontally,
                )
            }
        }
    }
}

/** The site's top Regular and their count, or that it has none yet; tapping it opens the board. */
@Composable
private fun TopRegularCard(regulars: RegularsSummary, state: DiveSiteState, modifier: Modifier = Modifier) {
    LeaderCard(
        title = DiveSitePageTexts.topRegular.string(),
        leader = regulars.leader?.athlete,
        leaderValue = regulars.leader?.let { DiveSiteRegularsTexts.visits(it).string() }.orEmpty(),
        noneText = DiveSiteTexts.regularsNone.string(),
        viewerText = null,
        onClick = { state.eventSink(DiveSiteEvent.OpenRegulars) },
        modifier = modifier,
        stacked = true,
    )
}

/** The viewer's own dives here and their place on the board, or None yet; tapping it opens the board. */
@Composable
private fun YourDivesCard(regulars: RegularsSummary, state: DiveSiteState, modifier: Modifier = Modifier) {
    val viewer = regulars.viewer
    LeaderCard(
        title = DiveSitePageTexts.yourDives.string(),
        leader = viewer?.athlete,
        leaderValue = DiveSitePageTexts.yourDivesValue(viewer)?.string().orEmpty(),
        noneText = DiveSitePageTexts.yourDivesNone.string(),
        viewerText = DiveSitePageTexts.yourRank(viewer)?.string(),
        onClick = { state.eventSink(DiveSiteEvent.OpenRegulars) },
        modifier = modifier,
        stacked = true,
    )
}

/** Conditions, Names and About in one card, each opening in place, one at a time. */
@Composable
private fun Strips(state: DiveSiteState, site: DiveSiteView, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val toggle = { strip: DiveSiteStrip -> state.eventSink(DiveSiteEvent.ToggleStrip(strip)) }
    val proposals = remember(site.nameProposals) { state.proposals }
    val history = remember(site.nameHistory) { state.history }
    AppStripCard(modifier.fillMaxWidth()) {
        AppSummaryStrip(
            title = DiveSitePageTexts.conditionsTitle.string(),
            summary = DiveSitePageTexts.conditionsSummary(state.conditions, units).string(),
            isOpen = state.isOpen(DiveSiteStrip.Conditions),
            onToggle = { toggle(DiveSiteStrip.Conditions) },
            opens = state.offersConditionsStrip,
            rowModifier = Modifier.testTag(DiveSiteTags.CONDITIONS),
        ) {
            state.conditions?.let { ConditionsDetail(it) }
        }
        AppStripDivider()
        AppSummaryStrip(
            title = DiveSitePageTexts.namesTitle.string(),
            summary = PlaceNameTexts.summary(site.currentName, proposals.size, state.canPropose).string(),
            isOpen = state.isOpen(DiveSiteStrip.Names),
            onToggle = { toggle(DiveSiteStrip.Names) },
            opens = PlaceNameTexts.shows(proposals.size, history.size, state.canPropose, state.names),
            rowModifier = Modifier.testTag(DiveSiteTags.NAMES),
        ) {
            PlaceNames(proposals, history, canPropose = state.canPropose, canVote = state.canVote, fields = state.names)
        }
        AppStripDivider()
        AppSummaryStrip(
            title = DiveSitePageTexts.aboutTitle.string(),
            summary = DiveSitePageTexts.aboutSummary(site).string(),
            isOpen = state.isOpen(DiveSiteStrip.About),
            onToggle = { toggle(DiveSiteStrip.About) },
            rowModifier = Modifier.testTag(DiveSiteTags.ABOUT),
        ) {
            About(state, site)
        }
    }
}

/**
 * The conditions opened (dive-sites/site-conditions): how many dives they come from, then a row per month (month, water, visibility, dives)
 * when more than one month has dives, else the ranges.
 */
@Composable
private fun ConditionsDetail(conditions: DiveSiteConditions) {
    val units = LocalUnitSystem.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(DiveSiteTexts.conditionsFrom(conditions).string(), style = MaterialTheme.typography.bodySmall, color = muted)
        val months = DiveSitePageTexts.months(conditions, units)
        if (months.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (line in DiveSiteTexts.conditionLines(conditions, units)) Text(
                    line.string(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MonthRow(DiveSitePageTexts.monthColumns, header = true)
                months.forEach { MonthRow(it, header = false) }
            }
        }
    }
}

/** One month's row, or with [header] the columns' labels over them, muted and small. */
@Composable
private fun MonthRow(row: DiveSiteMonthRow, header: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
    val color = if (header) muted else Color.Unspecified
    val figures = style.merge(TextStyle(fontFeatureSettings = "tnum"))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(row.month.string(), Modifier.weight(1f), style = style, color = color)
        Text(row.water.string(), Modifier.weight(1f), style = figures, color = color, textAlign = TextAlign.End)
        Text(row.visibility.string(), Modifier.weight(1f), style = figures, color = color, textAlign = TextAlign.End)
        Text(row.dives.string(), Modifier.weight(1f), style = figures, color = muted, textAlign = TextAlign.End)
    }
}

/** How far the site reaches, its creator, credit and licence, and for a site that isn't active its status with Open the original. */
@Composable
private fun About(state: DiveSiteState, site: DiveSiteView) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(DiveSiteTexts.radius(site, LocalUnitSystem.current).string(), style = MaterialTheme.typography.bodyMedium)
        CreatedBy(site.creator.handle.value)
        CreditLines(DiveSiteTexts.credit(site).toImmutableList())
        PlaceStatus(
            label = DiveSiteTexts.status(site),
            help = DiveSiteTexts.statusHelp(site),
            offersOriginal = DiveSiteTexts.offersOriginal(site),
            onOpenOriginal = { state.eventSink(DiveSiteEvent.OpenOriginal) },
        )
    }
}

/** The dives at the site, newest first, each opening its page, then the next page's spinner or failure, or that there are none. */
private fun LazyListScope.dives(state: DiveSiteState) {
    item { AppSectionHeader(DiveSiteTexts.dives.string(), Modifier.padding(top = 8.dp), inset = 0.dp) }
    pagedRefreshStatus(state.dives, UiError.Kind.LoadDiveSiteDives) { state.eventSink(DiveSiteEvent.RetryDives) }
    items(state.dives.items, key = { it.uri.value }) { dive ->
        val open = { state.eventSink(DiveSiteEvent.OpenDive(dive.uri)) }
        ActivityCard(
            dive,
            onClick = open,
            onAuthorClick = null,
            onLike = null,
            onOpenMedia = { open() },
            Modifier.padding(bottom = 12.dp),
            showActions = false,
        )
    }
    pagedFooter(state.dives, UiError.Kind.LoadDiveSiteDives, onRetry = { state.eventSink(DiveSiteEvent.RetryDives) }) {
        EmptyListText(DiveSiteTexts.noDives.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Where tests find the dive site page's parts. */
internal object DiveSiteTags {
    const val CONDITIONS = "dive-site-conditions"
    const val NAMES = "dive-site-names"
    const val ABOUT = "dive-site-about"
}

/** Where a test finds the figures card. */
internal const val DIVE_SITE_FIGURES_TAG = "dive-site-figures"

/** The site's map: about a fifth of a phone's height, so the summary starts in the first view (DESIGN.md "Place page"). */
private val MAP_HEIGHT = 200.dp

/** The figures card's share of a wide row, against one for each leader card. */
private const val FIGURES_WEIGHT = 1.6f
