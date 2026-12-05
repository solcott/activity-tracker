package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.CalendarFeedEvent
import io.github.solcott.activitytracker.app.settings.ClubsSettingsEvent
import io.github.solcott.activitytracker.app.settings.ClubsSettingsPresenter
import io.github.solcott.activitytracker.app.settings.ClubsSettingsScreen
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Settings → Clubs (clubs/club-feed): the default and a switch per club, each saved at once, a failure showing the earlier value. */
class ClubsSettingsPresenterTest {
    private val fixture = SessionTestFixture().apply { inAClub = true }
    private val lonePeak = "did:plc:lonepeak"

    private suspend fun repos() = fixture.repos()

    @Test
    fun backPops() = runTest {
        val repos = repos()
        val navigator = FakeNavigator(ClubsSettingsScreen)
        presenterTestOf({ ClubsSettingsPresenter(navigator, repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            awaitItem().eventSink(ClubsSettingsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun listsTheClubsShownByDefault() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.showByDefault != null }
            assertEquals(true, loaded.showByDefault, "no record: shown")
            assertEquals(listOf("Lone Peak Runners"), loaded.rows.map { it.name })
            assertEquals(true, loaded.rows.single().shown)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** clubs/club-feed, One club off: the club's switch saves it to the athlete's `self` space. */
    @Test
    fun turningOneClubOffSavesIt() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.showByDefault != null }
            loaded.eventSink(ClubsSettingsEvent.ClubShownChanged(lonePeak, false))
            val off = awaitUntil { !it.saving && it.rows.singleOrNull()?.shown == false }
            assertNull(off.error)
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals(Nsid.ACTOR_CLUB_PREFS, saved.getValue("\$type").jsonPrimitive.content)
        assertEquals(listOf(lonePeak), saved.getValue("hiddenClubs").jsonArray.map { it.jsonPrimitive.content })
    }

    /** clubs/club-feed, Default off: the default saves at once. */
    @Test
    fun theDefaultSavesAtOnce() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            awaitUntil { it.showByDefault == true }.eventSink(ClubsSettingsEvent.ShowByDefaultChanged(false))
            awaitUntil { !it.saving && it.showByDefault == false }
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals("true", saved.getValue("hideByDefault").jsonPrimitive.content)
    }

    /** One save at a time: a switch changed while another saves is ignored, never shown and then dropped. */
    @Test
    fun aChangeWhileSavingIsIgnored() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.showByDefault == true }
            val gate = CompletableDeferred<Unit>()
            fixture.gate = gate
            loaded.eventSink(ClubsSettingsEvent.ClubShownChanged(lonePeak, false))
            val saving = awaitUntil { it.saving }
            assertFalse(saving.canChangeClubs, "the switches wait for the save")
            saving.eventSink(ClubsSettingsEvent.ShowByDefaultChanged(false))
            testScheduler.runCurrent()
            // Ignored, the change publishes no state; before, it showed until the first save ended and then went back.
            runCatching { expectMostRecentItem() }
                .getOrNull()
                ?.let {
                    assertEquals(true, it.showByDefault, "the change made meanwhile isn't shown")
                }
            fixture.gate = null
            gate.complete(Unit)
            val done = awaitUntil { !it.saving && it.rows.singleOrNull()?.shown == false }
            assertEquals(true, done.showByDefault)
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertNull(saved["hideByDefault"], "only the first change was saved")
    }

    /** clubs/club-feed, Save fails: the switch returns to its earlier value and the page says it couldn't save. */
    @Test
    fun aFailedSaveShowsTheEarlierValueAndWhy() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.showByDefault != null }
            fixture.failWrites = true
            loaded.eventSink(ClubsSettingsEvent.ClubShownChanged(lonePeak, false))
            val failed = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.SaveClubFeedChoice, failed.error?.kind)
            assertEquals(true, failed.rows.single().shown, "back at its earlier value")
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(fixture.clubPrefs)
    }

    /** clubs/club-stats: one club's Stats switch saves it to the athlete's `self` space beside the feed choices. */
    @Test
    fun leavingOneClubsStatsSavesIt() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.listedInStats != null }
            assertEquals(true, loaded.listedIn(loaded.rows.single()), "no record: listed")
            loaded.eventSink(ClubsSettingsEvent.ClubListedChanged(lonePeak, false))
            val off = awaitUntil { !it.saving && it.rows.singleOrNull()?.listed == false }
            assertNull(off.error)
            assertEquals(true, off.rows.single().shown, "the feed choice stays")
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals(listOf(lonePeak), saved.getValue("statsHiddenClubs").jsonArray.map { it.jsonPrimitive.content })
    }

    /** clubs/club-stats, Stats default off: saved at once, and each club's Stats switch can't be changed until it's back on. */
    @Test
    fun leavingEveryClubsStatsSavesItAndHoldsEachClubsSwitch() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            awaitUntil { it.listedInStats == true && it.clubs.hasLoaded }.eventSink(ClubsSettingsEvent.ListedInStatsChanged(false))
            val off = awaitUntil { !it.saving && it.listedInStats == false }
            assertFalse(off.canChangeClubStats)
            assertFalse(off.listedIn(off.rows.single()))
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals("true", saved.getValue("statsHidden").jsonPrimitive.content)
    }

    @Test
    fun aClubsCalendarFeedOpensToItsUrlAndResetsOnlyOnceAsked() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            awaitUntil { it.clubs.hasLoaded }.calendarFeeds.eventSink(CalendarFeedEvent.Toggle(lonePeak))
            val opened = awaitUntil { it.calendarFeeds.url != null }.calendarFeeds
            assertTrue(opened.isOpen(lonePeak))
            assertEquals("https://appview.test/calendar/feed1.ics", opened.url)
            opened.eventSink(CalendarFeedEvent.AskReset)
            awaitUntil { it.calendarFeeds.confirmingReset }.calendarFeeds.eventSink(CalendarFeedEvent.ConfirmReset(false))
            val dismissed = awaitUntil { !it.calendarFeeds.confirmingReset }
            assertEquals(1, fixture.calendarFeedVersion, "a dismissed reset changes nothing")
            dismissed.calendarFeeds.eventSink(CalendarFeedEvent.AskReset)
            awaitUntil { it.calendarFeeds.confirmingReset }.calendarFeeds.eventSink(CalendarFeedEvent.ConfirmReset(true))
            val reset = awaitUntil { it.calendarFeeds.url?.endsWith("feed2.ics") == true }
            assertEquals("https://appview.test/calendar/feed2.ics", reset.calendarFeeds.url)
            reset.calendarFeeds.eventSink(CalendarFeedEvent.Toggle(lonePeak))
            assertNull(awaitUntil { it.calendarFeeds.open == null }.calendarFeeds.open)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
