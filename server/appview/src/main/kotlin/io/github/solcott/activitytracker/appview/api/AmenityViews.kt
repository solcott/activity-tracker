package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.boundedAsyncCache
import io.github.solcott.activitytracker.appview.db.Amenities
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.getOrFetch
import io.github.solcott.activitytracker.appview.index.SiteKinds
import io.github.solcott.activitytracker.appview.index.movedSiteUri
import io.github.solcott.activitytracker.appview.index.resolveHandoff
import io.github.solcott.activitytracker.appview.index.validPositionE7
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityView
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.MAX_ALONG_LINE
import io.github.solcott.activitytracker.lexicon.app.MAX_NEAR_SITE
import io.github.solcott.activitytracker.lexicon.app.MAX_RESULTS
import io.github.solcott.activitytracker.lexicon.app.MAX_SPAN_E7
import io.github.solcott.activitytracker.lexicon.app.SearchAmenities
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.serialization.SerializationException
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * `feed.getPlaceAmenities`' answers (places/amenities) by place URI and revision (its CID), kept an hour. They depend only on the place's
 * line or centre and the amenity table, never on the viewer, who is checked on every call; `AmenityStore.finish` clears them all.
 */
class PlaceAmenityCache(clock: Clock = Clock.System) {
    private val answers = boundedAsyncCache<PlaceRevision, List<AmenityView>>(MAX_PLACES, ttl = 1.hours, clock = clock)

    /** The answer for the place at [uri] in its revision [cid], read by [load] when it isn't held. */
    internal suspend fun answer(uri: String, cid: String, load: suspend () -> List<AmenityView>): List<AmenityView> =
        answers.getOrFetch(PlaceRevision(uri, cid)) { load() }

    /** Drops every answer, so the next call reads the table again. */
    fun clear() = answers.synchronous().invalidateAll()

    /** A place and its revision: an edit to its line or centre is a new CID, so a new answer. */
    private data class PlaceRevision(val uri: String, val cid: String)

    private companion object {
        const val MAX_PLACES = 10_000L
    }
}

/**
 * OpenStreetMap amenities (places/amenities): public reference data the segment importer stages (`AmenityStore`), with no author, so no
 * viewer state, blocks or mutes apply. [placeAmenities] answers for a path, segment or site to whoever `getPath`, `getSegment` or `getSite`
 * serves it to (signed out included), and `NotFound` to anyone else; [search] answers a small box for map browse.
 */
class AmenityViews(private val db: Database, private val cache: PlaceAmenityCache) {
    /**
     * The amenities of the path, segment or site [GetPlaceAmenities.Params.subject] names: along a line, those within 150 m of it and
     * trailheads, parking, put-ins and take-outs within 300 m of a piece's end (the whitewater kinds only along a line open to paddle),
     * ordered along it; near a site, those within its kind's reach (`SiteKindSettings.amenityReach`), nearest first.
     */
    suspend fun placeAmenities(viewer: Did?, params: GetPlaceAmenities.Params): GetPlaceAmenities.Output {
        val place = db.tx { placeOf(viewer, params.subject.value) } ?: throw notFound("Place not found")
        val amenities = cache.answer(place.uri, place.cid) { db.tx { amenitiesOf(place) } }
        return GetPlaceAmenities.Output(amenities)
    }

