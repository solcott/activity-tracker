package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.PrivateDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** A record rebuilt rather than copied keeps what another version wrote (data/outbox). */
class KeepingUnknownTest {
    private val stored =
        AtJson.parseToJsonElement(
                """{"${'$'}type": "app.activitytracker.actor.privateDetails", "mood": "sunny",
                "details": {"gender": "f", "shoeSize": 38}}""",
            )
            .jsonObject

    @Test
    fun aRebuiltRecordKeepsTheStoredUnknownFieldsNestedOnesToo() {
        val built = PrivateDetailsRecord(ProfileDetails(gender = "m"))
        val kept = AtJson.keepingUnknown(PrivateDetailsRecord.serializer(), built, stored)
        assertEquals(JsonPrimitive("sunny"), kept.unknownFields["mood"])
        assertEquals(JsonPrimitive(38), kept.details.unknownFields["shoeSize"])
        assertEquals("m", kept.details.gender)
        val written = AtJson.encodeToJsonObject(PrivateDetailsRecord.serializer(), kept)
        assertEquals(JsonPrimitive(38), written["details"]?.jsonObject?.get("shoeSize"))
    }

    @Test
    fun nothingStoredLeavesTheRebuiltRecordAsItIs() {
        val built = PrivateDetailsRecord(ProfileDetails(gender = "m"))
        assertEquals(built, AtJson.keepingUnknown(PrivateDetailsRecord.serializer(), built, null as PrivateDetailsRecord?))
    }

    @Test
    fun aDecodedStoredRecordWorksAsWellAsItsJson() {
        val decoded = AtJson.decodeFromJsonElement(PrivateDetailsRecord.serializer(), stored)
        val kept = AtJson.keepingUnknown(PrivateDetailsRecord.serializer(), PrivateDetailsRecord(ProfileDetails()), decoded)
        assertEquals(decoded.unknownFields, kept.unknownFields)
        assertEquals(decoded.details.unknownFields, kept.details.unknownFields)
    }
}
