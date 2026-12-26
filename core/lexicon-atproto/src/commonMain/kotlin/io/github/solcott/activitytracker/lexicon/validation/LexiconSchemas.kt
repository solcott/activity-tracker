package io.github.solcott.activitytracker.lexicon.validation

import io.github.solcott.activitytracker.lexicon.graphemeCount
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Lexicon defs by full name (`nsid`, `nsid#name`), checking records against them (data/record-validation): required and nullable fields,
 * types, string formats, lengths in UTF-8 bytes and grapheme clusters, integer bounds, closed enums and consts, array lengths, blob
 * `accept` and `maxSize`, refs and union members. What a lexicon leaves open passes: fields it doesn't declare, values outside a
 * `knownValues` list, and members of an open union it doesn't list. Each lexicon module's generated schemas are one of these; `+` joins
 * them. [fingerprint] tells two versions of the same schemas apart: it differs whenever what they were read from does.
 */
class LexiconSchemas(val defs: Map<String, LexSchema>, val fingerprint: String = "") {
    operator fun plus(other: LexiconSchemas): LexiconSchemas =
        LexiconSchemas(defs + other.defs, fingerprint = "$fingerprint-${other.fingerprint}")

    /** Whether there's a record def for [collection]. */
    fun hasRecord(collection: String): Boolean = defs[collection] is RecordSchema

