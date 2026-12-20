package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityCards
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.rememberAmenityPicks
import io.github.solcott.activitytracker.app.amenity.rememberAmenityRows
import io.github.solcott.activitytracker.app.amenity.rememberPlaceAmenities
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.goals.GoalDetailScreen
import io.github.solcott.activitytracker.app.goals.MarkTexts
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.names.rememberPlaceNames
import io.github.solcott.activitytracker.app.names.sharedPlaceOf
import io.github.solcott.activitytracker.app.rememberBoardSummary
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.SegmentStars
import io.github.solcott.activitytracker.data.segments.TrailContributions
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.MayorPeriod
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.combineOutcomes
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentStates
import io.github.solcott.uistate.contentStatesOf
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

@CircuitInject(SegmentScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "LongParameterList") // An event per action on the segment and its board; a repository per part of the page.
fun SegmentPresenter(
    screen: SegmentScreen,
    navigator: Navigator,
    segments: SegmentRepository,
    stars: SegmentStars,
    names: SegmentNames,
    trailContributions: TrailContributions,
    trailReports: TrailReports,
    feed: FeedRepository,
    clubs: ClubRepository,
    goals: GoalRepository,
    units: UnitsRepository,
    amenities: AmenityRepository,
    clock: Clock,
    photoReminder: PhotoReminderSetting,
): SegmentState {
    // The segment shown: the screen's, or another of its segment group chosen on the page (segments/segment-groups), swapped in place so
    // the page
    // keeps its place and back still leaves it.
    var shown by rememberRetained { mutableStateOf(screen.uri) }
    val uri = AtUri(shown)
    var starred by remember { mutableStateOf<Boolean?>(null) }
    val reload = rememberReload()
    val flights = rememberSingleFlight()

    // Retained, so coming back from an effort's activity shows the segment at once; a retry restarts both reads under it.
    val (detail, ownEfforts) =
        produceRetainedContentStates(
            contentStatesOf<GetSegment.Output?, ImmutableList<EffortView>>(null, persistentListOf()),
            shown,
            reload.key,
        ) {
            combineOutcomes(
                // The viewer's own proposals, edits and votes show at once, laid over each read until the AppView catches up.
                combine(segments.segmentDetailOutcome(uri), names.changes, trailContributions.changes, trailReports.changes) {
                    outcome,
                    _,
                    _,
                    _ ->
                    outcome.mapData { it.copy(segment = trailReports.applyTo(trailContributions.applyTo(names.applyTo(it.segment)))) }
                },
                segments.ownEffortsOutcome(uri).map { outcome ->
                    outcome.mapData { efforts -> efforts.sortedBy { it.elapsed }.toImmutableList() }
                },
            )
        }
    // The segment and its profile come from one read; the screen's content is the segment.
    val content = detail.mapContent { it?.segment }
    val profile = remember(detail.data) { detail.data?.let(::segmentProfileOf) }
    val segment = content.data
    val polyline = remember(segment) { segment?.let { mapLine(it.record.line) } }
    val group = remember(segment, detail.data?.groupMembers) { segment?.let { GroupSwitcher.of(it, detail.data?.groupMembers.orEmpty()) } }
    // The star is extra: unknown (null) hides it rather than showing it unstarred.
    LaunchedEffect(shown, reload.key) { if (!flights.isRunning(SegmentEvent.ToggleStar)) starred = stars.isStarred(uri) }
    // A lift, snowmobile segment or sled run has no boards (segments/segment-lifts, segments/segment-page), so it's never treated as one
    // that could.
    val active = segment?.let { SegmentStatus.of(it.status) == SegmentStatus.ACTIVE && it.ranksEfforts } == true
    val boards = rememberBoards(segments, uri, screen.board, active, reload.key)
    val pathUris = remember(segment?.paths) { segment?.paths.orEmpty().toImmutableList() }
    val trails = rememberTrails(segments, pathUris)

    val placeNames =
        rememberPlaceNames(
            place = uri,
            currentName = segment?.currentName.orEmpty(),
            proposals = remember(segment?.nameProposals) { segment?.nameProposals.orEmpty().toImmutableList() },
            canPropose = segment?.viewer?.canProposeName == true,
            canVote = segment?.viewer?.canVoteOnNames == true,
            sharedPlace = segment?.let(::sharedPlaceOf),
            names = names,
        )

    val timeGoal = rememberTimeGoal(goals, segment, reload.key)
    val trail = rememberTrailFields(segment, trailContributions)
    val reports =
        rememberReportFields(segment, ownEfforts.data, trailReports, feed, clubs, clock, rememberPhotoReminder(photoReminder)) {
            navigator.goTo(it)
        }

    // What's along the segment, in its direction (places/amenities): extra, so no card and no error until it loads or when it fails. Its
    // map has no camera of its own, so the card's focus frames a selected mark.
    val unitSystem by units.units.collectAsState()
    val alongFound = rememberPlaceAmenities(amenities, uri, reload.key)
    val amenityRows = rememberAmenityRows(alongFound, AmenityPlace.Segment, unitSystem, segment?.distanceMeters?.toDouble())
    // A river segment's rapids make their own card after the profile, sharing the selection (segments/segment-page).
    val picks = rememberAmenityPicks()
    val cards = remember(amenityRows) { AmenityCards.of(amenityRows) }
    val rapidList = picks.list(cards.rapids, AmenityCard.Rapids)
    val amenityList = picks.list(cards.along, AmenityCard.AlongTheWay)

    return SegmentState(
        content = content,
        polyline = polyline,
        // The viewer's own efforts are extra too: the segment shows without them, and no error, when they fail to load.
        efforts = ownEfforts.data,
        starred = starred,
        credit = segment?.record?.let(::creditOf),
        mayor = boards.mayor,
        leaderboard = boards.leaderboard,
        trails = trails,
        names = placeNames,
        profile = profile,
        group = group,
        shown = uri,
        trail = trail,
        reports = reports,
        timeGoal = timeGoal,
        amenities = amenityList,
        raceOrganizer = raceOrganizerLine(segment, clock),
        rapids = rapidList,
    ) { event ->
        when (event) {
            SegmentEvent.Back -> navigator.pop()
            is SegmentEvent.OpenClub -> navigator.goTo(ClubScreen(event.did))
            is SegmentEvent.OpenWorkday -> ClubEventScreen.of(event.uri)?.let(navigator::goTo)
            SegmentEvent.Retry -> reload.retry()
            SegmentEvent.TimeGoal ->
                timeGoal?.let { row -> navigator.goTo(row.goalUri?.let(::GoalDetailScreen) ?: NewGoalScreen(segment = shown)) }
            SegmentEvent.ToggleStar -> {
                val loaded = segment
                val was = starred
                if (loaded != null && was != null) {
                    flights.launch(SegmentEvent.ToggleStar) {
                        // Shown at once; the write is queued, so only a refusal (a lost grant) takes it back.
                        starred = !was
                        runSuspendCatching { stars.setStarred(StrongRef(loaded.uri, loaded.cid), starred = !was) }
                            .onFailure { starred = was }
                    }
                }
            }
            is SegmentEvent.OpenActivity -> navigator.goTo(ActivityDetailScreen(event.uri.value))
            SegmentEvent.OpenOriginal -> segment?.duplicateOf?.let { navigator.goTo(SegmentScreen(it.value)) }
            SegmentEvent.OpenMap -> navigator.goTo(SegmentMapScreen(shown))
            is SegmentEvent.OpenTrail -> navigator.goTo(PathScreen(event.uri.value, segment?.record?.sport))
            SegmentEvent.OpenLeaderboard ->
                segment
                    ?.takeIf { SegmentStatus.of(it.status) == SegmentStatus.ACTIVE }
                    ?.let { navigator.goTo(SegmentLeaderboardScreen(it.uri.value, it.currentName, screen.board)) }
            SegmentEvent.OpenMayors ->
                segment?.takeIf { active }?.let { navigator.goTo(SegmentMayorsScreen(it.uri.value, it.currentName, screen.board)) }
            // Shown in place: the page keeps its scroll and bar while the chosen segment loads over the last one (ui/content-loading).
            is SegmentEvent.SwitchGroup -> shown = shownAfter(group, event, shown)
        }
    }
}

