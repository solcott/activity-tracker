package io.github.solcott.activitytracker.lexicon.validation

import io.github.solcott.activitytracker.lexicon.AtJson
import kotlin.io.encoding.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import no.synth.kmpzlib.Inflater
import no.synth.kmpzlib.ZlibFormat

/**
 * Reads the record validator's schemas as the lexicon generator writes them (data/record-validation): one JSON object of defs by full name,
 * each shaped as in a lexicon but holding only what a record is checked against, with refs and union members already full names, and
 * `unchecked` for a def outside `lexicons/`. The generator writes it raw-deflated and in base64, which costs the web bundle a sixth of the
 * JSON's size, and it is inflated on first use.
 */
object SchemaJson {
    /** The schemas the deflated, base64 [parts] hold, joined; split only so no one string constant passes the JVM's limit. */
    fun deflated(vararg parts: String): LexiconSchemas = schemas(inflate(Base64.decode(parts.joinToString(""))).decodeToString())

    /** The schemas [json] holds. */
    fun schemas(json: String): LexiconSchemas =
        LexiconSchemas(
            defs = AtJson.parseToJsonElement(json).jsonObject.mapValues { (_, def) -> schema(def.jsonObject) },
            fingerprint = json.hashCode().toHexString(),
        )

    private fun inflate(input: ByteArray): ByteArray {
        val inflater = Inflater(ZlibFormat.RAW)
        var output = ByteArray(input.size * GROWTH)
        var size = 0
        var read = 0
        while (!inflater.isFinished) {
            if (size == output.size) output = output.copyOf(output.size * 2)
            val result = inflater.inflate(input, read, input.size - read, output, size, output.size - size)
            check(result.bytesProduced > 0 || result.bytesConsumed > 0 || inflater.isFinished) { "Truncated schemas" }
            read += result.bytesConsumed
            size += result.bytesProduced
        }
        return output.copyOf(size)
    }

    @Suppress("CyclomaticComplexMethod") // One branch per lexicon type.
    private fun schema(def: JsonObject): LexSchema =
        when (val type = def.text("type")) {
            "string" ->
                StringSchema(
                    format = def.text("format")?.let { name -> StringFormat.entries.first { it.lexiconName == name } },
                    minLength = def.int("minLength"),
                    maxLength = def.int("maxLength"),
                    minGraphemes = def.int("minGraphemes"),
                    maxGraphemes = def.int("maxGraphemes"),
                    enum = def.list("enum")?.map { it.jsonPrimitive.content },
                    const = def.text("const"),
                )
            "integer" ->
                IntegerSchema(
                    minimum = def.long("minimum"),
                    maximum = def.long("maximum"),
                    enum = def.list("enum")?.map { it.jsonPrimitive.long },
                    const = def.long("const"),
                )
            "boolean" -> BooleanSchema(const = def["const"]?.jsonPrimitive?.content?.toBooleanStrict())
            "bytes" -> BytesSchema(minLength = def.int("minLength"), maxLength = def.int("maxLength"))
            "cid-link" -> CidLinkSchema
            "blob" -> BlobSchema(accept = def.list("accept")?.map { it.jsonPrimitive.content }, maxSize = def.long("maxSize"))
            "array" ->
                ArraySchema(
                    items = schema(def.getValue("items").jsonObject),
                    minLength = def.int("minLength"),
                    maxLength = def.int("maxLength"),
                )
            "object" -> obj(def)
            "record" -> RecordSchema(record = obj(def.getValue("record").jsonObject))
            "ref" -> RefSchema(ref = checkNotNull(def.text("ref")))
            "union" ->
                UnionSchema(refs = def.list("refs").orEmpty().map { it.jsonPrimitive.content }, closed = def.text("closed") == "true")
            "token" -> TokenSchema
            "unchecked" -> UncheckedSchema
            "unknown" -> UnknownSchema
            else -> error("Unknown schema type $type")
        }

    private fun obj(def: JsonObject) =
        ObjectSchema(
            properties = def["properties"]?.jsonObject?.mapValues { (_, value) -> schema(value.jsonObject) }.orEmpty(),
            required = def.list("required")?.map { it.jsonPrimitive.content }?.toSet().orEmpty(),
            nullable = def.list("nullable")?.map { it.jsonPrimitive.content }?.toSet().orEmpty(),
        )

    private fun JsonObject.text(key: String): String? = get(key)?.jsonPrimitive?.content

    private fun JsonObject.int(key: String): Int? = text(key)?.toInt()

    private fun JsonObject.long(key: String): Long? = text(key)?.toLong()

    private fun JsonObject.list(key: String): JsonArray? = get(key)?.jsonArray

    /** About how much JSON deflates: the first guess at the inflated size. */
    private const val GROWTH = 8
}