    /** Why [record] isn't a valid record of [collection], or null when it is. */
    @Suppress("ReturnCount") // One reason to refuse per check, returned as soon as it shows.
    fun validate(collection: String, record: JsonElement): RecordViolation? {
        val schema = defs[collection] as? RecordSchema ?: return RecordViolation(collection, "", Rule.UnknownCollection)
        val json = record as? JsonObject ?: return RecordViolation(collection, "", Rule.Type("object"))
        val type = (json[TYPE] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (type != collection) return RecordViolation(collection, TYPE, Rule.RecordType)
        return Checker(collection).obj(schema.record, json, "")
    }

    @Suppress("TooManyFunctions") // One check per lexicon type.
    private inner class Checker(private val collection: String) {
        @Suppress("ReturnCount", "LoopWithTooManyJumpStatements") // The first violation returns; absent and allowed nulls skip ahead.
        fun obj(schema: ObjectSchema, json: JsonObject, path: String): RecordViolation? {
            for (name in schema.required) {
                if (name !in json) return violation(field(path, name), Rule.Required)
            }
            for ((name, property) in schema.properties) {
                val value = json[name] ?: continue
                val at = field(path, name)
                if (value is JsonNull) {
                    if (name !in schema.nullable) return violation(at, Rule.NotNullable)
                    continue
                }
                value(property, value, at)?.let {
                    return it
                }
            }
            return null
        }

        @Suppress("CyclomaticComplexMethod") // One branch per lexicon type.
        fun value(schema: LexSchema, json: JsonElement, path: String): RecordViolation? =
            when (schema) {
                is StringSchema -> string(schema, json)?.let { violation(path, it) }
                is IntegerSchema -> integer(schema, json)?.let { violation(path, it) }
                is BooleanSchema -> boolean(schema, json)?.let { violation(path, it) }
                is BytesSchema -> bytes(schema, json)?.let { violation(path, it) }
                CidLinkSchema -> cidLink(json)?.let { violation(path, it) }
                is BlobSchema -> blob(schema, json)?.let { violation(path, it) }
                is ArraySchema -> array(schema, json, path)
                is ObjectSchema ->
                    if (json is JsonObject) obj(schema, json, path) else RecordViolation(collection, path, Rule.Type("object"))
                is RecordSchema -> value(schema.record, json, path)
                is RefSchema -> ref(schema.ref, json, path)
                is UnionSchema -> union(schema, json, path)
                // Any object, but not one the data model reads as bytes, a CID link or a blob.
                UnknownSchema -> if (json is JsonObject && !json.isTyped()) null else violation(path, Rule.Type("object"))
                TokenSchema -> violation(path, Rule.Type("token ref"))
                UncheckedSchema -> null
            }

        private fun violation(path: String, rule: Rule) = RecordViolation(collection, path, rule)

        @Suppress("ReturnCount", "CyclomaticComplexMethod") // One reason to refuse per rule, returned as soon as it shows.
        private fun string(schema: StringSchema, json: JsonElement): Rule? {
            val text = (json as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return Rule.Type("string")
            schema.const?.let { if (text != it) return Rule.Const }
            schema.enum?.let { if (text !in it) return Rule.Enum }
            if (schema.minLength != null || schema.maxLength != null) {
                val bytes = text.encodeToByteArray().size
                schema.minLength?.let { if (bytes < it) return Rule.MinLength(it) }
                schema.maxLength?.let { if (bytes > it) return Rule.MaxLength(it) }
            }
            // A string's grapheme clusters are never more than its UTF-16 units, so a short one needs no count.
            schema.maxGraphemes?.let { if (text.length > it && graphemeCount(text) > it) return Rule.MaxGraphemes(it) }
            schema.minGraphemes?.let { if (graphemeCount(text) < it) return Rule.MinGraphemes(it) }
            schema.format?.let { if (!Formats.isValid(it, text)) return Rule.Format(it) }
            return null
        }

        @Suppress("ReturnCount") // One reason to refuse per rule, returned as soon as it shows.
        private fun integer(schema: IntegerSchema, json: JsonElement): Rule? {
            val primitive = json as? JsonPrimitive
            val number =
                primitive?.takeIf { !it.isString && it.content.none { c -> c == '.' || c == 'e' || c == 'E' } }?.longOrNull
                    ?: return Rule.Type("integer")
            schema.const?.let { if (number != it) return Rule.Const }
            schema.enum?.let { if (number !in it) return Rule.Enum }
            schema.minimum?.let { if (number < it) return Rule.Minimum(it) }
            schema.maximum?.let { if (number > it) return Rule.Maximum(it) }
            return null
        }

        private fun boolean(schema: BooleanSchema, json: JsonElement): Rule? {
            val value = (json as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: return Rule.Type("boolean")
            return if (schema.const != null && value != schema.const) Rule.Const else null
        }

        @Suppress("ReturnCount") // One reason to refuse per rule, returned as soon as it shows.
        private fun bytes(schema: BytesSchema, json: JsonElement): Rule? {
            val encoded = (json as? JsonObject)?.singleString(BYTES) ?: return Rule.Type("bytes")
            val size = decodedSize(encoded) ?: return Rule.Type("bytes")
            schema.minLength?.let { if (size < it) return Rule.MinLength(it) }
            schema.maxLength?.let { if (size > it) return Rule.MaxLength(it) }
            return null
        }

        /**
         * How many bytes [encoded] (base64, padding optional) holds, or null when it isn't base64. Counted from the text, as the reference
         * validators decode: they ignore a last character's unused bits, which a strict decoder refuses.
         */
        private fun decodedSize(encoded: String): Int? {
            val text = encoded.trimEnd('=')
            val valid = encoded.length - text.length <= 2 && text.length % 4 != 1 && text.all { it in BASE64_CHARS }
            return if (valid) text.length * BASE64_BITS / Byte.SIZE_BITS else null
        }

        private fun cidLink(json: JsonElement): Rule? {
            val cid = (json as? JsonObject)?.singleString(LINK) ?: return Rule.Type("cid-link")
            return if (Formats.isValid(StringFormat.Cid, cid)) null else Rule.Format(StringFormat.Cid)
        }

        @Suppress("ReturnCount") // One reason to refuse per part.
        private fun blob(schema: BlobSchema, json: JsonElement): Rule? {
            val blob = json as? JsonObject ?: return Rule.Type("blob")
            val mimeType = blob.string("mimeType") ?: return Rule.Type("blob")
            var size: Long? = null
            if (blob.string(TYPE) == "blob") {
                val ref = blob["ref"] ?: return Rule.Type("blob")
                cidLink(ref)?.let {
                    return it
                }
                size = (blob["size"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull ?: return Rule.Type("blob")
            } else {
                // A blob ref from before typed blobs: `{"cid": …, "mimeType": …}`.
                val cid = blob.string("cid") ?: return Rule.Type("blob")
                if (!Formats.isValid(StringFormat.Cid, cid)) return Rule.Format(StringFormat.Cid)
            }
            schema.accept?.let { accept -> if (accept.none { accepts(it, mimeType) }) return Rule.Accept(accept) }
            schema.maxSize?.let { max -> if (size != null && size > max) return Rule.MaxSize(max) }
            return null
        }

        private fun accepts(pattern: String, mimeType: String): Boolean =
            pattern == "*/*" || pattern == mimeType || (pattern.endsWith("/*") && mimeType.startsWith(pattern.dropLast(1)))

        @Suppress("ReturnCount") // One reason to refuse per rule, returned as soon as it shows.
        private fun array(schema: ArraySchema, json: JsonElement, path: String): RecordViolation? {
            val items = json as? JsonArray ?: return RecordViolation(collection, path, Rule.Type("array"))
            schema.minLength?.let { if (items.size < it) return RecordViolation(collection, path, Rule.MinLength(it)) }
            schema.maxLength?.let { if (items.size > it) return RecordViolation(collection, path, Rule.MaxLength(it)) }
            items.forEachIndexed { index, item ->
                val at = "$path[$index]"
                if (item is JsonNull) return RecordViolation(collection, at, Rule.NotNullable)
                value(schema.items, item, at)?.let {
                    return it
                }
            }
            return null
        }

        private fun ref(ref: String, json: JsonElement, path: String): RecordViolation? =
            when (val target = defs[ref]) {
                null -> RecordViolation(collection, path, Rule.UnknownDef(ref))
                // A token's ref holds the token's name.
                TokenSchema ->
                    if ((json as? JsonPrimitive)?.takeIf { it.isString }?.content == ref) null
                    else RecordViolation(collection, path, Rule.Const)
                else -> value(target, json, path)
            }

        @Suppress("ReturnCount") // One reason to refuse per rule, returned as soon as it shows.
        private fun union(schema: UnionSchema, json: JsonElement, path: String): RecordViolation? {
            val member = json as? JsonObject ?: return RecordViolation(collection, path, Rule.Type("object"))
            val type = member.string(TYPE)?.removeSuffix("#main") ?: return RecordViolation(collection, "$path.$TYPE", Rule.Required)
            return when {
                type in schema.refs -> ref(type, member, path)
                schema.closed -> RecordViolation(collection, "$path.$TYPE", Rule.ClosedUnion)
                // An open union's member it doesn't list passes unchecked: lexicons evolve, and other apps may write more.
                else -> null
            }
        }

        private fun field(path: String, name: String) = if (path.isEmpty()) name else "$path.$name"
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.singleString(key: String): String? = if (size == 1) string(key) else null

    private fun JsonObject.isTyped(): Boolean = singleString(BYTES) != null || singleString(LINK) != null || string(TYPE) == "blob"

    private companion object {
        const val TYPE = "\$type"
        const val BYTES = "\$bytes"
        const val LINK = "\$link"
        /** The bits one base64 character holds. */
        const val BASE64_BITS = 6

        /** The base64 alphabets, standard and URL-safe. */
        val BASE64_CHARS = (('A'..'Z') + ('a'..'z') + ('0'..'9') + listOf('+', '/', '-', '_')).toSet()
    }
}
