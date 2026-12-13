package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.settled
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.waterKindOf
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Whether the viewer can cut a segment from [record]'s route: it's [own], its full track and their privacy zones were read, and its sport
 * has a group.
 */
internal fun canCreateSegment(own: Boolean, ownRoute: OwnRoute, record: ActivityRecord): Boolean =
    own && ownRoute.track != null && ownRoute.zonesRead && SegmentSport.of(record.sport, record.subSport) != null

/**
 * Whether the viewer can create a dive site from [record] (sites/site-creation): it's [own], a dive outside a pool, its track has a
 * position and their privacy zones were read, and it visits no live site ([site], as `activityView.site`). Whether its entry may be public
 * the create screen says.
 */
internal fun canCreateDiveSite(own: Boolean, ownRoute: OwnRoute, record: ActivityRecord, site: SiteViewBasic?): Boolean =
    own &&
        record.sport == Sport.DIVE &&
        record.subSport != SubSport.POOL &&
        record.subSport != SubSport.POOL_APNEA &&
        !ownRoute.track.isNullOrEmpty() &&
        ownRoute.zonesRead &&
        site?.let { SegmentStatus.of(it.status) == SegmentStatus.PROPOSED || SegmentStatus.of(it.status) == SegmentStatus.ACTIVE } != true

/**
 * Whether the viewer can add a spot from [record] (sites/water-spots): it's [own], a surf, kiteboard, windsurf or SUP session or an
 * open-water swim ([SiteKind.waterKindOf]), its track has a position and their privacy zones were read, and it visits no live site.
 */
internal fun canCreateSpot(own: Boolean, ownRoute: OwnRoute, record: ActivityRecord, site: SiteViewBasic?): Boolean =
    own &&
        SiteKind.waterKindOf(record.sport, record.subSport) != null &&
        !ownRoute.track.isNullOrEmpty() &&
        ownRoute.zonesRead &&
        site?.let { SegmentStatus.of(it.status) == SegmentStatus.PROPOSED || SegmentStatus.of(it.status) == SegmentStatus.ACTIVE } != true

/** An activity's efforts as its page shows them: runs grouped by overlapping spans, and lifts apart (segments/segment-lifts). */
internal data class ActivityEfforts(
    val runs: ImmutableList<SegmentEffortGroup> = persistentListOf(),
    val lifts: ImmutableList<LiftRides> = persistentListOf(),
    /** The lift rides themselves, to name the laps they match ([namedLiftLaps]). */
    val liftEfforts: ImmutableList<EffortView> = persistentListOf(),
    /** Its lap tracks, one row each (segments/lap-tracks), apart from its runs. */
    val tracks: ImmutableList<TrackSession> = persistentListOf(),
    /** Whether their load has ended, answered or failed ([settled]). */
    val settled: Boolean = false,
)

/**
 * [activity]'s segment efforts, its runs grouped by overlapping spans ([groupEfforts]) and its lift rides counted per lift ([liftRidesOf]),
 * reloaded with [loadKey] and retained with the page, in their own load: they're extra, so a slow or failed load never holds up the page,
 * and a failure keeps what was shown, quietly: none on a first load, so no section.
 */
@Composable
internal fun rememberSegments(activity: AtUri, loadKey: Int, segments: SegmentRepository): ActivityEfforts =
    produceRetainedContentState(ActivityEfforts(), loadKey) {
            outcomeFlow {
                val (tracks, efforts) = segments.activitySegments(activity).partition(::isTrackEffort)
                val (lifts, runs) = efforts.partition(::isLiftRide)
                ActivityEfforts(groupEfforts(runs), liftRidesOf(lifts), lifts.toImmutableList(), trackSessionsOf(tracks))
            }
        }
        .let { it.data.copy(settled = it.settled) }
