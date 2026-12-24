package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.api.mentionRule
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.http.HttpStatusCode
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.deleteWhere

/** What the Inbox lists and counts, for whom, and what it says each is on (graph/inbox-updates). */
class InboxTest : InboxTestBase() {
    @AfterTest
    fun untrust() {
        LabelSources.trusted = emptyList()
    }

    // ---------------------------------------------------------------- What reaches it

    @Test
    fun mentionsRepliesAndCommentsOnTheirOwnAreListedNewestFirst() = served {
        profile(alice, policy = MentionPolicy.PUBLIC)
        says(carol, "3k1", mentions = alice, minute = 1)
        val hers = says(alice, "3k2", minute = 2)
        val bobs = says(bob, "3k3", root = hers, minute = 3)
        says(erin, "3k4", root = hers, parent = bobs, minute = 4)
        val fays = says(dave, "3k5", on = alicesRide, minute = 5)
        says(bob, "3k6", on = alicesRide, root = fays, minute = 6)
        says(alice, "3k7", on = alicesRide, minute = 7)
        assertEquals(listOf("bob comment 3k6", "dave comment 3k5", "bob reply 3k3", "carol mention 3k1"), inbox(alice).items.told())
    }

    @Test
    fun theFirstReasonThatHoldsIsTheOneServed() = served {
        val hers = says(alice, "3k1", on = alicesRide)
        says(bob, "3k2", on = alicesRide, mentions = alice, root = hers, minute = 1)
        assertEquals(listOf("bob reply 3k2"), inbox(alice).items.told(), "alice admits mutuals, and bob isn't one")
        follow(alice, bob)
        follow(bob, alice)
        assertEquals(listOf("bob mention 3k2"), inbox(alice).items.told())
        deleteComment(hers)
        profile(alice, policy = MentionPolicy.PUBLIC)
        unfollow(bob, alice)
        assertEquals(listOf("bob mention 3k2"), inbox(alice).items.told())
        profile(alice)
        assertEquals(listOf("bob comment 3k2"), inbox(alice).items.told(), "the comment it answered is gone")
    }

    @Test
    fun aMentionThePolicyRefusesIsNotListed() = served {
        says(bob, "3k1", mentions = alice)
        assertEquals(emptyList(), inbox(alice).items)
        assertEquals(GetUnreadCount.Output(count = 0), unread(alice))
    }

    @Test
    fun theMentionRuleIsTheOneTheTextsFollow() = served {
        val writers = listOf(bob, carol, dave, erin)
        follow(bob, alice)
        follow(carol, alice)
        follow(alice, carol)
        follow(alice, dave)
        writers.forEachIndexed { i, writer ->
            says(writer, "3k$i", on = activityUri("3kdaves", dave).also { activity("3kdaves", did = dave) }, mentions = alice, minute = i)
        }
        for (policy in listOf(null, MentionPolicy.MUTUALS, MentionPolicy.FOLLOWERS, MentionPolicy.PUBLIC, "later")) {
            profile(alice, policy = policy)
            val rule = runBlocking {
                db.tx {
                    val r = mentionRule(writers, listOf(alice))
                    writers.filter { r.admits(it, alice) }
                }
            }
            assertEquals(rule.toSet(), inbox(alice).items.map { it.comment!!.author.did.value }.toSet(), "$policy")
        }
        profile(alice)
        organization(alice)
        assertEquals(writers.toSet(), inbox(alice).items.map { it.comment!!.author.did.value }.toSet(), "an organization admits everyone")
    }

    @Test
    fun aReplyCountsWhileItsParentIsTheirsOnTheSameSubject() = served {
        val elsewhere = says(alice, "3k1", on = alicesRide)
        says(bob, "3k2", root = elsewhere, minute = 1)
        val missing = AtUri("at://$alice/${Nsid.FEED_COMMENT}/3klater")
        says(bob, "3k3", root = missing, minute = 2)
        assertEquals(emptyList(), inbox(alice).items)
        says(alice, "3klater", minute = 3)
        assertEquals(listOf("bob reply 3k3"), inbox(alice).items.told(), "indexed after its answer")
    }

    // ---------------------------------------------------------------- Only what they may read

    @Test
    fun aRideTheyCantSeeListsNothingUntilTheyMay() = served {
        profile(alice, policy = MentionPolicy.PUBLIC)
        profile(dave, extra = """"followPolicy":"approve",""")
        activity("3kf", tier = Visibility.FOLLOWERS, did = dave)
        follow(carol, dave)
        approve(dave, carol)
        val at = clock.now
        says(carol, "3k1", on = activityUri("3kf", dave), mentions = alice, audience = Visibility.FOLLOWERS)
        says(bob, "3k2", on = alicesRide, minute = 5)
        follow(alice, dave)
        assertEquals(listOf("bob comment 3k2"), inbox(alice).items.told())
        assertEquals(1, unread(alice).count)
        approve(dave, alice)
        assertEquals(listOf("bob comment 3k2", "carol mention 3k1"), inbox(alice).items.told())
        assertEquals(at, inbox(alice).items.last().at, "at its own time")
        assertEquals(2, unread(alice).count)
    }

