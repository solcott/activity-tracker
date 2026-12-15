// Made-up places: their distances, coordinates and opening hours are the samples themselves.
@file:Suppress("MagicNumber")

package io.github.solcott.activitytracker.app.amenity

import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityHut
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Amenities beside the sample places (places/amenities): the eight along Ann's trail, the two along the sample segment, the dive centres,
 * boat launch and parking near the dive site, and the trailhead and parking near the crag, as the pages' cards and maps take them.
 */
@Suppress("TooManyFunctions") // One builder per sample place, the river's three among them.
object AmenitySamples {
    /** When the samples' amenities were imported. */
    val IMPORTED: Instant = Instant.parse("2026-12-03T00:00:00Z")

    /** The sample trail's length (Ann's, `PathSamples`' 8.69 km), which the samples measure Start and End against. */
    const val TRAIL_METERS: Double = 8_690.0

    /** The sample segment's length (`fakeSegment`'s 1.00 km). */
    const val SEGMENT_METERS: Double = 1_000.0

    /** The id of the trail's seasonal drinking water, the row its "open" samples select. */
    const val WATER_ID: String = "n2002:drinkingWater"

    /** The id of the dive site's nearest dive centre. */
    const val DIVE_CENTRE_ID: String = "n3001:diveCentre"

    /** The id of the trailhead's car park, which the browse sample pins. */
    const val PARKING_ID: String = "w1008:parking"

    /** Eight amenities along a trail of [TRAIL_METERS] drawn on [line], placed along it by how far in they are. */
    fun trail(line: String = Fixed.POLYLINE): List<Amenity> =
        listOf(
            along(line, Spot("n2001", AmenityKind.TRAILHEAD, "Rim Trailhead", AmenityDetails(fee = true)), 40),
            along(line, Spot("n2002", AmenityKind.DRINKING_WATER, null, SEASONAL_WATER), 2_960),
            along(line, Spot("n2003", AmenityKind.VIEWPOINT, "Eagle Point"), 4_350, off = 160),
            along(line, Spot("n2004", AmenityKind.WATERFALL, "Bridal Falls"), 5_370, off = 120),
            along(line, Spot("w2005", AmenityKind.HUT, "Granite Hut", AmenityDetails(hut = AmenityHut.WILDERNESS)), 5_650),
            along(line, Spot("n2006", AmenityKind.TOILETS), 6_960),
            along(line, Spot("n2007", AmenityKind.BIKE_REPAIR), 7_510),
            along(line, Spot("w1008", AmenityKind.PARKING, "North lot", AmenityDetails(capacity = 40, fee = false)), 8_660),
        )

    /** Two amenities along a segment of [SEGMENT_METERS] on [line]: water partway, a viewpoint at its end. */
    fun segment(line: String = Fixed.POLYLINE): List<Amenity> =
        listOf(
            along(line, Spot("n2002", AmenityKind.DRINKING_WATER, null, SEASONAL_WATER), 610, total = SEGMENT_METERS),
            along(line, Spot("n2003", AmenityKind.VIEWPOINT, "Eagle Point"), 980, total = SEGMENT_METERS),
        )

    /** Dive centres, a boat launch and parking near a dive site at [latE7], [lngE7], nearest first. */
    fun diveSite(latE7: Int, lngE7: Int): List<Amenity> =
        listOf(
            near(
                latE7 + SITE_STEP,
                lngE7 - SITE_STEP,
                Spot(
                    "n3001",
                    AmenityKind.DIVE_CENTRE,
                    "Red Sea Dive Co.",
                    AmenityDetails(
                        openingHours = "Mo-Su 07:00-18:00",
                        phone = "+20 69 364 0000",
                        website = "https://redseadive.example",
                    ),
                ),
                away = 9_980,
            ),
            near(latE7 - SITE_STEP, lngE7 - SITE_STEP * 2, Spot("n3002", AmenityKind.DIVE_CENTRE, "Blue Water Divers"), away = 11_270),
            near(latE7 + SITE_STEP * 2, lngE7 + SITE_STEP, Spot("w3003", AmenityKind.SLIPWAY, "Dahab Boat Ramp"), away = 10_940),
            near(latE7 - SITE_STEP * 2, lngE7 + SITE_STEP / 2, Spot("w3004", AmenityKind.PARKING), away = 420),
        )

