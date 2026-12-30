package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.activityfile.readGpxTrack
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.time.Duration

/**
 * A full track as it's stored: on the clock its device had, which a corrected start never rewrites (feed/time-correction). Its points'
 * times can be compared with an activity's start only once put on that activity's clock ([on]), so nothing reads them without saying whose.
 */
class RecordedTrack(private val points: List<LocationSample>) {
    val size: Int
        get() = points.size

    /** The points on [record]'s clock, at the same moments within it as its charts, however far its start was moved. */
    fun on(record: ActivityRecord): List<LocationSample> = points.shifted(record.startShift)

    /** Where the track went, for what never compares its times with a start: only the time between two points means anything. */
    fun path(): List<LocationSample> = points

    companion object {
        /** The track the stored [gpx] holds. */
        fun of(gpx: ByteArray) = RecordedTrack(readGpxTrack(gpx))

        /** [route], on [record]'s clock, as it's to be stored. */
        fun stored(route: List<LocationSample>, record: ActivityRecord): List<LocationSample> = route.shifted(-record.startShift)

        private fun List<LocationSample>.shifted(by: Duration) = if (by == Duration.ZERO) this else map { it.copy(time = it.time + by) }
    }
}
