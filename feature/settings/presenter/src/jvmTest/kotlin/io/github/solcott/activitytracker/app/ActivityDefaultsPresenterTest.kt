package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsEvent
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsPresenter
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsScreen
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ActivityDefaultsPresenterTest {
    private val fixture = SessionTestFixture()

    @Test
    fun backPops() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ActivityDefaultsScreen)
        presenterTestOf({ ActivityDefaultsPresenter(navigator, repos.defaults, repos.sharePrefs, repos.activities, repos.photoReminder) }) {
            awaitItem().eventSink(ActivityDefaultsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/photo-descriptions: the reminder is on until turned off here, kept on this device, and turns on again. */
    @Test
    fun theDescriptionReminderTurnsOffAndOnForThisDevice() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            awaitUntil { it.remindToDescribe }.eventSink(ActivityDefaultsEvent.RemindToDescribeChanged(false))
            awaitUntil { !it.remindToDescribe }
            assertFalse(repos.photoReminder.enabled.first())
            awaitItem().eventSink(ActivityDefaultsEvent.RemindToDescribeChanged(true))
            awaitUntil { it.remindToDescribe }
            assertTrue(repos.photoReminder.enabled.first())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/formy-adoption: following deletes reads on when never set, and turning it off saves it to the record in `self`. */
    @Test
    fun followingDeletesIsOnUntilTurnedOff() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val loaded = awaitUntil { it.followDeletes != null }
            assertEquals(true, loaded.followDeletes)
            assertTrue(loaded.canChangeFollowDeletes)
            loaded.eventSink(ActivityDefaultsEvent.FollowDeletesChanged(false))
            assertEquals(false, awaitUntil { it.followDeletes == false && !it.savingFollowDeletes }.followDeletes)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(false, repos.sharePrefs.followDeletes.value)
    }

    /** feed/formy-adoption: Bring in all is offered once the repo holds another app's workout not in the app yet, and opens the batch. */
    @Test
    fun bringInAllIsOfferedOnlyForASharedWorkoutNotYetHere() = runTest {
        val navigator = FakeNavigator(ActivityDefaultsScreen)
        val first = fixture.repos()
        presenterTestOf({ ActivityDefaultsPresenter(navigator, first.defaults, first.sharePrefs, first.activities, first.photoReminder) }) {
            assertFalse(awaitUntil { it.defaults != null }.offersBringInAll, "nothing shared")
            cancelAndIgnoreRemainingEvents()
        }
        fixture.formyRecords["3kshared"] =
            """{"${'$'}type":"${Nsid.FORMY_ACTIVITY}","sport":"run",""" +
                """"startedAt":"2026-11-02T07:00:00Z","createdAt":"2026-11-02T07:00:00Z",""" +
                """"createdWith":{"clientId":"https://kimbia.app/oauth/client-metadata.json"}}"""
        fixture.activityRecordsAt["3kshared"] = null
        val repos = fixture.repos()
        presenterTestOf({ ActivityDefaultsPresenter(navigator, repos.defaults, repos.sharePrefs, repos.activities, repos.photoReminder) }) {
            awaitUntil { it.offersBringInAll }.eventSink(ActivityDefaultsEvent.BringInAll)
            assertEquals(ImportActivityScreen(bringInAll = true), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun defaultVisibilitiesSaveCappedAndReload() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val loaded = awaitUntil { it.defaults != null }
            assertEquals(Visibility.PUBLIC, loaded.defaults?.activity, "never set: Public")
            assertEquals(
                DetailCategory.all.map { if (it == DetailCategory.GEAR) Visibility.SELF else Visibility.PUBLIC },
                loaded.defaults?.categories?.map { it.visibility },
                "Gear never set starts at Only me",
            )
            loaded.defaults!!.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.HEART_RATE, Visibility.SELF))
            // A save can finish before a frame shows it running, so each waits for its answer rather than for `saving`.
            awaitUntil { !it.saving && it.defaults?.tierOf(DetailCategory.HEART_RATE) == Visibility.SELF }
                .defaults!!
                .eventSink(VisibilityEvent.ActivityChanged(Visibility.MUTUALS))
            val saved = awaitUntil { !it.saving && it.defaults?.activity == Visibility.MUTUALS }
            assertEquals(Visibility.MUTUALS, saved.defaults?.activity)
            assertEquals(Visibility.SELF, saved.defaults?.tierOf(DetailCategory.HEART_RATE), "a narrower category stays")
            assertEquals(Visibility.MUTUALS, saved.defaults?.tierOf(DetailCategory.POWER), "a wider one is capped")
            assertEquals(persistentListOf(Visibility.MUTUALS, Visibility.SELF), saved.defaults?.categoryOptions)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued changes are sent")
        val record = AtJson.parseToJsonElement(fixture.activityDefaults!!).jsonObject
        assertEquals(Visibility.MUTUALS, record.getValue("visibility").jsonPrimitive.content)
        assertEquals(Visibility.SELF, record.getValue("details").jsonObject.getValue("heartRate").jsonPrimitive.content)
        assertFalse("chartsVisibility" in record, "no charts default")

        // Opening the page again, in a new session, reads them back.
        val again = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                again.defaults,
                again.sharePrefs,
                again.activities,
                again.photoReminder,
            )
        }) {
            val reloaded = awaitUntil { it.defaults != null }.defaults
            assertEquals(Visibility.MUTUALS, reloaded?.activity)
            assertEquals(Visibility.SELF, reloaded?.tierOf(DetailCategory.HEART_RATE))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun narrowingTheActivityDefaultCapsTheCategories() = runTest {
        fixture.activityDefaults = """{"visibility":"followers","details":{"calories":"followers"}}"""
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val defaults = awaitUntil { it.defaults != null }.defaults!!
            // A save only queues and shows the change (the outbox sends it), so `saving` may come and go between two states: wait for
            // the change itself.
            defaults.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            val narrowed = awaitUntil { !it.saving && it.defaults?.activity == Visibility.SELF }
            assertEquals(Visibility.SELF, narrowed.defaults?.activity)
            assertEquals(Visibility.SELF, narrowed.defaults?.tierOf(DetailCategory.CALORIES), "category default capped")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aChangeOfflineShowsAtOnceSaysItsWaitingAndIsSentLater() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val loaded = awaitUntil { it.defaults != null }
            fixture.failWrites = true
            loaded.defaults!!.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.HEART_RATE, Visibility.SELF))
            val waiting = awaitUntil { it.saveWaiting && it.defaults?.tierOf(DetailCategory.HEART_RATE) == Visibility.SELF }
            assertNull(waiting.error, "queued, so nothing failed")
            assertTrue(waiting.canChange, "the choices stay available")
            assertEquals(1, repos.activities.sync(), "queued until the server takes it")
            fixture.failWrites = false
            assertEquals(0, repos.activities.sync())
            awaitUntil { !it.saveWaiting }
            cancelAndIgnoreRemainingEvents()
        }
        val record = AtJson.parseToJsonElement(fixture.activityDefaults!!).jsonObject
        assertEquals(Visibility.SELF, record.getValue("details").jsonObject.getValue("heartRate").jsonPrimitive.content)
    }

    @Test
    fun aChangeThatCantBeQueuedKeepsTheEarlierChoiceAndShowsAnErrorOnThePage() = runTest {
        // A session whose grant lists the athlete's spaces but not the defaults record.
        fixture.scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}"
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            awaitUntil { it.defaults != null }.defaults!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            val failed = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.SignInAgain, failed.error?.kind)
            assertEquals(Visibility.PUBLIC, failed.defaults?.activity)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "nothing was queued")
    }

    @Test
    fun twoQuickChangesAreSentInOrder() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val defaults = awaitUntil { it.defaults != null }.defaults!!
            defaults.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { !it.saving && it.defaults?.activity == Visibility.SELF }
                .defaults!!
                .eventSink(VisibilityEvent.ActivityChanged(Visibility.MUTUALS))
            awaitUntil { !it.saving && it.defaults?.activity == Visibility.MUTUALS }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync())
        assertEquals(
            Visibility.MUTUALS,
            AtJson.parseToJsonElement(fixture.activityDefaults!!).jsonObject.getValue("visibility").jsonPrimitive.content,
        )
    }

    @Test
    fun sharingWithOtherAppsStartsOffAndTurningItOnIsSavedToSelf() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val off = awaitUntil { it.shareWithOtherApps != null }
            assertEquals(false, off.shareWithOtherApps, "never set: off")
            assertTrue(off.canChangeSharing)
            off.eventSink(ActivityDefaultsEvent.SharingChanged(true))
            val on = awaitUntil { it.shareWithOtherApps == true && !it.savingSharing }
            assertNull(on.error)
            cancelAndIgnoreRemainingEvents()
        }
        repos.activities.sync()
        val record = AtJson.parseToJsonElement(requireNotNull(fixture.sharePrefs) { "saved" }).jsonObject
        assertEquals("true", record.getValue("formy").jsonPrimitive.content)
    }

    @Test
    fun aSessionWhoseGrantPredatesSharingCantTurnItOn() = runTest {
        // A session whose grant lists the athlete's spaces but not the share setting.
        fixture.scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}"
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val state = awaitUntil { it.defaults != null }
            assertFalse(state.canUseSharing)
            assertFalse(state.canChangeSharing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** ui/content-loading: defaults that can't be read say so with Retry, and never show as Public, which a change would then save. */
    @Test
    fun unreadableDefaultsSayWhyAndRetryShowsThem() = runTest {
        fixture.activityDefaults = """{"visibility":"followers"}"""
        fixture.offline = true
        val repos = fixture.repos()
        presenterTestOf({
            ActivityDefaultsPresenter(
                FakeNavigator(ActivityDefaultsScreen),
                repos.defaults,
                repos.sharePrefs,
                repos.activities,
                repos.photoReminder,
            )
        }) {
            val failed = awaitUntil { it.readError != null }
            assertEquals(UiError.Kind.LoadSettings, failed.readError?.kind)
            assertNull(failed.defaults, "not shown as Public")
            assertNull(failed.shareWithOtherApps)
            fixture.offline = false
            failed.eventSink(ActivityDefaultsEvent.Retry)
            val read = awaitUntil { it.defaults != null && it.shareWithOtherApps != null && it.readError == null }
            assertEquals(Visibility.FOLLOWERS, read.defaults?.activity)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
