package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.boards.RowGap
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.segments.BoardMeta
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The viewer's own row and their gap to first on a segment's boards (segments/segment-leaderboards, segments/segment-mayors). */
class SegmentBoardStatesTest {
    @Test
    fun theLeaderboardGapIsToTheBoardsFirstEntry() {
        val viewer = time(18, ALICE, 303)
        val state = SegmentLeaderboardState("Ridge", entries = loaded(listOf(time(1, BOB, 252)), viewer), viewerEntry = viewer)
        assertEquals(BoardGapTexts.behindFirst(51), state.gap)
        val longer = time(18, ALICE, 317)
        assertEquals(BoardGapTexts.behindFirst(65), state.copy(viewerEntry = longer).gap)
    }

    @Test
    fun aFilteredBoardsGapIsToItsOwnFirst() {
        val viewer = time(7, ALICE, 303)
        val ageGroup = SegmentLeaderboardState("Ridge", entries = loaded(listOf(time(1, CAROL, 270)), viewer), viewerEntry = viewer)
        assertEquals(BoardGapTexts.behindFirst(33), ageGroup.gap)
    }

    @Test
    fun noGapBeforeTheFirstEntryLoadsOrWhenTheViewerIsFirst() {
        val viewer = time(18, ALICE, 303)
        assertNull(SegmentLeaderboardState("Ridge", viewerEntry = viewer).gap)
        val first = time(1, ALICE, 252)
        assertNull(SegmentLeaderboardState("Ridge", entries = loaded(listOf(time(1, BOB, 252)), first), viewerEntry = first).gap)
        assertNull(SegmentLeaderboardState("Ridge", entries = loaded(listOf(time(1, BOB, 252)), null)).gap)
    }

    @Test
    fun theViewersRowIsTheirsWhereverItShows() {
        val viewer = time(2, ALICE, 260)
        val state = SegmentLeaderboardState("Ridge", entries = loaded(listOf(time(1, BOB, 252), viewer), viewer))
        assertTrue(state.isOwn(viewer))
        assertFalse(state.isOwn(state.entries.items.first()))
        assertNull(state.gap, "no pinned entry while the viewer is among the loaded rows")
    }

    @Test
    fun aListedRowSaysHowFarBehindTheBoardsFirstItIs() {
        val first = time(1, BOB, 230)
        fun gap(elapsed: Long) = BoardGapTexts.row(time(2, ALICE, elapsed), first)
        assertEquals(RowGap(written("board_gap", "0:15"), BoardGapTexts.behindFirst(15)), gap(245))
        assertEquals(written("board_gap", "1:05"), gap(295)?.short)
        assertEquals(written("board_gap", "1:02:05"), gap(230 + 3_725)?.short)
        assertNull(gap(230), "level with first")
        val state = SegmentLeaderboardState("Ridge", entries = loaded(listOf(first, time(2, ALICE, 245)), null))
        assertNull(state.rowGap(first))
        assertEquals(gap(245), state.rowGap(state.entries.items.last()))
        assertNull(SegmentLeaderboardState("Ridge").rowGap(first), "nothing to be behind")
    }

    @Test
    fun aBestLapBoardsGapsAreToTheTenthAndItsLapsFollowTheDay() {
        val first = lap(1, BOB, 52_800, laps = 18)
        val second = lap(2, ALICE, 56_290, laps = 1)
        assertEquals(RowGap(written("board_gap", "3.4"), LapTimeFormat.behindFirst(3_400)), BoardGapTexts.row(second, first))
        assertNull(BoardGapTexts.row(lap(2, ALICE, 52_890, laps = 3), first), "level to the tenth")
        assertEquals(AppText.dotted(SegmentBoardTexts.effortDay(first), TrackTexts.laps(18)), SegmentBoardTexts.day(first))
        assertEquals(AppText.dotted(SegmentBoardTexts.effortDay(second), TrackTexts.laps(1)), SegmentBoardTexts.day(second))
        assertEquals(SegmentBoardTexts.effortDay(time(1, BOB, 230)), SegmentBoardTexts.day(time(1, BOB, 230)))
    }

