package io.github.solcott.activitytracker.tools.lexicon

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** One lexicon file: its NSID and its defs by name (`main` for the primary one). */
data class LexiconDoc(val id: String, val defs: Map<String, LexType>, val path: String) {
    val namespace: String
        get() = id.substringBeforeLast('.')
}

/** A def or field type of the lexicon language, as far as the mirror needs it. */
sealed interface LexType {
    val description: String?

    data class Str(
        val format: String? = null,
        val knownValues: List<String>? = null,
        val enum: List<String>? = null,
        val maxLength: Int? = null,
        val maxGraphemes: Int? = null,
        val default: String? = null,
        override val description: String? = null,
        val minLength: Int? = null,
        val minGraphemes: Int? = null,
        val const: String? = null,
    ) : LexType

    data class Integer(
        val minimum: Long? = null,
        val maximum: Long? = null,
        val default: Long? = null,
        override val description: String? = null,
        val enum: List<Long>? = null,
        val const: Long? = null,
    ) : LexType

    data class Bool(val default: Boolean? = null, override val description: String? = null, val const: Boolean? = null) : LexType

    /** `bytes`, written `{"$bytes": base64}`; its lengths count decoded bytes. */
    data class Bytes(val minLength: Int? = null, val maxLength: Int? = null, override val description: String? = null) : LexType

    /** A ref as written, `#def` or `nsid#def` or `nsid`. */
    data class Ref(val ref: String, override val description: String? = null) : LexType

    data class Union(val refs: List<String>, val closed: Boolean = false, override val description: String? = null) : LexType

    data class Array(
        val items: LexType,
        val maxLength: Int? = null,
        override val description: String? = null,
        val minLength: Int? = null,
    ) : LexType

    data class Obj(
        val properties: Map<String, LexType>,
        val required: Set<String> = emptySet(),
        val nullable: Set<String> = emptySet(),
        override val description: String? = null,
    ) : LexType

    /** A link to content by its CID, written as `{"$link": cid}`. */
    data class CidLink(override val description: String? = null) : LexType

    data class Blob(val maxSize: Long? = null, val accept: List<String>? = null, override val description: String? = null) : LexType

    data class Unknown(override val description: String? = null) : LexType

    data class Token(override val description: String? = null) : LexType

    data class Record(val key: String?, val record: Obj, override val description: String? = null) : LexType

    /** A request or response body; [schema] is null for a body with no JSON schema. */
    data class Body(val encoding: String, val schema: LexType?)

    data class Query(
        val parameters: Obj?,
        val output: Body?,
        override val description: String? = null,
        /** The names of the errors it may answer with. */
        val errors: List<String> = emptyList(),
    ) : LexType

    data class Procedure(
        val parameters: Obj?,
        val input: Body?,
        val output: Body?,
        override val description: String? = null,
        val errors: List<String> = emptyList(),
    ) : LexType

    /** A space type: its [key] (`any` or `literal:<key>`) and the record [collections] it declares, in order. */
    data class Space(
        val key: String?,
        val collections: List<String>,
        val title: String? = null,
        override val description: String? = null,
    ) : LexType

    /** A def the mirror has no type for (permission-set, permission, subscription). */
    data class Other(val type: String, override val description: String? = null) : LexType
}

/** Thrown for a lexicon that doesn't parse, naming the file and where. */
class LexiconParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal object LexiconParser {
    fun parse(json: JsonObject, path: String): LexiconDoc {
        val id = json.string("id") ?: throw LexiconParseException("$path: no id")
        val defs = json["defs"] as? JsonObject ?: throw LexiconParseException("$path: no defs")
        return LexiconDoc(id, defs.mapValues { (name, def) -> type(def, "$path#$name") }, path)
    }

