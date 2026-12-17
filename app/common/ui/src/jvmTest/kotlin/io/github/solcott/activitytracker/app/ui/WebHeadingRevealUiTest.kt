package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.revealHeadingOnScrollUp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/** The web shell's page heading comes all the way back at the top of its page (ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class WebHeadingRevealUiTest {
    /**
     * A list at its top drops a wheel scroll up, so a heading left part hidden there (the list reaching its top with no scroll to spare, or
     * the bar settling it shut) once stayed so: the shell now opens it on that scroll.
     */
    @Test
    fun aWheelUpOverAListAtItsTopBringsTheHeadingAllTheWayBack() = runComposeUiTest {
        val chrome = WebChrome()
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides chrome) {
                    Box(Modifier.requiredSize(1000.dp, 700.dp).revealHeadingOnScrollUp(chrome).testTag(PAGE)) {
                        ListScreen(title = "Muted", onBack = {}) { items((1..60).toList()) { Text("Row $it", Modifier.height(48.dp)) } }
                    }
                }
            }
        }
        val bar = checkNotNull(chrome.page?.barState)
        runOnIdle { bar.heightOffset = bar.heightOffsetLimit / 2 }

        onNodeWithTag(PAGE).performMouseInput {
            moveTo(center)
            scroll(-3f)
        }
        waitForIdle()

        assertEquals(0f, bar.heightOffset)
    }

    private companion object {
        const val PAGE = "page"
    }
}
