package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.of
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Which sign heads a place page's sheet (ui/card-pages, DESIGN.md "Place sign"): park brown for a trail, asphalt with a centre line for a
 * paved one, navy with the diver-down flag for a dive site.
 */
enum class PlaceSignLook {
    Trail,
    Paved,
    Dive;

    companion object {
        /**
         * The look of a segment, trail or road by what it is underfoot: [Paved] when browse's surface filter classes [trail] as paved
         * ([SurfaceClass]), or for a [road] whose surface isn't known; [Trail] for every other, mixed and unknown included.
         */
        fun of(trail: TrailAttributes?, road: Boolean): PlaceSignLook =
            when (SurfaceClass.of(trail)) {
                SurfaceClass.PAVED -> Paved
                null -> if (road) Paved else Trail
                else -> Trail
            }
    }
}

/** A rating shape on a trail sign: a class so a list of them reaches Swift, which can't read a list of enums. */
@Immutable data class SignRating(val rating: TrailRating)

/** A figure on a sign: its [value] over its [label], and a muted [detail] under it ("88 m loss"). */
@Immutable data class SignFigure(val value: AppText, val label: AppText, val detail: AppText? = null)

/**
 * A place's sign (ui/card-pages): its [look], the muted [kicker] line ("Ride · Intermediate"), its [name], its [status] as a status badge,
 * the [ratings] shown as shapes on a trail sign (none on the others), up to four [figures] as Stat Blocks, and its [original] name's line
 * under the name when a community name replaced it ("originally Ridge Loop").
 */
@Immutable
data class PlaceSign(
    val look: PlaceSignLook,
    val kicker: AppText,
    val name: String,
    val status: StatusMark? = null,
    val ratings: ImmutableList<SignRating> = persistentListOf(),
    val figures: ImmutableList<SignFigure> = persistentListOf(),
    val original: AppText? = null,
) {
    /** Whether the sign leads with the diver-down flag. */
    val showsFlag: Boolean
        get() = look == PlaceSignLook.Dive

    /** Whether the rating tile shows: a trail sign with a rating. */
    val showsRatings: Boolean
        get() = look == PlaceSignLook.Trail && ratings.isNotEmpty()

    /** What the rating tile reads as: its ratings' levels joined ("Easy and Intermediate"); null with none. */
    val ratingsLabel: AppText?
        get() = AppText.joined(ratings.map { it.rating.label })

    /** Whether the sign draws the paved sign's centre line, between the name and the figures. */
    val showsCentreLine: Boolean
        get() = look == PlaceSignLook.Paved

    /** [ratings] as a plain list, a copy, for Swift. */
    val shownRatings: List<SignRating>
        get() = ratings.toList()

    /** [figures] as a plain list, a copy, for Swift. */
    val shownFigures: List<SignFigure>
        get() = figures.toList()

    companion object {
        /** The most figures a sign holds. */
        const val MAX_FIGURES = 4

        /**
         * A segment's or dive site's [status] as its badge: Proposed, Duplicate or Archived; null for an active place or one with no
         * status, whose status says nothing to the athlete (ui/card-pages).
         */
        fun statusMark(status: String?): StatusMark? {
            val label = PlaceTexts.status(status) ?: return null
            val kind =
                when (SegmentStatus.of(status)) {
                    SegmentStatus.PROPOSED -> StatusKind.Proposed
                    SegmentStatus.DUPLICATE -> StatusKind.Duplicate
                    else -> StatusKind.Archived
                }
            return StatusMark(label, kind)
        }
    }
}
