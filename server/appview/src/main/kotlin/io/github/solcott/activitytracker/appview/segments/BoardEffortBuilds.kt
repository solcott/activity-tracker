package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.SegmentBoardBuilds
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.tx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Random
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.min
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

// Full builds of `segment_board_efforts` (dev/appview-read-path): the worker's startup rebuild when the trusted labelers changed, the
// operators' rebuild, and the drift check the admin Health page shows. Rows and their refreshes are in `BoardEfforts.kt`.

private val log = LoggerFactory.getLogger("io.github.solcott.activitytracker.appview.segments.BoardEffortBuilds")

/** The trusted labelers as [SegmentBoardBuilds] stores them. */
internal fun boardLabelers(): String = LabelSources.trusted.sorted().joinToString(",")

/**
 * Rebuilds every row when the table was last built with other trusted labelers than now, or never: the worker's startup step, before any
 * worker writes. Whether it rebuilt.
 */
internal fun JdbcTransaction.rebuildBoardEffortsIfStale(now: Long = System.currentTimeMillis()): Boolean {
    val labelers = boardLabelers()
    if (boardBuild()?.labelers == labelers) return false
    rebuildBoardEfforts(now)
    return true
}

/**
 * The worker's startup step: trusts [labelers] ([LabelSources]) and rebuilds the rows when they were built with others or never
 * ([rebuildBoardEffortsIfStale]), in one transaction. Whether it rebuilt.
 */
internal suspend fun rebuildBoardEffortsAtStart(db: Database, labelers: List<String>): Boolean {
    LabelSources.trusted = labelers
    return db.tx { rebuildBoardEffortsIfStale() }
}

/** Rebuilds every row and records the trusted labelers it was built with: the startup and admin rebuild. How many rows it wrote. */
internal fun JdbcTransaction.rebuildBoardEfforts(now: Long = System.currentTimeMillis()): Int {
    val written = refreshBoardEfforts(BoardScope.Everything, now)
    SegmentBoardBuilds.upsert {
        it[id] = BUILD_ROW
        it[labelers] = boardLabelers()
        it[builtAt] = now
    }
    return written
}

/**
 * One sampled segment's board rows ([boardDrift]): how many it holds ([stored]), how many a rebuild would give it now ([derived]), and how
 * many of either side the other lacks or holds with other values ([differing]).
 */
data class BoardDrift(val segment: String, val stored: Long, val derived: Long, val differing: Long)

/** When the table was last fully built and with which trusted labelers; null before its first build. */
internal data class BoardBuild(val builtAt: Long, val labelers: String)

/** The last full build ([rebuildBoardEfforts]); null before the first. */
internal fun JdbcTransaction.boardBuild(): BoardBuild? =
    SegmentBoardBuilds.selectAll()
        .where { SegmentBoardBuilds.id eq BUILD_ROW }
        .firstOrNull()
        ?.let {
            BoardBuild(it[SegmentBoardBuilds.builtAt], it[SegmentBoardBuilds.labelers])
        }

/** Up to [n] random distinct values of [segment]. */
private fun sampleOf(segment: Column<String>, n: Int): List<String> =
    segment.table.select(segment).groupBy(segment).orderBy(Random().min()).limit(n).map { it[segment] }

/**
 * For up to [sample] segments with efforts or rows, picked at random: each one's rows compared, value by value, with those a rebuild would
 * give it now, derived by the same select [refreshBoardEfforts] inserts ([boardRowsOf]). A `withheld_until` already past counts as none,
 * as readers take it. Only the segments that differ, so an empty list means no drift was found.
 */
internal fun JdbcTransaction.boardDrift(sample: Int, now: Long = System.currentTimeMillis()): List<BoardDrift> {
    val segments =
        // From both sides, so rows that outlived their efforts are sampled too.
        (sampleOf(SegmentEfforts.segmentUri, sample) + sampleOf(SegmentBoardEfforts.segmentUri, sample)).distinct().shuffled().take(sample)
    if (segments.isEmpty()) return emptyList()
    val stored =
        SegmentBoardEfforts.select(BOARD_COLUMNS)
            .where { SegmentBoardEfforts.segmentUri inList segments }
            .map { boardRow(it, BOARD_COLUMNS, now) }
    val values = boardRowValues(now)
    val derived = boardRowsOf(SegmentEfforts.segmentUri inList segments, now).map { boardRow(it, values, now) }
    val storedBySegment = stored.groupBy { it[SEGMENT] }.mapValues { (_, rows) -> rows.toSet() }
    val derivedBySegment = derived.groupBy { it[SEGMENT] }.mapValues { (_, rows) -> rows.toSet() }
    return segments
        .sorted()
        .map { segment ->
            val held = storedBySegment[segment].orEmpty()
            val due = derivedBySegment[segment].orEmpty()
            BoardDrift(segment, held.size.toLong(), due.size.toLong(), ((held - due).size + (due - held).size).toLong())
        }
        .filter { it.differing > 0 }
}

/**
 * One board row's values read from [row] by [values] (in [BOARD_COLUMNS]' order), comparable whichever side they came from: numbers as
 * longs, as the stored level is a short and the derived one an int, and a `withheld_until` at or before [now] as null.
 */
private fun boardRow(row: ResultRow, values: List<Expression<*>>, now: Long): List<Any?> =
    values.mapIndexed { i, value ->
        when (val v = row[value]) {
            is Number -> v.toLong().takeUnless { i == WITHHELD_UNTIL && it <= now }
            else -> v
        }
    }

/** Where [boardRow] holds the segment and `withheld_until`. */
private const val SEGMENT = 1
private const val WITHHELD_UNTIL = 9

/** How many rows the table holds. */
internal fun JdbcTransaction.boardEffortCount(): Long = SegmentBoardEfforts.selectAll().count()

/**
 * The worker's readiness: once [lock] (the worker lock, null on H2) is held, the startup step ([rebuildBoardEffortsAtStart]), so no worker
 * writes before the table holds what [labelers] withhold. Null without a lock, as there's nothing to wait for.
 */
internal fun CoroutineScope.boardEffortsReady(lock: Deferred<*>?, db: Database, labelers: List<String>): Deferred<Unit>? = lock?.let {
    async {
        it.await()
        if (rebuildBoardEffortsAtStart(db, labelers)) log.info("Rebuilt segment board efforts")
    }
}

private const val BUILD_ROW = 1
