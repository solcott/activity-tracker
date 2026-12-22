package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.AiUseEvent
import io.github.solcott.activitytracker.app.settings.AiUsePresenter
import io.github.solcott.activitytracker.app.settings.AiUseScreen
import io.github.solcott.activitytracker.app.settings.AiUseTexts
import io.github.solcott.activitytracker.data.profile.AiPreferenceCollections
import io.github.solcott.activitytracker.data.profile.AiUse
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Settings → AI use (profile/ai-preference): three choices, Advanced per use, the account-wide notice, saved at once. */
class AiUsePresenterTest {
    private val fixture = SessionTestFixture()

    private fun record(scope: String, allow: Boolean) =
        """{"${'$'}type":"${Nsid.AI_PREFERENCE}","updatedAt":"2026-12-01T00:00:00Z","scope":$scope,""" +
            """"preferences":{"training":{"allow":$allow,"updatedAt":"2026-12-01T00:00:00Z"}}}"""

    private fun collectionScope(collection: String) =
        """{"${'$'}type":"${Nsid.AI_PREFERENCE}#collectionScope","collection":"$collection"}"""

    /** Whether the record at [rkey] allows [use], or null when it says nothing of it or there's no record. */
    private fun allows(rkey: String, use: String): Boolean? =
        fixture.aiPreferences[rkey]?.let {
            AtJson.parseToJsonElement(it)
                .jsonObject
                .getValue("preferences")
                .jsonObject[use]
                ?.jsonObject
                ?.getValue("allow")
                ?.jsonPrimitive
                ?.boolean
        }

    @Test
    fun backPops() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(AiUseScreen)
        presenterTestOf({ AiUsePresenter(navigator, repos.aiPreferences) }) {
            awaitItem().eventSink(AiUseEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** No records: No preference is marked and the summary says so. */
    @Test
    fun noRecordsIsNoPreference() = runTest {
        val repos = fixture.repos()
        presenterTestOf({ AiUsePresenter(FakeNavigator(AiUseScreen), repos.aiPreferences) }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals(AiUseTexts.NONE, loaded.chosenKey)
            assertTrue(loaded.canChange)
            assertEquals(false, loaded.offersNotice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Don't allow writes one record per collection, each saying no to all four uses. */
    @Test
    fun dontAllowWritesEveryCollection() = runTest {
        val repos = fixture.repos()
        presenterTestOf({ AiUsePresenter(FakeNavigator(AiUseScreen), repos.aiPreferences) }) {
            awaitUntil { it.loaded }.eventSink(AiUseEvent.Chosen(AiUseTexts.DENY))
            val saved = awaitUntil { !it.saving && it.chosenKey == AiUseTexts.DENY }
            assertNull(saved.error)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(AiPreferenceCollections.all.toSet(), fixture.aiPreferences.keys)
        for (rkey in fixture.aiPreferences.keys) {
            for (use in listOf("training", "inference", "syntheticContent", "embedding")) assertEquals(
                false,
                allows(rkey, use),
                "$rkey $use",
            )
        }
    }

    /** No preference after a choice deletes the records. */
    @Test
    fun noPreferenceDeletesTheRecords() = runTest {
        AiPreferenceCollections.all.forEach { fixture.aiPreferences[it] = record(collectionScope(it), allow = true) }
        val repos = fixture.repos()
        presenterTestOf({ AiUsePresenter(FakeNavigator(AiUseScreen), repos.aiPreferences) }) {
            awaitUntil { it.loaded }.eventSink(AiUseEvent.Chosen(AiUseTexts.NONE))
            awaitUntil { !it.saving && it.chosenKey == AiUseTexts.NONE }
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.aiPreferences.isEmpty(), "left: ${fixture.aiPreferences.keys}")
    }

    /** Advanced: one use apart from the rest makes the uses mixed, and no choice is marked. */
    @Test
    fun oneUseApartIsMixed() = runTest {
        val repos = fixture.repos()
        presenterTestOf({ AiUsePresenter(FakeNavigator(AiUseScreen), repos.aiPreferences) }) {
            awaitUntil { it.loaded }.eventSink(AiUseEvent.Chosen(AiUseTexts.ALLOW))
            awaitUntil { !it.saving && it.chosenKey == AiUseTexts.ALLOW }.eventSink(AiUseEvent.UseChanged(AiUse.TRAINING, allow = false))
            val mixed = awaitUntil { !it.saving && it.chosenKey == null }
            assertEquals(AiUseTexts.DENY, mixed.segmentKey(mixed.uses.first { it.use == AiUse.TRAINING }))
            assertEquals(AiUseTexts.ALLOW, mixed.segmentKey(mixed.uses.first { it.use == AiUse.INFERENCE }))
            assertEquals(AiUseTexts.mixedNote, AiUseTexts.status(mixed))
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(false, allows(Nsid.FEED_ACTIVITY, "training"))
        assertEquals(true, allows(Nsid.FEED_ACTIVITY, "inference"))
    }

    /** Another app's account-wide record shows in the notice and is never written or deleted. */
    @Test
    fun theAccountWideRecordIsShownAndKept() = runTest {
        val self = record("""{"${'$'}type":"${Nsid.AI_PREFERENCE}#globalScope"}""", allow = false)
        fixture.aiPreferences["self"] = self
        val repos = fixture.repos()
        presenterTestOf({ AiUsePresenter(FakeNavigator(AiUseScreen), repos.aiPreferences) }) {
            val loaded = awaitUntil { it.loaded }
            assertTrue(loaded.offersNotice)
            assertEquals(AiUseTexts.NONE, loaded.chosenKey, "the account-wide record isn't the app's choice")
            loaded.eventSink(AiUseEvent.Chosen(AiUseTexts.ALLOW))
            awaitUntil { !it.saving && it.chosenKey == AiUseTexts.ALLOW }.eventSink(AiUseEvent.Chosen(AiUseTexts.NONE))
            awaitUntil { !it.saving && it.chosenKey == AiUseTexts.NONE }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(mapOf("self" to self), fixture.aiPreferences.toMap())
    }

    /** A second choice while the first saves is dropped: one write per collection. */
    @Test
    fun aDoubleTapSavesOnce() = runTest {
        val repos = fixture.repos()
        presenterTestOf({ AiUsePresenter(FakeNavigator(AiUseScreen), repos.aiPreferences) }) {
            val loaded = awaitUntil { it.loaded }
            val gate = CompletableDeferred<Unit>()
            fixture.gate = gate
            loaded.eventSink(AiUseEvent.Chosen(AiUseTexts.DENY))
            val saving = awaitUntil { it.saving }
            assertEquals(false, saving.canChange)
            saving.eventSink(AiUseEvent.Chosen(AiUseTexts.ALLOW))
            fixture.gate = null
            gate.complete(Unit)
            awaitUntil { !it.saving && it.chosenKey == AiUseTexts.DENY }
            cancelAndIgnoreRemainingEvents()
        }
        val puts = fixture.putRecords.filter { it["\$type"]?.jsonPrimitive?.content == Nsid.AI_PREFERENCE }
        assertEquals(AiPreferenceCollections.all.size, puts.size)
    }
}
