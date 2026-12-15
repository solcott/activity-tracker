package io.github.solcott.activitytracker.app.browse

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenityRow
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.data.rivers.WhitewaterClass
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What leads a place's row and its pinned card: a trail-sign swatch for a line, or a dive site's ring (with the line arrow at a cave). */
@Immutable
sealed interface BrowseMark {
    /** A trail, road or segment group's line, in [rating]'s colours; unrated when null. */
    @Immutable data class Line(val rating: TrailRating?) : BrowseMark

    /** A dive site's ring, holding the line arrow when it is a cave or cavern ([overhead]; cave-dive-sites). */
    @Immutable data class Site(val overhead: Boolean = false) : BrowseMark

    /** A summit's peak glyph, or with [pass] a pass's saddle, white on a granite swatch (sites/summits). */
    @Immutable data class Summit(val pass: Boolean) : BrowseMark

    /** A crag's carabiner, or with [boulder] a boulder field's boulder, cream on a sandstone swatch (sites/crags). */
    @Immutable data class Crag(val boulder: Boolean) : BrowseMark

    /** A surf or swim spot's [glyph], light on a sea-glass swatch (sites/water-spots). */
    @Immutable data class Water(val glyph: SpotGlyph) : BrowseMark

    /** An indoor venue's lead facility [glyph], light on a steel swatch (sites/venues). */
    @Immutable data class Venue(val glyph: VenueGlyph) : BrowseMark

    /** An amenity's [glyph] in ink on a 26px neutral tile, never a sign's colours (places/amenities). */
    @Immutable data class Amenity(val glyph: AmenityGlyph) : BrowseMark

    /**
     * A graded rapid's class (1 to 6) in Roman numerals, bold in ink on the amenity's neutral tile where its glyph would be
     * (places/amenities); never a trail rating's colours.
     */
    @Immutable
    data class Rapid(val whitewaterClass: Int) : BrowseMark {
        /** The class as the tile writes it: "IV". */
        val numeral: String
            get() = WhitewaterClass.roman(whitewaterClass).orEmpty()
    }
}

/**
 * The card a map browse screen pins over its list while a row is selected (segments/segment-browse, sites/site-browse): its [mark] and
 * [name], a [line] saying what it is, up to three [figures] (value over label), and the filled action's [openLabel], which opens it as a
 * second tap on its row does. In its amenity form ([amenity], places/amenities) it pins an amenity tapped on the map: its row's lines and
 * source under the line and an outlined Directions ([openLabel]) opening [AmenityRow.directionsUrl], and no Open, since an amenity has no
 * page.
 */
@Immutable
data class BrowseSelection(
    val mark: BrowseMark,
    val name: AppText,
    val line: AppText,
    val figures: ImmutableList<LabeledText> = persistentListOf(),
    val openLabel: AppText,
    /** The amenity pinned, in the card's amenity form; null for a place's row. */
    val amenity: AmenityRow? = null,
) {
    /** Whether the card offers Directions: an amenity's, but not a rapid's (places/amenities). */
    val offersDirections: Boolean
        get() = amenity?.offersDirections == true

    /** Whether the card offers Open: a place's row, never an amenity. */
    val offersOpen: Boolean
        get() = amenity == null

    /** The amenity's glyph when the card is in its amenity form, for a native view that can't switch over a sealed type cheaply. */
    val amenityGlyph: AmenityGlyph?
        get() = (mark as? BrowseMark.Amenity)?.glyph

    /** A graded rapid's numeral ("IV") when the card pins one, for a native view, which draws it on the tile in the glyph's place. */
    val rapidNumeral: String?
        get() = (mark as? BrowseMark.Rapid)?.numeral

    /** [figures] as a list Swift reads, a copy so an empty one never reaches Swift as the library's shared instance. */
    val shownFigures: List<LabeledText>
        get() = figures.toList()

    /** The selection's [rating] when it is a line, for a native view that can't switch over a sealed type cheaply. */
    val rating: TrailRating?
        get() = (mark as? BrowseMark.Line)?.rating

    /** Whether the mark is a dive site's ring rather than a line. */
    val isSite: Boolean
        get() = mark is BrowseMark.Site

    /** Whether the mark is a cave's or cavern's ring, which holds the line arrow. */
    val isOverhead: Boolean
        get() = (mark as? BrowseMark.Site)?.overhead == true
}

/**
 * What ends a place row's muted line after its own text, in the line's colour: a glyph, by its drawable's name for the shared UI and its SF
 * Symbol's for the native one, and a word ("❄ Winter only", segments/segment-browse). The glyph is decorative: the [text] says it.
 */
@Immutable data class PlaceLineEnd(val icon: String, val sfSymbol: String, val text: AppText)

/** A figure's value and its unit apart, for a row's trailing stat ("0.12" over "km away"). */
@Immutable data class ValueParts(val value: AppText, val unit: AppText)
