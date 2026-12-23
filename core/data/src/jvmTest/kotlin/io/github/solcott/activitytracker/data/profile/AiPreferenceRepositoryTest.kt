package io.github.solcott.activitytracker.data.profile

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceRecord
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The athlete's AI preference (profile/ai-preference): one collection-scoped record per collection, never the account-wide one. */
class AiPreferenceRepositoryTest {
    private val pds = FakeAthletePds()

    private fun repo(): MutableMap<String, JsonObject> = pds.stored.getOrPut(pds.repo) { mutableMapOf() }

    private fun ours(): Map<String, AiPreferenceRecord> =
        repo()
            .filterKeys { it.startsWith("${Nsid.AI_PREFERENCE}/") }
            .mapKeys { it.key.substringAfter('/') }
            .mapValues { AtJson.decodeFromJsonElement(AiPreferenceRecord.serializer(), it.value) }

    private fun store(rkey: String, json: String) {
        repo()["${Nsid.AI_PREFERENCE}/$rkey"] = AtJson.parseToJsonElement(json).jsonObject
    }

    private fun accountWide(training: Boolean) =
        store(
            "self",
            $$"""{"$type":"community.lexicon.preference.ai","updatedAt":"2026-12-01T00:00:00Z",
            "scope":{"$type":"community.lexicon.preference.ai#globalScope"},
            "preferences":{"training":{"allow":$$training,"updatedAt":"2026-12-01T00:00:00Z"}}}""",
        )

    @Test
    fun allowingWritesOneRecordPerCollectionScopedToItAndNoSelf() = runTest {
        val s = pds.session()
        s.aiPreferences.set(AiUses.every(true))

        val records = ours()
        assertEquals(AiPreferenceCollections.all.toSet(), records.keys, "keyed by the collection, so a repeat replaces it")
        records.forEach { (rkey, record) ->
            assertEquals(AiPreferenceScope.Collection(collection = rkey), record.scope)
            assertEquals(true, record.preferences.training?.allow)
            assertEquals(true, record.preferences.embedding?.allow)
        }
        assertFalse("self" in records)
        assertEquals(AiSummary.ALLOWED, s.aiPreferences.preferences().summary)

        s.aiPreferences.set(AiUses.every(false))
        assertEquals(AiPreferenceCollections.all.size, ours().size, "a change rewrites the same records")
        assertEquals(AiSummary.NOT_ALLOWED, pds.session().aiPreferences.preferences().summary)
    }

    @Test
    fun noPreferenceDeletesTheAppsRecordsAndLeavesTheAccountWideOne() = runTest {
        accountWide(training = false)
        val s = pds.session()
        s.aiPreferences.set(AiUses.every(true))
        s.aiPreferences.set(null)

        assertEquals(setOf("self"), ours().keys)
        val read = pds.session().aiPreferences.preferences()
        assertEquals(AiSummary.NO_PREFERENCE, read.summary)
        assertEquals(AiUses(training = false), read.accountWide, "another app's account-wide record is shown")
    }

    @Test
    fun allowingOneUseIsMixed() = runTest {
        val s = pds.session()
        val uses = AiUses.every(false).with(AiUse.INFERENCE, true)
        s.aiPreferences.set(uses)

        val read = pds.session().aiPreferences.preferences()
        assertEquals(uses, read.ours)
        assertEquals(AiSummary.MIXED, read.summary)
    }

    @Test
    fun anotherAppsCollectionRecordShowsAsMixedAndIsReplacedKeepingWhatItAdded() = runTest {
        val s = pds.session()
        s.aiPreferences.set(AiUses.every(true))
        store(
            Nsid.FEED_ACTIVITY,
            $$"""{"$type":"community.lexicon.preference.ai","updatedAt":"2026-12-02T00:00:00Z",
            "scope":{"$type":"community.lexicon.preference.ai#collectionScope","collection":"$${Nsid.FEED_ACTIVITY}"},
            "preferences":{"training":{"allow":false,"updatedAt":"2026-12-02T00:00:00Z"}},"note":"kept"}""",
        )
        val read = pds.session().aiPreferences.preferences()
        assertTrue(read.varies)
        assertEquals(AiSummary.MIXED, read.summary)

        s.aiPreferences.set(AiUses.every(false))
        val replaced = repo().getValue("${Nsid.AI_PREFERENCE}/${Nsid.FEED_ACTIVITY}")
        assertEquals("kept", replaced["note"]?.jsonPrimitive?.content)
        assertEquals(AiSummary.NOT_ALLOWED, pds.session().aiPreferences.preferences().summary)
    }

    @Test
    fun aChoiceOfflineIsQueuedAndShownAtOnce() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        s.aiPreferences.set(AiUses.every(false))
        assertEquals(AiPreferenceCollections.all.size, s.db.outbox().pending(pds.did.value).size)

        pds.pdsUnreachable = false
        assertEquals(AiSummary.NOT_ALLOWED, s.aiPreferences.preferences().summary, "this session's choice before it's sent")
        s.outbox.drain()
        assertEquals(AiPreferenceCollections.all.size, ours().size)
        assertNull(s.aiPreferences.preferences().accountWide)
    }

    @Test
    fun aDiscardedChoiceShowsWhatTheRepoHolds() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        s.aiPreferences.set(AiUses.every(false))
        pds.pdsUnreachable = false
        s.aiPreferences.discarded()
        assertEquals(AiSummary.NO_PREFERENCE, s.aiPreferences.preferences().summary)
        assertEquals(AiSummary.NO_PREFERENCE, s.aiPreferences.current.value?.summary)
    }
}
