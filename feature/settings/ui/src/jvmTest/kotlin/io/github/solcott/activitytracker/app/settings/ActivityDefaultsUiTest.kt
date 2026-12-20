package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings' Activity defaults page (ui/settings-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityDefaultsUiTest {
    @Test
    fun showsTheDefaultsAndGoesBack() = runComposeUiTest {
        val events = mutableListOf<ActivityDefaultsEvent>()
        setContent { AppPreview { ActivityDefaultsUi(ActivityDefaultsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("Activity defaults").assertExists()
        onNodeWithText("Who can see new activities").assertExists()
        onNodeWithTag(TestTags.BACK, useUnmergedTree = true).performClick()
        assertEquals(listOf<ActivityDefaultsEvent>(ActivityDefaultsEvent.Back), events)
    }

    @Test
    fun aFailedSaveIsReportedOnThePage() = runComposeUiTest {
        setContent { AppPreview { ActivityDefaultsUi(ActivityDefaultsSamples.all.getValue("saveFailed")) } }
        onNodeWithText("Couldn't save settings", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun aCategoryOpensToTheAudiencesWithThoseWiderThanNewActivitiesUnavailable() = runComposeUiTest {
        val sent = mutableListOf<VisibilityEvent>()
        val sample = ActivityDefaultsSamples.default
        setContent { AppPreview { ActivityDefaultsUi(sample.copy(defaults = sample.defaults!!.copy(eventSink = { sent += it }))) } }
        onNodeWithText("Power").performScrollTo().performClick()
        onNodeWithText("Wider than who sees new activities").performScrollTo().assertIsNotEnabled()
        onNodeWithText("People you follow who follow you back").performScrollTo().performClick()
        assertEquals(VisibilityEvent.CategoryChanged(DetailCategory.POWER, Visibility.MUTUALS), sent.last())
    }

    @Test
    fun aSessionThatCantChooseDimsTheChoicesAndSaysWhy() = runComposeUiTest {
        setContent { AppPreview { ActivityDefaultsUi(ActivityDefaultsSamples.all.getValue("locked")) } }
        onNodeWithText("Sign in again", substring = true).performScrollTo().assertExists()
        onNodeWithText("Who can see new activities").performClick()
        onNodeWithText("People who follow you").assertIsNotEnabled()
    }

    @Test
    fun followersWithoutApprovalIsExplainedInALineWithMore() = runComposeUiTest {
        setContent { AppPreview { ActivityDefaultsUi(ActivityDefaultsSamples.default) } }
        onNodeWithText("Anyone who follows you can see what you share with Followers.").performScrollTo().assertExists()
        onNodeWithText("Turn on Approve followers", substring = true).assertDoesNotExist()
    }

    /** data/outbox: a change still waiting to upload says so at the top of the page. */
    @Test
    fun aChangeWaitingToUploadSaysSo() = runComposeUiTest {
        setContent { AppPreview { ActivityDefaultsUi(ActivityDefaultsSamples.all.getValue("saveWaiting")) } }
        onNodeWithText("Your last change here is waiting to upload", substring = true).assertExists()
    }

    /** feed/formy-mirror: the switch sends the choice, and a session from before the setting is told to sign in again. */
    @Test
    fun theShareSwitchTurnsSharingOnAndAnOldSessionIsToldToSignInAgain() = runComposeUiTest {
        val events = mutableListOf<ActivityDefaultsEvent>()
        var state by mutableStateOf(ActivityDefaultsSamples.default.copy(eventSink = { events += it }))
        setContent { AppPreview { ActivityDefaultsUi(state) } }
        onNodeWithText("Share Public activities with other apps").performScrollTo().performClick()
        assertEquals(ActivityDefaultsEvent.SharingChanged(true), events.last())
        state = ActivityDefaultsSamples.all.getValue("sharingSignInAgain")
        onNodeWithText("Sign in again to share with other apps.").performScrollTo().assertExists()
        onNodeWithText("Share Public activities with other apps").assertIsNotEnabled()
    }

    /** feed/formy-adoption: the Other apps card offers Bring in all only while there's a shared workout to bring in. */
    @Test
    fun bringInAllShowsOnlyWhenOfferedAndOpensTheImport() = runComposeUiTest {
        val events = mutableListOf<ActivityDefaultsEvent>()
        var state by mutableStateOf(ActivityDefaultsSamples.default.copy(eventSink = { events += it }))
        setContent { AppPreview { ActivityDefaultsUi(state) } }
        onNodeWithText("Bring in workouts from other apps").assertDoesNotExist()
        state = ActivityDefaultsSamples.all.getValue("bringInAll").copy(eventSink = { events += it })
        onNodeWithText("Bring in workouts from other apps").performScrollTo().performClick()
        assertEquals(ActivityDefaultsEvent.BringInAll, events.last())
    }

    /** feed/formy-adoption: following other apps' deletes is a switch in Other apps, on by default, that sends the choice. */
    @Test
    fun followingDeletesIsOnByDefaultAndTurnsOff() = runComposeUiTest {
        val events = mutableListOf<ActivityDefaultsEvent>()
        setContent { AppPreview { ActivityDefaultsUi(ActivityDefaultsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("When you delete a workout in the app that shared it", substring = true).performScrollTo().assertExists()
        onNodeWithText("Delete here when deleted in another app").performScrollTo().performClick()
        assertEquals(ActivityDefaultsEvent.FollowDeletesChanged(false), events.last())
    }

    /** feed/photo-descriptions: the reminder switch turns the photo-description reminder off on this device. */
    @Test
    fun theReminderSwitchTurnsThePhotoReminderOff() = runComposeUiTest {
        val events = mutableListOf<ActivityDefaultsEvent>()
        val state = ActivityDefaultsSamples.default.copy(eventSink = { events += it })
        setContent { AppPreview { ActivityDefaultsUi(state) } }
        onNodeWithText("Remind me to describe photos").performScrollTo().performClick()
        assertEquals(ActivityDefaultsEvent.RemindToDescribeChanged(false), events.last())
    }
}
