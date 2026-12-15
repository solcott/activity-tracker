package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.SegmentPlace
import io.github.solcott.activitytracker.appview.api.servedTo
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.BoardScope
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.CourseGrantDecisions
import io.github.solcott.activitytracker.appview.segments.TIER_FOLLOWERS
import io.github.solcott.activitytracker.appview.segments.TIER_MUTUALS
import io.github.solcott.activitytracker.appview.segments.TIER_PUBLIC
import io.github.solcott.activitytracker.appview.segments.TIER_SELF
import io.github.solcott.activitytracker.appview.segments.boardRowsVisibleTo
import io.github.solcott.activitytracker.appview.segments.rebuildBoardEffortsAtStart
import io.github.solcott.activitytracker.appview.segments.refreshBoardEfforts
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rank
import io.github.solcott.activitytracker.lexicon.app.ranked
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * `segment_board_efforts` (dev/appview-read-path, `segments/BoardEfforts.kt`) against the rule it derives from.
 *
 * **Parity.** Today's board predicate over the source tables, `SegmentPlace.usesVisibleTo` (by rows and by sets) plus `rankableEffort` on
 * an active, ranked segment, is the oracle: for every viewer, the table's rows a board admits ([boardRowsVisibleTo], the segment served and
 * ranked) must be exactly the efforts the oracle admits, with the same board type, time, dates and athlete. Every board reader (`placesOn`,
 * `boardsOf`, `entries`, Mayors' `CountBoard`, `topRanks`, `placesOnBoards`, the Trail page's `pathBests`/`chosenEfforts`) computes only
 * from those rows, the segment, the period, the scope and the brackets, so equal rows give equal boards, ranks, counts, reached dates and
 * pages; `BoardParityTest` checks every reader's responses against a model of the oracle's rows, and the readers' own tests
 * (`SegmentLeaderboardsTest`, `SegmentMayorsTest`, `SegmentEffortsTest`, …) check their rules.
 *
 * **Consistency.** After each write, through its real code path, the table equals a full rebuild from the same sources.
 *
 * The world is [BoardFixture]'s.
 */
class BoardEffortsTest : BoardFixture() {
    /** What boards read for [viewer] from the table. */
    private fun JdbcTransaction.boardRows(viewer: Did?, where: Op<Boolean> = Op.TRUE): Set<Row> =
        SegmentBoardEfforts.join(Segments, JoinType.INNER, SegmentBoardEfforts.segmentUri, Segments.uri)
            .selectAll()
            .where {
                where and
                    boardRowsVisibleTo(viewer) and
                    SegmentPlace.servedTo(viewer) and
                    (Segments.status eq SegmentStatus.ACTIVE) and
                    (Segments.kind inList SegmentKind.ranked)
            }
            .map {
                Row(
                    it[SegmentBoardEfforts.id],
                    it[SegmentBoardEfforts.board],
                    it[SegmentBoardEfforts.authorDid],
                    it[SegmentBoardEfforts.elapsedS],
                    it[SegmentBoardEfforts.startedOn],
                    it[SegmentBoardEfforts.startedAt],
                )
            }
            .toSet()

    private fun assertParity(context: String) =
        transaction(db) {
            for (viewer in viewers) {
                val expected = oracle(viewer, viewerSets = false)
                assertEquals(expected, oracle(viewer, viewerSets = true), "the oracle's two forms, ${viewer?.value} $context")
                assertEquals(expected, boardRows(viewer), "${viewer?.value} $context")
            }
        }

    /** Every stored row, all columns. */
    private fun JdbcTransaction.stored(): List<List<Any?>> =
        SegmentBoardEfforts.selectAll().orderBy(SegmentBoardEfforts.id).map { row -> SegmentBoardEfforts.columns.map { row[it] } }

    /** The table as its writers left it equals a full rebuild now (rolled back). */
    private fun assertConsistent(context: String) =
        transaction(db) {
            val kept = stored()
            refreshBoardEfforts(BoardScope.Everything)
            val rebuilt = stored()
            rollback()
            assertEquals(rebuilt, kept, "after $context")
        }

