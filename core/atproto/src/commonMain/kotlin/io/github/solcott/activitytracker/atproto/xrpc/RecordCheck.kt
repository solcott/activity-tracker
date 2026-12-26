package io.github.solcott.activitytracker.atproto.xrpc

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.lexicon.atproto.ApplyWrites
import io.github.solcott.activitytracker.lexicon.atproto.CreateRecord
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.validation.RecordViolation
import kotlinx.serialization.json.JsonElement

/**
 * Checks each record an [XrpcClient] writes, to a repo or a space, against its lexicon before a byte is sent (data/record-validation). The
 * app's check refuses a collection it doesn't declare as written.
 */
interface RecordCheck {
    /** Tells one version of these rules from another: a record refused under other rules may pass under these (data/outbox). */
    val rules: String

    /** Why [record] can't be written to [collection]; null when it can. */
    fun check(collection: String, record: JsonElement): RecordViolation?

    /** Whether a PDS can resolve [collection]'s lexicon, so a repo write of it may leave `validate` out for the PDS to check. */
    fun pdsValidates(collection: String): Boolean
}

/** A write [RecordCheck] refused: nothing was sent. Its [error] tells it apart from a refusal by the server. */
class InvalidRecordException(val violation: RecordViolation) :
    XrpcException(status = BAD_REQUEST, error = LOCAL_INVALID_RECORD, message = violation.toString()) {
    companion object {
        /** [error] of a write refused before sending. */
        const val LOCAL_INVALID_RECORD = "LocalInvalidRecord"

        private const val BAD_REQUEST = 400
    }
}

/**
 * [input] as it may be sent: each record a repo or space write carries checked, throwing [InvalidRecordException] on the first that fails,
 * and the write's `validate` set. A repo write leaves it out when the PDS can resolve every collection it writes, and sends `false`
 * otherwise; a space write always sends `false`, since a space resolves no lexicons. Any other input passes unchanged.
 */
internal fun <I> RecordCheck.gate(input: I, log: Logger): I {
    fun refuse(collection: String, record: JsonElement) {
        val violation = check(collection, record) ?: return
        // The collection, path and rule only: never the value, which may be anything the athlete wrote.
        log.w { "Refused a write before sending: $violation" }
        throw InvalidRecordException(violation)
    }
    fun validate(collections: List<String>): Boolean? = if (collections.all(::pdsValidates)) null else false

    val gated: Any? =
        when (input) {
            is PutRecord.Input -> {
                refuse(input.collection, input.record)
                input.copy(validate = validate(listOf(input.collection)))
            }
            is CreateRecord.Input -> {
                refuse(input.collection, input.record)
                input.copy(validate = validate(listOf(input.collection)))
            }
            is ApplyWrites.Input -> {
                val written = input.writes.filter { it.value != null }
                written.forEach { refuse(it.collection, checkNotNull(it.value)) }
                input.copy(validate = validate(written.map { it.collection }))
            }
            is Space.PutRecord.Input -> {
                refuse(input.collection, input.record)
                input.copy(validate = false)
            }
            else -> input
        }
    @Suppress("UNCHECKED_CAST") // Each branch returns a copy of the input's own type.
    return gated as I
}
