@file:Suppress("TooManyFunctions") // The page's parts, one composable each, as the segment page's.

package io.github.solcott.activitytracker.app.divesite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.names.PlaceNameDialogs
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.names.PlaceNames
import io.github.solcott.activitytracker.app.segment.CreatedBy
import io.github.solcott.activitytracker.app.segment.CreditLines
import io.github.solcott.activitytracker.app.segment.PlaceStatus
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LeaderCard
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetLayout
import io.github.solcott.activitytracker.app.ui.PlaceSignView
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.colors
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.rememberMovable
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveSiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.toImmutableList

/**
 * A dive site (DESIGN.md "Place page", ui/card-pages): its area on a map with a sheet over it, headed by the dive sign ("Dive site", its
 * name and status, Deepest, Dives and Water), then a Conditions card, photos from its dives, for an active site Top regular and Your dives
 * side by side, one card of strips (Names, About) that open in place one at a time, and the dives at it the viewer may see. On a phone the
 * sheet drags between three heights; on a wide window it is a pane beside the map. The bar holds back alone: the sign names it.
 */
@CircuitInject(DiveSiteScreen::class, SessionScope::class)
@Composable
fun DiveSiteUi(state: DiveSiteState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(DiveSiteEvent.Retry) }
    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = state.site?.currentName.orEmpty(),
                onBack = { state.eventSink(DiveSiteEvent.Back) },
                // The sign names it (ui/card-pages); the bar keeps the name for screen readers.
                titleShown = false,
            )
        },
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadDiveSite, onRetry = retry, contentPadding = padding) { site ->
            if (site != null) Loaded(state, site, padding, retry)
        }
    }
    PlaceNameDialogs(state.names)
}

@Composable
private fun Loaded(state: DiveSiteState, site: DiveSiteView, padding: PaddingValues, onRetry: () -> Unit) {
    val sign = state.sign(LocalUnitSystem.current) ?: return
    val head = @Composable { PlaceSignView(sign) { state.originalName?.let { SignOriginalName(it, sign.look.colors().muted) } } }
    // One map that moves between the layouts, so crossing a width keeps where it was panned and zoomed.
    val map = rememberMovable { m: Modifier, covered: Dp -> SiteMap(state, covered, m) }
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.dives.canLoadMore) { state.eventSink(DiveSiteEvent.LoadMoreDives) }
    WithWindowWidth(Modifier.fillMaxSize().padding(padding)) { width ->
        if (width == WindowWidth.Expanded) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(PANE_WIDTH).fillMaxHeight()) {
                    head()
                    SheetList(state, site, listState, onRetry, Modifier.weight(1f))
                }
                map(Modifier.weight(1f).fillMaxHeight(), 0.dp)
            }
        } else {
            MapSheetLayout(
                map = { covered -> map(Modifier.fillMaxSize(), covered) },
                sheet = { SheetList(state, site, listState, onRetry, Modifier.fillMaxSize()) },
                head = head,
                grabberColor = sign.look.colors().muted,
            )
        }
    }
}

/** The site's area on the map filling the space, framed above what the resting sheet covers ([coveredBottom]). */
@Composable
private fun SiteMap(state: DiveSiteState, coveredBottom: Dp, modifier: Modifier = Modifier) {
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

/** The original name on the sign, under the current one, in the sign's muted ink. */
@Composable
private fun SignOriginalName(original: String, color: Color) {
    Text(PlaceNameTexts.originally(original).string(), style = MaterialTheme.typography.bodyMedium, color = color)
}

/** The sheet under the sign, in the order dive-sites/site-records gives; a part with nothing to show is left out. */
@Composable
private fun SheetList(
    state: DiveSiteState,
    site: DiveSiteView,
    listState: LazyListState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { RefreshStatus(state.content, UiError.Kind.LoadDiveSite, onRetry) }
        // The middle sheet shows the sign and this card (ui/card-pages).
        item { ConditionsCard(state, Modifier.mapSheetLead()) }
        if (state.photos.isNotEmpty()) item { Photos(state) }
        state.regulars?.let { regulars ->
            item {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TopRegularCard(regulars, state, Modifier.weight(1f).fillMaxHeight())
                    YourDivesCard(regulars, state, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        item { Strips(state, site) }
        dives(state)
    }
}

/**
 * The Conditions card (dive-sites/site-conditions): water, visibility and typical depth as Stat Blocks, how many dives they come from, and
 * a row per month when more than one month has dives, else the ranges; "No conditions yet" without any.
 */
@Composable
private fun ConditionsCard(state: DiveSiteState, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val conditions = state.conditions
    AppCard(modifier.fillMaxWidth().testTag(DiveSiteTags.CONDITIONS)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(DiveSitePageTexts.conditionsTitle.string(), style = MaterialTheme.typography.titleSmall)
            val figures = state.conditionFigures(units)
            if (conditions == null || figures.isEmpty()) {
                Text(DiveSitePageTexts.conditionsNone.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth()) {
                    figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                }
                ConditionsDetail(conditions)
            }
        }
    }
}

/**
 * Photos from the dives loaded here, newest first, the last tile saying how many more; a tap opens one full screen in its dive's photos.
 */
@Composable
private fun Photos(state: DiveSiteState) {
    val photos = state.photos
    val more = state.morePhotos
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(DiveSitePageTexts.photosTitle.string(), inset = 0.dp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(photos, key = { _, photo -> "${photo.dive.value} ${photo.index}" }) { index, photo ->
                val open = { state.eventSink(DiveSiteEvent.OpenPhoto(photo)) }
                Box(Modifier.size(PHOTO_SIZE).clip(PHOTO_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    AsyncImage(
                        photo.url,
                        contentDescription = LabelText.photoDescription(photo.alt).string(),
                        modifier = Modifier.fillMaxSize().clickable(role = Role.Image, onClick = open).handCursor(),
                        contentScale = ContentScale.Crop,
                    )
                    if (more != null && index == photos.lastIndex) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = COVER_ALPHA)), Alignment.Center) {
                            Text(more.string(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                    }
                }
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

/** Names and About in one card, each opening in place, one at a time. */
@Composable
private fun Strips(state: DiveSiteState, site: DiveSiteView, modifier: Modifier = Modifier) {
    val toggle = { strip: DiveSiteStrip -> state.eventSink(DiveSiteEvent.ToggleStrip(strip)) }
    val proposals = remember(site.nameProposals) { state.proposals }
    val history = remember(site.nameHistory) { state.history }
    AppStripCard(modifier.fillMaxWidth()) {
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
 * The conditions in detail (dive-sites/site-conditions): how many dives they come from, then a row per month (month, water, visibility,
 * dives) when more than one month has dives, else the ranges.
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

/** The pane beside the map on a wide window, headed by the sign, as the Trail page's is. */
private val PANE_WIDTH = 380.dp

/** A photo tile in the strip. */
private val PHOTO_SIZE = 88.dp

private val PHOTO_SHAPE = RoundedCornerShape(8.dp)

/** How dark the "+9" cover over the last photo is. */
private const val COVER_ALPHA = 0.5f
