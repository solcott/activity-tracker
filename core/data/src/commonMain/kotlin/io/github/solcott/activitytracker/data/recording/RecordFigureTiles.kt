package io.github.solcott.activitytracker.data.recording

import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Which figures the recording screen's tiles show for each sport (record/record-screen-layout, Figure tiles per sport), kept on this device
 * by sport token. The figures are the record screen's own tokens; this only keeps them, and a sport never set has none, so the screen shows
 * its defaults.
 */
@Inject
class RecordFigureTiles(private val db: AppDatabase) {
    /** The figures chosen for [sport], in tile order, or null when the athlete hasn't chosen. */
    fun tiles(sport: String): Flow<List<String>?> =
        db.keyValue().observe(key(sport)).map { stored -> stored?.split(SEPARATOR)?.filter { it.isNotEmpty() } }

    /** Keeps [tiles] for [sport]. */
    suspend fun save(sport: String, tiles: List<String>) {
        db.keyValue().put(KeyValueEntity(key(sport), tiles.joinToString(SEPARATOR)))
    }

    private fun key(sport: String) = "recordTiles:$sport"

    private companion object {
        const val SEPARATOR = ","
    }
}
