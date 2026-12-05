package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay

/**
 * The time now from [clock], read again [every] interval while [ticking], so what ages on screen (a recording's elapsed time, a reading
 * that stops coming) moves on between other changes. Read once when [ticking] turns off.
 */
@Composable
fun rememberTickingNow(clock: Clock, ticking: Boolean = true, every: Duration = 1.seconds): Instant {
    val now by
        produceState(clock.now(), ticking, every) {
            value = clock.now()
            while (ticking) {
                delay(every)
                value = clock.now()
            }
        }
    return now
}
