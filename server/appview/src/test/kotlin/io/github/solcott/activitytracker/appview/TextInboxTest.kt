package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Mentions in texts other than comments in the Inbox (graph/inbox-updates): whom each is listed to, and where it stands. */
class TextInboxTest : TextMentionTestBase() {
    @BeforeTest fun aliceAdmitsEveryone() = profile(alice, policy = MentionPolicy.PUBLIC)

    @AfterTest
    fun untrust() {
        LabelSources.trusted = emptyList()
    }

    private val hello = "Lap with @alice"

    private fun toAlice(text: String = hello) = mentionsIn(text, alice)

    /** Where the mentions in [uri]'s text stand, in minutes from the start, by whom each is for. */
    private fun rows(uri: String): Map<String, Long> = runBlocking {
        db.tx {
            InboxItems.selectAll()
                .where { InboxItems.uri eq uri }
                .associate {
                    it[InboxItems.did].substringAfterLast(':') to
                        (Instant.fromEpochMilliseconds(it[InboxItems.sortAt]) - START).inWholeMinutes
                }
        }
    }

    // ---------------------------------------------------------------- Each kind of text

    @Test
    fun eachTextThatMentionsHerIsListedWhereItIs() = served {
        places(dave)
        val quoted = post(carol)
        val ride = describes(carol, "3kd", hello, toAlice(), minute = 1)
        val post = quotes(dave, "3kq", quoted, "@alice found this one", toAlice("@alice found this one"), minute = 2)
        val trail = reportsTrail(dave, "3kt", "Mud, @alice", toAlice("Mud, @alice"), minute = 3)
        val crag = reportsCrag(dave, "3kc", "Wet, @alice", toAlice("Wet, @alice"), minute = 4)
        val bio = bio(erin, "Rides with @alice", toAlice("Rides with @alice"), minute = 5)
        says(bob, "3k1", on = alicesRide, minute = 6)

        val items = inbox(alice).items
        assertEquals(
            listOf("bob comment 3k1", "erin mention bio", "dave mention 3kc", "dave mention 3kt", "dave mention 3kq", "carol mention 3kd"),
            items.told(),
        )
        assertEquals(6, unread(alice).count)
        assertNull(items[0].text)
        assertTrue(items.drop(1).all { it.comment == null && it.text?.facets?.size == 1 })
        assertEquals("Rides with @alice", items[1].text?.text)
        assertEquals(erin, assertIs<NotificationSubject.Profile>(items[1].subject).account.did.value)
        val reports = items.subList(2, 4).map { assertIs<NotificationSubject.Report>(it.subject) }
        assertEquals(
            listOf(Triple(crag, flank, "Left Flank"), Triple(trail, woods, "Wiggly Woods")),
            reports.map { Triple(it.uri.value, it.place.value, it.placeName) },
        )
        val on = assertIs<NotificationSubject.Post>(items[4].subject)
        assertEquals(post to dave, on.uri.value to on.author.did.value)
        val named = assertIs<NotificationSubject.Activity>(items[5].subject)
        assertEquals(listOf(ride, "ride", "Tuesday lap", carol), listOf(named.uri.value, named.sport, named.title, named.author.did.value))
        assertEquals(setOf("alice"), rows(bio).keys)
    }

    @Test
    fun aTextIsForWhomItMentionsAndNeverItsWriter() {
        val text = "@carol with @alice, @bob and @alice"
        val uri = describes(carol, "3kd", text, mentionsIn(text, carol, alice, bob, alice))
        assertEquals(setOf("alice", "bob"), rows(uri).keys)
        assertEquals(emptyMap(), rows(describes(carol, "3ke", "with @alice", null)), "a name nobody picked")
    }

    // ---------------------------------------------------------------- Announced once

    @Test
    fun aNameAddedByAnEditIsListedThenAndOtherEditsMoveNothing() = served {
        val old = "${START - 30.days}"
        describes(carol, "3kd", "Lap", minute = 0, written = old)
        says(bob, "3k1", on = alicesRide, minute = 10)
        val uri = describes(carol, "3kd", hello, toAlice(), minute = 60, written = old)
        assertEquals(listOf("carol mention 3kd", "bob comment 3k1"), inbox(alice).items.told())
        assertEquals(listOf(true, true), inbox(alice).items.map { it.isNew })
        assertEquals(mapOf("alice" to 60L), rows(uri))
        seen(alice, START + 61.minutes)

        val corrected = "Two laps with @alice and @bob"
        describes(carol, "3kd", corrected, mentionsIn(corrected, alice, bob), minute = 90, written = old)
        assertEquals(mapOf("alice" to 60L, "bob" to 90L), rows(uri))
        assertEquals(0, unread(alice).count)
        assertEquals(corrected, inbox(alice).items.first().text?.text)

        describes(carol, "3kd", "With @bob", mentionsIn("With @bob", bob), minute = 95, written = old)
        assertEquals(mapOf("bob" to 90L), rows(uri))
        assertEquals(listOf("bob comment 3k1"), inbox(alice).items.told())
        describes(carol, "3kd", "Lap", minute = 96, written = old)
        assertEquals(emptyMap(), rows(uri))
    }