    @Test
    fun mutesBlocksHidesDeletesAndLabelsEachTakeItOut() = served {
        LabelSources.trusted = listOf(labeler)
        val hers = says(alice, "3k1")
        val bobs = says(bob, "3k2", root = hers, minute = 1)
        suspend fun listed() = inbox(alice).items.told().also { assertEquals(it.size, unread(alice).count) }
        val shown = listOf("bob reply 3k2")
        assertEquals(shown, listed())
        mute(alice, bob)
        assertEquals(emptyList(), listed())
        unmute(alice, bob)
        assertEquals(shown, listed())
        block(bob, alice)
        assertEquals(emptyList(), listed())
        unblock(bob, alice)
        label(bobs.value, LabelValues.TAKEDOWN)
        assertEquals(emptyList(), listed())
        label(bobs.value, LabelValues.TAKEDOWN, neg = true)
        assertEquals(shown, listed())
        hide(carol, bobs)
        assertEquals(emptyList(), listed())
        assertEquals(emptyList(), inbox(carol).items.told().filter { "3k2" in it }, "nor for the athlete who hid it")
    }

    @Test
    fun theRideGoingTakesItsCommentsOut() = served {
        val hers = says(alice, "3k1")
        says(bob, "3k2", root = hers, minute = 1)
        commit(carol, Nsid.FEED_ACTIVITY, "3krun", null)
        assertEquals(emptyList(), inbox(alice).items)
        assertNull(unread(alice).any)
    }

