package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.QueuedJob
import io.github.solcott.activitytracker.appview.segments.SegmentClaims
import io.github.solcott.activitytracker.appview.segments.SegmentJobOutcomes
import io.github.solcott.activitytracker.appview.segments.SegmentJobRunner
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.SegmentLane
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.appview.segments.SegmentQueue
import io.github.solcott.activitytracker.atproto.xrpc.XrpcBytes
import io.github.solcott.activitytracker.terrain.TerrainTiles
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** How segment jobs are claimed, leased, released and run in lanes (dev/segment-job-claims). */
class SegmentJobClaimsTest : SegmentTestBase(TILES) {
    /** Blob fetches by CID, the most running at once, and a gate the first fetch waits at when [gated]. */
    private val fetches = ConcurrentHashMap<String, AtomicInteger>()
    private val inFlight = AtomicInteger()
    private val maxInFlight = AtomicInteger()
    private var gated = false
    private val entered = CompletableDeferred<Unit>()
    private val gate = CompletableDeferred<Unit>()
    private var failFetches = false

    private fun fetchCount() = fetches.values.sumOf { it.get() }

    private val testBlobs = SpaceBlobs { _, _, cid ->
        val first = fetches.computeIfAbsent(cid) { AtomicInteger() }.incrementAndGet() == 1 && fetchCount() == 1
        maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
        try {
            if (gated && first) {
                entered.complete(Unit)
                gate.await()
            }
            delay(FETCH_PAUSE)
            check(!failFetches) { "the PDS is down" }
            blobs[cid]?.let { XrpcBytes(it, "application/json") }
        } finally {
            inFlight.decrementAndGet()
        }
    }

    private fun matcherOf(
        machine: String,
        parallelism: Int = 1,
        lease: Duration = SegmentClaims.LEASE,
        renewEvery: Duration = SegmentClaims.RENEW_EVERY,
    ) =
        SegmentMatcher(
            db,
            indexer.segmentJobs,
            testBlobs,
            terrain = TerrainTiles(TILES, TERRAIN_ZOOM),
            parallelism = parallelism,
            machine = machine,
            lease = lease,
            renewEvery = renewEvery,
        )

    private val queue = SegmentQueue(db, indexer.segmentJobs)

    private fun nowMs() = Clock.System.now().toEpochMilliseconds()

    /** Alice's segment matched and sampled, then a ride on it whose `track` job is due. */
    private var segmentMade = false

    private fun dueTrack(rkey: String = "3ka") {
        if (!segmentMade) {
            matching(true)
            segment("3ks")
            match()
            segmentMade = true
        }
        activity(rkey)
        track(rkey)
    }

    private fun trackJobs() = jobs().filter { it.first == SegmentJobs.TRACK }

    private data class Claim(val by: String?, val until: Long?, val enqueuedAt: Long)

    private fun claimOf(kind: String, subject: String): Claim? = runBlocking {
        db.tx {
            SegmentMatchJobs.selectAll()
                .where { (SegmentMatchJobs.kind eq kind) and (SegmentMatchJobs.subjectUri eq subject) }
                .map { Claim(it[SegmentMatchJobs.claimedBy], it[SegmentMatchJobs.leaseUntil], it[SegmentMatchJobs.enqueuedAt]) }
                .singleOrNull()
        }
    }

    private fun hold(subject: String, by: String, until: Long) = runBlocking {
        db.tx {
            SegmentMatchJobs.update({ (SegmentMatchJobs.kind eq SegmentJobs.TRACK) and (SegmentMatchJobs.subjectUri eq subject) }) {
                it[claimedBy] = by
                it[leaseUntil] = until
            }
        }
    }

    private fun failedJobs() = runBlocking { db.tx { SegmentJobFailures.selectAll().count() } }

    @Test
    fun theDefaultIsOneSerialRunnerForEveryKind() {
        val lanes = SegmentLane.of(1)
        assertEquals(listOf("serial" to 1), lanes.map { it.name to it.runners })
        val four = SegmentLane.of(4)
        assertEquals(listOf("serial" to 1, "terrain" to 3), four.map { it.name to it.runners })
        assertEquals("m/terrain/2", four[1].runner("m", 2))
        assertEquals(SegmentMatchJobs.CLAIMED_BY_LENGTH, four[1].runner("x".repeat(100), 2).length)
    }

