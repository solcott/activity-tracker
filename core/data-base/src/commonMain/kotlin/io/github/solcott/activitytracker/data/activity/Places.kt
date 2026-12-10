@file:Suppress("TooManyFunctions") // One read, write, delete and list per place, and the rules choosing it.

package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SpacesSupport
import io.github.solcott.activitytracker.data.di.SpacesUnsupportedException
import io.github.solcott.activitytracker.data.readPages
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.narrower
import io.github.solcott.activitytracker.lexicon.atproto.ApplyWrites
import io.github.solcott.activitytracker.lexicon.atproto.DeleteRecord
import io.github.solcott.activitytracker.lexicon.atproto.GetRecord
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.github.solcott.activitytracker.lexicon.atproto.RepoErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.atproto.SyncGetBlob
import io.github.solcott.uistate.pageOf
import kotlinx.serialization.json.JsonObject

// Where the signed-in athlete's activities and streams are stored: an activity's visibility is its place. Public records are in the repo;
// the others in the athlete's tier space for that visibility. Visibility moves are direct calls, not outbox writes, so a failure shows.

/** The tier space for [visibility], or null for the repo. An unknown value is treated as Only me. */
fun SessionClients.placeOf(visibility: String): SpaceUri? = Visibility.known(visibility).takeIf { it != Visibility.PUBLIC }?.let(tiers::uri)

/** The athlete's `self` space, which only they and the AppView read: their one-record settings and other private records. */
val SessionClients.selfSpace: SpaceUri
    get() = tiers.uri(AthleteSpace.SELF)

/** The athlete's own repo record [collection]/[rkey] as stored now, with its CID; null when it isn't there. */
suspend fun SessionClients.readOwnRepoRecord(collection: String, rkey: String): GetRecord.Output? =
    try {
        pds.query(GetRecord.method, GetRecord.Params(did.value, collection, rkey))
    } catch (e: XrpcException) {
        if (e.error != RepoErrors.RECORD_NOT_FOUND) throw e
        null
    }

/**
 * Where the signed-in athlete's like on an activity at [visibility] goes, or their comment written for that audience ([commentAudience]):
 * the repo for public, else their interactions space, which only they and the AppView read. It stays where it was written when the
 * activity's visibility later changes.
 */
fun SessionClients.interactionPlaceOf(visibility: String): SpaceUri? = placeOf(visibility)?.let { tiers.uri(AthleteSpace.INTERACTIONS) }

/**
 * Who a comment on an activity at [visibility] is written for: that visibility, or for a reply to [replyTo] the narrower of it and
 * [replyTo]'s audience, so a reply never reaches viewers its parent was hidden from. The comment is placed by it ([interactionPlaceOf]).
 */
fun commentAudience(visibility: String, replyTo: CommentView?): String =
    Visibility.known(visibility).let { if (replyTo == null) it else Visibility.narrower(it, Visibility.known(replyTo.audience)) }

/**
 * Refuses a non-public [visibility] for a session that can't write to spaces, as the PDS would, so nothing is published wider. With a
 * [collection], also one whose grant doesn't cover that collection ([SessionClients.canWriteToSpaces]), so nothing is queued that the PDS
 * would refuse and leave at the head of the outbox. On a PDS without Spaces the refusal is [SpacesUnsupportedException], since signing in
 * again can't help.
 */
fun SessionClients.requireSpacesFor(visibility: String, collection: String? = null) {
    val allowed = if (collection == null) canUseSpaces else canWriteToSpaces(collection)
    if (placeOf(visibility) != null && !allowed) throw spacesRefused("Sign in again to choose who sees your activities")
}

/**
 * Refuses a write of [collection] to the athlete's interactions space for a session whose `space:` grant doesn't cover it, as the PDS
 * would, so nothing is queued that would sit at the head of the outbox.
 */
fun SessionClients.requireInteractionsFor(collection: String, scopeMessage: String = "Sign in again to block or mute accounts") {
    if (!canWriteToSpaces(collection)) throw spacesRefused(scopeMessage)
}

/**
 * [club]'s discussion space (clubs/club-discussions), key `self`: a thread, and a comment or like on one, goes into the athlete's own copy
 * of it, never their repo or `interactions` space.
 */
fun clubDiscussionSpace(club: Did): SpaceUri = SpaceUri.of(club, Nsid.SPACE_CLUB_DISCUSSION, CLUB_SPACE_KEY)

/**
 * Refuses a write of [collection] to a club's discussion space for a session whose `space:` grant doesn't cover it
 * ([SessionClients.canWriteToClubDiscussions]), before anything is queued or shown: sign in again, or no Spaces on the PDS.
 */
fun SessionClients.requireClubDiscussionsFor(collection: String) {
    if (!canWriteToClubDiscussions(collection)) throw spacesRefused("Sign in again to take part in club discussions")
}

/**
 * [club]'s events space (clubs/club-events), a `community.lexicon.calendar.collection` space, key `self`: the club's events, their details
 * and its labels in its own copy, and each member's RSVPs and RSVP details in their own copy of it.
 */
fun clubEventsSpace(club: Did): SpaceUri = SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, CLUB_SPACE_KEY)

/**
 * Refuses a write of [collection] to a club's events space for a session whose `space:` grant doesn't cover it
 * ([SessionClients.canWriteToClubEvents]), before anything is written: sign in again, or no Spaces on the PDS.
 */
