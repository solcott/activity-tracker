package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

/**
 * A module's `lexicon-overrides.json`: how its Kotlin mirror holds the lexicons (the types for string formats and for defs outside the
 * repo, the package of each namespace, the namespaces generated), and every deliberate difference between a def and its Kotlin type, each
 * with the reason for it (dev/lexicon-mirror). Each file owns the namespaces in its [packages] (`core/lexicon-atproto`'s the upstream ones,
 * `core/lexicon`'s ours) and declares nothing about another's; a module's is read with those of the modules it depends on
 * ([withDependencies]), whose namespaces it can refer to but doesn't check or generate.
 */
@Suppress("TooManyFunctions") // One question per thing the file declares (generated, owned, kept unknown, misplaced, unexplained).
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
    /**
     * Namespace prefixes whose records, and the object defs those reach, keep the fields they don't declare unless a def says otherwise
     * ([UnknownFieldKeepers]): our own, so an edit never drops what a newer version or another app wrote.
     */
    val keepUnknownFields: List<String> = emptyList(),
    /** Per def (`nsid` or `nsid#def`), what differs. */
    val defs: Map<String, DefOverride> = emptyMap(),
    /**
     * The object (a qualified name) the record validator's schemas for this file's namespaces are written to (data/record-validation), or
     * null to write none. Not joined from dependencies: each module writes its own.
     */
    val schemas: String? = null,
    /** The namespace prefixes these overrides own, once joined with their dependencies'; null when they own all of [packages]. */
    @Transient val owned: Set<String>? = null,
    /** Where these overrides were read from, for messages. */
    @Transient val source: String = "overrides",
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

    /** Whether [nsid] is in a namespace whose records keep unknown fields by default ([keepUnknownFields]). */
    fun keepsUnknownByDefault(nsid: String): Boolean = keepUnknownFields.any { nsid == it || nsid.startsWith("$it.") }

    /** Whether [nsid] is in a namespace these overrides own: one of [packages], and not a dependency's. */
    fun owns(nsid: String): Boolean = namespaceOf(nsid)?.let { owned == null || it in owned } == true

    /** The packages of the generated namespaces these overrides own: where the generator writes. */
    fun ownedGeneratedPackages(): Set<String> = generated.filter(::owns).mapNotNull(::packageOf).toSet()

    /** The [packages] key [nsid] falls under, the longest match winning. */
    private fun namespaceOf(nsid: String): String? =
        packages.keys.filter { nsid == it || nsid.startsWith("$it.") }.maxByOrNull { it.length }

    /**
     * These overrides joined with [dependencies]': every namespace, format and external type is known, but only these own theirs. Refuses a
     * namespace two files claim and an entry in the wrong file: a def, generated namespace or external type outside the file's own
     * namespaces.
     */
    fun withDependencies(dependencies: List<Overrides>): Overrides {
        val all = listOf(this) + dependencies
        val claimed = all.flatMap { it.packages.keys }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(claimed.isEmpty()) { "namespaces in more than one overrides file: ${claimed.joinToString()}" }
        val joined =
            Overrides(
                formats = all.reversed().fold(emptyMap()) { acc, file -> acc + file.formats },
                external = all.flatMap { it.external.entries }.associate { it.key to it.value },
                packages = all.flatMap { it.packages.entries }.associate { it.key to it.value },
                generated = all.flatMap { it.generated },
                keepUnknownFields = all.flatMap { it.keepUnknownFields },
                defs = all.flatMap { it.defs.entries }.associate { it.key to it.value },
                schemas = schemas,
                owned = packages.keys,
                source = source,
            )
        val misplaced = all.flatMap { file -> file.misplacedIn(joined).map { "${file.source}: $it" } }
        require(misplaced.isEmpty()) { "overrides in the wrong file:\n" + misplaced.joinToString("\n") { "  $it" } }
        return joined
    }

    /** This file's entries that [joined] places in another file's namespace, or in none. */
    private fun misplacedIn(joined: Overrides): List<String> {
        val entries =
            defs.keys.map { it to DefId.parse(it).nsid } +
                external.keys.map { it to DefId.parse(it).nsid } +
                generated.map { it to it } +
                keepUnknownFields.map { it to it }
        return entries.mapNotNull { (key, nsid) ->
            val namespace = joined.namespaceOf(nsid)
            when {
                namespace == null -> "$key is in no file's namespace"
                namespace !in packages -> "$key is in $namespace, which another file owns"
                else -> null
            }
        }
    }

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

        /** [file]'s overrides joined with those of the modules it depends on ([dependencies]), checked for entries in the wrong file. */
        fun load(file: File, dependencies: List<File>): Overrides = load(file).withDependencies(dependencies.map(::load))

        fun parse(text: String, where: String = "overrides"): Overrides {
            val overrides = json.decodeFromString(serializer(), text)
            val unexplained = overrides.unexplained()
            require(unexplained.isEmpty()) { "$where: every override needs a reason: ${unexplained.joinToString()}" }
            return overrides.copy(source = where)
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
    /**
     * Whether the record or object keeps the fields it doesn't declare, so other apps' data survives a rewrite; null for its namespace's
     * default ([Overrides.keepUnknownFields]). Either value needs a reason.
     */
    val keepUnknownFields: Boolean? = null,
    /** What the type holds a string def's `knownValues` in (an object of constants), when not found by name. */
    val constants: String? = null,
    /** The constant's name for each known value whose name the generator can't derive (`inperson` → `IN_PERSON`). */
    val names: Map<String, String> = emptyMap(),
    val fields: Map<String, FieldOverride> = emptyMap(),
    val reason: String? = null,
) {
    internal val needsReason: Boolean
        get() = exclude || kotlin != null || serializer || keepUnknownFields != null || constants != null || names.isNotEmpty()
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
    /**
     * The image needs no `alt` beside it: an avatar or a cover, which shows nothing the text around it doesn't say ([LexiconGuidelines]).
     */
    val decorative: Boolean = false,
    /** The sealed interface (simple, nested with dots, or qualified) a union field is held as. */
    val union: String? = null,
    /** The object of constants (simple, nested with dots, or qualified) holding this string field's `knownValues` or `enum`. */
    val constants: String? = null,
    /** The constant's name for each of the field's known values whose name the generator can't derive. */
    val names: Map<String, String> = emptyMap(),
    val reason: String? = null,
)
