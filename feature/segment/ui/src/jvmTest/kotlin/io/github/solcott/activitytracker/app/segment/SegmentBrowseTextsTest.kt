package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.location.SegmentDirection
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** What segment browse lists and says, and a segment's credit (segments/segment-browse, dev/shared-display-text). */
class SegmentBrowseTextsTest {
    @Test
    fun theSportChipNamesEachGroupOrAll() {
        assertEquals(SegmentBrowseTexts.allSports, SegmentBrowseTexts.sportChoice(null))
        assertEquals(SegmentBrowseTexts.sport("ride"), SegmentBrowseTexts.sportChoice("ride"))
    }

    @Test
    fun theListShowsWhatTheBrowseStateCallsFor() {
        assertEquals(BrowseList.Area, SegmentBrowseSamples.loaded.browse.listShows())
        assertEquals(BrowseList.Names, SegmentBrowseSamples.nameResults.browse.listShows())
        assertEquals(BrowseList.Locating, SegmentBrowseSamples.locating.browse.listShows())
        assertEquals(BrowseList.Nowhere, SegmentBrowseSamples.nowhere.browse.listShows())
        assertEquals(BrowseList.TooWide, SegmentBrowseSamples.tooWide.browse.listShows())
        assertNull(SegmentBrowseTexts.message(BrowseList.Area))
        assertEquals(AppText.named("segment_browse_zoom_in"), SegmentBrowseTexts.message(BrowseList.TooWide))
    }

    @Test
    fun noMatchHereOffersSearchingEverywhere() {
        val here = SegmentBrowseSamples.nothingHere
        assertTrue(here.browse.offersScope)
        assertTrue(here.browse.offersSearchEverywhere)
        assertEquals(AppText.named("segment_browse_no_results_here", AppText.written("hog")), SegmentBrowseTexts.noResults(here))
        val everywhere = here.copy(browse = here.browse.copy(scope = NameScope.Everywhere))
        assertFalse(everywhere.browse.offersSearchEverywhere)
        assertEquals(AppText.named("segment_browse_no_results", AppText.written("hog")), SegmentBrowseTexts.noResults(everywhere))
        assertFalse(SegmentBrowseSamples.loaded.browse.offersScope)
    }

    @Test
    fun aRunReadsItsLengthTypeAndHowFarAway() {
        val run = SegmentBrowseSamples.runs.first()
        val segment = (run.row as BrowseRow.Group).group.shown
        val units = UnitSystem.Metric
        assertEquals(
            AppText.named(
                "segment_browse_details",
                AppText.named(
                    "segment_browse_details",
                    StatText.distance(segment.distanceMeters.toDouble(), units),
                    SegmentTexts.type(segment.record.sport, segment.record.kind),
                ),
                AppText.named("segment_browse_away", StatText.distance(run.metersAway.toDouble(), units)),
            ),
            SegmentBrowseTexts.details(run, units),
        )
    }

    @Test
    fun aRoutesRowDropsItsDirectionWhenItRunsBothWays() {
        assertEquals("Ann's", SegmentGroupRow.displayName("Ann's (eastbound)", bothWays = true))
        assertEquals("Ridge Loop", SegmentGroupRow.displayName("Ridge Loop (counterclockwise)", bothWays = true))
        assertEquals(
            "Ann's: Lupine Hiking ↔ Potato Hill",
            SegmentGroupRow.displayName("Ann's: Lupine Hiking → Potato Hill", bothWays = true),
        )
        assertEquals("Oak: Fire Road 3 → Pine", SegmentGroupRow.displayName("Oak: Fire Road 3 → Pine", bothWays = false), "one way")
        assertEquals("Ann's (eastbound)", SegmentGroupRow.displayName("Ann's (eastbound)", bothWays = false))
        assertEquals("Wiggly Woods", SegmentGroupRow.displayName("Wiggly Woods", bothWays = true), "a renamed one as it is")
        assertEquals("Bridge (old)", SegmentGroupRow.displayName("Bridge (old)", bothWays = true), "not a direction")
        assertEquals("A → B → C", SegmentGroupRow.displayName("A → B → C", bothWays = true))
    }

