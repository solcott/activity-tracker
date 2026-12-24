package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.feed.FeedUi
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.ProfileUi
import io.github.solcott.activitytracker.app.ui.INBOX_MARK_TAG
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.YOU_ICON_TAG
import io.github.solcott.activitytracker.app.ui.YOU_PHOTO_TAG
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The app shells' navigation (ui/app-shell): You as the athlete's photo, named "You", or the person icon with none; Android's dusk bar with
 * Add floating above it on phones, and its dusk rail with Add at its top on tablets.
 */
@OptIn(ExperimentalTestApi::class)
class AppShellTest {
    @Suppress("LongParameterList") // The shell's own parameters, each defaulted.
    private fun ComposeUiTest.showShell(
        platform: UiPlatform = UiPlatform.Android,
        width: Dp = 400.dp,
        avatarUrl: String? = null,
        inbox: InboxCounts = InboxCounts(),
        canRecord: Boolean = true,
        imeVisible: Boolean = false,
        root: Screen = FeedScreen,
        page: @Composable (Modifier) -> Unit = { Box(it) },
    ) {
        setContent {
            AppPreview(platform = platform, width = null) {
                Box(Modifier.requiredSize(width, 800.dp)) {
                    val backStack = SaveableBackStack(root)
                    val navigator = rememberCircuitNavigator(backStack) {}
                    AppShell(
                        backStack,
                        navigator,
                        viewerDid = "did:plc:alice",
                        avatarUrl = avatarUrl,
                        inbox = inbox,
                        canRecord = canRecord,
                        imeVisible = imeVisible,
                        content = page,
                    )
                }
            }
        }
    }

