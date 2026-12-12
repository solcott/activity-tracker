package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** On the web the activity page ends with the site footer, full width under both its columns (ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class ActivityPageFooterUiTest {
    @Test
    fun aWideWindowEndsWithTheFooterUnderBothColumns() = runComposeUiTest {
        val page = ActivityDetailSamples.variants.getValue("ownRide")
        setContent {
            AppPreview(platform = UiPlatform.Web, width = WindowWidth.Expanded) {
                CompositionLocalProvider(LocalWebChrome provides WebChrome(footer = { Text(FOOTER) })) {
                    Box(Modifier.fillMaxSize().testTag(WINDOW)) { ActivityDetailUi(page) }
                }
            }
        }
        val window = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot()
        // After the panes: at the window's foot when they fit, else below it until the page scrolls on.
        val footer = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot()
        assertTrue(footer.bottom >= window.bottom - 1.dp, "the footer follows the panes, ending at ${footer.bottom}")
        // Full width: the footer's band spans the window under both columns.
        assertEquals(window.left, footer.left)
        assertEquals(window.right, footer.right)
    }

    private companion object {
        const val FOOTER = "Site footer"
        const val WINDOW = "window"
    }
}