    @Test
    fun aSegmentGroupsRowListsItsTypesAndBothWays() {
        val ann = SegmentGroupRow.groupOf(SegmentBrowseSamples.annsWhole)
        assertEquals(AppText.written("Ann's"), SegmentBrowseTexts.groupName(ann))
        val units = UnitSystem.Metric
        assertEquals(
            AppText.named(
                "segment_browse_details",
                AppText.named(
                    "segment_browse_details",
                    StatText.distance(ann.shown.distanceMeters.toDouble(), units),
                    AppText.joined(listOf("ride", "run", "hike").map(SegmentTexts::sportGroup))!!,
                ),
                AppText.named("segment_browse_both_ways"),
            ),
            SegmentBrowseTexts.details(ann, units),
        )
    }

    /** [name]'s segments of [sports], each both ways along one line, as one segment group. */
    private fun bothWays(name: String, vararg sports: String): SegmentGroupRow {
        val back = SegmentGeometry.encodePolyline(SegmentGeometry.decodePolyline(Fixed.POLYLINE).orEmpty().reversed())
        val members = sports.flatMap { sport ->
            listOf(Fixed.POLYLINE, back).mapIndexed { i, line ->
                fakeSegment("3k$sport$i", record = fakeSegmentRecord(name, sport = sport, line = line), distanceMeters = 2_100)
            }
        }
        return SegmentGroupRow.groupOf(members.map { it.copy(group = members.first().uri) })
    }

    @Test
    fun aRowNamedBothWaysDoesntSayItAgain() {
        val units = UnitSystem.Metric
        val stretch = bothWays("Lupine Hiking → Potato Hill", "ride", "run")
        assertEquals(AppText.written("Lupine Hiking ↔ Potato Hill"), SegmentBrowseTexts.groupName(stretch))
        assertEquals(
            AppText.named(
                "segment_browse_details",
                StatText.distance(2_100.0, units),
                AppText.joined(listOf("ride", "run").map(SegmentTexts::sportGroup))!!,
            ),
            SegmentBrowseTexts.details(stretch, units),
            "the arrow says both ways",
        )
        val trail = bothWays("Ann's", "ride", "run")
        assertEquals(
            AppText.named("segment_browse_both_ways"),
            (SegmentBrowseTexts.details(trail, units) as AppText.Named).args.last(),
            "a name without the arrow still says it",
        )
    }

    @Test
    fun aOneWayClimbSaysUphillOnly() {
        val units = UnitSystem.Imperial
        val clarks = SegmentGroupRow.groupOf(listOf(SegmentBrowseSamples.clarksRide))
        assertEquals(AppText.written("Clarks"), SegmentBrowseTexts.groupName(clarks))
        assertEquals(
            AppText.named(
                "segment_browse_details",
                AppText.named(
                    "segment_browse_details",
                    StatText.distance(2_022.0, units),
                    SegmentTexts.type(SegmentSportGroup.RIDE, null),
                ),
                AppText.named("segment_one_way_uphill"),
            ),
            SegmentBrowseTexts.details(clarks, units),
        )
    }

    @Test
    fun aOneWayLineThatNeitherClimbsNorDescendsSaysItsHeading() {
        val flat = SegmentBrowseSamples.clarksRide.copy(elevationGain = null, elevationLoss = null)
        val row = SegmentGroupRow.groupOf(listOf(flat))
        val heading = SegmentDirection.of(SegmentGeometry.decodePolyline(flat.record.line)!!, null, null, flat.distanceMeters)
        assertTrue(heading != SegmentDirection.Uphill && heading != SegmentDirection.Downhill, "named by compass")
        assertTrue("segment_one_way_${heading.word}" in names(SegmentBrowseTexts.details(row, UnitSystem.Metric)))
    }

