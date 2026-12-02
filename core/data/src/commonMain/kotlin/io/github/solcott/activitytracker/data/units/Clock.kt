package io.github.solcott.activitytracker.data.units

import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE

private const val MAX_CLOCK_PARTS = 3

/**
 * A length of time as `m:ss`, or `h:mm:ss` from an hour up: a duration, or a pace's time per unit. Never grouped: a duration is not a
 * quantity (ui/number-format).
 */
fun formatClock(seconds: Long): String {
    val h = seconds / SECONDS_PER_HOUR
    val m = (seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val s = seconds % SECONDS_PER_MINUTE
    val mm = m.toString().padStart(2, '0')
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:$mm:$ss" else "$m:$ss"
}

/**
 * Typed `h:mm:ss`, `m:ss` or whole seconds as seconds, the inverse of [formatClock]; null when it doesn't read as one. Every part after the
 * first is under 60. Without [strictParts] (a duration), each part is a whole number from zero that fits an `Int`: `1:5` is 65 s. With it
 * (a pace), each part after the first is two characters (`5:07`, not `5:7`), the first may be left blank before them (`:45`), and signs are
 * left for the caller's check of the total.
 */
@Suppress("ReturnCount") // Each way the text doesn't read as a time.
fun parseClock(text: String, strictParts: Boolean = false): Long? {
    val parts = text.trim().split(':')
    if (parts.size > MAX_CLOCK_PARTS) return null
    val numbers = parts.mapIndexed { index, part ->
        val number =
            when {
                !strictParts -> part.toIntOrNull()?.takeIf { it >= 0 }?.toLong()
                index == 0 -> (if (parts.size > 1) part.ifEmpty { "0" } else part).toLongOrNull()
                else -> part.takeIf { it.length == 2 }?.toLongOrNull()
            }
        number?.takeIf { index == 0 || it < SECONDS_PER_MINUTE } ?: return null
    }
    return numbers.fold(0L) { total, part -> total * SECONDS_PER_MINUTE + part }
}
