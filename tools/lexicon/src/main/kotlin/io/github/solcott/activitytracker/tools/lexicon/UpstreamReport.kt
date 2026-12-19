package io.github.solcott.activitytracker.tools.lexicon

/**
 * What the weekly watch found (dev/upstream-tracking). Every item has a stable [Item.key], so a run can tell what is new since the last
 * report it posted. Rendered as the issue's Markdown by [markdown].
 */
data class UpstreamReport(
    /** Vendored files that differ from the same file upstream at their pin: always first. */
    val mismatches: List<Item> = emptyList(),
    val changed: List<Item> = emptyList(),
    val added: List<Item> = emptyList(),
    val pullRequests: List<Item> = emptyList(),
    val releases: List<Item> = emptyList(),
    val guides: List<Item> = emptyList(),
    /** Sources that couldn't be checked, with the reason. */
    val unchecked: List<Item> = emptyList(),
) {
    /** One line of the report: [text] is Markdown, [key] identifies the finding across runs. */
    data class Item(val key: String, val text: String)

    /** Whether there is anything to report. A source that couldn't be checked is reported but isn't by itself a change. */
    val isEmpty: Boolean
        get() = (sections - ("Sources that couldn't be checked" to unchecked)).all { (_, items) -> items.isEmpty() }

    val keys: Set<String>
        get() = sections.flatMap { (_, items) -> items.map { it.key } }.toSet()

    private val sections: List<Pair<String, List<Item>>>
        get() =
            listOf(
                "Vendored copies that don't match their pin" to mismatches,
                "Changed upstream lexicons" to changed,
                "New upstream lexicons, not used here" to added,
                "Open pull requests" to pullRequests,
                "New service releases" to releases,
                "Changed guides" to guides,
                "Sources that couldn't be checked" to unchecked,
            )

    operator fun plus(other: UpstreamReport) =
        UpstreamReport(
            mismatches + other.mismatches,
            changed + other.changed,
            added + other.added,
            pullRequests + other.pullRequests,
            releases + other.releases,
            guides + other.guides,
            unchecked + other.unchecked,
        )

    /** The issue body: one heading per non-empty section, and each item's key in a comment the next run reads back. */
    fun markdown(): String = buildString {
        appendLine("# Upstream watch")
        appendLine()
        if (isEmpty && unchecked.isEmpty()) {
            appendLine("Every source is at its pin or reviewed.")
            return@buildString
        }
        appendLine("Take a change with `./gradlew updateUpstream -Psource=<id>` (the upstream-lexicon-bump skill), or record it as")
        appendLine("reviewed in `${UpstreamManifest.PATH}`.")
        for ((title, items) in sections) {
            if (items.isEmpty()) continue
            appendLine()
            appendLine("## $title")
            appendLine()
            items.forEach { appendLine("- ${it.text} <!-- $KEY${it.key} -->") }
        }
    }

    companion object {
        private const val KEY = "key:"

        /** The keys a previous [markdown] holds, to tell what is new in a later run. */
        fun keysIn(markdown: String): Set<String> =
            Regex("<!-- " + Regex.escape(KEY) + "(.+?) -->").findAll(markdown).map { it.groupValues[1] }.toSet()
    }
}