    @Test
    fun aClaimIsHeldByOneRunnerUntilItsLeaseRunsOut() = runBlocking {
        val claims = SegmentClaims(lease = 10.seconds)
        val lane = SegmentLane.of(1).single()
        db.tx {
            SegmentMatchJobs.insert {
                it[kind] = SegmentJobs.TRACK
                it[subjectUri] = "at://t/1"
                it[enqueuedAt] = 0
            }
        }
        val job = db.tx { claims.due(lane, 1_000, 10) }.single()
        assertTrue(db.tx { claims.claim(job, "a", 1_000) })
        assertFalse(db.tx { claims.claim(job, "b", 1_000) }, "a live lease")
        assertEquals(emptyList(), db.tx { claims.due(lane, 1_000, 10) })
        assertEquals(Claim("a", 11_000, 0), claimOf(SegmentJobs.TRACK, "at://t/1"))
        // Past the lease, as when its runner died.
        assertTrue(db.tx { claims.claim(job, "b", 11_001) })
        assertFalse(db.tx { claims.renew(job, "a", 11_001) }, "taken over")
        assertEquals(0, db.tx { claims.dequeue(job, "a") }, "a's end changes nothing")
        assertEquals(1, db.tx { claims.dequeue(job, "b") })
    }

    @Test
    fun reEnqueueingAHeldJobKeepsItsClaim() = runBlocking {
        val claims = SegmentClaims(lease = 10.seconds)
        val lane = SegmentLane.of(1).single()
        db.tx { indexer.segmentJobs.enqueueTrack("at://t/1", 0) }
        val job = db.tx { claims.due(lane, 1_000, 10) }.single()
        assertTrue(db.tx { claims.claim(job, "a", 1_000) })
        db.tx { indexer.segmentJobs.enqueueTrack("at://t/1", 2_000) }
        assertEquals(Claim("a", 11_000, 2_000), claimOf(SegmentJobs.TRACK, "at://t/1"))
        assertEquals(emptyList(), db.tx { claims.due(lane, 3_000, 10) }, "not claimable while held")
        assertEquals(0, db.tx { claims.dequeue(job, "a") }, "enqueued again")
        db.tx { claims.release(job, "a") }
        assertEquals(Claim(null, null, 2_000), claimOf(SegmentJobs.TRACK, "at://t/1"))
        assertEquals(listOf(2_000L), db.tx { claims.due(lane, 3_000, 10) }.map(QueuedJob::enqueuedAt))
    }

    @Test
    fun aTrackWrittenAgainMidRunRunsOnceMoreNeverTwiceAtOnce() {
        dueTrack()
        gated = true
        val first = matcherOf("a")
        val second = matcherOf("b")
        runBlocking {
            val run = async(RACE) { first.runDue() }
            withTimeout(TIMEOUT) { entered.await() }
            db.tx { indexer.segmentJobs.enqueueTrack(trackUri("3ka"), nowMs()) }
            second.runDue()
            assertEquals(1, fetchCount(), "the other runner doesn't start it")
            gate.complete(Unit)
            withTimeout(TIMEOUT) { run.await() }
        }
        assertEquals(2, fetchCount(), "once more after the first run")
        assertEquals(1, maxInFlight.get())
        assertEquals(emptyList(), trackJobs())
        assertEquals(1, efforts().size)
    }

    @Test
    fun aLongRunKeepsItsClaim() {
        dueTrack()
        gated = true
        val first = matcherOf("a", lease = 600.milliseconds, renewEvery = 100.milliseconds)
        val second = matcherOf("b", lease = 600.milliseconds, renewEvery = 100.milliseconds)
        runBlocking {
            val run = async(RACE) { first.runDue() }
            withTimeout(TIMEOUT) { entered.await() }
            repeat(3) {
                delay(500.milliseconds)
                second.runDue()
            }
            assertEquals(1, fetchCount(), "1.5 s on a 0.6 s lease, renewed, so never taken over")
            gate.complete(Unit)
            withTimeout(TIMEOUT) { run.await() }
        }
        assertEquals(1, fetchCount())
        assertEquals(emptyList(), trackJobs())
        assertEquals(1, efforts().size)
    }

    @Test
    fun aDeadRunnersJobRunsAgainOnceItsLeaseRunsOut() {
        dueTrack()
        hold(trackUri("3ka"), "dead/serial/0", nowMs() + 1.hours.inWholeMilliseconds)
        runBlocking { matcherOf("a").runDue() }
        assertEquals(0, fetchCount(), "still leased")
        assertEquals(1, trackJobs().size)

        hold(trackUri("3ka"), "dead/serial/0", nowMs() - 1)
        runBlocking { matcherOf("a").runDue() }
        assertEquals(1, fetchCount())
        assertEquals(emptyList(), trackJobs())
        assertEquals(1, efforts().size)
    }

