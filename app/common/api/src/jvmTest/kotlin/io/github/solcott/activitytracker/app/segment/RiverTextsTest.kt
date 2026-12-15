package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityCards
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.AmenityTexts
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.app.week.EnglishStrings
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.rivers.FlowUnits
import io.github.solcott.activitytracker.data.rivers.RiverVerdict
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList

/**
 * What the apps say about whitewater sections (segments/whitewater-sections, path-page, segment-browse, segment-direction,
 * places/amenities), read in English from `strings.xml` as a UI resolves it.
 */
class RiverTextsTest {
    private val now = Instant.parse("2026-12-15T18:00:00Z")
    private val us = UnitSystem.Imperial

    private fun AppText.read(): String = resolve(EnglishStrings)

    private fun lps(cfs: Int) = FlowUnits.cfsToLps(cfs.toDouble()).roundToInt()

    /** Westwater Canyon's gauge: 4,860 cfs 25 minutes ago, rising, in 1,500 to 12,000 cfs. */
    private val westwater =
        RiverView(
            usgsSite = "USGS-09163500",
            gaugeName = "Colorado River near CO-UT state line",
            runnableFromLps = lps(1_500),
            runnableToLps = lps(12_000),
            flowLps = lps(4_860),
            observedAt = now - 25.minutes,
            trend = RiverTrend.RISING,
        )

