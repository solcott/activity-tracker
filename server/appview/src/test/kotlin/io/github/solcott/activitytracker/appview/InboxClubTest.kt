package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.index.deleteClubRowsOf
import io.github.solcott.activitytracker.appview.index.deleteClubThreads
import io.github.solcott.activitytracker.appview.index.dropClubDiscussion
import io.github.solcott.activitytracker.appview.index.ensureClub
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Replies in club discussions in the Inbox (graph/inbox-updates): only to those who may read the discussion. */
class InboxClubTest : ClubMentionFixture() {
    private val t1 = threadUri(alice, "3t1")

    private val everything = ClientFeatures.supported.joinToString(",")

    /** [viewer]'s Inbox to an app with [features], whose count says the same. */
    private suspend fun HttpClient.inbox(viewer: String, features: String? = everything): List<NotificationItem> {
        val items = decode(ask(Nsid.NOTIFICATION_LIST_NOTIFICATIONS, viewer, features), ListNotifications.Output.serializer()).items
        assertEquals(
            items.size,
            decode(ask(Nsid.NOTIFICATION_GET_UNREAD_COUNT, viewer, features), GetUnreadCount.Output.serializer()).count,
        )
        return items
    }

    private suspend fun HttpClient.ask(nsid: String, viewer: String, features: String?): String =
        get("/xrpc/$nsid") {
                header(HttpHeaders.Authorization, "Bearer ${keys.getValue(viewer).serviceJwt(viewer, service, nsid)}")
                features?.let { header(ClientFeatures.HEADER, it) }
            }
            .bodyAsText()