    @Test
    fun theTableGivesEveryViewerTheRulesEfforts() {
        seed()
        assertParity("after seeding")
        assertConsistent("seeding")
    }

    @Test
    fun rowsHoldTheNarrowestTierAndUntilWhenTheyreWithheld() {
        seed()
        val rows = transaction(db) { SegmentBoardEfforts.selectAll().associateBy { it[SegmentBoardEfforts.activityUri] } }
        tierPairs.forEachIndexed { i, (author, activityTier, effortTier) ->
            val expected = maxOf(tiers.indexOf(activityTier), tiers.indexOf(effortTier)).toShort()
            assertEquals(
                expected,
                rows.getValue(activityUri("3k${i + 1}", author))[SegmentBoardEfforts.tier],
                "$activityTier / $effortTier",
            )
        }
        assertEquals(
            listOf(TIER_PUBLIC, TIER_FOLLOWERS, TIER_MUTUALS, TIER_SELF),
            listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF).map { Visibility.rank(it).toShort() },
        )
        fun withheld(rkey: String, did: String = alice) = rows.getValue(activityUri(rkey, did))[SegmentBoardEfforts.withheldUntil]
        assertEquals(Long.MAX_VALUE, withheld("3k1"), "a label without exp")
        assertEquals(Instant.parse("2100-01-01T00:00:00Z").toEpochMilli(), withheld("3k2"), "a label with exp")
        assertEquals(Long.MAX_VALUE, withheld("3k5"), "a label pinned to another version still counts, as served judges the effort")
        assertNull(withheld("3k6"), "an expired label")
        assertNull(withheld("3k3"))
        assertEquals(Instant.parse("2101-01-01T00:00:00Z").toEpochMilli(), withheld("3k17", erin), "the account's label")
        assertEquals(Long.MAX_VALUE, withheld("3kg", gina), "an inactive account")
        for (gone in listOf("3kx" to alice, "3kz" to alice, "3kh" to hank)) {
            assertFalse(activityUri(gone.first, gone.second) in rows, "no row for $gone: excluded, over the cap, hidden")
        }
    }

    @Test
    fun aRowWithheldUntilATimeReturnsThen() {
        seed()
        val until = Instant.parse("2100-01-01T00:00:00Z").toEpochMilli()
        val id = SegmentBoardEfforts.activityUri eq activityUri("3k2", alice)
        transaction(db) {
            fun admitted(now: Long) = SegmentBoardEfforts.selectAll().where { id and boardRowsVisibleTo(Did(bob), now) }.any()
            assertFalse(admitted(until - 1))
            assertTrue(admitted(until))
        }
    }

    @Test
    fun everyWriterKeepsTheTableARebuild() {
        seed()
        // Alice's public activity moves to Followers, then her stream's tier job runs.
        activity("3k1", sport = "ride", tier = Visibility.FOLLOWERS)
        remove(alice, Nsid.FEED_ACTIVITY, "3k1")
        assertConsistent("a tier move")
        match()
        assertConsistent("its tiers job")
        // A sport change rewrites the board type, then the rematch.
        activity("3k4", sport = "ride", subSport = "eBike", tier = Visibility.PUBLIC)
        assertConsistent("a sport change")
        match()
        assertConsistent("its rematch")
        track("3k7", speed = 4.0 + 7 % 5, excluded = true)
        assertConsistent("excluding a track")
        track("3k7", speed = 4.0 + 7 % 5)
        assertConsistent("including it again")
        spaceWrite(
            self(erin),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-16T12:00:00Z"}""",
        )
        assertConsistent("hiding")
        matching(true, hank)
        assertConsistent("showing again")
        account(gina, active = true)
        assertConsistent("an account reactivated")
        account(alice, active = false, status = "suspended")
        assertConsistent("an account suspended")
        account(alice, active = true)
        label(10, activityUri("3k3", alice), "!hide")
        label(11, bob, "!takedown")
        assertConsistent("labels")
        label(12, activityUri("3k1", alice), "!hide", cts = "2026-10-22T10:00:00Z", neg = true)
        label(13, erin, "!hide", neg = true)
        assertConsistent("negations")
        remove(alice, Nsid.FEED_ACTIVITY, "3k8", tier = Visibility.FOLLOWERS)
        assertConsistent("an activity deleted")
        commit(carol, Nsid.FEED_SEGMENT, "3ks", segmentJson(listOf(0.0 to 0.0, 0.0 to 900.0)))
        assertConsistent("the segment re-lined")
        activate()
        assertConsistent("the segment rematched")
        matching(false, erin)
        assertConsistent("matching off")
        assertParity("after every writer")
    }

    @Test
    fun everyCourseHoldWriterKeepsTheTableARebuild() {
        seed()
        val club = "did:plc:wasatch"
        val day = dayOf(1)
        val start = kotlin.time.Instant.parse("${day}T00:00:00Z")
        val end = kotlin.time.Instant.parse("${day.plusDays(1)}T00:00:00Z")
        val event = raceEventOf(club)
        val grants = CourseGrantDecisions(db, ClubDomains.ANY, MutableClock(start - 1.days))
        fun race(status: String? = null) = runBlocking {
            db.tx { raceAskingForAGrant(club, listOf(segmentUri("3ks", carol)), start, end, indexer.segmentJobs, "ride", status) }
        }
        fun raceTiers() = transaction(db) { SegmentBoardEfforts.selectAll().count { it[SegmentBoardEfforts.raceTier] != null } }
        runBlocking { db.tx { raceClub(club) } }
        race()
        assertConsistent("a request")
        runBlocking { grants.approve(event, "did:plc:operator", grants.entry(event)?.seen) }
        assertConsistent("an approval")
        assertTrue(raceTiers() > 0, "its efforts are race efforts")
        race(CalendarEventStatus.CANCELLED)
        assertConsistent("a cancellation")
        assertEquals(0, raceTiers())
        race()
        assertConsistent("the race back")
        runBlocking { db.tx { raceClub(club, kind = "organization") } }
        assertConsistent("the club no longer a race organizer")
        assertEquals(0, raceTiers())
        runBlocking { db.tx { raceClub(club) } }
        assertConsistent("a race organizer again")
        // A race effort's Start time narrowed to Only me: its tiers job re-derives the race tier with the row.
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3k10",
            """{"activity":"${activityUri("3k10")}","startedAt":"${day}T07:00:00Z","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        assertConsistent("a Start time narrowed")
        match()
        assertConsistent("a race effort's tiers job")
        runBlocking { grants.revoke(event, "did:plc:operator", grants.entry(event)?.seen) }
        assertConsistent("a revocation")
        assertEquals(0, raceTiers())
        assertParity("after every course hold writer")
    }

    @Test
    fun theWorkerRebuildsOnlyWhenTheTrustedLabelersChange() = runBlocking {
        seed()
        db.tx { SegmentBoardEfforts.deleteWhere { Op.TRUE } }
        assertTrue(rebuildBoardEffortsAtStart(db, listOf(labeler)), "the first start builds")
        val built = db.tx { SegmentBoardEfforts.selectAll().count() }
        assertTrue(built > 0)
        db.tx { SegmentBoardEfforts.deleteWhere { Op.TRUE } }
        assertFalse(rebuildBoardEffortsAtStart(db, listOf(labeler)), "an unchanged restart doesn't")
        assertEquals(0, db.tx { SegmentBoardEfforts.selectAll().count() })
        assertTrue(rebuildBoardEffortsAtStart(db, listOf(labeler, "did:plc:bsky")), "a new trusted labeler does")
        assertEquals(built, db.tx { SegmentBoardEfforts.selectAll().count() })
    }
}
