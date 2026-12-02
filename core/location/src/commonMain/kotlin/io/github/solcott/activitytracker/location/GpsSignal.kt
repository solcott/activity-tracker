package io.github.solcott.activitytracker.location

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * How good the phone's position is, as the recording screen shows it (record/record-screen-layout, GPS status): derived from the last fix
 * the tracker gave, accurate or not, its age and its accuracy. Every threshold is here, beside the recorder that drops fixes rougher than
 * [RecordingState.MAX_ACCURACY_M].
 */
enum class GpsSignal {
    /** No fix yet since the screen opened. */
    Searching,

    /** A fix too old or too rough to trust for long: recording still takes it if it's within [RecordingState.MAX_ACCURACY_M]. */
    Weak,

    /** A recent fix within [GOOD_ACCURACY_M]. */
    Good,

    /** There was a fix, but none for [LOST_AFTER]: time is still recorded, distance waits for the next one. */
    Lost;

    /** Whether Start waits: nothing to start a route from yet. */
    val searching: Boolean
        get() = this == Searching

    companion object {
        /** Within this, a fix is good enough to show as Good. */
        const val GOOD_ACCURACY_M = 20.0

        /** A fix older than this is Weak, however accurate. */
        val WEAK_AFTER: Duration = 5.seconds

        /** No fix for this long is Lost. */
        val LOST_AFTER: Duration = 15.seconds

        /** The signal at [now] given the [last] fix, or Searching when there has been none. */
        fun of(last: LocationSample?, now: Instant): GpsSignal {
            last ?: return Searching
            val age = now - last.time
            val accuracy = last.accuracy ?: 0.0
            return when {
                age > LOST_AFTER -> Lost
                age > WEAK_AFTER || accuracy > GOOD_ACCURACY_M -> Weak
                else -> Good
            }
        }
    }
}
