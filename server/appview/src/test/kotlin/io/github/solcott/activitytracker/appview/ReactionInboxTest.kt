package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.MOST_JUDGED
import io.github.solcott.activitytracker.appview.db.ActivityInvitePairs
import io.github.solcott.activitytracker.appview.db.InboxDeed
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxReactionsBackfill
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.api.migration.Context
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.selectAll

/** What others did in an athlete's Inbox (graph/inbox-reactions): alice's, told by bob, carol, dave and erin. */
class ReactionInboxTest : TextMentionTestBase() {
    private val everything = ClientFeatures.supported.joinToString(",")

    @Suppress("LongParameterList") // A record's parts, defaulted by its two callers.
    private fun reacts(collection: String, by: String, subject: String, minute: Int, inSpace: Boolean, rkey: String) {
        at(minute)
        val json = """{"subject":{"uri":"$subject","cid":"bafysubject"},"createdAt":"${START + minute.minutes}"}"""
        if (inSpace) spaceWrite(space(AthleteSpace.INTERACTIONS, by), collection, rkey, json) else commit(by, collection, rkey, json)
    }

    private fun likes(by: String, subject: String, minute: Int = 0, inSpace: Boolean = false, rkey: String = "3kl") =
        reacts(Nsid.FEED_LIKE, by, subject, minute, inSpace, rkey)

    private fun reposts(by: String, subject: String, minute: Int = 0, inSpace: Boolean = false) =
        reacts(Nsid.FEED_REPOST, by, subject, minute, inSpace, "3kr")

    private fun unlikes(by: String, rkey: String = "3kl") = commit(by, Nsid.FEED_LIKE, rkey, null)

    private fun followsAt(by: String, subject: String, minute: Int, rkey: String = "3kf") {
        at(minute)
        commit(by, Nsid.GRAPH_FOLLOW, rkey, """{"subject":"$subject","createdAt":"${START + minute.minutes}"}""")
    }

    private fun approvesFollowers(did: String, on: Boolean = true) =
        profile(did, extra = if (on) """"followPolicy":"${FollowPolicy.APPROVE}",""" else "")

    private fun approvesAt(by: String, follower: String, minute: Int) {
        at(minute)
        commit(by, Nsid.GRAPH_FOLLOW_APPROVAL, follower, """{"subject":"$follower","createdAt":"${START + minute.minutes}"}""")
    }

    private fun invites(invitee: String, rkey: String = "3kown", inviter: String = alice) =
        spaceWrite(
            self(inviter),
            Nsid.FEED_ACTIVITY_INVITE,
            "$rkey:$invitee",
            """{"subject":"${activityUri(rkey, inviter)}","invitee":"$invitee","createdAt":"2026-10-14T09:00:00Z"}""",
        )

    private fun joins(by: String, minute: Int, tier: String = Visibility.PUBLIC) {
        at(minute)
        put(
            by,
            Nsid.FEED_ACTIVITY,
            "3kcopy",
            """{"sport":"run","startedAt":"2026-10-14T07:00:00Z","elapsedTime":3600,"copyOf":"$alicesRide","title":"Secret copy",""" +
                """"createdAt":"${START + minute.minutes}"}""",
            tier,
        )
    }

    private suspend fun HttpClient.list(viewer: String = alice, vararg query: Pair<String, String>): ListNotifications.Output =
        xrpcOk(ListNotifications.method, query.toMap(), viewer, everything)

    private suspend fun HttpClient.new(viewer: String = alice): GetUnreadCount.Output =
        xrpcOk(GetUnreadCount.method, emptyMap(), viewer, everything)

    /** Who did it, latest first and how many more, why and to what: `dave,bob+1 like 3kown @5`, at its minutes from the start. */
    private fun ListNotifications.Output.says(): List<String> = items.map { item ->
        val people = item.people
        val names = people?.accounts?.map { it.did.value } ?: listOf((item.comment?.author ?: item.text!!.author).did.value)
        val more = people?.let { it.count - it.accounts.size }?.takeIf { it > 0 }?.let { "+$it" }.orEmpty()
        val who = names.joinToString(",") { it.substringAfterLast(':') } + more
        "$who ${item.reason} ${item.about()} @${(item.at - START).inWholeMinutes}"
    }

