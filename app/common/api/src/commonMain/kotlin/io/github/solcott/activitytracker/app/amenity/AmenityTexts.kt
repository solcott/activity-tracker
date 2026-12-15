package io.github.solcott.activitytracker.app.amenity

import io.github.solcott.activitytracker.app.MapDirections
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.rivers.WhitewaterClass
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityHut
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/** Where an amenity row is measured from (places/amenities): along a trail's or segment's line, from a site, or in a map's box. */
enum class AmenityPlace {
    /** Along a path: "3.2" over "mi in", Start or End, "0.1 mi off trail". */
    Trail,

    /** Along a segment, in its direction: as [Trail], "off segment". */
    Segment,

    /** Near a site: "6.2" over "mi away". */
    Site,

    /** In a map browse's box: how far from the map's centre when known, else no trailing figure. */
    Area,
}

/**
 * What the apps say about amenities (places/amenities, dev/shared-display-text): each kind's word, a row's title, muted line, trailing
 * figure, open lines, source and spoken phrase, a card's title and controls, and the credit, for the shared and the native UI.
 */
@Suppress("TooManyFunctions") // One per part of the row and card, which both UIs ask by name.
object AmenityTexts {
    /** Within this far of a line's start or end, an amenity trails Start or End instead of its distance. */
    const val END_METERS = 150

    /** More than this far from its line, an amenity's muted line says how far off it is. */
    const val OFF_METERS = 50

    /** Distances along and away are given to this many places ("3.2"). */
    private const val DECIMALS = 1

    /** A tenth of a mile, the least an off line reads in miles. */
    private const val TENTH_MILE_METERS = 160.9344

    /** A tenth of a kilometre, the least an off line reads in kilometres. */
    private const val TENTH_KM_METERS = 100.0

    /** [kind]'s word ("Drinking water", "Dive centre"); an unknown kind reads as itself. */
    fun kind(kind: String): AppText =
        AmenityGlyph.of(kind)?.let { AppText.named("amenity_kind_${it.name.toSnakeCase()}") } ?: AppText.written(kind)

    /** Every known kind's word, in the lexicon's order. */
    val kinds: List<AppText>
        get() = AmenityKind.all.map(::kind)

    /** The card's title. */
    fun title(card: AmenityCard): AppText =
        AppText.named(
            when (card) {
                AmenityCard.AlongTheWay -> "amenity_title_along"
                AmenityCard.DiveCentresNearby -> "amenity_title_dive_centres"
                AmenityCard.Nearby -> "amenity_title_nearby"
                AmenityCard.Rapids -> "amenity_title_rapids"
            },
        )

    /** "Show all 8", ending a folded card. */
    fun showAll(total: Int): AppText = AppText.named("amenity_show_all", AppText.whole(total))

    /** The open row's control that hands the amenity's point to the platform's maps. */
    val directions: AppText = AppText.named("amenity_directions")

    /** A card's last line: OpenStreetMap's credit, which its ODbL licence asks for. */
    val credit: AppText = AppText.named("segment_credit_osm")

    /** Start, trailing a row within [END_METERS] of its line's start. */
    val start: AppText = AppText.named("amenity_start")

    /** End, trailing a row within [END_METERS] of its line's end. */
    val end: AppText = AppText.named("amenity_end")

    /** The row's title: its name, or without one its kind's word ("Drinking water"). */
    fun title(amenity: Amenity): AppText = amenity.name?.let(AppText::written) ?: kind(amenity.kind)

    /**
     * The row's muted line: the kind's word when it's named (unless a hut's type says it: "Wilderness hut"), then its details ("Seasonal ·
     * May-Oct", "Parking · 40 spaces · Fee"), then how far off the line it lies when more than [OFF_METERS] along a trail or segment
     * ("Viewpoint · 0.1 mi off trail"); null with nothing to say.
     */
    fun line(amenity: Amenity, place: AmenityPlace, units: UnitSystem): AppText? {
        val parts =
            listOfNotNull(amenity.name?.takeIf { amenity.details.hut == null }?.let { kind(amenity.kind) }) +
                lineDetails(amenity.details) +
                listOfNotNull(off(amenity, place, units))
        return AppText.dotted(parts)
    }

    /** The details a muted line names, in order: a hut's type, the water's quality, the season, a car park's spaces, the fee. */
    private fun lineDetails(details: AmenityDetails): List<AppText> =
        listOfNotNull(
            details.hut?.let(::hut),
            details.water?.let(::waterShort),
            details.seasonal?.let(::seasonal),
            details.capacity?.let { AppText.count("amenity_spaces", it) },
            details.fee?.let { AppText.named(if (it) "amenity_fee" else "amenity_no_fee") },
        )

