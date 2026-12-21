package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.uistate.ContentState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What a segment and a trail shared with someone who isn't signed in drop (segments/signed-out-segment-pages). */
class SignedOutSegmentTest {
    private val bob = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob")
    private val signedOut = SignedOutViewer("Ridge Trail")

    private fun segment(sport: String = SegmentSportGroup.RIDE) =
        SegmentView(
            uri = AtUri("at://did:plc:bob/app.activitytracker.feed.segment/3ksegment1"),
            cid = Cid("bafyreigh2akiscaildc6ihdbhsxrqbqbsimvyxl4rnhcoaicpoan6rxxqm"),
            creator = bob,
            record =
                SegmentRecord(
                    name = "Ridge Trail",
                    sport = sport,
                    line = "_p~iF~ps|U_ulLnnqC",
                    source = SegmentSource.ATHLETE,
                    license = "CC0-1.0",
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                ),
            distanceMeters = 1_000,
            status = SegmentStatus.ACTIVE,
        )

    private val leader =
        LeaderboardEntry(
            1,
            athlete = bob,
            effort =
                EffortView(
                    SegmentViewBasic(
                        AtUri("at://did:plc:bob/app.activitytracker.feed.segment/3ksegment1"),
                        name = "Ridge Trail",
                        sport = SegmentSportGroup.RIDE,
                        distanceMeters = 1_000,
                    ),
                    activity = AtUri("at://did:plc:bob/app.activitytracker.feed.activity/a1"),
                    startOffset = 0,
                    elapsed = 252,
                    startedOn = "2026-05-31",
                ),
        )

    private fun state(
        segment: SegmentView = segment(),
        leaderboard: LeaderboardSummary? = null,
        signedOut: SignedOutViewer? = this.signedOut,
    ) = SegmentState(content = ContentState(segment), leaderboard = leaderboard, signedOut = signedOut)

    @Test
    fun signedOutDropsTheMayorAndTheViewersPlace() {
        assertFalse(state().showsMayor)
        assertFalse(state().showsOwnPlace)
        assertTrue(state(signedOut = null).showsMayor)
        assertTrue(state(signedOut = null).showsOwnPlace)
    }

    @Test
    fun signedOutBoardsShowOnlyOnceTheyHaveALeader() {
        assertFalse(state().showsBoards, "no leader yet, and no place of the viewer's to fill the card")
        assertFalse(state(leaderboard = LeaderboardSummary(leader = null, viewer = null)).showsBoards)
        assertTrue(state(leaderboard = LeaderboardSummary(leader, viewer = null)).showsBoards)
        assertTrue(state(signedOut = null).showsBoards, "signed in, the card shows with or without a leader")
    }

    @Test
    fun signedOutShowsNoEfforts() {
        assertFalse(state().showsEfforts)
        assertTrue(state(signedOut = null).showsEfforts)
        assertFalse(state(segment(SegmentSportGroup.SLED), signedOut = null).showsEfforts)
    }

    @Test
    fun aTrailSharedSignedOutDropsTheViewersTimes() {
        assertFalse(PathState(ContentState(PathContent()), signedOut = signedOut).showsOwnPlace)
        assertTrue(PathState(ContentState(PathContent())).showsOwnPlace)
    }
}
