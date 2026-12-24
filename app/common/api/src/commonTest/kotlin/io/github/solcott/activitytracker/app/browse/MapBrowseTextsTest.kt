package io.github.solcott.activitytracker.app.browse

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The heading, the distance parts and the pinned card's figures map browse shows (segments/segment-browse, sites/site-browse). */
class MapBrowseTextsTest {
    @Test
    fun theHeadingCountsAnAreaAndNamesResults() {
        assertEquals(AppText.named("map_browse_heading_area", AppText.whole(12)), MapBrowseTexts.heading(BrowseList.Area, 12))
        assertEquals(AppText.named("map_browse_heading_results"), MapBrowseTexts.heading(BrowseList.Names, 3))
        assertEquals(AppText.named("map_browse_heading_area_unknown"), MapBrowseTexts.heading(BrowseList.Area, null), "still loading")
        assertNull(MapBrowseTexts.heading(BrowseList.Locating, 0))
        assertNull(MapBrowseTexts.heading(BrowseList.Nowhere, 0))
        assertNull(MapBrowseTexts.heading(BrowseList.TooWide, 0))
    }

    @Test
    fun distancesSplitTheirValueFromTheirUnit() {
        assertEquals(
            ValueParts(AppText.written("0.12"), AppText.named("map_browse_km_away")),
            MapBrowseTexts.awayParts(120, UnitSystem.Metric),
        )
        assertEquals(
            ValueParts(AppText.written("1.00"), AppText.named("map_browse_mi_away")),
            MapBrowseTexts.awayParts(1_609, UnitSystem.Imperial),
        )
        assertEquals(
            ValueParts(AppText.written("2.10"), AppText.named("unit_symbol_km")),
            MapBrowseTexts.lengthParts(2_100.0, UnitSystem.Metric),
        )
    }

    @Test
    fun theFiguresReadValueOverLabel() {
        assertEquals(
            LabeledText(AppText.named("map_browse_figure_length"), StatText.distance(1_000.0, UnitSystem.Metric)),
            MapBrowseTexts.lengthFigure(1_000.0, UnitSystem.Metric),
        )
        assertEquals(
            LabeledText(AppText.named("map_browse_figure_away"), StatText.distance(120.0, UnitSystem.Metric)),
            MapBrowseTexts.awayFigure(120, UnitSystem.Metric),
        )
    }

    @Test
    fun aSelectionSaysWhetherItsASiteAndItsRating() {
        val site =
            BrowseSelection(BrowseMark.Site(), AppText.written("Shag Rock"), AppText.written("line"), openLabel = AppText.written("Open"))
        assertTrue(site.isSite)
        assertNull(site.rating)
        val line =
            BrowseSelection(
                BrowseMark.Line(null),
                AppText.written("Ridge Trail"),
                AppText.written("line"),
                persistentListOf(MapBrowseTexts.awayFigure(120, UnitSystem.Metric)),
                AppText.written("Open"),
            )
        assertFalse(line.isSite)
        assertEquals(listOf(MapBrowseTexts.awayFigure(120, UnitSystem.Metric)), line.shownFigures)
    }
}