    /** A trailhead and its parking near a crag at [latE7], [lngE7]. */
    fun crag(latE7: Int, lngE7: Int): List<Amenity> =
        listOf(
            near(latE7 + SITE_STEP, lngE7 - SITE_STEP, Spot("n4001", AmenityKind.TRAILHEAD, "Left Flank trailhead"), away = 640),
            near(
                latE7 + SITE_STEP,
                lngE7 - SITE_STEP * 2,
                Spot("w4002", AmenityKind.PARKING, "Left Flank lot", AmenityDetails(capacity = 24, fee = false)),
                away = 700,
            ),
        )

    /**
     * A browse map's amenities near the trails drawn on [line] (places/amenities' "Amenities in an area"): the trailhead's car park, its
     * toilets and the water, each with how far it is from the map's centre.
     */
    fun browse(line: String = Fixed.POLYLINE): ImmutableList<AmenityRow> =
        rows(
            listOf(
                along(line, Spot("w1008", AmenityKind.PARKING, "Rim Trailhead parking", AmenityDetails(capacity = 40, fee = true)), 400)
                    .copy(along = null, away = 1_210),
                along(line, Spot("n2006", AmenityKind.TOILETS), 6_000).copy(along = null, away = 2_400),
                along(line, Spot("n2002", AmenityKind.DRINKING_WATER, null, AmenityDetails(water = AmenityWater.YES)), 11_000)
                    .copy(along = null, away = 3_050),
            ),
            AmenityPlace.Area,
        )

    /** [amenities] as the rows [place] shows in [units] (metric, as the pages around them), along a line of [lineMeters]. */
    fun rows(
        amenities: List<Amenity>,
        place: AmenityPlace,
        lineMeters: Double? = null,
        units: UnitSystem = UnitSystem.Metric,
    ): ImmutableList<AmenityRow> = AmenityTexts.rows(amenities, place, units, lineMeters).toImmutableList()

    /**
     * A card of [rows] titled by [card], with [selected] open (expanding the card when that row is folded away), and, with [focus], the
     * camera request a page whose map has no camera of its own frames it with.
     */
    fun list(card: AmenityCard, rows: ImmutableList<AmenityRow>, selected: String? = null, focus: Boolean = false): AmenityList {
        val index = rows.indexOfFirst { it.id == selected }
        val point = rows.getOrNull(index)?.point
        return AmenityList(
            card,
            rows,
            selected = selected,
            expanded = index >= AmenityList.FOLD,
            focus = point?.takeIf { focus }?.let { MapCameraRequest(1, it.lat, it.lng, AmenityMark.FOCUS_ZOOM) },
        )
    }

    /** The trail's card: "Along the way · 8", folded to five rows. */
    fun trailList(selected: String? = null, line: String = Fixed.POLYLINE): AmenityList =
        list(AmenityCard.AlongTheWay, rows(trail(line), AmenityPlace.Trail, TRAIL_METERS), selected)

    /** Westwater Canyon's length, 17.1 mi (segments/whitewater-sections). */
    const val SECTION_METERS: Double = 27_520.0

    /** The id of Skull, the section's eighth rapid, a class IV 8.6 mi down. */
    const val SKULL_ID: String = "n5108:rapid"

    /**
     * Westwater Canyon's rapids and access along a section of [SECTION_METERS] drawn on [line], in order down the river: the put-in at the
     * ranger station, eleven named rapids from Little Dolores (II) to Last Chance (III) with Funnel Falls (III) seventh and Skull (IV)
     * eighth, an unnamed portage beside Skull, and the take-out at the end.
     */
    fun river(line: String): List<Amenity> {
        fun rapid(key: String, name: String, grade: Int, miles: Double, about: String? = null) =
            along(
                line,
                Spot(key, AmenityKind.RAPID, name, AmenityDetails(whitewaterClass = grade, about = about)),
                (miles * METERS_PER_MILE).roundToInt(),
                SECTION_METERS,
            )
        return listOf(
            along(line, Spot("n5001", AmenityKind.PUT_IN, "Westwater Ranger Station", AmenityDetails(fee = true)), 30, SECTION_METERS),
            rapid("n5101", "Little Dolores", 2, 1.1),
            rapid("n5102", "Marble Canyon", 2, 2.2),
            rapid("n5103", "Little Hole", 2, 3.4),
            rapid("n5104", "Staircase", 2, 4.5),
            rapid("n5105", "Big Hummer", 3, 5.6),
            rapid("n5106", "Wild Horse", 2, 6.5),
            rapid("n5107", "Funnel Falls", 3, 7.9),
            rapid("n5108", "Skull", 4, 8.6, about = "The Room of Doom eddy waits on river left; scout from the right bank."),
            along(line, Spot("w5201", AmenityKind.PORTAGE), (8.6 * METERS_PER_MILE).roundToInt() + 40, SECTION_METERS, off = 10),
            rapid("n5109", "Bowling Alley", 3, 11.0),
            rapid("n5110", "Sock-it-to-Me", 3, 11.6),
            rapid("n5111", "Last Chance", 3, 12.4),
            along(line, Spot("n5002", AmenityKind.EGRESS, "Cisco Landing"), 27_480, SECTION_METERS),
        )
    }

