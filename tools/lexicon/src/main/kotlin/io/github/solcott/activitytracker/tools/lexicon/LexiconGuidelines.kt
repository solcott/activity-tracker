package io.github.solcott.activitytracker.tools.lexicon

/**
 * The atproto lexicon guidelines a file can be checked against (dev/lexicon-mirror), over the namespaces [overrides] owns, so never a
 * vendored lexicon: every union is open, so a later version or another app can add a member, and every image blob has an `alt` text beside
 * it, unless its field override says it is `decorative` (an avatar, a cover) with the reason.
 */
class LexiconGuidelines(private val lexicons: LexiconSet, private val overrides: Overrides) {
    private val findings = sortedSetOf<String>()
    private val decorative = mutableSetOf<String>()

    /** Every departure as `<def>.<field>: …`, and every stale exemption; empty when the lexicons follow the guidelines. */
    fun run(): List<String> {
        lexicons.defs.filter { overrides.owns(it.id.nsid) }.forEach { check(it.id, "", it.type) }
        for ((id, entry) in overrides.defOverrides.filterKeys { overrides.owns(it.nsid) }) {
            entry.fields
                .filter { (field, override) -> override.decorative && "$id.$field" !in decorative }
                .forEach { (field, _) -> findings += "$id.$field: stale override: decorative names no image without alt" }
        }
        return findings.toList()
    }

    private fun check(id: DefId, path: String, type: LexType?) {
        when (type) {
            is LexType.Record -> check(id, path, type.record)
            is LexType.Array -> check(id, "$path[]", type.items)
            is LexType.Query -> {
                check(id, "params", type.parameters)
                check(id, "output", type.output?.schema)
            }
            is LexType.Procedure -> {
                check(id, "params", type.parameters)
                check(id, "input", type.input?.schema)
                check(id, "output", type.output?.schema)
            }
            is LexType.Obj ->
                type.properties.forEach { (name, field) ->
                    val at = if (path.isEmpty()) name else "$path.$name"
                    if (holdsImage(field) && type.properties["alt"] !is LexType.Str) checkAlt(id, at)
                    check(id, at, field)
                }
            is LexType.Union ->
                if (type.closed)
                    findings += "${named(id, path)}: a closed union, which no later version or other app can add to; leave it open"
            else -> Unit
        }
    }

    private fun checkAlt(id: DefId, path: String) {
        if (overrides.forField(id, path)?.decorative == true) {
            decorative += "$id.$path"
        } else {
            findings += "$id.$path: an image with no alt text beside it; add an alt field, or declare it decorative with the reason"
        }
    }

    private fun named(id: DefId, path: String) = if (path.isEmpty()) "$id" else "$id.$path"

    /** Whether [type] is a blob, or a list of blobs, that takes an image: by its `accept`, or by having none. */
    private fun holdsImage(type: LexType): Boolean =
        when (type) {
            is LexType.Array -> holdsImage(type.items)
            is LexType.Blob -> type.accept?.any { it.startsWith("image/") || it == "*/*" } ?: true
            else -> false
        }
}
