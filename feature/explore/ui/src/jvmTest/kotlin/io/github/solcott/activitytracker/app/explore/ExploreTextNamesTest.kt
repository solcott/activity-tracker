package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.segment.BrowseFilter
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.segment.SnowKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What Explore says and what its state decides, which both UIs ask (places/explore, dev/shared-display-text). */
class ExploreTextNamesTest {
    @Test
    fun everyNameExploreChoosesHasItsString() {
        val here = ExploreSamples.nothingHere
        val states = ExploreSamples.variants.values + ExploreSamples.riverVariants.values
        val texts =
            BrowseList.entries.mapNotNull(ExploreTexts::message) +
                NameScope.entries.map(MapBrowseTexts::scope) +
                (listOf(null) + ExploreKind.entries).flatMap { listOf(ExploreTexts.kind(it), ExploreTexts.noneHere(it)) } +
                states.flatMap { state ->
                    listOfNotNull(state.heading) +
                        state.kindChips.map { it.label } +
                        state.filterMenus.flatMap { menu -> listOf(menu.label, menu.spoken) + menu.shownChoices.map { it.label } }
                } +
                states.flatMap { state -> UnitSystem.entries.flatMap { state.placeTexts(it) } } +
                listOf(
                    ExploreTexts.searchLabel,
                    ExploreTexts.capped,
                    ExploreTexts.noResults(here),
                    ExploreTexts.noResults(here.everywhere()),
                    MapBrowseTexts.searchEverywhere,
                    MapBrowseTexts.clearSelection,
                    MapBrowseTexts.recenter,
                    MapBrowseTexts.rowAction(selected = false, touch = true),
                    MapBrowseTexts.rowAction(selected = true, touch = true),
                )
        val strings = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in strings }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** Every text of a state's rows and card. */
    private fun ExploreState.placeTexts(units: UnitSystem): List<AppText> =
        (areaPlaces + results.items.map { FoundPlace(it, null) }).flatMap { (place, away) ->
            listOfNotNull(ExploreTexts.name(place), ExploreTexts.line(place, units), ExploreTexts.lineEnd(place)?.text) +
                listOfNotNull(ExploreTexts.value(place, away, units)).flatMap { listOf(it.value, it.unit) }
        } + selection(units)?.let { card -> card.shownFigures.flatMap { listOf(it.label, it.value) } + card.openLabel }.orEmpty()

