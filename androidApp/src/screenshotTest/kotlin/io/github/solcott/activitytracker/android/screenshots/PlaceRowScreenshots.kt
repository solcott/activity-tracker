package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.amenity.AmenityTexts
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.explore.ExplorePlace
import io.github.solcott.activitytracker.app.explore.ExploreSamples
import io.github.solcott.activitytracker.app.explore.ExploreTexts
import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeCavernSite
import io.github.solcott.activitytracker.app.fixtures.fakeCrag
import io.github.solcott.activitytracker.app.fixtures.fakeCragClimbing
import io.github.solcott.activitytracker.app.fixtures.fakeCragRecord
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSite
import io.github.solcott.activitytracker.app.fixtures.fakeSpot
import io.github.solcott.activitytracker.app.fixtures.fakeSpotRecord
import io.github.solcott.activitytracker.app.fixtures.fakeSummit
import io.github.solcott.activitytracker.app.fixtures.fakeSurfWater
import io.github.solcott.activitytracker.app.fixtures.fakeSwimSpot
import io.github.solcott.activitytracker.app.fixtures.fakeVenue
import io.github.solcott.activitytracker.app.fixtures.fakeVenueRecord
import io.github.solcott.activitytracker.app.site.SiteBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BrowseSelectionContent
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The shared place row (DESIGN.md, Place row): browse's rows with their swatch and distance as value over unit, the selected one marked,
 * and a dive site with its ring.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun PlaceRows() {
    val units = UnitSystem.Metric
    ComponentPreview {
        Column {
            val runs = ExploreSamples.places.filter { it.place is ExplorePlace.Trail }
            runs.forEachIndexed { index, (place, metersAway) ->
                AppGroupRow(first = index == 0) {
                    PlaceRow(
                        ExploreTexts.name(place),
                        ExploreTexts.line(place, units),
                        Modifier.highlight(selected = index == 1, placement = HighlightPlacement.Fill)
                            .highlightInset(placement = HighlightPlacement.Fill),
                        mark = ExploreTexts.mark(place),
                        value = ExploreTexts.value(place, metersAway, units),
                    )
                }
            }
            val (site, metersAway) = ExploreSamples.wreck
            AppGroupRow(first = false) {
                PlaceRow(
                    ExploreTexts.name(site),
                    ExploreTexts.line(site, units),
                    Modifier.highlight(selected = false, placement = HighlightPlacement.Fill)
                        .highlightInset(placement = HighlightPlacement.Fill),
                    mark = BrowseMark.Site(),
                    value = ExploreTexts.value(site, metersAway, units),
                )
            }
        }
    }
}

/** A cave's and a cavern's rows (sites/cave-dive-sites): the line arrow in the ring, the type as the line, beside wrapped large text. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun CavePlaceRows() {
    val units = UnitSystem.Metric
    ComponentPreview {
        Column {
            listOf(fakeCaveSite(), fakeCavernSite()).forEachIndexed { index, cave ->
                AppGroupRow(first = index == 0) {
                    PlaceRow(
                        AppText.written(cave.currentName),
                        SiteBrowseTexts.line(cave),
                        Modifier.highlight(selected = false, placement = HighlightPlacement.Fill)
                            .highlightInset(placement = HighlightPlacement.Fill),
                        mark = SiteBrowseTexts.mark(cave),
                        value = SiteBrowseTexts.awayParts(400 + index * 900, units),
                    )
                }
            }
        }
    }
}

/** A crag's and a boulder field's rows (sites/crags): the sandstone swatch, the kicker and area, and the grades over the route count. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun CragPlaceRows() {
    ComponentPreview {
        Column {
            val boulders =
                fakeCrag(
                    "3kcrag2",
                    fakeCragRecord(
                        "Horse Pens 40",
                        fakeCragClimbing(listOf(ClimbingStyle.BOULDER), routes = 230, gradeMin = "V0", gradeMax = "V9", area = null),
                    ),
                )
            listOf(fakeCrag(), boulders).forEachIndexed { index, crag ->
                AppGroupRow(first = index == 0) {
                    PlaceRow(
                        AppText.written(crag.currentName),
                        SiteBrowseTexts.line(crag),
                        Modifier.highlight(selected = false, placement = HighlightPlacement.Fill)
                            .highlightInset(placement = HighlightPlacement.Fill),
                        mark = SiteBrowseTexts.mark(crag),
                        value = SiteBrowseTexts.cragValue(crag),
                    )
                }
            }
        }
    }
}

/** Water spots' rows (sites/water-spots): the sea-glass swatch holding the wave, kite or swimmer, and the kicker and break or water. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun SpotPlaceRows() {
    ComponentPreview {
        Column {
            val kite =
                fakeSpot(
                    "3kkite1",
                    fakeSpotRecord("Kanaha", water = fakeSurfWater(listOf(WaterSport.KITE, WaterSport.WINDSURF), SurfBreak.BEACH)),
                )
            val spots = listOf(fakeSpot(), kite, fakeSwimSpot())
            spots.forEachIndexed { index, spot ->
                AppGroupRow(first = index == 0) {
                    PlaceRow(
                        AppText.written(spot.currentName),
                        SiteBrowseTexts.line(spot),
                        Modifier.highlight(selected = false, placement = HighlightPlacement.Fill)
                            .highlightInset(placement = HighlightPlacement.Fill),
                        mark = SiteBrowseTexts.mark(spot),
                        value = SiteBrowseTexts.awayParts(600 + index * 1_400, UnitSystem.Metric),
                    )
                }
            }
        }
    }
}

/**
 * Indoor venues' rows among other places (sites/venues): a gym's hold, a pool's waves and a rink's skate on the steel swatch, each line its
 * facilities, beside a summit's granite, a dive site's ring and a crag's sandstone.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun VenuePlaceRows() {
    ComponentPreview {
        Column {
            val pool =
                fakeVenue("3kvenue3", fakeVenueRecord("Steiner Aquatic Center", SiteVenue(listOf(VenueFacility.POOL), poolLength = 2_286)))
            val rink = fakeVenue("3kvenue4", fakeVenueRecord("County Ice Center", SiteVenue(listOf(VenueFacility.ICE_RINK))))
            val places = listOf(fakeVenue(), pool, rink, fakeSummit(), fakeDiveSite(), fakeCrag())
            places.forEachIndexed { index, place ->
                AppGroupRow(first = index == 0) {
                    PlaceRow(
                        AppText.written(place.currentName),
                        SiteBrowseTexts.line(place),
                        Modifier.highlight(selected = false, placement = HighlightPlacement.Fill)
                            .highlightInset(placement = HighlightPlacement.Fill),
                        mark = SiteBrowseTexts.mark(place),
                        value = SiteBrowseTexts.awayParts(800 + index * 1_200, UnitSystem.Imperial),
                    )
                }
            }
        }
    }
}

/** Amenity rows (places/amenities): one per kind on land, its glyph in ink on the neutral tile, the kind's word and a distance along. */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 760, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 760, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun AmenityPlaceRows() {
    ComponentPreview { AmenityRows((AmenityGlyph.entries - RIVER_GLYPHS).toImmutableList(), selected = 2) }
}

