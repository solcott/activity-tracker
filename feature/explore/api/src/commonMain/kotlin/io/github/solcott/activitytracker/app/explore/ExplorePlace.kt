package io.github.solcott.activitytracker.app.explore

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.segment.SnowKind
import io.github.solcott.activitytracker.app.segment.SurfaceClass
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A kind of place Explore narrows to (places/explore); All is no kind (null). */
enum class ExploreKind(
    /** The `SiteKind`s it covers; none for trails and roads, which aren't sites. */
    val siteKinds: List<String>,
) {
    TRAILS(emptyList()),
    DIVE_SITES(listOf(SiteKind.DIVE)),
    CRAGS(listOf(SiteKind.CRAG)),
    SUMMITS(listOf(SiteKind.SUMMIT, SiteKind.PASS)),
    WATER(listOf(SiteKind.SURF, SiteKind.SWIM)),
    VENUES(listOf(SiteKind.VENUE)),
}

/** A place Explore lists and draws, selected, hovered and opened by its [key]. */
@Immutable
sealed interface ExplorePlace {
    val key: AtUri

    /** A trail, a road, or a segment group on neither (segments/segment-browse). */
    @Immutable
    data class Trail(val row: BrowseRow) : ExplorePlace {
        override val key: AtUri
            get() = row.key
    }

    /** A site of any kind (sites/site-kinds). */
    @Immutable
    data class Site(val site: SiteView) : ExplorePlace {
        override val key: AtUri
            get() = site.uri
    }
}

/** A place and how far it comes to the map's centre, in metres; null for a place found by name, whose row doesn't say. */
@Immutable data class FoundPlace(val place: ExplorePlace, val metersAway: Int?)

/** A choice of one of Explore's filters: its [label] and the [event] a tap sends. Its value null is the filter's every-choice one. */
@Immutable
sealed interface ExploreChip {
    val label: AppText
    val event: ExploreEvent

    /** A kind of place, or All. */
    @Immutable
    data class Kind(val kind: ExploreKind?) : ExploreChip {
        override val label: AppText
            get() = ExploreTexts.kind(kind)

        override val event: ExploreEvent
            get() = ExploreEvent.KindChanged(kind)
    }

    /** A sport, or All. */
    @Immutable
    data class Sport(val sport: BrowseSport?) : ExploreChip {
        override val label: AppText
            get() = SegmentBrowseTexts.sportChip(sport)

        override val event: ExploreEvent
            get() = ExploreEvent.SportChanged(sport)
    }

    /** A kind of snow, or All snow. */
    @Immutable
    data class Snow(val snow: SnowKind?) : ExploreChip {
        override val label: AppText
            get() = SegmentBrowseTexts.snowChoice(snow)

        override val event: ExploreEvent
            get() = ExploreEvent.SnowChanged(snow)
    }

    /** A surface, or Any surface. */
    @Immutable
    data class Surface(val surface: SurfaceClass?) : ExploreChip {
        override val label: AppText
            get() = SegmentBrowseTexts.surfaceChoice(surface)

        override val event: ExploreEvent
            get() = ExploreEvent.SurfaceChanged(surface)
    }

    companion object {
        internal val kinds: ImmutableList<Kind> = (listOf(null) + ExploreKind.entries).map(::Kind).toImmutableList()
        internal val sports: ImmutableList<ExploreChip> = (listOf(null) + BrowseSport.entries).map(::Sport).toImmutableList()
        internal val snow: ImmutableList<ExploreChip> = (listOf(null) + SnowKind.entries).map(::Snow).toImmutableList()
        internal val surfaces: ImmutableList<ExploreChip> = (listOf(null) + SurfaceClass.entries).map(::Surface).toImmutableList()
    }
}

/** A filter chip that opens a menu: its [label] ("Sport", "Ride"), what a screen reader says ("Sport: Ride"), and its [choices]. */
@Immutable
data class ExploreMenu(
    val label: AppText,
    val spoken: AppText,
    /** Whether it narrows the list, drawn filled. */
    val narrows: Boolean,
    val choices: ImmutableList<ExploreChip>,
) {
    /** [choices] as a list Swift reads. */
    val shownChoices: List<ExploreChip>
        get() = choices.toList()
}
