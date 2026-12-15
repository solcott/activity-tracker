package io.github.solcott.activitytracker.app.amenity

import io.github.solcott.activitytracker.app.MapDirections
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.app.week.EnglishStrings
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityHut
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList

/** Amenity rows read the same everywhere (places/amenities), read in English from `strings.xml` as a UI resolves them. */
class AmenityTextsTest {
    private val imported = Instant.parse("2026-12-03T10:00:00Z")

    @Suppress("LongParameterList") // Every field a test sets.
    private fun amenity(
        kind: String,
        name: String? = null,
        details: AmenityDetails = AmenityDetails(),
        along: Int? = null,
        off: Int? = null,
        away: Int? = null,
        key: String = "n1",
    ) = Amenity(key, kind, name, 447_590_000, -732_121_000, details, imported, along = along, off = off, away = away)

    private fun AppText?.read(): String? = this?.resolve(EnglishStrings)

    private fun AmenityRow.trailing(): String? = end.read() ?: value?.let { "${it.value.read()} over ${it.unit.read()}" }

    @Test
    fun unnamedSeasonalWater() {
        val water = amenity(AmenityKind.DRINKING_WATER, details = AmenityDetails(seasonal = "May-Oct"), along = 5_160, off = 20)
        val miles = AmenityTexts.row(water, AmenityPlace.Trail, UnitSystem.Imperial, lineMeters = 20_000.0)!!
        assertEquals("Drinking water", miles.title.read())
        assertEquals("Seasonal · May-Oct", miles.line.read())
        assertEquals("3.2 over mi in", miles.trailing())
        assertEquals("Drinking water, Seasonal · May-Oct, 3.2 miles in", miles.spoken.read())
        assertEquals(AmenityGlyph.DrinkingWater, miles.glyph)

        val km = AmenityTexts.row(water, AmenityPlace.Trail, UnitSystem.Metric, lineMeters = 20_000.0)!!
        assertEquals("5.2 over km in", km.trailing())
        assertEquals("Drinking water, Seasonal · May-Oct, 5.2 kilometers in", km.spoken.read())
    }

    @Test
    fun namedViewpointOffTheTrail() {
        val view = amenity(AmenityKind.VIEWPOINT, name = "Eagle Point", along = 7_564, off = 161)
        val miles = AmenityTexts.row(view, AmenityPlace.Trail, UnitSystem.Imperial, lineMeters = 20_000.0)!!
        assertEquals("Eagle Point", miles.title.read())
        assertEquals("Viewpoint · 0.1 mi off trail", miles.line.read())
        assertEquals("4.7 over mi in", miles.trailing())

        val km = AmenityTexts.row(view, AmenityPlace.Segment, UnitSystem.Metric, lineMeters = 20_000.0)!!
        assertEquals("Viewpoint · 0.2 km off segment", km.line.read())
        assertEquals("7.6 over km in", km.trailing())
    }

    @Test
    fun closeToTheLineSaysNothingOfBeingOff() {
        val water = amenity(AmenityKind.DRINKING_WATER, along = 2_000, off = 50)
        assertNull(AmenityTexts.row(water, AmenityPlace.Trail, UnitSystem.Imperial, 20_000.0)!!.line)
        val just = amenity(AmenityKind.DRINKING_WATER, along = 2_000, off = 60)
        assertEquals("0.1 mi off trail", AmenityTexts.row(just, AmenityPlace.Trail, UnitSystem.Imperial, 20_000.0)!!.line.read())
    }

    @Test
    fun trailheadAtTheStart() {
        val trailhead = amenity(AmenityKind.TRAILHEAD, along = 60, off = 10)
        for (units in UnitSystem.entries) {
            val row = AmenityTexts.row(trailhead, AmenityPlace.Trail, units, lineMeters = 20_000.0)!!
            assertEquals("Start", row.trailing())
            assertNull(row.value)
            assertEquals("Trailhead, at the start", row.spoken.read())
        }
    }

    @Test
    fun aViewpointAtTheTopEndsTheClimb() {
        val top = amenity(AmenityKind.VIEWPOINT, along = 3_300, off = 5)
        assertEquals("End", AmenityTexts.row(top, AmenityPlace.Segment, UnitSystem.Imperial, lineMeters = 3_380.0)!!.trailing())
        assertEquals(
            "2.1 over mi in",
            AmenityTexts.row(top, AmenityPlace.Segment, UnitSystem.Imperial, lineMeters = 6_000.0)!!.trailing(),
        )
    }

    @Test
    fun aSitesAmenitiesTrailHowFarAway() {
        val centre =
            amenity(
                AmenityKind.DIVE_CENTRE,
                name = "Blue Water Divers",
                details = AmenityDetails(openingHours = "Mo-Su 08:00-18:00", phone = "+1 555 0100", website = "https://blue.example"),
                away = 9_978,
            )
        val row = AmenityTexts.row(centre, AmenityPlace.Site, UnitSystem.Imperial)!!
        assertEquals("6.2 over mi away", row.trailing())
        assertEquals("Dive centre", row.line.read())
        assertEquals(
            listOf("Hours: Mo-Su 08:00-18:00", "Phone: +1 555 0100", "Website: https://blue.example"),
            row.shownDetails.map { "${it.label.read()}: ${it.value.read()}" },
        )
        assertEquals(listOf(null, "tel:+15550100", "https://blue.example"), row.shownDetails.map { it.link })
        assertEquals("Blue Water Divers, Dive centre, 6.2 miles away", row.spoken.read())
    }

