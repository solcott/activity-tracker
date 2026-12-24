package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.atproto.hashedRkey
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.ktor.client.HttpClient
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.BeforeTest
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** What the Inbox tests share (graph/inbox-updates): five athletes, carol's public ride and alice's, and what each one's Inbox answers. */
open class InboxTestBase(protected val clock: MutableClock = MutableClock(START)) : MentionTestBase(clock) {
    protected val carolsRide = activityUri("3krun", carol)
    protected val alicesRide = activityUri("3kown", alice)

    @BeforeTest
    fun people() {
        listOf(alice, bob, carol, dave, erin).forEach { profile(it) }
        activity("3krun", did = carol, sport = "ride", extra = """"title":"Ridge loop",""")
        activity("3kown", did = alice)
    }

    /** [writer]'s comment, first held [minute] minutes in, which is also when it says it was written. */
    @Suppress("LongParameterList") // The record's fields.
    protected fun says(
        writer: String,
        rkey: String,
        on: String = carolsRide,
        minute: Int = 0,
        mentions: String? = null,
        audience: String? = null,
        root: AtUri? = null,
        parent: AtUri? = root,
    ): AtUri {
        clock.now = START + minute.minutes
        val text = if (mentions == null) "Nice one" else "@someone nice one"
        val facets = mentions?.let { listOf(facet(text, "@someone", person(it))) }
        return comment(rkey, text, facets, writer, on, audience, root, minute, parent)
    }

    /** [times] more comments held as [comment] is, each an Inbox row for whoever that one is for. */
    protected fun copies(comment: AtUri, times: Int) = runBlocking {
        db.tx {
            for ((table, uri) in listOf(Comments to Comments.uri, InboxItems to InboxItems.uri)) {
                val rows = table.selectAll().where { uri eq comment.value }.toList()
                table.batchInsert(rows.flatMap { row -> List(times) { row to "${comment.value}x$it" } }) { (row, address) ->
                    @Suppress("UNCHECKED_CAST") // A row's own value for its own column.
                    table.columns.forEach { this[it as Column<Any?>] = row[it] }
                    this[uri] = address
                }
            }
        }
    }

    protected fun mute(author: String, subject: String) =
        spaceWrite(
            space(AthleteSpace.INTERACTIONS, author),
            Nsid.GRAPH_MUTE,
            subject,
            """{"subject":"$subject","createdAt":"2026-10-21T09:00:00Z"}""",
        )

    protected fun unmute(author: String, subject: String) = runBlocking {
        indexer.spaceDelete(space(AthleteSpace.INTERACTIONS, author), Nsid.GRAPH_MUTE, subject)
    }

    protected fun hide(athlete: String, comment: AtUri) = runBlocking {
        commit(
            athlete,
            Nsid.FEED_COMMENT_HIDE,
            hashedRkey(comment),
            """{"subject":"${comment.value}","createdAt":"2026-10-14T11:00:00Z"}""",
        )
    }

    protected fun deleteComment(comment: AtUri) = commit(comment.authority, Nsid.FEED_COMMENT, comment.rkey!!, null)

    /** [did]'s post sharing a name they propose for a segment. */
    protected fun post(did: String): String {
        val segment = segmentUri("3ks", importer)
        segment("3ks", did = importer)
        runBlocking { db.tx { Segments.update({ Segments.uri eq segment }) { it[status] = SegmentStatus.ACTIVE } } }
        efforts(did, days = 5, segment) // Only a regular's proposal is listed.
        commit(did, Nsid.FEED_SEGMENT_NAME_PROPOSAL, "3kp", """{"segment":"$segment","name":"Wiggly","createdAt":"2026-10-14T08:00:00Z"}""")
        val proposal = "at://$did/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kp"
        commit(
            did,
            Nsid.FEED_POST,
            "3kp",
            """{"embed":{"${'$'}type":"${Nsid.FEED_POST}#proposal","proposal":"$proposal"},"createdAt":"2026-10-14T09:00:00Z"}""",
        )
        return "at://$did/${Nsid.FEED_POST}/3kp"
    }

    protected fun seen(athlete: String, at: Instant) =
        spaceWrite(self(athlete), Nsid.NOTIFICATION_SEEN, "self", """{"seenAt":"$at","updatedAt":"$at"}""")

    /** The rows written for [comment], as who each is for and its flags in order: mentions, replies, own. */
    protected fun candidates(comment: AtUri): Map<String, Triple<Boolean, Boolean, Boolean>> = runBlocking {
        db.tx {
            InboxItems.selectAll()
                .where { InboxItems.uri eq comment.value }
                .associate { it[InboxItems.did] to Triple(it[InboxItems.mentions], it[InboxItems.replies], it[InboxItems.own]) }
        }
    }

    protected fun ApplicationTestBuilder.start() = application { appView(config, db, verifier, clock = clock) }

    protected fun served(block: suspend HttpClient.() -> Unit) = testApplication {
        start()
        client.block()
    }

    protected suspend fun HttpClient.inbox(viewer: String, vararg query: Pair<String, String>): ListNotifications.Output =
        xrpcOk(ListNotifications.method, query.toMap(), viewer, ClientFeatures.TEXT_MENTIONS)

    protected suspend fun HttpClient.unread(viewer: String, vararg query: Pair<String, String>): GetUnreadCount.Output =
        xrpcOk(GetUnreadCount.method, query.toMap(), viewer, ClientFeatures.TEXT_MENTIONS)

    /** Each item as its writer's last letters, its reason and its rkey, or where its text is: `bob reply 3k1`. */
    protected fun List<NotificationItem>.told(): List<String> = map {
        val writer = (it.comment?.author ?: it.text!!.author).did.value.substringAfterLast(':')
        "$writer ${it.reason} ${it.comment?.uri?.rkey ?: it.subject.told()}"
    }

    /** Where a text is: its record's rkey, or whose bio it is. */
    private fun NotificationSubject.told(): String? =
        when (this) {
            is NotificationSubject.Activity -> uri.rkey
            is NotificationSubject.Post -> uri.rkey
            is NotificationSubject.Report -> uri.rkey
            is NotificationSubject.Profile -> "bio"
            else -> "?"
        }

    protected companion object {
        val START: Instant = Instant.parse("2026-10-15T10:00:00Z")

        val MENTION = Triple(true, false, false)
        val REPLY = Triple(false, true, false)
        val OWN = Triple(false, false, true)
    }
}
