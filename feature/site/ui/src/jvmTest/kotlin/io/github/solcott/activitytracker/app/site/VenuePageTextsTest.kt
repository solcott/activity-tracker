package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.fixtures.fakeVenue
import io.github.solcott.activitytracker.app.fixtures.fakeVenueRecord
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignChip
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An indoor venue's sign, sheet and rows (sites/venues): the climbing gym, the rec centre, a yard pool and a venue never visited. */
class VenuePageTextsTest {
    private val metric = UnitSystem.Metric

    @Test
    fun theGymSignsTheRoofOverItsWallsAndOffersNoSportChoice() {
        val state = SiteSamples.venueGym
        val sign = assertNotNull(state.sign(metric))
        assertEquals(PlaceSignLook.Venue, sign.look)
        assertTrue(sign.showsRoof)
        assertEquals(AppText.named("venue_site_kind"), sign.kicker)
        assertEquals(
            listOf(
                SignChip(VenueGlyph.Hold, AppText.named("venue_facility_climbing")),
                SignChip(VenueGlyph.Hold, AppText.named("venue_facility_bouldering")),
            ),
            sign.chips,
        )
        assertEquals(
            listOf("summit_figure_visits", "summit_figure_this_year", "summit_figure_athletes"),
            sign.figures.map { (it.label as AppText.Named).name },
        )
        assertEquals(AppText.named("venue_your_sessions"), state.yourVisitsTitle)
        assertEquals(AppText.named("venue_your_sessions_count"), state.yourVisitFigures.first().label)
        assertEquals(listOf("climb"), state.sportRows.map { it.sport })
        assertNull(state.sportChoice)
    }

    @Test
    fun theRecCentreListsItsSportsByVisitsAndTakesAMenu() {
        val state = SiteSamples.venueRecCentre
        val rows = state.sportRows
        assertEquals(listOf("swim", "iceSkate", "iceHockey", "run", "curling"), rows.map { it.sport })
        assertEquals(AppText.named("venue_chip_pool_m", AppText.written("50")), rows[0].line)
        assertEquals(VenueGlyph.Pool, rows[0].glyph)
        assertEquals(AppText.named("venue_facility_iceRink"), rows[1].line)
        assertEquals(AppText.named("venue_facility_indoorTrack"), rows[3].line)
        val choice = assertNotNull(state.sportChoice)
        assertEquals(6, choice.options.size, "All and five sports")
        assertTrue(choice.narrows)
        assertFalse(state.sportSegmented, "five sports take a menu")
        assertEquals("venue_regulars_sport", (VenuePageTexts.regularsTitle("swim") as AppText.Named).name)
        assertEquals(AppText.named("venue_regulars"), VenuePageTexts.regularsTitle(null))
    }

    @Test
    fun aVenueNeverVisitedLeadsWithNoSessionsCard() {
        assertNull(SiteSamples.venueNoSessions.yourVisits)
        assertEquals(AppText.named("venue_visits_heading"), SiteTexts.visitsHeading(SiteSamples.venueNoSessions.kind))
    }

    @Test
    fun aYardPoolsRowAndMarkReadItsFacility() {
        val pool = fakeVenue("3kpool", fakeVenueRecord("Steiner", SiteVenue(listOf(VenueFacility.POOL), poolLength = 2_286)))
        assertEquals(AppText.named("venue_facility_pool"), SiteBrowseTexts.line(pool, metric))
        assertEquals(BrowseMark.Venue(VenueGlyph.Pool), SiteBrowseTexts.mark(pool))
        assertEquals(
            listOf(SignChip(VenueGlyph.Pool, AppText.named("venue_chip_pool_yd", AppText.written("25")))),
            VenueTexts.chips(pool.record.venue),
        )
    }

    @Test
    fun everyNameAVenueChoosesHasItsString() {
        val units = UnitSystem.entries
        val states = listOf(SiteSamples.venueGym, SiteSamples.venueRecCentre, SiteSamples.venueNoSessions)
        val texts =
            states.flatMap { state ->
                val sign = units.mapNotNull(state::sign)
                sign.flatMap { s -> listOf(s.kicker) + s.chips.map { it.word } + s.figures.flatMap { listOf(it.value, it.label) } } +
                    state.sportRows.flatMap { listOfNotNull(it.title, it.line, it.visits) } +
                    state.sportChoice?.options.orEmpty().map { it.label } +
                    state.yourVisitFigures.flatMap { listOf(it.value, it.label) } +
                    listOf(state.yourVisitsTitle, SiteTexts.visitsHeading(state.kind), SiteTexts.noVisits(state.kind))
            } +
                listOf(
                    VenuePageTexts.sportsTitle,
                    VenuePageTexts.sportChoiceLabel,
                    VenuePageTexts.allRegulars,
                    VenuePageTexts.regularsNone,
                    VenuePageTexts.regularsTitle(null),
                    VenuePageTexts.regularsTitle("swim"),
                    AppText.named("venue_sport_menu", AppText.named("venue_sport_all")),
                    AppText.named("post_card_venue", AppText.written("Gym")),
                )
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Written,
            is AppText.Zone,
            is AppText.Time -> emptyList()
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
        }
}
