package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxItemsBackfill
import io.github.solcott.activitytracker.appview.db.InboxSeen
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.Visibility
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.api.migration.Context
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Whom each comment is for, and where it stands, as the indexer writes it (graph/inbox-updates): the rows alone, whoever may read them. */
class InboxIndexTest : InboxTestBase() {
    private fun places(): Map<String, Instant> = runBlocking {
        db.tx {
            InboxItems.selectAll().associate {
                "${it[InboxItems.did].substringAfterLast(':')} ${AtUri(it[InboxItems.uri]).rkey}" to
                    Instant.fromEpochMilliseconds(it[InboxItems.sortAt])
            }
        }
    }

    private fun seenRows(): Map<String, Instant> = runBlocking {
        db.tx { InboxSeen.selectAll().associate { it[InboxSeen.did] to Instant.fromEpochMilliseconds(it[InboxSeen.seenAt]) } }
    }

    // ---------------------------------------------------------------- Whom it's for

    @Test
    fun aCommentIsForWhomItMentionsAnswersAndIsOnTheActivityOf() {
        assertEquals(mapOf(bob to MENTION, carol to OWN), candidates(says(alice, "3k1", mentions = bob)))
        val bobs = says(bob, "3k2")
        assertEquals(mapOf(bob to REPLY, carol to OWN), candidates(says(dave, "3k3", root = bobs)))
    }

    @Test
    fun allThreeAtOnceIsOneRow() {
        val carols = says(carol, "3k1")
        assertEquals(mapOf(carol to Triple(true, true, true)), candidates(says(bob, "3k2", mentions = carol, root = carols)))
    }

    @Test
    fun itsWriterIsLeftOut() {
        val own = says(carol, "3k1", mentions = carol)
        assertEquals(emptyMap(), candidates(own))
        assertEquals(emptyMap(), candidates(says(carol, "3k2", root = own)))
    }

    @Test
    fun aCommentInTheInteractionsSpaceIsForThemToo() {
        assertEquals(mapOf(bob to MENTION, carol to OWN), candidates(says(alice, "3k1", mentions = bob, audience = Visibility.FOLLOWERS)))
    }

    @Test
    fun aCommentOnAPostIsForItsAuthor() {
        assertEquals(mapOf(bob to OWN), candidates(says(alice, "3k1", on = post(bob))))
    }

    @Test
    fun aReplyBeforeItsParentIsHeldForWhomItAnswers() {
        val parent = AtUri("at://$bob/${Nsid.FEED_COMMENT}/3klate")
        assertEquals(mapOf(bob to REPLY, carol to OWN), candidates(says(alice, "3k1", root = parent)))
    }

    @Test
    fun aReplyIsForWhomItAnswersAndNotTheThreadsStart() {
        val root = says(alice, "3k1")
        val answer = says(bob, "3k2", root = root)
        assertEquals(mapOf(bob to REPLY, carol to OWN), candidates(says(erin, "3k3", root = root, parent = answer)))
    }

    @Test
    fun aMentionNoReaderCouldSeeIsForNobody() {
        val text = "hi"
        val outside = listOf(facet("0123456789 hi", "hi", person(bob)))
        assertEquals(mapOf(carol to OWN), candidates(comment("3k1", text, outside)))
    }

    // ---------------------------------------------------------------- Its place

    @Test
    fun aCommentTakesItsPlaceWhenFirstHeldUnlessItIsOld() {
        clock.now = START + 7.days
        comment("3k1", "On time", null, minute = 0)
        clock.now = START + 7.days + 2.minutes
        comment("3k2", "Late", null, minute = 1)
        assertEquals(mapOf("carol 3k1" to START + 7.days, "carol 3k2" to START + 1.minutes), places())
    }

    @Test
    fun aCommentWrittenAgainKeepsItsPlace() {
        says(alice, "3k1", mentions = bob, minute = 1)
        val before = places()
        clock.now = START + 30.minutes
        val text = "@bob.test and @dave.test"
        comment("3k1", text, listOf(facet(text, "@dave.test", person(dave))), minute = 20)
        assertEquals(mapOf("carol 3k1" to before.getValue("carol 3k1"), "dave 3k1" to START + 1.minutes), places())
    }

    // ---------------------------------------------------------------- What goes with what

    @Test
    fun aCommentTakesItsRowsWithIt() {
        val gone = says(alice, "3k1", mentions = bob)
        says(alice, "3k2", mentions = bob)
        deleteComment(gone)
        assertEquals(setOf("bob 3k2", "carol 3k2"), places().keys)
    }

