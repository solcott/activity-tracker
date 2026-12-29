package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.names.PlaceNameDialogs
import io.github.solcott.activitytracker.app.names.PlaceNames
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.AmenityCard
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.LeaderCard
import io.github.solcott.activitytracker.app.ui.LeaderCardGap
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PlacePageLayout
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.colors
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.placeListPadding
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.toImmutableList

/**
 * A segment (segments/segment-page, ui/card-pages): its line on a map with a sheet over it, headed by its sign (kind, rating, name, status
 * and figures), then its choices, boards, the viewer's own efforts on it fastest first, what it's like now (segments/trail-reports), its
 * profile, what's along it (places/amenities), trail details, community names (segments/segment-names) and credit. On a phone the sheet
 * drags between three heights; on a wide window it is a pane beside the map. The bar holds back and a star to keep it in the viewer's
 * starred list, with no title: the sign names it.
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
                    ShareLinkAction(state.shareLink)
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
    // A sheet over the map, or from an expanded width a pane beside it, headed by the sign (segments/segment-page).
    PlacePageLayout(
        sign = sign,
        map = { m, covered -> SegmentMap(state, covered, m) },
        list = { m, inSheet -> SheetList(state, segment, onRetry, inSheet, m) },
        modifier = Modifier.fillMaxSize().padding(padding),
        lines = { SignLines(state, sign.look.colors().muted) },
    )
}

/** The segment's line on the map filling the space, framed above what the resting sheet covers ([coveredBottom]). */
@Composable
private fun SegmentMap(state: SegmentState, coveredBottom: Dp, modifier: Modifier = Modifier) {
    val line = state.polyline ?: return
    BoxWithConstraints(modifier) {
        ActivityMap(
            line,
            Modifier.fillMaxSize(),
            height = maxHeight,
            interactive = true,
            coveredBottom = coveredBottom,
            // Its rapids and what's along it (places/amenities): a disc opens its row, and opening a row frames its disc.
            marks = state.amenityMarks,
            onMark = state::selectMark,
            focus = state.amenityFocus,
            // A one-way paddle segment's downstream chevrons (segments/segment-direction).
            downstream = state.downstream,
        )
    }
}

