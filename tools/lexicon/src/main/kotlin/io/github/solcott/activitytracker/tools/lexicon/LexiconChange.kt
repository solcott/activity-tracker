package io.github.solcott.activitytracker.tools.lexicon

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * How an upstream lexicon file changed between two versions (dev/upstream-tracking): each difference, and the file's [verdict], the most
 * serious of them. goat's `lex breaking` compares a file only with the version published on the network, never two commits, so these are
 * our own rules, after the lexicon evolution rules it checks.
 */
data class LexiconChange(val kind: Kind, val path: String, val message: String) {
    /** In rising order of seriousness. */
    enum class Kind {
        /** Descriptions only. */
        WORDING,
        /** A new def, optional field, open-union member, known value or error, or a loosened limit. */
        ADDITIVE,
        /** Something removed, made required, retyped, closed or tightened, or a changed record key. */
        BREAKING,
    }

    override fun toString() = "$path: $message"

    companion object {
        /** Every difference from [old] to [new], two versions of one lexicon file's text; empty when they say the same. */
        fun between(old: String, new: String): List<LexiconChange> =
            Walk().apply { compare(Json.parseToJsonElement(old), Json.parseToJsonElement(new), "") }.changes

        /** The most serious kind among [changes], or null when there are none. */
        fun verdict(changes: List<LexiconChange>): Kind? = changes.maxOfOrNull { it.kind }
    }

    private class Walk {
        val changes = mutableListOf<LexiconChange>()

        private fun add(kind: Kind, path: String, message: String) {
            changes += LexiconChange(kind, path.ifEmpty { "(file)" }, message)
        }

        fun compare(old: JsonElement, new: JsonElement, path: String) {
            if (old == new) return
            if (old is JsonObject && new is JsonObject) compareObjects(old, new, path)
            else add(Kind.BREAKING, path, "changed from $old to $new")
        }

        private fun compareObjects(old: JsonObject, new: JsonObject, path: String) {
            val required = strings(new["required"]).toSet() - strings(old["required"]).toSet()
            // A new required field is reported once, as a field.
            val newFields =
                ((new["properties"] as? JsonObject)?.keys.orEmpty() - (old["properties"] as? JsonObject)?.keys.orEmpty()).toSet()
            for (key in old.keys + new.keys) {
                val before = old[key]
                val after = new[key]
                if (before == after) continue
                val at = if (path.isEmpty()) key else "$path.$key"
                when (key) {
                    "description" -> add(Kind.WORDING, at, "description changed")
                    "defs" -> members(before, after, path, "def", newIsBreaking = { false })
                    "properties" -> members(before, after, path, "field", newIsBreaking = { it in required })
                    "required" ->
                        sets(
                            before,
                            after?.let { JsonArray(strings(it).filter { name -> name !in newFields }.map(::JsonPrimitive)) },
                            at,
                            added = Kind.BREAKING to "made required",
                            removed = Kind.BREAKING to "no longer required",
                        )
                    "refs" ->
                        sets(
                            before,
                            after,
                            at,
                            added =
                                (if (new["closed"]?.let { it.jsonPrimitive.content == "true" } == true) Kind.BREAKING else Kind.ADDITIVE) to
                                    "new union member",
                            removed = Kind.BREAKING to "union member removed",
                        )
                    in SET_RULES -> SET_RULES.getValue(key).let { (added, removed) -> sets(before, after, at, added, removed) }
                    "errors" -> add(Kind.ADDITIVE, at, "errors changed")
                    "closed" ->
                        add(
                            if (after?.jsonPrimitive?.content == "true") Kind.BREAKING else Kind.ADDITIVE,
                            at,
                            "union closed: $before -> $after",
                        )
                    "revision" -> add(Kind.WORDING, at, "revision $before -> $after")
                    in MAXIMA -> limit(before, after, at, tighterWhenSmaller = true)
                    in MINIMA -> limit(before, after, at, tighterWhenSmaller = false)
                    else ->
                        when {
                            before == null -> add(Kind.BREAKING, at, "added")
                            after == null -> add(Kind.BREAKING, at, "removed")
                            else -> compare(before, after, at)
                        }
                }
            }
        }

        /** Named members ([what]: defs or fields) of two objects; a new one is breaking when [newIsBreaking] says so. */
        private fun members(before: JsonElement?, after: JsonElement?, path: String, what: String, newIsBreaking: (String) -> Boolean) {
            val old = before as? JsonObject ?: JsonObject(emptyMap())
            val new = after as? JsonObject ?: JsonObject(emptyMap())
            for (name in old.keys + new.keys) {
                val at = if (path.isEmpty()) name else "$path.$name"
                val was = old[name]
                val now = new[name]
                when {
                    was == null && now != null ->
                        if (newIsBreaking(name)) add(Kind.BREAKING, at, "new required $what") else add(Kind.ADDITIVE, at, "new $what")
                    was != null && now == null -> add(Kind.BREAKING, at, "$what removed")
                    was != null && now != null -> compare(was, now, at)
                }
            }
        }

        private fun sets(before: JsonElement?, after: JsonElement?, at: String, added: Pair<Kind, String>, removed: Pair<Kind, String>) {
            val old = strings(before).toSet()
            val new = strings(after).toSet()
            (new - old).forEach { add(added.first, at, "${added.second}: $it") }
            (old - new).forEach { add(removed.first, at, "${removed.second}: $it") }
        }

        /** A limit: smaller is tighter for a maximum ([tighterWhenSmaller]) and looser for a minimum; added is tighter, removed looser. */
        private fun limit(before: JsonElement?, after: JsonElement?, at: String, tighterWhenSmaller: Boolean) {
            val old = (before as? JsonPrimitive)?.doubleOrNull
            val new = (after as? JsonPrimitive)?.doubleOrNull
            val tighter =
                when {
                    old == null -> true
                    new == null -> false
                    else -> (new < old) == tighterWhenSmaller
                }
            add(if (tighter) Kind.BREAKING else Kind.ADDITIVE, at, "limit ${if (tighter) "tightened" else "loosened"}: $before -> $after")
        }

        private fun strings(element: JsonElement?): List<String> =
            (element as? JsonArray)?.jsonArray?.map { (it as? JsonPrimitive)?.content ?: it.toString() }.orEmpty()
    }
}

/** Fields whose values are a set: what a new member and a removed one are. */
private val SET_RULES =
    mapOf(
        "nullable" to ((LexiconChange.Kind.BREAKING to "made nullable") to (LexiconChange.Kind.BREAKING to "no longer nullable")),
        "knownValues" to ((LexiconChange.Kind.ADDITIVE to "new known value") to (LexiconChange.Kind.BREAKING to "known value removed")),
        "enum" to ((LexiconChange.Kind.BREAKING to "new enum value") to (LexiconChange.Kind.BREAKING to "enum value removed")),
        "accept" to ((LexiconChange.Kind.ADDITIVE to "accepts more") to (LexiconChange.Kind.BREAKING to "accepts less")),
    )

private val MAXIMA = setOf("maxLength", "maxGraphemes", "maximum", "maxSize", "maxItems")
private val MINIMA = setOf("minLength", "minGraphemes", "minimum", "minItems")