    /**
     * The amenities of [SearchAmenities.Params.kinds] (every known kind when none are given; unknown ones match nothing) in a box of at
     * most [SearchAmenities.MAX_SPAN_E7] a side, by key, at most [SearchAmenities.MAX_RESULTS]; a wider box returns none, with `tooWide`.
     */
    suspend fun search(params: SearchAmenities.Params): SearchAmenities.Output {
        val box = boxOf(params) ?: return SearchAmenities.Output(emptyList(), tooWide = true)
        val kinds = if (params.kinds.isNullOrEmpty()) AmenityKind.known else params.kinds.orEmpty().filter { it in AmenityKind.known }
        val rows =
            if (kinds.isEmpty()) emptyList()
            else
                db.tx {
                    val inBox = (Amenities.kind inList kinds.distinct()) and pointInBox(Amenities.latE7, Amenities.lngE7, box)
                    // The first keys, each with every dataset's copy, so none is cut short before its newest is chosen.
                    val keys =
                        Amenities.select(Amenities.key, Amenities.kind)
                            .where { inBox }
                            .withDistinct()
                            .orderBy(Amenities.key to SortOrder.ASC, Amenities.kind to SortOrder.ASC)
                            .limit(SearchAmenities.MAX_RESULTS)
                            .map { it[Amenities.key] to it[Amenities.kind] }
                            .toSet()
                    if (keys.isEmpty()) emptyList()
                    else
                        Amenities.selectAll()
                            .where { inBox and (Amenities.key inList keys.map { it.first }.distinct()) }
                            .filter { (it[Amenities.key] to it[Amenities.kind]) in keys }
                }
        return SearchAmenities.Output(onceEach(rows).take(SearchAmenities.MAX_RESULTS).map { it.view() })
    }

    /** [params]' box; null when it's wider than [SearchAmenities.MAX_SPAN_E7] on a side, `InvalidRequest` when it isn't a box. */
    private fun boxOf(params: SearchAmenities.Params): SearchBox? {
        if (!validPositionE7(params.minLat, params.minLng) || !validPositionE7(params.maxLat, params.maxLng)) {
            invalidRequest("The box is outside the globe")
        }
        if (params.minLat > params.maxLat || params.minLng > params.maxLng) invalidRequest("The box's minimum is above its maximum")
        val span = SearchAmenities.MAX_SPAN_E7
        val wide = params.maxLat - params.minLat > span || params.maxLng - params.minLng > span
        return if (wide) null else SearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
    }

    /**
     * The place at [uri] as `getPath`, `getSegment` and `getSite` find it for [viewer]: a handed-off segment's or site's successor, a moved
     * dive site's `feed.site`, only when served to them (and a site only of a known kind); null when none is.
     */
    private fun JdbcTransaction.placeOf(viewer: Did?, uri: String): AmenityPlace? =
        when (AtUri.parseOrNull(uri)?.collection) {
            Nsid.FEED_PATH ->
                Paths.select(Paths.uri, Paths.cid, Paths.lines, Paths.sports)
                    .where { (Paths.uri eq uri) and pathServed() }
                    .firstOrNull()
                    ?.let { row ->
                        AmenityPlace.Line(
                            row[Paths.uri],
                            row[Paths.cid],
                            row[Paths.lines].split('\n').mapNotNull(SegmentGeometry::decodePolyline).filter { it.size >= 2 },
                            // A path without sports (a road, or one indexed before sports) is never open to paddle.
                            paddle = row[Paths.sports]?.split(',')?.contains(SegmentSportGroup.PADDLE) == true,
                        )
                    }
            Nsid.FEED_SEGMENT -> {
                val indexed = { u: String -> Segments.select(Segments.uri).where { Segments.uri eq u }.any() }
                val resolved = uri.takeIf(indexed) ?: resolveHandoff(uri, indexed) ?: uri
                Segments.select(Segments.uri, Segments.cid, Segments.line, Segments.sport)
                    .where { (Segments.uri eq resolved) and SegmentPlace.servedTo(viewer) }
                    .firstOrNull()
                    ?.let { row ->
                        AmenityPlace.Line(
                            row[Segments.uri],
                            row[Segments.cid],
                            listOfNotNull(SegmentGeometry.decodePolyline(row[Segments.line])).filter { it.size >= 2 },
                            paddle = row[Segments.sport] == SegmentSportGroup.PADDLE,
                        )
                    }
            }
            in Nsid.SITE_COLLECTIONS -> {
                val indexed = { u: String -> Sites.select(Sites.uri).where { Sites.uri eq u }.any() }
                val asked = movedSiteUri(uri)
                val resolved = asked.takeIf(indexed) ?: resolveHandoff(asked, indexed) ?: asked
                Sites.select(Sites.uri, Sites.cid, Sites.latE7, Sites.lngE7, Sites.kind)
                    .where { (Sites.uri eq resolved) and SitePlace.servedTo(viewer) and (Sites.kind inList SiteKinds.kinds) }
                    .firstOrNull()
                    ?.let { row ->
                        AmenityPlace.Site(
                            row[Sites.uri],
                            row[Sites.cid],
                            pointE7(row[Sites.latE7], row[Sites.lngE7]),
                            row[Sites.kind],
                        )
                    }
            }
            else -> null
        }

