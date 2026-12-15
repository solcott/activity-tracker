package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.of
import kotlin.math.roundToLong
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Which sign heads a place page's sheet (ui/card-pages, DESIGN.md "Place sign"): park brown for a trail, asphalt with a centre line for a
 * paved one, navy with the diver-down flag for a dive site, granite with the elevation tile for a summit (its peak glyph) or a pass (its
 * saddle glyph), sandstone with the grade tile for a crag (sites/crags), or sea glass with the glyph tile for a surf or swim spot
 * (sites/water-spots), steel with the roof tile and facility chips for an indoor venue (sites/venues), and for a lap track tartan, asphalt
 * with a kerb band, or a trail's or paved sign, each with the lap tile (segments/lap-tracks).
 */
enum class PlaceSignLook {
    Trail,
    Paved,
    Dive,
    Summit,
    Pass,
    Crag,
    Water,
    /** An indoor venue's steel with faint horizontal lines, the roof tile and the facility chips (sites/venues). */
    Venue,
    /** A running track's terracotta tartan, white lane lines in the centre line's row (segments/lap-tracks). */
    Tartan,
    /** A paved velodrome's or circuit's asphalt with a red-and-white kerb band in the centre line's row (segments/lap-tracks). */
    Kerb,

    /**
     * A whitewater section's water sign: [Water]'s sea glass with long current lines across it in place of swell arcs, and the class tile
     * (segments/path-page).
     */
    River;

    companion object {
        /**
         * The look of a segment, trail or road by what it is underfoot: [River] for a whitewater section ([river]), [Paved] when browse's
         * surface filter classes [trail] as paved ([SurfaceClass]), or for a [road] whose surface isn't known; [Trail] for every other,
         * mixed and unknown included.
         */
        fun of(trail: TrailAttributes?, road: Boolean, river: Boolean = false): PlaceSignLook =
            if (river) River
            else
                when (SurfaceClass.of(trail)) {
                    SurfaceClass.PAVED -> Paved
                    null -> if (road) Paved else Trail
                    else -> Trail
                }
    }
}

/** A rating shape on a trail sign: a class so a list of them reaches Swift, which can't read a list of enums. */
@Immutable data class SignRating(val rating: TrailRating)

/**
 * A summit's or pass's elevation on its sign's tile (sites/summits): the figure in the athlete's units ("3,582") over its unit ("m"), and
 * the whole as one phrase for a screen reader ("Elevation 3,582 m").
 */
@Immutable
data class SignElevation(val value: AppText, val unit: AppText, val spoken: AppText) {
    companion object {
        /** [meters] in [units]. */
        fun of(meters: Int, units: UnitSystem): SignElevation {
            val value = AppText.whole(UnitConversions.toElevationUnit(meters.toDouble(), units).roundToLong())
            val unit = AppText.named(if (units == UnitSystem.Imperial) "unit_symbol_ft" else "unit_symbol_m")
            return SignElevation(value, unit, AppText.named("place_sign_elevation", StatText.elevation(meters.toDouble(), units)))
        }
    }
}

/**
 * The overhead band at the foot of a cave or cavern dive site's sign (sites/site-records, DESIGN.md "Place sign"): the warning triangle,
 * its [title] ("Overhead environment") over the type's [line], read by a screen reader as the one phrase [spoken]. It is part of the sign,
 * which heads the sheet at every height, so it can't be scrolled or collapsed away.
 */
@Immutable
data class PlaceSignWarning(val title: AppText, val line: AppText) {
    /** The band as one phrase: "Overhead environment. Cave training required. Without it, stay at the entrance." */
    val spoken: AppText
        get() = AppText.named("place_sign_warning_spoken", title, line)
}

/** A figure on a sign: its [value] over its [label], and a muted [detail] under it ("88 m loss"). */
@Immutable data class SignFigure(val value: AppText, val label: AppText, val detail: AppText? = null)

