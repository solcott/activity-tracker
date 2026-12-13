package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.snow

/**
 * A sport chip of Trails & roads (segments/segment-browse): one `SegmentSportGroup`, or [SNOW] for every group on snow (resort,
 * backcountry, nordic and sled), which [SnowKind] narrows. All is no chip (null).
 */
enum class BrowseSport(
    /** The sport groups it browses, in [SegmentSportGroup.all] order. */
    val groups: List<String>,
) {
    RIDE(listOf(SegmentSportGroup.RIDE)),
    RUN(listOf(SegmentSportGroup.RUN)),
    HIKE(listOf(SegmentSportGroup.HIKE)),
    SNOW(SegmentSportGroup.snow),
    SNOWMOBILE(listOf(SegmentSportGroup.SNOWMOBILE)),
    PADDLE(listOf(SegmentSportGroup.PADDLE)),
    MOTOR(listOf(SegmentSportGroup.MOTOR));

    /** Which second row it shows: snow's kinds, nothing on water, snowmobile trails or circuits, else the surface. */
    val secondRow: BrowseSecondRow
        get() =
            when (this) {
                SNOW -> BrowseSecondRow.SNOW
                SNOWMOBILE,
                PADDLE,
                MOTOR -> BrowseSecondRow.NONE
                else -> BrowseSecondRow.SURFACE
            }
}

/** Where on snow [BrowseSport.SNOW] browses: resorts' runs, backcountry tours, nordic loops or sled runs; null for all four. */
enum class SnowKind(
    /** Its `SegmentSportGroup`. */
    val group: String,
) {
    RESORT(SegmentSportGroup.ALPINE),
    BACKCOUNTRY(SegmentSportGroup.SKI),
    NORDIC(SegmentSportGroup.NORDIC),
    SLED(SegmentSportGroup.SLED),
}

/** The row of choices under the sport chips: the surface, snow's kinds, or none. */
enum class BrowseSecondRow {
    SURFACE,
    SNOW,
    NONE,
}

/** A chip of Trails & roads' filter rows: its [label] and the [event] a tap sends. Its value null is the row's every-choice chip. */
@Immutable
sealed interface BrowseChip {
    val label: AppText
    val event: SegmentBrowseEvent

    /** A sport chip, or All. */
    @Immutable
    data class Sport(val sport: BrowseSport?) : BrowseChip {
        override val label: AppText
            get() = SegmentBrowseTexts.sportChip(sport)

        override val event: SegmentBrowseEvent
            get() = SegmentBrowseEvent.SportChanged(sport)
    }

    /** A kind of snow, or All. */
    @Immutable
    data class Snow(val snow: SnowKind?) : BrowseChip {
        override val label: AppText
            get() = SegmentBrowseTexts.snowChoice(snow)

        override val event: SegmentBrowseEvent
            get() = SegmentBrowseEvent.SnowChanged(snow)
    }

    /** A surface, or Any surface. */
    @Immutable
    data class Surface(val surface: SurfaceClass?) : BrowseChip {
        override val label: AppText
            get() = SegmentBrowseTexts.surfaceChoice(surface)

        override val event: SegmentBrowseEvent
            get() = SegmentBrowseEvent.SurfaceChanged(surface)
    }
}

/**
 * What Trails & roads is narrowed to: the [sport] chip (null for All), under [BrowseSport.SNOW] the [snow] kind, and under a sport with a
 * surface row the [surface]. Each change keeps only what the new choice still offers.
 */
@Immutable
data class BrowseFilter(val sport: BrowseSport? = null, val snow: SnowKind? = null, val surface: SurfaceClass? = null) {
    /** The `SegmentSportGroup`s browsed, in order; null for every group. */
    val groups: List<String>?
        get() = SegmentBrowseState.groupsOf(sport, snow)

    private val secondRow: BrowseSecondRow
        get() = sport?.secondRow ?: BrowseSecondRow.SURFACE

    /** [sport] chosen: leaving snow forgets its kind, and a sport without a surface row forgets the surface. */
    fun withSport(sport: BrowseSport?): BrowseFilter {
        val next = copy(sport = sport, snow = snow.takeIf { sport == BrowseSport.SNOW })
        return next.copy(surface = surface.takeIf { next.secondRow == BrowseSecondRow.SURFACE })
    }

    /** [snow] chosen; ignored outside snow. */
    fun withSnow(snow: SnowKind?): BrowseFilter = if (sport == BrowseSport.SNOW) copy(snow = snow) else this

    /** [surface] chosen; ignored under a sport without a surface row. */
    fun withSurface(surface: SurfaceClass?): BrowseFilter = if (secondRow == BrowseSecondRow.SURFACE) copy(surface = surface) else this
}