/**
 * A river's amenity rows (segments/whitewater-sections): put-in, take-out, the two together, portage and an ungraded rapid by their glyphs,
 * and a graded rapid by its class numeral on the same tile.
 */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 460, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 460, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun RiverAmenityPlaceRows() {
    ComponentPreview { AmenityRows(RIVER_GLYPHS, selected = 0, gradedRapid = 4) }
}

/** The kinds that are a river's: drawn in a preview of their own. */
private val RIVER_GLYPHS =
    persistentListOf(AmenityGlyph.PutIn, AmenityGlyph.Egress, AmenityGlyph.PutInEgress, AmenityGlyph.Portage, AmenityGlyph.Rapid)

/** A card of one row per [glyphs], the [selected] one shaded, then a rapid of class [gradedRapid] when given. */
@Composable
private fun AmenityRows(glyphs: ImmutableList<AmenityGlyph>, selected: Int, gradedRapid: Int? = null) {
    val marks =
        glyphs.map { AmenityTexts.kind(it.kind) to BrowseMark.Amenity(it) } +
            listOfNotNull(gradedRapid?.let { AmenityTexts.kind(AmenityGlyph.Rapid.kind) to BrowseMark.Rapid(it) })
    Column {
        marks.forEachIndexed { index, (title, mark) ->
            AppGroupRow(first = index == 0) {
                PlaceRow(
                    title,
                    null,
                    Modifier.highlight(selected = index == selected, placement = HighlightPlacement.Fill)
                        .highlightInset(placement = HighlightPlacement.Fill),
                    mark = mark,
                    value = ValueParts(AppText.written("${index + 1}.2"), AppText.named("amenity_km_in")),
                )
            }
        }
    }
}

/** The browse card's amenity form (places/amenities): the car park's line, source and outlined Directions, and no Open. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun AmenitySelectionCard() {
    val selection = AmenityTexts.selection(AmenitySamples.browse().first())
    ComponentPreview {
        Surface(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), shape = MaterialTheme.shapes.large, shadowElevation = 3.dp) {
            BrowseSelectionContent(selection, onClear = {}, onOpen = {})
        }
    }
}

/** The card a map browse selection pins (DESIGN.md, Map browse): a trail's, with Length, Segments and Away, and Open trail. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun BrowseSelectionCards() {
    val selection = checkNotNull(ExploreSamples.selectedTrail.selection(UnitSystem.Metric))
    ComponentPreview {
        Surface(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), shape = MaterialTheme.shapes.large, shadowElevation = 3.dp) {
            BrowseSelectionContent(selection, onClear = {}, onOpen = {})
        }
    }
}

/**
 * Winter only rows (segments/winter-trails) at a phone's width and a narrow window's: a line that wraps breaks only after its dot, never
 * between the ❄ glyph and "Winter only".
 */
@PreviewTest
@Preview(name = "phone", widthDp = 400, heightDp = 420, device = SCREENSHOT_DEVICE)
@Preview(name = "narrow", widthDp = 300, heightDp = 520, device = SCREENSHOT_DEVICE)
@Preview(name = "wider", widthDp = 340, heightDp = 480, device = SCREENSHOT_DEVICE)
@Composable
private fun WinterPlaceRows() {
    val units = UnitSystem.Metric
    ComponentPreview {
        Column {
            val rows = ExploreSamples.winterValley.areaPlaces
            rows.forEachIndexed { index, (place, metersAway) ->
                AppGroupRow(first = index == 0) {
                    PlaceRow(
                        ExploreTexts.name(place),
                        ExploreTexts.line(place, units),
                        Modifier,
                        mark = ExploreTexts.mark(place),
                        value = ExploreTexts.value(place, metersAway, units),
                        lineEnd = ExploreTexts.lineEnd(place),
                    )
                }
            }
        }
    }
}
