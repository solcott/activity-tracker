package io.github.solcott.activitytracker.appview.ops

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield
import org.slf4j.Logger

/**
 * Runs [block] as one step of a worker: a failure is reported to this worker and logged with [what] (a capitalised phrase such as "Checking
 * due handles"), never thrown, so the worker carries on. Cancellation propagates. Returns the block's result, or null when it failed.
 */
suspend fun <T : Any> WorkerHandle.attempt(log: Logger, what: String, block: suspend () -> T): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        failure(e)
        log.warn("{} failed; retrying: {}", what, e.message)
        null
    }

/**
 * The steps of a worker whose rounds have several: each step [invoke]d is [attempt]ed, so a failing one is logged with its phrase and
 * reported, never thrown, and the round goes on; a [round] in which no step failed is reported as a success. Steps outside a round (one-off
 * backfills on start) are attempted the same way and don't count against the first round.
 */
class RoundGuard(private val worker: WorkerHandle, private val log: Logger) {
    private var failed = false

    suspend operator fun invoke(what: String, block: suspend () -> Unit) {
        if (worker.attempt(log, what, block) == null) failed = true
    }

    suspend fun round(block: suspend () -> Unit) {
        failed = false
        block()
        if (!failed) worker.success()
    }
}

/**
 * Runs [round] until cancelled, [attempt]ing each and reporting it to this worker as a success when it didn't fail, then [pause]s before
 * the next one (a fixed delay, or a wait for a wakeup with a timeout).
 */
suspend fun WorkerHandle.everyRound(log: Logger, what: String, pause: suspend () -> Unit, round: suspend () -> Unit): Nothing {
    while (true) {
        if (attempt(log, what, round) != null) success()
        pause()
    }
}

/**
 * Runs [batch] until it handles fewer than [size] items, yielding between batches, and returns how many it handled in all: a backlog worked
 * through a batch per transaction. A [size] of 1 runs until a batch handles none, for work whose batches may come short before the end.
 */
suspend fun drainBatches(size: Int, batch: suspend () -> Int): Int {
    var total = 0
    while (true) {
        val handled = batch()
        total += handled
        if (handled < size) return total
        yield()
    }
}

/**
 * Runs [connect] until cancelled, connecting again whenever it ends: right after a connection that ended cleanly ([INITIAL_BACKOFF]), else
 * after a pause doubling with each failure up to [maxBackoff]. Each failure is reported to this worker and passed to [onFailure] with the
 * pause before the next try, for logging. Cancellation propagates.
 */
suspend fun WorkerHandle.reconnecting(
    maxBackoff: Duration,
    onFailure: (Throwable, Duration) -> Unit,
    connect: suspend () -> Unit,
): Nothing {
    var backoff = INITIAL_BACKOFF
    while (true) {
        try {
            connect()
            backoff = INITIAL_BACKOFF
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            failure(e)
            onFailure(e, backoff)
        }
        delay(backoff)
        backoff = (backoff * 2).coerceAtMost(maxBackoff)
    }
}

private val INITIAL_BACKOFF = 1.seconds

/**
 * A pause that doubles from [base]: [base] times 2 to the power of [doublings], which stops growing past [maxDoublings] (and counts from
 * none below zero), at most [max]. For backoff after failures in a row: callers pass how many doublings their count calls for.
 */
internal fun doublingPause(base: Duration, doublings: Int, maxDoublings: Int, max: Duration = Duration.INFINITE): Duration =
    minOf(base * (1L shl doublings.coerceIn(0, maxDoublings)).toDouble(), max)
