package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.drainBatches
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * Runs the matcher's queued jobs under claims (dev/segment-job-claims): reads a lane's due jobs, claims each, runs its work through
 * [execute] while renewing the claim every [renewEvery], and records how it ended (done, retried with backoff, or given up), changing only
 * jobs its runner still holds. Each end is told to [outcomes].
 */
@Suppress("LongParameterList") // Its collaborators, and the renewal a test swaps.
internal class SegmentJobRunner(
    private val db: Database,
    private val clock: Clock,
    private val claims: SegmentClaims,
    private val outcomes: SegmentJobOutcomes,
    private val renewEvery: Duration,
    private val execute: suspend (QueuedJob) -> Unit,
    /** Extends a runner's lease on a job from a time, as [SegmentClaims.renew]; a test makes it fail as an unreachable database would. */
    private val renewClaim: suspend (QueuedJob, String, Long) -> Boolean = { job, runner, now ->
        db.tx { claims.renew(job, runner, now) }
    },
) {
    private val log = LoggerFactory.getLogger(SegmentJobRunner::class.java)

    /**
     * Runs [lane]'s due jobs as [runner] until none is left unclaimed, and returns how many it ran: each is claimed first, and skipped when
     * another runner claimed it meanwhile. A job may queue others due at once (a segment's tracks), which this same call runs. Claims are
     * renewed on [io].
     */
    suspend fun drain(lane: SegmentLane, runner: String, io: CoroutineDispatcher = Dispatchers.IO): Int {
        var ran = 0
        drainBatches(1) {
            val batch = db.tx { claims.due(lane, clock.now().toEpochMilliseconds(), BATCH) }
            for (job in batch) {
                val claimedAt = clock.now().toEpochMilliseconds()
                if (db.tx { claims.claim(job, runner, claimedAt) }) {
                    runClaimed(job, runner, claimedAt + claims.lease.inWholeMilliseconds, io)
                    ran++
                }
            }
            batch.size
        }
        return ran
    }

    /**
     * Runs a [job] [runner] claimed, its lease running to [leaseUntil], renewing the claim every [renewEvery] on its own coroutine. When a
     * renewal finds the claim gone (an operator dropped the job, or its lease ran out and another runner took it), or renewals have failed
     * until the lease they last set would run out before the next try (the database unreachable meanwhile, so another runner could take
     * it), the job is cancelled; its end then records nothing, since [done] and [failed] change only a job its runner still holds.
     */
    private suspend fun runClaimed(job: QueuedJob, runner: String, leaseUntil: Long, io: CoroutineDispatcher) = coroutineScope {
        val work = launch { run(job, runner) }
        val heartbeat =
            launch(io) {
                var heldUntil = leaseUntil
                while (true) {
                    delay(renewEvery)
                    val now = clock.now().toEpochMilliseconds()
                    when (renew(job, runner, now)) {
                        true -> heldUntil = now + claims.lease.inWholeMilliseconds
                        false -> {
                            log.info("Segment job {} {} lost its claim; stopping it", job.kind, job.subject)
                            work.cancel()
                            break
                        }
                        // Stopped before the lease runs out, since the next try would come after it: another runner may claim it then.
                        null ->
                            if (clock.now().toEpochMilliseconds() + renewEvery.inWholeMilliseconds >= heldUntil) {
                                log.warn(
                                    "Segment job {} {} couldn't renew its claim before its lease ran out; stopping it",
                                    job.kind,
                                    job.subject,
                                )
                                work.cancel()
                                break
                            }
                    }
                }
            }
        work.join()
        heartbeat.cancel()
    }

    /**
     * Whether [runner] still holds [job], extending its lease from [now]; null when the renewal failed, which keeps the claim only until
     * the lease last set runs out.
     */
    private suspend fun renew(job: QueuedJob, runner: String, now: Long): Boolean? =
        try {
            renewClaim(job, runner, now)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log.warn("Renewing the claim on segment job {} {} failed: {}", job.kind, job.subject, e.message)
            null
        }

    private suspend fun run(job: QueuedJob, runner: String) {
        try {
            execute(job)
            done(job, runner)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            failed(job, runner, e)
        }
    }

    /**
     * Removes [job] and any record of the same job giving up before, unless it was enqueued again while it ran, which only releases it, due
     * as enqueued. Changes nothing once [runner] no longer holds it.
     */
    private suspend fun done(job: QueuedJob, runner: String) {
        db.tx {
            if (claims.dequeue(job, runner) > 0) {
                SegmentJobFailures.deleteWhere { (kind eq job.kind) and (subjectUri eq job.subject) }
                outcomes.outcome(job.kind, JobOutcome.DONE)
            } else {
                claims.release(job, runner)
            }
        }
    }

    /**
     * A failed attempt: due again after a pause doubling from [BACKOFF_BASE], with its error recorded and its claim released; once that
     * pause would pass [BACKOFF_MAX], kept as a failed job (`segment_job_failures`) and taken off the queue (dev/worker-telemetry). A job
     * enqueued again while it ran is only released, and one [runner] no longer holds is left alone.
     */
    private suspend fun failed(job: QueuedJob, runner: String, e: Exception) {
        val attempts = job.attempts + 1
        val delay = BACKOFF_BASE * (1 shl minOf(attempts - 1, BACKOFF_DOUBLINGS))
        val now = clock.now()
        val error = ErrorSummary.of(e)
        val firstFailedAt = job.firstFailedAt ?: now.toEpochMilliseconds()
        if (delay > BACKOFF_MAX) {
            log.warn("Segment job {} {} failed {} times; giving up: {}", job.kind, job.subject, attempts, e.message)
            db.tx {
                if (claims.dequeue(job, runner) == 0) {
                    claims.release(job, runner)
                    return@tx
                }
                SegmentJobFailures.upsert {
                    it[kind] = job.kind
                    it[subjectUri] = job.subject
                    it[SegmentJobFailures.attempts] = attempts
                    it[lastError] = error
                    it[SegmentJobFailures.firstFailedAt] = firstFailedAt
                    it[failedAt] = now.toEpochMilliseconds()
                }
                outcomes.outcome(job.kind, JobOutcome.DEAD)
            }
            return
        }
        log.info("Segment job {} {} failed, retrying in {}: {}", job.kind, job.subject, delay, e.message)
        val updated = db.tx {
            val retried =
                SegmentMatchJobs.update({ claims.held(job, runner) and (SegmentMatchJobs.enqueuedAt eq job.enqueuedAt) }) {
                    it[SegmentMatchJobs.attempts] = attempts
                    it[enqueuedAt] = (now + delay).toEpochMilliseconds()
                    it[lastError] = error
                    it[SegmentMatchJobs.firstFailedAt] = firstFailedAt
                    it[claimedBy] = null
                    it[leaseUntil] = null
                }
            if (retried == 0) claims.release(job, runner)
            retried
        }
        // Enqueued again while it ran: that newer job runs as queued, so this attempt retries nothing.
        if (updated > 0) outcomes.outcome(job.kind, JobOutcome.RETRY)
    }

    private companion object {
        /** How many due jobs one read takes. */
        const val BATCH = 20
        val BACKOFF_BASE = 30.seconds
        val BACKOFF_MAX = 1.hours
        const val BACKOFF_DOUBLINGS = 8
    }
}
