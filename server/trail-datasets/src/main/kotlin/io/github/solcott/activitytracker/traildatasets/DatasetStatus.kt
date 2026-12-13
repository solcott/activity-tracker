package io.github.solcott.activitytracker.traildatasets

import java.text.BreakIterator
import kotlinx.serialization.Serializable

/**
 * A mapped dataset's live status field (segments/official-trail-status), its mapping's `status` block: the [field] each feature's status is
 * in, who sets it ([source], such as "Draper City"), the table from the field's values to [OfficialState]s, and how often the AppView reads
 * it. Values match ignoring case and surrounding spaces; a value the table doesn't list, and a blank, are [OfficialState.UNKNOWN].
 */
@Serializable
data class DatasetStatus(
    val field: String,
    /** Who sets it, at most [MAX_SOURCE_GRAPHEMES] graphemes, shown as "Closed by <source>". */
    val source: String,
    /** Field value to an [OfficialState] value. */
    val values: Map<String, String>,
    /** Minutes between polls, [MIN_INTERVAL_MINUTES] to [MAX_INTERVAL_MINUTES]. */
    val intervalMinutes: Int,
    /**
     * The organization account that sets it (clubs/organization-accounts), a DID, served beside the status while that organization's domain
     * verifies; null names none.
     */
    val org: String? = null,
) {
    private val table: Map<String, String> by lazy { values.entries.associate { normalized(it.key) to it.value } }

    /** The state [value], a feature's field as published, stands for. */
    fun stateOf(value: String?): String = value?.let { table[normalized(it)] } ?: OfficialState.UNKNOWN

    /** The first thing wrong with this block; null when it's usable. */
    @Suppress("ReturnCount") // One check per rule of the block.
    fun problem(): String? {
        if (field.isBlank()) return "status has a blank field"
        if (source.isBlank()) return "status has no source"
        if (graphemes(source.trim()) > MAX_SOURCE_GRAPHEMES) return "status source longer than $MAX_SOURCE_GRAPHEMES graphemes"
        if (values.isEmpty()) return "status has no values"
        values.values
            .firstOrNull { it !in OfficialState.all }
            ?.let {
                return "status maps to $it, which isn't one of ${OfficialState.all.joinToString()}"
            }
        if (intervalMinutes !in MIN_INTERVAL_MINUTES..MAX_INTERVAL_MINUTES)
            return "status interval of $intervalMinutes minutes is outside $MIN_INTERVAL_MINUTES to $MAX_INTERVAL_MINUTES"
        if (org != null && !DID.matches(org)) return "status org $org isn't a DID"
        return null
    }

    companion object {
        const val MAX_SOURCE_GRAPHEMES = 100
        const val MIN_INTERVAL_MINUTES = 5
        const val MAX_INTERVAL_MINUTES = 24 * 60
        private val DID = Regex("^did:[a-z]+:[A-Za-z0-9._:%-]{1,2000}$")

        private fun normalized(value: String): String = value.trim().lowercase()

        private fun graphemes(text: String): Int {
            val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
            var count = 0
            while (breaks.next() != BreakIterator.DONE) count++
            return count
        }
    }
}

/** A feature's official state as its dataset says it (segments/official-trail-status). */
object OfficialState {
    const val OPEN = "open"
    const val CLOSED = "closed"

    /** Neither said nor implied, such as Draper's "Not City Maintained": never shown as open or closed. */
    const val UNKNOWN = "unknown"

    /**
     * A water spot's agency says to take care, such as for toxic algae (sites/water-spots): only a site closure layer of spots maps to it.
     */
    const val ADVISORY = "advisory"

    val all = listOf(OPEN, CLOSED, UNKNOWN)

    /** The states a site closure layer's values may map to ([ADVISORY] only for water spots'). */
    val sites = all + ADVISORY
}

/** The licences a mapped dataset may have: public domain, or attribution only (segments/trail-datasets). */
val ALLOWED_DATASET_LICENSES = setOf("CC0-1.0", "PDDL-1.0", "public-domain", "CC-BY-4.0", "ODC-By-1.0")
