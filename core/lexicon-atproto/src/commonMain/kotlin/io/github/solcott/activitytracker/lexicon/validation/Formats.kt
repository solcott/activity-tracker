package io.github.solcott.activitytracker.lexicon.validation

import io.github.solcott.activitytracker.lexicon.Tid
import kotlin.time.Instant

/** The atproto string formats' syntax (atproto.com/specs/lexicon#string-formats), as the reference validators check it. */
internal object Formats {
    private const val DID_MAX = 2048
    private const val HANDLE_MAX = 253
    private const val NSID_MAX = 317
    private const val URI_MAX = 8192
    private const val SPACE_PREFIX = "at:space/"

    /** An at-uri's or a space ref's parts after its prefix, at most: authority, collection or type, record key. */
    private const val PARTS = 3

    private val did = Regex("^did:[a-z]+:[a-zA-Z0-9._:%-]*[a-zA-Z0-9._-]$")
    private val handle = Regex("^([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?$")
    private val nsid =
        Regex(
            "^[a-zA-Z]([a-zA-Z0-9-]{0,62}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,62}[a-zA-Z0-9])?)+(\\.[a-zA-Z]([a-zA-Z0-9]{0,62})?)$",
        )
    private val recordKey = Regex("^[a-zA-Z0-9_~.:-]{1,512}$")
    private val cid = Regex("^[a-zA-Z0-9+=]{8,256}$")
    private val datetime =
        Regex("^[0-9]{4}-[01][0-9]-[0-3][0-9]T[0-2][0-9]:[0-6][0-9]:[0-6][0-9](\\.[0-9]{1,20})?(Z|([+-][0-2][0-9]:[0-5][0-9]))$")
    private val uri = Regex("^[a-zA-Z][a-zA-Z0-9.+-]*:\\S+$")
    private val language = Regex("^(i|[a-z]{2,3})(-[a-zA-Z0-9]+)*$")
    private val fragment = Regex("^#/[a-zA-Z0-9._~:@!$&')(*+,;=%/-]*$")

    fun isValid(format: StringFormat, value: String): Boolean =
        when (format) {
            StringFormat.AtIdentifier -> isDid(value) || isHandle(value)
            StringFormat.AtUri -> isAtUri(value)
            StringFormat.Cid -> cid.matches(value)
            StringFormat.Datetime -> isDatetime(value)
            StringFormat.Did -> isDid(value)
            StringFormat.Handle -> isHandle(value)
            StringFormat.Language -> language.matches(value)
            StringFormat.Nsid -> value.length <= NSID_MAX && nsid.matches(value)
            StringFormat.RecordKey -> value != "." && value != ".." && recordKey.matches(value)
            StringFormat.SpaceRef -> isSpaceRef(value)
            StringFormat.Tid -> Tid.isValid(value)
            StringFormat.Uri -> value.length <= URI_MAX && uri.matches(value)
        }

    private fun isDid(value: String) = value.length <= DID_MAX && did.matches(value)

    private fun isHandle(value: String) = value.length <= HANDLE_MAX && handle.matches(value)

    /** `at://authority[/collection[/rkey]][#fragment]`, the authority a DID or handle, the collection an NSID. */
    @Suppress("ReturnCount") // One reason to refuse per part.
    private fun isAtUri(value: String): Boolean {
        if (value.length > URI_MAX || !value.startsWith("at://")) return false
        val hash = value.indexOf('#')
        if (hash >= 0 && !fragment.matches(value.substring(hash))) return false
        val parts = (if (hash >= 0) value.substring(0, hash) else value).removePrefix("at://").split('/')
        if (parts.size > PARTS) return false
        if (!isDid(parts[0]) && !isHandle(parts[0])) return false
        if (parts.size >= 2 && !nsid.matches(parts[1])) return false
        return parts.size < PARTS || isValid(StringFormat.RecordKey, parts[2])
    }

    /** `at:space/{did}/{nsid}/{record-key}`. */
    private fun isSpaceRef(value: String): Boolean {
        val parts = value.removePrefix(SPACE_PREFIX).split('/')
        return value.startsWith(SPACE_PREFIX) &&
            parts.size == PARTS &&
            isDid(parts[0]) &&
            nsid.matches(parts[1]) &&
            isValid(StringFormat.RecordKey, parts[2])
    }

    /** RFC 3339 with a `T`, seconds and a zone, which `-00:00` can't be, and a real date and time. */
    private fun isDatetime(value: String): Boolean =
        datetime.matches(value) && !value.endsWith("-00:00") && Instant.parseOrNull(value) != null
}
