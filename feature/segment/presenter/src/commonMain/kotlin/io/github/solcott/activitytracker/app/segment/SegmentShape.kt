package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityCards
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.rememberAmenityPicks
import io.github.solcott.activitytracker.app.amenity.rememberAmenityRows
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.uistate.ContentState
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList

/**
 * What a segment's page shows of its read, wherever it came from (segments/segment-page): the signed-in page's and the page shared with
 * someone who isn't signed in (segments/signed-out-segment-pages) build it alike, so both show the same segment the same way.
 */
@Immutable
internal data class SegmentShape(
    /** The page's content: the segment of [detail][rememberSegmentShape]'s read. */
    val content: ContentState<SegmentView?>,
    val polyline: String?,
    val profile: SegmentProfile?,
    val group: GroupSwitcher?,
    val credit: SegmentCredit?,
    val raceOrganizer: StewardLine?,
    /** A river segment's rapids in its direction, sharing [amenities]' selection. */
    val rapids: AmenityList?,
    /** What's along the segment in its direction (places/amenities). */
    val amenities: AmenityList?,
) {
    val segment: SegmentView?
        get() = content.data
}

/**
 * [detail] (a segment and its profile, from one read) as its page shows it, with [alongFound], what's along it (extra: null while it loads
 * or when it failed), in [units], its race organizer's line worded at [clock]'s now.
 */
@Composable
internal fun rememberSegmentShape(
    detail: ContentState<GetSegment.Output?>,
    alongFound: ImmutableList<Amenity>?,
    units: UnitSystem,
    clock: Clock,
): SegmentShape {
    // The segment and its profile come from one read; the screen's content is the segment.
    val content = detail.mapContent { it?.segment }
    val profile = remember(detail.data) { detail.data?.let(::segmentProfileOf) }
    val segment = content.data
    val polyline = remember(segment) { segment?.let { mapLine(it.record.line) } }
    val group = remember(segment, detail.data?.groupMembers) { segment?.let { GroupSwitcher.of(it, detail.data?.groupMembers.orEmpty()) } }
    // Its map has no camera of its own, so the card's focus frames a selected mark.
    val amenityRows = rememberAmenityRows(alongFound, AmenityPlace.Segment, units, segment?.distanceMeters?.toDouble())
    // A river segment's rapids make their own card after the profile, sharing the selection (segments/segment-page).
    val picks = rememberAmenityPicks()
    val cards = remember(amenityRows) { AmenityCards.of(amenityRows) }
    return SegmentShape(
        content = content,
        polyline = polyline,
        profile = profile,
        group = group,
        credit = segment?.record?.let(::creditOf),
        raceOrganizer = raceOrganizerLine(segment, clock),
        rapids = picks.list(cards.rapids, AmenityCard.Rapids),
        amenities = picks.list(cards.along, AmenityCard.AlongTheWay),
    )
}

/** The segment to show after [switch]: the one it names when it is in [group], else still [shown]. */
internal fun shownAfter(group: GroupSwitcher?, switch: SegmentEvent.SwitchGroup, shown: String): String =
    group?.offering(switch.uri)?.value ?: shown

/** [segment]'s race organizer's line at [clock]'s now on the device's clock (segments/trail-updates); null when no course grant counts. */
private fun raceOrganizerLine(segment: SegmentView?, clock: Clock): StewardLine? =
    segment?.raceOrganizer?.let { TrailStewardTexts.raceOrganizerLine(it, clock.now(), TimeZones.device()) }
