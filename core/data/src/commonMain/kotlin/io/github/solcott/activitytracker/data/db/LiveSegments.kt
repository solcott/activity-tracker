package io.github.solcott.activitytracker.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert

/**
 * A tile of the map whose live segments (record/live-segments) the signed-in athlete ([account]) loaded for one segment sport group
 * ([sportGroup]), and when ([fetchedAt], epoch millis). Kept on this device only, for 7 days.
 */
@Entity(tableName = "live_segment_tile", primaryKeys = ["account", "sportGroup", "tile"])
data class LiveSegmentTileEntity(val account: String, val sportGroup: String, val tile: Long, val fetchedAt: Long)

/**
 * A live segment loaded with its [tile]: its [uri], current [name], precision-6 [line], [kind] and length, and the athlete's own best
 * elapsed seconds on it as the AppView served it to them, or null. A segment crossing two tiles is kept with each.
 */
@Entity(tableName = "live_segment", primaryKeys = ["account", "sportGroup", "tile", "uri"])
data class LiveSegmentEntity(
    val account: String,
    val sportGroup: String,
    val tile: Long,
    val uri: String,
    val name: String,
    val line: String,
    val kind: String,
    val lengthMeters: Int,
    val bestSeconds: Int? = null,
)

@Dao
@Suppress("TooManyFunctions") // Room needs a query per statement: the two transactions are built from them.
interface LiveSegmentDao {
    /** When each of [tiles] was loaded for [account] and [sportGroup], for those loaded at all. */
    @Query("SELECT * FROM live_segment_tile WHERE account = :account AND sportGroup = :sportGroup AND tile IN (:tiles)")
    suspend fun tiles(account: String, sportGroup: String, tiles: List<Long>): List<LiveSegmentTileEntity>

    /** The segments kept with [tiles] for [account] and [sportGroup]. */
    @Query("SELECT * FROM live_segment WHERE account = :account AND sportGroup = :sportGroup AND tile IN (:tiles)")
    suspend fun segments(account: String, sportGroup: String, tiles: List<Long>): List<LiveSegmentEntity>

    @Upsert suspend fun putTile(tile: LiveSegmentTileEntity)

    @Upsert suspend fun putSegments(segments: List<LiveSegmentEntity>)

    @Query("DELETE FROM live_segment WHERE account = :account AND sportGroup = :sportGroup AND tile = :tile")
    suspend fun deleteSegments(account: String, sportGroup: String, tile: Long)

    /** Replaces what [tile] holds with [segments]. */
    @Transaction
    suspend fun replace(tile: LiveSegmentTileEntity, segments: List<LiveSegmentEntity>) {
        deleteSegments(tile.account, tile.sportGroup, tile.tile)
        putSegments(segments)
        putTile(tile)
    }

    @Query(
        "DELETE FROM live_segment WHERE EXISTS (SELECT 1 FROM live_segment_tile t WHERE t.account = live_segment.account AND " +
            "t.sportGroup = live_segment.sportGroup AND t.tile = live_segment.tile AND t.fetchedAt < :before)",
    )
    suspend fun deleteSegmentsLoadedBefore(before: Long)

    @Query("DELETE FROM live_segment_tile WHERE fetchedAt < :before") suspend fun deleteTilesLoadedBefore(before: Long)

    @Query("DELETE FROM live_segment WHERE account = :account") suspend fun clearSegments(account: String)

    @Query("DELETE FROM live_segment_tile WHERE account = :account") suspend fun clearTiles(account: String)

    /** Everything kept for [account]: signing out. */
    @Transaction
    suspend fun clear(account: String) {
        clearSegments(account)
        clearTiles(account)
    }

    /** Every tile loaded before [before] (epoch millis), with its segments, for every account. */
    @Transaction
    suspend fun expire(before: Long) {
        deleteSegmentsLoadedBefore(before)
        deleteTilesLoadedBefore(before)
    }
}
