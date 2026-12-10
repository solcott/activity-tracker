package io.github.solcott.activitytracker.segmentimporter

import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * How far a long command has got, on its own logger ([NAME]) so a run of hours can be estimated: at INFO each step's start and finish with
 * how long it took, and while a counted step runs a line every [INFO_EVERY] with how many of its items are done, their rate and the time
 * left at that rate. `SEGMENT_IMPORTER_LOG` sets the logger's level (`logback.xml`): `debug` logs counted steps every [DEBUG_EVERY] and the
 * detail lines steps pass to [detail]; `warn` turns progress off. Progress goes to stderr, so a command's summary lines stay on stdout.
 */
internal object ImportProgress {
    const val NAME = "segmentimporter.progress"
    val INFO_EVERY = 30.seconds
    val DEBUG_EVERY = 5.seconds

    private val log: Logger = LoggerFactory.getLogger(NAME)

    /** Runs [block], logging when step [name] starts and how long it took. */
    inline fun <T> step(name: String, block: () -> T): T {
        val started = System.nanoTime()
        info("$name...")
        return block().also { info("$name took ${(System.nanoTime() - started).nanoseconds.rounded()}") }
    }

    /** A counter for step [name] over [total] items, logging as [Progress] does; call [Progress.finish] when the step is done. */
    fun counter(name: String, total: Int): Progress =
        Progress(name, total, every = if (log.isDebugEnabled) DEBUG_EVERY else INFO_EVERY, log = ::info)

    fun info(message: String) = log.info(message)

    /** Logs [message] only when debug logging is on; [message] is built only then. */
    fun detail(message: () -> String) {
        if (log.isDebugEnabled) log.debug(message())
    }
}

/**
 * Counts the items step [name] has done out of [total], logging through [log] at most once every [every]: the count, the share, the rate
 * and the time left at the rate so far. [finish] logs the total and how long it took. [now] is a nanosecond clock.
 */
internal class Progress(
    private val name: String,
    private val total: Int,
    private val every: Duration,
    private val log: (String) -> Unit,
    private val now: () -> Long = System::nanoTime,
) {
    private val started = now()
    private var lastLogged = started
    private var done = 0

    init {
        log("$name: $total to do")
    }

    /** Counts [items] more done, logging if [every] has passed since the last line. */
    fun advance(items: Int = 1) {
        done += items
        val at = now()
        if ((at - lastLogged).nanoseconds < every) return
        lastLogged = at
        val elapsed = (at - started).nanoseconds
        val left = if (done == 0) "" else ", about ${(elapsed * ((total - done).coerceAtLeast(0).toDouble() / done)).rounded()} left"
        val rate = done / elapsed.inWholeMilliseconds.coerceAtLeast(1).div(MS_PER_S)
        log("$name: $done of $total (${percent(done)}), ${rate.toLong()}/s, ${elapsed.rounded()} so far$left")
    }

    /** Logs that the step finished, with how many it did and how long it took. */
    fun finish() = log("$name: $done of $total done in ${(now() - started).nanoseconds.rounded()}")

    private fun percent(n: Int): String = if (total == 0) "100%" else "${n * PERCENT / total}%"

    private companion object {
        const val MS_PER_S = 1000.0
        const val PERCENT = 100L
    }
}

/** This duration to the whole second, so progress lines read `1h 2m 3s` and not nanoseconds. */
internal fun Duration.rounded(): Duration = inWholeSeconds.seconds

/** [transform] of each item, counted as step [name] ([ImportProgress.counter]). */
internal inline fun <T, R> List<T>.mapCounted(name: String, transform: (T) -> R): List<R> {
    val progress = ImportProgress.counter(name, size)
    return map { item -> transform(item).also { progress.advance() } }.also { progress.finish() }
}
