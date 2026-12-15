package io.github.solcott.activitytracker.traildatasets

import java.text.BreakIterator

/** The checks a mapping's `status` ([DatasetStatus]) and `siteClosures` ([SiteClosures]) blocks share. */
internal object DatasetChecks {
    private val DID = Regex("^did:[a-z]+:[A-Za-z0-9._:%-]{1,2000}$")

    /** Whether [source], trimmed, is at most [DatasetStatus.MAX_SOURCE_GRAPHEMES] graphemes. */
    fun sourceFits(source: String): Boolean = graphemes(source.trim()) <= DatasetStatus.MAX_SOURCE_GRAPHEMES

    /** Whether [minutes] is a polling interval a block may set. */
    fun intervalFits(minutes: Int): Boolean = minutes in DatasetStatus.MIN_INTERVAL_MINUTES..DatasetStatus.MAX_INTERVAL_MINUTES

    /** Whether [org] is a DID. */
    fun isDid(org: String): Boolean = DID.matches(org)

    fun graphemes(text: String): Int {
        val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
        var count = 0
        while (breaks.next() != BreakIterator.DONE) count++
        return count
    }
}

/**
 * A status field's table from its values to [OfficialState]s: values match ignoring case and surrounding spaces; a value it doesn't list,
 * and a blank, are [OfficialState.UNKNOWN].
 */
internal class StateTable(values: Map<String, String>) {
    private val table = values.entries.associate { normalized(it.key) to it.value }

    fun stateOf(value: String?): String = value?.let { table[normalized(it)] } ?: OfficialState.UNKNOWN

    private fun normalized(value: String): String = value.trim().lowercase()
}
