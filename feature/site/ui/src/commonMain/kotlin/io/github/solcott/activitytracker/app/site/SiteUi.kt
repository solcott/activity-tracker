@file:Suppress("TooManyFunctions") // The page's parts, one composable each, as the segment page's.

package io.github.solcott.activitytracker.app.site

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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.NonRestartableComposable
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
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.club.TrailStatusSheetUi
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.names.PlaceNameDialogs
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.names.PlaceNames
import io.github.solcott.activitytracker.app.segment.ConditionsCard
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.CreatedBy
import io.github.solcott.activitytracker.app.segment.CreditLines
import io.github.solcott.activitytracker.app.segment.PlaceStatus
import io.github.solcott.activitytracker.app.segment.TrailReportSheets
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AmenityCard
import io.github.solcott.activitytracker.app.ui.BoardChips
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LeaderCard
import io.github.solcott.activitytracker.app.ui.LeaderCardGap
import io.github.solcott.activitytracker.app.ui.LeaderCardTop
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.PlaceFirstTop
import io.github.solcott.activitytracker.app.ui.PlacePageLayout
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.RouteRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.placeListPadding
import io.github.solcott.activitytracker.app.ui.rememberMapSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * A dive site (DESIGN.md "Place page", ui/card-pages): its area on a map with a sheet over it, headed by the dive sign ("Dive site", its
 * name and status, Deepest, Dives and Water), then a Conditions card, photos from its dives, for an active site Top regular and Your dives
 * side by side, one card of strips (Names, About) that open in place one at a time, and the dives at it the viewer may see. A summit or
 * pass (sites/summits) is headed by the granite sign with its elevation tile and its Visits, This year and Athletes, and leads with Your
 * summits (the viewer's own times, first and latest) in place of Conditions, its board cards and visits worded for the kind. On a phone the
 * sheet drags between three heights; on a wide window it is a pane beside the map. The bar holds back alone: the sign names it.
 */
@CircuitInject(SiteScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun SiteUi(state: SiteState, modifier: Modifier = Modifier) {
    SiteLayout(state, modifier)
}

/** [SiteUi] with its sheet resting at [sheet] on a phone, which tests and screenshots set (a cave's band at the lowest height). */
@Composable
fun SiteLayout(state: SiteState, modifier: Modifier = Modifier, sheet: MapSheetDetent = MapSheetDetent.Middle) {
    val retry = { state.eventSink(SiteEvent.Retry) }
    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = state.site?.currentName.orEmpty(),
                onBack = { state.eventSink(SiteEvent.Back) },
                // The sign names it (ui/card-pages); the bar keeps the name for screen readers.
                titleShown = false,
            )
        },
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadDiveSite, onRetry = retry, contentPadding = padding) { site ->
            if (site != null) Loaded(state, site, padding, sheet, retry)
        }
    }
    PlaceNameDialogs(state.names)
    // A crag's or spot's report sheet and a crag's steward's status sheet (sites/crags, sites/water-spots).
    if (state.hasReports) {
        TrailReportSheets(state.reports, state.site?.currentName.orEmpty())
        state.status?.let { TrailStatusSheetUi(it) }
    }
}

@Composable
private fun Loaded(state: SiteState, site: SiteView, padding: PaddingValues, sheet: MapSheetDetent, onRetry: () -> Unit) {
    val sign = state.sign(LocalUnitSystem.current) ?: return
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.dives.canLoadMore) { state.eventSink(SiteEvent.LoadMoreDives) }
    PlacePageLayout(
        sign = sign,
        map = { m, covered -> SiteMap(state, covered, m) },
        list = { m, inSheet -> SheetList(state, site, listState, onRetry, inSheet, m) },
        modifier = Modifier.fillMaxSize().padding(padding),
        sheetState = rememberMapSheetState(sheet),
    )
}

