package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.names.PlaceNameDialogs
import io.github.solcott.activitytracker.app.names.PlaceNames
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.LeaderCard
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetLayout
import io.github.solcott.activitytracker.app.ui.PlaceSignView
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.colors
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.rememberMovable
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.toImmutableList

/**
 * A segment (segments/segment-page, ui/card-pages): its line on a map with a sheet over it, headed by its sign (kind, rating, name, status
 * and figures), then its choices, boards, the viewer's own efforts on it fastest first, what it's like now (segments/trail-reports), its
 * profile, trail details, community names (segments/segment-names) and credit. On a phone the sheet drags between three heights; on a wide
 * window it is a pane beside the map. The bar holds back and a star to keep it in the viewer's starred list, with no title: the sign names
 * it.
 */
@CircuitInject(SegmentScreen::class, SessionScope::class)
@Composable
fun SegmentUi(state: SegmentState, modifier: Modifier = Modifier) {
    val segment = state.segment
    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = segment?.currentName.orEmpty(),
                onBack = { state.eventSink(SegmentEvent.Back) },
                // The sign names it (ui/card-pages); the bar keeps the name for screen readers.
                titleShown = false,
                actions = {
                    val starred = state.starred
                    if (segment != null && starred != null) {
                        AppIconButton(
                            AppIcon.Star,
                            SegmentPageTexts.star(starred).string(),
                            onClick = { state.eventSink(SegmentEvent.ToggleStar) },
                            filled = starred,
                        )
                    }
                },
            )
        },
    ) { padding ->
        val retry = { state.eventSink(SegmentEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadSegment, onRetry = retry, contentPadding = padding) { loaded ->
            // Loaded content is never null; the placeholder before the first load is.
            if (loaded != null) Loaded(state, loaded, padding, retry)
        }
    }
    SegmentNameDialogs(state)
    TrailContributionSheets(state.trail)
    TrailReportSheets(state.reports, segment?.currentName.orEmpty())
}

/**
 * The segment group's sport groups and the shown group's directions (segments/segment-groups), as chips; choosing one replaces the page
 * with that segment's. A one-way sport group's one direction shows as a disabled chip ("Uphill only").
 */
