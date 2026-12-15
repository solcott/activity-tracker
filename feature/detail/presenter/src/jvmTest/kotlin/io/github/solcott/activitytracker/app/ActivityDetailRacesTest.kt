package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailEvent
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The Race card on the athlete's own activity (segments/race-boards, design 3B): the race, its time, and the choice to be shown. */
class ActivityDetailRacesTest : ActivityDetailTestBase() {
    private val race = "at://did:plc:lonepeak/${Nsid.CALENDAR_EVENT}/3krace"
    private val finished = """{"races":[{"event":"$race","name":"Corner Canyon Classic","elapsedSeconds":7110,"shownOnResults":false}]}"""

    // From the activity: theo opens his own ride from May 16.
    @Test
    fun theirOwnRideShowsTheRaceCardWithTheSwitchOffAndTurnsItOn() = runTest {
        author = staleAlice
        viewer = finished
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val page = awaitUntil { it.loaded()?.shownRaces?.isNotEmpty() == true }.page()!!
            val card = page.shownRaces.single()
            assertEquals(
                AppText.dotted(
                    AppText.written("Corner Canyon Classic"),
                    AppText.named("race_finished_in", AppText.written("1:58:30")),
                ),
                card.line,
            )
            assertFalse(card.shown, "off until they choose it")
            assertNull(page.raceSignInNotice)
            assertTrue(page.canSwitch(card))

            page.eventSink(ActivityDetailEvent.ShowOnResults(race, shown = true))
            val shown = awaitUntil { it.loaded()?.shownRaces?.singleOrNull()?.let { c -> c.shown && !c.choosing } == true }.page()!!
            assertTrue(shown.shownRaces.single().shown)
            assertEquals(true, r.races.choices.value[AtUri(race)]?.shown, "written through the race choice every place shares")

            shown.eventSink(ActivityDetailEvent.ShowOnResults(race, shown = false))
            awaitUntil { it.loaded()?.shownRaces?.singleOrNull()?.let { c -> !c.shown && !c.choosing } == true }
            assertNotEquals(true, r.races.choices.value[AtUri(race)]?.shown, "off again: nothing of this session's says shown")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theCardOpensTheRacePage() = runTest {
        author = staleAlice
        viewer = finished
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenterOf(repos(), navigator = navigator)) {
            awaitUntil { it.loaded()?.shownRaces?.isNotEmpty() == true }.page()!!.eventSink(ActivityDetailEvent.OpenRace(race))
            assertEquals(ClubEventScreen("did:plc:lonepeak", "3krace"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Another viewer: someone else opens theo's ride. The AppView serves them no races; were any served, the page shows none.
    @Test
    fun anotherViewerSeesNoRaceCard() = runTest {
        viewer = finished
        presenterTestOf(presenterOf(repos())) {
            val page = awaitLoaded()
            assertFalse(page.isOwn)
            assertTrue(page.shownRaces.isEmpty())
            assertNull(page.raceSignInNotice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A session whose grant can't write the choice shows the sign-in-again note in place of a usable switch. */
    @Test
    fun aSessionThatCantChooseIsAskedToSignInAgain() = runTest {
        author = staleAlice
        viewer = finished
        presenterTestOf(presenterOf(repos(scope = "atproto transition:generic"))) {
            val page = awaitUntil { it.loaded()?.shownRaces?.isNotEmpty() == true }.page()!!
            assertNotNull(page.raceSignInNotice)
            assertFalse(page.canSwitch(page.shownRaces.single()))
            cancelAndIgnoreRemainingEvents()
        }
    }
}
