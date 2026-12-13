package io.github.solcott.activitytracker.app.feedfilter

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeTitle
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentSetOf

/** The web header's filter button once the feed's sky has scrolled away (ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class FeedFilterButtonUiTest {
    @Test
    fun onceScrolledTheHeadersButtonOpensTheChoicesAndAChoiceChangesTheFilter() = runComposeUiTest {
        val chrome = WebChrome()
        val sent = mutableListOf<FeedFilterEvent>()
        var filter by mutableStateOf(FeedFilter.Default)
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides chrome) {
                    Column(Modifier.requiredSize(1280.dp, 800.dp)) {
                        WebChromeTitle(chrome)
                        AppTopBar(title = "Following", scrollBehavior = rememberAppTopBarScrollBehavior())
                        FeedFilterUi(
                            FeedFilterSamples.default.copy(
                                filter = filter,
                                eventSink = { event ->
                                    sent += event
                                    if (event is FeedFilterEvent.PickType)
                                        filter = filter.copy(types = persistentSetOf(ActivityType(Sport.RIDE)))
                                },
                            ),
                        )
                    }
                }
            }
        }
        // With the sky in view the chips are the filters, and the header has no button.
        onNodeWithTag(FEED_FILTER_BUTTON_TAG).assertDoesNotExist()

        val bar = checkNotNull(chrome.page?.barState)
        runOnIdle { bar.heightOffset = bar.heightOffsetLimit }
        onNodeWithTag(FEED_FILTER_BUTTON_TAG).assertExists()
        onNodeWithText("All types · Any time").performClick()
        onNodeWithText("Ride").performClick()
        assertEquals(FeedFilterEvent.PickType(ActivityType(Sport.RIDE)), sent.last())
        onNodeWithText("Ride · Any time").assertExists()

        // Back at the top: the button goes.
        runOnIdle { bar.heightOffset = 0f }
        onNodeWithTag(FEED_FILTER_BUTTON_TAG).assertDoesNotExist()
    }
}
