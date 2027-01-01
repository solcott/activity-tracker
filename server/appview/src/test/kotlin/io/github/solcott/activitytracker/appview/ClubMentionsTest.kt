package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.Subject
import io.github.solcott.activitytracker.appview.api.commentViews
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.dropClubSpace
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.core.SqlLogger
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.core.statements.api.PreparedStatementApi
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Whom a club's threads, the comments on them and its description may name, and to whom (graph/mention-policy, clubs/club-page). */
class ClubMentionsTest : ClubMentionFixture() {
    private val hello = "@dave can you lead?"

    /** [riders] with dave, whom alice names and who admits only mutuals of which alice isn't one. */
    private fun clubmates() {
        riders()
        admits(DAVE, MentionPolicy.MUTUALS)
    }

    private fun served(block: suspend HttpClient.() -> Unit) = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        client.block()
    }

    private suspend fun HttpClient.thread(viewer: String, uri: String) =
        decode(query(Nsid.CLUB_GET_THREAD, "uri=${uri.encodeURLParameter()}", viewer).bodyAsText(), GetThread.Output.serializer()).thread

    private suspend fun HttpClient.threads(viewer: String) =
        decode(query(Nsid.CLUB_GET_THREADS, "club=$CLUB", viewer).bodyAsText(), GetThreads.Output.serializer()).threads

    private suspend fun HttpClient.comments(viewer: String, uri: String) =
        decode(query(Nsid.FEED_GET_COMMENTS, "uri=${uri.encodeURLParameter()}", viewer).bodyAsText(), GetComments.Output.serializer())
            .comments

    private suspend fun HttpClient.page(viewer: String?): ClubView =
        decode(query(Nsid.CLUB_GET_CLUB, "club=$CLUB", viewer).bodyAsText(), GetClub.Output.serializer()).club

    private suspend fun HttpClient.linked(viewer: String?) = page(viewer).descriptionFacets.people()

    // ---------------------------------------------------------------- Clubmates

    @Test
    fun clubmatesMayNameEachOtherInTheirClubAloneWhateverTheyChose() = served {
        clubmates()
        val uri = names(alice, "3t1", hello, DAVE)
        commentNames(alice, "3c1", uri, DAVE)
        post(alice, "3kride", day = 14)
        commit(
            alice,
            Nsid.FEED_COMMENT,
            "3kc",
            """{"subject":{"uri":"at://$alice/${Nsid.FEED_ACTIVITY}/3kride","cid":"bafy3kride"},""" +
                """"text":"$hello"${mentions(hello, DAVE)},""" +
                """"createdAt":"2026-10-14T08:00:00Z"}""",
        )
        for (reader in listOf(alice, bob, DAVE)) {
            assertEquals(listOf("dave"), thread(reader, uri).facets.people(), reader)
            assertEquals(listOf("dave"), comments(reader, uri).single().facets.people(), reader)
            assertNull(comments(reader, "at://$alice/${Nsid.FEED_ACTIVITY}/3kride").single().facets, "outside it the policy alone decides")
        }
    }

    @Test
    fun onceEitherLeavesOrIsBannedThePolicyDecidesAgain() = served {
        clubmates()
        admits(bob, MentionPolicy.PUBLIC)
        val text = "@dave and @bob"
        val uri = names(alice, "3t1", text, DAVE, bob)
        suspend fun links() = thread(bob, uri).facets.people()
        assertEquals(listOf("dave", "bob"), links())
        leaves(DAVE)
        assertEquals(listOf("bob"), links())
        joins(DAVE)
        assertEquals(listOf("dave", "bob"), links(), "back")
        bans(alice)
        assertEquals(listOf("bob"), links(), "a banned writer is no clubmate")
        bans(alice, banned = false)
        bans(DAVE)
        assertEquals(listOf("bob"), links())
    }

    @Test
    fun halfAMembershipIsNone() = served {
        clubmates()
        listOf(ERIN, FAY).forEach { admits(it, MentionPolicy.MUTUALS) }
        joins(ERIN, confirmed = false)
        transaction(db) { setConfirmation(Did(CLUB), Did(FAY), "3m1", present = true, now = now) }
        val text = "@erin and @fay"
        val uri = names(alice, "3t1", text, ERIN, FAY)
        assertNull(thread(alice, uri).facets, "a membership erin never confirmed, and fay's confirmation of none")
    }

    @Test
    fun aBlockRefusesItForEveryone() = served {
        clubmates()
        val uri = names(alice, "3t1", hello, DAVE)
        block(DAVE, alice)
        assertNull(thread(bob, uri).facets)
        unblock(DAVE, alice)
        assertEquals(listOf("dave"), thread(bob, uri).facets.people())
        block(DAVE, bob)
        assertNull(thread(bob, uri).facets, "a reader dave blocked isn't shown them")
        assertEquals(listOf("dave"), thread(alice, uri).facets.people())
    }

    // ---------------------------------------------------------------- Threads as served

    @Test
    fun aListServesTheMentionsItsCutLeavesWhole() = served {
        clubmates()
        names(alice, "3t1", "@dave " + "a".repeat(400) + " @bob", DAVE, bob)
        names(alice, "3t2", "a".repeat(277) + " @dave and more", DAVE, minutesIn = 1)
        assertEquals(
            mapOf("3t1" to "dave", "3t2" to ""),
            threads(bob).associate { it.uri.rkey.orEmpty() to it.facets.people().joinToString() },
        )
        assertEquals(listOf("dave"), thread(bob, threadUri(alice, "3t2")).facets.people())
    }

    @Test
    fun aThreadTheClubTookDownServesNone() = served {
        clubmates()
        val uri = names(alice, "3t1", hello, DAVE)
        assertTrue(clubLabel(discussion, "3l1", inSpace(discussion, alice, Nsid.CLUB_THREAD, "3t1"), "!takedown"))
        assertNull(thread(bob, uri).facets)
        assertNull(thread(bob, uri).text)
        assertEquals(listOf("dave"), thread(alice, uri).facets.people(), "its writer still has it whole")
    }

    @Test
    fun aPageOfCommentsAsksOnce() {
        clubmates()
        val uri = names(alice, "3t1", hello, DAVE)
        val writers = listOf(alice, bob)
        (0..7).forEach { commentNames(writers[it % 2], "3c$it", uri, if (it % 3 == 0) DAVE else writers[(it + 1) % 2], minutesIn = it) }
        fun statements(most: Int): Int =
            transaction(db) {
                val rows = Comments.selectAll().toList().take(most)
                var count = 0
                registerInterceptor(
                    object : StatementInterceptor {
                        override fun beforeExecution(transaction: Transaction, context: StatementContext) {
                            count++
                        }

                        override fun afterExecution(
                            transaction: Transaction,
                            contexts: List<StatementContext>,
                            executedStatement: PreparedStatementApi,
                        ) = Unit
                    },
                )
                val views = commentViews(rows, Subject.THREAD, Did(bob), alice, AvatarUrls("http://localhost"))
                assertEquals(rows.size, views.sumOf { it.facets.orEmpty().size })
                count
            }
        statements(1) // The first read also loads the reserved names, which the process then keeps.
        assertEquals(statements(1), statements(8))
    }

    @Test
    fun aPageOfThreadsAsksOnce() = testApplication {
        val asked = AtomicInteger()
        val counting = DatabaseConfig {
            sqlLogger =
                object : SqlLogger {
                    override fun log(context: StatementContext, transaction: Transaction) {
                        asked.incrementAndGet()
                    }
                }
        }
        application { appView(config, Database.connect(h2.dataSource, databaseConfig = counting), verifier, clock = clock) }
        clubmates()
        // The least of a few reads, so one that shared the time with anything else doesn't count.
        suspend fun statements(): Int = (1..4).minOf { asked.set(0).run { client.threads(bob) }.run { asked.get() } }
        names(alice, "3t0", hello, DAVE)
        val one = statements()
        (1..7).forEach { names(if (it % 2 == 0) alice else DAVE, "3t$it", "@dave and @bob", DAVE, bob, minutesIn = it) }
        assertEquals(one, statements())
        assertEquals(8, client.threads(bob).count { it.facets != null })
    }

    // ---------------------------------------------------------------- A club's description

    @Test
    fun aClubNamesItsMembersAndThoseWhoAdmitEveryone() = served {
        clubmates()
        organization(TRAILS)
        admits(ERIN, MentionPolicy.FOLLOWERS)
        follow(CLUB, ERIN)
        val text = "@dave leads with @trails and @erin"
        describes(text, DAVE, TRAILS, ERIN)
        assertEquals(listOf("dave", "trails"), linked(alice), "a follow by the club's account opens nothing")
        block(DAVE, alice)
        assertEquals(listOf("dave", "trails"), linked(bob), "a block with whoever wrote it is no block with the club")
        block(DAVE, CLUB)
        assertEquals(listOf("trails"), linked(bob))
        unblock(DAVE, CLUB)
        leaves(DAVE)
        assertEquals(listOf("trails"), linked(bob))
    }

    /** Every kind of account a description may name, against every kind of reader, in every kind of club. */
    @Test
    fun aDescriptionTellsNobodyWhoIsAMember() = served {
        val named = listOf("everyone", "org", "listed", "unlisted", "stranger", "left", "banned").map { "did:plc:$it" }
        val text = named.joinToString(" ") { "@${it.substringAfterLast(':')}" }
        val open = listOf("everyone", "org")
        riders()
        named.forEach { admits(it, MentionPolicy.MUTUALS) }
        admits(named[0], MentionPolicy.PUBLIC)
        commit(named[1], Nsid.ACTOR_PROFILE, "self", """{"displayName":"org","createdAt":"2026-10-01T00:00:00Z"}""")
        organization(named[1])
        listOf(named[2], named[3], named[5], named[6]).forEach { joins(it) }
        listOf(named[2], named[5], named[6]).forEach { listMember(it, CLUB) }
        leaves(named[5])
        bans(named[6])
        for (shown in listOf(false, true)) {
            for (unlisted in listOf(false, true)) {
                describes(text, *named.toTypedArray(), membersShown = shown, unlisted = unlisted)
                val kind = "members shown: $shown, unlisted: $unlisted"
                assertEquals(open + listOf("listed", "unlisted"), linked(alice), "a member, $kind")
                assertEquals(if (shown) open + "listed" else open, linked(carol), "a non-member, $kind")
                assertEquals(open, linked(null), "signed out, $kind")
            }
        }
        block(named[2], carol)
        assertEquals(open, linked(carol), "a member who blocked the reader isn't shown to them")
        unblock(named[2], carol)
        transaction(db) { upsertPolicy(public = false) }
        assertNull(page(carol).description, "a Private club's description is its members'")
        assertNull(page(carol).descriptionFacets)
        assertEquals(open + listOf("listed", "unlisted"), linked(alice), "a member of a Private club")
    }

    @Test
    fun anUnlistedMemberAndOneWhoLeftAnswerAlike() = served {
        riders()
        val text = "@dave leads"
        admits(DAVE, MentionPolicy.MUTUALS)
        describes(text, DAVE, membersShown = true)
        suspend fun answers() = listOf(carol, null).map { query(Nsid.CLUB_GET_CLUB, "club=$CLUB", it).bodyAsText().replace(count, "") }
        val member = answers()
        leaves(DAVE)
        assertEquals(member, answers(), "but for the count of members, which is served to all")
        joins(DAVE)
        listMember(DAVE, CLUB)
        assertNotEquals(member, answers(), "once listed, they are a link")
    }

    private val count = Regex(""""memberCount":\d+""")

    private fun JdbcTransaction.upsertPolicy(public: Boolean) = upsertClubRecord(meta, POLICY, "self", policy(public), now)

    // ---------------------------------------------------------------- The two records of a description

    @Test
    fun mentionsCountOnlyForTheWordsTheyWereWrittenFor() = served {
        clubmates()
        val text = "@dave leads"
        about("Rides")
        clubProfile(text, DAVE)
        assertEquals("Rides", page(alice).description)
        assertNull(page(alice).descriptionFacets, "the profile came first")
        about(text)
        assertEquals(listOf("dave"), linked(alice))
        about("@dave retired")
        assertNull(page(alice).descriptionFacets, "another app's words")
        about(text)
        assertEquals(listOf("dave"), linked(alice), "put back word for word")
        about(text, name = "Lone Peak")
        assertEquals(listOf("dave"), linked(alice), "a new name")
        val next = "Now @dave leads"
        about(next)
        assertNull(page(alice).descriptionFacets, "the other order")
        clubProfile(next, DAVE)
        assertEquals(listOf("dave"), linked(alice))
    }

    @Test
    fun aDeletedProfileAndADroppedSpaceTakeThem() = served {
        clubmates()
        describes("@dave leads", DAVE)
        fun held() =
            transaction(db) {
                Clubs.select(Clubs.descriptionFacets, Clubs.descriptionSha256, Clubs.profileCreatedAt)
                    .where { Clubs.did eq CLUB }
                    .single()
                    .let { listOf(it[Clubs.descriptionFacets], it[Clubs.descriptionSha256], it[Clubs.profileCreatedAt]) }
            }
        assertTrue(held().none { it == null })
        transaction(db) { deleteClubRecord(clubSpace, Nsid.CLUB_PROFILE, "self", now) }
        assertEquals(listOf<Any?>(null, null, null), held())
        assertNull(page(alice).descriptionFacets)
        describes("@dave leads", DAVE)
        transaction(db) { dropClubSpace(clubSpace, now) }
        assertEquals(listOf<Any?>(null, null, null), held())
    }
}