    @Suppress("ThrowsCount", "LongMethod") // Each malformed shape names itself; one branch per lexicon type.
    private fun type(element: JsonElement, where: String): LexType {
        val json = element as? JsonObject ?: throw LexiconParseException("$where: not an object")
        val description = json.string("description")
        return when (val type = json.string("type")) {
            "string" ->
                LexType.Str(
                    format = json.string("format"),
                    knownValues = json.strings("knownValues", where),
                    enum = json.strings("enum", where),
                    maxLength = json.int("maxLength"),
                    maxGraphemes = json.int("maxGraphemes"),
                    default = json.string("default"),
                    description = description,
                    minLength = json.int("minLength"),
                    minGraphemes = json.int("minGraphemes"),
                    const = json.string("const"),
                )
            "integer" ->
                LexType.Integer(
                    json.long("minimum"),
                    json.long("maximum"),
                    json.long("default"),
                    description,
                    enum =
                        (json["enum"] as? JsonArray)?.map {
                            (it as? JsonPrimitive)?.longOrNull ?: throw LexiconParseException("$where: enum holds $it, not an integer")
                        },
                    const = json.long("const"),
                )
            "boolean" ->
                LexType.Bool(
                    (json["default"] as? JsonPrimitive)?.booleanOrNull,
                    description,
                    const = (json["const"] as? JsonPrimitive)?.booleanOrNull,
                )
            "bytes" -> LexType.Bytes(json.int("minLength"), json.int("maxLength"), description)
            "ref" -> LexType.Ref(json.string("ref") ?: throw LexiconParseException("$where: ref without a ref"), description)
            "union" ->
                LexType.Union(
                    json.strings("refs", where) ?: throw LexiconParseException("$where: union without refs"),
                    (json["closed"] as? JsonPrimitive)?.booleanOrNull ?: false,
                    description,
                )
            "array" ->
                LexType.Array(
                    type(json["items"] ?: throw LexiconParseException("$where: array without items"), "$where[]"),
                    json.int("maxLength"),
                    description,
                    minLength = json.int("minLength"),
                )
            "object",
            "params" -> obj(json, where)
            "blob" -> LexType.Blob(json.long("maxSize"), json.strings("accept", where), description)
            "cid-link" -> LexType.CidLink(description)
            "unknown" -> LexType.Unknown(description)
            "token" -> LexType.Token(description)
            "record" ->
                LexType.Record(
                    json.string("key"),
                    obj(json["record"] as? JsonObject ?: throw LexiconParseException("$where: record without record"), "$where.record"),
                    description,
                )
            "query" -> LexType.Query(params(json, where), body(json["output"], "$where.output"), description, errors(json))
            "procedure" ->
                LexType.Procedure(
                    params(json, where),
                    body(json["input"], "$where.input"),
                    body(json["output"], "$where.output"),
                    description,
                    errors(json),
                )
            "space" -> LexType.Space(json.string("key"), json.strings("collections", where).orEmpty(), json.string("title"), description)
            null -> throw LexiconParseException("$where: no type")
            else -> LexType.Other(type, description)
        }
    }

    private fun params(json: JsonObject, where: String): LexType.Obj? =
        (json["parameters"] as? JsonObject)?.let { obj(it, "$where.parameters") }

    private fun errors(json: JsonObject): List<String> =
        (json["errors"] as? JsonArray).orEmpty().mapNotNull { ((it as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull }

    private fun body(element: JsonElement?, where: String): LexType.Body? {
        val json = element as? JsonObject ?: return null
        return LexType.Body(json.string("encoding") ?: "application/json", json["schema"]?.let { type(it, "$where.schema") })
    }

    private fun obj(json: JsonObject, where: String): LexType.Obj =
        LexType.Obj(
            properties = (json["properties"] as? JsonObject).orEmpty().mapValues { (name, value) -> type(value, "$where.$name") },
            required = json.strings("required", where).orEmpty().toSet(),
            nullable = json.strings("nullable", where).orEmpty().toSet(),
            description = json.string("description"),
        )

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.strings(key: String, where: String): List<String>? =
        (this[key] as? JsonArray)?.map {
            (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content
                ?: throw LexiconParseException("$where: $key holds $it, not a string")
        }
}