/**
 * A place's sign (ui/card-pages): its [look], the muted [kicker] line ("Ride · Intermediate"), its [name], its [status] as a status badge,
 * the [ratings] shown as shapes on a trail sign (none on the others), up to four [figures] as Stat Blocks, its [original] name's line under
 * the name when a community name replaced it ("originally Ridge Loop"), and a summit's or pass's [elevation] on its tile (the tile shows
 * its glyph alone when the elevation isn't known), and the overhead [warning] band at a cave or cavern dive site's foot. A crag's sign
 * holds its [grades] on the tile and its area as a muted [subtitle] under the name (sites/crags); a water spot's tile holds its [spot]
 * glyph and word (sites/water-spots), and a lap track's tile its [lap] under the lap oval (segments/lap-tracks). A venue's tile is the roof
 * over "Venue", and its [chips] name its facilities (sites/venues).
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
    val elevation: SignElevation? = null,
    val warning: PlaceSignWarning? = null,
    val grades: SignGrades? = null,
    val subtitle: AppText? = null,
    val spot: SignSpot? = null,
    val lap: SignLap? = null,
    /** An indoor venue's facility chips under its name (sites/venues), wrapping; empty on every other sign. */
    val chips: ImmutableList<SignChip> = persistentListOf(),
    /** A whitewater section's class on its tile (segments/path-page); null without one, when the tile holds the river glyph alone. */
    val riverClass: SignClass? = null,
) {
    /** Whether the sign leads with a section's class tile: its class over its hardest rapid's, or the river glyph alone. */
    val showsRiverTile: Boolean
        get() = look == PlaceSignLook.River

    /** Whether the board carries a section's long current lines rather than a spot's swell arcs. */
    val showsCurrentLines: Boolean
        get() = look == PlaceSignLook.River

    /** Whether the sign leads with a venue's roof tile ("Venue"). */
    val showsRoof: Boolean
        get() = look == PlaceSignLook.Venue

    /** [chips] as a plain list, a copy, for Swift. */
    val shownChips: List<SignChip>
        get() = chips.toList()

    /** Whether the sign leads with a lap track's tile: the lap oval over its [lap]. */
    val showsLap: Boolean
        get() = lap != null

    /** Whether the sign draws a running track's lane lines in the centre line's row. */
    val showsLaneLines: Boolean
        get() = look == PlaceSignLook.Tartan

    /** Whether the sign draws a velodrome's or circuit's red-and-white kerb band in the centre line's row. */
    val showsKerb: Boolean
        get() = look == PlaceSignLook.Kerb

    /** Whether the sign leads with a water spot's glyph tile ([spot]). */
    val showsSpot: Boolean
        get() = look == PlaceSignLook.Water

    /** Whether the sign leads with the grade tile: a crag's. */
    val showsGrades: Boolean
        get() = look == PlaceSignLook.Crag

    /** Whether the sign leads with the elevation tile: a summit's or a pass's. */
    val showsTile: Boolean
        get() = look == PlaceSignLook.Summit || look == PlaceSignLook.Pass

    /** Whether the tile's glyph is the pass's saddle rather than the summit's peak. */
    val showsSaddle: Boolean
        get() = look == PlaceSignLook.Pass

    /** Whether the sign leads with the diver-down flag. */
    val showsFlag: Boolean
        get() = look == PlaceSignLook.Dive

    /** Whether the rating tile shows: a trail sign with a rating and no lap tile. */
    val showsRatings: Boolean
        get() = look == PlaceSignLook.Trail && ratings.isNotEmpty() && lap == null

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
        /** A crag's Closed in the status slot while an official or steward closure applies (sites/crags). */
        val closedMark: StatusMark
            get() = StatusMark.trail(closed = true)

        /** A water spot's Advisory in the status slot while an agency advisory applies (sites/water-spots). */
        val advisoryMark: StatusMark
            get() = StatusMark(AppText.named("spot_status_advisory"), StatusKind.Advisory)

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