    @Test
    fun aServedClimbWinsOverFlatElevation() {
        // A flat piece of a trail that descends overall: the importer serves its trail's climb.
        val flat = SegmentBrowseSamples.clarksRide.copy(elevationGain = 4, elevationLoss = 9, climb = "downhill")
        val text = names(SegmentBrowseTexts.details(SegmentGroupRow.groupOf(listOf(flat)), UnitSystem.Metric))
        assertTrue("segment_one_way_downhill" in text, "$text")
    }

    @Test
    fun aOneWayTrailsRowSaysWhichWayAfterItsSport() {
        val units = UnitSystem.Imperial
        val row = BrowseRow.Path(SegmentBrowseSamples.rushTrail)
        val parts =
            listOf(
                AppText.named("path_kind_trail"),
                StatText.distance(7_564.0, units),
                AppText.joined(listOf(SegmentTexts.sportGroup("ride")))!!,
                AppText.named("segment_one_way_downhill"),
                AppText.Plural("path_segment_count", 21, persistentListOf(AppText.written("21"))),
            )
        assertEquals(
            parts.reduce { line, next -> AppText.named("segment_browse_details", line, next) },
            SegmentBrowseTexts.details(row, units),
        )
    }

    @Test
    fun aMixedTrailListsItsTwoWaySportsFirst() {
        val path = PathSamples.oneWay.content.data.path!!
        val sports = { list: List<String> -> AppText.joined(list.map(SegmentTexts::sportGroup))!! }
        assertEquals(
            AppText.named(
                "segment_browse_details",
                sports(listOf("run", "hike")),
                AppText.named("segment_sports_one_way_uphill", sports(listOf("ride"))),
            ),
            SegmentBrowseTexts.pathSports(path, path.sports),
        )
        assertEquals(sports(listOf("run")), SegmentBrowseTexts.pathSports(path, listOf("run")), "narrowed to a two-way sport, no wording")
        assertTrue(
            "segment_one_way_uphill" in names(SegmentBrowseTexts.pathSports(path, listOf("ride"))!!),
            "narrowed to the one-way sport",
        )
    }

    @Test
    fun theTrailPagesHeaderSaysWhichWay() {
        val path = PathSamples.oneWay.content.data.path!!
        val text = names(PathTexts.summary(path, UnitSystem.Metric))
        assertTrue("path_kind_trail" in text && "segment_sports_one_way_uphill" in text, "$text")
        val anns = names(PathTexts.summary(SegmentBrowseSamples.annsTrail, UnitSystem.Metric))
        assertTrue(anns.none { it.startsWith("segment_one_way") || it.startsWith("segment_sports_one_way") }, "a two-way trail: $anns")
    }

    @Test
    fun aMixedGroupNamesEachSportGroupsWay() {
        val units = UnitSystem.Metric
        val foot = SegmentBrowseSamples.clarksFoot
        val mixed = SegmentGroupRow.groupOf(foot + SegmentBrowseSamples.clarksRide.copy(group = foot.first().uri))
        val sports = { list: List<String> -> AppText.joined(list.map(SegmentTexts::sportGroup))!! }
        assertEquals(
            AppText.named(
                "segment_browse_details",
                StatText.distance(mixed.shown.distanceMeters.toDouble(), units),
                AppText.named(
                    "segment_browse_details",
                    AppText.named("segment_sports_both_ways", sports(listOf("run", "hike"))),
                    AppText.named("segment_sports_one_way_uphill", sports(listOf("ride"))),
                ),
            ),
            SegmentBrowseTexts.details(mixed, units),
        )
    }

    @Test
    fun clarksIsOneRowNamedClarks() {
        // segments/path-page: one line run and hiked both ways and ridden uphill only.
        val row = PathSamples.oneWay.groups.single()
        assertEquals(AppText.written("Clarks"), SegmentBrowseTexts.groupName(row))
        assertTrue("segment_sports_one_way_uphill" in names(SegmentBrowseTexts.details(row, UnitSystem.Imperial)))
    }