    @Test
    fun theSignsKickerAndClassTile() {
        assertEquals("Whitewater · Paddle", RiverTexts.kicker.read())
        val tile = assertNotNull(RiverTexts.signClass(TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4)))
        assertEquals("III", tile.value)
        assertEquals("(IV)", tile.hardest)
        assertEquals("Class III, hardest rapid IV", tile.spoken.read())
        val alone = assertNotNull(RiverTexts.signClass(TrailAttributes(whitewaterClass = 2)))
        assertNull(alone.hardest)
        assertEquals("Class II", alone.spoken.read())
        assertNull(RiverTexts.signClass(TrailAttributes()), "no class: the river glyph alone, unread")
    }

    @Test
    fun westwaterCanyonsFigures() {
        // 17.1 mi, falling 154 ft (46.9 m), with 11 rapids.
        val figures = RiverTexts.signFigures(27_520, descentMeters = 46.94, climbMeters = 0.0, rapids = 11, units = us)
        assertEquals(listOf("17.1 mi", "9 ft/mi", "11"), figures.map { it.value.read() })
        assertEquals(listOf("Length", "Gradient", "Rapids"), figures.map { it.label.read() })
        val metric = RiverTexts.signFigures(27_520, descentMeters = 46.94, climbMeters = 0.0, rapids = 11, units = UnitSystem.Metric)
        assertEquals("1.7 m/km", metric[1].value.read())
    }

    @Test
    fun noProfileNoRapids() {
        val figures = RiverTexts.signFigures(27_520, descentMeters = null, climbMeters = null, rapids = 0, units = us)
        assertEquals(listOf("Length"), figures.map { it.label.read() })
    }

    @Test
    fun runnableAndRising() {
        val block = RiverTexts.block(westwater, now, us)
        assertEquals("Runnable", block.word?.read())
        assertEquals("4,860 cfs", block.figure?.read())
        assertEquals("Rising", block.trend?.read())
        assertFalse(block.stale)
        assertEquals("USGS gauge · Colorado River near CO-UT state line\u00A0·\u00A025\u00A0min\u00A0ago", block.line.read())
        assertEquals("https://waterdata.usgs.gov/monitoring-location/USGS-09163500/", block.gaugeUrl)
        val bar = assertNotNull(block.bar)
        assertTrue(bar.marker > bar.rangeStart && bar.marker < bar.rangeEnd, "the marker sits in the range")
    }

    @Test
    fun lowFlow() {
        val block = RiverTexts.block(westwater.copy(flowLps = lps(1_120), observedAt = now - 20.minutes), now, us)
        assertEquals("Low", block.word?.read())
        assertEquals("1,120 cfs", block.figure?.read())
        val bar = assertNotNull(block.bar)
        assertTrue(bar.marker < bar.rangeStart, "the marker sits left of the range")
        assertEquals(listOf("Low", "1,500 – 12,000 cfs", "High"), listOf(bar.low, bar.range, bar.high).map { it.read() })
    }

    @Test
    fun staleReading() {
        val block = RiverTexts.block(westwater.copy(observedAt = now - 7.hours), now, us)
        assertTrue(block.stale)
        assertEquals("4,860 cfs", block.figure?.read())
        assertNull(block.word)
        assertNull(block.trend)
        assertNull(block.bar)
        assertEquals("Last reading\u00A07\u00A0hours\u00A0ago\u00A0· USGS gauge · Colorado River near CO-UT state line", block.line.read())
    }

    @Test
    fun noRange() {
        val block = RiverTexts.block(westwater.copy(runnableFromLps = null, runnableToLps = null, trend = RiverTrend.STEADY), now, us)
        assertNull(block.word)
        assertNull(block.bar)
        assertEquals("4,860 cfs", block.figure?.read())
        assertEquals("Steady", block.trend?.read())
    }

    @Test
    fun noGauge() {
        // The AppView serves a gaugeless section's view with its rapid count alone.
        for (river in listOf(null, RiverView(rapidCount = 11))) {
            val block = RiverTexts.block(river, now, us)
            assertEquals("No flow gauge for this section.", block.line.read())
            assertNull(block.figure)
            assertNull(block.gaugeUrl)
        }
    }

    @Test
    fun notReadYet() {
        val block = RiverTexts.block(westwater.copy(flowLps = null, observedAt = null, trend = null), now, us)
        assertNull(block.figure)
        assertEquals("USGS gauge · Colorado River near CO-UT state line", block.line.read())
        assertNotNull(block.gaugeUrl)
    }

    @Test
    fun metricFlow() {
        val block = RiverTexts.block(westwater, now, UnitSystem.Metric)
        assertEquals("138 m³/s", block.figure?.read())
        assertEquals("42.5 – 340 m³/s", block.bar?.range?.read())
    }

    @Test
    fun theWordsOfTheBrowseRowAndDetails() {
        assertEquals("Section", RiverTexts.section.read())
        assertEquals("Class III (IV)", RiverTexts.classLine(TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4))?.read())
        assertEquals(listOf("Low now", "Runnable now", "High now"), RiverVerdict.entries.map { RiverTexts.nowWord(it).read() })
        assertEquals("Whitewater class", RiverTexts.classLabel.read())
        assertEquals("Downstream only", RiverTexts.downstreamOnly.read())
    }

    private fun amenity(kind: String, name: String?, along: Int, details: AmenityDetails = AmenityDetails()) =
        Amenity("n$along", kind, name, 0, 0, details, Instant.fromEpochSeconds(0), along = along, off = 0)

    @Test
    fun skull() {
        val skull =
            amenity(AmenityKind.RAPID, "Skull", 13_840, AmenityDetails(whitewaterClass = 4, about = "The Room of Doom on river left."))
        val row = assertNotNull(AmenityTexts.row(skull, AmenityPlace.Trail, us, 27_520.0))
        assertEquals(BrowseMark.Rapid(4), row.mark)
        assertEquals("IV", row.numeral)
        assertEquals("Skull", row.title.read())
        assertNull(row.line, "the numeral and the name say it is a rapid")
        assertEquals("8.6", row.value?.value?.read())
        assertEquals("mi in", row.value?.unit?.read())
        assertEquals("Class IV rapid, Skull, 8.6 miles in", row.spoken.read())
        assertEquals("The Room of Doom on river left.", row.about?.read())
        assertFalse(row.offersDirections)
        val pinned = AmenityTexts.selection(row)
        assertEquals("Class IV rapid", pinned.line.read())
        assertEquals("IV", pinned.rapidNumeral)
        assertFalse(pinned.offersDirections)
        assertFalse(pinned.offersOpen)
    }

    @Test
    fun anUngradedRapidLeadsWithItsGlyph() {
        val row = assertNotNull(AmenityTexts.row(amenity(AmenityKind.RAPID, null, 4_000), AmenityPlace.Trail, us, 27_520.0))
        assertEquals(BrowseMark.Amenity(AmenityGlyph.Rapid), row.mark)
        assertEquals("Rapid", row.title.read())
        assertNull(row.numeral)
    }

    @Test
    fun whitewaterAccessRowsNameWhatTheyAre() {
        val words =
            listOf(AmenityKind.PUT_IN, AmenityKind.EGRESS, AmenityKind.PUT_IN_EGRESS, AmenityKind.PORTAGE, AmenityKind.RAPID).map {
                AmenityTexts.kind(it).read()
            }
        assertEquals(listOf("Put-in", "Take-out", "Put-in and take-out", "Portage", "Rapid"), words)
        // Unnamed portage, 8.6 mi down a section.
        val portage = assertNotNull(AmenityTexts.row(amenity(AmenityKind.PORTAGE, null, 13_840), AmenityPlace.Trail, us, 27_520.0))
        assertEquals("Portage", portage.title.read())
        assertEquals("8.6", portage.value?.value?.read())
        assertEquals("mi in", portage.value?.unit?.read())
        assertTrue(portage.offersDirections)
    }

    @Test
    fun elevenRapids() {
        val rapids = (1..11).map { amenity(AmenityKind.RAPID, "Rapid $it", it * 2_000, AmenityDetails(whitewaterClass = 3)) }
        val access =
            listOf(
                amenity(AmenityKind.PUT_IN, "Put-in", 20),
                amenity(AmenityKind.PORTAGE, null, 13_850),
                amenity(AmenityKind.EGRESS, "Take-out", 27_500),
            )
        val rows = AmenityTexts.rows((rapids + access).sortedBy { it.along }, AmenityPlace.Trail, us, 27_520.0).toImmutableList()
        val cards = AmenityCards.of(rows)
        val list = AmenityList(AmenityCard.Rapids, cards.rapids)
        assertEquals("Rapids · 11", list.heading.read())
        assertEquals(5, list.shownRows.size)
        assertEquals("Show all 11", list.showAll?.read())
        assertNull(list.credit, "the page's own credit names OpenStreetMap")
        val along = AmenityList(AmenityCard.AlongTheWay, cards.along)
        assertEquals("Along the way · 3", along.heading.read())
        assertEquals(listOf("Put-in", "Portage", "Take-out"), along.rows.map { it.title.read() })
    }
}
