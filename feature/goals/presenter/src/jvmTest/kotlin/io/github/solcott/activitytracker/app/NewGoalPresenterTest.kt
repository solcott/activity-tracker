package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.NewGoalEvent
import io.github.solcott.activitytracker.app.goals.NewGoalPresenter
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.goals.NewGoalState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.SegmentChoice
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/**
 * The new goal form (goals/goals-page): it adds the goal at Only me, once, compares it with the athlete's history and asks before dropping.
 */
class NewGoalPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun test(
        screen: NewGoalScreen = NewGoalScreen(),
        navigator: FakeNavigator = FakeNavigator(screen),
        block: suspend ReceiveTurbine<NewGoalState>.(SessionTestFixture.Repos) -> Unit,
    ) {
        val repos = fixture.repos()
        presenterTestOf(
            { NewGoalPresenter(screen, navigator, repos.goals, repos.units, repos.segmentStars, repos.segmentLookups, Clock.System) },
            block = { block(repos) },
        )
    }

    @Test
    fun aSegmentTimeOffersTheSegmentsWithEffortsAndSavesTheTime() = runTest {
        val ridge = SegmentChoice(AtUri("at://did:plc:carol/${Nsid.FEED_SEGMENT}/3kr"), cid = Cid("bafyridge"), name = "Ridge Trail")
        fixture.markPreview = GetMarkPreview.Output(segments = listOf(ridge), best = 245)
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            awaitUntil { it.content.hasLoaded }.eventSink(NewGoalEvent.KindChosen(GoalKind.MARK))
            val form = awaitUntil { it.segments.isNotEmpty() }
            assertFalse(form.showsSports, "a mark's subject says what counts")
            assertTrue(form.offersSayWhenMet)
            form.eventSink(NewGoalEvent.SegmentChosen(form.segments.single()))
            form.target.setTextAndPlaceCursorAtEnd("4:00")
            val ready = awaitUntil { it.draft != null && it.markBest == 245 }
            assertEquals("goal_mark_your_best", (ready.markBestLine as AppText.Named).name)
            ready.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            val goal = repos.goals.goals(fixture.did.value).single().record
            assertEquals(GoalKind.MARK, goal.kind)
            assertEquals(MarkSubject.SEGMENT_TIME, goal.mark?.subject)
            assertEquals(ridge.uri, goal.mark?.segment?.uri)
            assertEquals(240, goal.targets?.single()?.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openingFromASegmentPresetsATimeOnIt() = runTest {
        fixture.ownSegments["3khill"] = "active"
        val hill = "at://${fixture.did.value}/${Nsid.FEED_SEGMENT}/3khill"
        test(screen = NewGoalScreen(segment = hill)) { _ ->
            val form = awaitUntil { it.segment != null }
            assertEquals(GoalKind.MARK, form.kind)
            assertEquals(MarkSubject.SEGMENT_TIME, form.subject)
            assertEquals("Hill", form.segment?.name)
            assertEquals(hill, form.segments.first().uri)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editingAMarkNamesItsSegmentAndOffersIt() = runTest {
        fixture.ownSegments["3khill"] = "active"
        val hill = "at://${fixture.did.value}/${Nsid.FEED_SEGMENT}/3khill"
        val mark = TestGoals.mark(owner = fixture.did.value)
        val record = mark.record.copy(mark = mark.record.mark?.copy(segment = StrongRef(AtUri(hill), Cid("bafysegx"))))
        fixture.servedGoals += mark.copy(record = record)
        test(screen = NewGoalScreen(uri = mark.uri.value)) { _ ->
            // Named as the segment is, never as the goal ("Ridge Trail under 4:00"), and among the picker's choices.
            val form = awaitUntil { it.segment?.name == "Hill" }
            assertEquals(hill, form.segment?.uri)
            assertTrue(form.segments.any { it.uri == hill })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anFtpMarkOffersNoSwitchAndTakesWatts() = runTest {
        test { _ ->
            awaitUntil { it.content.hasLoaded }.eventSink(NewGoalEvent.KindChosen(GoalKind.MARK))
            awaitUntil { it.showsMark }.eventSink(NewGoalEvent.SubjectChosen(MarkSubject.FTP))
            val form = awaitUntil { it.subject == MarkSubject.FTP }
            assertFalse(form.offersSayWhenMet)
            form.eventSink(NewGoalEvent.SayWhenMetChanged(on = true))
            form.target.setTextAndPlaceCursorAtEnd("260")
            val draft = awaitUntil { it.draft != null }.draft!!
            assertEquals(260, draft.targets?.single()?.value)
            assertNull(draft.sayWhenMet, "an FTP mark never says when it's met")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun addingAGoalSavesItAtOnlyMe() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            val form = awaitUntil { it.content.hasLoaded }
            assertEquals(Visibility.SELF, form.visibility)
            form.eventSink(NewGoalEvent.SportToggled(Sport.RUN))
            form.target.setTextAndPlaceCursorAtEnd("40")
            val ready = awaitUntil { it.draft != null }
            assertEquals("goal_name_volume_every", (ready.changesTitle as AppText.Named).name, "the save bar names the goal")
            ready.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            val goal = repos.goals.goals(fixture.did.value).single()
            assertEquals(Visibility.SELF, goal.visibility)
            assertEquals(GoalEvery.WEEK, goal.record.every)
            assertEquals(40_000, goal.record.targets?.single()?.value)
            assertNull(goal.record.sayWhenMet, "Say when it's met is off unless switched on")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun sayWhenMetSwitchedOnIsSaved() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            val form = awaitUntil { it.content.hasLoaded }
            assertFalse(form.sayWhenMet)
            form.target.setTextAndPlaceCursorAtEnd("40")
            form.eventSink(NewGoalEvent.SayWhenMetChanged(on = true))
            awaitUntil { it.sayWhenMet && it.draft != null }.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            assertEquals(true, repos.goals.goals(fixture.did.value).single().record.sayWhenMet)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDoubleTappedAddGoalSavesOnce() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            val form = awaitUntil { it.content.hasLoaded }
            form.target.setTextAndPlaceCursorAtEnd("40")
            val ready = awaitUntil { it.draft != null }
            ready.eventSink(NewGoalEvent.Save)
            ready.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            testScheduler.advanceUntilIdle()
            navigator.expectNoGoToEvents()
            navigator.expectNoPopEvents()
            assertEquals(1, repos.goals.goals(fixture.did.value).size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun addingWithAFieldMissingSaysSoAndStays() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            awaitUntil { it.content.hasLoaded }.eventSink(NewGoalEvent.Save)
            assertTrue(awaitUntil { it.incomplete }.incomplete)
            navigator.expectNoGoToEvents()
            navigator.expectNoPopEvents()
            assertTrue(repos.goals.goals(fixture.did.value).isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theTargetIsComparedWithTheLastPeriods() = runTest {
        fixture.goalHistoryPreview = listOf(31_000, 44_000, 38_000, 41_000)
        test { _ ->
            awaitUntil { it.content.hasLoaded }.target.setTextAndPlaceCursorAtEnd("40")
            val compared = awaitUntil { it.historyLine != null }
            assertEquals(listOf(31_000, 44_000, 38_000, 41_000), compared.history)
            compared.eventSink(NewGoalEvent.KindChosen(GoalKind.EVENT))
            assertTrue(awaitUntil { it.kind == GoalKind.EVENT }.history.isEmpty(), "an event compares nothing")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cancellingAfterTypingAsksFirst() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { _ ->
            val form = awaitUntil { it.content.hasLoaded }
            assertFalse(form.edited)
            form.target.setTextAndPlaceCursorAtEnd("40")
            awaitUntil { it.edited }.eventSink(NewGoalEvent.Back)
            assertNotNull(awaitUntil { it.confirmDiscard })
            navigator.expectNoGoToEvents()
            navigator.expectNoPopEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun segmentsThatCantBeReadAreNotNoneAndCanBeReadAgain() = runTest {
        fixture.offline = true
        test { _ ->
            awaitUntil { it.content.hasLoaded }.eventSink(NewGoalEvent.KindChosen(GoalKind.MARK))
            val failed = awaitUntil { it.segmentsContent.errorOrNull != null }
            assertFalse(failed.showsNoSegments)
            fixture.offline = false
            failed.eventSink(NewGoalEvent.RetrySegments)
            assertTrue(awaitUntil { it.segmentsContent.hasLoaded }.showsNoSegments, "read, and there are none")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openingFromASegmentOfflineNeverSaysThereAreNone() = runTest {
        fixture.ownSegments["3khill"] = "active"
        val hill = "at://${fixture.did.value}/${Nsid.FEED_SEGMENT}/3khill"
        fixture.offline = true
        test(screen = NewGoalScreen(segment = hill)) { _ ->
            val failed = awaitUntil { it.segmentsContent.errorOrNull != null }
            assertFalse(failed.showsNoSegments)
            assertNull(failed.segment)
            fixture.offline = false
            failed.eventSink(NewGoalEvent.RetrySegments)
            val read = awaitUntil { it.segment != null && it.segmentsContent.hasLoaded }
            assertEquals("Hill", read.segment?.name)
            assertFalse(read.showsNoSegments)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