    @Test
    fun aCarParksLineAndOpenLines() {
        val park = amenity(AmenityKind.PARKING, name = "Lot A", details = AmenityDetails(capacity = 40, fee = true), along = 0)
        val row = AmenityTexts.row(park, AmenityPlace.Trail, UnitSystem.Imperial, 20_000.0)!!
        assertEquals("Parking · 40 spaces · Fee", row.line.read())
        assertEquals(
            emptyList(),
            row.shownDetails.map { "${it.label.read()}: ${it.value.read()}" },
            "the fee and spaces are in the muted line",
        )
    }

    @Test
    fun aNamedWildernessHutsLineIsItsTypeAlone() {
        val hut = amenity(AmenityKind.HUT, name = "Granite Hut", details = AmenityDetails(hut = AmenityHut.WILDERNESS), along = 5_650)
        val row = AmenityTexts.row(hut, AmenityPlace.Trail, UnitSystem.Metric, 8_690.0)!!
        assertEquals("Granite Hut", row.title.read())
        assertEquals("Wilderness hut", row.line.read(), "the hut's type, never \"Hut · Wilderness hut\"")
    }

    @Test
    fun untreatedWaterSaysSoWhenOpen() {
        val water = amenity(AmenityKind.DRINKING_WATER, details = AmenityDetails(water = AmenityWater.UNTREATED, seasonal = "summer"))
        val row = AmenityTexts.row(water, AmenityPlace.Trail, UnitSystem.Metric, 20_000.0)!!
        assertEquals("Untreated · Seasonal · summer", row.line.read())
        assertEquals(
            listOf("Water: Treat before drinking"),
            row.shownDetails.map { "${it.label.read()}: ${it.value.read()}" },
        )
    }

    @Test
    fun theSourceNamesTheImportsMonthAndDirectionsGoToThePoint() {
        val row = AmenityTexts.row(amenity(AmenityKind.TOILETS), AmenityPlace.Area, UnitSystem.Metric)!!
        assertEquals("From OpenStreetMap, updated Dec 2026", row.source.read())
        assertEquals(MapDirections.to(row.point), row.directionsUrl)
        assertTrue(row.directionsUrl.startsWith("https://www.google.com/maps/dir/?api=1&destination=44.759,-73.2121"))
        assertNull(row.trailing(), "a box's amenity has no distance unless the map's centre gives one")
    }

    @Test
    fun anUnknownKindMakesNoRow() {
        assertNull(AmenityTexts.row(amenity("boatHire"), AmenityPlace.Trail, UnitSystem.Metric))
    }

    @Test
    fun aCardFoldsToFiveRowsUntilShowAll() {
        val rows =
            (1..8)
                .map { amenity(AmenityKind.DRINKING_WATER, along = it * 1_000, key = "n$it") }
                .mapNotNull { AmenityTexts.row(it, AmenityPlace.Trail, UnitSystem.Imperial, 20_000.0) }
                .toImmutableList()
        val folded = AmenityList(AmenityCard.AlongTheWay, rows)
        assertEquals("Along the way · 8", folded.heading.read())
        assertEquals(5, folded.shownRows.size)
        assertEquals("Show all 8", folded.showAll.read())
        assertNull(folded.credit, "the trail page's own data credit names OpenStreetMap")
        assertEquals("© OpenStreetMap contributors", folded.copy(card = AmenityCard.Nearby).credit.read())
        assertEquals(8, folded.shownMarks.size, "the map draws every mark, folded or not")

        val all = folded.copy(expanded = true, selected = rows[6].id)
        assertEquals(8, all.shownRows.size)
        assertNull(all.showAll)
        assertEquals(rows[6], all.selectedRow)
        assertEquals(listOf(rows[6].id), all.shownMarks.filter { it.selected }.map { it.id })
        assertTrue(all.shownMarks.single { it.selected }.drawnAtZoom(10.0))
        assertFalse(all.shownMarks.first().drawnAtZoom(10.0))
        assertTrue(all.shownMarks.first().drawnAtZoom(AmenityMark.MIN_ZOOM))
    }

    @Test
    fun aSiteTitlesItsCardByKind() {
        assertEquals("Dive centres nearby", AmenityTexts.title(AmenityTexts.siteCard("dive")).read())
        assertEquals("Nearby", AmenityTexts.title(AmenityTexts.siteCard("crag")).read())
    }

    @Test
    fun theBrowseCardsAmenityFormOffersNoOpen() {
        val row =
            AmenityTexts.row(amenity(AmenityKind.PARKING, details = AmenityDetails(capacity = 12)), AmenityPlace.Area, UnitSystem.Metric)!!
        val card = AmenityTexts.selection(row)
        assertFalse(card.offersOpen)
        assertEquals(AmenityGlyph.Parking, card.amenityGlyph)
        assertEquals("Parking", card.name.read())
        assertEquals("12 spaces", card.line.read())
        assertEquals("Directions", card.openLabel.read())
    }

    @Test
    fun everyKindHasAWord() {
        for (kind in AmenityKind.all) {
            val word = AmenityTexts.kind(kind).read()
            assertTrue(word != null && !word.startsWith("amenity_"), "$kind reads $word")
        }
    }
}
