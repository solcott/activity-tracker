package io.github.solcott.activitytracker.tools.lexicon

/**
 * Which defs' Kotlin types keep the fields they don't declare, so a record read, changed and written again drops nothing another version or
 * another app wrote (dev/lexicon-mirror). A def's own override decides when it says (`keepUnknownFields`: `true`, or `false` with a
 * reason). Otherwise, in a namespace the overrides list under `keepUnknownFields`, every record keeps them, and so does every object def a
 * record there reaches through its fields (refs, arrays and union members), since an edit writes those back too. Views and method bodies,
 * which no client writes, don't.
 */
class UnknownFieldKeepers(private val lexicons: LexiconSet, private val overrides: Overrides) {
    /** The records in the listed namespaces and the object defs they reach. */
    private val reached: Set<DefId> by lazy {
        val seen = mutableSetOf<DefId>()
        val queue =
            ArrayDeque(lexicons.defs.filter { it.type is LexType.Record && overrides.keepsUnknownByDefault(it.id.nsid) }.map { it.id })
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!seen.add(id)) continue
            lexicons[id]
                ?.refs()
                .orEmpty()
                .map { DefId.of(it, id.nsid) }
                .filter { lexicons[it] is LexType.Obj && overrides.keepsUnknownByDefault(it.nsid) }
                .forEach(queue::addLast)
        }
        seen
    }

    /** Whether [id]'s type keeps unknown fields. */
    fun keeps(id: DefId): Boolean = overrides.forDef(id)?.keepUnknownFields ?: (id in reached)

    /** Whether [id] keeps them by the namespace default rather than by an override of its own. */
    fun byDefault(id: DefId): Boolean = overrides.forDef(id)?.keepUnknownFields == null && id in reached

    /** What [id] would do with no override of its own: an override saying the same changes nothing. */
    fun default(id: DefId): Boolean = id in reached
}