    private fun NotificationItem.about(): String? =
        comment?.uri?.rkey
            ?: when (val on = subject) {
                is NotificationSubject.Activity -> on.uri.rkey
                is NotificationSubject.Post -> on.uri.rkey
                is NotificationSubject.Profile -> "profile"
                else -> "?"
            }

    private fun rows(kind: InboxDeed? = null): Int = runBlocking {
        db.tx { InboxItems.selectAll().count { kind == null || it[InboxItems.textKind] == kind.token } }
    }

    // ---------------------------------------------------------------- Likes and reposts

    @Test
    fun likesOfOneThingAreOneRowAtTheLatest() = served {
        likes(bob, alicesRide, minute = 1)
        assertEquals(listOf("bob like 3kown @1"), list().says())
        likes(carol, alicesRide, minute = 2)
        likes(dave, alicesRide, minute = 3, inSpace = true)
        likes(erin, alicesRide, minute = 4)
        assertEquals(listOf("erin,dave,carol+1 like 3kown @4"), list().says())
        assertEquals(4, list().items.single().people?.count)
    }

    @Test
    fun aLikeTakenBackMovesTheRowDownAndTheLastOneTakesIt() = served {
        likes(bob, alicesRide, minute = 1)
        says(carol, "3kc", on = alicesRide, minute = 2)
        likes(dave, alicesRide, minute = 3)
        assertEquals(listOf("dave,bob like 3kown @3", "carol comment 3kc @2"), list().says())
        unlikes(dave)
        assertEquals(listOf("carol comment 3kc @2", "bob like 3kown @1"), list().says())
        unlikes(bob)
        assertEquals(listOf("carol comment 3kc @2"), list().says())
        assertEquals(0, rows(InboxDeed.LIKE))
    }

    @Test
    fun aReplayKeepsItsPlaceAndALikeMadeAgainIsNew() = served {
        likes(bob, alicesRide, minute = 1)
        likes(bob, alicesRide, minute = 9)
        assertEquals(listOf("bob like 3kown @1"), list().says())
        unlikes(bob)
        likes(bob, alicesRide, minute = 12, rkey = "3kl2")
        assertEquals(listOf("bob like 3kown @12"), list().says())
    }

    @Test
    fun anAccountLikingTwiceIsCountedOnce() = served {
        likes(bob, alicesRide, minute = 1)
        likes(bob, alicesRide, minute = 2, rkey = "3kl2")
        assertEquals(listOf("bob like 3kown @2"), list().says())
    }

    @Test
    fun aPostLikedAndRepostedHasTwoRowsAndOwnReactionsNone() = served {
        val post = post(alice)
        likes(bob, post, minute = 1)
        reposts(dave, post, minute = 2)
        reposts(erin, post, minute = 3, inSpace = true)
        likes(alice, post, minute = 4)
        assertEquals(listOf("erin,dave repost 3kp @3", "bob like 3kp @1"), list().says())
        commit(dave, Nsid.FEED_REPOST, "3kr", null)
        runBlocking { indexer.dropSpace(space(AthleteSpace.INTERACTIONS, erin)) }
        assertEquals(listOf("bob like 3kp @1"), list().says())
        assertEquals(0, rows(InboxDeed.REPOST))
    }

    @Test
    fun aLikedCommentCarriesTheCommentAndNamesWhatItIsOn() = served {
        val comment = says(alice, "3kc", on = carolsRide, minute = 1)
        likes(bob, comment.value, minute = 2)
        val item = list().items.single()
        assertEquals("like", item.reason)
        assertEquals(comment, item.comment?.uri)
        assertEquals(alice, item.comment?.author?.did?.value)
        assertEquals(carolsRide, (item.subject as NotificationSubject.Activity).uri.value)
        assertNull(item.text)
        hide(carol, comment)
        assertEquals(1, list().items.size, "she still reads her own comment")
        deleteComment(comment)
        assertEquals(emptyList(), list().says())
    }

