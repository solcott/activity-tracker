package io.github.solcott.activitytracker.data.di

import io.github.solcott.activitytracker.atproto.xrpc.RecordCheck
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.RecordSchemas
import io.github.solcott.activitytracker.lexicon.validation.RecordViolation
import io.github.solcott.activitytracker.lexicon.validation.Rule
import kotlinx.serialization.json.JsonElement

/**
 * The app's [RecordCheck] (data/record-validation): a collection outside [Nsid.writtenCollections] is refused, so a new write path fails
 * until its collection is declared, and every other record is checked against the lexicons under `lexicons/`. It runs in every build.
 */
object LexiconRecordCheck : RecordCheck {
    private val written = Nsid.writtenCollections.toSet()

    /** Changes with any lexicon and with the collections the app writes. */
    override val rules: String by lazy {
        "${RecordSchemas.schemas.fingerprint}-${written.sorted().joinToString().hashCode().toHexString()}"
    }

    override fun check(collection: String, record: JsonElement): RecordViolation? =
        if (collection !in written) {
            RecordViolation(collection, path = "", rule = Rule.UnknownCollection)
        } else {
            RecordSchemas.schemas.validate(collection, record)
        }

    /** Our lexicons aren't published for a PDS to resolve yet; every other collection we write is. */
    override fun pdsValidates(collection: String): Boolean = !collection.startsWith("${Nsid.NAMESPACE}.")
}
