package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignGrades
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone

/** The crag page's sign, card and rows (sites/crags): Left Flank, closed Left Flank, a boulder field and a crag with no grades. */
class CragPageTextsTest {
    private val metric = UnitSystem.Metric

    @Test
    fun leftFlankSignsItsGradesAreaAndFigures() {
        val sign = assertNotNull(SiteSamples.crag.sign(metric))
        assertEquals(PlaceSignLook.Crag, sign.look)
        assertEquals(SignGrades(boulder = false, low = "5.10a", high = "5.13d"), sign.grades)
        assertEquals(AppText.written("Red River Gorge"), sign.subtitle)
        assertEquals(
            listOf("crag_figure_routes", "summit_figure_visits", "crag_figure_climbers"),
            sign.figures.map { (it.label as AppText.Named).name },
        )
        assertNull(sign.status)
        val card = assertNotNull(SiteSamples.crag.reports.card)
        assertEquals(AppText.named("crag_condition_seeping"), card.lead)
        assertTrue(card.offersReport)
        assertTrue(card.opensReports)
    }

    /** With nobody's report there is no list to open; an old one alone still has its list (sites/crags). */
    @Test
    fun theCardOpensAListOnlyOnceSomeoneReported() {
        val site = assertNotNull(SiteSamples.crag.content.data)
        val none = assertNotNull(CragPageTexts.card(site.copy(cragConditions = null), Fixed.NOW, TimeZone.UTC, canWrite = true))
        assertTrue(none.offersReport)
        assertFalse(none.opensReports)
        assertTrue(assertNotNull(SiteSamples.cragNoConditions.reports.card).opensReports)
    }

    @Test
    fun aClosedCragReadsClosedAndLeadsWithItsBand() {
        val state = SiteSamples.cragClosed
        assertTrue(state.closed)
        assertEquals(StatusKind.Closed, assertNotNull(state.sign(metric)).status?.kind)
        assertNotNull(assertNotNull(state.reports.card).official)
    }

    @Test
    fun aBoulderFieldCountsProblemsAndHasNoArea() {
        val sign = assertNotNull(SiteSamples.boulderField.sign(metric))
        assertTrue(assertNotNull(sign.grades).boulder)
        assertNull(sign.subtitle)
        assertEquals(AppText.named("crag_figure_problems"), sign.figures.first().label)
        val site = assertNotNull(SiteSamples.boulderField.content.data)
        assertEquals(BrowseMark.Crag(boulder = true), SiteBrowseTexts.mark(site))
        assertEquals(AppText.named("crag_kind_bouldering"), SiteBrowseTexts.line(site))
    }

    @Test
    fun aCragWithNoGradesShowsTheGlyphAloneAndItsLastReport() {
        val state = SiteSamples.cragNoConditions
        val sign = assertNotNull(state.sign(metric))
        assertNull(assertNotNull(sign.grades).low)
        assertTrue(sign.figures.none { (it.label as? AppText.Named)?.name == "crag_figure_routes" })
        val card = assertNotNull(state.reports.card)
        assertEquals(AppText.named("crag_conditions_none"), card.empty)
        assertNotNull(card.emptyDetail)
        assertFalse(card.offersReport, "the viewer hasn't climbed there")
        assertNull(SiteBrowseTexts.cragValue(assertNotNull(state.content.data)))
    }

    @Test
    fun everyNameTheCragPageChoosesHasItsString() {
        val states = listOf(SiteSamples.crag, SiteSamples.cragClosed, SiteSamples.boulderField, SiteSamples.cragNoConditions)
        val texts =
            states.flatMap { state ->
                val sign = assertNotNull(state.sign(metric))
                val site = assertNotNull(state.content.data)
                val card = state.reports.card
                listOfNotNull(sign.kicker, sign.subtitle, sign.status?.text, sign.grades?.spoken, card?.lead, card?.leadLine, card?.empty) +
                    sign.figures.flatMap { listOfNotNull(it.value, it.label, it.detail) } +
                    card?.tags.orEmpty() +
                    listOfNotNull(
                        SiteBrowseTexts.line(site),
                        SiteBrowseTexts.cragValue(site)?.value,
                        SiteBrowseTexts.cragValue(site)?.unit,
                    )
            } +
                CragPageTexts.question +
                CragPageTexts.notice +
                CragPageTexts.photosLimit +
                CragPageTexts.toggles(emptySet()).map { it.label }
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