    @Test
    fun mutedBlockedAndShutOutGiversAreNeitherNamedNorCounted() = served {
        activity("3kfol", tier = Visibility.FOLLOWERS, did = alice)
        val ride = activityUri("3kfol", alice)
        listOf(bob, carol, dave, erin).forEach { followsAt(it, alice, minute = 0) }
        approvesFollowers(alice) // The follows are requests then, and none of them listed.
        listOf(bob, carol, dave, erin).forEach { approvesAt(alice, it, minute = 0) }
        listOf(bob, carol, dave, erin).forEachIndexed { i, by -> likes(by, ride, minute = i + 1, inSpace = true) }
        assertEquals(listOf("erin,dave,carol+1 like 3kfol @4"), list().says())
        mute(alice, erin)
        assertEquals(listOf("dave,carol,bob like 3kfol @3"), list().says(), "the muted one moves neither count nor place")
        commit(dave, Nsid.GRAPH_FOLLOW, "3kf", null)
        assertEquals(listOf("carol,bob like 3kfol @2"), list().says(), "he may not see the ride")
        block(carol, alice)
        assertEquals(listOf("bob like 3kfol @1"), list().says())
        account(bob, active = false, status = "deactivated")
        assertEquals(emptyList(), list().says())
        unmute(alice, erin)
        assertEquals(listOf("erin like 3kfol @4"), list().says())
    }

    @Test
    fun theCountIsTheThingsOwn() = served {
        listOf(bob, carol, dave, erin).forEachIndexed { i, by -> likes(by, alicesRide, minute = i, inSpace = i % 2 == 0) }
        suspend fun check() {
            val own = xrpcOk(GetActivity.method, mapOf("uri" to alicesRide), alice).activity.likeCount.toInt()
            assertEquals(own, list().items.single().people?.count)
        }
        check()
        block(dave, alice)
        check()
        unlikes(carol)
        check()
    }

    /** Only the newest few hundred of a thing's likes are judged, and the row says there may be more. */
    @Test
    fun aThingLikedByVeryManyIsCountedOnlySoFar() = served {
        likes(bob, alicesRide, minute = 0)
        val many = (1..MOST_JUDGED).map { "did:plc:fan$it" }
        many.forEach { likes(it, alicesRide, minute = 1) }
        val counted = list().items.single().people!!
        assertEquals(MOST_JUDGED to true, counted.count to counted.more)
        unlikes(many.last())
        val whole = list().items.single().people!!
        assertEquals(MOST_JUDGED to null, whole.count to whole.more)
        likes(many.last(), alicesRide, minute = 1, rkey = "3kl2")
        many.forEach { mute(alice, it) }
        assertEquals(listOf("bob like 3kown @0"), list().says(), "still listed by the one she is shown")
    }

    @Test
    fun pagesHoldEachThingOnceAndEveryThing() = served {
        val rides = (1..7).map { activityUri("3kq$it", alice) }
        (1..7).forEach { activity("3kq$it", did = alice) }
        rides.forEachIndexed { i, ride -> likes(bob, ride, minute = i, rkey = "3kb$i") }
        rides.forEachIndexed { i, ride -> likes(dave, ride, minute = 20 - i, rkey = "3kd$i") }
        followsAt(erin, alice, minute = 17)
        says(carol, "3kc", on = alicesRide, minute = 15)
        val whole = list().says()
        assertEquals(9, whole.size)
        val paged = buildList {
            var cursor: String? = null
            do {
                val page = list(alice, *listOfNotNull("limit" to "2", cursor?.let { "cursor" to it }).toTypedArray())
                addAll(page.says())
                cursor = page.cursor
            } while (cursor != null)
        }
        assertEquals(whole, paged)
    }

    // ---------------------------------------------------------------- Quotes

    @Test
    fun aQuoteCarriesItsWordsAndOpensItself() = served {
        val post = post(alice)
        quotes(dave, "3kq", post, "This is the line to ride", minute = 2)
        val item = list().items.single()
        assertEquals("quote", item.reason)
        assertEquals("This is the line to ride", item.text?.text)
        assertEquals("at://$dave/${Nsid.FEED_POST}/3kq", (item.subject as NotificationSubject.Post).uri.value)
        assertEquals(1, new().count)
        mute(alice, dave)
        assertEquals(emptyList(), list().says())
    }

    @Test
    fun aQuoteThatMentionsIsTheMentionWhileItCounts() = served {
        val post = post(alice)
        profile(alice, MentionPolicy.PUBLIC)
        quotes(dave, "3kq", post, "Look @alice", mentionsIn("Look @alice", alice), minute = 2)
        assertEquals(listOf("dave mention 3kq @2"), list().says())
        assertEquals(listOf("dave mention 3kq"), inbox(alice).items.told(), "an older app has the mention as before")
        profile(alice, MentionPolicy.MUTUALS)
        assertEquals(listOf("dave quote 3kq @2"), list().says())
        assertEquals(emptyList(), inbox(alice).items)
    }

