package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import java.net.InetAddress
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** A queued segment job as the matcher read it: [enqueuedAt] is what its claim and its end compare against. */
internal data class QueuedJob(val kind: String, val subject: String, val enqueuedAt: Long, val attempts: Int, val firstFailedAt: Long?)

/**
 * A set of job kinds and how many runners work them at once (dev/segment-job-claims, D5): [kinds] when given, else every kind but
 * [excluded].
 */
internal class SegmentLane(
    val name: String,
    val runners: Int,
    private val kinds: Set<String>? = null,
    private val excluded: Set<String> = emptySet(),
) {
    /** Jobs of this lane's kinds. */
    fun jobs(): Op<Boolean> =
        when {
            kinds != null -> SegmentMatchJobs.kind inList kinds
            excluded.isEmpty() -> Op.TRUE
            else -> SegmentMatchJobs.kind notInList excluded
        }

    /** The id of this lane's runner [n] on [machine], at most [SegmentMatchJobs.CLAIMED_BY_LENGTH] characters. */
    fun runner(machine: String, n: Int): String {
        val suffix = "/$name/$n"
        return machine.take(SegmentMatchJobs.CLAIMED_BY_LENGTH - suffix.length) + suffix
    }

    companion object {
        /**
         * The kinds that may run beside any other: each only reads terrain tiles and writes one segment's or path's terrain columns,
         * conditioned on the line it sampled. A kind joins only with a test that runs it beside the others and finds the results of running
         * them in sequence (`SegmentJobClaimsTest`).
         */
        val INDEPENDENT = SegmentJobs.TERRAIN_KINDS

        /**
         * The lanes for [parallelism] jobs at once: one serial runner (every kind at 1, as before claims), and the rest for the
         * [INDEPENDENT] kinds.
         */
        fun of(parallelism: Int): List<SegmentLane> =
            if (parallelism <= 1) listOf(SegmentLane("serial", 1))
            else listOf(SegmentLane("serial", 1, excluded = INDEPENDENT), SegmentLane("terrain", parallelism - 1, kinds = INDEPENDENT))
    }
}

/**
 * How segment jobs are claimed, renewed and released (dev/segment-job-claims): a claim names the runner and a lease, a job is claimable
 * only while no live lease is held on it, re-enqueueing never touches the claim, and every release and renewal is conditioned on the runner
 * still holding it, so a runner whose lease was taken over changes nothing. Each runs in the caller's transaction.
 */
internal class SegmentClaims(val lease: Duration = LEASE) {
    /** Up to [limit] of [lane]'s jobs due at [now] with no live lease, oldest first. */
    fun due(lane: SegmentLane, now: Long, limit: Int): List<QueuedJob> =
        SegmentMatchJobs.selectAll()
            .where { (SegmentMatchJobs.enqueuedAt lessEq now) and unleased(now) and lane.jobs() }
            .orderBy(SegmentMatchJobs.enqueuedAt to SortOrder.ASC)
            .limit(limit)
            .map {
                QueuedJob(
                    it[SegmentMatchJobs.kind],
                    it[SegmentMatchJobs.subjectUri],
                    it[SegmentMatchJobs.enqueuedAt],
                    it[SegmentMatchJobs.attempts],
                    it[SegmentMatchJobs.firstFailedAt],
                )
            }

    /** Claims [job] for [runner] at [now], if it's still as read and no live lease is held on it; whether it did. */
    fun claim(job: QueuedJob, runner: String, now: Long): Boolean =
        SegmentMatchJobs.update({ of(job) and (SegmentMatchJobs.enqueuedAt eq job.enqueuedAt) and unleased(now) }) {
            it[claimedBy] = runner
            it[leaseUntil] = now + lease.inWholeMilliseconds
        } == 1

    /** Extends [runner]'s lease on [job] from [now]; false when it no longer holds it (dropped, or taken after its lease ran out). */
    fun renew(job: QueuedJob, runner: String, now: Long): Boolean =
        SegmentMatchJobs.update({ held(job, runner) }) { it[leaseUntil] = now + lease.inWholeMilliseconds } > 0

    /** Deletes [job] if [runner] holds it and it wasn't enqueued again meanwhile; how many rows went. */
    fun dequeue(job: QueuedJob, runner: String): Int = SegmentMatchJobs.deleteWhere { heldAsRead(job, runner) }

    /**
     * Makes [runner]'s failed attempt at [job] due again at [at], recording its attempt, [error] and [firstFailedAt], and clears the claim
     * in the same statement; how many rows it changed, none once [runner] no longer holds it or it was enqueued again meanwhile.
     */
    fun retry(job: QueuedJob, runner: String, at: Long, error: String, firstFailedAt: Long): Int =
        SegmentMatchJobs.update({ heldAsRead(job, runner) }) {
            it[attempts] = job.attempts + 1
            it[enqueuedAt] = at
            it[lastError] = error
            it[SegmentMatchJobs.firstFailedAt] = firstFailedAt
            it[claimedBy] = null
            it[leaseUntil] = null
        }

    /** Clears [runner]'s claim on [job], leaving it queued as it is: a job enqueued again during its run is due as enqueued. */
    fun release(job: QueuedJob, runner: String) {
        SegmentMatchJobs.update({ held(job, runner) }) {
            it[claimedBy] = null
            it[leaseUntil] = null
        }
    }

    /** [job]'s row, while [runner] holds it. */
    fun held(job: QueuedJob, runner: String): Op<Boolean> = of(job) and (SegmentMatchJobs.claimedBy eq runner)

    /** [job]'s row while [runner] holds it and it is still as read: not enqueued again since. */
    private fun heldAsRead(job: QueuedJob, runner: String): Op<Boolean> =
        held(job, runner) and (SegmentMatchJobs.enqueuedAt eq job.enqueuedAt)

    private fun of(job: QueuedJob): Op<Boolean> = queuedJob(job.kind, job.subject)

    private fun unleased(now: Long): Op<Boolean> = SegmentMatchJobs.leaseUntil.isNull() or (SegmentMatchJobs.leaseUntil less now)

    companion object {
        /** Jobs a runner holds a live lease on at [now]: running, or claimed by a runner that hasn't yet let go. */
        fun leased(now: Long): Op<Boolean> = SegmentMatchJobs.leaseUntil greaterEq now

        /** How long a claim lasts unless renewed (D4). */
        val LEASE = 5.minutes

        /** How often a runner renews its claim while a job runs. */
        val RENEW_EVERY = 1.minutes

        /** This machine, for runner ids: Fly's machine id, else the host name. */
        fun machine(flyMachineId: String?): String =
            flyMachineId ?: runCatching { InetAddress.getLocalHost().hostName }.getOrNull()?.takeIf { it.isNotBlank() } ?: "appview"
    }
}