    @Test
    fun aMalformedRewriteTakesThemToo() {
        val comment = says(alice, "3k1", mentions = bob)
        commit(
            alice,
            Nsid.FEED_COMMENT,
            "3k1",
            """{"subject":{"uri":"$carolsRide","cid":"bafy"},"text":"x","createdAt":"2026-10-14T10:00:00Z",""" +
                """"reply":{"root":{"uri":"$carolsRide","cid":"bafy"},"parent":{"uri":"$carolsRide","cid":"bafy"}}}""",
        )
        assertEquals(emptyMap(), candidates(comment))
    }

    @Test
    fun aSpaceTakesItsRowsAndNoOthers() {
        says(alice, "3k1", mentions = bob, audience = Visibility.FOLLOWERS)
        says(alice, "3k2", mentions = bob)
        runBlocking { indexer.dropSpace(space(AthleteSpace.INTERACTIONS, alice)) }
        assertEquals(setOf("bob 3k2", "carol 3k2"), places().keys)
    }

    @Test
    fun anAccountTakesTheRowsForItAndByIt() {
        says(alice, "3k1", mentions = bob)
        says(bob, "3k2")
        seen(bob, START)
        account(bob, active = false, status = "deleted")
        assertEquals(setOf("carol 3k1"), places().keys)
        assertEquals(emptyMap(), seenRows())
    }

    // ---------------------------------------------------------------- What was seen

    @Test
    fun whatWasSeenIsReadFromTheSelfSpaceAlone() {
        seen(alice, START)
        assertEquals(mapOf(alice to START), seenRows())
        val later = """{"seenAt":"${START + 1.days}","updatedAt":"${START + 1.days}"}"""
        commit(alice, Nsid.NOTIFICATION_SEEN, "self", later)
        commit(bob, Nsid.NOTIFICATION_SEEN, "self", later)
        spaceWrite(space(Visibility.FOLLOWERS, bob), Nsid.NOTIFICATION_SEEN, "self", later)
        spaceWrite(self(bob), Nsid.NOTIFICATION_SEEN, "other", later)
        assertEquals(mapOf(alice to START), seenRows(), "not from a repo, another tier or another key")
        seen(alice, START + 2.days)
        assertEquals(mapOf(alice to START + 2.days), seenRows())
        runBlocking { indexer.spaceDelete(self(alice), Nsid.NOTIFICATION_SEEN, "self") }
        assertEquals(emptyMap(), seenRows())
    }

    // ---------------------------------------------------------------- Comments from before the table

    @Test
    fun theBackfillWritesWhatTheIndexerWould() {
        val bobs = says(bob, "3k1", minute = 1)
        says(alice, "3k2", mentions = dave, root = bobs, minute = 2)
        says(erin, "3k3", on = post(bob), minute = 3)
        clock.now = START + 60.days
        comment("3k4", "Old", null, minute = 4)
        val written = places()
        val flags =
            listOf("3k1" to bob, "3k2" to alice, "3k3" to erin, "3k4" to alice).map { (rkey, by) ->
                candidates(AtUri("at://$by/${Nsid.FEED_COMMENT}/$rkey"))
            }
        assertNotEquals(emptyMap(), written)
        assertEquals(4, runBlocking { db.tx { Comments.selectAll().count() } })

        runBlocking { db.tx { InboxItems.deleteAll() } }
        repeat(2) { backfill() }

        assertEquals(written, places())
        assertEquals(
            flags,
            listOf("3k1" to bob, "3k2" to alice, "3k3" to erin, "3k4" to alice).map { (rkey, by) ->
                candidates(AtUri("at://$by/${Nsid.FEED_COMMENT}/$rkey"))
            },
        )
    }

    @Test
    fun theBackfillPassesOverAStoredAddressThatIsntOne() {
        val bobs = says(bob, "3k1", on = alicesRide)
        val written = places()
        copies(bobs, times = 1)
        runBlocking {
            db.tx {
                Comments.update({ Comments.uri eq "${bobs.value}x0" }) {
                    it[subjectUri] = "x"
                    it[parentUri] = "y"
                }
                InboxItems.deleteAll()
            }
        }
        backfill()
        assertEquals(written, places())
    }

    private fun backfill() =
        dataSource.connection.use { connection ->
            val context =
                Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Context::class.java)) { _, method, _ ->
                    if (method.name == "getConnection") connection else null
                } as Context
            InboxItemsBackfill.migrate(context)
        }
}
