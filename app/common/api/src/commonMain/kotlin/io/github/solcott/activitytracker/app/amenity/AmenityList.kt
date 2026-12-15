package io.github.solcott.activitytracker.app.amenity

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.rivers.WhitewaterClass
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * An amenity kind's glyph (places/amenities): the shared UI's drawable by [drawable] and the native UI's SF Symbol by [sfSymbol], drawn in
 * ink on a neutral tile in a row and on a surface disc on a map, never in a sign's colours. A kind no SF Symbol says (a put-in or take-out,
 * which the system's arrows to a line read as download and upload; a portage, which its walking figure reads as a hike; a rapid) has no
 * [sfSymbol], and the native UI draws the shared [drawable] too ([nativeDrawable]).
 */
enum class AmenityGlyph(val kind: String, val drawable: String, val sfSymbol: String?) {
    Trailhead(AmenityKind.TRAILHEAD, "ic_amenity_trailhead", "figure.hiking"),
    Parking(AmenityKind.PARKING, "ic_amenity_parking", "parkingsign"),
    DrinkingWater(AmenityKind.DRINKING_WATER, "ic_amenity_water", "drop.fill"),
    Toilets(AmenityKind.TOILETS, "ic_amenity_toilets", "toilet.fill"),
    Shelter(AmenityKind.SHELTER, "ic_amenity_shelter", "tent.fill"),
    Hut(AmenityKind.HUT, "ic_amenity_hut", "house.lodge.fill"),
    Viewpoint(AmenityKind.VIEWPOINT, "ic_amenity_viewpoint", "binoculars.fill"),
    Waterfall(AmenityKind.WATERFALL, "ic_amenity_waterfall", "water.waves"),
    BikeRepair(AmenityKind.BIKE_REPAIR, "ic_amenity_bike_repair", "wrench.adjustable.fill"),
    Slipway(AmenityKind.SLIPWAY, "ic_amenity_slipway", "sailboat.fill"),
    DiveCentre(AmenityKind.DIVE_CENTRE, "ic_amenity_dive_centre", "figure.open.water.swim"),
    PutIn(AmenityKind.PUT_IN, "ic_amenity_put_in", null),
    Egress(AmenityKind.EGRESS, "ic_amenity_take_out", null),
    PutInEgress(AmenityKind.PUT_IN_EGRESS, "ic_amenity_put_in_take_out", null),
    Portage(AmenityKind.PORTAGE, "ic_amenity_portage", null),
    /** A rapid without a class; one with a class leads with its numeral instead ([AmenityRow.mark]). */
    Rapid(AmenityKind.RAPID, "ic_amenity_rapid", null);

    /** The shared drawable the native UI draws in place of an SF Symbol: [drawable] for a glyph with no [sfSymbol], else null. */
    val nativeDrawable: String?
        get() = if (sfSymbol == null) drawable else null

    companion object {
        /** The glyph of [kind] (an `AmenityKind` value), or null for one this build doesn't know. */
        fun of(kind: String): AmenityGlyph? = entries.firstOrNull { it.kind == kind }
    }
}

/** Which card a page's amenities make (places/amenities): its title. */
enum class AmenityCard {
    /** A path's or segment's amenities, in order along it. */
    AlongTheWay,

    /** A dive site's dive centres, slipways and parking, nearest first. */
    DiveCentresNearby,

    /** A summit's, pass's or crag's trailheads, parking, water, toilets, shelters and huts, nearest first. */
    Nearby,

    /** A whitewater section's or river segment's rapids, in order down the river (segments/path-page). */
    Rapids,
}

/**
 * One key and value line of an open amenity row ("Water" over "Untreated, treat before drinking", "Hours" over "Mo-Fr 08:00-18:00"), and
 * the link it opens when tapped ([link]: a website, or a phone number as a `tel:` URL); null when it opens nothing.
 */
@Immutable data class AmenityDetailLine(val label: AppText, val value: AppText, val link: String? = null)

/**
 * An amenity as a place row (places/amenities' "Amenity rows read the same everywhere"): its [glyph] on a neutral tile (a graded rapid's
 * class numeral in its place, [mark]), its [title] (its name, else its kind's word), a muted [line] (the kind's word when named, and its
 * details; null when there's nothing to say), and one trailing figure: [value] ("3.2" over "mi in", "6.2" over "mi away") or [end] (Start
 * or End within 150 m of a line's end); neither in a map's box. Open, it shows [details], OpenStreetMap's description ([about]), its
 * [source] and Directions to [directionsUrl] (none for a rapid, [offersDirections]). [spoken] reads the closed row as one phrase.
 */
