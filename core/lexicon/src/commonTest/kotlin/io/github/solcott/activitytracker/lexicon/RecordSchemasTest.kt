package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.validation.ArraySchema
import io.github.solcott.activitytracker.lexicon.validation.LexSchema
import io.github.solcott.activitytracker.lexicon.validation.ObjectSchema
import io.github.solcott.activitytracker.lexicon.validation.RecordSchema
import io.github.solcott.activitytracker.lexicon.validation.RefSchema
import io.github.solcott.activitytracker.lexicon.validation.Rule
import io.github.solcott.activitytracker.lexicon.validation.UnionSchema
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The record validator's generated schemas cover what the app writes and indexes (data/record-validation, dev/lexicon-mirror). */
class RecordSchemasTest {
    private val schemas = RecordSchemas.schemas
    private val checked = (Nsid.writtenCollections + Nsid.indexedCollections).distinct()

    @Test
    fun everyWrittenAndIndexedCollectionHasARecordSchema() {
        val missing = checked.filterNot(schemas::hasRecord)
        assertTrue(missing.isEmpty(), "no record schema (no lexicon under lexicons/?): ${missing.joinToString()}")
    }

    @Test
    fun everyRefTheirRecordsReachResolves() {
        val dangling = mutableSetOf<String>()
        val seen = mutableSetOf<String>()
        val queue = ArrayDeque(checked)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!seen.add(id)) continue
            val schema = schemas.defs[id]
            if (schema == null) dangling += id else refs(schema).forEach(queue::add)
        }
        assertTrue(dangling.isEmpty(), "refs with no schema: ${dangling.sorted().joinToString()}")
    }

    /** A PDS stores the GPX under the type its bytes say, plain XML, and a record may only name it by that. */
    @Test
    fun aTrackIsAcceptedUnderEachTypeAPdsStoresItAs() {
        fun check(mimeType: String) =
            schemas.validate(
                Nsid.FEED_ACTIVITY_TRACK,
                AtJson.parseToJsonElement(
                    $$"""{"$type":"$${Nsid.FEED_ACTIVITY_TRACK}","activity":"at://did:plc:alice/$${Nsid.FEED_ACTIVITY}/3jzfcijpj2z2a",""" +
                        $$""""track":{"$type":"blob","ref":{"$link":"bafkreihdwdcefgh4dqkjv67uzcmw7ojee6xedzdetojuzjevtenxquvyku"},""" +
                        $$""""mimeType":"$$mimeType","size":10},"createdAt":"2026-10-15T12:00:00Z"}""",
                ),
            )
        for (type in listOf("application/xml", "text/xml", "application/gpx+xml")) assertNull(check(type), type)
        val refused = assertNotNull(check("image/png"))
        assertEquals("track", refused.path)
        assertIs<Rule.Accept>(refused.rule)
    }

    private fun refs(schema: LexSchema): List<String> =
        when (schema) {
            is RecordSchema -> refs(schema.record)
            is ObjectSchema -> schema.properties.values.flatMap(::refs)
            is ArraySchema -> refs(schema.items)
            is RefSchema -> listOf(schema.ref)
            is UnionSchema -> schema.refs
            else -> emptyList()
        }
}
