package io.github.solcott.activitytracker.data.segments

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.db.OutboxHold
import io.github.solcott.activitytracker.data.feed.FeedDiscards
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentNameProposalView
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteDirection
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.lexicon.app.TrailDetailSuggestionView
import io.github.solcott.activitytracker.lexicon.app.TrailDetailVoteDirection
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/** Discarding an unsent star, name or trail detail change (data/outbox): the screens show what's stored again, through the real discard. */
class SegmentDiscardsTest {
    private val pds = FakeAthletePds()
    private val bob = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"))
    private val segment = StrongRef(AtUri.of(Did("did:plc:importer"), Nsid.FEED_SEGMENT, "osm-1"), Cid("bafysegx"))
    private val other = segment.copy(uri = AtUri.of(Did("did:plc:importer"), Nsid.FEED_SEGMENT, "osm-2"))

    private inner class Subject(val s: FakeAthletePds.Session) {
        private val writer = OutboxWriter(s.db, s.clients, Clock.System)
        val stars = SegmentStars(s.clients, writer, s.outbox, Clock.System)
        val posts = s.feed.localPosts
        val names = SegmentNames(s.clients, writer, s.outbox, Clock.System, posts)
        val details = TrailContributions(s.clients, writer, s.outbox, Clock.System, s.db)
        val rejected =
            RejectedChanges(
                s.db,
                s.clients,
                s.outbox,
                setOf(SegmentDiscards(stars, names, details), FeedDiscards(s.feed, LocalLikes(), s.db)),
            )

        suspend fun queued() = s.db.outbox().pending(pds.did.value).map { it.collection }

        /** Discards every write still queued to [collection], and the ones held with it. */
        suspend fun discard(collection: String) {
            val rows = s.db.outbox().pending(pds.did.value).filter { it.collection == collection }
            assertTrue(rows.isNotEmpty(), "$collection has a write to discard")
            rows.map { it.holdKey }.distinct().forEach { assertTrue(rejected.discard(it)) }
        }
    }

    @Test
    fun aDiscardedStarShowsWhatThePdsHolds() = runTest {
        val t = Subject(pds.session())
        t.stars.setStarred(segment, starred = true)
        pds.offline = true
        t.stars.setStarred(segment, starred = false)
        t.discard(Nsid.FEED_SEGMENT_STAR)
        t.stars.setStarred(other, starred = true)
        t.discard(Nsid.FEED_SEGMENT_STAR)
        pds.offline = false
        assertEquals(true, t.stars.isStarred(segment.uri), "the refused unstar left it")
        assertEquals(false, t.stars.isStarred(other.uri))
    }

    @Test
    fun aDiscardedNameChangeIsForgottenAndOthersStay() = runTest {
        val t = Subject(pds.session())
        fun proposal(rkey: String) =
            SegmentNameProposalView(
                uri = AtUri.of(bob.did, Nsid.FEED_SEGMENT_NAME_PROPOSAL, rkey),
                cid = Cid("bafy$rkey"),
                name = rkey,
                proposer = bob,
                openedAt = Clock.System.now(),
                up = 0,
                down = 0,
            )
        t.names.vote(segment.uri, proposal("3ksent"), SegmentNameVoteDirection.UP, current = null)
        pds.offline = true
        t.names.vote(segment.uri, proposal("3kheld"), SegmentNameVoteDirection.UP, current = null)
        t.names.propose(segment.uri, "Rooty Ridge", PostShare(Visibility.PUBLIC, "why"))
        t.discard(Nsid.FEED_SEGMENT_NAME_VOTE)
        t.discard(Nsid.FEED_SEGMENT_NAME_PROPOSAL)

        val left = t.names.changes.value.getValue(segment.uri.value)
        assertNull(left.sent)
        assertEquals(setOf("3ksent"), left.proposals.filterValues { it.vote != null }.keys.map { AtUri(it).rkey }.toSet())
        assertTrue(t.posts.changes.value.isEmpty(), "nor its post")
        assertTrue(t.queued().isEmpty(), "which is never sent")
    }

