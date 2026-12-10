package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Bring in all banner leading the athlete's own list while it holds workouts other apps shared (feed/formy-adoption). */
@OptIn(ExperimentalTestApi::class)
class ProfileBringInAllUiTest {
    private val ownShared = ProfileSamples.variants.getValue("ownShared")

    @Test
    fun theBannerCountsTheSharedWorkoutsAndBringsThemIn() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(ownShared.copy(eventSink = { events += it })) } }
        val banner = "2 workouts from other apps aren't in the app yet."
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(banner))
        onNodeWithText("Bring in").performClick()
        assertEquals(ProfileEvent.BringInAll, events.last())
    }

    @Test
    fun aVisitorSeesNoBanner() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ownShared.copy(isSelf = false, viewerDid = "did:plc:bob")) } }
        onNodeWithText("aren't in the app yet", substring = true).assertDoesNotExist()
    }

    @Test
    fun anOwnListWithNoSharedWorkoutsHasNoBanner() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.own) } }
        onNodeWithText("aren't in the app yet", substring = true).assertDoesNotExist()
    }
}