@Immutable
data class AmenityRow(
    /** What keys the row, its map mark and the selection (`Amenity.id`). */
    val id: String,
    val glyph: AmenityGlyph,
    val title: AppText,
    val line: AppText?,
    val value: ValueParts?,
    val end: AppText?,
    val details: ImmutableList<AmenityDetailLine>,
    val source: AppText,
    val spoken: AppText,
    val point: GeoPoint,
    val directionsUrl: String,
    /** A rapid's whitewater class, 1 to 6, which its tile and map mark show in Roman numerals; null for every other kind. */
    val whitewaterClass: Int? = null,
    /** OpenStreetMap's description of it, shown when it's open; null for none. */
    val about: AppText? = null,
) {
    /** What leads the row: a graded rapid's numeral on the neutral tile, else the kind's glyph. */
    val mark: BrowseMark
        get() = numeral?.let { BrowseMark.Rapid(checkNotNull(whitewaterClass)) } ?: BrowseMark.Amenity(glyph)

    /** A graded rapid's class in Roman numerals ("IV"), on its tile and map mark; null for any other row. */
    val numeral: String?
        get() = WhitewaterClass.roman(whitewaterClass)

    /** Whether the open row offers Directions: every kind but a rapid, which is out on the water. */
    val offersDirections: Boolean
        get() = glyph != AmenityGlyph.Rapid

    /** [details] as a list Swift reads, a copy so an empty one never reaches Swift as the library's shared instance. */
    val shownDetails: List<AmenityDetailLine>
        get() = details.toList()

    /** Directions' label, for the open row's outlined control. */
    val directions: AppText
        get() = AmenityTexts.directions
}

/**
 * An amenity's disc on a page's or browse's map (places/amenities' "Amenity marks on a place's map"): a surface-coloured disc holding its
 * [glyph] in ink at [point], or a graded rapid's class [numeral] ("IV") in its place, drawn from street zoom in ([drawnAtZoom],
 * [drawnAtSpan]) and always while [selected]. A tap on it sends the map's select event with [id]. Never read by a screen reader: the rows
 * carry it. Where discs would overlap, the one of higher [priority] stays and the other drops out ([byPriority]).
 */
@Immutable
data class AmenityMark(
    val id: String,
    val glyph: AmenityGlyph,
    val point: GeoPoint,
    val selected: Boolean,
    val numeral: String? = null,
    /** A graded rapid's whitewater class, 1 to 6, which [numeral] writes; null for every other kind. */
    val whitewaterClass: Int? = null,
) {
    /**
     * Which disc stays where two would overlap: the selected one above all, then a graded rapid by its class (a VI over a III), then every
     * other kind alike. MapLibre places a layer's symbols by the negated value (`symbol-sort-key`, lowest first); the stand-ins skip a disc
     * closer than a disc's width to one of higher priority already drawn.
     */
    val priority: Int
        get() = if (selected) SELECTED_PRIORITY else whitewaterClass?.takeIf { WhitewaterClass.roman(it) != null } ?: 0

    /** Whether a map at [zoom] (MapLibre's) draws it: from [MIN_ZOOM] in, and at any zoom while selected. */
    fun drawnAtZoom(zoom: Double): Boolean = selected || zoom >= MIN_ZOOM

    /** Whether a map showing [spanDegrees] of latitude (MapKit's camera span) draws it: under [MAX_SPAN_DEGREES], and always selected. */
    fun drawnAtSpan(spanDegrees: Double): Boolean = selected || spanDegrees < MAX_SPAN_DEGREES

    companion object {
        /** Street zoom, from which the discs show. */
        const val MIN_ZOOM: Double = 14.0

        /** MapKit's span for about the same, in degrees of latitude. */
        const val MAX_SPAN_DEGREES: Double = 0.03

        /** The most discs MapKit draws, nearest the map's centre first (the selected one always). */
        const val MAX_DRAWN: Int = 60

        /** The zoom a map moves to when it frames a selected mark that was off its view ([AmenityList.focus]). */
        const val FOCUS_ZOOM: Double = 15.0

        /** The selected disc's [priority], above any class. */
        const val SELECTED_PRIORITY: Int = 100

        /**
         * [marks] highest [priority] first, in their own order (along the line, or nearest first) among equals: the order a stand-in places
         * them in, skipping any that would overlap one already placed, and draws them in reverse, so the selected one lies on top.
         */
        fun byPriority(marks: List<AmenityMark>): List<AmenityMark> = marks.sortedByDescending { it.priority }
    }
}

/**
 * A page's amenities (places/amenities): the card's rows, in order along the line or nearest first, folded to [FOLD] rows until [expanded],
 * the row [selected] (open, its mark framed), and the map's [marks]. A host's presenter makes it ([rows] never empty: a place with none, or
 * whose amenities haven't loaded or failed to, has no card and its state holds null), and fills [eventSink].
 */
