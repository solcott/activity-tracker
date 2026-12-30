package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.request.ErrorResult
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The club page's header (clubs/club-page) at each width: what it holds for whom, its cover or ridge, and what the bar takes from it. */
@OptIn(ExperimentalTestApi::class)
class ClubHeaderUiTest {
    private fun show(
        state: ClubState,
        width: WindowWidth = WindowWidth.Compact,
        around: @Composable (@Composable () -> Unit) -> Unit = { it() },
        check: suspend ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        setContent { AppPreview(width = width) { around { ClubUi(state) } } }
        check()
    }

    private fun sample(name: String) = ClubSamples.header.getValue(name)

    @Test
    fun aClubWithNoCoverStandsOnItsRidge() =
        show(sample("busy")) {
            onNodeWithTag(ClubHeaderTags.RIDGE).assertExists()
            onNodeWithTag(ClubHeaderTags.COVER).assertDoesNotExist()
            onNodeWithTag(ClubHeaderTags.FIGURES).assertExists()
        }

    @Test
    fun theSunIsUpOnADayWithAnEvent() =
        show(sample("eventToday")) {
            onNodeWithTag(ClubHeaderTags.RIDGE_WITH_SUN).assertExists()
            onNodeWithTag(ClubHeaderTags.RIDGE).assertDoesNotExist()
        }

    @Test
    fun aCoverStandsAloneOverTheWordsAndRunsUnderTheBar() =
        show(sample("cover")) {
            val cover = onNodeWithContentDescription("Cover photo of Lone Peak Riders").getBoundsInRoot()
            assertEquals(0.dp, cover.top)
            assertTrue(onNodeWithTag(ClubHeaderTags.NAME, useUnmergedTree = true).getBoundsInRoot().top > cover.bottom)
            onNodeWithTag(ClubHeaderTags.RIDGE).assertDoesNotExist()
            onNodeWithTag(ClubHeaderTags.RIDGE_WITH_SUN).assertDoesNotExist()
        }

    @Test
    fun aWideCoverStandsBesideTheWords() =
        show(sample("cover"), WindowWidth.Medium) {
            val cover = onNodeWithTag(ClubHeaderTags.COVER).getBoundsInRoot()
            val name = onNodeWithTag(ClubHeaderTags.NAME, useUnmergedTree = true).getBoundsInRoot()
            assertTrue(cover.left > name.right && cover.top < name.bottom, "beside, not over: $cover, $name")
        }

    /** The place stays, in the club's colour, with no ridge in it. */
    @OptIn(ExperimentalCoilApi::class)
    @Test
    fun aCoverThatFailsLeavesThePlainColour() {
        val failing = AsyncImagePreviewHandler { _, request ->
            AsyncImagePainter.State.Error(null, ErrorResult(null, request, IllegalStateException("no photo")))
        }
        show(sample("cover"), around = { CompositionLocalProvider(LocalAsyncImagePreviewHandler provides failing, content = it) }) {
            waitForIdle()
            onNodeWithTag(ClubHeaderTags.NO_COVER).assertExists()
            onNodeWithTag(ClubHeaderTags.RIDGE).assertDoesNotExist()
        }
    }

    @Test
    fun theWebsMemberMenuLeavesAPhoneWidthNameItsWidth() {
        val web: @Composable (@Composable () -> Unit) -> Unit = {
            CompositionLocalProvider(LocalWebChrome provides WebChrome(), content = it)
        }
        show(sample("sage"), around = web) {
            val name = onNodeWithTag(ClubHeaderTags.NAME, useUnmergedTree = true).getBoundsInRoot()
            assertTrue(onNodeWithText("Member").getBoundsInRoot().top > name.bottom, "under the name")
        }
        show(sample("sage"), WindowWidth.Medium, web) {
            val name = onNodeWithTag(ClubHeaderTags.NAME, useUnmergedTree = true).getBoundsInRoot()
            val menu = onNodeWithText("Member").getBoundsInRoot()
            assertTrue(menu.left > name.right && menu.top < name.bottom, "beside the name: $menu, $name")
        }
    }

    @Test
    fun aVisitorGetsTheMainActionInPlaceOfFiguresAndTheMenu() {
        val events = mutableListOf<ClubEvent>()
        show(ClubSamples.variants.getValue("join").copy(eventSink = { events += it })) {
            onNodeWithTag(ClubHeaderTags.FIGURES).assertDoesNotExist()
            onNodeWithText("Member").assertDoesNotExist()
            onNodeWithText("Join").performClick()
        }
        assertEquals(1, events.size)
    }

    @Test
    fun theBarTakesTheNameAndTheViewsPinUnderIt() =
        show(sample("busy")) {
            onAllNodesWithText("Lone Peak Riders").assertCountEquals(1)
            onNode(hasScrollToIndexAction()).performScrollToIndex(6)
            waitForIdle()
            onNodeWithTag(ClubHeaderTags.NAME).assertDoesNotExist()
            onNodeWithText("Lone Peak Riders").assertIsDisplayed()
            onNodeWithText("Discussions").assertIsDisplayed()
            onNodeWithText("Member").assertIsDisplayed()
        }

    @Test
    fun aWideWindowSetsTheWeekBesideTheViews() =
        show(sample("busy"), WindowWidth.Expanded) {
            val tab = onNodeWithText("Discussions").getBoundsInRoot()
            val week = onNodeWithText("Tuesday night ride").getBoundsInRoot()
            assertTrue(week.left > tab.right, "the week is in the trailing column: $week, $tab")
        }

    /** The web's pages have no bar (ui/web-shell), so the menu is beside the name. */
    @Test
    fun onTheWebTheHeaderStartsThePageWithTheMenuBesideTheName() =
        show(sample("busy"), WindowWidth.Medium, around = { CompositionLocalProvider(LocalWebChrome provides WebChrome(), content = it) }) {
            assertEquals(0.dp, onNodeWithTag(ClubHeaderTags.HEADER).getBoundsInRoot().top, "no heading strip over it")
            val name = onNodeWithTag(ClubHeaderTags.NAME, useUnmergedTree = true).getBoundsInRoot()
            val menu = onNodeWithText("Member", useUnmergedTree = true).getBoundsInRoot()
            assertTrue(menu.left >= name.right && menu.top < name.bottom, "beside the name: $menu, $name")
        }
}
