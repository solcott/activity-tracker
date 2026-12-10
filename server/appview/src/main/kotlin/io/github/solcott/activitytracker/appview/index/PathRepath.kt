package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.PathMembers
import io.github.solcott.activitytracker.appview.db.PathRepaths
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.drainBatches
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.slf4j.LoggerFactory

// Segments re-pathed by the paths that name them, and once over after a rule change (segments/segment-paths).

private val log = LoggerFactory.getLogger("io.github.solcott.activitytracker.appview.index.PathRepath")

/** The paths naming each of [segments] (segments/segment-paths), by segment URI. */
internal fun JdbcTransaction.pathsNaming(segments: List<String>): Map<String, Set<String>> =
    segments
        .chunked(IN_LIST_CHUNK)
        .flatMap { chunk ->
            PathMembers.select(PathMembers.pathUri, PathMembers.segmentUri).where { PathMembers.segmentUri inList chunk }.toList()
        }
        .groupBy({ it[PathMembers.segmentUri] }, { it[PathMembers.pathUri] })
        .mapValues { it.value.toSet() }

/**
 * Works out again the paths of the segments [PathRepaths] lists, [batch] at a time, each batch in its own transaction, removing them as it
 * goes, until none is left (segments/segment-paths): a migration lists every run segment once, so this runs once and resumes where it
 * stopped. Logs and returns how many it repathed.
 */
internal suspend fun repathPending(db: Database, batch: Int = REPATH_BATCH): Int =
    drainBatches(batch) {
            db.tx {
                val pending =
                    PathRepaths.select(PathRepaths.segmentUri).orderBy(PathRepaths.segmentUri).limit(batch).map {
                        it[PathRepaths.segmentUri]
                    }
                repathSegments(pending.toSet())
                if (pending.isNotEmpty()) PathRepaths.deleteWhere { segmentUri inList pending }
                pending.size
            }
        }
        .also { if (it > 0) log.info("Worked out the paths of {} segments again", it) }

private const val REPATH_BATCH = 500
