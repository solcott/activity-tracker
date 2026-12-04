@file:Suppress("TooManyFunctions") // Threads, pins and writer revisions: each written, deleted and listed, kept together for review.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubDiscussionWriters
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubPins
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.Likes
import io.github.solcott.activitytracker.appview.utcDate
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubPinRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbed
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.graphemeCount
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of club discussions (clubs/club-discussions) from a club's discussion space: threads from members' copies, pins from the club's
// own. Comments and likes there go through the Indexer (`Indexer.discussionWrite`), into the shared tables with the space as their origin.

/** Threads one author may have accepted in one club in a UTC day. */
internal const val CLUB_THREADS_PER_DAY = 10

/**
 * [author]'s thread [rkey] in their copy of [space], a club's discussion space. A new one is stored only when its title isn't blank and its
 * title and text are within the lexicon's limits, [author] has a row in the club's members (a membership or a confirmation), and they have
 * fewer than [CLUB_THREADS_PER_DAY] accepted in the club that UTC day; anything else is dropped. A rewrite keeps its first indexing time
 * and isn't checked again for membership or the limit, so a member who left keeps their threads; one that breaks the limits deletes it, so
 * an edit can't keep stale text listed. Throws for a record that doesn't decode.
 */
@Suppress("ReturnCount", "LongParameterList") // Each reason a thread is dropped; the record with where it came from.
internal fun JdbcTransaction.upsertClubThread(space: SpaceUri, author: Did, rkey: String, cid: String, record: JsonObject, now: Long) {
    val thread = AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), record)
    val club = space.authority.value
    val uri = AtUri.of(author, Nsid.CLUB_THREAD, rkey).value
    val stored =
        ClubThreads.select(ClubThreads.clubDid, ClubThreads.indexedAt, ClubThreads.dayUtc).where { ClubThreads.uri eq uri }.firstOrNull()
    // A thread stays in the club it was accepted in: the same rkey in another club's space would skip the checks below.
    if (stored != null && stored[ClubThreads.clubDid] != club) return
    if (!withinLimits(thread)) {
        if (stored != null) deleteClubThreads(listOf(uri))
        return
    }
    if (
        stored == null &&
            (!hasMemberRow(club, author.value) || threadsOn(club, author.value, utcDate(now).toString()) >= CLUB_THREADS_PER_DAY)
    ) {
        return
    }
    val indexedAt = stored?.get(ClubThreads.indexedAt) ?: now
    val photos = boundedPhotos(thread.images?.take(ClubThreadRecord.MAX_IMAGES))
    val embed = thread.embed
    ClubThreads.upsert {
        it[ClubThreads.uri] = uri
        it[ClubThreads.cid] = cid.take(CID_CHARS)
        it[clubDid] = club
        it[authorDid] = author.value
        it[ClubThreads.rkey] = rkey
        it[title] = thread.title
        it[text] = thread.text?.ifEmpty { null }
        it[facets] = thread.facets?.take(MAX_FACETS)?.ifEmpty { null }?.let { f -> AtJson.encodeToString(FACETS, f) }
        it[images] = photos?.let { p -> AtJson.encodeToString(IMAGES, p) }
        it[embedKind] = embed?.let(::embedKindOf)
        it[embedUri] = embedUriOf(embed)?.take(MAX_URI_LENGTH)
        it[createdAt] = minOf(thread.createdAt.toEpochMilliseconds(), indexedAt)
        it[ClubThreads.indexedAt] = indexedAt
        it[dayUtc] = stored?.get(ClubThreads.dayUtc) ?: utcDate(now).toString()
        it[origin] = space.value
    }
}

/** A title of 1 to 120 graphemes that isn't blank, and text of at most 3000 graphemes (empty is allowed), each within its byte length. */
private fun withinLimits(thread: ClubThreadRecord): Boolean {
    val title = thread.title
    val text = thread.text.orEmpty()
    return title.isNotBlank() &&
        title.encodeToByteArray().size <= ClubThreadRecord.MAX_TITLE_LENGTH &&
        graphemeCount(title) <= ClubThreadRecord.MAX_TITLE_GRAPHEMES &&
        text.encodeToByteArray().size <= ClubThreadRecord.MAX_TEXT_LENGTH &&
        graphemeCount(text) <= ClubThreadRecord.MAX_TEXT_GRAPHEMES
}

