package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A def's full name: its lexicon's NSID and the def's name in it. */
data class DefId(val nsid: String, val name: String) : Comparable<DefId> {
    override fun toString(): String = if (name == MAIN) nsid else "$nsid#$name"

    override fun compareTo(other: DefId): Int = compareValuesBy(this, other, DefId::nsid, { it.name != MAIN }, DefId::name)

    companion object {
        const val MAIN = "main"

        /** [ref] as written inside the lexicon [from]: `#def`, `nsid#def` or `nsid` (its `main`). */
        fun of(ref: String, from: String): DefId {
            val full = if (ref.startsWith("#")) from + ref else ref
            return DefId(full.substringBefore('#'), full.substringAfter('#', MAIN))
        }

        /** `nsid#def` or `nsid`, as the overrides file writes a def. */
        fun parse(text: String): DefId = of(text, "")
    }
}

/** A def and its name. */
data class Def(val id: DefId, val type: LexType)

/** Every lexicon under one directory, its refs resolved. */
class LexiconSet(val docs: List<LexiconDoc>) {
    private val byId = docs.associateBy { it.id }

    operator fun get(id: DefId): LexType? = byId[id.nsid]?.defs?.get(id.name)

    fun doc(nsid: String): LexiconDoc? = byId[nsid]

    /** Every def, sorted by name. */
    val defs: List<Def> by lazy {
        docs.flatMap { doc -> doc.defs.map { (name, type) -> Def(DefId(doc.id, name), type) } }.sortedBy { it.id }
    }

    /**
     * What's inconsistent across the files: an id that doesn't match its path, and a ref or union member naming a def that doesn't exist
     * here and isn't one of [external].
     */
    fun problems(external: Set<DefId>): List<String> {
        val problems = mutableListOf<String>()
        for (doc in docs) {
            val expected = doc.path.removeSuffix(".json").replace('/', '.')
            if (expected != doc.id) problems += "${doc.path}: id ${doc.id} doesn't match its path ($expected)"
            for ((name, type) in doc.defs) {
                type.refs().forEach { ref ->
                    val target = DefId.of(ref, doc.id)
                    if (this[target] == null && target !in external) problems += "${doc.path}#$name: no def $ref"
                }
            }
        }
        return problems
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** The one JSON file under `lexicons/` that isn't a lexicon: the upstream manifest ([UpstreamManifest]). */
        const val MANIFEST = "upstream.json"

        /** Every `*.json` under [dir], each given its path from [dir], but the upstream manifest at its top. */
        fun load(dir: File): LexiconSet =
            LexiconSet(
                dir.walkTopDown()
                    .filter { it.isFile && it.extension == "json" && it != dir.resolve(MANIFEST) }
                    .sortedBy { it.path }
                    .map { file ->
                        val path = file.relativeTo(dir).invariantSeparatorsPath
                        val element =
                            try {
                                json.parseToJsonElement(file.readText()).jsonObject
                            } catch (e: IllegalArgumentException) {
                                throw LexiconParseException("$path: ${e.message}", e)
                            }
                        LexiconParser.parse(element as JsonObject, path)
                    }
                    .toList(),
            )
    }
}

/** Every ref and union member [this] names, nested ones included, as written. */
fun LexType.refs(): List<String> =
    when (this) {
        is LexType.Ref -> listOf(ref)
        is LexType.Union -> refs
        is LexType.Array -> items.refs()
        is LexType.Obj -> properties.values.flatMap { it.refs() }
        is LexType.Record -> record.refs()
        is LexType.Query -> parameters?.refs().orEmpty() + output?.schema?.refs().orEmpty()
        is LexType.Procedure -> parameters?.refs().orEmpty() + input?.schema?.refs().orEmpty() + output?.schema?.refs().orEmpty()
        else -> emptyList()
    }
