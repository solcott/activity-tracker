package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.browse.PlaceLineEnd
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allDrawableResources
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Winter trails on the browse list, the Trail page and the Segment page (segments/segment-browse, segments/path-page,
 * segments/segment-page, segments/trail-attributes): Snow and Snowmobile choices, winter-only rows, the snowshoe kicker, and unranked or
 * absent efforts.
 */
@OptIn(ExperimentalTestApi::class)
class WinterTrailsTest {
    private val winter = PlaceLineEnd("ac_unit", "snowflake", AppText.named("trail_season_only_winter"))

    @Test
    fun snowBrowsesEveryKindOfSnowAndSnowmobileItsOwnGroup() {
        assertEquals(
            listOf(SegmentSportGroup.ALPINE, SegmentSportGroup.SKI, SegmentSportGroup.NORDIC, SegmentSportGroup.SLED),
            BrowseSport.SNOW.groups,
        )
        assertEquals(listOf(SegmentSportGroup.SNOWMOBILE), BrowseSport.SNOWMOBILE.groups)
        assertEquals(listOf(SegmentSportGroup.SLED), BrowseFilter(BrowseSport.SNOW, SnowKind.SLED).groups)
        assertEquals(BrowseSecondRow.NONE, BrowseSport.SNOWMOBILE.secondRow, "no surface on snowmobile trails")
        assertEquals(
            listOf(BrowseSport.HIKE, BrowseSport.SNOW, BrowseSport.SNOWMOBILE, BrowseSport.PADDLE, BrowseSport.MOTOR),
            BrowseSport.entries.drop(2),
            "Snowmobile sits between Snow and Paddle",
        )
        assertEquals(SnowKind.SLED, SnowKind.entries.last(), "Sled after Resort, Backcountry and Nordic")
    }

    @Test
    fun onlyRowsOpenInWinterAloneSaySo() {
        assertEquals(winter, SegmentBrowseTexts.lineEnd(BrowseRow.Path(BrowseRowSamples.corridor7)))
        assertNull(SegmentBrowseTexts.lineEnd(BrowseRow.Path(BrowseRowSamples.beaverCreek)), "a summer trail isn't marked")
        assertEquals(winter, SegmentBrowseTexts.lineEnd(BrowseRow.Path(BrowseRowSamples.mooseMeadow)))
        val sled = BrowseRow.Group(BrowseRowSamples.alone(BrowseRowSamples.sledRun))
        assertEquals(winter, SegmentBrowseTexts.lineEnd(sled), "a segment group whose every member is winter-only")
        assertFalse(SegmentBrowseTexts.winterOnly(BrowseRowSamples.annsRow))
    }

    @Test
    fun aSnowshoeRoutesKickerSaysSo() {
        assertEquals(
            AppText.dotted(
                AppText.dotted(AppText.named("path_kind_trail"), SegmentTexts.sportGroup(SegmentSportGroup.HIKE)),
                AppText.named("trail_use_snowshoe"),
            ),
            PathTexts.signKicker(BrowseRowSamples.mooseMeadow),
        )
        assertEquals(
            AppText.dotted(AppText.named("path_kind_trail"), SegmentTexts.sportGroup(SegmentSportGroup.HIKE)),
            PathTexts.signKicker(BrowseRowSamples.mooseMeadow.copy(trail = null)),
        )
    }

    @Test
    fun snowmobileAndSledSegmentsHaveNoBoards() {
        val snowmobile = SegmentSamples.snowmobile
        assertFalse(snowmobile.showsBoards)
        assertFalse(snowmobile.offersLeaderboard)
        assertTrue(snowmobile.showsEfforts)
        assertEquals(AppText.named("segment_your_rides"), snowmobile.effortsHeading)
        assertEquals(AppText.named("segment_snowmobile_unranked"), snowmobile.unrankedNote(UnitSystem.Metric))
        assertFalse(SegmentSamples.snowmobileNoRides.saysNoEfforts, "the note says enough alone")
        val sled = SegmentSamples.sled
        assertFalse(sled.showsBoards)
        assertFalse(sled.showsEfforts)
        assertNull(sled.unrankedNote(UnitSystem.Metric))
        assertTrue(SegmentSamples.loaded.offersLeaderboard)
        assertNull(SegmentSamples.loaded.unrankedNote(UnitSystem.Metric))
    }

    @Test
    fun everyWinterNameHasItsStringOrImage() {
        val texts =
            listOf(
                SegmentTexts.sportGroup(SegmentSportGroup.SLED),
                SegmentTexts.sportGroup(SegmentSportGroup.SNOWMOBILE),
                SegmentBrowseTexts.snowChoice(SnowKind.SLED),
                SegmentBrowseTexts.sportChip(BrowseSport.SNOW),
                PathTexts.snowshoeRoute,
                winter.text,
                AppText.named("trail_detail_use"),
                checkNotNull(SegmentPageTexts.unranked(SegmentSportGroup.SNOWMOBILE)),
            )
        val missing =
            texts.map { (it as AppText.Named).name }.filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
        assertTrue(winter.icon in Res.allDrawableResources)
    }

    @Test
    fun aSnowmobileSegmentListsItsRidesThenSaysTheyArentRanked() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.snowmobile) } }
        onNodeWithText("Your rides").assertExists()
        onNodeWithText("Snowmobile rides aren't ranked.").assertExists()
        onNodeWithText("Leaderboard").assertDoesNotExist()
    }

    @Test
    fun aSnowmobileSegmentWithNoRidesSaysOnlyThat() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.snowmobileNoRides) } }
        onNodeWithText("Snowmobile rides aren't ranked.").assertExists()
        onNodeWithText("You have no efforts on this segment yet").assertDoesNotExist()
    }

    @Test
    fun aSledRunHasNoEffortsPart() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.sled) } }
        onNodeWithText("Your efforts").assertDoesNotExist()
        onNodeWithText("Your rides").assertDoesNotExist()
        onNodeWithText("Leaderboard").assertDoesNotExist()
    }
}