    private fun ExploreState.everywhere() = copy(browse = browse.copy(scope = NameScope.Everywhere))

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }

    @Test
    fun everySiteKindIsUnderOneChip() {
        assertEquals(SiteKind.all.sorted(), ExploreKind.entries.flatMap { it.siteKinds }.sorted())
        assertEquals(emptyList(), ExploreKind.TRAILS.siteKinds, "trails and roads aren't sites")
        assertEquals(listOf(null) + ExploreKind.entries, ExploreSamples.loaded.kindChips.map { it.kind })
    }

    @Test
    fun theListShowsWhatTheMapCallsFor() {
        assertEquals(BrowseList.Area, ExploreSamples.loaded.browse.listShows())
        assertEquals(BrowseList.Names, ExploreSamples.nameResults.browse.listShows())
        assertEquals(BrowseList.Locating, ExploreSamples.locating.browse.listShows())
        assertEquals(BrowseList.Nowhere, ExploreSamples.nowhere.browse.listShows())
        assertEquals(BrowseList.TooWide, ExploreSamples.tooWide.browse.listShows())
        assertNull(ExploreTexts.message(BrowseList.Area))
        assertEquals(AppText.named("explore_zoom_in"), ExploreTexts.message(BrowseList.TooWide))
    }

    @Test
    fun noMatchHereOffersSearchingEverywhere() {
        val here = ExploreSamples.nothingHere
        assertTrue(here.browse.offersScope)
        assertTrue(here.browse.offersSearchEverywhere)
        assertEquals(AppText.named("explore_no_results_here", AppText.written("hog")), ExploreTexts.noResults(here))
        assertFalse(here.everywhere().browse.offersSearchEverywhere)
        assertEquals(AppText.named("explore_no_results", AppText.written("hog")), ExploreTexts.noResults(here.everywhere()))
        assertFalse(ExploreSamples.loaded.browse.offersScope, "nothing typed, nowhere to choose")
    }

    @Test
    fun theHeadingCountsTheAreasPlaces() {
        assertEquals(AppText.named("map_browse_heading_area", AppText.whole(ExploreSamples.places.size)), ExploreSamples.loaded.heading)
        assertEquals(AppText.named("map_browse_heading_results"), ExploreSamples.nameResults.heading)
        assertNull(ExploreSamples.tooWide.heading)
    }

    @Test
    fun onlyTrailsOfferASportAndEachMenuNamesItsChoice() {
        assertEquals(emptyList(), ExploreSamples.loaded.filterMenus, "All")
        assertEquals(emptyList(), ExploreSamples.diveSites.filterMenus)

        val (sport, surface) = ExploreSamples.trails.filterMenus
        assertEquals(AppText.named("segment_browse_chip_sport"), sport.label, "the filter's name while it narrows nothing")
        assertFalse(sport.narrows)
        assertEquals(
            AppText.named("map_browse_chip_spoken", AppText.named("segment_browse_chip_sport"), SegmentBrowseTexts.sportChip(null)),
            sport.spoken,
        )
        assertEquals(AppText.named("segment_browse_chip_surface"), surface.label)

        val (ride, paved) = ExploreSamples.rideOnPaved.filterMenus
        assertEquals(SegmentBrowseTexts.sportChip(BrowseSport.RIDE), ride.label)
        assertEquals(AppText.named("segment_browse_surface_paved"), paved.label)
        assertTrue(ride.narrows && paved.narrows)

        assertEquals(AppText.named("segment_browse_chip_snow"), ExploreSamples.snow.filterMenus[1].label)
        val nordic = ExploreSamples.snow.copy(filter = BrowseFilter(sport = BrowseSport.SNOW, snow = SnowKind.NORDIC))
        assertEquals(AppText.named("segment_browse_snow_nordic"), nordic.filterMenus[1].label)
        assertEquals(1, ExploreSamples.snowmobile.filterMenus.size, "no second chip")
    }

    @Test
    fun aRowShowsItsPlaceFirstOnTouchAndOpensWithAPointer() {
        assertEquals(AppText.named("segment_browse_show_on_map"), MapBrowseTexts.rowAction(selected = false, touch = true))
        assertEquals(AppText.named("segment_browse_open"), MapBrowseTexts.rowAction(selected = true, touch = true))
        assertEquals(AppText.named("segment_browse_open"), MapBrowseTexts.rowAction(selected = false, touch = false))
    }

    @Test
    fun theChosenPlaceHasItsCardWithAwayOnlyFromTheArea() {
        val card = assertNotNull(ExploreSamples.selectedTrail.selection(UnitSystem.Metric))
        assertEquals(AppText.written("Ann's"), card.name)
        assertEquals(3, card.shownFigures.size)
        assertTrue(card.shownFigures.any { it.label == AppText.named("map_browse_figure_away") })

        val named = assertNotNull(ExploreSamples.selectedNameResult.selection(UnitSystem.Metric))
        assertTrue(named.shownFigures.none { it.label == AppText.named("map_browse_figure_away") }, "a name result doesn't say how far")

        assertNull(ExploreSamples.loaded.selection(UnitSystem.Metric))
        assertNotNull(ExploreSamples.selectedOffTheMap.selection(UnitSystem.Metric), "kept while the map moves off it")
    }

    @Test
    fun aNameResultTrailsNothingAndAnAreasPlaceHowFar() {
        val place = ExploreSamples.wreck.place
        assertEquals(
            ValueParts(AppText.written("0.48"), AppText.named("map_browse_km_away")),
            ExploreTexts.value(place, 480, UnitSystem.Metric),
        )
        assertNull(ExploreTexts.value(place, null, UnitSystem.Metric))
    }

    @Test
    fun theMapDrawsTheChosenOrHoveredPlaceOnTop() {
        val chosen = ExploreSamples.selectedTrail
        assertEquals(ExploreSamples.anns.place.key.value, chosen.browse.segmentsMap.drawn.last().uri)
        val hovered = ExploreSamples.ridge.place.key.value
        assertEquals(hovered, ExploreSamples.loaded.browse.segmentsMap(hovered).drawn.last().uri)
    }

    @Test
    fun everySiteListedIsMarkedOnTheMapAndNoTrailIs() {
        val sites = ExploreSamples.loaded.areaPlaces.filter { it.place is ExplorePlace.Site }.map { it.place.key.value }
        assertEquals(sites, ExploreSamples.loaded.browse.shownPlaceMarks.map { it.uri })
    }
}