@Immutable
data class AmenityList(
    val card: AmenityCard,
    val rows: ImmutableList<AmenityRow>,
    /** The open row's [AmenityRow.id], selected in the card or on the map; null with none. */
    val selected: String? = null,
    /** Whether every row shows; the card starts folded to [FOLD]. */
    val expanded: Boolean = false,
    /**
     * Where a map with no camera of its own (the segment and site pages' `ActivityMap`, `RouteMapView`) moves to frame the selected mark; a
     * new [MapCameraRequest.id] moves it once. Null on the trail page, whose `PathState.camera` frames it, and before any selection.
     */
    val focus: MapCameraRequest? = null,
    val eventSink: (AmenityEvent) -> Unit = {},
) {
    /** How many amenities the card holds, which its heading counts. */
    val total: Int
        get() = rows.size

    /** Whether the card is folded with rows hidden, so it ends with [showAll]. */
    val folded: Boolean
        get() = !expanded && rows.size > FOLD

    /** How many rows show. */
    val shownCount: Int
        get() = if (folded) FOLD else rows.size

    /** The rows shown, in order: a copy Swift reads as an array. */
    val shownRows: List<AmenityRow>
        get() = rows.take(shownCount)

    /** The rows shown, for a Compose list. */
    val visibleRows: ImmutableList<AmenityRow>
        get() = if (folded) rows.subList(0, FOLD).toImmutableList() else rows

    /** The card's title alone: "Along the way", "Rapids", "Dive centres nearby" or "Nearby". */
    val title: AppText
        get() = AmenityTexts.title(card)

    /** The card's heading with its count: "Along the way · 8". */
    val heading: AppText
        get() = AppText.dotted(title, AppText.whole(total))

    /** "Show all 8" while [folded]; null once every row shows, when the card offers no further control. */
    val showAll: AppText?
        get() = if (folded) AmenityTexts.showAll(total) else null

    /**
     * The card's last line, in its muted ink: "© OpenStreetMap contributors"; null along a trail, section or segment, whose page's own data
     * credit already names OpenStreetMap.
     */
    val credit: AppText?
        get() = AmenityTexts.credit.takeUnless { card == AmenityCard.AlongTheWay || card == AmenityCard.Rapids }

    /** The open row, or null with none. */
    val selectedRow: AmenityRow?
        get() = selected?.let { id -> rows.firstOrNull { it.id == id } }

    /** Whether [row] is the one open. */
    fun isSelected(row: AmenityRow): Boolean = row.id == selected

    /** Every row's mark, the selected one flagged, for the page's map. */
    val marks: ImmutableList<AmenityMark> =
        rows.map { AmenityMark(it.id, it.glyph, it.point, it.id == selected, it.numeral, it.whitewaterClass) }.toImmutableList()

    /** [marks] as a list Swift reads. */
    val shownMarks: List<AmenityMark>
        get() = marks.toList()

    /** A tap on [row]: opens it, or closes it when it's the one open. */
    fun selectEvent(row: AmenityRow): AmenityEvent = AmenityEvent.Select(row.id)

    /** A tap on the map's mark [id]: selects its row (showing every row when it's folded away), or closes it when it's the one open. */
    fun markEvent(id: String): AmenityEvent = AmenityEvent.Select(id)

    /** Show all: every row shows. */
    val showAllEvent: AmenityEvent
        get() = AmenityEvent.ShowAll

    /** A tap on the map away from every mark (the enlarged segment map's): closes the open row. */
    val closeEvent: AmenityEvent
        get() = AmenityEvent.Select(null)

    companion object {
        /** The rows a card shows before Show all. */
        const val FOLD: Int = 5
    }
}

/**
 * A page's amenity rows split for a paddle line's two cards (segments/path-page): its [rapids], in order down the river, for the Rapids
 * card, and the rest [along] the way. Both are empty when the page has none.
 */
@Immutable
data class AmenityCards(val rapids: ImmutableList<AmenityRow>, val along: ImmutableList<AmenityRow>) {
    companion object {
        /** [rows] split: the rapids, and every other kind, each in the order given. */
        fun of(rows: ImmutableList<AmenityRow>): AmenityCards {
            val (rapids, along) = rows.partition { it.glyph == AmenityGlyph.Rapid }
            return AmenityCards(rapids.toImmutableList(), along.toImmutableList())
        }
    }
}

/** What a page's amenity card and map marks send, which the page's presenter hands to its amenities' holder. */
sealed interface AmenityEvent {
    /** A tap on a row or a mark: [id]'s row opens, or closes when it's open; null closes whatever is open. */
    data class Select(val id: String?) : AmenityEvent

    /** Show all: every row shows. */
    data object ShowAll : AmenityEvent
}
