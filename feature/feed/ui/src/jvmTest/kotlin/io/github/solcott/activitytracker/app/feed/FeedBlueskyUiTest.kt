package io.github.solcott.activitytracker.app.feed

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** A new athlete's empty Following feed offers people they follow on Bluesky (graph/bluesky-suggestions). */
@OptIn(ExperimentalTestApi::class)
class FeedBlueskyUiTest {
    @Test
    fun theEmptyFeedShowsThemUnderItsMessage() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.variants.getValue("emptyBluesky")) } }
        onNodeWithText("People you follow on Bluesky").assertExists()
        onNodeWithText("Fay").assertExists()
    }

    @Test
    fun withNoneTheEmptyFeedShowsNoSection() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.empty) } }
        onNodeWithText("People you follow on Bluesky").assertDoesNotExist()
    }
}
