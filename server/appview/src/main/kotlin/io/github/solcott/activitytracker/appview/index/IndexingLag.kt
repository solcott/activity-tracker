package io.github.solcott.activitytracker.appview.index

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * How far [JetstreamConsumer] is behind the stream, so a backlog (a bulk import's records, a rewind) can be estimated from the log: while
 * the last event indexed is more than [BEHIND] older than now, a line every [INFO_EVERY] with the events indexed since the last line, their
 * rate, how far behind it is and about how long catching up will take at the rate the lag is shrinking; one line when it has caught up
 * again. Quiet while it keeps up. On its own logger ([NAME]), whose level `APPVIEW_PROGRESS_LOG` sets (`logback.xml`): `debug` logs every
 * [DEBUG_EVERY] whether behind or not, with the busiest collections since the last line; `warn` turns it off. Collection names only, never
 * a DID or URI.
 */
class IndexingLag(
    private val clock: Clock = Clock.System,
    /** Whether debug lines are wanted: they log every [DEBUG_EVERY] and name the busiest collections. */
    private val debug: Boolean = logger.isDebugEnabled,
    private val info: (String) -> Unit = logger::info,
    private val debugLine: (String) -> Unit = logger::debug,
) {
    private val every = if (debug) DEBUG_EVERY else INFO_EVERY
    private var lastLoggedMs = clock.now().toEpochMilliseconds()
    private var lagAtLastLineUs: Long? = null
    private var events = 0
    private var behind = false
    private val collections = mutableMapOf<String, Int>()

    /** Counts an event of [collection] (null for non-commits) whose stream time is [eventUs], logging if a line is due. */
    fun indexed(eventUs: Long, collection: String?) {
        events++
        if (debug && collection != null) collections.merge(collection, 1, Int::plus)
        val nowMs = clock.now().toEpochMilliseconds()
        val sinceMs = nowMs - lastLoggedMs
        if (sinceMs < every.inWholeMilliseconds) return
        val lag = (nowMs * US_PER_MS - eventUs).coerceAtLeast(0).microseconds
        val wasBehind = behind
        behind = lag > BEHIND
        when {
            behind -> info(behindLine(lag, sinceMs))
            wasBehind -> info("Jetstream: caught up, $events events in the last ${sinceMs.milliseconds.rounded()}")
            debug -> debugLine("Jetstream: keeping up, ${lag.rounded()} behind, $events events${busiest()}")
        }
        lastLoggedMs = nowMs
        lagAtLastLineUs = lag.inWholeMicroseconds
        events = 0
        collections.clear()
    }

    private fun behindLine(lag: Duration, sinceMs: Long): String {
        val rate = events * MS_PER_S / sinceMs.coerceAtLeast(1)
        // The lag shrinks by how much more stream time was indexed than wall time passed.
        val shrunkUs = lagAtLastLineUs?.let { it - lag.inWholeMicroseconds }
        val eta =
            when {
                shrunkUs == null -> ""
                shrunkUs <= 0 -> ", not catching up"
                else -> ", about ${(sinceMs.milliseconds * (lag.inWholeMicroseconds.toDouble() / shrunkUs)).rounded()} to catch up"
            }
        return "Jetstream: ${lag.rounded()} behind, $events events in the last ${sinceMs.milliseconds.rounded()} (${rate.toLong()}/s)$eta" +
            busiest()
    }

    private fun busiest(): String =
        if (collections.isEmpty()) ""
        else
            collections.entries
                .sortedByDescending { it.value }
                .take(BUSIEST)
                .joinToString(prefix = "; busiest: ") { "${it.key.substringAfterLast('.')} ${it.value}" }

    companion object {
        const val NAME = "appview.progress"
        private val logger: Logger = LoggerFactory.getLogger(NAME)
        val INFO_EVERY = 1.minutes
        val DEBUG_EVERY = 10.seconds

        /** How far behind the stream counts as a backlog worth a line. */
        val BEHIND = 1.minutes
        private const val US_PER_MS = 1000L
        private const val MS_PER_S = 1000.0
        private const val BUSIEST = 3
    }
}

private fun Duration.rounded(): Duration = inWholeSeconds.seconds
