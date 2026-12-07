package io.github.solcott.activitytracker.data.segments

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.db.LiveSegmentEntity
import io.github.solcott.activitytracker.data.db.LiveSegmentTileEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.passTolerance
import io.github.solcott.activitytracker.location.DegreeGrid
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.LiveTarget
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A segment Record matches live (record/live-segments): its [uri], current [name], [line], [kind], length and the athlete's own best
 * elapsed seconds on it when loaded, and [target], what the matcher looks for, with its group's tolerance.
 */
data class LiveSegment(
    val uri: String,
    val name: String,
    val line: List<GeoPoint>,
    val kind: String,
    val lengthMeters: Int,
    val bestSeconds: Int?,
    val target: LiveTarget,
)

/**
 * The live segments near the athlete (record/live-segments): loaded from the AppView by 0.05° tile (about 5.5 km, a [DegreeGrid] wrapping
 * at the antimeridian), the tile they're in and each neighbour within [COVER_METERS], for one segment sport group, and kept in Room for the
 * signed-in account. A tile loaded within [REFRESH_AFTER] isn't loaded again, one older than [KEEP_FOR] is deleted, and a failed load keeps
 * what's there. Nothing is loaded or returned while segment matching is off: the setting as read this session, else as last read on this
 * device.
 */
@SingleIn(SessionScope::class)
@Inject
class LiveSegmentStore(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val segments: SegmentRepository,
    private val prefs: SegmentPrefsRepository,
    private val clock: Clock,
    logger: Logger,
) {
    private val log = logger.withTag("LiveSegmentStore")
    private val dao = db.liveSegments()
    private val mutex = Mutex()
    private val account: String
        get() = clients.did.value

    /** Whether segment matching is on: as read this session, else as last read on this device; off when never read. */
    suspend fun matchingOn(): Boolean {
        val read = prefs.load()
        val key = matchingKey(clients.did)
        return if (read != null) {
            db.keyValue().put(KeyValueEntity(key, read.isOn.toString()))
            read.isOn
        } else {
            db.keyValue().get(key) == true.toString()
        }
    }

    /**
     * The live segments of [group] kept for the tiles around [position], after loading those not loaded within [REFRESH_AFTER]. Empty while
     * matching is off.
     */
    suspend fun near(position: GeoPoint, group: String): List<LiveSegment> = mutex.withLock {
        if (!matchingOn()) return emptyList()
        val now = clock.now()
        dao.expire((now - KEEP_FOR).toEpochMilliseconds())
        val tiles = tilesAround(position)
        val fresh = dao.tiles(account, group, tiles).filter { now.toEpochMilliseconds() - it.fetchedAt < REFRESH_AFTER.inWholeMilliseconds }
        for (tile in tiles - fresh.map { it.tile }.toSet()) load(group, tile, now.toEpochMilliseconds())
        dao.segments(account, group, tiles).distinctBy { it.uri }.mapNotNull { it.toLive(group) }
    }

    private suspend fun load(group: String, tile: Long, now: Long) {
        val corner = TILES.cornerOf(tile)
        val box =
            SearchSegments.Params(
                minLat = corner.lat.toE7(),
                minLng = corner.lng.toE7(),
                maxLat = (corner.lat + TILE_DEGREES).toE7(),
                maxLng = (corner.lng + TILE_DEGREES).toE7(),
                sport = group,
            )
        when (val read = segments.areaSegments(box, cap = TILE_CAP, withPaths = false)) {
            is Outcome.Data -> {
                val kept = read.data.segments.filter(::matchable).map { it.toEntity(group, tile) }
                dao.replace(LiveSegmentTileEntity(account, group, tile, now), kept)
            }
            // What the tile held stays: an area without signal keeps the segments loaded there before.
            else -> log.i { "The live segments of a tile couldn't be loaded; keeping what's there" }
        }
    }

    private fun matchable(view: SegmentView): Boolean =
        SegmentStatus.of(view.status) in LIVE_STATUSES &&
            SegmentKind.isKnown(view.record.kind) &&
            SegmentKind.of(view.record.kind) != SegmentKind.LIFT &&
            SegmentGeometry.decodePolyline(view.record.line).orEmpty().size >= 2

    private fun SegmentView.toEntity(group: String, tile: Long) =
        LiveSegmentEntity(
            account = account,
            sportGroup = group,
            tile = tile,
            uri = uri.value,
            name = name ?: record.name,
            line = record.line,
            kind = SegmentKind.of(record.kind),
            lengthMeters = distanceMeters.toInt(),
            bestSeconds = viewer?.best?.elapsed?.toInt(),
        )

    private fun LiveSegmentEntity.toLive(group: String): LiveSegment? {
        val points = SegmentGeometry.decodePolyline(line)?.takeIf { it.size >= 2 } ?: return null
        val tolerance = SegmentSportGroup.passTolerance(group, kind)
        return LiveSegment(
            uri = uri,
            name = name,
            line = points,
            kind = kind,
            lengthMeters = lengthMeters,
            bestSeconds = bestSeconds,
            target = LiveTarget(uri, points, tolerance.startM.toDouble(), tolerance.endM.toDouble(), tolerance.corridorM.toDouble()),
        )
    }

    companion object {
        /** A tile's side, in degrees. */
        const val TILE_DEGREES = 0.05

        /** How far around the athlete segments are loaded, at least, in meters. */
        const val COVER_METERS = 1_000.0

        /** The most segments one tile loads. */
        const val TILE_CAP = 200

        val REFRESH_AFTER = 1.days
        val KEEP_FOR = 7.days

        /** The statuses the AppView matches (segments/segment-efforts). */
        private val LIVE_STATUSES = setOf(SegmentStatus.PROPOSED, SegmentStatus.ACTIVE)

        private const val TILES_PER_DEGREE = 20

        /** The tiles, which wrap at the antimeridian so a tile past 180° loads the one across it. */
        private val TILES = DegreeGrid(TILES_PER_DEGREE, wrapsLongitude = true)

        /** The tile holding [position] and each neighbour within [COVER_METERS] of it. */
        fun tilesAround(position: GeoPoint): List<Long> = TILES.cellsOf(position, COVER_METERS).toList()

        private fun matchingKey(account: Did) = "liveSegments.matching.${account.value}"

        /** Everything kept for [account] on this device: signing out. */
        suspend fun signedOut(db: AppDatabase, account: Did) {
            db.liveSegments().clear(account.value)
            db.keyValue().delete(matchingKey(account))
        }
    }
}
