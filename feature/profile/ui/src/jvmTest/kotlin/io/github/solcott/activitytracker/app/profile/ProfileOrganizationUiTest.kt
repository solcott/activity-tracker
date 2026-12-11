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

/**
 * An organization account's page (clubs/organization-accounts): its kind, badge and grant, the club it posts through, its latest updates.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileOrganizationUiTest {
    private val organization = ProfileSamples.variants.getValue("organization")

    @Test
    fun itLeadsWithItsBadgeAndGrantAndOpensItsClub() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(organization.copy(eventSink = { events += it })) } }
        onNodeWithText("Land manager for Salt Lake County", substring = true).assertExists()
        onNodeWithText("slco.gov · Government", substring = true, useUnmergedTree = true).assertExists()
        onNodeWithText("Posts trail updates through SLCo Parks Trails").performClick()
        assertEquals(ProfileEvent.OpenClub("did:plc:slcoparks"), events.last())
    }

    @Test
    fun itsLatestUpdatesOpenTheirTrails() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(organization.copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Latest updates"))
        val first = organization.organizationUpdates.first()
        onNodeWithText(first.name, substring = true, useUnmergedTree = true).performClick()
        assertEquals(ProfileEvent.OpenTrail(first), events.last())
    }

    @Test
    fun anAthleteHasNoLatestUpdates() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.loaded) } }
        onNodeWithText("Latest updates").assertDoesNotExist()
    }
}
