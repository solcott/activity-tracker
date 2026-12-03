package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.ClubsSettingsEvent
import io.github.solcott.activitytracker.app.settings.ClubsSettingsPresenter
import io.github.solcott.activitytracker.app.settings.ClubsSettingsScreen
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
        presenterTestOf({ ClubsSettingsPresenter(navigator, repos.clubs, repos.clubPrefs) }) {
            awaitItem().eventSink(ClubsSettingsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun listsTheClubsShownByDefault() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs) }) {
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
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs) }) {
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
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs) }) {
            awaitUntil { it.showByDefault == true }.eventSink(ClubsSettingsEvent.ShowByDefaultChanged(false))
            awaitUntil { !it.saving && it.showByDefault == false }
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.parseToJsonElement(assertNotNull(fixture.clubPrefs)).jsonObject
        assertEquals("true", saved.getValue("hideByDefault").jsonPrimitive.content)
    }

    /** clubs/club-feed, Save fails: the switch returns to its earlier value and the page says it couldn't save. */
    @Test
    fun aFailedSaveShowsTheEarlierValueAndWhy() = runTest {
        val repos = repos()
        presenterTestOf({ ClubsSettingsPresenter(FakeNavigator(ClubsSettingsScreen), repos.clubs, repos.clubPrefs) }) {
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
}