    @Test
    fun anEditedQuoteKeepsItsPlaceAndGoesWithItsRecord() = served {
        val post = post(alice)
        quotes(dave, "3kq", post, "One", minute = 2)
        quotes(dave, "3kq", post, "Two", minute = 8)
        assertEquals(listOf("dave quote 3kq @2"), list().says())
        commit(dave, Nsid.FEED_POST, "3kq", null)
        assertEquals(0, rows())
    }

    @Test
    fun aQuoteSheMayNotSeeIsNotListed() = served {
        quotes(dave, "3kq", post(alice), "For my followers", minute = 2, tier = Visibility.FOLLOWERS)
        assertEquals(emptyList(), list().says())
        follow(alice, dave)
        assertEquals(listOf("dave quote 3kq @2"), list().says())
    }

    // ---------------------------------------------------------------- Follows and approvals

    @Test
    fun aFollowIsListedOnceForThePair() = served {
        followsAt(dave, alice, minute = 1)
        assertEquals(listOf("dave follow profile @1"), list().says())
        assertEquals(dave, (list().items.single().subject as NotificationSubject.Profile).account.did.value)
        commit(dave, Nsid.GRAPH_FOLLOW, "3kf", null)
        assertEquals(emptyList(), list().says())
        assertEquals(0, new().count)
        followsAt(dave, alice, minute = 30, rkey = "3kf2")
        assertEquals(listOf("dave follow profile @1"), list().says(), "back where it was")
    }

    @Test
    fun aFollowIsNoNewsWhileFollowersAreApproved() = served {
        approvesFollowers(alice)
        followsAt(dave, alice, minute = 1)
        approvesAt(alice, dave, minute = 2)
        assertEquals(emptyList(), list().says())
        assertEquals(0, new().count)
        assertEquals(listOf("alice approval profile @2"), list(dave).says())
        approvesFollowers(alice, on = false)
        assertEquals(listOf("dave follow profile @1"), list().says())
        assertEquals(emptyList(), list(dave).says(), "she approves no one now")
    }

    @Test
    fun turningApprovalOnTellsNoOneAndApprovingAgainNothingNew() = served {
        followsAt(alice, dave, minute = 1)
        approvesAt(dave, alice, minute = 2)
        approvesFollowers(dave)
        approvesAt(dave, alice, minute = 3) // A replay, after the policy.
        assertEquals(emptyList(), list().says())
        followsAt(alice, erin, minute = 4, rkey = "3kf2")
        approvesFollowers(erin)
        approvesAt(erin, alice, minute = 5)
        assertEquals(listOf("erin approval profile @5"), list().says())
        commit(erin, Nsid.GRAPH_FOLLOW_APPROVAL, alice, null)
        assertEquals(emptyList(), list().says())
        approvesAt(erin, alice, minute = 9)
        assertEquals(listOf("erin approval profile @5"), list().says())
    }

    @Test
    fun eitherAccountTakesAFollowAndAnApproval() {
        approvesFollowers(dave)
        followsAt(alice, dave, minute = 1)
        approvesAt(dave, alice, minute = 2)
        followsAt(dave, erin, minute = 3)
        assertEquals(listOf(2, 1), listOf(rows(InboxDeed.FOLLOW), rows(InboxDeed.APPROVAL)))
        account(dave, active = false, status = "deleted")
        assertEquals(0, rows())
        followsAt(alice, erin, minute = 4, rkey = "3kf2")
        account(erin, active = false, status = "deleted")
        assertEquals(0, rows())
    }

    // ---------------------------------------------------------------- Joined activities

    @Test
    fun aJoinNamesHerActivityAndNothingOfTheCopy() = served {
        follow(carol, alice)
        mute(alice, bob)
        invites(carol)
        joins(carol, minute = 3, tier = AthleteSpace.SELF)
        val page = list()
        assertEquals("carol join 3kown @3", page.says().first())
        assertFalse("copy" in page.toString() || "Secret" in page.toString())
        commit(carol, Nsid.GRAPH_FOLLOW, "3kf${carol.last()}${alice.last()}", null)
        assertEquals(listOf("carol join 3kown @3"), list().says(), "a pair outlives the follow")
        runBlocking { indexer.spaceDelete(self(alice), Nsid.FEED_ACTIVITY_INVITE, "3kown:$carol") }
        assertEquals(emptyList(), list().says())
        assertEquals(0, rows(InboxDeed.JOIN))
    }

