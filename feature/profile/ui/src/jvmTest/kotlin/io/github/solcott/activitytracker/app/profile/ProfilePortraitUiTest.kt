package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.ui.adaptive.LocalIsNavRoot
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test

/** The portrait that heads a profile everywhere but the You tab (profile/profile-page). */
@OptIn(ExperimentalTestApi::class)
class ProfilePortraitUiTest {
    private val athlete = ProfileSamples.variants.getValue("photo")
    private val name = athlete.profile!!.displayName!!
    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun ComposeUiTest.show(width: Dp, height: Dp, content: @Composable () -> Unit) = setContent {
        AppPreview { Box(Modifier.requiredSize(width, height)) { content() } }
    }

    /** The name is the page's heading at every width; in one column the bar doesn't repeat it while the portrait's own shows. */
    @Test
    fun itsNameIsThePagesHeadingAtEveryWidth() {
        for ((width, height) in listOf(390.dp to 800.dp, 610.dp to 800.dp, 800.dp to 360.dp)) {
            runComposeUiTest {
                show(width, height) { ProfileUi(athlete) }
                onNode(hasText(name).and(heading)).assertExists("no heading at $width x $height")
                onAllNodes(hasText(name)).assertCountEquals(1)
            }
        }
    }

    /** Beside a pane the page's own bar holds the name, as the portrait does. */
    @Test
    fun besideAPaneTheBarHoldsTheNameToo() = runComposeUiTest {
        setContent { AppPreview(width = null) { Box(Modifier.requiredSize(1000.dp, 700.dp)) { ProfileUi(athlete) } } }
        onNode(hasText(name).and(heading)).assertExists()
        onAllNodes(hasText(name)).assertCountEquals(2)
    }

    @Test
    fun theBarTakesTheNameOnceThePortraitHasGone() = runComposeUiTest {
        show(390.dp, 700.dp) { ProfileUi(athlete) }
        onAllNodes(hasScrollAction()).onFirst().performScrollToKey("tabs")
        waitForIdle()
        onNode(hasText(name).and(heading.not())).assertExists()
    }

    @Test
    fun withNoPhotoTheLetterIsntRead() = runComposeUiTest {
        show(390.dp, 800.dp) { ProfileUi(ProfileSamples.loaded) }
        onNodeWithText("A").assertDoesNotExist()
    }

    /** Your own page pushed over another has the portrait, with the name as its heading; your own tab keeps the sky and its small photo. */
    @Test
    fun yourOwnPagePushedHasThePortraitAndTheYouTabDoesNot() {
        val own = ProfileSamples.variants.getValue("ownDetails")
        val ownName = own.profile!!.displayName!!
        runComposeUiTest {
            show(390.dp, 900.dp) { ProfileUi(own) }
            onNode(hasText(ownName).and(heading)).assertExists()
        }
        runComposeUiTest {
            show(390.dp, 900.dp) { CompositionLocalProvider(LocalIsNavRoot provides true) { ProfileUi(own) } }
            onNode(hasText(ownName).and(heading)).assertDoesNotExist()
        }
    }

    /** The web goes by the same rule: only your own You page, a tab's first, is without the portrait (ui/web-shell). */
    @Test
    fun onTheWebYourOwnPagePushedHasThePortraitToo() {
        val own = ProfileSamples.variants.getValue("ownDetails")
        val ownName = own.profile!!.displayName!!
        for (root in listOf(false, true)) {
            runComposeUiTest {
                setContent {
                    AppPreview(platform = UiPlatform.Web) {
                        CompositionLocalProvider(LocalWebChrome provides remember { WebChrome() }, LocalIsNavRoot provides root) {
                            Box(Modifier.requiredSize(390.dp, 900.dp)) { ProfileUi(own) }
                        }
                    }
                }
                onAllNodes(hasText(ownName).and(heading)).assertCountEquals(if (root) 0 else 1)
            }
        }
    }

    /** On the web the actions stand on the portrait, and what they and the posts open has to outlast it. */
    @Test
    fun onTheWebAQuoteStillAsksBeforeDeletingOnceThePortraitHasScrolledAway() = runComposeUiTest {
        val posts = ProfileSamples.posts
        var state by mutableStateOf(posts)
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides remember { WebChrome() }) {
                    Box(Modifier.requiredSize(390.dp, 500.dp)) { ProfileUi(state) }
                }
            }
        }
        onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(3)
        onNodeWithContentDescription("More for this athlete").assertDoesNotExist()
        state = posts.copy(quote = QuoteFields(confirmDelete = posts.posts.items.first()))
        onNodeWithText("Delete this quote?").assertExists()
    }

    /** The web draws no bar over a portrait, so the portrait keeps the page's actions, and the name is still said once. */
    @Test
    fun onTheWebThePortraitKeepsTheActions() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides remember { WebChrome() }) {
                    Box(Modifier.requiredSize(390.dp, 800.dp)) { ProfileUi(athlete) }
                }
            }
        }
        onNode(hasText(name).and(heading)).assertExists()
        onAllNodes(hasText(name)).assertCountEquals(1)
        onNodeWithContentDescription("More for this athlete").assertExists()
    }
}