    @Test
    fun aTextFirstHeldLateStandsWhereItWasWritten() {
        val old = describes(carol, "3kd", hello, toAlice(), minute = 0, written = "${START - 8.days}")
        val recent = describes(carol, "3ke", hello, toAlice(), minute = 0, written = "${START - 6.days}")
        assertEquals(mapOf("alice" to -8L * 24 * 60), rows(old))
        assertEquals(mapOf("alice" to 0L), rows(recent), "within 7 days it's when it came")
    }

    @Test
    fun movingToAnotherAudienceMovesNothing() {
        val uri = describes(carol, "3kd", hello, toAlice(), minute = 1)
        // The app writes the new copy, then deletes the old.
        describes(carol, "3kd", hello, toAlice(), minute = 30, tier = Visibility.MUTUALS)
        assertEquals(mapOf("alice" to 1L), rows(uri))
        remove(carol, Nsid.FEED_ACTIVITY, "3kd")
        assertEquals(mapOf("alice" to 1L), rows(uri))
        describes(carol, "3kd", hello, toAlice(), minute = 60)
        remove(carol, Nsid.FEED_ACTIVITY, "3kd", tier = Visibility.MUTUALS)
        assertEquals(mapOf("alice" to 1L), rows(uri), "and back")
        remove(carol, Nsid.FEED_ACTIVITY, "3kd")
        assertEquals(emptyMap(), rows(uri), "the last copy takes them")
    }

    @Test
    fun combiningKeepsThePlaceAndSplittingGivesItBack() = served {
        val ride = describes(carol, "3ka", hello, toAlice(), minute = 1)
        val other = describes(carol, "3kb", "Second half", minute = 2)
        val members = ""","combined":{"members":["$ride","$other"],"sources":[]}"""
        val combined = describes(carol, "3kc", "$hello, both halves", toAlice(), minute = 60, extra = members)
        assertEquals(mapOf("alice" to 1L), rows(combined))
        assertEquals(listOf("carol mention 3kc"), inbox(alice).items.told(), "one item, on the combined activity")
        assertEquals(1, unread(alice).count)

        remove(carol, Nsid.FEED_ACTIVITY, "3kc")
        assertEquals(emptyMap(), rows(combined))
        assertEquals(listOf("carol mention 3ka"), inbox(alice).items.told())
        assertEquals(mapOf("alice" to 1L), rows(ride))
    }

    // ---------------------------------------------------------------- What goes with what

    @Test
    fun eachTextTakesItsRowsWithIt() {
        places(dave)
        val post = quotes(dave, "3kq", post(carol), hello, toAlice())
        val trail = reportsTrail(dave, "3kt", hello, toAlice())
        val crag = reportsCrag(dave, "3kc", hello, toAlice())
        val bio = bio(dave, hello, toAlice())
        val each = listOf(post, trail, crag, bio)
        val alice = setOf("alice")
        assertEquals(listOf(setOf("alice", "carol"), alice, alice, alice), each.map { rows(it).keys }, "the post quotes carol's")
        for (uri in each.map(::AtUri)) commit(dave, uri.collection!!, uri.rkey!!, null)
        assertEquals(List(4) { emptyMap<String, Long>() }, each.map(::rows))
    }

    @Test
    fun aSpaceTakesItsTextsRows() {
        val quoted = post(carol)
        val ride = describes(dave, "3kd", hello, toAlice(), tier = Visibility.FOLLOWERS)
        val post = quotes(dave, "3kq", quoted, hello, toAlice(), tier = Visibility.FOLLOWERS)
        val public = describes(dave, "3ke", hello, toAlice())
        runBlocking { indexer.dropSpace(space(Visibility.FOLLOWERS, dave)) }
        assertEquals(listOf(emptySet(), emptySet(), setOf("alice")), listOf(ride, post, public).map { rows(it).keys })
    }