    private fun JdbcTransaction.amenitiesOf(place: AmenityPlace): List<AmenityView> =
        when (place) {
            is AmenityPlace.Line -> amenitiesAlong(place.pieces, place.paddle)
            is AmenityPlace.Site -> nearSite(place.centre, place.kind)
        }

    /** Amenities of the kinds a site of [kind] lists, each within its reach of [centre], nearest first; none for a kind with no reach. */
    private fun JdbcTransaction.nearSite(centre: GeoPoint, kind: String): List<AmenityView> {
        val reach = SiteKinds.of(kind)?.amenityReach.orEmpty()
        val widest = reach.values.maxOrNull() ?: return emptyList()
        val dLat = widest / METERS_PER_DEGREE
        val dLng = widest / (METERS_PER_DEGREE * cos(centre.lat * PI / HALF_TURN).coerceAtLeast(MIN_COS))
        val box =
            SearchBox(
                ((centre.lat - dLat) * E7).toInt(),
                ((centre.lng - dLng) * E7).toInt(),
                ((centre.lat + dLat) * E7).toInt(),
                ((centre.lng + dLng) * E7).toInt(),
            )
        val rows =
            Amenities.selectAll()
                .where { (Amenities.kind inList reach.keys.toList()) and pointInBox(Amenities.latE7, Amenities.lngE7, box) }
                .toList()
        return onceEach(rows)
            .mapNotNull { row ->
                val away = SegmentGeometry.distanceMeters(centre, pointE7(row[Amenities.latE7], row[Amenities.lngE7]))
                if (away > reach.getValue(row[Amenities.kind])) null else row.view(away = away.roundToInt())
            }
            .sortedWith(compareBy<AmenityView>({ it.away }, { it.key }, { it.kind }))
            .take(GetPlaceAmenities.MAX_NEAR_SITE)
    }

    private sealed interface AmenityPlace {
        val uri: String
        val cid: String

        /** A path's pieces or a segment's line, and whether it is open to `paddle`, which alone lists the whitewater kinds. */
        data class Line(override val uri: String, override val cid: String, val pieces: List<List<GeoPoint>>, val paddle: Boolean) :
            AmenityPlace

        data class Site(override val uri: String, override val cid: String, val centre: GeoPoint, val kind: String) : AmenityPlace
    }

    private companion object {
        const val METERS_PER_DEGREE = 111_320.0
        const val HALF_TURN = 180.0
        const val MIN_COS = 0.01
        const val E7 = 1e7
    }
}

/** How near a line an amenity must lie to be along it. */
private const val LINE_REACH_M = 150.0

/** How near a piece's end a trailhead, parking, put-in or take-out must lie to be listed with the line, however far off it. */
private const val END_REACH_M = 300.0

/** The cells read around a line: as far as anything listed with it can lie. */
private const val CELL_MARGIN_M = END_REACH_M

private val END_KINDS = setOf(AmenityKind.TRAILHEAD, AmenityKind.PARKING, AmenityKind.PUT_IN, AmenityKind.EGRESS, AmenityKind.PUT_IN_EGRESS)

