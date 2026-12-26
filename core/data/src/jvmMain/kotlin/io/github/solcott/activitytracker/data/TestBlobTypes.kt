package io.github.solcott.activitytracker.data

import io.ktor.http.content.OutgoingContent

/**
 * The MIME type a PDS stores an `uploadBlob` [body] under, and so the only one a record may name it by: what its first bytes say, as the
 * real PDS works out with `file-type`, else the type it was sent as. A GPX track is therefore `application/xml`, never
 * `application/gpx+xml` (data/record-validation).
 */
fun storedBlobType(body: OutgoingContent, unknown: String = "application/octet-stream"): String {
    val bytes = (body as? OutgoingContent.ByteArrayContent)?.bytes() ?: ByteArray(0)
    return SIGNATURES.firstOrNull { (start, _) -> bytes.startsWith(start) }?.second
        ?: body.contentType?.withoutParameters()?.toString()
        ?: unknown
}

private fun ByteArray.startsWith(start: ByteArray) = size >= start.size && start.indices.all { this[it] == start[it] }

private fun bytesOf(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

private val SIGNATURES =
    listOf(
        "<?xml ".encodeToByteArray() to "application/xml",
        bytesOf(0x1f, 0x8b, 0x08) to "application/gzip",
        bytesOf(0xff, 0xd8, 0xff) to "image/jpeg",
        bytesOf(0x89, 0x50, 0x4e, 0x47) to "image/png",
    )