    /** Each item as its writer's last letters, its reason, and what it is on: `alice mention Thread 3t1`. */
    private fun List<NotificationItem>.told() = map {
        val writer = (it.comment?.author ?: it.text!!.author).did.value.substringAfterLast(':')
        val on = it.subject
        val where =
            when (on) {
                is NotificationSubject.Discussion -> on.title
                is NotificationSubject.Club -> on.clubName
                else -> on.toString()
            }
        "$writer ${it.reason} $where"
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
    fun aLikedThreadIsListedWhileSheReadsTheClub() = testApplication {
        riders()
        thread(alice, "3t1")
        runBlocking {
            val like =
                """{"${'$'}type":"${Nsid.FEED_LIKE}","subject":{"uri":"$t1","cid":"bafythread"},"createdAt":"2026-10-14T08:00:00Z"}"""
            indexer.discussionWrite(discussion, Did(bob), Nsid.FEED_LIKE, "3l1", "bafy3l1", json(like))
        }
        application { appView(config, db, verifier, clock = clock) }
        suspend fun listed() =
            decode(client.ask(Nsid.NOTIFICATION_LIST_NOTIFICATIONS, alice, everything), ListNotifications.Output.serializer()).items
        val item = listed().single()
        assertEquals("like" to listOf(bob), item.reason to item.people!!.accounts.map { it.did.value })
        val on = assertIs<NotificationSubject.Discussion>(item.subject)
        assertEquals(listOf("Lone Peak Riders", "Thread 3t1"), listOf(on.clubName, on.title))
        transaction(db) { ClubMembers.deleteWhere { (memberDid eq alice) and (clubDid eq CLUB) } }
        assertEquals(emptyList(), listed())
        assertEquals(1, rows())
        transaction(db) { deleteClubThreads(listOf(t1)) }
        assertEquals(0, rows())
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

    // ---------------------------------------------------------------- Mentions

    /** [riders], where dave and carol admit only mutuals, of which nobody is one. */
    private fun clubmates() {
        riders()
        listOf(carol, DAVE).forEach { admits(it, MentionPolicy.MUTUALS) }
    }

    private fun places(uri: String) =
        transaction(db) {
            InboxItems.selectAll()
                .where { InboxItems.uri eq uri }
                .associate { it[InboxItems.did].substringAfterLast(':') to (it[InboxItems.sortAt] - now) / 60_000 }
        }

    private val aboutUri = "at://$CLUB/${Nsid.CLUB_PROFILE}/self"

    private fun ran(block: suspend HttpClient.() -> Unit) = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        client.block()
    }

    @Test
    fun aClubmatesMentionIsListedInAThreadAndInACommentOnOne() = ran {
        clubmates()
        names(alice, "3t1", "@dave can you lead?", DAVE)
        commentNames(bob, "3c1", t1, DAVE, minutesIn = 1)
        val items = inbox(DAVE)
        assertEquals(listOf("bob mention Thread 3t1", "alice mention Thread 3t1"), items.told())
        assertEquals("@dave can you lead?", items[1].text?.text)
        assertEquals(listOf("dave"), items[1].text?.facets.people())
        assertEquals("Lone Peak Riders", assertIs<NotificationSubject.Discussion>(items[1].subject).clubName)
        assertEquals(emptyList(), inbox(alice), "a comment on her thread is the club's to count")
    }

    @Test
    fun leavingTakesAMentionOutAndRejoiningPutsItBackInItsPlace() = ran {
        clubmates()
        names(alice, "3t1", "@dave can you lead?", DAVE)
        commentNames(bob, "3c1", t1, DAVE, minutesIn = 1)
        leaves(DAVE)
        assertEquals(emptyList(), inbox(DAVE))
        joins(DAVE)
        assertEquals(2, inbox(DAVE).size)
        leaves(alice)
        assertEquals(listOf("bob mention Thread 3t1"), inbox(DAVE).told(), "the writer left")
        joins(alice, "owner")
        bans(DAVE)
        assertEquals(emptyList(), inbox(DAVE))
        bans(DAVE, banned = false)
        assertEquals(listOf(1L), places("at://$bob/${Nsid.FEED_COMMENT}/3c1").values.toList())
        assertEquals(2, inbox(DAVE).size)
    }

    @Test
    fun aMentionReachesNobodyWhoCantReadIt() = ran {
        clubmates()
        admits(carol, MentionPolicy.PUBLIC)
        names(alice, "3t1", "@carol and @dave", carol, DAVE)
        assertEquals(emptyList(), inbox(carol), "not in the club, though she admits everyone")
        assertEquals(1, inbox(DAVE).size)
        block(DAVE, alice)
        assertEquals(emptyList(), inbox(DAVE))
        unblock(DAVE, alice)
        mute(DAVE, alice)
        assertEquals(emptyList(), inbox(DAVE))
    }

    @Test
    fun aThreadTheClubTookDownLeavesIt() = ran {
        clubmates()
        names(alice, "3t1", "@dave can you lead?", DAVE)
        assertEquals(1, inbox(DAVE).size)
        clubLabel(discussion, "3l1", inSpace(discussion, alice, Nsid.CLUB_THREAD, "3t1"), "!takedown")
        assertEquals(emptyList(), inbox(DAVE))
    }

    @Test
    fun aThreadsRowsFollowItsText() {
        clubmates()
        names(alice, "3t1", "@dave can you lead?", DAVE)
        assertEquals(mapOf("dave" to 0L), places(t1))
        names(alice, "3t1", "@dave or @bob, can you?", DAVE, bob, minutesIn = 5)
        assertEquals(mapOf("dave" to 0L, "bob" to 5L), places(t1), "a rewrite moves nobody")
        names(alice, "3t1", "@bob can you?", bob, minutesIn = 6)
        assertEquals(mapOf("bob" to 5L), places(t1))
        transaction(db) { deleteClubThreads(listOf(t1)) }
        assertEquals(emptyMap(), places(t1))
        names(alice, "3t1", "@bob can you?", bob)
        transaction(db) { dropClubDiscussion(discussion) }
        assertEquals(0, rows())
    }

    // ---------------------------------------------------------------- A club's description

    @Test
    fun aClubsMentionIsTheClubs() = ran {
        clubmates()
        describes("@dave leads, with @alice", DAVE, alice)
        val item = inbox(DAVE).single()
        assertEquals("mention", item.reason)
        assertNull(item.comment)
        val text = assertNotNull(item.text)
        assertEquals(listOf(CLUB, "Lone Peak Riders", "club.clubs.test"), text.author.run { listOf(did.value, displayName, handle.value) })
        assertEquals(listOf("dave", "alice"), text.facets.people())
        assertEquals(CLUB, assertIs<NotificationSubject.Club>(item.subject).club.value)
        assertEquals(1, inbox(alice).size, "whoever wrote it, the club did")
        leaves(DAVE)
        assertEquals(emptyList(), inbox(DAVE))
        admits(DAVE, MentionPolicy.PUBLIC)
        val outside = inbox(DAVE).single()
        assertEquals(listOf("dave"), outside.text?.facets.people(), "alice isn't told to be in it, as on the club's page")
        assertEquals("@dave leads, with @alice", outside.text?.text)
        admits(alice, MentionPolicy.PUBLIC)
        assertEquals(listOf("dave", "alice"), inbox(DAVE).single().text?.facets.people(), "being named says nothing of who admits everyone")
        mute(DAVE, CLUB)
        assertEquals(emptyList(), inbox(DAVE))
    }

    @Test
    fun aFollowOfTheClubsAccountAdmitsNothing() = ran {
        clubmates()
        admits(carol, MentionPolicy.FOLLOWERS)
        follow(CLUB, carol)
        describes("@carol rides with us", carol)
        assertEquals(mapOf("carol" to 0L), places(aboutUri))
        assertEquals(listOf(NotificationReason.FOLLOW), inbox(carol).map { it.reason }, "the follow itself, and no mention")
    }

    @Test
    fun aDescriptionIsListedWhileItsPageOpens() = ran {
        clubmates()
        admits(carol, MentionPolicy.PUBLIC)
        describes("@carol rides with us", carol)
        assertEquals(1, inbox(carol).size)
        transaction(db) { upsertClubRecord(meta, POLICY, "self", policy(false), now) }
        assertEquals(emptyList(), inbox(carol), "Private now")
        joins(carol)
        assertEquals(1, inbox(carol).size)
        block(carol, CLUB)
        assertEquals(emptyList(), inbox(carol))
    }

    @Test
    fun aDescriptionsRowsKeepTheirPlacesThroughEverySave() {
        clubmates()
        fun saves(text: String, vararg named: String, minutesIn: Int) = describes(text, *named, minutesIn = minutesIn)
        about("Rides")
        saves("@dave leads", DAVE, minutesIn = 1)
        assertEquals(mapOf("dave" to 1L), places(aboutUri))
        clubProfile("Now @dave leads", DAVE, minutesIn = 2)
        assertEquals(mapOf("dave" to 1L), places(aboutUri), "half a save, whose rest may never come")
        about("Now @dave leads", minutesIn = 3)
        assertEquals(mapOf("dave" to 1L), places(aboutUri))
        clubProfile("Now @dave leads", DAVE, minutesIn = 4, sport = "run")
        about("Now @dave leads", name = "Lone Peak", minutesIn = 4)
        assertEquals(mapOf("dave" to 1L), places(aboutUri), "its sports and its name")
        saves("@dave and @bob lead", DAVE, bob, minutesIn = 5)
        assertEquals(mapOf("dave" to 1L, "bob" to 5L), places(aboutUri))
        about("@dave, @bob and @carol", minutesIn = 6)
        clubProfile("@dave, @bob and @carol", DAVE, bob, carol, minutesIn = 7)
        assertEquals(mapOf("dave" to 1L, "bob" to 5L, "carol" to 7L), places(aboutUri), "the other order")
        saves("@bob leads", bob, minutesIn = 8)
        assertEquals(mapOf("bob" to 5L), places(aboutUri))
        saves("Rides", minutesIn = 9)
        assertEquals(emptyMap(), places(aboutUri))
    }

    @Test
    fun aClubFirstHeldNowPlacesItsMentionsWhereItsProfileSays() {
        val old = "2025-01-01T00:00:00Z"
        val oldAt = (Instant.parse(old).toEpochMilliseconds() - now) / 60_000
        for ((club, aboutFirst) in listOf("did:plc:first" to true, "did:plc:second" to false)) {
            transaction(db) { ensureClub(Did(club), now) }
            if (aboutFirst) about("@dave leads", club = club)
            clubProfile("@dave leads", DAVE, club = club, createdAt = old)
            if (!aboutFirst) about("@dave leads", club = club)
            assertEquals(mapOf("dave" to oldAt), places("at://$club/${Nsid.CLUB_PROFILE}/self"), "about first: $aboutFirst")
        }
    }

    @Test
    fun theClubsAccountTakesItsRows() {
        clubmates()
        describes("@dave leads", DAVE)
        assertEquals(1, rows())
        transaction(db) { deleteClubRowsOf(Did(CLUB), now) }
        assertEquals(0, rows())
    }

    // ---------------------------------------------------------------- Apps from before

    @Test
    fun anAppIsToldOnlyOfWhatItCanShow() = ran {
        clubmates()
        describes("@dave leads", DAVE)
        names(alice, "3t1", "@dave can you lead?", DAVE, minutesIn = 1)
        commentNames(bob, "3c1", t1, DAVE, minutesIn = 2)
        assertEquals(listOf("bob mention Thread 3t1"), inbox(DAVE, features = null).told())
        assertEquals(listOf("bob mention Thread 3t1"), inbox(DAVE, features = ClientFeatures.TEXT_MENTIONS).told())
        assertEquals(listOf("bob mention Thread 3t1"), inbox(DAVE, features = ClientFeatures.CLUB_MENTIONS).told())
        assertEquals(
            listOf("bob mention Thread 3t1", "alice mention Thread 3t1", "club mention Lone Peak Riders"),
            inbox(DAVE).told(),
        )
    }

    /** The Inbox lists a club's text exactly when its page shows the mention, through every change to who may. */
    @Test
    fun whatIsListedIsWhatItsPageLinks() = ran {
        clubmates()
        names(alice, "3t1", "@dave can you lead?", DAVE)
        describes("@dave leads", DAVE)
        suspend fun agrees(after: String) {
            val thread = query(Nsid.CLUB_GET_THREAD, "uri=${t1.encodeURLParameter()}", DAVE)
            val onThread =
                thread.status == HttpStatusCode.OK &&
                    decode(thread.bodyAsText(), GetThread.Output.serializer()).thread.facets.people() == listOf("dave")
            val club = query(Nsid.CLUB_GET_CLUB, "club=$CLUB", DAVE)
            val onClub =
                club.status == HttpStatusCode.OK &&
                    decode(club.bodyAsText(), GetClub.Output.serializer()).club.descriptionFacets.people() == listOf("dave")
            val listed = inbox(DAVE).map { it.subject is NotificationSubject.Club }
            assertEquals(listOf(onThread, onClub), listOf(false in listed, true in listed), after)
        }
        agrees("at first")
        leaves(DAVE)
        agrees("dave left")
        admits(DAVE, MentionPolicy.PUBLIC)
        agrees("admitting everyone")
        joins(DAVE)
        agrees("back")
        admits(DAVE, MentionPolicy.MUTUALS)
        leaves(alice)
        agrees("alice left")
        joins(alice, "owner")
        block(DAVE, alice)
        agrees("alice blocked")
        unblock(DAVE, alice)
        about("Other words, @dave")
        agrees("another app's description")
        block(DAVE, CLUB)
        agrees("the club blocked")
    }
}
