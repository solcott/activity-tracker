package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * What a comment's @ suggests (feed/mentions, graph/mention-policy). Alice writes on carol's public ride unless a test says otherwise;
 * everyone admits everyone unless they choose less.
 */
class MentionSuggestionsTest : MentionTestBase() {
    @BeforeTest
    fun world() {
        LabelSources.trusted = listOf(labeler)
        listOf(alice, bob, carol, dave, erin).forEach { profile(it, policy = MentionPolicy.PUBLIC) }
        activity("3krun", did = carol)
    }

    @AfterTest
    fun untrust() {
        LabelSources.trusted = emptyList()
    }

    private val ride = activityUri("3krun", carol)

    private fun ApplicationTestBuilder.start() = application { appView(config, db, verifier) }

    private suspend fun HttpClient.suggest(
        q: String? = null,
        viewer: String = alice,
        subject: String = ride,
    ): GetMentionSuggestions.Output =
        xrpcOk(GetMentionSuggestions.method, listOfNotNull("subject" to subject, q?.let { "q" to it }).toMap(), viewer)

    private fun GetMentionSuggestions.Output.who() = people.map { it.account.did.value }

    private fun GetMentionSuggestions.Output.named() = places.map {
        it.path?.name ?: it.segment?.let { segment -> segment.name ?: segment.record.name } ?: it.site?.name ?: it.site!!.record.name
    }

    // ---------------------------------------------------------------- People

    @Test
    fun withNothingTypedItsTheConversation() = testApplication {
        start()
        comment("3kc1", "first", null, author = bob, minute = 1)
        comment("3kc2", "mine", null, author = alice, minute = 2)
        comment("3kc3", "later", null, author = dave, minute = 3)
        comment("3kc4", "again", null, author = bob, minute = 4)
        val people = client.suggest().people
        assertEquals(listOf(carol, bob, dave), people.map { it.account.did.value }, "its author, then the latest to comment, never alice")
        assertEquals(listOf("author", "commenter", "commenter"), people.map { it.role })
        assertEquals(people.map { it.account.did }, client.suggest("  ").people.map { it.account.did }, "blank is nothing typed")
    }

    @Test
    fun theConversationLeavesOutWhomSheMayNotMentionOrIsNotShown() = testApplication {
        start()
        comment("3kc1", "hi", null, author = bob, minute = 1)
        comment("3kc2", "hi", null, author = dave, minute = 2)
        comment("3kc3", "hi", null, author = erin, minute = 3)
        profile(bob, policy = MentionPolicy.MUTUALS)
        block(dave, alice)
        assertEquals(listOf(carol, erin), client.suggest().who(), "bob admits only mutuals, and dave blocked her")
        account(erin, active = false, status = "deactivated")
        assertEquals(listOf(carol), client.suggest().who())
    }

    @Test
    fun typingFindsPeopleByTheStartOfAHandleOrName() = testApplication {
        start()
        profile(dave, policy = MentionPolicy.PUBLIC, name = "Robert Bow")
        assertEquals(listOf(bob), client.suggest("b").who(), "one character is enough")
        assertEquals(listOf(bob), client.suggest("BOB.te").who())
        assertEquals(listOf(dave), client.suggest("robert b").who())
        assertEquals(listOf(dave), client.suggest("bow").who(), "a word of the name, from three characters")
        assertEquals(emptyList(), client.suggest("bo").who() - bob)
        assertEquals(emptyList(), client.suggest("obert").who(), "never the middle of one")
        assertEquals(emptyList(), client.suggest("alice").who(), "never herself")
    }

    @Test
    fun betterMatchesComeFirstThenTheConversationThenThoseSheFollows() = testApplication {
        start()
        val named = listOf("sama", "samb", "samc", "samd").map { "did:plc:$it" }
        named.forEach { profile(it, policy = MentionPolicy.PUBLIC) }
        assertEquals(named, client.suggest("sam").who(), "by handle")
        follow(alice, named[1])
        assertEquals(listOf(named[1], named[0], named[2], named[3]), client.suggest("sam").who(), "whom she follows")
        follow(alice, named[2])
        follow(named[2], alice)
        assertEquals(listOf(named[2], named[1], named[0], named[3]), client.suggest("sam").who(), "a mutual before a one-way follow")
        comment("3kc1", "hi", null, author = named[3])
        assertEquals(listOf(named[3], named[2], named[1], named[0]), client.suggest("sam").who(), "the conversation first")
        profile(dave, policy = MentionPolicy.PUBLIC, name = "Sam")
        assertEquals(named[3], client.suggest("sam").who().first(), "a handle's start is a better match than a name's")
        assertEquals(4, client.suggest("sam").people.size)
    }