/** The sheet under the sign, in the order segments/segment-page gives; a part with nothing to show is left out. */
@Composable
private fun SheetList(state: SegmentState, segment: SegmentView, onRetry: () -> Unit, inSheet: Boolean, modifier: Modifier = Modifier) {
    // A lift is matched but never ranked or renamed (segments/segment-lifts): no leaderboard, Mayor or names.
    val lift = state.isLift
    LazyColumn(
        modifier,
        contentPadding = placeListPadding(inSheet),
    ) {
        item { RefreshStatus(state.content, UiError.Kind.LoadSegment, onRetry, showProgress = state.showsRefreshProgress) }
        // Who looks after it (segments/trail-updates), under the sign: the land manager, the race organizer, then the steward.
        state.lookedAfterBy.forEach { line ->
            item { StewardLineRow(line, onOpen = { state.eventSink(SegmentEvent.OpenClub(it)) }) }
        }
        state.group
            ?.takeIf { it.offered }
            ?.let { group -> item { Box(Modifier.padding(vertical = 8.dp)) { GroupChoices(group, state.eventSink) } } }
        // The middle sheet shows the sign and the boards, or the first effort without them (ui/card-pages).
        if (state.showsBoards) item { Boards(state, Modifier.mapSheetLead().padding(top = state.boardsTop)) }
        // Shared with someone who isn't signed in: the page's one call to sign in, where their place would be.
        state.signedOut?.let { viewer ->
            item(key = "signedOut") {
                SignedOutPlaceCard(
                    viewer,
                    SignInReason.Leaderboard,
                    onAsk = { reason, create -> state.eventSink(SegmentEvent.AskSignIn(reason, create)) },
                    modifier = Modifier.padding(top = PageRhythm.GroupGap),
                )
            }
        }
        efforts(state)
        // What it's like now (segments/trail-reports).
        state.reports.card?.let { card ->
            item { ConditionsCard(card, state.reports.eventSink, onOpenWorkday = { state.eventSink(SegmentEvent.OpenWorkday(it)) }) }
        }
        state.profile?.let { profile -> item { ProfileCard(profile) } }
        // A river segment's rapids (segments/segment-page), then what's along it (places/amenities), after the profile.
        state.rapids?.let { rapids -> item(key = "rapids") { AmenityCard(rapids) } }
        state.amenities?.let { amenities -> item(key = "amenities") { AmenityCard(amenities) } }
        // After a recent ride, the details riders check (segments/trail-detail-suggestions).
        state.trail.quickCheck?.let { check -> item { QuickCheckCard(check, state.trail.eventSink) } }
        state
            .trailGroups()
            .takeIf { it.isNotEmpty() }
            ?.let { groups ->
                item {
                    TrailDetailGroups(groups.toImmutableList(), title = state.trailTitle, lastConfirmed = state.trailLastConfirmed) {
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
    AppGroup(title = SegmentPageTexts.profileTitle.string(), inset = 0.dp) {
        Text(
            SegmentPageTexts.extremes(profile, units).string(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppChartPanel(Modifier.padding(top = 8.dp)) { SegmentProfileChart(profile) }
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
            columnGap(LeaderCardGap)
            rowGap(PageRhythm.GroupGap)
        },
    ) {
        // Each at least BOARD_CARD_MIN_WIDTH and sharing what's left; two that don't fit wrap rather than shrink.
        val card = Modifier.flex {
            basis(BOARD_CARD_MIN_WIDTH)
            grow(1f)
            shrink(0f)
        }
        LeaderboardCard(
            state.leaderboardTitle,
            state.leaderboard,
            state.showsOwnPlace,
            onClick = { state.eventSink(SegmentEvent.OpenLeaderboard) },
            card,
        )
        state.mayor
            ?.takeIf { state.showsMayor }
            ?.let { mayor -> MayorCard(mayor, onClick = { state.eventSink(SegmentEvent.OpenMayors) }, card, stacked = true) }
    }
}

/**
 * The Leaderboard card (segments/segment-leaderboards), titled [title] ("Best laps" on a ranked track): its leader's time, or that no one
 * is on it, and the viewer's own time and place; the title alone while [leaderboard] hasn't loaded or failed to. Tapping it opens the
 * leaderboard.
 */
@Composable
private fun LeaderboardCard(
    title: AppText,
    leaderboard: LeaderboardSummary?,
    showsOwnPlace: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LeaderCard(
        title = title.string(),
        leader = leaderboard?.leader?.athlete,
        leaderValue = leaderboard?.leader?.let { SegmentPageTexts.leaderboardValue(it).string() }.orEmpty(),
        noneText = leaderboard?.let { SegmentPageTexts.leaderboardNone.string() },
        viewerText = leaderboard?.viewer?.takeIf { showsOwnPlace }?.let { SegmentPageTexts.leaderboardYours(it).string() },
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
    Column(Modifier.padding(top = PageRhythm.GroupGap)) {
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

/** The lines under the sign: the land manager, the race organizer, then the steward (segments/trail-updates). */
private val SegmentState.lookedAfterBy
    get() = listOfNotNull(landManager, raceOrganizer, steward)

/** Over the boards: a section's gap under who looks after it, little right under the sign or the group choices. */
private val SegmentState.boardsTop: Dp
    get() = if (lookedAfterBy.isEmpty() || group?.offered == true) 4.dp else PageRhythm.SectionGap - STEWARD_LINE_SLACK

/** What the line of who looks after it keeps under its text, the rest of its touch height. */
private val STEWARD_LINE_SLACK = 12.dp

/** The narrowest a board card gets before the row wraps it under the other. */
private val BOARD_CARD_MIN_WIDTH = 148.dp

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
        modifier = Modifier.padding(top = 12.dp),
    )
}

/** The name sheet while it's open, and the confirmation before the viewer's own proposal is deleted. */
@Composable
private fun SegmentNameDialogs(state: SegmentState) {
    PlaceNameDialogs(state.names)
}
