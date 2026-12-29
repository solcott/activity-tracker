package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.CalendarFeedEvent
import io.github.solcott.activitytracker.app.settings.ClubsSettingsEvent
import io.github.solcott.activitytracker.app.settings.ClubsSettingsPresenter
import io.github.solcott.activitytracker.app.settings.ClubsSettingsScreen
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Settings → Clubs (clubs/club-feed): the default and a switch per club, each shown at once and queued to upload (data/outbox). */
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
        assertEquals(0, repos.activities.sync())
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
        assertEquals(0, repos.activities.sync())
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals("true", saved.getValue("hideByDefault").jsonPrimitive.content)
    }

    /** One save at a time: a switch changed while another saves is ignored, never shown and then dropped. */
    @Test
    fun aChangeWhileSavingIsIgnored() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.showByDefault == true }
            loaded.eventSink(ClubsSettingsEvent.ClubShownChanged(lonePeak, false))
            loaded.eventSink(ClubsSettingsEvent.ShowByDefaultChanged(false))
            val done = awaitUntil { !it.saving && it.rows.singleOrNull()?.shown == false }
            assertEquals(true, done.showByDefault)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync())
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertNull(saved["hideByDefault"], "only the first change was saved")
    }

    /** data/outbox: a change while the PDS can't be reached shows at once, says it's waiting to upload, and is sent later. */
    @Test
    fun aChangeOfflineShowsAtOnceSaysItsWaitingAndIsSentLater() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded && it.showByDefault != null }
            fixture.offline = true
            loaded.eventSink(ClubsSettingsEvent.ClubShownChanged(lonePeak, false))
            val waiting = awaitUntil { !it.saving && it.saveWaiting && it.rows.singleOrNull()?.shown == false }
            assertNull(waiting.error)
            assertNull(fixture.clubPrefs, "not sent yet")

            fixture.offline = false
            assertEquals(0, repos.activities.sync())
            awaitUntil { !it.saveWaiting }
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals(listOf(lonePeak), saved.getValue("hiddenClubs").jsonArray.map { it.jsonPrimitive.content })
    }

    /** A session whose grant doesn't list the choices can't change them, and queues nothing that the PDS would refuse. */
    @Test
    fun aSessionThatCantWriteTheChoicesQueuesNothing() = runTest {
        fixture.scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}"
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val loaded = awaitUntil { it.clubs.hasLoaded }
            assertFalse(loaded.canUse)
            assertFalse(loaded.canChangeClubs)
            loaded.eventSink(ClubsSettingsEvent.ClubShownChanged(lonePeak, false))
            testScheduler.runCurrent()
            assertFalse(repos.clubPrefs.waiting.first())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync())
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
        assertEquals(0, repos.activities.sync())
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
        assertEquals(0, repos.activities.sync())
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

    /** ui/content-loading: choices that can't be read say so with a Retry of their own, which reads them again. */
    @Test
    fun unreadableChoicesSayWhyAndRetryShowsThem() = runTest {
        fixture.offline = true
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs, repos.clubEvents) }) {
            val failed = awaitUntil { it.readError != null }
            assertEquals(UiError.Kind.LoadSettings, failed.readError?.kind)
            assertNull(failed.showByDefault)
            fixture.offline = false
            failed.eventSink(ClubsSettingsEvent.RetryChoices)
            val read = awaitUntil { it.showByDefault != null && it.readError == null }
            assertTrue(read.canChangeDefault)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
