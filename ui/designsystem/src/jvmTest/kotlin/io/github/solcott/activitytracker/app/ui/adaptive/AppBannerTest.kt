package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shared tonal banner (DESIGN.md "Banners"). */
@OptIn(ExperimentalTestApi::class)
class AppBannerTest {
    @Test
    fun showsItsTextAndItsActionTakesTaps() = runComposeUiTest {
        var taps = 0
        setContent {
            AppTheme {
                AppBanner(AppBannerTone.Info, action = { AppTextButton(onClick = { taps++ }) { Text("Review") } }) {
                    Text("3 duplicates need a look")
                }
            }
        }
        onNodeWithText("3 duplicates need a look").assertIsDisplayed()
        onNodeWithText("Review").performClick()
        assertEquals(1, taps)
    }

    @Test
    fun errorTextIsTheErrorContainersInk() = runComposeUiTest {
        var ink = Color.Unspecified
        var expected = Color.Unspecified
        setContent {
            AppTheme {
                expected = MaterialTheme.colorScheme.onErrorContainer
                AppBanner(AppBannerTone.Error) { ink = LocalContentColor.current }
            }
        }
        waitForIdle()
        assertEquals(expected, ink)
    }
}