    @Test
    fun oneDirectionPublishedButNotOneWaySaysNothingOfDirection() {
        val eastOnly = SegmentGroupRow.groupOf(listOf(SegmentBrowseSamples.clarksFoot.first()))
        val text = names(SegmentBrowseTexts.details(eastOnly, UnitSystem.Metric))
        assertTrue(text.none { it.startsWith("segment_one_way") || it == "segment_browse_both_ways" }, "$text")
    }

    @Test
    fun anAlpineRunIsNeverLabelledOneWay() {
        val run = fakeSegment("3kpiste", record = fakeSegmentRecord("Upper Main", sport = SegmentSportGroup.ALPINE)).copy(oneWay = true)
        val text = names(SegmentBrowseTexts.details(SegmentGroupRow.groupOf(listOf(run)), UnitSystem.Metric))
        assertTrue(text.none { it.startsWith("segment_one_way") }, "$text")
    }

    @Test
    fun aRowNamedByClimbDropsItsDirection() {
        assertEquals("Clarks", SegmentGroupRow.displayName("Clarks (uphill)", bothWays = true))
        assertEquals("Clarks", SegmentGroupRow.displayName("Clarks (downhill)", bothWays = true))
    }

    @Test
    fun aTrailsRowSaysWhatItIsAndHowManySegments() {
        val trail = SegmentBrowseSamples.runs.last()
        val row = trail.row as BrowseRow.Path
        assertEquals(AppText.written("Ann's"), SegmentBrowseTexts.name(row))
        val units = UnitSystem.Metric
        val parts =
            listOf(
                AppText.named("path_kind_trail"),
                StatText.distance(8_690.0, units),
                AppText.joined(listOf("ride", "run", "hike").map(SegmentTexts::sportGroup))!!,
                AppText.Plural("path_segment_count", 2, persistentListOf(AppText.written("2"))),
                AppText.named("segment_browse_away", StatText.distance(trail.metersAway.toDouble(), units)),
            )
        assertEquals(
            parts.reduce { line, next -> AppText.named("segment_browse_details", line, next) },
            SegmentBrowseTexts.details(trail, units),
        )
        val road = SegmentBrowseSamples.runs[2].row as BrowseRow.Path
        assertEquals(AppText.named("path_kind_road"), SegmentBrowseTexts.kind(road))
    }

    @Test
    fun theMapDrawsTheSelectedRunLast() {
        val map = SegmentBrowseSamples.selected.browse.segmentsMap
        assertEquals(SegmentBrowseSamples.selected.browse.selected?.value, map.drawn.last().uri)
    }

    @Test
    fun aRowShowsItsLineFirstOnTouchAndOpensWithAPointer() {
        assertEquals(AppText.named("segment_browse_show_on_map"), MapBrowseTexts.rowAction(selected = false, touch = true))
        assertEquals(AppText.named("segment_browse_open"), MapBrowseTexts.rowAction(selected = true, touch = true))
        assertEquals(AppText.named("segment_browse_open"), MapBrowseTexts.rowAction(selected = false, touch = false))
    }

    @Test
    fun theHoveredRunIsDrawnHighlightedOnTop() {
        val state = SegmentBrowseSamples.loaded
        val hovered = state.areaRows.first().row.key.value
        assertEquals(hovered, state.browse.segmentsMap(hovered).drawn.last().uri)
    }