    @Test
    fun aRefusedProposalKeepsItsPostBackUntilRetried() = runTest {
        val t = Subject(pds.session())
        pds.failPutsOf = Nsid.FEED_SEGMENT_NAME_PROPOSAL
        val uri = t.names.propose(segment.uri, "Rooty Ridge", PostShare(Visibility.PUBLIC, "why"))
        assertEquals(listOf(Nsid.FEED_SEGMENT_NAME_PROPOSAL, Nsid.FEED_POST), t.queued())

        // A change of audience meanwhile waits too, in its order.
        val sent = t.names.changes.value.getValue(segment.uri.value).sent!!
        t.names.setShare(segment.uri, sent, PostShare(Visibility.PUBLIC, "why"), PostShare(Visibility.FOLLOWERS, "why"))
        assertTrue(pds.writes.none { Nsid.FEED_POST in it }, "no post of a proposal nobody has")

        pds.failPutsOf = null
        t.rejected.retry(OutboxHold.of(Nsid.FEED_SEGMENT_NAME_PROPOSAL, uri.rkey!!))
        assertTrue(t.queued().isEmpty())
        assertEquals(setOf(pds.repo), pds.placesOf(Nsid.FEED_SEGMENT_NAME_PROPOSAL, uri.rkey!!))
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_POST, uri.rkey!!))
    }

    @Test
    fun aRefusedProposalDeletedThenRetriedLeavesNoPost() = runTest {
        val t = Subject(pds.session())
        pds.failPutsOf = Nsid.FEED_SEGMENT_NAME_PROPOSAL
        val uri = t.names.propose(segment.uri, "Rooty Ridge", PostShare(Visibility.PUBLIC))
        t.names.delete(segment.uri, uri)
        pds.failPutsOf = null
        t.rejected.retry(OutboxHold.of(Nsid.FEED_SEGMENT_NAME_PROPOSAL, uri.rkey!!))
        assertTrue(t.queued().isEmpty())
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_POST, uri.rkey!!) + pds.placesOf(Nsid.FEED_SEGMENT_NAME_PROPOSAL, uri.rkey!!))
    }

    @Test
    fun aRefusedRenameDoesntHoldBackANarrowerAudience() = runTest {
        val t = Subject(pds.session())
        val uri = t.names.propose(segment.uri, "Rooty Ridge", PostShare(Visibility.PUBLIC))
        val sent = t.names.changes.value.getValue(segment.uri.value).sent!!
        pds.failPutsOf = Nsid.FEED_SEGMENT_NAME_PROPOSAL
        t.names.edit(segment.uri, uri, "Another name")
        t.names.setShare(segment.uri, sent, PostShare(Visibility.PUBLIC), PostShare(Visibility.FOLLOWERS))
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_POST, uri.rkey!!))
        assertEquals(listOf(Nsid.FEED_SEGMENT_NAME_PROPOSAL), t.queued())
    }

    @Test
    fun aDiscardedRenameOrDeleteShowsTheProposalAsListed() = runTest {
        val t = Subject(pds.session())
        val mine = AtUri.of(pds.did, Nsid.FEED_SEGMENT_NAME_PROPOSAL, "3kmine")
        pds.offline = true
        t.names.edit(segment.uri, mine, "Another name")
        t.discard(Nsid.FEED_SEGMENT_NAME_PROPOSAL)
        assertEquals(ProposalChange(), t.names.changes.value.getValue(segment.uri.value).proposals[mine.value])
        t.names.delete(segment.uri, mine)
        t.discard(Nsid.FEED_SEGMENT_NAME_PROPOSAL)
        assertEquals(ProposalChange(), t.names.changes.value.getValue(segment.uri.value).proposals[mine.value])
        t.discard(Nsid.FEED_POST)
        assertTrue(t.posts.changes.value.isEmpty())
    }

    @Test
    fun discardedTrailDetailChangesAreForgotten() = runTest {
        val t = Subject(pds.session())
        val dog = TrailAttributes(dog = "no")
        val suggestion =
            TrailDetailSuggestionView(
                uri = AtUri.of(bob.did, Nsid.FEED_TRAIL_DETAIL_SUGGESTION, "3kbob"),
                cid = Cid("bafybobx"),
                detail = TrailDetail.DOG,
                value = dog,
                author = bob,
                openedAt = Clock.System.now(),
                up = 0,
                down = 0,
            )
        pds.offline = true
        t.details.suggest(segment.uri, TrailDetail.LIT, TrailAttributes(lit = "yes"))
        t.details.vote(segment.uri, suggestion, TrailDetailVoteDirection.UP, current = null)
        t.details.confirm(segment.uri, TrailDetail.DOG, dog, TrailDetailVoteDirection.STILL, current = null)
        t.discard(Nsid.FEED_TRAIL_DETAIL_SUGGESTION)
        assertEquals(
            TrailDetailChanges(),
            t.details.changes.value.getValue(segment.uri.value).copy(votes = emptyMap(), confirmations = emptyMap()),
        )
        t.discard(Nsid.FEED_TRAIL_DETAIL_VOTE)
        assertEquals(TrailDetailChanges(), t.details.changes.value.getValue(segment.uri.value))
    }
}
