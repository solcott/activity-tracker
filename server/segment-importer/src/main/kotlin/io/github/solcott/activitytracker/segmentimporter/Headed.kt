package io.github.solcott.activitytracker.segmentimporter

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** A headed file read: its [header] line and its [entries]. */
internal data class Headed<H, E>(val header: H, val entries: Sequence<E>)

/**
 * The header and the entries of a file [lines] holds, a header line then one entry a line, blank lines skipped. Entries are decoded as
 * they're taken, so a caller checks the header first. Throws [IllegalArgumentException] for an empty file, naming its [kind].
 */
internal fun <H, E> readHeaded(
    lines: Sequence<String>,
    kind: String,
    json: Json,
    header: KSerializer<H>,
    entry: KSerializer<E>,
): Headed<H, E> {
    val iterator = lines.filter { it.isNotBlank() }.iterator()
    require(iterator.hasNext()) { "an empty $kind file" }
    return Headed(json.decodeFromString(header, iterator.next()), iterator.asSequence().map { json.decodeFromString(entry, it) })
}