    /**
     * Renewals that fail (the database unreachable) hold the claim only until the lease last set: the job is stopped before it runs out, so
     * no other runner can take it while it still runs, and its end records nothing.
     */
    @Test
    fun aJobWhoseRenewalsFailStopsBeforeItsLeaseRunsOut() {
        dueTrack()
        val lease = 1000.milliseconds
        var stoppedAt: Long? = null
        val runner =
            SegmentJobRunner(
                db,
                Clock.System,
                SegmentClaims(lease),
                SegmentJobOutcomes.None,
                renewEvery = 200.milliseconds,
                execute = {
                    try {
                        entered.complete(Unit)
                        gate.await()
                    } finally {
                        stoppedAt = nowMs()
                    }
                },
                renewClaim = { _, _, _ -> error("the database is unreachable") },
            )
        runBlocking {
            val run = async(RACE) { runner.drain(SegmentLane.of(1).first(), "a/serial/0", RACE) }
            withTimeout(TIMEOUT) { entered.await() }
            withTimeout(TIMEOUT) { assertEquals(1, run.await()) }
        }
        assertFalse(gate.isCompleted, "stopped, never let through")
        val claim = checkNotNull(claimOf(SegmentJobs.TRACK, trackUri("3ka"))) { "still queued, nothing recorded" }
        val until = checkNotNull(claim.until) { "still under its claim: $claim" }
        assertEquals("a/serial/0", claim.by)
        assertTrue(checkNotNull(stoppedAt) < until, "stopped at $stoppedAt, before its lease ran out at $until")
        assertEquals(0, failedJobs())
        assertEquals(0, fetchCount(), "the stopped job's work never ran")
    }

    /** With no renewal before it ends, the dropped job runs to its failure, which finds nothing held. */
    @Test fun droppingARunningJobRecordsNothingAtItsEnd() = dropWhileRunning(1.hours)

    /** With renewals, the first one after the drop finds the claim gone and stops the job. */
    @Test fun droppingARunningJobStopsItAtTheNextRenewal() = dropWhileRunning(50.milliseconds)

    private fun dropWhileRunning(renewEvery: Duration) {
        dueTrack()
        // Retrying, one failure short of giving up.
        runBlocking {
            db.tx {
                SegmentMatchJobs.update({ SegmentMatchJobs.kind eq SegmentJobs.TRACK }) {
                    it[attempts] = 7
                    it[firstFailedAt] = 1_000L
                }
            }
        }
        gated = true
        failFetches = true
        val runner = matcherOf("a", renewEvery = renewEvery)
        runBlocking {
            val run = async(RACE) { runner.runDue() }
            withTimeout(TIMEOUT) { entered.await() }
            assertTrue(queue.dropRetrying(SegmentJobs.TRACK, trackUri("3ka")))
            if (renewEvery >= 1.seconds) gate.complete(Unit)
            withTimeout(TIMEOUT) { run.await() }
        }
        assertEquals(emptyList(), trackJobs(), "not re-queued ($renewEvery)")
        assertEquals(0, failedJobs(), "not recorded as failed ($renewEvery)")
    }

    @Test
    fun retryNowOnARunningJobRunsItOnceMore() {
        dueTrack()
        runBlocking {
            db.tx {
                SegmentMatchJobs.update({ SegmentMatchJobs.kind eq SegmentJobs.TRACK }) {
                    it[attempts] = 1
                    it[firstFailedAt] = 1_000L
                }
            }
        }
        gated = true
        val runner = matcherOf("a")
        runBlocking {
            val run = async(RACE) { runner.runDue() }
            withTimeout(TIMEOUT) { entered.await() }
            assertTrue(queue.retryNow(SegmentJobs.TRACK, trackUri("3ka")))
            gate.complete(Unit)
            withTimeout(TIMEOUT) { run.await() }
        }
        assertEquals(2, fetchCount())
        assertEquals(emptyList(), trackJobs())
    }

    @Test
    fun aRematchLeavesAHeldJobAsItIs() {
        dueTrack()
        val until = nowMs() + 1.hours.inWholeMilliseconds
        hold(trackUri("3ka"), "a/serial/0", until)
        val before = claimOf(SegmentJobs.TRACK, trackUri("3ka"))
        assertEquals(0, runBlocking { queue.rematch(null) })
        assertEquals(before, claimOf(SegmentJobs.TRACK, trackUri("3ka")))
        assertEquals("a/serial/0", before?.by)
    }

