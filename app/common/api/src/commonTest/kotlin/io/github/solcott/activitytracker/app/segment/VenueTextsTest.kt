package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a venue's sign, chips and rows say (sites/venues): the rec centre, the yard pool, the gym and an unknown facility. */
class VenueTextsTest {
    private val recCentre = SiteVenue(facilities = listOf(VenueFacility.POOL, VenueFacility.ICE_RINK), poolLength = 5000)
    private val gym = SiteVenue(facilities = listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING))

    @Test
    fun aRecCentresChipsReadPool50MAndIceRink() {
        assertEquals(
            listOf(
                SignChip(VenueGlyph.Pool, AppText.named("venue_chip_pool_m", AppText.written("50"))),
                SignChip(VenueGlyph.Skate, AppText.named("venue_facility_iceRink")),
            ),
            VenueTexts.chips(recCentre),
        )
        assertEquals(
            AppText.dotted(AppText.named("venue_facility_pool"), AppText.named("venue_facility_iceRink")),
            VenueTexts.rowLine(recCentre),
        )
        assertEquals(VenueGlyph.Pool, VenueTexts.leadGlyph(recCentre))
    }

    @Test
    fun aPoolOfWholeYardsReadsInYards() {
        assertEquals(AppText.named("venue_chip_pool_yd", AppText.written("25")), VenueTexts.poolLength(2286))
        assertEquals(AppText.named("venue_chip_pool_yd", AppText.written("25")), VenueTexts.poolLength(2287))
        assertEquals(AppText.named("venue_chip_pool_m", AppText.written("25")), VenueTexts.poolLength(2500))
        assertEquals(AppText.named("venue_chip_pool_m", AppText.written("33")), VenueTexts.poolLength(3333))
    }

    @Test
    fun aGymTakesTheHoldAndNamesItsWalls() {
        assertEquals(VenueGlyph.Hold, VenueTexts.leadGlyph(gym))
        assertEquals(
            AppText.dotted(AppText.named("venue_facility_climbing"), AppText.named("venue_facility_bouldering")),
            VenueTexts.rowLine(gym),
        )
        assertEquals(VenueFacility.CLIMBING, VenueTexts.facilityFor(Sport.CLIMB, gym))
        assertEquals(VenueFacility.ICE_RINK, VenueTexts.facilityFor(Sport.ICE_HOCKEY, recCentre))
        assertEquals(VenueFacility.POOL, VenueTexts.facilityFor(Sport.DIVE, recCentre))
        assertNull(VenueTexts.facilityFor(Sport.RIDE, recCentre))
    }

    @Test
    fun anUnknownFacilityIsLeftOutAndNoneKnownReadsIndoorVenue() {
        val odd = SiteVenue(facilities = listOf("sauna"))
        assertEquals(emptyList(), VenueTexts.chips(odd))
        assertEquals(VenueTexts.kicker, VenueTexts.rowLine(odd))
        assertEquals(VenueGlyph.Roof, VenueTexts.leadGlyph(odd))
        assertEquals(VenueGlyph.Track, VenueTexts.glyph(VenueFacility.INDOOR_TRACK))
    }
}
