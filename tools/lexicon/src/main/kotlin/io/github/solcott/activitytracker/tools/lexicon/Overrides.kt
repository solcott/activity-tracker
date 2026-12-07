package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * `core/lexicon/lexicon-overrides.json`: how the Kotlin mirror holds the lexicons (the types for string formats and for defs outside the
 * repo, the package of each namespace, the namespaces generated), and every deliberate difference between a def and its Kotlin type, each
 * with the reason for it (dev/lexicon-mirror).
 */
@Serializable
data class Overrides(
    /** Serial name (class name) of the Kotlin type for each string format, and for `blob` and `cid-link`; others are `kotlin.String`. */
    val formats: Map<String, String> = emptyMap(),
    /** Serial name of the Kotlin type for each def outside `lexicons/` that one of ours refers to. */
    val external: Map<String, String> = emptyMap(),
    /** Kotlin package of each namespace prefix, the longest match winning. */
    val packages: Map<String, String> = emptyMap(),
    /** Namespace prefixes whose Kotlin is generated from the JSON. */
    val generated: List<String> = emptyList(),
    /** Per def (`nsid` or `nsid#def`), what differs. */
    val defs: Map<String, DefOverride> = emptyMap(),
) {
    val externalDefs: Map<DefId, String> by lazy { external.mapKeys { DefId.parse(it.key) } }

    val defOverrides: Map<DefId, DefOverride> by lazy { defs.mapKeys { DefId.parse(it.key) } }

    fun forDef(id: DefId): DefOverride? = defOverrides[id]

    /** The override of [id]'s field at [path] (`x`, `x[]` for its items, `x|Member` for a union member), if any. */
    fun forField(id: DefId, path: String): FieldOverride? = forDef(id)?.fields?.get(path)

    /** Whether [id]'s field at [path] is read leniently: a nullable property, or nullable items on an items path. */
    fun lenient(id: DefId, path: String): Boolean = forField(id, path)?.lenient == true

    /** The package of [nsid]'s Kotlin, or null for a namespace the mirror doesn't cover. */
    fun packageOf(nsid: String): String? =
        packages.entries.filter { nsid == it.key || nsid.startsWith(it.key + ".") }.maxByOrNull { it.key.length }?.value

    fun isGenerated(nsid: String): Boolean = generated.any { nsid == it || nsid.startsWith("$it.") }

    /** Entries without a reason, which the file refuses. */
    fun unexplained(): List<String> = defs.flatMap { (def, entry) ->
        buildList {
            if (entry.reason.isNullOrBlank() && entry.needsReason) add(def)
            entry.fields.forEach { (field, f) -> if (f.reason.isNullOrBlank()) add("$def.$field") }
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = false }

        fun load(file: File): Overrides = parse(file.readText(), file.path)

        fun parse(text: String, where: String = "overrides"): Overrides {
            val overrides = json.decodeFromString(serializer(), text)
            val unexplained = overrides.unexplained()
            require(unexplained.isEmpty()) { "$where: every override needs a reason: ${unexplained.joinToString()}" }
            return overrides
        }
    }
}

/** What differs between one def and its Kotlin type. */
@Serializable
data class DefOverride(
    /** No Kotlin type mirrors this def; [reason] says why. */
    val exclude: Boolean = false,
    /** The Kotlin type's class name (simple, nested with dots, or qualified) when it isn't the one the naming convention gives. */
    val kotlin: String? = null,
    /** The type has a hand-written serializer whose descriptor can't be compared; only that the type exists is checked. */
    val serializer: Boolean = false,
    /** The record keeps the fields it doesn't declare, so other apps' data survives a rewrite. */
    val keepUnknownFields: Boolean = false,
    /** What the type holds a string def's `knownValues` in (an object of constants), when not found by name. */
    val constants: String? = null,
    /** The constant's name for each known value whose name the generator can't derive (`inperson` → `IN_PERSON`). */
    val names: Map<String, String> = emptyMap(),
    val fields: Map<String, FieldOverride> = emptyMap(),
    val reason: String? = null,
) {
    internal val needsReason: Boolean
        get() = exclude || kotlin != null || serializer || keepUnknownFields || constants != null || names.isNotEmpty()
}

/** What differs between one field of a def and its Kotlin property. */
@Serializable
data class FieldOverride(
    /** The integer is a Kotlin `Long`. */
    val long: Boolean = false,
    /** The Kotlin property has a default the lexicon lacks (a required field, or a non-null optional one). */
    val default: Boolean = false,
    /**
     * The lexicon requires the field but the Kotlin property is nullable, read leniently from older or other writers. On an array's items
     * path (`x[]`) the items are nullable instead: values the lexicon allows but can't declare, such as gaps in a blob's arrays.
     */
    val lenient: Boolean = false,
    /** The Kotlin property's name, when it can't be the lexicon's (`self`, a keyword). Its serial name stays the lexicon's. */
    val property: String? = null,
    /**
     * Serial name of the Kotlin type, when it isn't the one the lexicon type gives. In a generated namespace, a class no def has, for a ref
     * to a def generated there, is generated as a copy of that def under this name.
     */
    val type: String? = null,
    /** The Kotlin type has this field though the lexicon doesn't. */
    @SerialName("kotlinOnly") val kotlinOnly: Boolean = false,
    /** The lexicon has this field but the Kotlin type doesn't read it. */
    val unread: Boolean = false,
    /** The sealed interface (simple, nested with dots, or qualified) a union field is held as. */
    val union: String? = null,
    /** The object of constants (simple, nested with dots, or qualified) holding this string field's `knownValues` or `enum`. */
    val constants: String? = null,
    /** The constant's name for each of the field's known values whose name the generator can't derive. */
    val names: Map<String, String> = emptyMap(),
    val reason: String? = null,
)