private fun embedKindOf(embed: ClubThreadEmbed): String =
    when (embed) {
        is ClubThreadEmbed.Activity -> EMBED_ACTIVITY
        is ClubThreadEmbed.Segment -> EMBED_SEGMENT
        is ClubThreadEmbed.DiveSite -> EMBED_DIVE_SITE
        is ClubThreadEmbed.Unknown -> EMBED_UNKNOWN
    }

private fun embedUriOf(embed: ClubThreadEmbed?): String? =
    when (embed) {
        is ClubThreadEmbed.Activity -> embed.subject.uri.value
        is ClubThreadEmbed.Segment -> embed.subject.uri.value
        is ClubThreadEmbed.DiveSite -> embed.subject.uri.value
        is ClubThreadEmbed.Unknown,
        null -> null
    }

/** Whether [member] has any row in [club]'s members: a membership, a confirmation, or both. */
private fun JdbcTransaction.hasMemberRow(club: String, member: String): Boolean =
    !ClubMembers.select(ClubMembers.memberDid).where { (ClubMembers.clubDid eq club) and (ClubMembers.memberDid eq member) }.empty()

/** How many threads [author] has accepted in [club] on the UTC [day]. */
private fun JdbcTransaction.threadsOn(club: String, author: String, day: String): Long =
    ClubThreads.selectAll()
        .where { (ClubThreads.authorDid eq author) and (ClubThreads.clubDid eq club) and (ClubThreads.dayUtc eq day) }
        .count()

/** Deleted threads, with the comments on them and the likes on them and on those comments, from the threads' own discussion spaces. */
internal fun JdbcTransaction.deleteClubThreads(uris: Collection<String>) {
    if (uris.isEmpty()) return
    val threads = ClubThreads.select(ClubThreads.uri, ClubThreads.origin).where { ClubThreads.uri inList uris }.toList()
    for (thread in threads) {
        val uri = thread[ClubThreads.uri]
        val origin = thread[ClubThreads.origin]
        val comments =
            Comments.select(Comments.uri).where { (Comments.subjectUri eq uri) and (Comments.origin eq origin) }.map { it[Comments.uri] }
        Likes.deleteWhere { ((subjectUri eq uri) or (subjectUri inList comments)) and (Likes.origin eq origin) }
        Comments.deleteWhere { (subjectUri eq uri) and (Comments.origin eq origin) }
    }
    ClubThreads.deleteWhere { ClubThreads.uri inList uris }
}

/** The rkeys of [author]'s threads indexed from [space]. */
internal fun JdbcTransaction.clubThreadRkeys(space: SpaceUri, author: Did): Set<String> =
    ClubThreads.select(ClubThreads.rkey)
        .where { (ClubThreads.origin eq space.value) and (ClubThreads.authorDid eq author.value) }
        .map { it[ClubThreads.rkey] }
        .toSet()

/** The rkeys of [writer]'s comments or likes ([collection]) indexed from [space], a club's discussion space. */
internal fun JdbcTransaction.writerRkeys(space: SpaceUri, writer: Did, collection: String): Set<String> {
    val (uri, author, origin) =
        if (collection == Nsid.FEED_COMMENT) Triple(Comments.uri, Comments.authorDid, Comments.origin)
        else Triple(Likes.uri, Likes.authorDid, Likes.origin)
    return uri.table.select(uri).where { (origin eq space.value) and (author eq writer.value) }.mapNotNull { AtUri(it[uri]).rkey }.toSet()
}