    @Test
    fun theQueueSummaryCountsRunningJobs() {
        dueTrack()
        hold(trackUri("3ka"), "a/serial/0", nowMs() + 1.hours.inWholeMilliseconds)
        val track = runBlocking { queue.summary() }.first { it.kind == SegmentJobs.TRACK }
        assertEquals(1, track.running)
        hold(trackUri("3ka"), "a/serial/0", nowMs() - 1)
        assertEquals(0, runBlocking { queue.summary() }.first { it.kind == SegmentJobs.TRACK }.running, "a lapsed lease isn't running")
    }

    @Test
    fun twoRunnersRunEveryJobOnce() {
        val rides = (1..6).map { "3k$it" }
        rides.forEach { dueTrack(it) }
        val runners = listOf(matcherOf("a"), matcherOf("b"))
        runBlocking { runners.map { async(RACE) { it.runDue() } }.awaitAll() }
        assertEquals(rides.size, fetches.size)
        assertTrue(fetches.values.all { it.get() == 1 }, "each track fetched once: $fetches")
        assertEquals(emptyList(), trackJobs())
        val twoRunners = efforts()
        assertEquals(rides.size, twoRunners.size)

        // One runner over the same tracks again gives the same efforts.
        assertEquals(rides.size, runBlocking { queue.rematch(null) })
        match()
        assertEquals(twoRunners, efforts())
    }

    /** What segments and their efforts derive from tracks and terrain: efforts, and each segment's terrain columns. */
    private fun derived(): Pair<List<Effort>, List<List<Any?>>> =
        efforts() to
            runBlocking {
                db.tx {
                    Segments.selectAll().orderBy(Segments.uri to SortOrder.ASC).map {
                        listOf(
                            it[Segments.uri],
                            it[Segments.terrainGainM],
                            it[Segments.terrainLossM],
                            it[Segments.terrainProfile],
                            it[Segments.terrainMaxGrade],
                        )
                    }
                }
            }

    @Test
    fun terrainJobsRunBesideTrackJobsAndChangeNothing() {
        matching(true)
        // Segments whose `segment` and `elevation` jobs are due, then rides on them whose `track` jobs are too.
        segment("3ks")
        segment("3kt", path = listOf(300.0 to 0.0, 300.0 to 1000.0))
        segment("3ku", path = listOf(-300.0 to 0.0, -300.0 to 1000.0))
        activity("3ka")
        track("3ka")
        activity("3kb")
        track("3kb", pieces = listOf(listOf(300.0 to -100.0, 300.0 to 1100.0)))
        assertTrue(jobs().count { it.first == SegmentJobs.ELEVATION } == 3, "${jobs()}")

        gated = true
        val parallel = matcherOf("p", parallelism = 4)
        runBlocking {
            val run = async(RACE) { parallel.runDue() }
            withTimeout(TIMEOUT) { entered.await() }
            // A track job is held at its fetch; the terrain lane samples meanwhile.
            withTimeout(TIMEOUT) {
                while (jobs().any { it.first == SegmentJobs.ELEVATION }) delay(20.milliseconds)
            }
            gate.complete(Unit)
            withTimeout(TIMEOUT) { run.await() }
        }
        assertEquals(1, maxInFlight.get(), "no two track jobs at once")
        assertEquals(emptyList(), jobs().filter { it.first in setOf(SegmentJobs.TRACK, SegmentJobs.ELEVATION) })
        val beside = derived()
        assertEquals(2, beside.first.size)
        assertTrue(beside.second.all { it[1] != null }, "every segment sampled: ${beside.second}")

        // The same jobs again, one at a time, give the same results.
        runBlocking {
            queue.rematch(null)
            SegmentQueue(db, indexer.segmentJobs).recomputeElevation(null, onlyMissing = false)
        }
        runBlocking { matcherOf("s").runDue() }
        assertEquals(beside, derived())
    }

    companion object {
        private val TILES = SegmentElevationTest.terrainTiles()
        private val TIMEOUT = 20.seconds
        private val FETCH_PAUSE = 10.milliseconds

        /** Where a run goes while the test thread drives another runner beside it: real threads, so the two race as on a server. */
        @Suppress("InjectDispatcher") private val RACE = Dispatchers.Default
    }
}