/** The segment to show after [switch]: the one it names when it is in [group], else still [shown]. */
private fun shownAfter(group: GroupSwitcher?, switch: SegmentEvent.SwitchGroup, shown: String): String =
    group?.offering(switch.uri)?.value ?: shown

/**
 * The Mayor (segments/segment-mayors) and the leaderboard's leader (segments/segment-leaderboards) of [uri] on [board], read at one entry
 * each while [active]. Both are extra: a failed read leaves the last one shown, or none, and the card shows without it.
 */
@Composable
private fun rememberBoards(segments: SegmentRepository, uri: AtUri, board: String?, active: Boolean, loadKey: Int): BoardReads =
    BoardReads(
        mayor =
            rememberBoardSummary(uri, loadKey, enabled = active, viewerOf = { it.viewer }, summary = ::MayorSummary) {
                segments.mayorsPage(uri, MayorPeriod.LAST_90_DAYS, LeaderboardScope.EVERYONE, board, limit = 1)
            },
        leaderboard =
            rememberBoardSummary(uri, loadKey, enabled = active, viewerOf = { it.viewer }, summary = ::LeaderboardSummary) {
                segments.leaderboardPage(uri, LeaderboardPeriod.ALL_TIME, LeaderboardScope.EVERYONE, board, limit = 1)
            },
    )

