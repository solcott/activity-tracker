package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.VouchRecord
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The vouch record and the vouch fields on a verification (clubs/delegated-verification). */
class VouchSerializationTest {
    private val record =
        VouchRecord(
            Did("did:plc:pcmtb"),
            handle = Handle("pcmtb.bsky.social"),
            displayName = "Park City Composite",
            kind = OrganizationKind.TEAM,
            relation = VouchRelation.TEAM,
            createdAt = Instant.parse("2026-03-03T17:00:00Z"),
        )

    @Test
    fun carriesTypeAndOmitsNulls() {
        val json = AtJson.encodeToJsonElement(VouchRecord.serializer(), record).jsonObject
        assertEquals(Nsid.ACTOR_VOUCH, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("team", json["kind"]?.jsonPrimitive?.content)
        assertFalse("mayVouch" in json)
    }

    @Test
    fun decodesASampleAndIgnoresUnknownFields() {
        val json =
            """
            {"${'$'}type":"${Nsid.ACTOR_VOUCH}","subject":"did:plc:utahleague","handle":"utahmtb.org","displayName":"Utah League",
             "kind":"league","relation":"member","mayVouch":["team"],"createdAt":"2026-03-03T17:00:00Z","futureField":1}
            """
                .trimIndent()
        val decoded = AtJson.decodeFromString(VouchRecord.serializer(), json)
        assertEquals(Did("did:plc:utahleague"), decoded.subject)
        assertEquals(listOf(OrganizationKind.TEAM), decoded.mayVouch)
        assertEquals(VouchRelation.MEMBER, decoded.relation)
    }

    @Test
    fun anOlderVerificationReadsAsOutside() {
        val verification =
            AtJson.decodeFromString(
                OutsideVerification.serializer(),
                """{"verifier":"did:plc:bsky","name":"Bluesky","createdAt":"2026-03-03T17:00:00Z"}""",
            )
        assertNull(verification.source)
        assertNull(verification.via)
    }
}
