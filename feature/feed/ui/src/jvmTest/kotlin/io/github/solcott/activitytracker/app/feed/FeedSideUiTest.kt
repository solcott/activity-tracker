package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.YOUR_WEEK_TAG
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The wide feed's side column (feed/feed-cards, ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class FeedSideUiTest {
    private val sent = mutableListOf<FeedEvent>()

    private fun loaded(side: FeedSide = FeedSamples.side) = FeedSamples.days.copy(side = side, eventSink = { sent += it })

    @Test
    fun anExpandedWindowShowsComingUpAndFindBesideTheCardsAndFindSearches() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Desktop) { Box(Modifier.requiredSize(1280.dp, 800.dp)) { FeedUi(loaded()) } }
        }
        onNodeWithTag(FeedSideTags.COLUMN).assertExists()
        onNodeWithText("Coming up").assertExists()
        onNodeWithText(FeedSamples.side.events.first().event.name).assertExists()
        // The apps' column holds no week or clubs: the week heads the cards, and the clubs are in the navigation.
        onNodeWithText("Your clubs").assertDoesNotExist()
        assertTrue(FeedEvent.SideShown(true) in sent)

        onNodeWithText(FeedSamples.side.events.first().event.name).performClick()
        assertEquals(FeedSamples.side.openEvent(FeedSamples.side.events.first()), sent.last())

        onNodeWithTag(FeedSideTags.FIND).performTextInput("sam")
        onNodeWithTag(FeedSideTags.FIND).performImeAction()
        assertEquals(FeedEvent.Find, sent.last())
    }

    @Test
    fun aPhoneHasNoColumn() = runComposeUiTest {
        setContent { AppPreview(platform = UiPlatform.Android) { Box(Modifier.requiredSize(400.dp, 800.dp)) { FeedUi(loaded()) } } }
        onNodeWithTag(FeedSideTags.COLUMN).assertDoesNotExist()
        onNodeWithText("Find athletes").assertDoesNotExist()
        assertTrue(FeedEvent.SideShown(true) !in sent)
    }

    @Test
    fun noClubsLeavesOnlyFindAthletesAndNoEventsSaysSo() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Desktop) {
                Box(Modifier.requiredSize(1280.dp, 800.dp)) { FeedUi(loaded(FeedSamples.sideNoClubs)) }
            }
        }
        onNodeWithText("Coming up").assertDoesNotExist()
        onNodeWithText("Find athletes").assertExists()
    }

    @Test
    fun noEventsComingUpSaysSo() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Desktop) {
                Box(Modifier.requiredSize(1280.dp, 800.dp)) { FeedUi(loaded(FeedSamples.sideNoEvents)) }
            }
        }
        onNodeWithText("No events coming up in your clubs").assertExists()
    }

    @Test
    fun theWebColumnStandsBesideTheCardsAndRisesWithTheSkyThenStaysUnderTheHeader() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(
                    LocalWebChrome provides WebChrome(footer = { Text("Site footer") }),
                    LocalShellAdd provides ShellAdd(),
                    LocalContentAlignment provides ContentAlignment.Start(32.dp),
                ) {
                    Box(Modifier.requiredSize(1280.dp, 800.dp).testTag("window")) { FeedUi(loaded()) }
                }
            }
        }
        val window = onNodeWithTag("window").getUnclippedBoundsInRoot()
        val column = onNodeWithTag(FeedSideTags.COLUMN).getUnclippedBoundsInRoot()
        // Under the heading: the page starts (1280 - 1104) / 2 + 32 = 120dp in, cards 720 wide, then 24 of gap.
        assertNear(window.left + 120.dp + 720.dp + 24.dp, column.left, "column's left edge")
        assertNear(296.dp, column.right - column.left, "column's width")
        // The web's column carries the week and the clubs.
        onNodeWithTag(YOUR_WEEK_TAG).assertExists()
        onNodeWithText("Your clubs").assertExists()
        val before = column.top
        assertTrue(before - window.top > 100.dp, "below the sky at first, was ${before - window.top}")

        // Far enough for the sky (about 210dp) to scroll away, not so far that the site footer comes up.
        onNodeWithTag("window").performTouchInput { swipe(Offset(centerX, bottom - 100f), Offset(centerX, bottom - 500f), 400) }
        waitForIdle()
        val after = onNodeWithTag(FeedSideTags.COLUMN).getUnclippedBoundsInRoot().top
        // The sky has gone: the column stays just under the header, which is the page's top.
        assertNear(window.top + 8.dp, after, "column's top once scrolled")
    }

    private fun assertNear(expected: Dp, actual: Dp, what: String) =
        assertTrue(abs((expected - actual).value) < 1.5f, "$what: expected $expected, was $actual")
}
