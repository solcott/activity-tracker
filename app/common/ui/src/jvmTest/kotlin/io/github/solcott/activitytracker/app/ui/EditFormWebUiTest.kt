package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** A wide web edit form stands with its Save panel in the shell's row (ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class EditFormWebUiTest {
    private fun ComposeUiTest.showForm(height: Dp) = setContent {
        AppPreview(platform = UiPlatform.Web, width = null) {
            CompositionLocalProvider(
                LocalWebChrome provides WebChrome(footer = { Text("Site footer") }),
                LocalContentAlignment provides ContentAlignment.Start(32.dp),
            ) {
                Box(Modifier.requiredSize(1600.dp, 700.dp).testTag("window")) {
                    EditFormScaffold(
                        title = "Edit activity",
                        onBack = {},
                        content = ContentStates.loaded(Unit),
                        loadError = UiError.Kind.LoadActivity,
                        onRetry = {},
                        showsSaveBar = true,
                        saveBar = { Box(Modifier.fillMaxWidth().height(80.dp).testTag("save")) },
                    ) {
                        Box(Modifier.fillMaxWidth().height(height).testTag("form"))
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.bounds(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot()

    @Test
    fun theFormStartsUnderTheHeadingAndSaveEndsAtTheRowsEdge() = runComposeUiTest {
        showForm(200.dp)
        val left = bounds("window").left
        // The 1040dp row starts (1600 - 1104) / 2 + 32 = 280dp in.
        assertNear(280.dp, bounds("form").left - left, "form's left")
        assertNear(1000.dp, bounds("form").right - left, "form's right")
        assertNear(1024.dp, bounds("save").left - left, "Save's left")
        assertNear(1320.dp, bounds("save").right - left, "Save's right")
        assertNear(bounds("form").top, bounds("save").top, "Save's top, level with the form")
        assertNear(0.dp, bounds(TestTags.WEB_FOOTER).left - left, "footer's left")
        assertNear(1600.dp, bounds(TestTags.WEB_FOOTER).right - left, "footer's right")
    }

    @Test
    fun saveStaysInViewAsALongFormScrollsAndStopsAboveTheFooter() = runComposeUiTest {
        showForm(2000.dp)
        val window = bounds("window")
        scrollUntil("the form has scrolled off") { bounds("form").top < window.top - 100.dp }
        assertTrue(bounds("save").top >= window.top && bounds("save").bottom < window.bottom, "Save in view, was ${bounds("save")}")
        scrollUntil("the footer is in full view") { bounds(TestTags.WEB_FOOTER).bottom <= window.bottom + 1.dp }
        assertTrue(bounds("save").bottom <= bounds(TestTags.WEB_FOOTER).top, "Save clears the footer")
        assertTrue(bounds("save").bottom <= bounds("form").bottom + 1.dp, "Save stops where the form does")
    }

    /** Turns the wheel over the form until [done], whatever distance a notch moves on this platform. */
    private fun ComposeUiTest.scrollUntil(what: String, done: () -> Boolean) {
        repeat(MAX_NOTCHES) {
            if (done()) return
            onNodeWithTag("window").performMouseInput {
                moveTo(center + Offset(-200f, 0f))
                scroll(3f)
            }
            waitForIdle()
        }
        assertTrue(done(), "$what after $MAX_NOTCHES notches, the form's top at ${bounds("form").top}")
    }

    private fun assertNear(expected: Dp, actual: Dp, what: String) =
        assertTrue(abs((expected - actual).value) < 1.5f, "$what: expected $expected, was $actual")

    private companion object {
        const val MAX_NOTCHES = 400
    }
}
