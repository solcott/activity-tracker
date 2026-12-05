package io.github.solcott.activitytracker.data.activity

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * One field a save changed (data/outbox): the [path] of object keys to it, and its new [value], or null when the save removed it. An array
 * is one value, never merged element by element.
 */
@Serializable data class FieldChange(val path: List<String>, val value: JsonElement? = null)

/**
 * Merges a save into a record by field (data/outbox): a queued save carries only what the athlete changed ([diff] of what they loaded and
 * what they saved), and is applied to the record as the PDS holds it when sent ([apply]), so another device's changes to other fields, at
 * any depth, are kept, and the same field changed on two devices ends as the last one sent.
 */
object RecordMerge {
    /** What [mine] changed from [base], the record as the editor loaded it (null when there was none). */
    fun diff(base: JsonObject?, mine: JsonObject): List<FieldChange> = diff(emptyList(), base ?: JsonObject(emptyMap()), mine)

    private fun diff(path: List<String>, base: JsonObject, mine: JsonObject): List<FieldChange> =
        (base.keys + mine.keys).flatMap { key ->
            val was = base[key]
            val now = mine[key]
            when {
                was == now -> emptyList()
                was is JsonObject && now is JsonObject -> diff(path + key, was, now)
                else -> listOf(FieldChange(path + key, now))
            }
        }

    /** [current] with [changes] made, each field set or removed; a missing object on a change's path is made. */
    fun apply(current: JsonObject?, changes: List<FieldChange>): JsonObject =
        changes.fold(current ?: JsonObject(emptyMap())) { record, change -> record.with(change.path, change.value) }

    private fun JsonObject.with(path: List<String>, value: JsonElement?): JsonObject {
        val key = path.first()
        if (path.size == 1) return JsonObject(if (value == null) this - key else this + (key to value))
        val inner = (this[key] as? JsonObject ?: JsonObject(emptyMap())).with(path.drop(1), value)
        return JsonObject(this + (key to inner))
    }
}
