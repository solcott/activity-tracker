package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.lexicon.RecordSchemas
import io.github.solcott.activitytracker.lexicon.validation.RecordViolation
import kotlinx.serialization.json.JsonObject
import org.slf4j.LoggerFactory

/**
 * Checks each record against its lexicon before the indexer keeps it (data/record-validation): what fails is counted by collection and rule
 * kind ([counted]) and logged by URI, path and rule, never its contents, and in [Mode.SKIP] it isn't indexed.
 */
class RecordValidation(val mode: Mode = Mode.SKIP, private val counted: (collection: String, rule: String) -> Unit = { _, _ -> }) {
    /** What the indexer does with a record its lexicon refuses (`APPVIEW_INVALID_RECORDS`). */
    enum class Mode {
        /** Not indexed: a create is dropped, an update deletes the earlier version. */
        SKIP,

        /** Indexed as before, only counted and logged: the rollback, and how a deploy first measures what `SKIP` would drop. */
        INDEX;

        companion object {
            /** `skip` (the default) or `index`; anything else fails startup rather than guessing. */
            fun of(value: String?): Mode =
                when (value?.trim()?.lowercase()) {
                    null,
                    "",
                    "skip" -> SKIP
                    "index" -> INDEX
                    else -> error("APPVIEW_INVALID_RECORDS must be skip or index, not $value")
                }
        }
    }

    private val log = LoggerFactory.getLogger(RecordValidation::class.java)

    /** Whether [record], at [uri] in [collection], may be indexed: true when it's valid, or when [mode] indexes invalid ones too. */
    fun admits(collection: String, uri: String, record: JsonObject): Boolean {
        val violation = violation(collection, record) ?: return true
        counted(collection, violation.rule.kind)
        log.debug("Invalid record {} at {}: {}", uri, violation.path, violation.rule)
        return mode == Mode.INDEX
    }

    private fun violation(collection: String, record: JsonObject): RecordViolation? = RecordSchemas.schemas.validate(collection, record)
}
