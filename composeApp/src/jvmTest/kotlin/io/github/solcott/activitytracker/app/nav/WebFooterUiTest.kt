package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.RecordingUriHandler
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/** The web footer's About (ui/web-shell): Privacy, Source code in debug builds, and who is signed in, folded into one line when narrow. */
@OptIn(ExperimentalTestApi::class)
class WebFooterUiTest {
    private val uris = RecordingUriHandler()
    private val selected = mutableListOf<TopLevelDestination>()

    // Wide footers stay within the test's 1024dp window: a wider one is centred and clips About, the last column, off its end.
    private fun ComposeUiTest.footer(width: Dp, sourceUrl: String?, signedIn: Boolean = true) {
        setContent {
            AppPreview(platform = UiPlatform.Web, uriHandler = uris) {
                Box(Modifier.requiredWidth(width)) {
                    WebFooter(
                        WebFooterLinks(select = { selected += it }, openSettings = {}, openExport = {}, handle = "alice.test").takeIf {
                            signedIn
                        },
                        privacyUrl = PRIVACY,
                        sourceUrl = sourceUrl,
                    )
                }
            }
        }
    }

    @Test
    fun aReleaseBuildsAboutHasPrivacyAndWhoIsSignedInButNoSourceCode() = runComposeUiTest {
        footer(1000.dp, sourceUrl = null)
        val about = hasAnyAncestor(hasTestTag(WebFooterTags.ABOUT_COLUMN))
        onNode(hasText("About") and about).assertExists()
        onNode(hasText("Privacy") and about).assertExists()
        onNode(hasText("Signed in as", substring = true) and about).assertExists()
        onNode(hasText("Source code")).assertDoesNotExist()

        onNodeWithText("Privacy").performClick()
        assertEquals(listOf(PRIVACY), uris.opened, "Privacy opens the AppView's page")
        onNodeWithText("@alice.test").performClick()
        assertEquals(listOf(TopLevelDestination.You), selected, "the handle opens the profile")
    }

    @Test
    fun aDebugBuildsAboutAddsSourceCode() = runComposeUiTest {
        footer(1000.dp, sourceUrl = SOURCE)
        onNodeWithText("Source code").performClick()
        assertEquals(listOf(SOURCE), uris.opened)
    }

    @Test
    fun signedOutItHoldsTheNameAndAboutAlone() = runComposeUiTest {
        footer(1000.dp, sourceUrl = SOURCE, signedIn = false)
        onNodeWithText("Activity Tracker").assertExists()
        val about = hasAnyAncestor(hasTestTag(WebFooterTags.ABOUT_COLUMN))
        onNode(hasText("Privacy") and about).assertExists()
        onNode(hasText("Source code") and about).assertExists()
        onNode(hasText("Explore")).assertDoesNotExist()
        onNode(hasText("Settings")).assertDoesNotExist()
        onNode(hasText("Signed in as", substring = true)).assertDoesNotExist()
    }

    @Test
    fun signedOutANarrowWindowFoldsAboutIntoItsLine() = runComposeUiTest {
        footer(390.dp, sourceUrl = null, signedIn = false)
        val line = hasAnyAncestor(hasTestTag(WebFooterTags.ABOUT_LINE))
        onNode(hasText("Privacy") and line).assertExists()
        onNode(hasText("Explore")).assertDoesNotExist()
        onNode(hasText("@alice.test")).assertDoesNotExist()
    }

    @Test
    fun aNarrowWindowFoldsAboutIntoOneLineUnderExploreAndYou() = runComposeUiTest {
        footer(390.dp, sourceUrl = SOURCE)
        onNodeWithTag(WebFooterTags.ABOUT_COLUMN).assertDoesNotExist()
        onNode(hasText("About")).assertDoesNotExist()
        val line = hasAnyAncestor(hasTestTag(WebFooterTags.ABOUT_LINE))
        onNode(hasText("Privacy") and line).assertExists()
        onNode(hasText("Source code") and line).assertExists()
        onNode(hasText("@alice.test") and line).performClick()
        assertEquals(listOf(TopLevelDestination.You), selected)
    }

    private companion object {
        const val PRIVACY = "http://localhost:8081/privacy"
        const val SOURCE = "https://github.com/solcott/activity-tracker"
    }
}