    @Test
    fun eitherAccountTakesTheRows() {
        places(dave)
        val quoted = post(carol)
        val text = "@alice and @bob"
        val facets = mentionsIn(text, alice, bob)
        val each =
            listOf(
                describes(dave, "3kd", text, facets),
                quotes(dave, "3kq", quoted, text, facets),
                reportsTrail(dave, "3kt", text, facets),
                reportsCrag(dave, "3kc", text, facets),
                bio(dave, text, facets),
            )
        account(bob, active = false, status = "deleted")
        val alice = setOf("alice")
        assertEquals(listOf(alice, setOf("alice", "carol"), alice, alice, alice), each.map { rows(it).keys }, "the post quotes carol's")
        account(dave, active = false, status = "deleted")
        assertEquals(List(5) { emptySet<String>() }, each.map { rows(it).keys })
    }

    // ---------------------------------------------------------------- Who may read it

    @Test
    fun aDescriptionSheCantSeeIsNotListedUntilSheMay() = served {
        describes(carol, "3kd", hello, toAlice(), tier = Visibility.MUTUALS)
        assertEquals(emptyList(), inbox(alice).items)
        assertEquals(0, unread(alice).count)
        assertNull(unread(alice).any)
        follow(alice, carol)
        follow(carol, alice)
        assertEquals(listOf("carol mention 3kd"), inbox(alice).items.told())
    }

    @Test
    fun mutesBlocksPoliciesAndLabelsEachTakeThemOut() = served {
        places(dave)
        val quoted = post(carol)
        val each =
            listOf(
                bio(dave, hello, toAlice(), minute = 0),
                describes(dave, "3kd", hello, toAlice(), minute = 1),
                quotes(dave, "3kq", quoted, hello, toAlice(), minute = 2),
                reportsTrail(dave, "3kt", hello, toAlice(), minute = 3),
                reportsCrag(dave, "3kc", hello, toAlice(), minute = 4),
            )
        suspend fun listed() = inbox(alice).items.size.also { assertEquals(it, unread(alice).count) }
        assertEquals(5, listed())
        mute(alice, dave)
        assertEquals(0, listed())
        unmute(alice, dave)
        assertEquals(5, listed())
        block(dave, alice)
        assertEquals(0, listed())
        unblock(dave, alice)
        profile(alice, policy = MentionPolicy.FOLLOWERS)
        assertEquals(0, listed(), "she admits only her followers")
        follow(dave, alice)
        assertEquals(5, listed())
        LabelSources.trusted = listOf(labeler)
        for ((taken, uri) in each.withIndex()) {
            label(uri, "!takedown")
            assertEquals(4 - taken, listed(), uri)
        }
    }

    @Test
    fun aLabelThatOnlyWarnsComesWithTheText() = served {
        places(dave)
        val quoted = post(carol)
        val each =
            listOf(
                bio(dave, hello, toAlice(), minute = 0),
                describes(dave, "3kd", hello, toAlice(), minute = 1),
                quotes(dave, "3kq", quoted, hello, toAlice(), minute = 2),
                reportsTrail(dave, "3kt", hello, toAlice(), minute = 3),
                reportsCrag(dave, "3kc", hello, toAlice(), minute = 4),
            )
        LabelSources.trusted = listOf(labeler)
        assertTrue(inbox(alice).items.all { it.text?.labels == null })
        each.forEach { label(it, "graphic-media") }
        assertEquals(List(5) { listOf("graphic-media") }, inbox(alice).items.map { item -> item.text?.labels?.map { it.value } })
    }

    @Test
    fun aReportOnAPlaceNoLongerServedIsNotListed() = served {
        places(dave)
        reportsTrail(dave, "3kt", hello, toAlice())
        assertEquals(1, inbox(alice).items.size)
        LabelSources.trusted = listOf(labeler)
        label(woods, "!takedown")
        assertEquals(emptyList(), inbox(alice).items)
    }