/** The access points and rapids of whitewater (segments/whitewater-sections), listed only along lines open to `paddle`. */
private val WHITEWATER_KINDS =
    setOf(AmenityKind.PUT_IN, AmenityKind.EGRESS, AmenityKind.PUT_IN_EGRESS, AmenityKind.PORTAGE, AmenityKind.RAPID)

/**
 * Amenities along [pieces] (a path's line pieces in its record's order, or a segment's one line), measured in the line's own direction:
 * `along` is the pieces before the nearest one's lengths plus how far along it the nearest point lies, `off` the distance to it. Read from
 * the cells the pieces cover with [CELL_MARGIN_M], kept within [LINE_REACH_M] of the line, or for a trailhead, parking, put-in or take-out
 * within [END_REACH_M] of a piece's end. The whitewater kinds are listed only when the line is open to [paddle], so a bike trail along a
 * river lists no put-in. Also how `getPath` counts a section's rapids.
 */
internal fun JdbcTransaction.amenitiesAlong(pieces: List<List<GeoPoint>>, paddle: Boolean): List<AmenityView> {
    if (pieces.isEmpty()) return emptyList()
    val kinds = if (paddle) AmenityKind.known else AmenityKind.known.filterNot { it in WHITEWATER_KINDS }
    val cells = pieces.flatMapTo(mutableSetOf()) { SegmentCells.cellsOf(it, CELL_MARGIN_M) }
    val rows = cells.inChunks { chunk ->
        Amenities.selectAll().where { (Amenities.cell inList chunk) and (Amenities.kind inList kinds) }.toList()
    }
    val starts = pieces.runningFold(0.0) { before, piece -> before + SegmentGeometry.lengthMeters(piece) }
    val ends = pieces.flatMap { listOf(it.first(), it.last()) }
    return onceEach(rows)
        .mapNotNull { row ->
            val point = pointE7(row[Amenities.latE7], row[Amenities.lngE7])
            val (index, nearest) =
                pieces
                    .mapIndexedNotNull { i, piece -> SegmentGeometry.nearestAlong(point, piece)?.let { i to it } }
                    .minByOrNull { it.second.offMeters } ?: return@mapNotNull null
            val nearEnd = row[Amenities.kind] in END_KINDS && ends.any { SegmentGeometry.distanceMeters(point, it) <= END_REACH_M }
            if (nearest.offMeters > LINE_REACH_M && !nearEnd) return@mapNotNull null
            row.view(along = (starts[index] + nearest.alongMeters).roundToInt(), off = nearest.offMeters.roundToInt())
        }
        .sortedWith(compareBy<AmenityView>({ it.along }, { it.off }, { it.key }, { it.kind }))
        .take(GetPlaceAmenities.MAX_ALONG_LINE)
}

/** [rows] with each OSM key and kind once (a key in two regions' extracts is stored under each): the most recently imported copy. */
private fun onceEach(rows: List<ResultRow>): List<ResultRow> =
    rows
        .sortedWith(compareByDescending<ResultRow> { it[Amenities.importedAt] }.thenBy { it[Amenities.dataset] })
        .distinctBy { it[Amenities.key] to it[Amenities.kind] }
        .sortedWith(compareBy({ it[Amenities.key] }, { it[Amenities.kind] }))

/** This row as served, with [along] and [off] for a line or [away] for a site. */
private fun ResultRow.view(along: Int? = null, off: Int? = null, away: Int? = null) =
    AmenityView(
        key = this[Amenities.key],
        kind = this[Amenities.kind],
        lat = this[Amenities.latE7],
        lng = this[Amenities.lngE7],
        importedAt = Instant.fromEpochMilliseconds(this[Amenities.importedAt]),
        name = this[Amenities.name],
        details = this[Amenities.details]?.let(::detailsOf),
        along = along,
        off = off,
        away = away,
    )

/** Stored details as served; none if they no longer decode. */
private fun detailsOf(json: String): AmenityDetails? =
    try {
        AtJson.decodeFromString(AmenityDetails.serializer(), json)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