    /** "0.1 mi off trail" ("off segment"), for one more than [OFF_METERS] from its line; null otherwise or off a line. */
    fun off(amenity: Amenity, place: AmenityPlace, units: UnitSystem): AppText? {
        val name =
            when (place) {
                AmenityPlace.Trail -> "amenity_off_trail"
                AmenityPlace.Segment -> "amenity_off_segment"
                AmenityPlace.Site,
                AmenityPlace.Area -> null
            }
        val off = amenity.off?.takeIf { it > OFF_METERS }
        if (name == null || off == null) return null
        val least = if (units == UnitSystem.Metric) TENTH_KM_METERS else TENTH_MILE_METERS
        return AppText.named(name, StatText.distance(max(off.toDouble(), least), units, DECIMALS))
    }

    /**
     * Start or End along a line of [lineMeters] (unknown: Start only), within [END_METERS] of it; null when the amenity lies between, or
     * isn't along a line.
     */
    fun end(amenity: Amenity, place: AmenityPlace, lineMeters: Double?): AppText? {
        val along = amenity.along?.takeIf { place == AmenityPlace.Trail || place == AmenityPlace.Segment }
        return when {
            along == null -> null
            along <= END_METERS -> start
            lineMeters != null && lineMeters - along <= END_METERS -> end
            else -> null
        }
    }

    /**
     * The row's trailing figure when it isn't [end]: "3.2" over "mi in" along a line, "6.2" over "mi away" from a site or the map's centre;
     * null with no distance.
     */
    fun value(amenity: Amenity, place: AmenityPlace, units: UnitSystem): ValueParts? =
        when (place) {
            AmenityPlace.Trail,
            AmenityPlace.Segment -> amenity.along?.let { parts(it, units, "amenity_km_in", "amenity_mi_in") }
            AmenityPlace.Site,
            AmenityPlace.Area -> amenity.away?.let { parts(it, units, "map_browse_km_away", "map_browse_mi_away") }
        }

    private fun parts(meters: Int, units: UnitSystem, metric: String, imperial: String): ValueParts =
        ValueParts(AppText.written(number(meters, units)), AppText.named(if (units == UnitSystem.Metric) metric else imperial))

    private fun number(meters: Int, units: UnitSystem): String =
        formatDecimal(UnitConversions.toDistanceUnit(meters.toDouble(), units), DECIMALS)

    /** The trailing figure as a screen reader says it: "3.2 miles in", "6.2 kilometres away", "at the start". */
    private fun spokenTrailing(amenity: Amenity, place: AmenityPlace, units: UnitSystem, end: AppText?): AppText? {
        if (end != null) return AppText.named(if (end == start) "amenity_spoken_start" else "amenity_spoken_end")
        val along = place == AmenityPlace.Trail || place == AmenityPlace.Segment
        return (if (along) amenity.along else amenity.away)?.let { meters ->
            val unit = if (units == UnitSystem.Metric) "km" else "mi"
            // A figure that reads exactly one takes the singular ("1.0 mile in"); any other the plural.
            val shown = number(meters, units)
            val quantity = if (shown == ONE) 1 else 2
            AppText.Plural("amenity_spoken_${unit}_${if (along) "in" else "away"}", quantity, persistentListOf(AppText.written(shown)))
        }
    }

    /** The open row's lines, each it has: water, season, hours, fee, spaces, hut, phone, website. */
    fun details(details: AmenityDetails): List<AmenityDetailLine> =
        listOfNotNull(
            details.water?.let { AmenityDetailLine(AppText.named("amenity_detail_water"), waterLong(it)) },
            details.seasonal?.let { AmenityDetailLine(AppText.named("amenity_detail_season"), season(it)) },
            details.openingHours?.let { AmenityDetailLine(AppText.named("amenity_detail_hours"), AppText.written(it)) },
            details.fee?.let {
                AmenityDetailLine(AppText.named("amenity_detail_fee"), AppText.named(if (it) "amenity_fee_yes" else "amenity_fee_no"))
            },
            details.capacity?.let { AmenityDetailLine(AppText.named("amenity_detail_spaces"), AppText.whole(it)) },
            details.hut?.let { AmenityDetailLine(AppText.named("amenity_detail_type"), hut(it)) },
            details.phone?.let {
                AmenityDetailLine(AppText.named("amenity_detail_phone"), AppText.written(it), "tel:" + it.filterNot(Char::isWhitespace))
            },
            details.website?.let { AmenityDetailLine(AppText.named("amenity_detail_website"), AppText.written(it), it) },
        )

    /** "From OpenStreetMap, updated Dec 2026": the import's month, in UTC. */
    fun source(amenity: Amenity): AppText {
        val date = amenity.importedAt.toLocalDateTime(TimeZone.UTC).date
        return AppText.named("amenity_source", DateText.monthYear(date.year, date.month.number))
    }

    /** A hut's type: "Alpine hut", "Wilderness hut"; another as written. */
    fun hut(type: String): AppText =
        when (type) {
            AmenityHut.ALPINE -> AppText.named("amenity_hut_alpine")
            AmenityHut.WILDERNESS -> AppText.named("amenity_hut_wilderness")
            else -> AppText.written(type)
        }