    /** Over athletes of every relation and texts of every kind and audience: one is listed exactly when its own page shows it. */
    @Test
    fun aTextIsListedExactlyWhenItsPageShowsIt() = served {
        val people = listOf(alice, bob, carol, dave, erin)
        people.forEach { profile(it, policy = MentionPolicy.PUBLIC) }
        places(*people.toTypedArray())
        val quoted = post(importer)
        follow(bob, alice)
        follow(alice, bob)
        follow(carol, alice)
        follow(dave, alice)
        follow(alice, dave)
        follow(bob, carol)
        follow(carol, bob)
        block(alice, erin)
        val everyone = people.joinToString(" ") { "@${it.substringAfterLast(':')}" }
        val texts = mutableMapOf<String, String>()
        for (writer in people) {
            val facets = mentionsIn(everyone, *people.toTypedArray())
            val name = writer.substringAfterLast(':')
            for (tier in listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)) {
                texts[describes(writer, "3kd$tier$name", everyone, facets, tier = tier)] = writer
                if (tier != Visibility.SELF) texts[quotes(writer, "3kq$tier$name", quoted, everyone, facets, tier = tier)] = writer
            }
            texts[reportsTrail(writer, "3kt$name", everyone, facets)] = writer
            texts[reportsCrag(writer, "3kc$name", everyone, facets)] = writer
            texts[bio(writer, everyone, facets)] = writer
        }
        LabelSources.trusted = listOf(labeler)
        label("at://$bob/${Nsid.FEED_POST}/3kqpublicbob", "!takedown")
        label("at://$dave/${Nsid.FEED_TRAIL_REPORT}/3ktdave", "!takedown")
        var listed = 0
        for (viewer in people) {
            val items = inbox(viewer, "limit" to "100").items.map { it.address() }.toSet()
            assertEquals(items.size, unread(viewer).count, viewer)
            listed += items.size
            for ((uri, writer) in texts) {
                assertEquals(writer != viewer && shows(uri, viewer), uri in items, "$viewer $uri")
            }
        }
        assertTrue(listed > 60, "the world has plenty listed: $listed")
    }

    private fun NotificationItem.address(): String =
        when (val on = subject) {
            is NotificationSubject.Activity -> on.uri.value
            is NotificationSubject.Post -> on.uri.value
            is NotificationSubject.Report -> on.uri.value
            is NotificationSubject.Profile -> "at://${on.account.did.value}/${Nsid.ACTOR_PROFILE}/self"
            else -> error("$on")
        }

    /** Whether the page the text at [uri] is on shows it to [viewer]; a profile opens for the one who blocked it, to unblock. */
    private suspend fun HttpClient.shows(uri: String, viewer: String): Boolean {
        suspend fun opens(method: XrpcQuery<*, *>, param: String, value: String) =
            xrpc(method, mapOf(param to value), viewer).status == HttpStatusCode.OK
        return when (AtUri(uri).collection) {
            Nsid.FEED_ACTIVITY -> opens(GetActivity.method, "uri", uri)
            Nsid.FEED_POST -> opens(GetPost.method, "uri", uri)
            Nsid.ACTOR_PROFILE ->
                opens(GetProfile.method, "actor", AtUri(uri).authority) &&
                    xrpcOk(GetProfile.method, mapOf("actor" to AtUri(uri).authority), viewer).viewer?.blocking == null
            Nsid.FEED_TRAIL_REPORT -> xrpcOk(GetTrailReports.method, mapOf("segment" to woods), viewer).reports.any { it.uri.value == uri }
            else -> xrpcOk(GetSiteReports.method, mapOf("site" to flank), viewer).reports.any { it.uri.value == uri }
        }
    }

    // ---------------------------------------------------------------- Pages over both kinds

    @Test
    fun pagesGoOverBothKindsWithoutAGap() = served {
        block(alice, erin)
        repeat(30) { i ->
            val writer = if (i % 3 == 0) erin else bob
            val rkey = "3k${i.toString().padStart(2, '0')}"
            if (i % 2 == 0) describes(writer, rkey, hello, toAlice(), minute = i / 4)
            else says(writer, rkey, on = alicesRide, minute = i / 4)
        }
        val pages = mutableListOf<List<String>>()
        var cursor: String? = null
        do {
            val page = inbox(alice, *listOfNotNull("limit" to "6", cursor?.let { "cursor" to it }).toTypedArray())
            pages += page.items.told()
            cursor = page.cursor
        } while (cursor != null)
        assertEquals(20, pages.flatten().toSet().size)
        assertEquals(inbox(alice, "limit" to "100").items.told(), pages.flatten())
        assertEquals(listOf(6, 6, 6, 2), pages.map { it.size })
        val at = inbox(alice, "limit" to "100").items.map { it.at }
        assertEquals(at.sortedDescending(), at)
        assertEquals(20, unread(alice).count)
    }

    // ---------------------------------------------------------------- Older apps

    @Test
    fun anAppFromBeforeIsServedCommentsAlone() = served {
        describes(carol, "3kd", hello, toAlice(), minute = 2)
        suspend fun older() = xrpcOk(ListNotifications.method, emptyMap(), alice)
        assertEquals(emptyList(), older().items)
        assertNull(xrpcOk(GetUnreadCount.method, emptyMap(), alice).any)
        says(bob, "3k1", on = alicesRide, minute = 1)
        assertEquals(listOf("bob comment 3k1"), older().items.told())
        assertEquals(1, xrpcOk(GetUnreadCount.method, emptyMap(), alice).count)
        assertEquals(listOf("carol mention 3kd", "bob comment 3k1"), inbox(alice).items.told(), "once she updates")
        assertEquals(2, unread(alice).count)
        assertEquals(NotificationReason.MENTION, inbox(alice).items.first().reason)
    }
}
