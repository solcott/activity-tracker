package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.ActivityCrags
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.siteCentre
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.math.roundToLong
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.between
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.select

/**
 * The crag a climb's track visits (sites/crags): the athlete's [pick] when it names a live crag of one of [kinds] within [CragDwell.NEAR_M]
 * of the track, none for a pick of none, and otherwise the one the dwell rule chooses. Lists the crags near the track in [ActivityCrags]
 * for the athlete's Crag strip.
 */
@Suppress("LongParameterList") // The visit and its track, as the summit and dive placers take them, plus the pick.
internal fun JdbcTransaction.placeCrag(
    activity: String,
    trackUri: String,
    author: Did,
    kinds: List<String>,
    pieces: List<List<TimedPoint>>,
    pick: CragPick?,
): ResultRow? {
    val box = CragDwell.searchBox(pieces)
    if (kinds.isEmpty() || box == null) return null
    val rows = liveSitesInBox(box, kinds).associateBy { it[Sites.uri] }
    val placement =
        CragDwell.place(
            pieces,
            rows.values.map { CragDwell.Crag(it[Sites.uri], it.siteCentre(), it[Sites.radiusM].toDouble(), it[Sites.firstIndexedAt]) },
        )
    ActivityCrags.batchInsert(placement.near, shouldReturnGeneratedValues = false) { near ->
        this[ActivityCrags.activityUri] = activity
        this[ActivityCrags.siteUri] = near.crag.uri
        this[ActivityCrags.trackUri] = trackUri
        this[ActivityCrags.authorDid] = author.value
        this[ActivityCrags.distanceM] = near.distance
        this[ActivityCrags.chosen] = near.crag == placement.chosen
    }
    val near = placement.near.map { it.crag.uri }.toSet()
    val chosen =
        when {
            pick == null -> placement.chosen?.uri
            pick.site == null -> null
            pick.site?.value in near -> pick.site?.value
            else -> placement.chosen?.uri
        }
    return chosen?.let(rows::get)
}

/**
 * The surf spot a board session's track visits by dwell (sites/water-spots): the live site of [kinds] whose radius held most of its time,
 * as for a crag but with no pick and no list of the spots near it, with the whole seconds the track spent inside it.
 */
internal fun spotDwellVisit(kinds: List<String>, pieces: List<List<TimedPoint>>, reach: Double): Pair<ResultRow, Long?>? {
    val box = CragDwell.searchBox(pieces, maxOf(reach, CragDwell.NEAR_M))
    if (kinds.isEmpty() || box == null) return null
    val rows = liveSitesInBox(box, kinds).associateBy { it[Sites.uri] }
    val placement =
        CragDwell.place(
            pieces,
            rows.values.map { CragDwell.Crag(it[Sites.uri], it.siteCentre(), it[Sites.radiusM].toDouble(), it[Sites.firstIndexedAt]) },
        )
    val chosen = placement.chosen ?: return null
    return rows.getValue(chosen.uri) to placement.inside
}

/** The live sites of [kinds] whose centre lies in [box] (south, west, north and east, in degrees). */
private fun liveSitesInBox(box: DoubleArray, kinds: List<String>): List<ResultRow> {
    val (south, west, north, east) = box.map { (it * E7).roundToLong().toInt() }
    return Sites.select(Sites.uri, Sites.kind, Sites.latE7, Sites.lngE7, Sites.radiusM, Sites.firstIndexedAt)
        .where {
            (Sites.status inList LIVE_STATUSES) and
                (Sites.kind inList kinds) and
                Sites.latE7.between(south, north) and
                Sites.lngE7.between(west, east)
        }
        .toList()
}

/** The activity a segment track's URI belongs to: the one sharing its rkey. */
internal fun activityOfTrackUri(trackUri: String): String? {
    val uri = AtUri(trackUri)
    return uri.rkey?.let { AtUri.of(Did(uri.authority), Nsid.FEED_ACTIVITY, it).value }
}

private const val E7 = 1e7
