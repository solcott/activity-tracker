package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import kotlinx.collections.immutable.toImmutableList

/**
 * Whether the viewer wasn't served this activity's pace or speed (feed/detail-visibility): it covered a distance and gives no average
 * speed, which every save that has a distance and a time writes. The page then works none out from the distance and time it does show.
 */
internal val ActivityRecord.withholdsPace: Boolean
    get() = avgSpeed == null && (distance ?: 0) > 0

/** These charts with no pace or speed on their laps or legs, which are otherwise worked out from each one's distance and time. */
internal fun ActivityCharts.withoutPace(): ActivityCharts =
    copy(
        laps = laps.map { it.copy(speed = null) }.toImmutableList(),
        legs = legs.map { it.copy(paced = false) }.toImmutableList(),
    )

/** These charts with no speed at all: no line, and none on their laps or legs. */
internal fun ActivityCharts.withoutSpeed(): ActivityCharts =
    withoutPace().copy(lines = lines.filter { it.kind != StreamKind.Speed }.toImmutableList())
