package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.ui.SIGN_IN_CARD_TAG
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.collections.immutable.persistentListOf

/**
 * A segment and a trail shared with someone who isn't signed in (segments/signed-out-segment-pages): Share (Copy link on desktop) and the
 * card, no star.
 */
@OptIn(ExperimentalTestApi::class)
class SignedOutSegmentUiTest {
    @Test
    fun theSegmentHasShareAndTheCardButNoStar() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        val state = SegmentSamples.signedOut.copy(eventSink = { events += it })
        val name = state.signedOut!!.authorName
        setContent { AppPreview { SharedSegmentUi(state) } }
        onNodeWithContentDescription("Copy link").assertExists()
        onNodeWithContentDescription("Star segment").assertDoesNotExist()
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo()
        onNodeWithText("Find your place on $name").assertExists()
        // The card sits low in the map's sheet, whose middle height can leave it under the fold: press it through its click action.
        onNodeWithText("Sign in").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<SegmentEvent>(SegmentEvent.AskSignIn(SignInReason.Leaderboard)), events)
    }

    @Test
    fun reportConditionsShowsAloneAndAsksToSignIn() = runComposeUiTest {
        val events = mutableListOf<ReportEvent>()
        val state = SegmentSamples.signedOut.let { it.copy(reports = it.reports.copy(eventSink = { event -> events += event })) }
        setContent { AppPreview { SharedSegmentUi(state) } }
        onNodeWithText("Add photos").assertDoesNotExist()
        onNodeWithText("Report conditions").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ReportEvent>(ReportEvent.Open), events)
    }

    @Test
    fun aRankedTrackShowsBestLapsAloneWithItsLeader() = runComposeUiTest {
        val track = LapTrackSamples.cycleCircuit
        val leader = checkNotNull(track.leaderboard?.leader)
        val state =
            track.copy(
                efforts = persistentListOf(),
                leaderboard = LeaderboardSummary(leader, viewer = null),
                signedOut = SignedOutViewer(checkNotNull(track.segment).currentName),
            )
        setContent { AppPreview { SharedSegmentUi(state) } }
        onNodeWithText("Best laps").performScrollTo().assertExists()
        onNodeWithText("5:01.8", substring = true).assertExists()
        onNodeWithText("You:", substring = true).assertDoesNotExist()
        onNodeWithText("Mayor").assertDoesNotExist()
    }

    @Test
    fun aSegmentWithNoBoardsStillHasTheCard() = runComposeUiTest {
        val lift = SegmentSamples.lift
        val state = lift.copy(efforts = persistentListOf(), signedOut = SignedOutViewer(checkNotNull(lift.segment).currentName))
        assertFalse(state.showsBoards)
        setContent { AppPreview { SharedSegmentUi(state) } }
        onNodeWithText("Leaderboard").assertDoesNotExist()
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo().assertExists()
    }

    @Test
    fun aSignedInSegmentHasNoCard() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.loaded) } }
        onNodeWithContentDescription("Star segment").assertExists()
        onNodeWithTag(SIGN_IN_CARD_TAG).assertDoesNotExist()
    }

    @Test
    fun theTrailHasShareAndTheCard() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        val state = PathSamples.signedOut.copy(eventSink = { events += it })
        val name = state.signedOut!!.authorName
        setContent { AppPreview { SharedPathUi(state) } }
        onNodeWithContentDescription("Copy link").assertExists()
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo()
        onNodeWithText("Find your place on $name").assertExists()
        onNodeWithText("Create an account").performClick()
        assertEquals(listOf<PathEvent>(PathEvent.AskSignIn(SignInReason.Open, createAccount = true)), events)
    }

    @Test
    fun aSignedInTrailHasNoCard() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNodeWithTag(SIGN_IN_CARD_TAG).assertDoesNotExist()
    }
}
