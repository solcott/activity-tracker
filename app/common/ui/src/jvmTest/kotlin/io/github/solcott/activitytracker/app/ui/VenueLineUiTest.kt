package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import kotlin.test.Test

/** An activity card's venue line (sites/venues, feed/feed-cards): shown only where the viewer may see the visit. */
@OptIn(ExperimentalTestApi::class)
class VenueLineUiTest {
    @Composable
    private fun Card(activity: ActivityView) {
        AppPreview { ActivityCard(activity, onClick = {}, onAuthorClick = null, onLike = null, onOpenMedia = {}) }
    }

    @Test
    fun aVisibleVisitNamesTheVenueWithItsSwatch() = runComposeUiTest {
        setContent { Card(ActivityCardSamples.poolSwim) }
        onNodeWithText("Northwest Aquatics", useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.PLACE_MARK_VENUE, useUnmergedTree = true).assertExists()
    }

    /** With Map narrower than the viewer, the AppView serves no visit, so the card names no venue. */
    @Test
    fun noVisitNoVenueLine() = runComposeUiTest {
        setContent { Card(ActivityCardSamples.poolSwim.copy(site = null)) }
        onNodeWithText("Northwest Aquatics", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag(TestTags.PLACE_MARK_VENUE, useUnmergedTree = true).assertDoesNotExist()
    }
}
