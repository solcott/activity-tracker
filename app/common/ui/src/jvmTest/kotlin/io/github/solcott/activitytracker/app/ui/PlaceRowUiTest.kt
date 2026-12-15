package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.amenity.AmenityTexts
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.RecordingUriHandler
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** The shared place row and the pinned selection card (DESIGN.md "Place row", "Map browse"). */
@OptIn(ExperimentalTestApi::class)
class PlaceRowUiTest {
    @Test
    fun aRowReadsItsNameLineAndDistanceAndShowsItsControl() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                PlaceRow(
                    AppText.written("Ridge Trail"),
                    AppText.written("1.00 km · Ride"),
                    mark = BrowseMark.Line(null),
                    value = MapBrowseTexts.awayParts(120, UnitSystem.Metric),
                    control = { Text("Star") },
                )
            }
        }
        onNodeWithText("Ridge Trail").assertIsDisplayed()
        onNodeWithText("1.00 km · Ride").assertIsDisplayed()
        onNodeWithText("0.12").assertIsDisplayed()
        onNodeWithText("km away").assertIsDisplayed()
        onNodeWithText("Star").assertIsDisplayed()
    }

    @Test
    fun aCavesRingHoldsTheLineArrowAndAnOrdinarySitesDoesNot() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                Column {
                    PlaceRow(AppText.written("Devil's Eye"), AppText.written("Cave · Dive site"), mark = BrowseMark.Site(overhead = true))
                    PlaceRow(AppText.written("Shag Rock"), AppText.written("Within 150 m"), mark = BrowseMark.Site())
                }
            }
        }
        onAllNodesWithTag(TestTags.PLACE_MARK_SITE, useUnmergedTree = true).assertCountEquals(2)
        onAllNodesWithTag(TestTags.PLACE_MARK_LINE_ARROW, useUnmergedTree = true).assertCountEquals(1)
        onNodeWithText("Cave · Dive site").assertIsDisplayed()
    }

    /** sites/crags: a crag's row takes the sandstone swatch, a boulder field's too, its line the kicker and area. */
    @Test
    fun aCragsRowTakesTheCragSwatch() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                Column {
                    PlaceRow(
                        AppText.written("Left Flank"),
                        AppText.written("Sport · Trad · Crag · Red River Gorge"),
                        mark = BrowseMark.Crag(boulder = false),
                    )
                    PlaceRow(AppText.written("Horse Pens 40"), AppText.written("Bouldering"), mark = BrowseMark.Crag(boulder = true))
                }
            }
        }
        onAllNodesWithTag(TestTags.PLACE_MARK_CRAG, useUnmergedTree = true).assertCountEquals(2)
        onAllNodesWithTag(TestTags.PLACE_MARK_SITE, useUnmergedTree = true).assertCountEquals(0)
        onNodeWithText("Sport · Trad · Crag · Red River Gorge").assertIsDisplayed()
    }

    /** sites/venues: a venue's row takes the steel swatch with its lead facility's glyph, its line its facilities. */
    @Test
    fun aVenuesRowTakesTheSteelSwatch() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                Column {
                    PlaceRow(
                        AppText.written("Momentum Millcreek"),
                        VenueTexts.rowLine(SiteVenue(facilities = listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING))),
                        mark = BrowseMark.Venue(VenueGlyph.Hold),
                    )
                    PlaceRow(
                        AppText.written("Momentum Ice Arena"),
                        VenueTexts.rowLine(SiteVenue(facilities = listOf(VenueFacility.ICE_RINK))),
                        mark = BrowseMark.Venue(VenueGlyph.Skate),
                    )
                }
            }
        }
        onAllNodesWithTag(TestTags.PLACE_MARK_VENUE, useUnmergedTree = true).assertCountEquals(2)
        onAllNodesWithTag(TestTags.PLACE_MARK_SITE, useUnmergedTree = true).assertCountEquals(0)
        onNodeWithText("Climbing walls · Bouldering").assertIsDisplayed()
        onNodeWithText("Ice rink").assertIsDisplayed()
    }

    /** sites/water-spots: a surf or swim spot's row takes the sea-glass swatch with its glyph, its line the kicker and break or water. */
    @Test
    fun aSpotsRowTakesTheWaterSwatch() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                Column {
                    PlaceRow(
                        AppText.written("Ala Moana Bowls"),
                        AppText.written("Surf · Kite · Spot · Reef"),
                        mark = BrowseMark.Water(SpotGlyph.Wave),
                    )
                    PlaceRow(
                        AppText.written("Sparks Lake Cove"),
                        AppText.written("Swim spot · Lake"),
                        mark = BrowseMark.Water(SpotGlyph.Swim),
                    )
                }
            }
        }
        onAllNodesWithTag(TestTags.PLACE_MARK_WATER, useUnmergedTree = true).assertCountEquals(2)
        onAllNodesWithTag(TestTags.PLACE_MARK_SITE, useUnmergedTree = true).assertCountEquals(0)
        onNodeWithText("Swim spot · Lake").assertIsDisplayed()
    }

    /** places/amenities: an amenity's row takes the neutral tile holding its kind's glyph, one per kind. */
    @Test
    fun anAmenitysRowTakesTheNeutralTile() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                Column {
                    AmenityGlyph.entries.forEach { glyph ->
                        PlaceRow(AppText.written(glyph.name), AppText.written("Seasonal"), mark = BrowseMark.Amenity(glyph))
                    }
                }
            }
        }
        onAllNodesWithTag(TestTags.PLACE_MARK_AMENITY, useUnmergedTree = true).assertCountEquals(AmenityGlyph.entries.size)
        onAllNodesWithTag(TestTags.PLACE_MARK_SITE, useUnmergedTree = true).assertCountEquals(0)
    }

    /** places/amenities: the pinned card's amenity form shows the lines and Directions, which opens the maps, and no Open. */
    @Test
    fun theAmenityCardOffersDirectionsAndNoOpen() = runComposeUiTest {
        val links = RecordingUriHandler()
        val row = AmenitySamples.browse().first()
        val calls = mutableListOf<String>()
        setContent {
            AppPreview(width = null, uriHandler = links) {
                BrowseSelectionCard(AmenityTexts.selection(row), onClear = { calls += "clear" }, onOpen = { calls += "open" })
            }
        }
        onNodeWithText("Rim Trailhead parking").assertIsDisplayed()
        onNodeWithText("Fee", substring = true).assertIsDisplayed()
        onNodeWithTag(TestTags.AMENITY_DIRECTIONS).performClick()
        onNodeWithContentDescription("Clear selection").performClick()
        assertEquals(listOf(row.directionsUrl), links.opened)
        assertEquals(listOf("clear"), calls)
    }

    @Test
    fun theCardsOpenAndClearCallBack() = runComposeUiTest {
        val calls = mutableListOf<String>()
        val selection =
            BrowseSelection(
                mark = BrowseMark.Site(),
                name = AppText.written("Shag Rock"),
                line = AppText.written("Within 150 m of its centre"),
                figures = persistentListOf(MapBrowseTexts.awayFigure(3100, UnitSystem.Metric)),
                openLabel = AppText.named("map_browse_open_dive_site"),
            )
        setContent {
            AppPreview(width = null) { BrowseSelectionCard(selection, onClear = { calls += "clear" }, onOpen = { calls += "open" }) }
        }
        onNodeWithTag(TestTags.BROWSE_SELECTION).assertIsDisplayed()
        onNodeWithText("Shag Rock").assertIsDisplayed()
        onNodeWithText("Away").assertIsDisplayed()
        onNodeWithText("Open dive site").performClick()
        onNodeWithContentDescription("Clear selection").performClick()
        assertEquals(listOf("open", "clear"), calls)
    }

    @Test
    fun noSelectionShowsNoCard() = runComposeUiTest {
        setContent { AppPreview(width = null) { BrowseSelectionCard(null, onClear = {}, onOpen = {}) } }
        onNodeWithTag(TestTags.BROWSE_SELECTION).assertDoesNotExist()
    }
}
