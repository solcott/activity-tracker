package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.ActivityCrags
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.index.siteCentre
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.location.TimedPoint
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert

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
    val placement = CragDwell.place(pieces, rows.values.map { it.dwellCrag() })
    ActivityCrags.batchInsert(placement.near, shouldReturnGeneratedValues = false) { near ->
        this[ActivityCrags.activityUri] = activity
        this[ActivityCrags.siteUri] = near.crag.uri
        this[ActivityCrags.trackUri] = trackUri
        this[ActivityCrags.authorDid] = author.value
        this[ActivityCrags.distanceM] = near.distance
        this[ActivityCrags.chosen] = near.crag == placement.chosen
    }
    val chosen =
        when {
            pick == null -> placement.chosen?.uri
            pick.site == null -> null
            pick.site?.value in placement.within -> pick.site?.value
            else -> placement.chosen?.uri
        }
    return chosen?.let(rows::get)
}

/**
 * The surf spot a board session's track visits by dwell (sites/water-spots): the live site of [kinds] whose radius held most of its time,
 * as for a crag but with no pick and no list of the spots near it, with the whole seconds the track spent inside it.
 */
internal fun spotDwellVisit(kinds: List<String>, pieces: List<List<TimedPoint>>, reach: Double): SiteReach? {
    val box = CragDwell.searchBox(pieces, maxOf(reach, CragDwell.NEAR_M)).takeIf { kinds.isNotEmpty() } ?: return null
    val rows = liveSitesInBox(box, kinds).associateBy { it[Sites.uri] }
    val placement = CragDwell.place(pieces, rows.values.map { it.dwellCrag() })
    return placement.chosen?.let { SiteReach(rows.getValue(it.uri), null, placement.inside) }
}

/** A site row as the dwell rule places it. */
private fun ResultRow.dwellCrag() =
    CragDwell.Crag(this[Sites.uri], siteCentre(), this[Sites.radiusM].toDouble(), this[Sites.firstIndexedAt])

/** The activity a segment track's URI belongs to: the one sharing its rkey. */
internal fun activityOfTrackUri(trackUri: String): String? {
    val uri = AtUri(trackUri)
    return uri.rkey?.let { AtUri.of(Did(uri.authority), Nsid.FEED_ACTIVITY, it).value }
}
