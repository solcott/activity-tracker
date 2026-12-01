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

/** The owner's Add sports and Add details on an empty profile, and nothing in their place for anyone else (DESIGN.md "Read and edit"). */
@OptIn(ExperimentalTestApi::class)
class ProfileAddRowsUiTest {
    @Test
    fun theOwnerAddsSportsFromTheirEmptyProfile() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(ProfileSamples.ownEmpty.copy(eventSink = { events += it })) } }
        onNodeWithText("Add sports").performClick()
        assertEquals(ProfileEvent.EditProfile, events.last())
    }

    @Test
    fun theOwnerAddsDetailsFromTheirEmptyAboutCard() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(ProfileSamples.ownEmpty.copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Add details"))
        onNodeWithText("Add details").performClick()
        assertEquals(ProfileEvent.EditProfile, events.last())
    }

    @Test
    fun aVisitorSeesNoAddRows() = runComposeUiTest {
        val empty = ProfileSamples.ownEmpty.copy(isSelf = false, viewerDid = "did:plc:bob")
        setContent { AppPreview { ProfileUi(empty) } }
        onNodeWithText("Add sports").assertDoesNotExist()
        onNodeWithText("Add details").assertDoesNotExist()
    }

    @Test
    fun theOwnerWithSportsSeesNoAddSports() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.own) } }
        onNodeWithText("Add sports").assertDoesNotExist()
    }
}
