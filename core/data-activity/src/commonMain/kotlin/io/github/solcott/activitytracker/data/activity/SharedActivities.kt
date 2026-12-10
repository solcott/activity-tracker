package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyRecords
import kotlinx.datetime.TimeZone

/** One of the athlete's shared activities ([uri], another app's `space.for-my.activity`), as stored and as the import screen reads it. */
class SharedActivity(val uri: AtUri, val record: FormyActivityRecord, val read: FormyRead) {
    /** The rkey bringing it in saves our activity at: its own. */
    val rkey: String
        get() = checkNotNull(uri.rkey)

    /** [draft], made from this activity's read, with its record laid over it to bring it in at its rkey ([FormyDraft.overlay]). */
    fun ready(draft: ActivityDraft): ActivityDraft = FormyDraft.overlay(draft, record, rkey, fromFile = read.fallback == null)
}

/**
 * The athlete's own shared activity at [uri] (another app's record in their repo), read with its attached file, if any, to bring it in
 * (feed/formy-adoption): a file over [FormyDraft.MAX_FILE_BYTES] by its stated size isn't fetched. Throws when it's not theirs, gone, or no
 * longer a valid record.
 */
internal suspend fun SessionClients.readShared(
    uri: AtUri,
    reader: ActivityFileReader,
    zone: TimeZone = TimeZones.device(),
): SharedActivity {
    val rkey = uri.rkey
    require(uri.authority == did.value && uri.collection == Nsid.FORMY_ACTIVITY && rkey != null) { "Not your shared activity" }
    val stored = readOwnRepoRecord(Nsid.FORMY_ACTIVITY, rkey) ?: throw SharedActivityGoneException()
    val record = formyRecordOf(stored.value)?.let(FormyRecords::sanitize) ?: throw SharedActivityGoneException()
    val blob = FormyDraft.attachedFile(record)?.file
    val tooLarge = blob != null && blob.size > FormyDraft.MAX_FILE_BYTES
    val bytes = blob?.takeUnless { tooLarge }?.let { ownBlob(Cid(it.ref.link), place = null) }
    return SharedActivity(uri, record, FormyDraft.read(record, rkey, bytes, reader, tooLarge, zone))
}

/** The shared activity is no longer in the athlete's repo, or no longer a record this app can read. */
class SharedActivityGoneException : IllegalStateException("The shared activity is gone")
