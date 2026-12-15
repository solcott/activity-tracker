package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.TierTests
import io.github.solcott.activitytracker.appview.api.admitsBySets
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select

// Race efforts on the boards (segments/segment-leaderboards): `segment_board_efforts.race_tier`, derived with each row from
// `course_board_holds` (`BoardEfforts.kt`), refreshed by segment and time range when a race's holds change, and read by the leaderboard's
// mark and its hidden board.

/** A segment's efforts that started from [from] to [to] inclusive: what a course hold marks ([refreshBoardEffortsIn]). */
internal data class BoardSpan(val segment: String, val from: Long, val to: Long)

/**
 * Replaces the rows of the efforts in [spans] with those their sources give now, holding every athlete with an effort or a row there first
 * ([lockBoardAuthors]), in DID order: what `refreshCourseHolds` runs over a race's old and new holds. Overlapping spans are fine, since
 * each deletes before it inserts.
 */
internal fun JdbcTransaction.refreshBoardEffortsIn(spans: Collection<BoardSpan>, now: Long = System.currentTimeMillis()) {
    if (spans.isEmpty()) return
    fun inSpan(segment: Column<String>, startedAt: Column<Long>, span: BoardSpan): Op<Boolean> =
        (segment eq span.segment) and (startedAt greaterEq span.from) and (startedAt lessEq span.to)
    val authors = spans.flatMap { span ->
        SegmentEfforts.select(SegmentEfforts.authorDid)
            .where { inSpan(SegmentEfforts.segmentUri, SegmentEfforts.startedAt, span) }
            .withDistinct()
            .map { it[SegmentEfforts.authorDid] } +
            SegmentBoardEfforts.select(SegmentBoardEfforts.authorDid)
                .where { inSpan(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.startedAt, span) }
                .withDistinct()
                .map { it[SegmentBoardEfforts.authorDid] }
    }
    if (authors.isEmpty()) return
    lockBoardAuthors(authors)
    for (span in spans) {
        SegmentBoardEfforts.deleteWhere { inSpan(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.startedAt, span) }
        SegmentBoardEfforts.insert(boardRowsOf(inSpan(SegmentEfforts.segmentUri, SegmentEfforts.startedAt, span), now), BOARD_COLUMNS)
    }
}

/**
 * Rows that are race efforts [viewer] may know as ones (segments/segment-leaderboards): a race tier ([SegmentBoardEfforts.raceTier]) the
 * tier rule admits them to, as [boardRowsVisibleTo] reads the row's own tier; signed out, Public only. A row they may see but not at its
 * race tier is an ordinary effort to them.
 */
internal fun knownRaceEffort(viewer: Did?): Op<Boolean> {
    val tier = SegmentBoardEfforts.raceTier
    if (viewer == null) return tier eq TIER_PUBLIC
    val levels = TierTests(tier eq TIER_PUBLIC, tier eq TIER_FOLLOWERS, tier eq TIER_MUTUALS)
    return tier.isNotNull() and admitsBySets(viewer.value, levels, SegmentBoardEfforts.authorDid)
}

/** Rows a board with race efforts hidden keeps for [viewer]: every row but those [knownRaceEffort] marks. */
internal fun notKnownRaceEffort(viewer: Did?): Op<Boolean> = SegmentBoardEfforts.raceTier.isNull() or not(knownRaceEffort(viewer))