/** What the page shows of an active segment's two boards: each in brief, or null before it's read, when it failed, or when inactive. */
private class BoardReads(val mayor: MayorSummary?, val leaderboard: LeaderboardSummary?)

/** The trails and roads at [pathUris], by name, for the heading (segments/segment-page); extra, and left out when they fail to load. */
@Composable
private fun rememberTrails(segments: SegmentRepository, pathUris: ImmutableList<AtUri>): ImmutableList<SegmentTrail> =
    rememberRetainedExtra(pathUris) {
        if (pathUris.isEmpty()) {
            persistentListOf()
        } else {
            runSuspendCatching { segments.pathViews(pathUris) }.getOrNull()?.map { SegmentTrail(it.uri, it.name) }?.toImmutableList()
        }
    } ?: persistentListOf()

/**
 * The athlete's time goal on [segment] (goals/goal-marks, design decision 10), read from their own goals, which `getGoals` already serves
 * them, again with each change to their goals: its line, or Set a time goal. Null where efforts aren't ranked (`ranksEfforts`), before the
 * segment loads, and when the read fails, so the page shows without it.
 */
@Composable
private fun rememberTimeGoal(goals: GoalRepository, segment: SegmentView?, loadKey: Int): SegmentTimeGoal? {
    val uri = segment?.uri?.value?.takeIf { segment.ranksEfforts && segment.track == null }
    val changes by goals.changes.collectAsState()
    val own by
        produceState<List<GoalView>?>(null, uri, loadKey, changes) {
            if (uri != null) value = runSuspendCatching { goals.goals(goals.did.value) }.getOrNull() ?: value
        }
    return remember(uri, own) {
        val read = own
        if (uri == null || read == null) {
            null
        } else {
            MarkTexts.segmentGoal(read, uri)?.let { SegmentTimeGoal(it.uri.value, MarkTexts.segmentGoalLine(it)) }
                ?: SegmentTimeGoal(null, MarkTexts.setTimeGoal)
        }
    }
}

/** [segment]'s race organizer's line at [clock]'s now on the device's clock (segments/trail-updates); null when no course grant counts. */
private fun raceOrganizerLine(segment: SegmentView?, clock: Clock): StewardLine? =
    segment?.raceOrganizer?.let { TrailStewardTexts.raceOrganizerLine(it, clock.now(), TimeZones.device()) }
