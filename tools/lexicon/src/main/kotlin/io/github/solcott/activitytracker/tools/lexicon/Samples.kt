package io.github.solcott.activitytracker.tools.lexicon

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * The least JSON a lexicon object allows: only its required fields, each the simplest valid value of its type (a string of its format, the
 * first known value, the minimum, an array of as few items as it allows, a blob of a type it accepts, an unknown member of an open union).
 * A Kotlin type that can't decode it reads stricter than the lexicon. The record validator's tests (`RecordEdgesTest`,
 * data/record-validation) check it passes.
 */
class Samples(private val lexicons: LexiconSet) {
    /** A record of [nsid] whose record object is [obj]. */
    fun of(obj: LexType.Obj, nsid: String): JsonObject = objectAt(obj, nsid, nsid, depth = 0)

    /** The object def [id] as a union member, with its `$type`; null when it isn't an object or record. */
    fun member(id: DefId): JsonObject? = member(id, depth = 0)

    private fun member(id: DefId, depth: Int): JsonObject? =
        when (val type = lexicons[id].takeIf { depth <= MAX_DEPTH }) {
            is LexType.Obj -> objectAt(type, id.nsid, id.toString(), depth)
            is LexType.Record -> objectAt(type.record, id.nsid, id.toString(), depth)
            else -> null
        }

    private fun value(type: LexType, nsid: String, depth: Int): JsonElement =
        when (type) {
            is LexType.Str -> JsonPrimitive(string(type))
            is LexType.Integer -> JsonPrimitive(maxOf(type.minimum ?: 0, 0).coerceAtMost(type.maximum ?: Long.MAX_VALUE))
            is LexType.Bool -> JsonPrimitive(false)
            // As few items as it takes: none, or its minimum of the least item.
            is LexType.Array -> JsonArray(List(type.minLength ?: 0) { value(type.items, nsid, depth + 1) })
            is LexType.Blob -> blob(type)
            is LexType.CidLink -> JsonObject(mapOf("\$link" to JsonPrimitive(CID)))
            is LexType.Unknown -> JsonObject(emptyMap())
            // An open union takes a member no one knows; a closed one refuses that, so it takes its first member.
            is LexType.Union ->
                if (type.closed) type.refs.firstOrNull()?.let { member(DefId.of(it, nsid), depth) } ?: JsonObject(emptyMap())
                else JsonObject(mapOf(TYPE to JsonPrimitive(UNKNOWN_MEMBER)))
            is LexType.Obj -> if (depth > MAX_DEPTH) JsonObject(emptyMap()) else objectAt(type, nsid, null, depth)
            is LexType.Ref -> ref(DefId.of(type.ref, nsid), depth)
            else -> JsonObject(emptyMap())
        }

    private fun ref(target: DefId, depth: Int): JsonElement {
        EXTERNAL[target.toString()]?.let {
            return it
        }
        return when (val type = lexicons[target]) {
            is LexType.Obj -> if (depth > MAX_DEPTH) JsonObject(emptyMap()) else objectAt(type, target.nsid, null, depth + 1)
            is LexType.Record -> objectAt(type.record, target.nsid, target.nsid, depth + 1)
            is LexType.Token -> JsonPrimitive(target.toString())
            null -> JsonObject(emptyMap())
            else -> value(type, target.nsid, depth + 1)
        }
    }

    private fun objectAt(obj: LexType.Obj, nsid: String, type: String?, depth: Int): JsonObject = buildJsonObject {
        type?.let { put(TYPE, JsonPrimitive(it)) }
        for (name in obj.required - obj.nullable) {
            val property = obj.properties[name] ?: continue
            put(name, value(property, nsid, depth + 1))
        }
    }

    /** A blob of a type it accepts: its first, an image wildcard as WebP, else a WebP image. */
    private fun blob(type: LexType.Blob): JsonObject {
        val accepted = type.accept?.firstOrNull()?.takeUnless { it == "*/*" }
        val mime = accepted?.let { if (it.endsWith("/*")) it.removeSuffix("*") + "webp" else it } ?: "image/webp"
        return JsonObject(BLOB + ("mimeType" to JsonPrimitive(mime)))
    }

    private fun string(type: LexType.Str): String =
        type.knownValues?.firstOrNull() ?: type.enum?.firstOrNull() ?: type.default ?: FORMATS[type.format] ?: "x"

    private companion object {
        const val TYPE = "\$type"
        const val MAX_DEPTH = 6
        const val UNKNOWN_MEMBER = "com.example.unknown#member"
        const val DID = "did:plc:aaaaaaaaaaaaaaaaaaaaaaaa"
        const val CID = "bafyreie5737gdxlw5i64vzichcalba3z2v5n6icifvx5xytvske7mr3hpm"

        val FORMATS =
            mapOf(
                "did" to DID,
                "handle" to "alice.test",
                "at-identifier" to DID,
                "at-uri" to "at://$DID/app.activitytracker.feed.activity/3kabcdefghijk",
                "cid" to CID,
                "datetime" to "2026-01-01T00:00:00Z",
                "uri" to "https://example.com/",
                "tid" to "3kabcdefghijk",
                "record-key" to "self",
                "nsid" to "app.activitytracker.feed.activity",
                "language" to "en",
                "space-ref" to "at:space/$DID/app.activitytracker.space.athlete/self",
            )

        val BLOB =
            JsonObject(
                mapOf(
                    TYPE to JsonPrimitive("blob"),
                    "ref" to JsonObject(mapOf("\$link" to JsonPrimitive(CID))),
                    "mimeType" to JsonPrimitive("image/webp"),
                    "size" to JsonPrimitive(1),
                ),
            )

        val EXTERNAL: Map<String, JsonElement> =
            mapOf(
                "com.atproto.repo.strongRef" to
                    JsonObject(
                        mapOf(
                            "uri" to JsonPrimitive("at://$DID/app.activitytracker.feed.activity/3kabcdefghijk"),
                            "cid" to JsonPrimitive(CID),
                        ),
                    ),
            )
    }
}