    @Test
    fun aJoinGoesWithTheCopyAndWithABlock() = served {
        follow(carol, alice)
        invites(carol)
        joins(carol, minute = 3)
        assertEquals(1, rows(InboxDeed.JOIN))
        commit(carol, Nsid.FEED_ACTIVITY, "3kcopy", null)
        assertEquals(0, rows(InboxDeed.JOIN))
        joins(carol, minute = 5)
        block(alice, carol)
        assertEquals(emptyList(), list().says())
        assertEquals(0, runBlocking { db.tx { ActivityInvitePairs.selectAll().count() } })
        assertEquals(0, rows(InboxDeed.JOIN))
    }

    // ---------------------------------------------------------------- The count, older apps and what was there before

    @Test
    fun likesAreMarkedNewButNeverCounted() = served {
        likes(bob, alicesRide, minute = 1)
        assertEquals(true, list().items.single().isNew)
        assertEquals(0, new().count)
        assertEquals(true, new().any)
        followsAt(dave, alice, minute = 2)
        says(carol, "3kc", on = alicesRide, minute = 3)
        assertEquals(2, new().count)
        seen(alice, START + 5.minutes)
        assertEquals(listOf(null, null, null), list().items.map { it.isNew })
        assertEquals(0, new().count)
    }

    @Test
    fun anOlderAppIsToldOfNoneOfIt() = served {
        val post = post(alice)
        likes(bob, alicesRide, minute = 1)
        reposts(bob, post, minute = 1)
        quotes(dave, "3kq", post, "Mine now", minute = 2)
        followsAt(erin, alice, minute = 3)
        assertEquals(emptyList(), inbox(alice).items)
        assertEquals(0, unread(alice).count)
        assertNull(unread(alice).any)
        assertEquals(4, list().items.size)
    }

    @Test
    fun theBackfillWritesWhatTheIndexerWould() {
        val post = post(alice)
        val comment = says(alice, "3kc", on = carolsRide)
        likes(bob, alicesRide, minute = 1)
        likes(carol, post, minute = 2, inSpace = true)
        likes(dave, comment.value, minute = 3)
        likes(alice, alicesRide, minute = 3)
        reposts(bob, post, minute = 4)
        quotes(dave, "3kq", post, "Look @alice", mentionsIn("Look @alice", alice), minute = 5)
        quotes(erin, "3kq", post, "This one", minute = 6)
        quotes(alice, "3kq", post, "My own", minute = 6)
        followsAt(dave, alice, minute = 8)
        follow(carol, alice)
        invites(carol)
        joins(carol, minute = 9)
        val written = everyRow()
        runBlocking { db.tx { InboxItems.deleteAll() } }
        backfill()
        // Comments' and mentions' own rows are the earlier backfill's.
        fun List<Any?>.reaction() = last() == true || this[2] in InboxDeed.entries.map { it.token }
        assertEquals(written.filter { it.reaction() }.map { it - it[4] }, everyRow().filter { it.reaction() }.map { it - it[4] })
        val before = everyRow()
        backfill()
        assertEquals(before, everyRow(), "nothing twice")
    }

    /** Each row's columns, its mentions flag at 4 and its quotes flag last. */
    private fun everyRow(): List<List<Any?>> = runBlocking {
        db.tx {
            InboxItems.selectAll()
                .map {
                    listOf(
                        it[InboxItems.did],
                        it[InboxItems.uri],
                        it[InboxItems.textKind],
                        it[InboxItems.writerDid],
                        "mentions ${it[InboxItems.mentions]}",
                        it[InboxItems.subjectUri],
                        it[InboxItems.sortAt],
                        it[InboxItems.quotes],
                    )
                }
                .sortedBy { "${it[0]} ${it[1]}" }
        }
    }

    private fun backfill() =
        dataSource.connection.use { connection ->
            val context =
                Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Context::class.java)) { _, method, _ ->
                    if (method.name == "getConnection") connection else null
                } as Context
            InboxReactionsBackfill.migrate(context)
        }
}