    /** Over athletes of every relation and comments for every audience: an item is listed exactly when its page would show the comment. */
    @Test
    fun aCommentIsListedExactlyWhenItsPageShowsIt() = served {
        listOf(alice, bob, carol, dave, erin).forEach { profile(it, policy = MentionPolicy.PUBLIC) }
        follow(bob, alice)
        follow(alice, bob)
        follow(carol, alice)
        follow(dave, alice)
        follow(alice, dave)
        follow(bob, carol)
        follow(carol, bob)
        block(alice, erin)
        mute(bob, dave)
        val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)
        val people = listOf(alice, bob, carol, dave, erin)
        var n = 0
        val comments = mutableMapOf<String, String>()
        for (tier in tiers) {
            activity("3kt$tier", tier = tier)
            val ride = activityUri("3kt$tier")
            for (audience in tiers.dropLast(1)) {
                var root: AtUri? = null
                for ((i, writer) in people.withIndex()) {
                    val to = people[(i + 1 + n % 4) % people.size]
                    val on =
                        says(
                            writer,
                            "3kc${n++}",
                            ride,
                            n,
                            mentions = to.takeIf { it != writer },
                            audience = audience,
                            root = root.takeIf { i % 2 == 1 },
                        )
                    if (i % 2 == 0) root = on
                    comments[on.value] = ride
                }
            }
        }
        hide(alice, AtUri(comments.keys.first { bob in it }))
        var listed = 0
        for (viewer in people) {
            val items = inbox(viewer, "limit" to "100").items.map { it.comment!!.uri.value }.toSet()
            assertEquals(items.size, unread(viewer).count, viewer)
            listed += items.size
            for ((uri, ride) in comments) {
                val candidate = viewer in candidates(AtUri(uri))
                val page = xrpc(GetComments.method, mapOf("uri" to ride, "uris" to uri), viewer)
                val readable =
                    page.status == HttpStatusCode.OK &&
                        xrpcOk(GetComments.method, mapOf("uri" to ride, "uris" to uri), viewer).comments.any { it.hidden != true }
                assertEquals(candidate && readable, uri in items, "$viewer $uri")
            }
        }
        assertTrue(listed > 20, "the world has plenty listed: $listed")
    }

    // ---------------------------------------------------------------- What each is on

    @Test
    fun anItemNamesWhatItIsOn() = served {
        profile(alice, policy = MentionPolicy.PUBLIC)
        profile(carol, name = "Carol Clay")
        says(bob, "3k1", mentions = alice, minute = 1)
        says(bob, "3k2", on = alicesRide, minute = 2)
        says(bob, "3k3", on = post(alice), minute = 3)
        val (post, own, ride) = inbox(alice).items
        val named = assertIs<NotificationSubject.Activity>(ride.subject)
        assertEquals(listOf("Ridge loop", "ride", "Carol Clay"), listOf(named.title, named.sport, named.author.displayName))
        assertEquals(carolsRide, named.uri.value)
        assertEquals("Nice one", own.comment!!.text)
        assertNull(assertIs<NotificationSubject.Activity>(own.subject).title)
        assertEquals("run", (own.subject as NotificationSubject.Activity).sport)
        assertEquals(alice, assertIs<NotificationSubject.Post>(post.subject).author.did.value)
        assertEquals(NotificationReason.COMMENT, post.reason)
        assertEquals(1, ride.comment!!.facets?.size)
    }

    // ---------------------------------------------------------------- Pages, and what's new

    @Test
    fun pagesPassOverWhatTheyCantReadWithoutAGap() = served {
        block(alice, erin)
        repeat(25) { i -> says(if (i % 3 == 0) erin else bob, "3k${i.toString().padStart(2, '0')}", on = alicesRide, minute = i / 4) }
        val pages = mutableListOf<List<String>>()
        var cursor: String? = null
        do {
            val page = inbox(alice, *listOfNotNull("limit" to "5", cursor?.let { "cursor" to it }).toTypedArray())
            pages += page.items.map { it.comment!!.uri.value }
            cursor = page.cursor
        } while (cursor != null)
        assertEquals(listOf(5, 5, 5, 1), pages.map { it.size })
        val all = inbox(alice, "limit" to "100")
        assertEquals(all.items.map { it.comment!!.uri.value }, pages.flatten())
        assertEquals(16, pages.flatten().toSet().size)
        assertNull(all.cursor)
        assertEquals(all.items.size, inbox(alice, "cursor" to "nonsense").items.size, "a cursor it can't read is none")
    }

    @Test
    fun whatLiesBehindHundredsTheyCantReadIsStillListed() = served {
        block(alice, erin)
        says(bob, "3kbob", on = alicesRide)
        copies(says(erin, "3kerin", on = alicesRide, minute = 1), times = 400)
        val page = inbox(alice)
        assertEquals(listOf("bob comment 3kbob"), page.items.told())
        assertNull(page.cursor)
        assertEquals(GetUnreadCount.Output(count = 1, any = true), unread(alice))
    }

    @Test
    fun aPagePastThousandsTheyCantReadSaysWhereToGoOn() = served {
        block(alice, erin)
        says(bob, "3kbob", on = alicesRide)
        copies(says(erin, "3kerin", on = alicesRide, minute = 1), times = 2_100)
        val first = inbox(alice)
        assertEquals(emptyList(), first.items)
        val next = inbox(alice, "cursor" to assertNotNull(first.cursor))
        assertEquals(listOf("bob comment 3kbob"), next.items.told())
        assertNull(next.cursor)
    }

    @Test
    fun anItemByOrOnAnAccountItDoesntKnowIsStillListed() = served {
        profile(alice, policy = MentionPolicy.PUBLIC)
        says(bob, "3k1", mentions = alice)
        runBlocking { db.tx { Actors.deleteWhere { did inList listOf(bob, carol) } } }
        val item = inbox(alice).items.single()
        assertEquals(
            listOf(bob, carol),
            listOf(item.comment!!.author, (item.subject as NotificationSubject.Activity).author).map { it.did.value },
        )
        assertEquals("handle.invalid", item.comment!!.author.handle.value)
    }

    @Test
    fun newGoesByTheLaterOfTheRecordAndTheDevice() = served {
        repeat(4) { says(bob, "3k$it", on = alicesRide, minute = it) }
        suspend fun new(vararg device: Pair<String, String>): Int {
            val listed = inbox(alice, *device).items
            assertTrue(listed.none { it.isNew == false }, "absent rather than false")
            // The answer says what it went by, so a client can mark a later page alike.
            val seenAt = inbox(alice, *device).seenAt
            assertTrue(listed.all { (it.isNew == true) == (it.at > seenAt) })
            val count = unread(alice, *device)
            assertEquals(count.count, listed.count { it.isNew == true })
            assertEquals(true, count.any)
            assertNull(count.more)
            return count.count
        }
        assertEquals(4, new())
        assertEquals(2, new("seenAt" to (START + 1.minutes).toString()))
        seen(alice, START + 2.minutes)
        assertEquals(1, new())
        assertEquals(1, new("seenAt" to (START + 1.minutes).toString()), "an earlier device time makes nothing new again")
        assertEquals(0, new("seenAt" to (START + 3.minutes).toString()))
        assertEquals(1, unread(alice).count, "a device's time isn't kept")
    }

    @Test
    fun aFirstLookFindsTheLast30DaysNew() = served {
        says(bob, "3k1", on = alicesRide)
        says(bob, "3k2", on = alicesRide, minute = 24 * 60)
        clock.now = START + 30.days
        assertEquals(listOf(true, null), inbox(alice).items.map { it.isNew })
        assertEquals(GetUnreadCount.Output(count = 1, any = true), unread(alice))
        clock.now = START + 90.days
        assertEquals(GetUnreadCount.Output(count = 0, any = true), unread(alice))
    }

    @Test
    fun theCountStopsAt100() = served {
        repeat(100) { says(bob, "3k$it", on = alicesRide) }
        assertEquals(GetUnreadCount.Output(count = 100, any = true), unread(alice))
        says(bob, "3klast", on = alicesRide)
        assertEquals(GetUnreadCount.Output(count = 100, more = true, any = true), unread(alice))
    }

    @Test
    fun bothNeedAViewer() = served {
        assertEquals(HttpStatusCode.Unauthorized, xrpc(ListNotifications.method, emptyMap()).status)
        assertEquals(HttpStatusCode.Unauthorized, xrpc(GetUnreadCount.method, emptyMap()).status)
        assertNotNull(inbox(dave))
        assertEquals(GetUnreadCount.Output(count = 0), unread(dave))
    }
}
