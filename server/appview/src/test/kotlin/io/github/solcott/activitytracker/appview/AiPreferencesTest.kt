package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AiUse
import io.github.solcott.activitytracker.appview.api.effectiveAiPreference
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AiPreferences
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Athletes' `community.lexicon.preference.ai` records (privacy/ai-preference): indexed from repos only for known actors, the collection's
 * record beating the account-wide one, and dropped with the record and the account.
 */
class AiPreferencesTest {
    private val alice = "did:plc:alice"
    private val stranger = "did:plc:stranger"
    private val activities = Nsid.FEED_ACTIVITY
    private val posts = Nsid.FEED_POST

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, HandleLookup { did -> did.value.substringAfterLast(':') + ".test" })

    private fun commit(did: String, collection: String, rkey: String, record: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-12-01T12:00:00.000000Z",
                operation = if (record == null) "delete" else "update",
                collection = collection,
                rkey = rkey,
                record = record?.let { AtJson.parseToJsonElement(it).jsonObject },
                cid = record?.let { "bafy$rkey" },
            ),
        )
    }

    private fun athlete(did: String) =
        commit(did, Nsid.ACTOR_PROFILE, "self", $$"""{"$type":"$${Nsid.ACTOR_PROFILE}","displayName":"Alice"}""")

    /** A preference at [rkey]: [scope] is a collection's NSID, or null for the account-wide one; [uses] says each use's allow. */
    private fun prefer(did: String, rkey: String, scope: String?, uses: Map<String, Boolean>, updatedAt: String = "2026-12-01T12:00:00Z") {
        val scopeJson =
            if (scope == null) $$"""{"$type":"$${Nsid.AI_PREFERENCE}#globalScope"}"""
            else $$"""{"$type":"$${Nsid.AI_PREFERENCE}#collectionScope","collection":"$$scope"}"""
        val usesJson = uses.entries.joinToString(",") { (use, allow) -> """"$use":{"allow":$allow,"updatedAt":"$updatedAt"}""" }
        commit(
            did,
            Nsid.AI_PREFERENCE,
            rkey,
            $$"""{"$type":"$${Nsid.AI_PREFERENCE}","updatedAt":"$$updatedAt","scope":$$scopeJson,"preferences":{$$usesJson}}""",
        )
    }

    private fun effective(collection: String, use: AiUse = AiUse.TRAINING) =
        transaction(db) { effectiveAiPreference(Did(alice), collection, use) }

    private fun rows() = transaction(db) { AiPreferences.selectAll().map { it[AiPreferences.scope] } }

    @Test
    fun theCollectionsRecordBeatsTheAccountWideOne() {
        athlete(alice)
        prefer(alice, "self", scope = null, uses = mapOf("training" to true, "inference" to true))
        prefer(alice, "activities", scope = activities, uses = mapOf("training" to false))
        assertEquals(false, effective(activities), "the collection's record declares training")
        assertEquals(true, effective(activities, AiUse.INFERENCE), "a use the collection's record leaves out falls back to self")
        assertEquals(true, effective(posts), "a collection with no record of its own takes self's")
        assertNull(effective(posts, AiUse.EMBEDDING), "a use no record declares is no preference")
    }

    @Test
    fun noRecordIsNoPreference() {
        athlete(alice)
        assertNull(effective(activities))
    }

    @Test
    fun theLatestOfOneScopeWins() {
        athlete(alice)
        prefer(alice, "ours", scope = activities, uses = mapOf("training" to false), updatedAt = "2026-12-01T12:00:00Z")
        prefer(alice, "theirs", scope = activities, uses = mapOf("training" to true), updatedAt = "2026-12-02T12:00:00Z")
        assertEquals(true, effective(activities))
    }

    @Test
    fun onlyKnownActorsAreKeptAndNoneIsMadeForThem() {
        prefer(stranger, "self", scope = null, uses = mapOf("training" to false))
        assertEquals(emptyList(), rows())
        assertTrue(transaction(db) { Actors.selectAll().where { Actors.did eq stranger }.empty() }, "a preference never makes an actor")
    }

    @Test
    fun anAccountWideRecordCountsOnlyAtSelfAndAnEntityScopeIsNotKept() {
        athlete(alice)
        prefer(alice, "3kglobal", scope = null, uses = mapOf("training" to false))
        commit(
            alice,
            Nsid.AI_PREFERENCE,
            "3kentity",
            $$"""{"$type":"$${Nsid.AI_PREFERENCE}","updatedAt":"2026-12-01T12:00:00Z",""" +
                $$""""scope":{"$type":"$${Nsid.AI_PREFERENCE}#entityScope","entity":"example.com"},""" +
                """"preferences":{"training":{"allow":false,"updatedAt":"2026-12-01T12:00:00Z"}}}""",
        )
        assertEquals(emptyList(), rows())
        assertNull(effective(activities))
    }

    @Test
    fun deletingARecordDropsItsPreference() {
        athlete(alice)
        prefer(alice, "self", scope = null, uses = mapOf("training" to true))
        prefer(alice, "activities", scope = activities, uses = mapOf("training" to false))
        commit(alice, Nsid.AI_PREFERENCE, "activities", null)
        assertEquals(true, effective(activities), "self's applies again")
        // A record rewritten to a scope that isn't kept drops the row it had.
        commit(
            alice,
            Nsid.AI_PREFERENCE,
            "self",
            $$"""{"$type":"$${Nsid.AI_PREFERENCE}","updatedAt":"2026-12-01T12:00:00Z",""" +
                $$""""scope":{"$type":"$${Nsid.AI_PREFERENCE}#entityScope","entity":"example.com"},"preferences":{}}""",
        )
        assertNull(effective(activities))
    }

    @Test
    fun deletingTheAccountDropsItsPreferences() = runBlocking {
        athlete(alice)
        prefer(alice, "self", scope = null, uses = mapOf("training" to true))
        prefer(alice, "activities", scope = activities, uses = mapOf("training" to false))
        indexer.handle(
            JetstreamEvent.Account(alice, "2026-12-01T12:00:00.000000Z", account = JetstreamEvent.Account.Body(alice, false, "deleted")),
        )
        assertEquals(emptyList(), rows())
    }
}
