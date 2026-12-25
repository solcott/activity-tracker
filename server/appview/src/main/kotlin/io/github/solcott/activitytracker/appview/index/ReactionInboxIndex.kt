@file:Suppress("TooManyFunctions") // One writer and one delete for each kind of row.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ActivityInvitePairs
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.FollowApprovals
import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.InboxDeed
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.Likes
import io.github.solcott.activitytracker.appview.db.Reposts
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select

// Whom each like, repost, follow, approval and accepted invite is for (graph/inbox-reactions), written with it from its record alone. As
// for texts (`InboxIndex.kt`), nothing here decides who may know of one, nor groups them: `api/InboxDeeds.kt` does, on every read.
// `InboxReactionsBackfill` writes the same rows in SQL for what was indexed before them: change the two together.

/** The kinds of thing an athlete is told others liked. */
private val LIKEABLE = setOf(Nsid.FEED_ACTIVITY, Nsid.FEED_POST, Nsid.FEED_COMMENT, Nsid.CLUB_THREAD)

/** Writes the Inbox row of [author]'s like at [uri] of [subject], for whoever's it is. */
internal fun JdbcTransaction.indexLikeForInbox(uri: AtUri, author: Did, subject: AtUri, createdAt: Long, now: Long) =
    indexReaction(InboxDeed.LIKE, uri, author, subject.takeIf { it.collection in LIKEABLE }, inboxPlace(createdAt, now))

/** Writes the Inbox row of [author]'s repost at [uri] of [post], for the post's author. */
internal fun JdbcTransaction.indexRepostForInbox(uri: AtUri, author: Did, post: AtUri, createdAt: Long, now: Long) =
    indexReaction(InboxDeed.REPOST, uri, author, post, inboxPlace(createdAt, now))

/** One like's or repost's row, which keeps its place while the record names the same [subject]; none without one. */
private fun JdbcTransaction.indexReaction(deed: InboxDeed, uri: AtUri, author: Did, subject: AtUri?, place: Long) {
    val held = InboxItems.select(InboxItems.subjectUri).where { InboxItems.uri eq uri.value }.map { it[InboxItems.subjectUri] }
    if (subject != null && held == listOf(subject.value)) return
    if (held.isNotEmpty()) InboxItems.deleteWhere { InboxItems.uri eq uri.value }
    if (subject != null) putDeed(deed, uri.value, forWhom = subject.authority, by = author.value, place, subject.value)
}

/** [deed]'s row at [key], unless [forWhom] did it themselves, isn't an account, or has it already: then it keeps its first place. */
@Suppress("LongParameterList") // A row's columns.
private fun JdbcTransaction.putDeed(deed: InboxDeed, key: String, forWhom: String, by: String, place: Long, subject: String? = null) {
    val account = forWhom.startsWith("did:") && forWhom.length <= InboxItems.did.width
    if (forWhom == by || !account || key.length > InboxItems.uri.width) return
    InboxItems.insertIgnore {
        it[did] = forWhom
        it[uri] = key
        it[textKind] = deed.token
        it[writerDid] = by
        it[subjectUri] = subject
        it[sortAt] = place
    }
}

/** Deletes the likes [rows] picks and the Inbox rows they left: every place that deletes likes goes through it. */
internal fun JdbcTransaction.deleteLikes(rows: Op<Boolean>) = deleteWithInboxRows(Likes.uri, rows)

/** Deletes the reposts [rows] picks and the Inbox rows they left. */
internal fun JdbcTransaction.deleteReposts(rows: Op<Boolean>) = deleteWithInboxRows(Reposts.uri, rows)

/** The key of [follower]'s follow among someone's Inbox rows: the account's and not the record's, so there is one for each pair. */
internal fun followKey(follower: String): String = "at://$follower/${Nsid.GRAPH_FOLLOW}"

/** The key of an approval by [approver], one for each pair as a follow's is ([followKey]). */
internal fun approvalKey(approver: String): String = "at://$approver/${Nsid.GRAPH_FOLLOW_APPROVAL}"

/**
 * Writes the Inbox row of [author]'s follow of [subject]. It stays when the follow's record goes, listing nothing, so one taken back and
 * made again is found at its first place and can't be used to get attention twice; it goes with either account.
 */
internal fun JdbcTransaction.indexFollowForInbox(author: Did, subject: Did, createdAt: Long, now: Long) =
    putDeed(InboxDeed.FOLLOW, followKey(author.value), forWhom = subject.value, by = author.value, inboxPlace(createdAt, now))

/**
 * Writes the Inbox row of [author]'s approval at [uri], which isn't stored yet, of [subject]'s follow; kept when the record goes, as a
 * follow's is. Only one that answers a request tells anyone: turning approval on first approves everyone who follows already, then changes
 * the profile, so an approval that comes before the policy has no row. One held already is a replay, which may come after the policy.
 */
internal fun JdbcTransaction.indexApprovalForInbox(author: Did, uri: AtUri, subject: Did, createdAt: Long, now: Long) {
    val replayed = !FollowApprovals.select(FollowApprovals.uri).where { FollowApprovals.uri eq uri.value }.empty()
    val approves =
        !Actors.select(Actors.did).where { (Actors.did eq author.value) and (Actors.followPolicy eq FollowPolicy.APPROVE) }.empty()
    if (replayed || !approves) return
    putDeed(InboxDeed.APPROVAL, approvalKey(author.value), forWhom = subject.value, by = author.value, inboxPlace(createdAt, now))
}

/** Drops the rows of the follows and approvals [author] made, before their account's rows go. */
internal fun JdbcTransaction.dropFollowsFromInboxes(author: Did) {
    InboxItems.deleteWhere { uri inList listOf(followKey(author.value), approvalKey(author.value)) }
}

/** Writes the inviter's Inbox row of an invite pair: [invitee] joined [original], by the invite's address, naming nothing of the copy. */
internal fun JdbcTransaction.indexJoinForInbox(invite: AtUri, invitee: String, original: String, postedAt: Long, now: Long) =
    putDeed(InboxDeed.JOIN, invite.value, forWhom = invite.authority, by = invitee, inboxPlace(postedAt, now), original)

/** Deletes the invite pairs [rows] picks and the Inbox rows they left: every place that deletes pairs goes through it. */
internal fun JdbcTransaction.deleteInvitePairs(rows: Op<Boolean>) {
    val invites =
        ActivityInvitePairs.select(ActivityInvitePairs.inviterDid, ActivityInvitePairs.inviteRkey)
            .where { rows }
            .map { AtUri.of(Did(it[ActivityInvitePairs.inviterDid]), Nsid.FEED_ACTIVITY_INVITE, it[ActivityInvitePairs.inviteRkey]).value }
    invites.chunked(IN_LIST_CHUNK).forEach { chunk -> InboxItems.deleteWhere { uri inList chunk } }
    ActivityInvitePairs.deleteWhere { rows }
}