    /** The water's quality in a muted line: "Drinkable", "Treated", "Untreated", "Conditional"; another as written. */
    fun waterShort(water: String): AppText =
        if (water in AmenityWater.all) AppText.named("amenity_water_$water") else AppText.written(water)

    /** The water's quality on its open line: "Untreated, treat before drinking". */
    fun waterLong(water: String): AppText =
        if (water in AmenityWater.all) AppText.named("amenity_water_${water}_long") else AppText.written(water)

    /** The season in a muted line: "Seasonal", then OpenStreetMap's value as written unless it's only yes ("Seasonal · May-Oct"). */
    fun seasonal(value: String): AppText =
        AppText.named("amenity_seasonal").let { word -> if (value == YES) word else AppText.dotted(word, AppText.written(value)) }

    /** The season on its open line: OpenStreetMap's value as written, or "Seasonal" when it's only yes. */
    fun season(value: String): AppText = if (value == YES) AppText.named("amenity_seasonal") else AppText.written(value)

    /**
     * [amenity] as a row measured for [place] in [units]: along a line of [lineMeters] (the path's or segment's length), from a site, or in
     * a map's box. Null for a kind this build doesn't know.
     */
    fun row(amenity: Amenity, place: AmenityPlace, units: UnitSystem, lineMeters: Double? = null): AmenityRow? {
        val glyph = AmenityGlyph.of(amenity.kind) ?: return null
        val title = title(amenity)
        val line = line(amenity, place, units)
        val end = end(amenity, place, lineMeters)
        val value = if (end == null) value(amenity, place, units) else null
        val graded = rapidClass(amenity)
        // A graded rapid reads its class first, then its name when it has one: "Class IV rapid, Skull, 8.6 miles in".
        val leading =
            if (graded != null) listOfNotNull(classSpoken(graded), amenity.name?.let(AppText::written)) else listOfNotNull(title, line)
        val spoken =
            (leading + listOfNotNull(spokenTrailing(amenity, place, units, end))).reduce { a, b ->
                AppText.named("amenity_spoken_pair", a, b)
            }
        return AmenityRow(
            id = amenity.id,
            glyph = glyph,
            title = title,
            line = line,
            value = value,
            end = end,
            details = details(amenity.details).toImmutableList(),
            source = source(amenity),
            spoken = spoken,
            point = amenity.point,
            directionsUrl = MapDirections.to(amenity.point),
            whitewaterClass = graded,
            about = amenity.details.about?.trim()?.takeIf { it.isNotEmpty() }?.let(AppText::written),
        )
    }

    /** A rapid's class from 1 to 6 (places/amenities); null for any other kind, or a rapid without one. */
    private fun rapidClass(amenity: Amenity): Int? =
        amenity.details.whitewaterClass?.takeIf { amenity.kind == AmenityKind.RAPID && WhitewaterClass.roman(it) != null }

    /** "Class IV rapid": a graded rapid's class read aloud, and its line on a map's pinned card. */
    fun classSpoken(whitewaterClass: Int): AppText =
        AppText.named("amenity_rapid_class_spoken", AppText.written(WhitewaterClass.roman(whitewaterClass).orEmpty()))

    /** [amenities] as rows for [place], unknown kinds left out, in the order given. */
    fun rows(amenities: List<Amenity>, place: AmenityPlace, units: UnitSystem, lineMeters: Double? = null): List<AmenityRow> =
        amenities.mapNotNull {
            row(it, place, units, lineMeters)
        }

    /**
     * The card a site of [siteKind] (a `SiteKind` value) titles its amenities with: "Dive centres nearby" on a dive site, else "Nearby".
     */
    fun siteCard(siteKind: String?): AmenityCard = if (siteKind == SiteKind.DIVE) AmenityCard.DiveCentresNearby else AmenityCard.Nearby

    /**
     * A map browse's pinned card in its amenity form: [row]'s tile, title and line, its open lines and Directions (none for a rapid), and
     * no Open.
     */
    fun selection(row: AmenityRow): BrowseSelection =
        BrowseSelection(
            mark = row.mark,
            name = row.title,
            // A rapid's card says its class and name, and offers neither Directions nor Open (segments/segment-browse).
            line = row.whitewaterClass?.let(::classSpoken) ?: row.line ?: kindOf(row),
            openLabel = directions,
            amenity = row,
        )

    private fun kindOf(row: AmenityRow): AppText = kind(row.glyph.kind)

    private const val YES = "yes"

    /** One, as a distance reads to [DECIMALS] places. */
    private val ONE = formatDecimal(1.0, DECIMALS)

    private fun String.toSnakeCase(): String = replace(Regex("([a-z])([A-Z])"), "$1_$2").lowercase()
}
