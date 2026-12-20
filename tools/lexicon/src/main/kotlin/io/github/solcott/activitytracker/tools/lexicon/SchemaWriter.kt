package io.github.solcott.activitytracker.tools.lexicon

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.joinToCode
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** The defs a record reaches ([defs], records included), and the reached refs [outside] `lexicons/`. */
data class Reached(val defs: Set<DefId>, val outside: Set<DefId>)

/**
 * Writes the record validator's schemas (data/record-validation, dev/lexicon-mirror): every def a record of any lexicon reaches, through
 * refs and union members, that these overrides own, as deflated JSON `SchemaJson` reads, in the object their `schemas` names. Records of
 * every module are followed, so a def in an upstream namespace that only our records reach is still written by the module that owns it; a
 * reached def outside `lexicons/` is written as unchecked by the module that names it.
 */
class SchemaWriter(private val lexicons: LexiconSet, private val overrides: Overrides) {
    /** What can't be written: a format the validator doesn't know. */
    val problems = mutableListOf<String>()

    /** Every def a record reaches, records included, and the reached refs outside `lexicons/`. */
    fun reached(): Reached {
        val found = sortedSetOf<DefId>()
        val outside = sortedSetOf<DefId>()
        val queue = ArrayDeque(lexicons.defs.filter { it.type is LexType.Record }.map { it.id })
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            val type = lexicons[id]
            when {
                type == null -> outside += id
                found.add(id) -> type.refs().forEach { queue += DefId.of(it, id.nsid) }
            }
        }
        return Reached(found, outside)
    }

    /**
     * The owned defs a record reaches, by full name, as `SchemaJson` reads them: each shaped as in its lexicon with only what a record is
     * checked against, refs made full names; a reached def outside `lexicons/` that these overrides name as external is `unchecked`.
     */
    fun defs(): JsonObject {
        val (reached, outside) = reached()
        return buildJsonObject {
            reached.filter { overrides.owns(it.nsid) }.forEach { put(it.toString(), schema(checkNotNull(lexicons[it]), it.nsid)) }
            outside
                .filter { it in overrides.externalDefs && overrides.owns(it.nsid) }
                .forEach { put(it.toString(), buildJsonObject { put("type", "unchecked") }) }
        }
    }

    /** The schemas file, or null when the overrides name no `schemas` object. */
    fun file(): FileSpec? {
        val name = ClassName.bestGuess(overrides.schemas ?: return null)
        val parts = deflate(Json.encodeToString(JsonObject.serializer(), defs())).chunked(CHUNK).map { CodeBlock.of("%S", it) }
        val type =
            TypeSpec.objectBuilder(name)
                .addKdoc(KDOC)
                .addProperty(
                    PropertySpec.builder("schemas", ClassName(PACKAGE, "LexiconSchemas"))
                        .addKdoc("The defs, by full name (`nsid`, `nsid#name`).")
                        .delegate(
                            CodeBlock.builder()
                                .beginControlFlow("lazy")
                                .add("%T.deflated(\n%L,\n)\n", ClassName(PACKAGE, "SchemaJson"), parts.joinToCode(",\n"))
                                .endControlFlow()
                                .build(),
                        )
                        .build(),
                )
        return FileSpec.builder(name).addType(type.build()).build()
    }

    /** [json] raw-deflated (RFC 1951) at the best compression, in base64: the form `SchemaJson.deflated` reads. */
    private fun deflate(json: String): String {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        val output = ByteArrayOutputStream()
        DeflaterOutputStream(output, deflater).use { it.write(json.encodeToByteArray()) }
        deflater.end()
        return Base64.getEncoder().encodeToString(output.toByteArray())
    }

    @Suppress("CyclomaticComplexMethod") // One branch per lexicon type.
    private fun schema(type: LexType, nsid: String): JsonObject = buildJsonObject {
        when (type) {
            is LexType.Str -> {
                put("type", "string")
                type.format?.let {
                    if (it in FORMATS) put("format", it) else problems += "string format $it: the record validator doesn't know it"
                }
                limit("minLength", type.minLength)
                limit("maxLength", type.maxLength)
                limit("minGraphemes", type.minGraphemes)
                limit("maxGraphemes", type.maxGraphemes)
                type.enum?.let { values -> putJsonArray("enum") { values.forEach { add(it) } } }
                type.const?.let { put("const", it) }
            }
            is LexType.Integer -> {
                put("type", "integer")
                limit("minimum", type.minimum)
                limit("maximum", type.maximum)
                type.enum?.let { values -> putJsonArray("enum") { values.forEach { add(it) } } }
                limit("const", type.const)
            }
            is LexType.Bool -> {
                put("type", "boolean")
                type.const?.let { put("const", it) }
            }
            is LexType.Bytes -> {
                put("type", "bytes")
                limit("minLength", type.minLength)
                limit("maxLength", type.maxLength)
            }
            is LexType.CidLink -> put("type", "cid-link")
            is LexType.Blob -> {
                put("type", "blob")
                type.accept?.let { values -> putJsonArray("accept") { values.forEach { add(it) } } }
                limit("maxSize", type.maxSize)
            }
            is LexType.Array -> {
                put("type", "array")
                put("items", schema(type.items, nsid))
                limit("minLength", type.minLength)
                limit("maxLength", type.maxLength)
            }
            is LexType.Obj -> obj(type, nsid)
            is LexType.Record -> {
                put("type", "record")
                put("record", schema(type.record, nsid))
            }
            is LexType.Ref -> {
                put("type", "ref")
                put("ref", DefId.of(type.ref, nsid).toString())
            }
            is LexType.Union -> {
                put("type", "union")
                putJsonArray("refs") { type.refs.forEach { add(DefId.of(it, nsid).toString()) } }
                if (type.closed) put("closed", true)
            }
            is LexType.Token -> put("type", "token")
            // Unknown, and what no record field holds (queries, procedures, space types).
            else -> put("type", "unknown")
        }
    }

    private fun JsonObjectBuilder.obj(type: LexType.Obj, nsid: String) {
        put("type", "object")
        putJsonObject("properties") { type.properties.forEach { (name, value) -> put(name, schema(value, nsid)) } }
        type.required.takeIf { it.isNotEmpty() }?.let { names -> putJsonArray("required") { names.sorted().forEach { add(it) } } }
        type.nullable.takeIf { it.isNotEmpty() }?.let { names -> putJsonArray("nullable") { names.sorted().forEach { add(it) } } }
    }

    /** Leaves out a limit the lexicon doesn't set. */
    private fun JsonObjectBuilder.limit(key: String, value: Number?) {
        if (value != null) put(key, JsonPrimitive(value))
    }

    private companion object {
        const val PACKAGE = "io.github.solcott.activitytracker.lexicon.validation"

        /** The longest string constant written: well under the JVM's 65,535 bytes of UTF-8 per constant. */
        const val CHUNK = 16_000

        /** The lexicon string formats the validator knows (`StringFormat`). */
        val FORMATS =
            setOf(
                "at-identifier",
                "at-uri",
                "cid",
                "datetime",
                "did",
                "handle",
                "language",
                "nsid",
                "record-key",
                "space-ref",
                "tid",
                "uri",
            )

        const val KDOC =
            "The lexicon defs the record validator checks records against (data/record-validation), generated from `lexicons/` by " +
                "`:tools-lexicon`'s SchemaWriter as the deflated JSON `SchemaJson` reads. Never edit it."
    }
}