fun SessionClients.requireClubEventsFor(collection: String) {
    if (!canWriteToClubEvents(collection)) throw spacesRefused("Sign in again to answer club events")
}

/** Why this session can't write to its spaces: no Spaces on its PDS, or else a grant from before the scope ([scopeMessage]). */
private fun SessionClients.spacesRefused(scopeMessage: String): Exception =
    if (spacesSupport.value == SpacesSupport.Unsupported) SpacesUnsupportedException() else scopeMissing(scopeMessage)

/** A write the session's `space:` grant doesn't cover, refused as the PDS would: sign in again ([message] says what for). */
fun scopeMissing(message: String): XrpcException = XrpcException(SCOPE_MISSING_STATUS, SpaceErrors.SCOPE_MISSING, message)

/**
 * Every place the athlete's activities may be stored that this session can read: the repo (null), then each tier space when it can use
 * spaces.
 */
fun SessionClients.activityPlaces(): List<SpaceUri?> =
    listOf(null) + if (canUseSpaces) (Visibility.all - Visibility.PUBLIC).mapNotNull(::placeOf) else emptyList()

/**
 * Whether one of the athlete's own activities is at [rkey], in any place this session can read ([activityPlaces]). A failed read throws.
 */
suspend fun SessionClients.ownActivityAt(rkey: String): Boolean = activityPlaces().any { readOwn(Nsid.FEED_ACTIVITY, rkey, it) != null }

/**
 * Sends [writes] to the athlete's repo with `applyWrites`, [ApplyWrites.MAX_WRITES] at a time, each batch through [each] (pacing, say) and
 * then reported to [sent] with its size. A failed batch throws; the batches before it stay written.
 */
suspend fun SessionClients.applyWrites(
    writes: List<ApplyWrites.Write>,
    each: suspend (suspend () -> Unit) -> Unit = { it() },
    sent: (Int) -> Unit = {},
) {
    for (batch in writes.chunked(ApplyWrites.MAX_WRITES)) {
        each { pds.procedure(ApplyWrites.method, ApplyWrites.Input(did, batch)) }
        sent(batch.size)
    }
}

/** The athlete's own [collection]/[rkey] at [place], as stored now; null when it isn't there. */
suspend fun SessionClients.readOwn(collection: String, rkey: String, place: SpaceUri?): JsonObject? =
    if (place == null) {
        readOwnRepoRecord(collection, rkey)?.value
    } else {
        when (val read = spaces.getRecord(place, did, collection, rkey)) {
            is SpaceRead.Found -> read.value.value
            SpaceRead.NotFound -> null
            SpaceRead.NoAccess -> throw XrpcException(SCOPE_MISSING_STATUS, SpaceErrors.NOT_AUTHORIZED, "Can't read $place")
        }
    }

/** The athlete's own blob [cid]'s bytes at [place] (null: the repo); null when the space doesn't have it. */
suspend fun SessionClients.ownBlob(cid: Cid, place: SpaceUri?): ByteArray? =
    if (place == null) {
        pds.queryBytes(SyncGetBlob.method, SyncGetBlob.Params(did, cid)).bytes
    } else {
        (spaces.getBlob(place, did, cid) as? SpaceRead.Found)?.value?.bytes
    }

/** Writes the athlete's [collection]/[rkey] at [place] now, creating the tier space if need be. */
suspend fun SessionClients.writeOwn(collection: String, rkey: String, record: JsonObject, place: SpaceUri?) {
    if (place == null) {
        pds.procedure(PutRecord.method, PutRecord.Input(repo = did, collection = collection, rkey = rkey, record = record))
    } else {
        tiers.ensure(place.skey)
        spaces.putRecord(place, collection, rkey, record)
    }
}

/** Deletes the athlete's [collection]/[rkey] at [place] now; one that isn't there is deleted already. */
suspend fun SessionClients.deleteOwn(collection: String, rkey: String, place: SpaceUri?) {
    if (place == null) {
        pds.procedure(DeleteRecord.method, DeleteRecord.Input(repo = did, collection = collection, rkey = rkey))
    } else {
        deleteFromSpace(place, collection, rkey)
    }
}

/** The athlete's own [collection] records at [place] (null: the repo), by rkey. A tier space that doesn't exist yet holds none. */
suspend fun SessionClients.listOwn(collection: String, place: SpaceUri?): Map<String, JsonObject> {
    if (place == null) {
        val records = readPages { cursor ->
            val page = pds.query(ListRecords.method, ListRecords.Params(did.value, collection, LIST_PAGE, cursor))
            pageOf(page.records, page.cursor)
        }
        return records.items.mapNotNull { r -> r.uri.rkey?.let { it to r.value } }.toMap()
    }
    // A tier space not made yet reads as not found ([io.github.solcott.activitytracker.atproto.space.SpaceClient]).
    return when (val read = spaces.listAllRecords(place, did, collection, LIST_PAGE)) {
        is SpaceRead.Found -> read.value.mapNotNull { r -> r.value?.let { r.rkey to it } }.toMap()
        SpaceRead.NotFound -> emptyMap()
        SpaceRead.NoAccess -> throw XrpcException(SCOPE_MISSING_STATUS, SpaceErrors.NOT_AUTHORIZED, "Can't read $place")
    }
}

private const val LIST_PAGE = 100
/** The key of every space a club makes itself: its discussion and events spaces. */
private const val CLUB_SPACE_KEY = "self"
private const val SCOPE_MISSING_STATUS = 403