@Composable
private fun GroupChoices(group: GroupSwitcher, eventSink: (SegmentEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (group.showsSports) {
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                },
            ) {
                group.sports.forEach { sport ->
                    AppFilterChip(
                        selected = sport == group.currentSport,
                        onClick = { group.sportEvent(sport)?.let(eventSink) },
                        label = { Text(GroupSwitcherTexts.sport(sport).string()) },
                    )
                }
            }
        }
        val directions = group.directions
        if (group.oneWay) {
            // A one-way sport group's one direction (segments/segment-direction): shown as the choice, which can't be changed.
            AppFilterChip(
                selected = true,
                onClick = {},
                enabled = false,
                label = { Text(GroupSwitcherTexts.oneWay(directions.single()).string()) },
            )
        } else if (directions.size > 1) {
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                },
            ) {
                directions.forEach { direction ->
                    AppFilterChip(
                        selected = group.isCurrent(direction),
                        onClick = { group.directionEvent(direction)?.let(eventSink) },
                        label = { Text(GroupSwitcherTexts.direction(direction).string()) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Loaded(state: SegmentState, segment: SegmentView, padding: PaddingValues, onRetry: () -> Unit) {
    val units = LocalUnitSystem.current
    val sign = state.sign(units) ?: return
    val head = @Composable { modifier: Modifier -> PlaceSignView(sign, modifier) { SignLines(state) } }
    // One map that moves between the layouts, so crossing a width keeps where it was panned and zoomed.
    val map = rememberMovable { m: Modifier, covered: Dp -> SegmentMap(state, covered, m) }
    WithWindowWidth(Modifier.fillMaxSize().padding(padding)) { width ->
        if (width == WindowWidth.Expanded) {
            // A pane beside the map, headed by the sign (segments/segment-page).
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(PLACE_PANE_WIDTH).fillMaxHeight()) {
                    head(Modifier)
                    SheetList(state, segment, onRetry, Modifier.weight(1f))
                }
                map(Modifier.weight(1f).fillMaxHeight(), 0.dp)
            }
        } else {
            MapSheetLayout(
                map = { covered -> map(Modifier.fillMaxSize(), covered) },
                sheet = { SheetList(state, segment, onRetry, Modifier.fillMaxSize()) },
                head = { head(Modifier) },
                grabberColor = sign.look.colors().muted,
            )
        }
    }
}

/** The segment's line on the map filling the space, framed above what the resting sheet covers ([coveredBottom]). */
@Composable
private fun SegmentMap(state: SegmentState, coveredBottom: Dp, modifier: Modifier = Modifier) {
    val line = state.polyline ?: return
    BoxWithConstraints(modifier) {
        ActivityMap(line, Modifier.fillMaxSize(), height = maxHeight, interactive = true, coveredBottom = coveredBottom)
    }
}

/** The sheet under the sign, in the order segments/segment-page gives; a part with nothing to show is left out. */
@Composable
private fun SheetList(state: SegmentState, segment: SegmentView, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    // A lift is matched but never ranked or renamed (segments/segment-lifts): no leaderboard, Mayor or names.
    val lift = state.isLift
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { RefreshStatus(state.content, UiError.Kind.LoadSegment, onRetry, showProgress = state.showsRefreshProgress) }
        // Who looks after it (segments/trail-updates), under the sign.
        state.steward?.let { line -> item { StewardLineRow(line, onOpen = { state.eventSink(SegmentEvent.OpenClub(it)) }) } }
        state.group?.takeIf { it.offered }?.let { group -> item { GroupChoices(group, state.eventSink) } }
        // The middle sheet shows the sign and the boards, or the first effort without them (ui/card-pages).
        if (state.showsBoards) item { Boards(state, Modifier.mapSheetLead()) }
        // Over the efforts' rows, whose text starts at the list's edge, with more room above it than under it.
        item { AppSectionHeader(SegmentPageTexts.efforts(lift).string(), Modifier.padding(top = 8.dp), inset = 0.dp) }
        if (state.efforts.isEmpty()) {
            item {
                Text(
                    SegmentPageTexts.noEfforts.string(),
                    Modifier.mapSheetLead(!state.showsBoards),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(state.efforts, key = { _, row -> "${row.activity.value} ${row.startOffset}" }) { index, effort ->
            Column(Modifier.mapSheetLead(index == 0 && !state.showsBoards)) {
                EffortRow(
                    effort,
                    EffortTexts.date(effort).string(),
                    onClick = { state.eventSink(SegmentEvent.OpenActivity(effort.activity)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        // What it's like now (segments/trail-reports).
        state.reports.card?.let { card ->
            item { ConditionsCard(card, state.reports.eventSink, onOpenWorkday = { state.eventSink(SegmentEvent.OpenWorkday(it)) }) }
        }
        state.profile?.let { profile -> item { ProfileCard(profile) } }
        // After a recent ride, the details riders check (segments/trail-detail-suggestions).
        state.trail.quickCheck?.let { check -> item { QuickCheckCard(check, state.trail.eventSink) } }
        state
            .trailGroups()
            .takeIf { it.isNotEmpty() }
            ?.let { groups ->
                item {
                    TrailDetailGroups(groups.toImmutableList(), lastConfirmed = state.trailLastConfirmed) {
                        state.trail.eventSink(TrailEvent.Open(it))
                    }
                }
            }
        if (state.invitesTrailDetails || state.offersMissingDetail) {
            item { MissingDetails(state.trail, invite = state.invitesTrailDetails) }
        }
        if (!lift) item { SegmentNames(state, segment) }
        item { Footer(state, segment) }
    }
}

@Composable
private fun ProfileCard(profile: SegmentProfile) {
    val units = LocalUnitSystem.current
    AppCard {
        Column(Modifier.padding(16.dp)) {
            Text(
                SegmentPageTexts.extremes(profile, units).string(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SegmentProfileChart(profile, Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * The boards row (segments/segment-page): the Leaderboard card and the Mayor card side by side, one under the other when the page is too
 * narrow for both, and the Leaderboard card across the row when the Mayor isn't shown.
 */
@Composable
private fun Boards(state: SegmentState, modifier: Modifier = Modifier) {
    FlexBox(
        modifier = modifier,
        config = {
            wrap(FlexWrap.Wrap)
            maxItemsInEachLine(2)
            gap(12.dp)
        },
    ) {
        // Each card at least BOARD_CARD_MIN_WIDTH and sharing what's left; two that don't fit wrap rather than shrink.
        val card = Modifier.flex {
            basis(BOARD_CARD_MIN_WIDTH)
            grow(1f)
            shrink(0f)
        }
        LeaderboardCard(state.leaderboard, onClick = { state.eventSink(SegmentEvent.OpenLeaderboard) }, card)
        state.mayor?.let { mayor -> MayorCard(mayor, onClick = { state.eventSink(SegmentEvent.OpenMayors) }, card, stacked = true) }
    }
}

/**
 * The Leaderboard card (segments/segment-leaderboards): its leader's time, or that no one is on it, and the viewer's own time and place;
 * the title alone while [leaderboard] hasn't loaded or failed to. Tapping it opens the leaderboard.
 */
@Composable
private fun LeaderboardCard(leaderboard: LeaderboardSummary?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    LeaderCard(
        title = SegmentPageTexts.leaderboard.string(),
        leader = leaderboard?.leader?.athlete,
        leaderValue = leaderboard?.leader?.let { SegmentPageTexts.leaderboardValue(it).string() }.orEmpty(),
        noneText = leaderboard?.let { SegmentPageTexts.leaderboardNone.string() },
        viewerText = leaderboard?.viewer?.let { SegmentPageTexts.leaderboardYours(it).string() },
        onClick = onClick,
        modifier = modifier,
        stacked = true,
    )
}

/**
 * The footer (segments/segment-page): who created it, its data credit, and what its status means, with Open the original. The status itself
 * is on the sign.
 */
@Composable
private fun Footer(state: SegmentState, segment: SegmentView) {
    Column(Modifier.padding(top = 8.dp)) {
        CreatedBy(segment.creator.handle.value)
        state.credit?.let { CreditLines(SegmentCreditTexts.lines(it).toImmutableList()) }
        PlaceStatus(
            label = null,
            help = SegmentPageTexts.statusHelp(segment),
            offersOriginal = SegmentPageTexts.offersOriginal(segment),
            onOpenOriginal = { state.eventSink(SegmentEvent.OpenOriginal) },
        )
    }
}

/** The pane beside the map on a wide window, headed by the sign, as the Trail page's list pane is. */
internal val PLACE_PANE_WIDTH = 380.dp

/** The narrowest a board card gets before the row wraps it under the other. */
private val BOARD_CARD_MIN_WIDTH = 160.dp

/** The segment's community names (segments/segment-names), through the shared names list: Propose, the open proposals and the history. */
@Composable
private fun SegmentNames(state: SegmentState, segment: SegmentView) {
    val proposals = remember(segment.nameProposals) { segment.nameProposals.toImmutableList() }
    val history = remember(segment.nameHistory) { segment.nameHistory.toImmutableList() }
    PlaceNames(
        proposals = proposals,
        history = history,
        canPropose = state.canPropose,
        canVote = state.canVote,
        fields = state.names,
    )
}

/** The name sheet while it's open, and the confirmation before the viewer's own proposal is deleted. */
@Composable
private fun SegmentNameDialogs(state: SegmentState) {
    PlaceNameDialogs(state.names)
}
