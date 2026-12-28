package io.github.solcott.activitytracker.data.sites

import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.readArea
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.boxAround
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.uistate.pageOf
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * The AppView's reads behind the Venue strip of Add and Edit activity (sites/venues): the athlete's own venues and the track-start
 * suggestion, venues by name, and venues near one location fix. A fix is never stored here: it's rounded ([rounded]) and sent only in the
 * nearby query's box.
 */
@Inject
class VenuePicks(private val clients: SessionClients) {
    /** The athlete's venues fitting [activity]'s sport, most sessions first, and where its track starts; its athlete's alone. */
    suspend fun activityVenues(activity: AtUri): GetActivityVenues.Output =
        clients.appView.query(GetActivityVenues.method, GetActivityVenues.Params(activity))

    /** The athlete's venues admitting [type], for an activity not saved yet, most sessions first; their own alone. */
    suspend fun ownVenues(type: ActivityType): GetActivityVenues.Output =
        clients.appView.query(GetActivityVenues.method, GetActivityVenues.Params(sport = type.sport, subSport = type.subSport))

    /**
     * Up to [limit] venues holding any of [facilities] whose name contains [query], best match first, nearest [near] within a match. [near]
     * is sent rounded to 0.01° ([rounded]), like the Nearby box.
     */
    suspend fun search(query: String, facilities: List<String>, near: GeoPoint? = null, limit: Int = SEARCH_LIMIT): List<SiteView> {
        val at = near?.let(::rounded)
        return clients.appView
            .query(
                SearchSiteNames.method,
                SearchSiteNames.Params(
                    query,
                    nearLat = at?.lat?.toE7(),
                    nearLng = at?.lng?.toE7(),
                    kinds = listOf(SiteKind.VENUE),
                    facilities = facilities,
                    limit = limit,
                ),
            )
            .sites
    }

    /**
     * The venues holding any of [facilities] within [NEARBY_RADIUS_M] each way of [fix], up to [NEARBY_CAP], nearest first, each with its
     * distance in whole metres from [fix]. The box is built around [fix] rounded to 0.01° ([rounded]), so the query names no closer point.
     */
    suspend fun near(fix: GeoPoint, facilities: List<String>): List<NearVenue> {
        val at = rounded(fix)
        // A box across the antimeridian is read as its two sides, since a search box can't wrap.
        val read =
            boxAround(at.lat, at.lng, NEARBY_RADIUS_M).parts().flatMap { part ->
                val box =
                    SearchSites.Params(
                        minLat = part.south.toE7(),
                        minLng = part.west.toE7(),
                        maxLat = part.north.toE7(),
                        maxLng = part.east.toE7(),
                        kinds = listOf(SiteKind.VENUE),
                        facilities = facilities,
                        limit = Paging.MAX_LIMIT,
                    )
                readArea(NEARBY_CAP, NEARBY_MAX_REQUESTS, keyOf = SiteView::uri) { cursor ->
                        val page = clients.appView.query(SearchSites.method, box.copy(cursor = cursor))
                        pageOf(page.sites, page.cursor)
                    }
                    .items
            }
        return read
            .distinctBy { it.uri }
            .map { site ->
                val venue = pointE7(site.record.lat, site.record.lng)
                NearVenue(site, TrackMath.distanceMeters(at.lat, at.lng, venue.lat, venue.lng).roundToInt())
            }
            .sortedBy { it.distance }
            .take(NEARBY_CAP)
    }

    companion object {
        /** How far each way of the fix the Nearby box reaches, in metres (sites/venues). */
        const val NEARBY_RADIUS_M: Double = 25_000.0

        /** The most venues Nearby lists. */
        const val NEARBY_CAP: Int = 100

        /** [fix] rounded to 0.01° each way, about 1 km: all of it that leaves the device. */
        fun rounded(fix: GeoPoint): GeoPoint = GeoPoint(round2(fix.lat), round2(fix.lng))

        private fun round2(degrees: Double): Double = (degrees * HUNDREDTHS).roundToLong() / HUNDREDTHS
    }
}

/** A venue near a location fix, [distance] whole metres from it. */
data class NearVenue(val site: SiteView, val distance: Int)

private const val HUNDREDTHS = 100.0
private const val SEARCH_LIMIT = 10
private const val NEARBY_MAX_REQUESTS = 2
