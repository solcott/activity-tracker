package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.HandleCheck
import io.github.solcott.activitytracker.appview.index.HandleSweep
import io.github.solcott.activitytracker.appview.index.HandleVerifier
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamConsumer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.sync.ClubDiscovery
import io.github.solcott.activitytracker.appview.sync.ClubSpaces
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * identity/handle-verification: a club seen on Jetstream is indexed without waiting on its handle lookup, and shows its handle only once
 * the handle sweep verifies it.
 */
class ClubHandleCheckTest : SpaceSyncFixture() {
    private val club = "did:plc:club"
    private val identities = FakeIdentities()
    private val clubIndexer = Indexer(db, HandleVerifier(identities.resolver), clock)
    private val member = SpaceMember(credentials, pds.client)
    private val clubSyncer = SpaceSyncer(db, clubIndexer, member, clock, clubs = ClubSpaces(db, member, clubIndexer, clock))
    private val discovery = ClubDiscovery(db, clubSyncer, clubIndexer, joiner = null, clock = clock)
    private val sweep = HandleSweep(db, clubIndexer, clock, pace = Duration.ZERO)

    init {
        clubIndexer.clubSightings = discovery
    }

    private fun frame(did: String, n: Int, collection: String, rkey: String, record: String): String {
        val at = START + n.seconds
        return """{"${'$'}type":"message","payload":{"${'$'}type":"network.bsky.jetstream.subscribeEvents#commit",""" +
            """"did":"$did","time":"$at","witnessedAt":"$at","operation":"create","collection":"$collection",""" +
            """"rkey":"$rkey","cid":"bafy$n","record":$record}}"""
    }

    private fun declaration(n: Int) = frame(club, n, Nsid.ATGRP_DECLARATION, "self", """{"${'$'}type":"${Nsid.ATGRP_DECLARATION}"}""")

    private fun follow(n: Int) =
        frame(
            alice,
            n,
            Nsid.GRAPH_FOLLOW,
            "3kf$n",
            """{"${'$'}type":"${Nsid.GRAPH_FOLLOW}","subject":"$bob","createdAt":"${START + n.seconds}"}""",
        )

    /** Runs a consumer over [frames] until it has indexed the last one, and returns it. */
    private suspend fun consume(vararg frames: String): JetstreamConsumer {
        val consumer =
            JetstreamConsumer("ws://jetstream.test", db, clubIndexer, clock) { _, onText ->
                frames.forEach { onText(it) }
                awaitCancellation()
            }
        val last = START + (frames.size - 1).seconds
        runBlocking {
            val job = launch { consumer.run() }
            withTimeout(10.seconds) { while (consumer.lastEventUs.get() < last.epochSeconds * 1_000_000) delay(5) }
            job.cancel()
        }
        return consumer
    }

    private fun stored(): Pair<String, Long?> =
        transaction(db) { Clubs.selectAll().where { Clubs.did eq club }.single().let { it[Clubs.handle] to it[Clubs.handleCheckDueAt] } }

    private suspend fun aliceFollows() = db.tx { Follows.selectAll().where { Follows.authorDid eq alice }.any() }

    @Test
    fun aSlowLookupDoesntHoldUpTheNextEventAndTheHandleShowsOnceVerified() = runBlocking {
        identities.claims[club] = "lonepeak.example"
        identities.handles["lonepeak.example"] = club
        val gate = CompletableDeferred<Unit>()
        identities.plcGate = { gate.await() }

        val consumer = consume(declaration(0), follow(1))

        assertTrue(aliceFollows(), "the event after the declaration was indexed while the lookup would still be waiting")
        assertEquals(emptyList(), identities.plcRequests, "ingestion looked nothing up")
        assertEquals("handle.invalid" to null, stored(), "stored unverified, due now")
        assertTrue(consumer.skipped.recent().isEmpty())

        val checking = async { sweep.runDue() }
        withTimeout(10.seconds) { while (identities.plcRequests.isEmpty()) delay(5) }
        assertEquals("handle.invalid", stored().first, "not shown before the check answers")
        gate.complete(Unit)
        checking.await()
        assertEquals("lonepeak.example" to (clock.now + 24.hours).toEpochMilliseconds(), stored())
    }

    @Test
    fun aFailingLookupNeitherStallsNorSkipsAnEventAndIsRetried() = runBlocking {
        // No claim: the club's DID document can't be fetched.
        val consumer = consume(declaration(0), follow(1))

        assertTrue(aliceFollows())
        assertTrue(consumer.skipped.recent().isEmpty(), "nothing went to ingest_failures")
        sweep.runDue()
        assertEquals("handle.invalid" to (clock.now + 1.hours).toEpochMilliseconds(), stored())
    }

    @Test
    fun aClubClaimingSomeoneElsesHandleStaysInvalid() = runBlocking {
        identities.claims[club] = "alice.example.com"
        identities.handles["alice.example.com"] = alice
        consume(declaration(0))
        sweep.runDue()
        assertEquals("handle.invalid", stored().first)
    }

    @Test
    fun anIdentityEventMakesAClubDueAndAnUnreachableCheckKeepsItsHandle() = runBlocking {
        identities.claims[club] = "lonepeak.example"
        identities.handles["lonepeak.example"] = club
        consume(declaration(0))
        sweep.runDue()
        assertEquals("lonepeak.example", stored().first)

        identities.claims[club] = "lonepeak.new.example"
        identities.handles["lonepeak.new.example"] = club
        clubIndexer.handle(JetstreamEvent.Identity(club, "$START", identity = JetstreamEvent.Identity.Body(club, null)))
        assertEquals(clock.now.toEpochMilliseconds(), stored().second, "due now, queued with the accounts the event names")
        sweep.runDue()
        assertEquals("lonepeak.new.example", stored().first)

        identities.lookupsDown = true
        transaction(db) { Clubs.update({ Clubs.did eq club }) { it[handleCheckDueAt] = null } }
        sweep.runDue()
        assertEquals("lonepeak.new.example" to (clock.now + 1.hours).toEpochMilliseconds(), stored(), "kept, retried in an hour")
    }

    @Test
    fun aNoticeChecksAKnownClubInlineAndKeepsItsHandleWhenLookupsAreDown() = runBlocking {
        identities.claims[club] = "lonepeak.example"
        identities.handles["lonepeak.example"] = club
        consume(declaration(0))
        sweep.runDue()

        identities.lookupsDown = true
        assertTrue(discovery.notified(Did(club), Did(alice)))
        assertEquals("lonepeak.example", stored().first)
        assertEquals(HandleCheck.Unreachable, clubIndexer.recheckClubHandle(Did(club)))
    }

    @Test
    fun aClubIsNeverAnAthleteAndAnUnknownDidCostsTheSweepNothing() = runBlocking {
        consume(declaration(0))
        assertFalse(clubIndexer.knows(Did(club)))
        assertEquals(null, clubIndexer.recheckClubHandle(Did("did:plc:stranger")))
    }

    private companion object {
        val START: Instant = Instant.parse("2026-10-14T12:00:00Z")
    }
}