    /**
     * Browse zoomed in on the canyon at Skull (segments/segment-browse, "Zoomed in on a canyon"): Skull's "IV" and the portage beside it,
     * each with how far it is from the map's centre.
     */
    fun riverArea(line: String): ImmutableList<AmenityRow> =
        rows(
            river(line)
                .filter { it.id == SKULL_ID || it.kind == AmenityKind.PORTAGE }
                .mapIndexed { i, amenity -> amenity.copy(along = null, off = null, away = 40 + i * 30) },
            AmenityPlace.Area,
            units = UnitSystem.Imperial,
        )

    /** [river]'s stretch from [startMeters] to [endMeters], measured from its start, as a segment along it sees it. */
    fun riverStretch(line: String, startMeters: Int, endMeters: Int): List<Amenity> =
        river(line).mapNotNull { amenity ->
            amenity.along?.takeIf { it in startMeters..endMeters }?.let { amenity.copy(along = it - startMeters) }
        }

    /** A sample amenity's own fields: its [key] (`Amenity.id`), [kind], [name] (null for an unnamed one) and [details]. */
    private data class Spot(val key: String, val kind: String, val name: String? = null, val details: AmenityDetails = AmenityDetails())

    /** [spot] [meters] along a line of [total] drawn on [line], [off] metres to its side when it's off the line. */
    private fun along(line: String, spot: Spot, meters: Int, total: Double = TRAIL_METERS, off: Int? = null): Amenity {
        val at = pointAlong(line, meters / total)
        return Amenity(
            spot.key,
            spot.kind,
            spot.name,
            (at.lat * E7).roundToInt(),
            (at.lng * E7).roundToInt() + (off ?: 0) * OFF_E7_PER_METER,
            spot.details,
            IMPORTED,
            along = meters,
            off = off,
        )
    }

    /** [spot] at [latE7], [lngE7], [away] metres from the place it's near. */
    private fun near(latE7: Int, lngE7: Int, spot: Spot, away: Int): Amenity =
        Amenity(spot.key, spot.kind, spot.name, latE7, lngE7, spot.details, IMPORTED, away = away)

    /** The point [fraction] of the way along [line]'s points, by their count: close enough for a sample's map. */
    private fun pointAlong(line: String, fraction: Double): GeoPoint {
        val points = TrackMath.decodePolylineOrNull(line).orEmpty()
        if (points.size < 2) return points.firstOrNull() ?: GeoPoint(0.0, 0.0)
        val at = fraction.coerceIn(0.0, 1.0) * (points.size - 1)
        val i = at.toInt().coerceAtMost(points.size - 2)
        val t = at - i
        val a = points[i]
        val b = points[i + 1]
        return GeoPoint(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t)
    }

    private const val E7 = 1e7

    private const val METERS_PER_MILE = 1_609.344

    /** The trail's and segment's untreated, seasonal water. */
    private val SEASONAL_WATER = AmenityDetails(water = AmenityWater.UNTREATED, seasonal = "May–Oct")

    /** How far a sample's off-line amenity is drawn from its line, per metre off, in 1e-7 degrees: visible on a sample's map. */
    private const val OFF_E7_PER_METER = 20_000

    /** How far apart a site's sample amenities lie, in 1e-7 degrees: inside its outline, so a sample's map shows them all. */
    private const val SITE_STEP = 5_000
}
