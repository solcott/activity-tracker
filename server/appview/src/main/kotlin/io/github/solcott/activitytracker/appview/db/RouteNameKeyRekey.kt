package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.normalizedName
import org.flywaydb.core.api.MigrationVersion
import org.flywaydb.core.api.migration.Context
import org.flywaydb.core.api.migration.JavaMigration

/**
 * V132: recomputes each route's `name_key` now that `RouteRecord.normalizedName` folds accents ("Café" and "Cafe" are one name), which SQL
 * can't do portably (H2 and Postgres fold differently), so it runs the Kotlin function itself. Two live routes at one crag that now share a
 * key are duplicates: the one first indexed stays as it was and the later one becomes a duplicate of it, as the indexer would have judged
 * them; a route already marked duplicate follows the earliest live route of its key. An archived route only gets its new key.
 */
internal object RouteNameKeyRekey : JavaMigration {
    private data class Row(val uri: String, val crag: String, val name: String, val key: String, val status: String, val first: Long)

    override fun getVersion(): MigrationVersion = MigrationVersion.fromVersion("132")

    override fun getDescription(): String = "rekey route names without accents"

    override fun getChecksum(): Int? = null

    override fun canExecuteInTransaction(): Boolean = true

    override fun migrate(context: Context) {
        val connection = context.connection
        val rows = buildList {
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT uri, crag_uri, route_name, name_key, status, first_indexed_at FROM routes").use { found ->
                    while (found.next()) {
                        add(
                            Row(
                                found.getString(1),
                                found.getString(2),
                                found.getString(3),
                                found.getString(4),
                                found.getString(5),
                                found.getLong(6),
                            ),
                        )
                    }
                }
            }
        }
        val rekeyed = rows.associate { it.uri to RouteRecord.normalizedName(it.name) }
        val rekey = connection.prepareStatement("UPDATE routes SET name_key = ? WHERE uri = ?")
        val mark = connection.prepareStatement("UPDATE routes SET status = ?, duplicate_of = ? WHERE uri = ?")
        rekey.use { keys ->
            mark.use { marks ->
                for (row in rows) {
                    val key = rekeyed.getValue(row.uri)
                    if (key != row.key) {
                        keys.setString(1, key.take(KEY_LENGTH))
                        keys.setString(2, row.uri)
                        keys.addBatch()
                    }
                }
                keys.executeBatch()
                val changedGroups = rows.filter { rekeyed.getValue(it.uri) != it.key }.map { it.crag to rekeyed.getValue(it.uri) }.toSet()
                val groups = rows.groupBy { it.crag to rekeyed.getValue(it.uri) }.filterKeys { it in changedGroups }
                for ((_, members) in groups) {
                    val ordered = members.filter { it.status != SegmentStatus.ARCHIVED }.sortedWith(compareBy({ it.first }, { it.uri }))
                    val original = ordered.firstOrNull { it.status != SegmentStatus.DUPLICATE } ?: continue
                    for (route in ordered.dropWhile { it !== original }.drop(1)) {
                        listOf(SegmentStatus.DUPLICATE, original.uri, route.uri).forEachIndexed { i, value ->
                            marks.setString(i + 1, value)
                        }
                        marks.addBatch()
                    }
                }
                marks.executeBatch()
            }
        }
    }

    private const val KEY_LENGTH = 1000
}
