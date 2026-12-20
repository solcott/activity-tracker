package io.github.solcott.activitytracker.lexicon.validation

import io.github.solcott.activitytracker.tools.lexicon.DefId
import io.github.solcott.activitytracker.tools.lexicon.LexType
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The atproto interop tests' lexicon record data (vendored under `interop-tests/`, pinned in `lexicons/upstream.json`): every valid record
 * passes and every invalid one is refused, against their catalog's `example.lexicon.record` (data/record-validation).
 */
class InteropVectorsTest {
    private val root = File("src/jvmTest/resources/interop-tests/lexicon")
    private val schemas = LexiconSet.load(root.resolve("catalog")).toSchemas()

    @Test
    fun validRecordsPass() {
        val failures =
            cases("record-data-valid.json").mapNotNull { (name, data) ->
                schemas.validate(COLLECTION, data)?.let { "$name: $it" }
            }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun invalidRecordsAreRefused() {
        val accepted = cases("record-data-invalid.json").filter { (_, data) -> schemas.validate(COLLECTION, data) == null }.map { it.first }
        assertTrue(accepted.isEmpty(), "accepted: ${accepted.joinToString()}")
    }

    private fun cases(file: String): List<Pair<String, JsonObject>> =
        (Json.parseToJsonElement(root.resolve(file).readText()) as JsonArray).map {
            val case = it as JsonObject
            case.getValue("name").jsonPrimitive.content to case.getValue("data") as JsonObject
        }

    private companion object {
        const val COLLECTION = "example.lexicon.record"
    }
}

/** [this]'s defs as the validator's schemas: what the generator's SchemaWriter writes as code, built here directly. */
private fun LexiconSet.toSchemas(): LexiconSchemas = LexiconSchemas(defs.associate { it.id.toString() to it.type.toSchema(it.id.nsid) })

private val formats = StringFormat.entries.associateBy { it.lexiconName }

private fun LexType.toSchema(nsid: String): LexSchema =
    when (this) {
        is LexType.Str ->
            StringSchema(
                format = format?.let(formats::getValue),
                minLength = minLength,
                maxLength = maxLength,
                minGraphemes = minGraphemes,
                maxGraphemes = maxGraphemes,
                enum = enum,
                const = const,
            )
        is LexType.Integer -> IntegerSchema(minimum = minimum, maximum = maximum, enum = enum, const = const)
        is LexType.Bool -> BooleanSchema(const = const)
        is LexType.Bytes -> BytesSchema(minLength = minLength, maxLength = maxLength)
        is LexType.CidLink -> CidLinkSchema
        is LexType.Blob -> BlobSchema(accept = accept, maxSize = maxSize)
        is LexType.Array -> ArraySchema(items = items.toSchema(nsid), minLength = minLength, maxLength = maxLength)
        is LexType.Obj ->
            ObjectSchema(
                properties = properties.mapValues { it.value.toSchema(nsid) },
                required = required.toSet(),
                nullable = nullable.toSet(),
            )
        is LexType.Record -> RecordSchema(record.toSchema(nsid) as ObjectSchema)
        is LexType.Ref -> RefSchema(DefId.of(ref, nsid).toString())
        is LexType.Union -> UnionSchema(refs.map { DefId.of(it, nsid).toString() }, closed)
        is LexType.Token -> TokenSchema
        else -> UnknownSchema
    }
