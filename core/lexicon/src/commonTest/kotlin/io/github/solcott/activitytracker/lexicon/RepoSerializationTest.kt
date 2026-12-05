package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `com.atproto.repo.putRecord`'s compare and swap (data/outbox): sent only when asked for. */
class RepoSerializationTest {
    private fun input(swap: Cid?) =
        PutRecord.Input(Did("did:plc:alice"), Nsid.ACTOR_PROFILE, "self", JsonObject(emptyMap()), swapRecord = swap)

    @Test
    fun aSwapNamesTheCidTheRecordMustHave() {
        val json = AtJson.encodeToJsonElement(PutRecord.Input.serializer(), input(Cid("bafyold"))).jsonObject
        assertEquals("bafyold", json.getValue("swapRecord").jsonPrimitive.content)
    }

    @Test
    fun noSwapLeavesItOut() {
        val json = AtJson.encodeToJsonElement(PutRecord.Input.serializer(), input(null)).jsonObject
        assertFalse("swapRecord" in json)
    }
}
