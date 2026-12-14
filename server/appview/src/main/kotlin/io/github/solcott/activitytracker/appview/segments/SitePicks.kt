package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityVenueStarts
import io.github.solcott.activitytracker.appview.db.SiteVenueFacilities
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.SiteKinds
import io.github.solcott.activitytracker.appview.index.siteCentre
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.app.admitsAny
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.math.roundToLong
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.between
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select

/**
 * The sites [activity]'s picks give it with no usable track: the crag it picked, when live and of one of [cragKinds] it may visit
 * (sites/crags), and the venue, when [pickedVenue] gives it (sites/venues). The caller checks the athlete's segment matching.
 */
internal fun JdbcTransaction.tracklessPicks(activity: ResultRow, record: ActivityRecord, cragKinds: Set<String>): List<ResultRow> {
    val visited = SiteKinds.visitedBy(activity[Activities.sport], activity[Activities.subSport])
    val kinds = visited.filter { it in cragKinds }
    val crag =
        record.crag
            ?.site
            ?.value
            ?.takeIf { kinds.isNotEmpty() }
            ?.let { pick ->
                Sites.select(Sites.uri, Sites.kind)
                    .where { (Sites.uri eq pick) and (Sites.status inList LIVE_STATUSES) and (Sites.kind inList kinds) }
                    .firstOrNull()
            }
    val venue =
        if (SiteKind.VENUE in visited) {
            pickedVenue(record.venue, VenueAttempt(activity[Activities.sport], activity[Activities.subSport], emptyList()))
        } else {
            null
        }
    return listOfNotNull(crag, venue)
}

/**
 * For a track job (sites/venues): records the venue [pieces] start in as [activityUri]'s suggestion ([recordVenueStart]) and gives the
 * venue its pick names when [pickedVenue] admits it. Null, recording nothing, when its activity visits no venue ([siteKinds]).
 */
@Suppress("LongParameterList") // The track's activity, URI and author, its activity row and record, its pieces and kinds.
internal fun JdbcTransaction.trackVenue(
    activityUri: String,
    trackUri: String,
    author: Did,
    activity: ResultRow,
    record: ActivityRecord,
    pieces: List<List<TimedPoint>>,
    siteKinds: Collection<String>,
): ResultRow? {
    if (SiteKind.VENUE !in siteKinds) return null
    val attempt = VenueAttempt(activity[Activities.sport], activity[Activities.subSport], pieces)
    recordVenueStart(activityUri, trackUri, author, attempt)
    return pickedVenue(record.venue, attempt)
}

// Venue visits (sites/venues, `VisitRule.PICK`): only the athlete's pick gives one, never the track, which only suggests where it started.

/**
 * The venue [pick] names when it gives a visit (sites/venues): a live venue whose facilities admit [attempt]'s sport, and, when the
 * activity has a usable track, whose centre lies within [CragDwell.NEAR_M] of it. Null for no pick, a pick of none, or one failing a check.
 * The caller checks the athlete's segment matching.
 */
@Suppress("ReturnCount") // No pick, no such live venue, facilities that don't admit it, or too far from the track.
internal fun JdbcTransaction.pickedVenue(pick: VenuePick?, attempt: VenueAttempt): ResultRow? {
    val uri = pick?.site?.value ?: return null
    val row =
        Sites.select(Sites.uri, Sites.kind, Sites.latE7, Sites.lngE7, Sites.radiusM)
            .where { (Sites.uri eq uri) and (Sites.kind eq SiteKind.VENUE) and (Sites.status inList LIVE_STATUSES) }
            .firstOrNull() ?: return null
    if (!VenueFacility.admitsAny(venueFacilitiesOf(listOf(uri))[uri].orEmpty(), attempt.sport, attempt.subSport)) return null
    val lines = attempt.pieces.filter { it.isNotEmpty() }.map { piece -> piece.map { GeoPoint(it.lat, it.lng) } }
    if (lines.isEmpty()) return row
    val distance = lines.minOf { SegmentGeometry.distanceToLineMeters(row.siteCentre(), it) }
    return row.takeIf { distance <= CragDwell.NEAR_M }
}

/**
 * Records the live venue whose radius holds the first position of [pieces], when its facilities admit [attempt]'s sport, as [activity]'s
 * track-start suggestion (`ActivityVenueStarts`), replacing any earlier one. Never a visit: the athlete picks it or doesn't. The nearest
 * centre wins when radii overlap.
 */
@Suppress("ReturnCount") // No start, no venue near it, or none holding it that admits the sport.
internal fun JdbcTransaction.recordVenueStart(activity: String, trackUri: String, author: Did, attempt: VenueAttempt) {
    ActivityVenueStarts.deleteWhere { activityUri eq activity }
    val start = attempt.pieces.firstOrNull { it.isNotEmpty() }?.first() ?: return
    val point = GeoPoint(start.lat, start.lng)
    val box = CragDwell.searchBox(listOf(listOf(start)), MAX_VENUE_RADIUS) ?: return
    val (south, west, north, east) = box.map { (it * E7).roundToLong().toInt() }
    val holding =
        Sites.select(Sites.uri, Sites.latE7, Sites.lngE7, Sites.radiusM)
            .where {
                (Sites.kind eq SiteKind.VENUE) and
                    (Sites.status inList LIVE_STATUSES) and
                    Sites.latE7.between(south, north) and
                    Sites.lngE7.between(west, east)
            }
            .map { it to SegmentGeometry.distanceMeters(it.siteCentre(), point) }
            .filter { (row, distance) -> distance <= row[Sites.radiusM] }
    if (holding.isEmpty()) return
    val facilities = venueFacilitiesOf(holding.map { it.first[Sites.uri] })
    val chosen =
        holding
            .filter { (row, _) -> VenueFacility.admitsAny(facilities[row[Sites.uri]].orEmpty(), attempt.sport, attempt.subSport) }
            .minWithOrNull(compareBy({ it.second }, { it.first[Sites.uri] }))
            ?.first ?: return
    ActivityVenueStarts.insert {
        it[activityUri] = activity
        it[siteUri] = chosen[Sites.uri]
        it[ActivityVenueStarts.trackUri] = trackUri
        it[authorDid] = author.value
    }
}

/** The indexed facilities of each of [venues] (`SiteVenueFacilities`); a venue with none is left out. */
internal fun JdbcTransaction.venueFacilitiesOf(venues: Collection<String>): Map<String, List<String>> =
    if (venues.isEmpty()) emptyMap()
    else
        SiteVenueFacilities.select(SiteVenueFacilities.siteUri, SiteVenueFacilities.facility)
            .where { SiteVenueFacilities.siteUri inList venues }
            .groupBy({ it[SiteVenueFacilities.siteUri] }, { it[SiteVenueFacilities.facility] })

/** The widest venue radius, in metres: how far from a track's start a venue's centre may lie and still hold it. */
private val MAX_VENUE_RADIUS = requireNotNull(SiteKind.radiusOf(SiteKind.VENUE)).max.toDouble()

private const val E7 = 1e7
