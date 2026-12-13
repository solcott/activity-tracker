package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.segment.WaterStepper
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A water spot's sign, Conditions cells, sheet and rows (sites/water-spots): Ala Moana Bowls, the kite beach, the swim spot under an
 * advisory and a spot with nothing current.
 */
class SpotPageTextsTest {
    private val metric = UnitSystem.Metric

    @Test
    fun alaMoanaBowlsSignsTheWaveOverReefAndItsSurfers() {
        val sign = assertNotNull(SiteSamples.surfSpot.sign(metric))
        assertEquals(PlaceSignLook.Water, sign.look)
        assertEquals(SpotGlyph.Wave, sign.spot?.glyph)
        assertEquals(AppText.named("surf_break_reef"), sign.spot?.word)
        assertEquals(
            AppText.dotted(listOf(AppText.named("water_sport_surf"), AppText.named("water_sport_kite"), AppText.named("spot_kind_spot"))),
            sign.kicker,
        )
        assertEquals(
            listOf("summit_figure_visits", "summit_figure_this_year", "spot_figure_surfers"),
            sign.figures.map { (it.label as AppText.Named).name },
        )
        val card = assertNotNull(SiteSamples.surfSpot.reports.card)
        assertEquals(
            listOf("spot_group_size", "spot_group_surface", "spot_group_wind", "spot_group_water"),
            card.cells.map {
                (it.label as AppText.Named).name
            },
        )
        assertEquals(AppText.named("spot_condition_waistChest"), card.cells[0].value)
        assertEquals(3, card.cells[0].count)
        assertEquals(160, card.cells[3].temperature)
        assertTrue(card.offersReport)
    }

    @Test
    fun aKiteBeachTakesTheKiteAndRiders() {
        val sign = assertNotNull(SiteSamples.kiteSpot.sign(metric))
        assertEquals(SpotGlyph.Kite, sign.spot?.glyph)
        assertEquals(AppText.named("spot_figure_riders"), sign.figures.last().label)
        val site = assertNotNull(SiteSamples.kiteSpot.content.data)
        assertEquals(BrowseMark.Water(SpotGlyph.Kite), SiteBrowseTexts.mark(site))
    }

    @Test
    fun aSwimSpotUnderAnAdvisoryReadsAdvisoryAndListsItsHazards() {
        val state = SiteSamples.swimAdvisory
        val sign = assertNotNull(state.sign(metric))
        assertEquals(SpotGlyph.Swim, sign.spot?.glyph)
        assertEquals(AppText.named("spot_status_advisory"), sign.status?.text)
        val card = assertNotNull(state.reports.card)
        assertTrue(assertNotNull(card.official).closed, "the advisory takes the error container")
        assertEquals(
            listOf("spot_group_water", "spot_group_surface", "spot_group_hazards"),
            card.cells.map {
                (it.label as AppText.Named).name
            },
        )
        assertEquals(AppText.named("spot_condition_algae"), card.cells[2].value)
        assertEquals(2, card.tags.size, "Algae and Jellyfish")
    }

    @Test
    fun aSpotWithNothingCurrentShowsItsLastReportAndNoCells() {
        val card = assertNotNull(SiteSamples.spotNoReports.reports.card)
        assertTrue(card.cells.isEmpty())
        assertEquals(AppText.named("spot_conditions_none"), card.empty)
        assertNotNull(card.emptyDetail)
        assertFalse(card.offersReport)
    }

    @Test
    fun aSingleChoiceGroupKeepsOneAnswerAndHazardsKeepMany() {
        val waist = SpotPageTexts.toggled(emptySet(), SiteCondition.WAIST_CHEST)
        assertEquals(setOf(SiteCondition.HEAD_HIGH), SpotPageTexts.toggled(waist, SiteCondition.HEAD_HIGH))
        val hazards = SpotPageTexts.toggled(setOf(SiteCondition.ALGAE), SiteCondition.CURRENT)
        assertEquals(setOf(SiteCondition.ALGAE, SiteCondition.CURRENT), hazards)
        assertEquals(4, SpotPageTexts.groups(SiteKind.SURF, emptySet()).size)
        assertEquals(2, SpotPageTexts.groups(SiteKind.SWIM, emptySet()).size)
    }

    @Test
    fun theWaterStepsByWholeDegreesInTheViewersUnits() {
        assertEquals(160, WaterStepper(null).stepped(up = true, metric), "the first step gives the start")
        assertEquals(170, WaterStepper(160).stepped(up = true, metric))
        // 16 °C is 60.8 °F: a step up goes to 62 °F, about 16.7 °C.
        assertEquals(167, WaterStepper(160).stepped(up = true, UnitSystem.Imperial))
        assertEquals(400, WaterStepper(400).stepped(up = true, metric), "held within the record's range")
        assertNull(WaterStepper(null).tenthsCelsius)
    }

    @Test
    fun everyNameTheSpotPageChoosesHasItsString() {
        val states =
            listOf(SiteSamples.surfSpot, SiteSamples.kiteSpot, SiteSamples.swimSpot, SiteSamples.swimAdvisory, SiteSamples.spotNoReports)
        val texts =
            states.flatMap { state ->
                val sign = assertNotNull(state.sign(metric))
                val site = assertNotNull(state.content.data)
                val card = state.reports.card
                listOfNotNull(sign.kicker, sign.status?.text, sign.spot?.word, sign.spot?.spoken, card?.leadLine, card?.empty) +
                    sign.figures.flatMap { listOfNotNull(it.value, it.label, it.detail) } +
                    card?.tags.orEmpty() +
                    card?.cells.orEmpty().flatMap { listOf(it.label, it.shown(metric), it.spoken(metric)) } +
                    state.spotAbout +
                    listOf(SiteBrowseTexts.line(site, metric), SiteTexts.visitsHeading(site.kind), SiteTexts.noVisits(site.kind))
            } +
                SpotPageTexts.question +
                SpotPageTexts.notice +
                WaterStepper(null).shown(metric) +
                SpotPageTexts.groups(SiteKind.SURF, emptySet()).flatMap { listOf(it.title) + it.toggles.map { t -> t.label } } +
                SpotPageTexts.groups(SiteKind.SWIM, emptySet()).flatMap { it.toggles.map { t -> t.label } }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
