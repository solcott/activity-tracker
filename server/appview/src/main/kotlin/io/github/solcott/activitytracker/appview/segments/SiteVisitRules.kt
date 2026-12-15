package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.pointInBox
import io.github.solcott.activitytracker.appview.db.SiteCells
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.siteCentre
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.location.GeoBox
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.math.roundToLong
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.select

// How each site kind's visit rule places a track's visits (sites/site-visits, sites/summits), and the tiers a visit is written at.

/** The live site of the entry-rule [kinds] a track may visit whose centre is nearest its entry, among those whose radius holds it. */
internal fun entryVisit(kinds: List<String>, pieces: List<List<TimedPoint>>): ResultRow? {
    val entry = pieces.firstOrNull { it.isNotEmpty() }?.first()?.point
    if (kinds.isEmpty() || entry == null) return null
    return liveSitesIn(listOf(SegmentCells.cellOf(entry.lat, entry.lng)), kinds)
        .map { it to SegmentGeometry.distanceMeters(it.siteCentre(), entry) }
        .filter { (row, distance) -> distance <= row[Sites.radiusM] }
        .minWithOrNull(compareBy({ it.second }, { it.first[Sites.firstIndexedAt] }, { it.first[Sites.uri] }))
        ?.first
}

/**
 * Each live site of the approach-rule [kinds] a track may visit, in [cells], that its [pieces] come within the site's radius of, with the
 * whole seconds from the track's start to the first time they did, in the order reached.
 */
internal fun approachVisits(kinds: List<String>, pieces: List<List<TimedPoint>>, cells: Set<Long>): List<SiteReach> {
    val start = pieces.firstOrNull { it.isNotEmpty() }?.first()?.t
    if (kinds.isEmpty() || cells.isEmpty() || start == null) return emptyList()
    return liveSitesIn(cells, kinds)
        .mapNotNull { row ->
            SegmentGeometry.firstApproach(pieces, row.siteCentre(), row[Sites.radiusM].toDouble())?.let { t ->
                SiteReach(row, (t - start).roundToLong().coerceAtLeast(0))
            }
        }
        .sortedWith(compareBy({ it.seconds }, { it.site[Sites.uri] }))
}

/** The live sites of [kinds] with a cell among [cells], each once: their URI, kind, centre, radius and when first indexed. */
private fun liveSitesIn(cells: Collection<Long>, kinds: List<String>): List<ResultRow> =
    Sites.join(SiteCells, JoinType.INNER, Sites.uri, SiteCells.siteUri)
        .select(Sites.uri, Sites.kind, Sites.latE7, Sites.lngE7, Sites.radiusM, Sites.firstIndexedAt)
        .where { (SiteCells.cell inList cells) and (Sites.status inList LIVE_STATUSES) and (Sites.kind inList kinds) }
        .withDistinct()
        .toList()

/**
 * The live sites of [kinds] whose centre lies in [box], on either side of the antimeridian it may cross: their URI, kind, centre, radius
 * and when first indexed, as [liveSitesIn] reads them.
 */
internal fun liveSitesInBox(box: GeoBox, kinds: List<String>): List<ResultRow> =
    Sites.select(Sites.uri, Sites.kind, Sites.latE7, Sites.lngE7, Sites.radiusM, Sites.firstIndexedAt)
        .where { (Sites.status inList LIVE_STATUSES) and (Sites.kind inList kinds) and pointInBox(Sites.latE7, Sites.lngE7, box) }
        .toList()

/**
 * Sets a site visit's tiered columns from [activity], as written and as re-tiered: its tier (the narrowest of the activity's and its Map
 * category's), and, for a visit to a site of [kind] dive, the dive's conditions from every held tier with its Dive category's tier, the
 * only tier they're served at. A visit to a site of any other kind has no conditions, and its own tier stands for theirs.
 */
internal fun visitTiers(activity: ActivityTiers, kind: String): (UpdateBuilder<*>) -> Unit {
    val visitTier = activity.narrowestOf(DetailCategory.MAP)
    if (kind != SiteKind.DIVE) {
        return {
            it[SiteVisits.visibility] = visitTier
            it[SiteVisits.minTemperature] = null
            it[SiteVisits.visibilityCm] = null
            it[SiteVisits.maxDepthCm] = null
            it[SiteVisits.diveTier] = visitTier
        }
    }
    val conditions = activity.exactRecord.dive ?: ActivityDive()
    val diveTier = activity.narrowestOf(DetailCategory.DIVE)
    return {
        it[SiteVisits.visibility] = visitTier
        it[SiteVisits.minTemperature] = conditions.minTemperature
        it[SiteVisits.visibilityCm] = conditions.visibility
        it[SiteVisits.maxDepthCm] = conditions.maxDepth
        it[SiteVisits.diveTier] = diveTier
    }
}

/** A timed point's position. */
internal val TimedPoint.point: GeoPoint
    get() = GeoPoint(lat, lng)

/**
 * A site a track visits, the whole [seconds] from the track's start until it reached it (null when its rule keeps no time), and the whole
 * seconds it spent [inside] a surf spot it visits by dwell (sites/water-spots; null otherwise).
 */
internal data class SiteReach(val site: ResultRow, val seconds: Long?, val inside: Long? = null)