/** The club's pin [rkey] in its own copy of its discussion space. Throws for a record that doesn't decode. */
internal fun JdbcTransaction.upsertClubPin(club: Did, rkey: String, record: JsonObject, now: Long) {
    val pin = AtJson.decodeFromJsonElement(ClubPinRecord.serializer(), record)
    require(pin.subject.uri.collection == Nsid.CLUB_THREAD) { "pin of ${pin.subject.uri}" }
    val uri = AtUri.of(club, Nsid.CLUB_PIN, rkey).value
    val stored = ClubPins.select(ClubPins.indexedAt).where { ClubPins.uri eq uri }.firstOrNull()?.get(ClubPins.indexedAt)
    ClubPins.upsert {
        it[ClubPins.uri] = uri
        it[clubDid] = club.value
        it[subjectUri] = pin.subject.uri.value.take(MAX_URI_LENGTH)
        it[kind] = ClubPinKind.of(pin.kind)
        // A rewrite (say, a pin made an announcement) counts from now, so it's the subject's latest.
        it[indexedAt] = if (stored == null) now else maxOf(now, stored)
    }
}

internal fun JdbcTransaction.deleteClubPin(club: Did, rkey: String) {
    ClubPins.deleteWhere { ClubPins.uri eq AtUri.of(club, Nsid.CLUB_PIN, rkey).value }
}

internal fun JdbcTransaction.clubPinRkeys(club: Did): Set<String> =
    ClubPins.select(ClubPins.uri).where { ClubPins.clubDid eq club.value }.mapNotNull { AtUri(it[ClubPins.uri]).rkey }.toSet()

/** The writer revision [writer]'s records in [club]'s discussion space were last read at, or null. */
internal fun JdbcTransaction.discussionWriterRev(club: Did, writer: Did): String? =
    ClubDiscussionWriters.select(ClubDiscussionWriters.rev)
        .where { (ClubDiscussionWriters.clubDid eq club.value) and (ClubDiscussionWriters.writerDid eq writer.value) }
        .singleOrNull()
        ?.get(ClubDiscussionWriters.rev)

/** Records that [writer]'s records in [club]'s discussion space were read at [rev], or forgets it when null. */
internal fun JdbcTransaction.setDiscussionWriterRev(club: Did, writer: Did, rev: String?) {
    if (rev == null) {
        ClubDiscussionWriters.deleteWhere { (clubDid eq club.value) and (writerDid eq writer.value) }
        return
    }
    ClubDiscussionWriters.upsert {
        it[clubDid] = club.value
        it[writerDid] = writer.value
        it[ClubDiscussionWriters.rev] = rev.take(REV_CHARS)
    }
}

/** Everything indexed from [space], a club's discussion space: threads, pins, the comments and likes there, and its writers' state. */
internal fun JdbcTransaction.dropClubDiscussion(space: SpaceUri) {
    val club = space.authority.value
    Likes.deleteWhere { origin eq space.value }
    Comments.deleteWhere { origin eq space.value }
    ClubThreads.deleteWhere { clubDid eq club }
    ClubPins.deleteWhere { clubDid eq club }
    ClubDiscussionWriters.deleteWhere { clubDid eq club }
    Clubs.update({ Clubs.did eq club }) { it[discussionWritersCursor] = null }
}

/** Every discussion row naming [did] as a club or a thread's author, when its account goes. */
internal fun JdbcTransaction.deleteClubDiscussionRowsOf(did: Did) {
    deleteClubThreads(
        ClubThreads.select(ClubThreads.uri)
            .where { (ClubThreads.authorDid eq did.value) or (ClubThreads.clubDid eq did.value) }
            .map { it[ClubThreads.uri] },
    )
    ClubPins.deleteWhere { clubDid eq did.value }
    ClubDiscussionWriters.deleteWhere { (clubDid eq did.value) or (writerDid eq did.value) }
}

internal const val EMBED_ACTIVITY = "activity"
internal const val EMBED_SEGMENT = "segment"
internal const val EMBED_DIVE_SITE = "diveSite"
internal const val EMBED_UNKNOWN = "unknown"

internal val FACETS = ListSerializer(RichTextFacet.serializer())
internal val IMAGES = ListSerializer(ActivityMedia.Image.serializer())

private const val MAX_FACETS = 100
private const val CID_CHARS = 255
private const val REV_CHARS = 32