    @Test
    fun theBandHoldsTheFirstEntryTheBoardLists() {
        assertNull(SegmentLeaderboardState("Ridge").leader)
        assertNull(SegmentLeaderboardState("Ridge", entries = loaded(emptyList(), null)).leader)
        val bob = time(1, BOB, 230)
        val tied = time(1, CAROL, 230)
        val state = SegmentLeaderboardState("Ridge", entries = loaded(listOf(bob, tied), null))
        val leader = state.leader!!
        assertEquals(bob.athlete, leader.athlete)
        assertEquals(SegmentBoardTexts.time(bob), leader.figure)
        assertEquals(SegmentBoardTexts.day(bob), leader.day)
        assertNull(leader.unit)
        assertFalse(leader.own)
        assertNull(state.rowGap(tied), "tied for first")
        assertTrue(SegmentLeaderboardState("Ridge", entries = loaded(listOf(bob), bob)).leader!!.own)
    }

    @Test
    fun theMayorsBandCountsEffortsUnderACrown() {
        val bob = count(1, BOB, 14)
        val leader = SegmentMayorsState("Ridge", entries = loaded(listOf(bob, count(2, ALICE, 9)), null)).leader!!
        assertTrue(leader.crowned)
        assertEquals(AppText.whole(14), leader.figure)
        assertEquals(SegmentBoardTexts.effortsUnit(14), leader.unit)
        assertEquals(SegmentBoardTexts.reached(bob), leader.day)
    }

    @Test
    fun beingMayorTakesTheLeadersCountLessTheViewersPlusOne() {
        val viewer = count(4, ALICE, 6)
        val state = SegmentMayorsState("Ridge", entries = loaded(listOf(count(1, BOB, 13)), viewer), viewerEntry = viewer)
        assertEquals(BoardGapTexts.moreToBeMayor(8), state.gap)
        assertTrue(state.isOwn(viewer))
    }

    @Test
    fun aLevelCountReachedLaterNeedsOneMore() {
        val viewer = count(2, ALICE, 13)
        val state = SegmentMayorsState("Ridge", entries = loaded(listOf(count(1, BOB, 13)), viewer), viewerEntry = viewer)
        assertEquals(BoardGapTexts.moreToBeMayor(1), state.gap)
    }

    @Test
    fun noMayorGapForTheMayorOrBeforeTheFirstLoads() {
        val mayor = count(1, ALICE, 14)
        assertNull(SegmentMayorsState("Ridge", entries = loaded(listOf(count(1, BOB, 14)), mayor), viewerEntry = mayor).gap)
        assertNull(SegmentMayorsState("Ridge", viewerEntry = count(4, ALICE, 6)).gap)
    }

    private fun <E> loaded(items: List<E>, viewer: E?): PagedState<E, BoardMeta<E>> =
        pagedStateOf(Outcome.Data(Page(items, BoardMeta(viewer), next = null), Origin.Network)) { it }

    private fun athlete(did: Did) = ProfileViewBasic(did = did, handle = Handle("${did.value.substringAfterLast(':')}.test"))

    private fun time(rank: Int, did: Did, elapsed: Long) =
        LeaderboardEntry(
            rank,
            athlete = athlete(did),
            effort =
                EffortView(
                    SEGMENT,
                    activity = AtUri("at://${did.value}/app.activitytracker.feed.activity/a$rank"),
                    startOffset = 0,
                    elapsed = elapsed,
                    startedOn = "2026-05-31",
                ),
        )

    private fun written(name: String, text: String) = AppText.named(name, AppText.written(text))

    private fun lap(rank: Int, did: Did, millis: Int, laps: Int) =
        time(rank, did, 900).let { it.copy(effort = it.effort.copy(bestLapMs = millis, lapCount = laps)) }

    private fun count(rank: Int, did: Did, efforts: Int) =
        MayorEntry(rank, athlete = athlete(did), efforts = efforts, reachedOn = "2026-05-20")

    private companion object {
        val ALICE = Did("did:plc:alice")
        val BOB = Did("did:plc:bob")
        val CAROL = Did("did:plc:carol")
        val SEGMENT =
            SegmentViewBasic(
                AtUri("at://did:plc:bob/app.activitytracker.feed.segment/s"),
                name = "Ridge",
                sport = "ride",
                distanceMeters = 1_600,
            )
    }
}