    @Test
    fun everyNameTheBrowseAndCreditTextsChooseHasItsString() {
        val state = SegmentBrowseSamples.nothingHere
        val texts =
            BrowseList.entries.mapNotNull(SegmentBrowseTexts::message) +
                NameScope.entries.map(MapBrowseTexts::scope) +
                state.sportChips.map { it.label } +
                listOf(null, *SnowKind.entries.toTypedArray()).map(SegmentBrowseTexts::snowChoice) +
                listOf(null, *SurfaceClass.entries.toTypedArray()).map(SegmentBrowseTexts::surfaceChoice) +
                SegmentBrowseSamples.runs.map { SegmentBrowseTexts.details(it, UnitSystem.Imperial) } +
                SegmentBrowseSamples.groupResults.results.items.map { SegmentBrowseTexts.details(it, UnitSystem.Imperial) } +
                listOf(
                    SegmentBrowseTexts.searchLabel,
                    SegmentBrowseTexts.allSports,
                    SegmentBrowseTexts.capped,
                    SegmentBrowseTexts.noneHere,
                    SegmentBrowseTexts.noResults(state),
                    SegmentBrowseTexts.noResults(state.copy(browse = state.browse.copy(scope = NameScope.Everywhere))),
                    MapBrowseTexts.searchEverywhere,
                    MapBrowseTexts.rowAction(selected = false, touch = true),
                    MapBrowseTexts.rowAction(selected = true, touch = true),
                ) +
                listOf(SegmentCredit.OpenStreetMap("ODbL"), SegmentCredit.Agency("PD", "USFS"), SegmentCredit.Agency("PD")).flatMap { credit
                    ->
                    SegmentCreditTexts.lines(credit).map { it.text }
                } +
                SegmentDirection.entries.flatMap { direction ->
                    listOf(AppText.named("segment_one_way_${direction.word}"), AppText.named("segment_sports_one_way_${direction.word}"))
                } +
                AppText.named("segment_sports_both_ways")
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun ridgeTrailsCardReadsItsLengthSegmentsAndAway() {
        val ridge = SegmentBrowseSamples.runs.first()
        val units = UnitSystem.Metric
        val card = SegmentBrowseTexts.selection(ridge.row, ridge.metersAway, units)
        assertEquals(SegmentBrowseTexts.name(ridge.row), card.name)
        assertEquals(ridge.row.rating, card.rating)
        assertFalse(card.isSite)
        assertEquals(AppText.named("map_browse_open_segment"), card.openLabel)
        assertEquals(
            listOf(
                MapBrowseTexts.lengthFigure((ridge.row as BrowseRow.Group).group.shown.distanceMeters.toDouble(), units),
                LabeledText(AppText.Plural("map_browse_figure_segments", 1, persistentListOf()), AppText.whole(1)),
                MapBrowseTexts.awayFigure(120, units),
            ),
            card.shownFigures,
        )
    }

    @Test
    fun aRoadsCardSaysRoadAndOpensTheRoad() {
        val pine = SegmentBrowseSamples.runs[2]
        val card = SegmentBrowseTexts.selection(pine.row, pine.metersAway, UnitSystem.Metric)
        assertEquals(AppText.written("Pine St"), card.name)
        assertEquals(AppText.named("map_browse_open_road"), card.openLabel)
        assertTrue("path_kind_road" in names(card.line))
        assertEquals(StatText.distance(3_200.0, UnitSystem.Metric), card.shownFigures.first().value)
    }

    @Test
    fun rushsCardSaysDownhillOnlyAndCountsItsSegments() {
        val card = SegmentBrowseTexts.selection(BrowseRow.Path(SegmentBrowseSamples.rushTrail), null, UnitSystem.Imperial)
        assertEquals(AppText.named("map_browse_open_trail"), card.openLabel)
        assertTrue(names(card.line).any { it.contains("downhill") }, "${card.line}")
        assertEquals(AppText.whole(21), card.shownFigures[1].value)
    }

    @Test
    fun aNameResultsCardLeavesOutAway() {
        val names = SegmentBrowseSamples.nameResults
        val state = names.copy(browse = names.browse.copy(selected = names.results.items.first().key))
        val card = checkNotNull(state.selection(UnitSystem.Metric))
        assertEquals(2, card.shownFigures.size)
        assertNull(SegmentBrowseSamples.nameResults.selection(UnitSystem.Metric))
    }

    @Test
    fun theSelectedAreaRowPinsItsCardAndTheHeadingCountsTheRows() {
        val state = SegmentBrowseSamples.selected
        val card = checkNotNull(state.selection(UnitSystem.Metric))
        assertEquals(SegmentBrowseTexts.name(SegmentBrowseSamples.runs[1].row), card.name)
        assertEquals(3, card.shownFigures.size)
        assertEquals(AppText.named("map_browse_heading_area", AppText.whole(SegmentBrowseSamples.runs.size)), state.heading)
        assertEquals(AppText.named("map_browse_heading_results"), SegmentBrowseSamples.nameResults.heading)
        assertNull(SegmentBrowseSamples.tooWide.heading)
        assertNull(SegmentBrowseSamples.loaded.selection(UnitSystem.Metric))
    }

    @Test
    fun aRowsLineLeavesTheDistanceToTrailIt() {
        val ridge = SegmentBrowseSamples.runs.first()
        assertEquals(SegmentBrowseTexts.details(ridge.row, UnitSystem.Metric), SegmentBrowseTexts.line(ridge, UnitSystem.Metric))
        assertEquals(
            ValueParts(AppText.written("0.12"), AppText.named("map_browse_km_away")),
            SegmentBrowseTexts.awayParts(120, UnitSystem.Metric),
        )
    }

    @Test
    fun eachChipNamesItsFilterAtTheFirstChoiceAndTheChoiceAfter() {
        val all = SegmentBrowseSamples.loaded
        assertEquals(AppText.named("segment_browse_chip_sport"), all.sportChipLabel)
        assertEquals(AppText.named("segment_browse_chip_surface"), all.secondChipLabel)
        assertFalse(all.sportChipNarrows)
        assertEquals(
            AppText.named("map_browse_chip_spoken", AppText.named("segment_browse_chip_sport"), SegmentBrowseTexts.allSports),
            all.sportChipSpoken,
        )
        val paved = SegmentBrowseSamples.paved
        assertEquals(AppText.named("segment_browse_surface_paved"), paved.secondChipLabel)
        assertTrue(paved.secondRowNarrows)
        val snow = SegmentBrowseSamples.skiAndSnowboard
        assertEquals(SegmentBrowseTexts.sportChip(snow.sport), snow.sportChipLabel)
        assertTrue(snow.sportChipNarrows)
        assertEquals(AppText.named("segment_browse_chip_snow"), snow.secondChipLabel)
        assertEquals(AppText.named("segment_browse_snow_all"), SegmentBrowseTexts.snowChoice(null))
        assertEquals(AppText.named("segment_browse_snow_nordic"), snow.copy(snow = SnowKind.NORDIC).secondChipLabel)
    }

    @Test
    fun everyNameTheSelectionAndChipsChooseHasItsString() {
        val units = UnitSystem.Imperial
        val texts =
            SegmentBrowseSamples.runs.flatMap { run ->
                val card = SegmentBrowseTexts.selection(run.row, run.metersAway, units)
                listOf(card.name, card.line, card.openLabel) + card.shownFigures.flatMap { listOf(it.label, it.value) }
            } +
                listOfNotNull(
                    SegmentBrowseSamples.loaded.sportChipLabel,
                    SegmentBrowseSamples.loaded.sportChipSpoken,
                    SegmentBrowseSamples.loaded.secondChipLabel,
                    SegmentBrowseSamples.loaded.secondChipSpoken,
                    SegmentBrowseSamples.skiAndSnowboard.secondChipLabel,
                    SegmentBrowseSamples.loaded.heading,
                    SegmentBrowseSamples.nameResults.heading,
                    MapBrowseTexts.clearSelection,
                    MapBrowseTexts.recenter,
                    SegmentBrowseTexts.snowChoice(null),
                    SegmentBrowseTexts.awayParts(120, units).unit,
                    SegmentBrowseTexts.awayParts(120, UnitSystem.Metric).unit,
                )
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
        val plurals = texts.filterIsInstance<AppText.Plural>().map { it.name }.distinct().filterNot { it in Res.allPluralStringResources }
        assertTrue(plurals.isEmpty(), "No plural for $plurals")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names) + listOfNotNull(text.fallback).flatMap(::names)
            else -> emptyList()
        }
}