    @Test
    fun atMostFourWhoAdmitHerThenTwoWhoDont() = testApplication {
        start()
        val open = (1..7).map { "did:plc:sam$it" }
        val closed = (1..5).map { "did:plc:sal$it" }
        open.forEach { profile(it, policy = MentionPolicy.PUBLIC) }
        closed.forEach { profile(it, policy = MentionPolicy.FOLLOWERS) }
        val people = client.suggest("sa").people
        assertEquals(open.take(4) + closed.take(2), people.map { it.account.did.value })
        assertEquals(List(4) { null } + List(2) { MentionPolicy.FOLLOWERS }, people.map { it.refusedBy })
        profile(closed[0])
        assertEquals(MentionPolicy.MUTUALS, client.suggest("sal1").people.single().refusedBy, "never chosen")
        organization(closed[0])
        assertNull(client.suggest("sal1").people.single().refusedBy, "an organization's default is everyone")
    }

    @Test
    fun aFollowWaitingForApprovalDoesntAdmitHer() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.FOLLOWERS, extra = """"followPolicy":"approve",""")
        follow(alice, bob)
        assertEquals(MentionPolicy.FOLLOWERS, client.suggest("bob").people.single().refusedBy)
        approve(bob, alice)
        assertNull(client.suggest("bob").people.single().refusedBy)
    }

    @Test
    fun aBlockEitherWayAnUnverifiedHandleAndAHiddenAccountAreNeverListed() = testApplication {
        start()
        block(bob, alice)
        block(alice, dave)
        assertEquals(emptyList(), client.suggest("bob").who())
        assertEquals(emptyList(), client.suggest("dave").who())
        assertEquals(listOf(bob), client.suggest("bob", viewer = erin).who())
        account(erin, active = false, status = "takendown")
        assertEquals(emptyList(), client.suggest("erin").who())
        profile("did:plc:nobody", policy = MentionPolicy.PUBLIC, name = "Zed Nobody")
        assertEquals(listOf("did:plc:nobody"), client.suggest("zed").who())
        unverify("did:plc:nobody")
        assertEquals(emptyList(), client.suggest("zed").who())
        assertEquals(emptyList(), client.suggest("handle.inv").who())
    }

    @Test
    fun aReservedNameFindsNobody() = testApplication {
        start()
        profile(dave, policy = MentionPolicy.PUBLIC, name = "Activity Tracker")
        assertEquals(listOf(dave), client.suggest("activity tr").who())
        IdentityOperations(db).reserve("Activity Tracker", emptyList(), emptyList(), notes = null, by = Did("did:plc:operator"))
        assertEquals(emptyList(), client.suggest("activity tr").who())
        assertEquals(listOf(dave), client.suggest("dave").who(), "the handle still does")
    }

    @Test
    fun aQueryIsTextNotAPattern() = testApplication {
        start()
        assertEquals(emptyList(), client.suggest("%").who())
        assertEquals(emptyList(), client.suggest("b_b").who())
    }

    // ---------------------------------------------------------------- Who is within which audience

    @Test
    fun withinIsTheAuthorsNarrowestAudienceThatHasThem() = testApplication {
        start()
        suspend fun within(q: String) = client.suggest(q).people.single().within
        assertEquals(Visibility.SELF, within("carol"))
        assertEquals(Visibility.PUBLIC, within("bob"))
        follow(carol, bob)
        assertEquals(Visibility.PUBLIC, within("bob"), "her following him doesn't let him read what she shares with followers")
        follow(bob, carol)
        assertEquals(Visibility.MUTUALS, within("bob"))
        unfollow(carol, bob)
        assertEquals(Visibility.FOLLOWERS, within("bob"))
        profile(carol, policy = MentionPolicy.PUBLIC, extra = """"followPolicy":"approve",""")
        follow(dave, carol)
        assertEquals(Visibility.PUBLIC, within("dave"), "a request isn't a follow yet")
        approve(carol, dave)
        assertEquals(Visibility.FOLLOWERS, within("dave"))
    }

    @Test
    fun aBlockWithTheAuthorCantBeToldFromTheAnswer() = testApplication {
        start()
        follow(bob, carol)
        val before = client.suggest("bob").people.single()
        assertEquals(Visibility.FOLLOWERS, before.within)
        block(bob, carol)
        assertEquals(before, client.suggest("bob").people.single())
        unblock(bob, carol)
        block(carol, bob)
        assertEquals(before, client.suggest("bob").people.single(), "either way, it says the same")
    }

    // ---------------------------------------------------------------- Places

    /** Carol's ride along Wiggly Woods and, further north on no trail, the segment Loose End. */
    private fun rideThrough(tier: String = Visibility.PUBLIC) {
        matching(true, did = carol)
        trail("wiggly", "Wiggly Woods")
        segment("3kon", did = carol, name = "Woods climb")
        segment("3koff", path = listOf(0.0 to 2000.0, 0.0 to 3000.0), did = carol, name = "Loose End")
        activity("3krun", tier = tier, did = carol)
        track("3krun", listOf(listOf(0.0 to -100.0, 0.0 to 3100.0)), did = carol)
        match()
        assertEquals(2, efforts().size)
    }

    @Test
    fun theRidesPlacesComeInTheOrderItReachedThem() = testApplication {
        start()
        rideThrough()
        val output = client.suggest()
        assertEquals(listOf("Wiggly Woods", "Loose End"), output.named(), "the trail a segment lies on, and one on none itself")
        assertEquals(listOf(true, true), output.places.map { it.onSubject })
        assertEquals(listOf(null, null), output.places.map { it.distanceMeters }, "on it, not away from it")
        assertEquals(listOf("Wiggly Woods"), client.suggest("w").named(), "one character searches only these")
        assertEquals(true, client.suggest("wig").places.single().onSubject)
    }

    @Test
    fun aHiddenMapSaysNothingOfWhereItWas() = testApplication {
        start()
        rideThrough()
        riddenTrail("ridgefar", "Ridge Trail", 9000.0)
        riddenTrail("ridgenear", "Ridge Trail", 4000.0)
        val shown = client.suggest("ridge").places
        assertEquals(listOf("ridgenear", "ridgefar"), shown.map { it.path!!.uri.rkey }, "the nearer of one name first")
        assertEquals(4000.0, assertNotNull(shown[0].distanceMeters).toDouble(), absoluteTolerance = 100.0)

        put(
            carol,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3krun",
            """{"activity":"$ride","polyline":"_p~iF~ps|U","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        match()
        assertEquals(emptyList(), client.suggest().places)
        assertEquals(listOf(carol), client.suggest().who(), "the people stay")
        val hidden = client.suggest("ridge").places
        assertEquals(listOf(null, null), hidden.map { it.distanceMeters })
        assertEquals(listOf("ridgefar", "ridgenear"), hidden.map { it.path!!.uri.rkey }, "by name, then an order that says nothing")
        setStatus(segmentUri("3kon", carol), SegmentStatus.ACTIVE)
        assertNull(client.suggest("wiggly").places.single().onSubject, "found by its name alone")
        assertEquals(true, client.suggest("wiggly", viewer = carol).places.single().onSubject, "her own she sees")
    }

    @Test
    fun aPlaceSheIsNotServedIsntOffered() = testApplication {
        start()
        rideThrough()
        trail("ridge", "Ridge Trail")
        assertEquals(listOf("Ridge Trail"), client.suggest("ridge").named())
        label(pathUri("ridge"), "!takedown")
        assertEquals(emptyList(), client.suggest("ridge").named())
        setStatus(segmentUri("3koff", carol), SegmentStatus.ARCHIVED)
        assertEquals(listOf("Wiggly Woods"), client.suggest().named())
        assertEquals(emptyList(), client.suggest("loose").named())
    }

    @Test
    fun aProposedSegmentAndASiteAreFoundByName() = testApplication {
        start()
        segment("3kp", path = listOf(500.0 to 0.0, 500.0 to 1000.0), name = "Quarry Loop")
        site("quarry", "Blue Quarry")
        val places = client.suggest("quarry").places
        assertEquals(listOf(segmentUri("3kp")), places.mapNotNull { it.segment?.uri?.value })
        assertEquals(listOf(siteUri("quarry")), places.mapNotNull { it.site?.uri?.value })
        assertEquals("Quarry Loop", client.suggest("quarry").named().first(), "a name that starts with it before a word that does")
        assertEquals(emptyList(), client.suggest("q").places, "one character isn't searched for")
    }

    @Test
    fun aSegmentsNameFindsTheSegmentNotTheTrailItLiesOn() = testApplication {
        start()
        rideThrough()
        riddenTrail("hawk", "Hawkeye", 4000.0)
        val away = client.suggest("climb hawk").places.single()
        assertEquals("Climb hawk", away.segment?.record?.name, "the trail it lies on is called something else")
        assertEquals(4000.0, assertNotNull(away.distanceMeters).toDouble(), absoluteTolerance = 100.0)
        assertEquals(listOf("Hawkeye"), client.suggest("hawk").named(), "the trail itself when it's the one named, and once")

        setStatus(segmentUri("3kon", carol), SegmentStatus.ACTIVE)
        val ridden = client.suggest("woods climb").places.single()
        assertEquals(segmentUri("3kon", carol), ridden.segment?.uri?.value)
        assertEquals(true, ridden.onSubject)
        assertNull(ridden.distanceMeters)
    }

    @Test
    fun aGroupOnNoTrailIsOneSuggestion() = testApplication {
        start()
        segment("3ka", name = "Mill Lane")
        segment("3kb", name = "Mill Lane too", sport = "ride")
        assertEquals(listOf(segmentUri("3ka")), client.suggest("mill lane").places.map { it.segment?.uri?.value })
    }

    @Test
    fun atMostFourPlaces() = testApplication {
        start()
        (1..6).forEach { riddenTrail("oak$it", "Oak $it", it * 2000.0) }
        assertEquals(listOf("Oak 1", "Oak 2", "Oak 3", "Oak 4"), client.suggest("oak").named())
    }

    /** A trail named [name], [east] meters along, with the live segment a search lists it for. */
    private fun riddenTrail(rkey: String, name: String, east: Double) {
        val line = listOf(east to 0.0, east to 1000.0)
        trail(rkey, name, line)
        segment("3kon$rkey", path = line, did = carol, name = "Climb $rkey")
        setStatus(segmentUri("3kon$rkey", carol), SegmentStatus.ACTIVE)
    }

    // ---------------------------------------------------------------- Subjects

    @Test
    fun aSubjectSheMayNotSeeIsNotFound() = testApplication {
        start()
        activity("3kfol", tier = Visibility.FOLLOWERS, did = carol)
        suspend fun refused(subject: String, viewer: String? = alice) =
            client.xrpcError(GetMentionSuggestions.method, mapOf("subject" to subject), viewer)
        assertEquals(GetMentionSuggestions.NOT_FOUND, refused(activityUri("3kfol", carol)))
        follow(alice, carol)
        assertEquals(listOf(carol), client.suggest(subject = activityUri("3kfol", carol)).who())
        assertEquals(GetMentionSuggestions.NOT_FOUND, refused(activityUri("3knone", carol)))
        assertEquals(GetMentionSuggestions.NOT_FOUND, refused("at://$carol/${Nsid.CLUB_THREAD}/3kt"), "clubs don't take mentions yet")
        assertEquals(GetMentionSuggestions.NOT_FOUND, refused(pathUri("wiggly")))
        block(carol, alice)
        assertEquals(GetMentionSuggestions.NOT_FOUND, refused(ride))
        assertEquals(HttpStatusCode.Unauthorized, client.xrpc(GetMentionSuggestions.method, mapOf("subject" to ride)).status)
    }
}
