package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.data.rivers.RiverFlow
import io.github.solcott.activitytracker.data.rivers.RiverVerdict
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One row of Trails & roads (segments/segment-browse): a trail or road with segments on it, or a segment group that lies on none. The map
 * draws, selects and hovers it by [key].
 */
@Immutable
sealed interface BrowseRow {
    /** What the row is selected, hovered and opened by: the path's URI, or the group's shown segment's. */
    val key: AtUri

    /** The level the row's line is drawn in and its swatch shows (segments/trail-ratings); null unrated. */
    val rating: TrailRating?

    /**
     * Whether the row is of [surface] (segments/segment-browse): a trail or road by its own surface, else by any of its segments'; a
     * segment group by any of its members'. Every row is when [surface] is null; a row of unknown surface is of none.
     */
    fun hasSurface(surface: SurfaceClass?): Boolean {
        val own = (this as? Path)?.let { SurfaceClass.of(it.path.trail) }
        val members =
            when (this) {
                is Path -> groups.flatMap { it.members }
                is Group -> group.members
            }
        return when {
            surface == null -> true
            own != null -> own == surface
            else -> members.any { SurfaceClass.of(it.trail) == surface }
        }
    }

    /**
     * A trail or road (segments/segment-paths), with the segment groups on it that this list knows of ([groups]: the area's, after the
     * sport filter; none for a name result), and the sport group the list is narrowed to ([sport]), if any. A whitewater section's row
     * carries what its flow reads now ([verdict]), which the presenter asks of `RiverFlow` with its clock (segments/segment-browse).
     */
    @Immutable
    data class Path(
        val path: PathView,
        val groups: ImmutableList<SegmentGroupRow> = persistentListOf(),
        val sport: String? = null,
        val verdict: RiverVerdict? = null,
    ) : BrowseRow {
        /** Whether it's a whitewater section, whose row says "Section", its class and today's flow. */
        val river: Boolean
            get() = path.kind == PathKind.RIVER

        override val key: AtUri
            get() = path.uri

        /** The path's level for the sport group the list is narrowed to, or its first known scale's with none. */
        override val rating: TrailRating?
            get() = TrailRating.of(path.trail, sport)

        /** Whether it's a road rather than a trail. */
        val road: Boolean
            get() = path.kind == PathKind.ROAD

        /** The sport groups the row names: with one chosen, that one; else the whole path's, as served. */
        internal val shownSports: List<String>
            get() = sport?.let(::listOf) ?: path.sports

        /** How many segment groups the row counts: with a sport chosen, the ones the list knows of there; else the path's, as served. */
        internal val shownGroupCount: Int
            get() = if (sport != null && groups.isNotEmpty()) groups.size else path.groupCount
    }

    /** A segment group on no path (segments/segment-groups), drawn and opened as its shown segment. */
    @Immutable
    data class Group(val group: SegmentGroupRow) : BrowseRow {
        override val key: AtUri
            get() = group.shown.uri

        override val rating: TrailRating?
            get() = group.rating
    }

    companion object {
        /**
         * [segments] as rows: one per path in [paths] that one of them lies on, holding the groups of its segments, then one per segment
         * group that lies on no known path, each segment group shown as its first member of [sport]. In the order each first appears.
         */
        fun of(segments: List<SegmentView>, paths: List<PathView>, sport: String?): List<BrowseRow> {
            val known = paths.associateBy { it.uri }
            val onPath = LinkedHashMap<AtUri, MutableList<SegmentView>>()
            val loose = mutableListOf<SegmentView>()
            for (segment in segments) {
                val on = segment.paths.filter { it in known }
                if (on.isEmpty()) loose += segment else on.forEach { onPath.getOrPut(it) { mutableListOf() } += segment }
            }
            return onPath.map { (uri, on) -> Path(known.getValue(uri), SegmentGroupRow.of(on, sport).toImmutableList(), sport) } +
                SegmentGroupRow.of(loose, sport).map(::Group)
        }
    }
}

/** [this] row with what a section's flow reads at [now] (segments/whitewater-sections); any other row as it is. */
fun BrowseRow.withVerdict(now: Instant): BrowseRow =
    if (this is BrowseRow.Path && river) copy(verdict = RiverFlow.of(path.river)?.verdict(now)) else this
