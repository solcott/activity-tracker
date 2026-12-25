package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.WrittenText
import io.github.solcott.activitytracker.appview.api.mentionedIn
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxSeen
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.time.Duration.Companion.days
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert

// Whom each comment is for (graph/inbox-updates), written with it from its record alone, and how far an athlete has read them; the other
// texts that mention someone are in `TextInboxIndex.kt`. Nothing here decides who may read one or which reason holds: `api/Inbox.kt` does,
// on every read, so a follow
// accepted later, a policy changed or a reply indexed before its parent needs nothing rewritten.

/** Why a comment is for an account, as its record says it: at least one is true. */
internal data class InboxReasons(val mentions: Boolean, val replies: Boolean, val own: Boolean)

/** A comment as [inboxReasons] reads it. */
internal class HeldComment(val author: String, val subject: String, val parent: String?, val text: String, val facets: String?)

/**
 * The accounts [comment] is for, and why: those its text mentions, whose comment it answers, and whose activity or post it is on. Never its
 * writer, nor anyone by a stored address that isn't an AT-URI, so one bad row can't stop the backfill. A club discussion's author isn't
 * told of each comment on it, since the club's own unread count does that.
 */
internal fun inboxReasons(comment: HeldComment): Map<String, InboxReasons> {
    val mentioned = mentionedIn(WrittenText(comment.author, comment.text, comment.facets)).toSet()
    val answered = comment.parent?.let(AtUri::parseOrNull)?.authority
    val owner =
        AtUri.parseOrNull(comment.subject)?.takeIf { it.collection == Nsid.FEED_ACTIVITY || it.collection == Nsid.FEED_POST }?.authority
    return (mentioned + listOfNotNull(answered, owner))
        .filter { it != comment.author && it.startsWith("did:") && it.length <= InboxItems.did.width }
        .associateWith { InboxReasons(mentions = it in mentioned, replies = it == answered, own = it == owner) }
}

/**
 * A comment's place in an Inbox: when it was first [heldAt], or when it was [writtenAt] if that is more than [LATE_AFTER] earlier, so an
 * account's older comments arriving together aren't listed as new. A writer's clock can only move it back.
 */
internal fun inboxPlace(writtenAt: Long, heldAt: Long): Long = if (writtenAt < heldAt - LATE_AFTER) writtenAt else heldAt

private val LATE_AFTER = 7.days.inWholeMilliseconds

private val InboxComment = listOf(Comments.authorDid, Comments.subjectUri, Comments.parentUri, Comments.text, Comments.facets)

/**
 * Replaces the rows of the comment [uri] with those its stored row gives now. An account it was already for keeps its place, however the
 * comment was dated since.
 */
internal fun JdbcTransaction.indexInboxItems(uri: String) {
    val row =
        Comments.select(InboxComment + Comments.origin + Comments.createdAt + Comments.indexedAt).where { Comments.uri eq uri }.single()
    val places = inboxPlaces(uri)
    val reasons =
        inboxReasons(
            HeldComment(
                row[Comments.authorDid],
                row[Comments.subjectUri],
                row[Comments.parentUri],
                row[Comments.text],
                row[Comments.facets],
            ),
        )
    val place = inboxPlace(writtenAt = row[Comments.createdAt], heldAt = row[Comments.indexedAt])
    val onThread = AtUri.parseOrNull(row[Comments.subjectUri])?.collection == Nsid.CLUB_THREAD
    val club = if (onThread) row[Comments.origin].takeIf { it.startsWith(SpaceUri.PREFIX) }?.let { SpaceUri(it).authority.value } else null
    if (places.isNotEmpty()) InboxItems.deleteWhere { InboxItems.uri eq uri }
    InboxItems.batchInsert(reasons.entries) { (did, why) ->
        this[InboxItems.did] = did
        this[InboxItems.uri] = uri
        this[InboxItems.writerDid] = row[Comments.authorDid]
        this[InboxItems.clubDid] = club
        this[InboxItems.sortAt] = places[did] ?: place
        this[InboxItems.mentions] = why.mentions
        this[InboxItems.replies] = why.replies
        this[InboxItems.own] = why.own
    }
}

/** Deletes the posts [rows] picks and the Inbox rows their texts left. */
internal fun JdbcTransaction.deletePosts(rows: Op<Boolean>) = deleteWithInboxRows(Posts.uri, rows)

/** Deletes the comments [rows] picks and the Inbox rows they left: every place that deletes comments goes through it. */
internal fun JdbcTransaction.deleteComments(rows: Op<Boolean>) = deleteWithInboxRows(Comments.uri, rows)

/** Deletes the texts [rows] picks of the table [uri] is the address in, and first the Inbox rows they left. */
internal fun JdbcTransaction.deleteWithInboxRows(uri: Column<String>, rows: Op<Boolean>) {
    InboxItems.deleteWhere { InboxItems.uri inSubQuery uri.table.select(uri).where { rows } }
    uri.table.deleteWhere { rows }
}

/** How far [author] has read their Inbox, from their `self` space. */
internal fun JdbcTransaction.upsertInboxSeen(record: SeenRecord, author: Did, uri: AtUri) {
    require(uri.rkey == SeenRecord.RKEY) { "inbox seen under another rkey" }
    InboxSeen.upsert {
        it[did] = author.value
        it[seenAt] = record.seenAt.toEpochMilliseconds()
        it[updatedAt] = record.updatedAt.toEpochMilliseconds()
    }
}
