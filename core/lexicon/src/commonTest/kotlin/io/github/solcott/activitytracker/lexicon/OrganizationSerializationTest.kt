package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The organization declaration and the club fields that link it (clubs/organization-accounts). */
class OrganizationSerializationTest {
    private val record =
        OrganizationRecord(
            OrganizationKind.LAND_MANAGER,
            createdAt = Instant.parse("2026-12-10T17:00:00Z"),
            club = Did("did:plc:slcoparks"),
        )

    @Test
    fun carriesTypeAndOmitsNulls() {
        val json = AtJson.encodeToJsonElement(OrganizationRecord.serializer(), record).jsonObject
        assertEquals(Nsid.ACTOR_ORGANIZATION, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("landManager", json["kind"]?.jsonPrimitive?.content)
        assertFalse("about" in json)
    }

    @Test
    fun roundTripsAndKeepsUnknownFields() {
        val json =
            """
            {"${'$'}type":"${Nsid.ACTOR_ORGANIZATION}","kind":"landManager","createdAt":"2026-12-10T17:00:00Z",
             "club":"did:plc:slcoparks","futureField":1}
            """
                .trimIndent()
        val decoded = AtJson.decodeFromString(OrganizationRecord.serializer(), json)
        // A field another version wrote is kept, so an edit writes it back (data/outbox).
        assertEquals(record.copy(unknownFields = JsonObject(mapOf("futureField" to JsonPrimitive(1)))), decoded)
        assertEquals(JsonPrimitive(1), AtJson.encodeToJsonElement(OrganizationRecord.serializer(), decoded).jsonObject["futureField"])
    }

    @Test
    fun olderClubRecordsLackTheNewFields() {
        val profile =
            AtJson.decodeFromString(
                ClubProfileRecord.serializer(),
                """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],"createdAt":"2026-12-10T17:00:00Z"}""",
            )
        assertNull(profile.org)
        val application =
            AtJson.decodeFromString(
                ClubStewardshipApplicationRecord.serializer(),
                """{"${'$'}type":"${Nsid.CLUB_STEWARDSHIP_APPLICATION}","about":"a","relationship":"r","contact":"c",
                   "createdAt":"2026-12-10T17:00:00Z"}""",
            )
        assertNull(application.role)
        assertNull(application.jurisdiction)
    }
}