    private fun you(platform: UiPlatform, width: Dp, avatarUrl: String?) = runComposeUiTest {
        showShell(platform, width, avatarUrl)
        onNodeWithText("You").assertExists()
        if (avatarUrl == null) {
            onNodeWithTag(YOU_ICON_TAG, useUnmergedTree = true).assertExists()
            onNodeWithTag(YOU_PHOTO_TAG, useUnmergedTree = true).assertDoesNotExist()
        } else {
            // The preview's image handler answers at once with its placeholder, as a loaded photo; the icon goes once it has.
            waitUntil { onAllNodesWithTag(YOU_ICON_TAG, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
            onNodeWithTag(YOU_PHOTO_TAG, useUnmergedTree = true).assertExists()
        }
    }

    @Test fun aPhonesBarShowsThePersonIconWithNoPhoto() = you(UiPlatform.Android, 400.dp, avatarUrl = null)

    @Test fun aPhonesBarShowsTheAthletesPhoto() = you(UiPlatform.Android, 400.dp, avatarUrl = "https://pds.test/avatar.jpg")

    @Test fun aTabletsRailShowsTheAthletesPhoto() = you(UiPlatform.Android, 700.dp, avatarUrl = "https://pds.test/avatar.jpg")

    @Test fun desktopsSidebarShowsTheAthletesPhoto() = you(UiPlatform.Desktop, 1200.dp, avatarUrl = "https://pds.test/avatar.jpg")

    private fun marked(platform: UiPlatform, width: Dp, chip: Boolean = false) = runComposeUiTest {
        showShell(platform, width, inbox = InboxCounts(followRequests = 1, new = 3))
        onNodeWithContentDescription("You, 4 in Inbox").assertExists()
        if (chip) {
            onNodeWithText("4", useUnmergedTree = true).assertExists()
            onNodeWithTag(INBOX_MARK_TAG, useUnmergedTree = true).assertDoesNotExist()
        } else {
            onNodeWithTag(INBOX_MARK_TAG, useUnmergedTree = true).assertExists()
            onNodeWithText("4", useUnmergedTree = true).assertDoesNotExist()
        }
    }

    @Test fun aPhonesBarMarksYou() = marked(UiPlatform.Android, 400.dp)

    @Test fun aTabletsRailMarksYou() = marked(UiPlatform.Android, 700.dp)

    @Test fun theWebsHeaderMarksYou() = marked(UiPlatform.Web, 1200.dp)

    @Test fun desktopsNarrowPanelMarksYou() = marked(UiPlatform.Desktop, 760.dp)

    @Test fun desktopsWidePanelSaysHowMany() = marked(UiPlatform.Desktop, 1200.dp, chip = true)

    @Test
    fun aNarrowWebWindowMarksTheMenuYouIsIn() = runComposeUiTest {
        showShell(UiPlatform.Web, 390.dp, inbox = InboxCounts(new = 100, moreNew = true))
        onNodeWithTag(INBOX_MARK_TAG, useUnmergedTree = true).assertExists()
        onNodeWithContentDescription("Menu, 100+ in Inbox").performClick()
        onNodeWithText("You, 100+ in Inbox").assertExists()
    }

    @Test
    fun anEmptyInboxMarksNothing() = runComposeUiTest {
        // Something was said once, and all of it is seen.
        showShell(inbox = InboxCounts(anyListed = true))
        onNodeWithText("You").assertExists()
        onNodeWithTag(INBOX_MARK_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aPhonesBarListsTheFourDestinationsWithFeedSelected() = runComposeUiTest {
        showShell()
        onNodeWithTag(SHELL_BAR_TAG).assertExists()
        listOf("Feed", "Explore", "Clubs", "You").forEach { onNodeWithText(it).assertExists() }
        onNodeWithText("Feed").assertIsSelected()
    }

    @Test
    fun theKeyboardHidesThePhonesBarAndAdd() = runComposeUiTest {
        showShell(imeVisible = true)
        onNodeWithTag(SHELL_BAR_TAG).assertDoesNotExist()
        onNodeWithContentDescription(ADD).assertDoesNotExist()
    }

    @Test
    fun addFloatsOverTheFeedWhichDrawsNoRecordOfItsOwn() = runComposeUiTest {
        showShell { FeedUi(FeedSamples.loaded, it) }
        // The shell's Add alone: the feed's own Add menu and Record button step aside.
        assertTrue(onAllNodesWithContentDescription(ADD).fetchSemanticsNodes().size == 1)
        onNodeWithText("Record").assertDoesNotExist()
        val add = onNodeWithContentDescription(ADD).getBoundsInRoot()
        val bar = onNodeWithTag(SHELL_BAR_TAG).getBoundsInRoot()
        assertTrue(add.bottom <= bar.top, "Add floats above the bar")

        onNodeWithContentDescription(ADD).performClick()
        listOf("Record", "Add manual activity", "Import activity file").forEach { onNodeWithText(it).assertExists() }
    }

    @Test
    fun addFloatsOverAClubPage() = runComposeUiTest {
        showShell(root = ClubsHomeScreen) { ClubUi(ClubSamples.all.getValue(SampleKind.LOADED), it) }
        onNodeWithContentDescription(ADD).assertExists()
    }

    @Test
    fun addHidesWhileTheFeedScrollsDownAndReturnsOnAScrollUp() = runComposeUiTest {
        showShell { FeedUi(FeedSamples.loaded, it) }
        onNodeWithContentDescription(ADD).assertExists()
        list().performTouchInput { swipeUp(startY = centerY, endY = centerY - 120f, durationMillis = 1000) }
        waitForIdle()
        onNodeWithContentDescription(ADD).assertDoesNotExist()

        list().performTouchInput { swipeDown(startY = centerY, endY = centerY + 40f, durationMillis = 1000) }
        waitForIdle()
        onNodeWithContentDescription(ADD).assertExists()
    }

    @Test
    fun aProfilesLastCardScrollsClearOfAdd() = runComposeUiTest {
        showShell(root = ProfileScreen("did:plc:alice")) { ProfileUi(ProfileSamples.loaded, it) }
        repeat(SWIPES_TO_THE_END) { list().performTouchInput { swipeUp() } }
        // At the end Add comes back.
        waitUntil { onAllNodesWithContentDescription(ADD).fetchSemanticsNodes().isNotEmpty() }
        // Placed rows only: the list composes the next items ahead, unplaced.
        val lastLike =
            onAllNodesWithTag(TestTags.CARD_LIKE)
                .fetchSemanticsNodes()
                .filter { it.boundsInRoot.height > 0f }
                .maxOf { it.boundsInRoot.bottom }
        val add = onNodeWithContentDescription(ADD).getBoundsInRoot()
        val addTop = add.top.value * density.density
        assertTrue(lastLike <= addTop, "the last card's action row ($lastLike) ends above Add ($addTop)")
        val range = list().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(range.value() >= range.maxValue(), "the list reached its end")
    }

    @Test
    fun aTabletsRailHoldsAddFirstAndFeedSelected() = runComposeUiTest {
        showShell(width = 800.dp)
        onNodeWithTag(SHELL_RAIL_TAG).assertExists()
        onNodeWithText("Feed").assertIsSelected()
        val add = onNodeWithContentDescription(ADD).getBoundsInRoot()
        val feed = onNodeWithText("Feed").getBoundsInRoot()
        assertTrue(add.bottom <= feed.top, "Add heads the rail")
    }

    @Test fun theRailsAddListsThreeChoicesOnARecordingDevice() = railChoices(canRecord = true)

    @Test fun theRailsAddListsTwoChoicesElsewhere() = railChoices(canRecord = false)

    private fun railChoices(canRecord: Boolean) = runComposeUiTest {
        showShell(width = 800.dp, canRecord = canRecord)
        onNodeWithContentDescription(ADD).performClick()
        onNodeWithText("Add manual activity").assertExists()
        onNodeWithText("Import activity file").assertExists()
        if (canRecord) onNodeWithText("Record").assertExists() else onNodeWithText("Record").assertDoesNotExist()
    }

    /** The page's vertical list. */
    private fun ComposeUiTest.list() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst()

    private companion object {
        const val ADD = "Add activity"
        const val SWIPES_TO_THE_END = 12
    }
}
