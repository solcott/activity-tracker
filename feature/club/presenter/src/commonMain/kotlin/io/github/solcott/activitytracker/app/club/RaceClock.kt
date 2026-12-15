package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay

/**
 * The time a race's band is read at (clubs/race-events): [clock]'s now, read again at each whole minute while the race has a boundary
 * ahead, and at the boundary itself, so "Live · 3 h 12 min left" counts down and the band turns from upcoming to live to results as the
 * window opens and closes, with nothing reloaded. Read once for an event that isn't a race, or one cancelled or over.
 */
@Composable
internal fun rememberRaceNow(clock: Clock, race: RaceView?): Instant {
    val now by
        produceState(clock.now(), race?.windowStart, race?.windowEnd, race?.state) {
            value = clock.now()
            if (race == null || race.state == RaceState.CANCELLED) return@produceState
            while (true) {
                val at = clock.now()
                val boundary = listOf(race.windowStart, race.windowEnd).filter { it > at }.minOrNull() ?: break
                val nextMinute = 1.minutes - (at.epochSeconds % SECONDS_PER_MINUTE).seconds - at.nanosecondsOfSecond.nanoseconds
                delay(minOf(boundary - at, nextMinute).coerceAtLeast(1.seconds))
                value = clock.now()
            }
        }
    return now
}

private const val SECONDS_PER_MINUTE = 60L
