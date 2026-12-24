package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.index.deleteClubThreads
import io.github.solcott.activitytracker.appview.index.dropClubDiscussion
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Replies in club discussions in the Inbox (graph/inbox-updates): only to those who may read the discussion. */
class InboxClubTest : ClubDiscussionFixture() {
    private val t1 = threadUri(alice, "3t1")

    private suspend fun HttpClient.inbox(viewer: String): List<NotificationItem> {
        val items =
            decode(query(Nsid.NOTIFICATION_LIST_NOTIFICATIONS, "", viewer).bodyAsText(), ListNotifications.Output.serializer()).items
        val count = decode(query(Nsid.NOTIFICATION_GET_UNREAD_COUNT, "", viewer).bodyAsText(), GetUnreadCount.Output.serializer())
        assertEquals(items.size, count.count)
        return items
    }

    private fun answer(author: String, rkey: String, to: String, minutesIn: Int, extra: String = "") {
        val ref = """{"uri":"at://$to/${Nsid.FEED_COMMENT}/3c1","cid":"bafy3c1"}"""
        threadComment(author, rkey, t1, minutesIn, ""","reply":{"root":$ref,"parent":$ref}$extra""")
    }

    private fun discussionWithAReply() {
        riders()
        thread(alice, "3t1")
        threadComment(bob, "3c1", t1, minutesIn = 1)
        answer(DAVE, "3c2", to = bob, minutesIn = 2)
    }

    private fun rows() = transaction(db) { InboxItems.selectAll().count() }

    @Test
    fun aDirectReplyIsListedNamingTheDiscussionAndItsClub() = testApplication {
        discussionWithAReply()
        application { appView(config, db, verifier, clock = clock) }
        val item = client.inbox(bob).single()
        assertEquals("reply", item.reason)
        assertEquals(DAVE, item.comment!!.author.did.value)
        val on = assertIs<NotificationSubject.Discussion>(item.subject)
        assertEquals(listOf(t1, CLUB, "Lone Peak Riders", "Thread 3t1"), listOf(on.uri.value, on.club.value, on.clubName, on.title))
        assertEquals(emptyList(), client.inbox(alice), "the club's own count covers comments on a discussion they started")
    }

    @Test
    fun aClubUnderAnothersReservedNameIsNamedByItsHandle() = testApplication {
        discussionWithAReply()
        application { appView(config, db, verifier, clock = clock) }
        IdentityOperations(db).reserve("Lone Peak Riders", emptyList(), emptyList(), notes = null, by = Did(alice))
        val on = assertIs<NotificationSubject.Discussion>(client.inbox(bob).single().subject)
        assertEquals(transaction(db) { Clubs.select(Clubs.handle).where { Clubs.did eq CLUB }.single()[Clubs.handle] }, on.clubName)
    }

    @Test
    fun aMentionInAClubIsNotListedYet() = testApplication {
        riders()
        thread(alice, "3t1")
        val facets =
            ""","facets":[{"index":{"byteStart":0,"byteEnd":3},"features":[{"${'$'}type":"app.bsky.richtext.facet#mention","did":"$DAVE"}]}]"""
        threadComment(bob, "3c1", t1, minutesIn = 1, extra = facets)
        application { appView(config, db, verifier, clock = clock) }
        assertEquals(emptyList(), client.inbox(DAVE))
    }

    @Test
    fun leavingTheClubTakesItOut() = testApplication {
        discussionWithAReply()
        application { appView(config, db, verifier, clock = clock) }
        assertEquals(1, client.inbox(bob).size)
        transaction(db) { ClubMembers.deleteWhere { (memberDid eq bob) and (clubDid eq CLUB) } }
        assertEquals(emptyList(), client.inbox(bob))
    }

    @Test
    fun aThreadAndItsSpaceTakeTheirRows() {
        discussionWithAReply()
        assertEquals(1, rows())
        transaction(db) { deleteClubThreads(listOf(t1)) }
        assertEquals(0, rows())
        thread(alice, "3t1")
        threadComment(bob, "3c1", t1, minutesIn = 1)
        answer(DAVE, "3c2", to = bob, minutesIn = 2)
        assertEquals(1, rows())
        transaction(db) { dropClubDiscussion(discussion) }
        assertEquals(0, rows())
    }
}
