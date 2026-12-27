package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.lexicon.app.PersonalMark

/**
 * One pass of an athlete over a segment, as [PersonalMarks] compares it: its activity and when that started (epoch millis), its [offset]
 * into it, and its [timeMs] as boards rank it (whole seconds, or a ranked track's best lap to the tenth), null when it's faster than
 * plausible and so only counts as having been there.
 */
internal data class MarkedPass(
    val id: String,
    val segment: String,
    val activity: String,
    val startedAt: Long,
    val offset: Long,
    val eBike: Boolean,
    val timeMs: Long?,
)

/** A pass's [mark] (a [PersonalMark]) and, on a PR, its [gain]. */
internal data class PassMark(val mark: String, val gain: Gain? = null) {
    /** How much a PR took off the previous best, in milliseconds, and the earlier passes that [held] it. */
    data class Gain(val ms: Long, val held: List<String>)
}

/**
 * What each pass was to its athlete on its day (segments/personal-marks): judged against their passes on the same segment from activities
 * that started earlier, so a later one never changes it.
 */
internal object PersonalMarks {
    /** The marks of one athlete's [passes], by pass: at most one for each segment and activity. */
    fun of(passes: List<MarkedPass>): Map<String, PassMark> = passes.groupBy { it.segment }.values.flatMap(::onSegment).toMap()

    private fun onSegment(passes: List<MarkedPass>): List<Pair<String, PassMark>> {
        val activities = passes.groupBy { it.activity }.values.sortedWith(compareBy({ it.first().startedAt }, { it.first().activity }))
        // Regular and e-bike times are compared apart, but either is having been there.
        val earlier = mapOf(false to EarlierTimes(), true to EarlierTimes())
        return activities.mapIndexedNotNull { index, visit ->
            val fastest =
                visit.filter { it.timeMs != null }.minWithOrNull(compareBy({ it.timeMs }, { it.offset }, { it.id }))
                    ?: return@mapIndexedNotNull null
            val time = fastest.timeMs ?: return@mapIndexedNotNull null
            val times = earlier.getValue(fastest.eBike)
            val mark = if (index == 0) PassMark(PersonalMark.FIRST_TIME) else times.markOf(time)
            times.add(time, visit.filter { it.timeMs == time }.map { it.id })
            mark?.let { fastest.id to it }
        }
    }

    /** The fastest times of the activities walked so far, in order, and the passes that hold the best of them. */
    private class EarlierTimes {
        private val times = mutableListOf<Long>()
        private var holders = emptyList<String>()

        fun markOf(time: Long): PassMark? {
            val best = times.firstOrNull() ?: return null
            val asFast = countUpTo(time)
            return when {
                time < best -> PassMark(PersonalMark.PR, PassMark.Gain(best - time, holders))
                asFast == times.size -> null
                asFast == 1 -> PassMark(PersonalMark.SECOND_BEST)
                asFast == 2 -> PassMark(PersonalMark.THIRD_BEST)
                else -> null
            }
        }

        fun add(time: Long, passes: List<String>) {
            val best = times.firstOrNull()
            holders =
                when {
                    best == null || time < best -> passes
                    time == best -> holders + passes
                    else -> holders
                }
            times.add(countUpTo(time), time)
        }

        /** How many of [times] are [time] or faster. */
        private fun countUpTo(time: Long): Int = times.binarySearch { if (it <= time) -1 else 1 }.let { -it - 1 }
    }
}
