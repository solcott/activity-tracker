package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces

/**
 * What a trail is underfoot, as browse filters by it (segments/segment-browse): by the paved share of the length whose surface is known
 * ([TrailAttributes.surfaces]), at least [PAVED_MIN] percent paved, at most [UNPAVED_MAX], or mixed between.
 */
enum class SurfaceClass {
    PAVED,
    MIXED,
    UNPAVED;

    companion object {
        /** The least paved share, in percent, of a paved trail. */
        const val PAVED_MIN = 80

        /** The most paved share, in percent, of an unpaved trail. */
        const val UNPAVED_MAX = 20

        /** [trail]'s class; null when its surface isn't known. */
        fun of(trail: TrailAttributes?): SurfaceClass? {
            val surfaces = trail?.surfaces.orEmpty()
            val known = surfaces.sumOf { it.percent }
            // Shares are of the known length but may sum under 100 (rounding, dropped small shares): judge by their own total.
            val paved = if (known > 0) surfaces.filter { it.surface == TrailSurfaces.PAVED }.sumOf { it.percent } * PERCENT / known else 0
            return when {
                known <= 0 -> null
                paved >= PAVED_MIN -> PAVED
                paved <= UNPAVED_MAX -> UNPAVED
                else -> MIXED
            }
        }

        private const val PERCENT = 100
    }
}
