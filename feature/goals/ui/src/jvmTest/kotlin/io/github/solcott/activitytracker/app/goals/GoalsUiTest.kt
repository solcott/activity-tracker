package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Goals page, a goal's page, the form and Pause goals (goals/goals-page, goals/goal-pauses). */
@OptIn(ExperimentalTestApi::class)
class GoalsUiTest {
    /** A goal's panel, read as one: its name, value and target. */
    private fun panel(name: String) = hasContentDescription(name, substring = true)

    @Test
    fun thePageShowsThisWeekAndTheLongerGoals() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.loaded) } }
        onNodeWithContentDescription("Run 40 km a week: 22 of 40 km · On pace").assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(panel("Ride 600 km in December"))
        onNode(panel("Ride 600 km in December")).assertExists()
    }

    @Test
    fun twoMarksAreListedAfterEvents() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.variants.getValue("twoMarks")) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Now 248 W · 12 W to go"))
        onNodeWithText("Marks").assertExists()
        onNodeWithText("FTP 260 W").assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Best 4:05 · 5 s to go · by Jan 31, 2027"))
        onNodeWithText("Ridge Trail under 4:00").assertExists()
        onNodeWithText("4:05").assertExists()
    }

    @Test
    fun oneClubGoalShowsTheClubsTotalAndTheAthletesShare() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.variants.getValue("oneClubGoal")) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("You gave 214 km"))
        onNodeWithText("Club").assertExists()
        onNode(panel("10,000 km in December")).assertExists()
    }

    @Test
    fun anEmptyPageOffersTheClubsGoalToJoin() = runComposeUiTest {
        var joined: String? = null
        val state = GoalsSamples.variants.getValue("fromYourClubs")
        setContent { AppPreview { GoalsUi(state.copy(eventSink = { if (it is GoalsEvent.JoinClubGoal) joined = it.uri })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lone Peak Riders · 39% there"))
        onNodeWithText("From your clubs").assertExists()
        onNodeWithText("Join").performClick()
        assertEquals(ClubGoalFixtures.uri.value, joined)
    }

    @Test
    fun aRemovedClubGoalSaysSoWithDelete() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.variants.getValue("clubRemoved")) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("This club goal was removed"))
        onNodeWithText("Delete").assertExists()
        onNodeWithText("3,920 km · ", substring = true).assertDoesNotExist()
    }

    @Test
    fun anUnlistedMemberIsOfferedListMe() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.variants.getValue("clubNotListed")) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("List me"))
        onNodeWithText("You're not listed in this club's stats").assertExists()
        onNodeWithText("You gave 214 km").assertDoesNotExist()
    }

    @Test
    fun anUnlistedMemberWhoLeftEveryClubsStatsSeesTheNoteAlone() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.variants.getValue("clubNotListed").copy(statsHiddenEverywhere = true)) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("You're not listed in this club's stats"))
        onNodeWithText("List me").assertDoesNotExist()
    }

    @Test
    fun someoneElsesEmptyPageOffersNoFirstGoal() = runComposeUiTest {
        var own by mutableStateOf(true)
        setContent {
            AppPreview { GoalsUi(if (own) GoalsSamples.all.getValue("empty") else GoalsSamples.variants.getValue("othersEmpty")) }
        }
        onNodeWithText("Set your first goal").assertExists()
        onNodeWithText("Sessions").assertExists()
        own = false
        onNodeWithText("No goals to show").assertExists()
        onNodeWithText("Set your first goal").assertDoesNotExist()
        onNodeWithText("Sessions").assertDoesNotExist()
    }

    @Test
    fun aMetWeekNamesTheRunThatSaidSoToItsAthleteAlone() = runComposeUiTest {
        var own by mutableStateOf(true)
        val events = mutableListOf<GoalsEvent>()
        val met = GoalsSamples.variants.getValue("weekMet")
        setContent { AppPreview { GoalsUi(met.copy(isOwn = own, eventSink = { events += it })) } }
        onNodeWithText("Wednesday’s run said so").assertExists()
        onNodeWithText(
                "“Weekly distance goal met” shows on Frosty river loop to whoever can see that run. The goal and its numbers stay Only me.",
            )
            .assertExists()
        onNodeWithTag(GoalTags.MARKED_BY).performClick()
        assertEquals(GoalsEvent.OpenActivity(GoalFixtures.runDistanceMet.current!!.metBy!!.uri.value), events.single())
        own = false
        onNodeWithText("Wednesday’s run said so").assertDoesNotExist()
    }

    @Test
    fun aSkippedWeekOffersUndo() = runComposeUiTest {
        val events = mutableListOf<GoalsEvent>()
        val skipped = GoalsSamples.variants.getValue("skipped")
        setContent { AppPreview { GoalsUi(skipped.copy(eventSink = { events += it })) } }
        onNodeWithText("Undo").performClick()
        assertEquals(GoalsEvent.Skip(GoalFixtures.runDistance.uri.value, undo = true), events.single())
    }

    @Test
    fun aMarksAttemptsShowWithNoPauseOrSkip() = runComposeUiTest {
        setContent { AppPreview { GoalDetailUi(GoalDetailSamples.variants.getValue("mark")) } }
        onNodeWithText("Segment time".uppercase(), substring = true, ignoreCase = true).assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("5 attempts · best 3:58"))
        onNodeWithText("5 attempts · best 3:58").assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Change the goal", substring = true))
        onNodeWithText("Say when it’s met").assertExists()
        onNodeWithText("Pause or skip").assertDoesNotExist()
    }

    @Test
    fun anFtpMarkOffersNoSayWhenMet() = runComposeUiTest {
        setContent { AppPreview { GoalDetailUi(GoalDetailSamples.variants.getValue("ftpMark")) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Change the goal", substring = true))
        onNodeWithText("Say when it’s met").assertDoesNotExist()
    }

    @Test
    fun aMarkFormShowsTheSegmentAndTheAthletesBest() = runComposeUiTest {
        setContent { AppPreview { NewGoalUi(NewGoalSamples.variants.getValue("mark")) } }
        onNodeWithText("Ridge Trail").assertExists()
        onNodeWithText("Your best: 4:05").assertExists()
        onNodeWithText("Sports").assertDoesNotExist()
    }

    @Test
    fun anFtpMarkFormOffersNoSayWhenMet() = runComposeUiTest {
        setContent { AppPreview { NewGoalUi(NewGoalSamples.variants.getValue("ftpMark")) } }
        onNodeWithText("Watts").assertExists()
        onNodeWithText("Say when it’s met").assertDoesNotExist()
    }

    @Test
    fun aGoalOpensItsPage() = runComposeUiTest {
        val events = mutableListOf<GoalsEvent>()
        setContent { AppPreview { GoalsUi(GoalsSamples.loaded.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(panel("Ride 600 km in December"))
        onNode(panel("Ride 600 km in December")).performClick()
        assertEquals(GoalsEvent.Open(GoalFixtures.december.uri.value), events.single())
    }

    @Test
    fun aMetPanelReadsItsTotalAsMetAndOpensItsGoal() = runComposeUiTest {
        val events = mutableListOf<GoalsEvent>()
        val met = GoalsSamples.variants.getValue("allMet")
        setContent { AppPreview { GoalsUi(met.copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("Run 40 km a week: 41 of 40 km · Met").performClick()
        assertEquals(GoalsEvent.Open(GoalFixtures.runDistance.uri.value), events.single())
    }

    @Test
    fun aGoalsOwnPageLeadsWithThisPeriodsPanel() = runComposeUiTest {
        setContent { AppPreview { GoalDetailUi(GoalDetailSamples.loaded) } }
        onNodeWithContentDescription("Run 40 km a week: 22 of 40 km · On pace · This week, 3 days left").assertExists()
    }

    @Test
    fun theOwnersGoalPageEndsWithEndThisGoal() = runComposeUiTest {
        val events = mutableListOf<GoalDetailEvent>()
        setContent { AppPreview { GoalDetailUi(GoalDetailSamples.loaded.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("End this goal"))
        onNodeWithText("End this goal").performClick()
        assertEquals(GoalDetailEvent.End, events.single())
    }

    @Test
    fun theFormNamesWhoSeesIt() = runComposeUiTest {
        setContent { AppPreview { NewGoalUi(NewGoalSamples.loaded) } }
        onNodeWithText("Who sees it").performScrollTo().assertExists()
    }

    @Test
    fun pausingTicksEveryGoal() = runComposeUiTest {
        setContent { AppPreview { GoalPausesUi(GoalPausesSamples.loaded) } }
        onAllNodesWithText("Run 40 km a week")[0].assertExists()
    }

    @Test
    fun choosingPauseSendsItAndItsDateCanBeCleared() = runComposeUiTest {
        val events = mutableListOf<GoalDetailEvent>()
        val choosing = GoalDetailSamples.variants.getValue("choosingPause")
        setContent { AppPreview { GoalDetailUi(choosing.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Jan 4, 2027"))
        onNodeWithText("Clear").performClick()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Pause"))
        onNodeWithText("Pause").performClick()
        assertEquals(listOf(GoalDetailEvent.PauseUntilChanged(null), GoalDetailEvent.PauseChosen(GoalPauseChoice.Pause)), events)
    }

    @Test
    fun theSwitchsLineFollowsTheGoal() = runComposeUiTest {
        var form by mutableStateOf(NewGoalSamples.loaded)
        val events = mutableListOf<NewGoalEvent>()
        setContent { AppPreview { NewGoalUi(form.copy(eventSink = { events += it })) } }
        val weekly = "The activity that meets it says “Weekly distance goal met”, never the numbers."
        onNodeWithText(weekly).performScrollTo().assertExists()
        form = NewGoalSamples.loaded.copy(measure = GoalMeasure.MOVING_TIME, every = GoalEvery.MONTH)
        onNodeWithText("The activity that meets it says “Monthly moving time goal met”, never the numbers.").assertExists()
        // The row is the switch; after scrolling it can sit under the form's bottom bar, so its own action is used.
        onNodeWithTag(GoalTags.SAY_WHEN_MET).assertIsToggleable().assertIsOff().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(NewGoalEvent.SayWhenMetChanged(on = true), events.single())
    }

    @Test
    fun addGoalSavesTheForm() = runComposeUiTest {
        val events = mutableListOf<NewGoalEvent>()
        setContent { AppPreview { NewGoalUi(NewGoalSamples.loaded.copy(eventSink = { events += it })) } }
        onNodeWithText("Add goal").performClick()
        assertEquals(NewGoalEvent.Save, events.single())
    }

    @Test
    fun unreadSegmentsSayWhyAndNotToStarOne() = runComposeUiTest {
        val state =
            NewGoalSamples.all
                .getValue(SampleKind.LOADED)
                .copy(kind = GoalKind.MARK, segmentsContent = ContentState(Unit, null, LoadStatus.Failed(DataError.Network)))
        setContent { AppPreview { NewGoalUi(state) } }
        onNodeWithTag(TestTags.LOAD_ERROR, useUnmergedTree = true).assertExists()
        onNodeWithText("Star a segment or ride one to set a time on it").assertDoesNotExist()
    }
}
