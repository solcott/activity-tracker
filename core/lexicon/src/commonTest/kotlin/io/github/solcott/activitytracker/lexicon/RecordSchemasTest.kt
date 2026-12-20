package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.validation.ArraySchema
import io.github.solcott.activitytracker.lexicon.validation.LexSchema
import io.github.solcott.activitytracker.lexicon.validation.ObjectSchema
import io.github.solcott.activitytracker.lexicon.validation.RecordSchema
import io.github.solcott.activitytracker.lexicon.validation.RefSchema
import io.github.solcott.activitytracker.lexicon.validation.UnionSchema
import kotlin.test.Test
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
