package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.BskyVerificationRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class BskyVerificationRecordTest {
    @Test
    fun decodesFromBlueskyJson() {
        val json =
            """{"${'$'}type":"app.bsky.graph.verification","subject":"did:plc:maya","handle":"mayalindqvist.com",""" +
                """"displayName":"Maya Lindqvist","createdAt":"2025-04-21T10:00:00.000Z","extra":1}"""
        val record = AtJson.decodeFromString(BskyVerificationRecord.serializer(), json)
        assertEquals(Did("did:plc:maya"), record.subject)
        assertEquals("mayalindqvist.com", record.handle)
        assertEquals("Maya Lindqvist", record.displayName)
        assertEquals(Instant.parse("2025-04-21T10:00:00Z"), record.createdAt)
        assertEquals(Nsid.BSKY_GRAPH_VERIFICATION, record.type)
        assertTrue(Nsid.BSKY_GRAPH_VERIFICATION in Nsid.indexedCollections)
    }
}