/** The site's area on the map filling the space, framed above what the resting sheet covers ([coveredBottom]). */
@Composable
private fun SiteMap(state: SiteState, coveredBottom: Dp, modifier: Modifier = Modifier) {
    val outline = state.outline ?: return
    BoxWithConstraints(modifier) {
        ActivityMap(
            outline,
            Modifier.fillMaxSize(),
            height = maxHeight,
            ends = RouteEnds.HIDDEN,
            interactive = true,
            coveredBottom = coveredBottom,
            lineArrowAt = state.lineArrowAt,
            // What's near it (places/amenities): a disc opens its row, and opening a row frames its disc.
            marks = state.amenities?.marks ?: persistentListOf(),
            onMark = { id -> state.amenities?.let { it.eventSink(it.markEvent(id)) } },
            focus = state.amenities?.focus,
        )
    }
}

/** The sheet under the sign, in the order sites/site-records gives; a part with nothing to show is left out. */
@Composable
private fun SheetList(
    state: SiteState,
    site: SiteView,
    listState: LazyListState,
    onRetry: () -> Unit,
    inSheet: Boolean,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier,
        state = listState,
        contentPadding = placeListPadding(inSheet),
    ) {
        item { RefreshStatus(state.content, UiError.Kind.LoadDiveSite, onRetry) }
        // The middle sheet shows the sign and this card (ui/card-pages).
        if (state.hasReports) {
            // Its official or steward band first, then climbers' or surfers' word (sites/crags, sites/water-spots).
            state.reports.card?.let { card ->
                item {
                    ConditionsCard(
                        card,
                        state.reports.eventSink,
                        modifier = Modifier.mapSheetLead(),
                        onOpenWorkday = {},
                        top = PlaceFirstTop,
                    )
                }
            }
        } else if (state.isSummitOrPass || state.isVenue) {
            state.yourVisits?.let { visits -> item { YourVisitsCard(state, visits, Modifier.mapSheetLead()) } }
        } else {
            item { ConditionsCard(state, Modifier.mapSheetLead()) }
        }
        // A venue's Sports here, its sport choice, then one Regulars card for the chosen sport (sites/venues).
        if (state.isVenue) {
            if (state.sportRows.isNotEmpty()) item { SportsHereCard(state) }
            state.sportChoice?.let { choice ->
                item { Box(Modifier.padding(top = PageRhythm.GroupGap)) { SportChoice(choice, state.sportSegmented, state.eventSink) } }
            }
            state.regulars?.let { regulars -> item { VenueRegularsCard(regulars, state) } }
        }
        if (state.photos.isNotEmpty()) item { Photos(state) }
        state.regulars
            ?.takeUnless { state.isVenue }
            ?.let { regulars ->
                item {
                    Row(
                        Modifier.padding(top = LeaderCardTop).height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(LeaderCardGap),
                    ) {
                        TopRegularCard(regulars, state, Modifier.weight(1f).fillMaxHeight())
                        YourDivesCard(regulars, state, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        // A crag's routes, after Top regular and Your visits (sites/crags).
        state.routes?.let { routes -> item { RoutesCard(routes, state.eventSink) } }
        // A dive site's dive centres, or a summit's, pass's or crag's trailheads and parking (places/amenities), before the strips.
        state.amenities?.let { amenities -> item(key = "amenities") { AmenityCard(amenities) } }
        item { Strips(state, site) }
        dives(state)
    }
}

/**
 * The Conditions card (sites/site-conditions): water, visibility and typical depth as Stat Blocks, how many dives they come from, and a row
 * per month when more than one month has dives, else the ranges; "No conditions yet" without any.
 */
@Composable
private fun ConditionsCard(state: SiteState, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val conditions = state.conditions
    AppGroup(
        modifier.testTag(SiteTags.CONDITIONS),
        SitePageTexts.conditionsTitle.string(),
        top = PlaceFirstTop,
        inset = 0.dp,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val figures = state.conditionFigures(units)
        if (conditions == null || figures.isEmpty()) {
            Text(SitePageTexts.conditionsNone.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(Modifier.fillMaxWidth()) {
                figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
            }
            ConditionsDetail(conditions)
        }
    }
}

/**
 * The viewer's own log at a summit or pass (sites/summits): how many times, the first and the latest as Stat Blocks in thirds, and their
 * first this year under them when they have been this year.
 */
@Composable
private fun YourVisitsCard(state: SiteState, visits: SiteViewerVisits, modifier: Modifier = Modifier) {
    AppGroup(
        modifier.testTag(SiteTags.YOUR_VISITS),
        state.yourVisitsTitle.string(),
        top = PlaceFirstTop,
        inset = 0.dp,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            state.yourVisitFigures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
        }
        SitePageTexts.firstThisYear(visits)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A venue's Sports here (sites/venues): each sport's icon, its name over the facility it is done on, and its visits trailing. */
@Composable
private fun SportsHereCard(state: SiteState, modifier: Modifier = Modifier) {
    AppRowGroup(state.sportRows, modifier.testTag(SiteTags.SPORTS_HERE), VenuePageTexts.sportsTitle.string(), inset = 0.dp) { _, row ->
        Row(
            Modifier.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ActivityTypeIcon(row.icon, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(row.title.string(), style = MaterialTheme.typography.bodyLarge)
                row.line?.let {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(row.visits.string(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * The sport narrowing a venue's Regulars and Activities: filter chips for two to four sports and All, else a menu chip naming the choice.
 */
@Composable
private fun SportChoice(choice: BoardChoice, segmented: Boolean, eventSink: (SiteEvent) -> Unit) {
    val choose = { sport: String? -> eventSink(SiteEvent.SportChosen(sport)) }
    if (segmented) {
        BoardChips(choice, choose, Modifier.testTag(SiteTags.SPORT_CHOICE))
    } else {
        AppMenuChip(
            label = AppText.named("venue_sport_menu", choice.label).string(),
            selected = choice.narrows,
            items =
                choice.options.map { AppMenuItem(it.label.string(), checked = choice.isChosen(it)) { choose(it.value) } }.toImmutableList(),
            modifier = Modifier.testTag(SiteTags.SPORT_CHOICE),
        )
    }
}

/** A venue's Regulars for the chosen sport, in one block: its top regular and the viewer's place; tapping it opens the whole board. */
@Composable
private fun VenueRegularsCard(regulars: RegularsSummary, state: SiteState) {
    LeaderCard(
        title = VenuePageTexts.regularsTitle(state.sport).string(),
        leader = regulars.leader?.athlete,
        leaderValue = SitePageTexts.regularValue(regulars.leader, state.kind)?.string().orEmpty(),
        noneText = VenuePageTexts.regularsNone.string(),
        viewerText = SitePageTexts.yourRank(regulars.viewer)?.string(),
        onClick = { state.eventSink(SiteEvent.OpenRegulars) },
        modifier = Modifier.padding(top = PageRhythm.GroupGap).fillMaxWidth().testTag(SiteTags.VENUE_REGULARS),
    )
}

/**
 * Photos from the dives loaded here, newest first, the last tile saying how many more; a tap opens one full screen in its dive's photos.
 */
@Composable
private fun Photos(state: SiteState) {
    val photos = state.photos
    val more = state.morePhotos
    AppGroup(title = SitePageTexts.photosTitle.string(), inset = 0.dp) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(photos, key = { _, photo -> "${photo.dive.value} ${photo.index}" }, contentType = { _, _ -> "photo" }) {
                index,
                photo ->
                val open = { state.eventSink(SiteEvent.OpenPhoto(photo)) }
                Box(Modifier.size(PHOTO_SIZE).clip(PHOTO_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    AsyncImage(
                        photo.url,
                        contentDescription = PhotoLabels.of(photo.alt, index, photos.size).string(),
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
private fun TopRegularCard(regulars: RegularsSummary, state: SiteState, modifier: Modifier = Modifier) {
    LeaderCard(
        title = SitePageTexts.topRegular.string(),
        leader = regulars.leader?.athlete,
        leaderValue = SitePageTexts.regularValue(regulars.leader, state.kind)?.string().orEmpty(),
        noneText = SiteTexts.regularsNone(state.kind).string(),
        viewerText = null,
        onClick = { state.eventSink(SiteEvent.OpenRegulars) },
        modifier = modifier,
        stacked = true,
    )
}

/** The viewer's own dives here and their place on the board, or None yet; tapping it opens the board. */
@Composable
private fun YourDivesCard(regulars: RegularsSummary, state: SiteState, modifier: Modifier = Modifier) {
    val viewer = regulars.viewer
    LeaderCard(
        title = SitePageTexts.yourBoardTitle(state.kind).string(),
        leader = viewer?.athlete,
        leaderValue = SitePageTexts.regularValue(viewer, state.kind)?.string().orEmpty(),
        noneText = SitePageTexts.yourDivesNone.string(),
        viewerText = SitePageTexts.yourRank(viewer)?.string(),
        onClick = { state.eventSink(SiteEvent.OpenRegulars) },
        modifier = modifier,
        stacked = true,
    )
}

/**
 * A crag's Routes card (climbing/route-records): style chips at a crag of two or more styles, its first routes easiest first under a
 * heading per grade band, then "All 64 routes" opening the Crag routes page.
 */
@Composable
private fun RoutesCard(card: CragRoutesCard, eventSink: (SiteEvent) -> Unit, modifier: Modifier = Modifier) {
    AppGroup(modifier.testTag(CragRoutesTags.CARD), AppText.named("route_crag_routes").string(), inset = 0.dp) {
        // The chips scroll to the page's edges.
        StyleChips(
            card.summary.chips,
            card::isChosen,
            onChoose = { eventSink(SiteEvent.RouteStyleChosen(it)) },
            Modifier.outdent(PageRhythm.Gutter),
        )
        card.bands.forEach { band ->
            Text(
                band.heading.string(),
                Modifier.padding(top = 12.dp, bottom = 4.dp).testTag(CragRoutesTags.BAND),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppStripRows(band.routes) { _, route ->
                val view = card.viewOf(route)
                RouteRow(
                    route,
                    onClick = { eventSink(SiteEvent.OpenRoute(route)) },
                    best = view?.viewer?.best,
                    ascents = view?.ascents,
                    modifier = Modifier.testTag(CragRoutesTags.ROW),
                )
            }
        }
        AppStripDivider()
        AppListRow(
            title = card.allText.string(),
            modifier = Modifier.testTag(CragRoutesTags.ALL),
            onClick = { eventSink(SiteEvent.OpenCragRoutes) },
            placement = HighlightPlacement.Row,
            trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
    }
}

/** Names and About, each opening in place, one at a time. */
@Composable
private fun Strips(state: SiteState, site: SiteView, modifier: Modifier = Modifier) {
    val toggle = { strip: SiteStrip -> state.eventSink(SiteEvent.ToggleStrip(strip)) }
    val proposals = remember(site.nameProposals) { state.proposals }
    val history = remember(site.nameHistory) { state.history }
    AppGroup(modifier, inset = 0.dp) {
        AppSummaryStrip(
            title = SitePageTexts.namesTitle.string(),
            summary = PlaceNameTexts.summary(site.currentName, proposals.size, state.canPropose).string(),
            isOpen = state.isOpen(SiteStrip.Names),
            onToggle = { toggle(SiteStrip.Names) },
            opens = PlaceNameTexts.shows(proposals.size, history.size, state.canPropose, state.names),
            rowModifier = Modifier.testTag(SiteTags.NAMES),
        ) {
            PlaceNames(proposals, history, canPropose = state.canPropose, canVote = state.canVote, fields = state.names)
        }
        AppStripDivider()
        AppSummaryStrip(
            title = SitePageTexts.aboutTitle.string(),
            summary = SitePageTexts.aboutSummary(site).string(),
            isOpen = state.isOpen(SiteStrip.About),
            onToggle = { toggle(SiteStrip.About) },
            rowModifier = Modifier.testTag(SiteTags.ABOUT),
        ) {
            About(state, site)
        }
    }
}

/**
 * The conditions in detail (sites/site-conditions): how many dives they come from, then a row per month (month, water, visibility, dives)
 * when more than one month has dives, else the ranges.
 */
@Composable
private fun ConditionsDetail(conditions: DiveSiteConditions) {
    val units = LocalUnitSystem.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(SiteTexts.conditionsFrom(conditions).string(), style = MaterialTheme.typography.bodySmall, color = muted)
        val months = SitePageTexts.months(conditions, units)
        if (months.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (line in SiteTexts.conditionLines(conditions, units)) Text(
                    line.string(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MonthRow(SitePageTexts.monthColumns, header = true)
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

/**
 * How far the site reaches, its creator, an imported site's Access line, its credit and licence, and for a site that isn't active its
 * status with Open the original.
 */
@Composable
private fun About(state: SiteState, site: SiteView) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(SiteTexts.radius(site, LocalUnitSystem.current).string(), style = MaterialTheme.typography.bodyMedium)
        // A crag's rock and styles, and OpenStreetMap's own count of its routes (sites/crags).
        CragTexts.rock(site.record.climbing)?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        CragTexts.styles(site.record.climbing)?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        CragTexts.routesSource(site.record.climbing, site.activeRoutes)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium)
        }
        // A spot's break or water, and its sports (sites/water-spots).
        state.spotAbout.forEach { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        CreatedBy(site.creator.handle.value)
        SiteTexts.access(site)?.let { Text(it.string(), Modifier.testTag(SiteTags.ACCESS), style = MaterialTheme.typography.bodyMedium) }
        CreditLines(SiteTexts.credit(site).toImmutableList())
        PlaceStatus(
            label = SiteTexts.status(site),
            help = SiteTexts.statusHelp(site),
            offersOriginal = SiteTexts.offersOriginal(site),
            onOpenOriginal = { state.eventSink(SiteEvent.OpenOriginal) },
        )
    }
}

/** The dives at the site, newest first, each opening its page, then the next page's spinner or failure, or that there are none. */
private fun LazyListScope.dives(state: SiteState) {
    item { AppGroupHeader(SiteTexts.visitsHeading(state.kind).string(), inset = 0.dp) }
    pagedRefreshStatus(state.dives, UiError.Kind.LoadDiveSiteDives) { state.eventSink(SiteEvent.RetryDives) }
    itemsIndexed(state.dives.items, key = { _, item -> item.uri.value }, contentType = { _, _ -> "activity" }) { i, dive ->
        val open = { state.eventSink(SiteEvent.OpenDive(dive.uri)) }
        // The sheet runs to the edges, so the band between two activities does too.
        CompositionLocalProvider(LocalPageBleed provides PageRhythm.Gutter) {
            ActivityCard(
                dive,
                onClick = open,
                onAuthorClick = null,
                onLike = null,
                onOpenMedia = { open() },
                showActions = false,
                divider = i > 0,
            )
        }
    }
    pagedFooter(state.dives, UiError.Kind.LoadDiveSiteDives, onRetry = { state.eventSink(SiteEvent.RetryDives) }) {
        EmptyListText(SiteTexts.noVisits(state.kind).string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Where tests find the dive site page's parts. */
internal object SiteTags {
    const val CONDITIONS = "dive-site-conditions"
    const val YOUR_VISITS = "site-your-visits"
    const val SPORTS_HERE = "venue-sports-here"
    const val SPORT_CHOICE = "venue-sport-choice"
    const val VENUE_REGULARS = "venue-regulars"
    const val NAMES = "dive-site-names"
    const val ABOUT = "dive-site-about"
    const val ACCESS = "dive-site-access"
}

/** The pane beside the map on a wide window, headed by the sign, as the Trail page's is. */

/** A photo tile in the strip. */
private val PHOTO_SIZE = 88.dp

private val PHOTO_SHAPE = RoundedCornerShape(8.dp)

/** How dark the "+9" cover over the last photo is. */
private const val COVER_ALPHA = 0.5f
