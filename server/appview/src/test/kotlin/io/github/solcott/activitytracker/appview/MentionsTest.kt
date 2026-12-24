package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.Subject
import io.github.solcott.activitytracker.appview.api.blocked
import io.github.solcott.activitytracker.appview.api.commentViews
import io.github.solcott.activitytracker.appview.api.follows
import io.github.solcott.activitytracker.appview.api.relationsBetween
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.placeOrNull
import io.ktor.client.HttpClient
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.core.statements.api.PreparedStatementApi
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Mentions in comments: how they're indexed, whose are served as links and to whom (graph/mention-policy, feed/mentions), malformed ones,
 * and that a page's cost doesn't grow with them. Alice's comment on carol's public ride mentions bob unless a test says otherwise.
 */
class MentionsTest : MentionTestBase() {
    @BeforeTest
    fun world() {
        LabelSources.trusted = listOf(labeler)
        listOf(alice, bob, carol, dave, erin).forEach { profile(it) }
        activity("3krun", did = carol)
    }

    @AfterTest
    fun untrust() {
        LabelSources.trusted = emptyList()
    }

    private val hello = "@bob.test nice"

    private fun mentionBob(author: String = alice) = comment("3kc1", hello, listOf(facet(hello, "@bob.test", person(bob))), author = author)

    private fun ApplicationTestBuilder.start() = application { appView(config, db, verifier) }

    private suspend fun HttpClient.comments(viewer: String?, subject: String = activityUri("3krun", carol)): List<CommentView> =
        xrpcOk(GetComments.method, mapOf("uri" to subject), viewer).let { page ->
            page.threads!!.flatMap { listOfNotNull(it.root) + it.replies }
        }

    /** Whom [viewer] is served as mentioned in alice's one comment, by DID; null when its view has no facets. */
    private suspend fun HttpClient.linked(viewer: String?): List<String>? =
        comments(viewer).single().facets?.flatMap { it.features }?.map { (it as FacetFeature.Mention).did.value }

    private fun stored(uri: AtUri): String? = runBlocking {
        db.tx { Comments.selectAll().where { Comments.uri eq uri.value }.single()[Comments.facets] }
    }

    private fun policy(did: String): String? = runBlocking {
        db.tx { Actors.selectAll().where { Actors.did eq did }.single()[Actors.mentionPolicy] }
    }

    // ---------------------------------------------------------------- Indexing

    @Test
    fun aCommentsFacetsAreIndexedFromTheRepoAndTheSpace() {
        val facets = listOf(facet(hello, "@bob.test", person(bob)))
        assertNotNull(stored(comment("3kc1", hello, facets)))
        assertNotNull(stored(comment("3kc2", hello, facets, audience = Visibility.FOLLOWERS)))
        assertNull(stored(comment("3kc3", hello, null)))
        assertNull(stored(comment("3kc4", hello, emptyList())), "an empty list is none")
    }

    @Test
    fun aProfilesPolicyIsIndexedAndClearedWithIt() {
        assertNull(policy(bob), "never chosen")
        for (known in MentionPolicy.all) {
            profile(bob, policy = known)
            assertEquals(known, policy(bob))
        }
        profile(bob, policy = "friends")
        assertEquals(MentionPolicy.MUTUALS, policy(bob), "one we don't know is the narrowest")
        profile(bob)
        assertNull(policy(bob), "the field removed")
        profile(bob, policy = MentionPolicy.PUBLIC)
        commit(bob, Nsid.ACTOR_PROFILE, "self", null)
        assertNull(policy(bob), "the profile deleted")
    }

    // ---------------------------------------------------------------- Whom each policy admits

    @Test
    fun withoutAPolicyOnlyMutualsCount() = testApplication {
        start()
        mentionBob()
        assertNull(client.linked(alice), "strangers")
        follow(alice, bob)
        assertNull(client.linked(alice), "she follows him alone")
        follow(bob, alice)
        assertEquals(listOf(bob), client.linked(alice))
        assertEquals(listOf(bob), client.linked(null), "and for someone signed out")
        unfollow(alice, bob)
        assertNull(client.linked(alice), "he follows her alone")
    }

    @Test
    fun anOrganizationWithoutAPolicyAdmitsEveryone() = testApplication {
        start()
        mentionBob()
        organization(bob)
        assertEquals(listOf(bob), client.linked(dave))
        profile(bob, policy = MentionPolicy.MUTUALS)
        assertNull(client.linked(dave), "unless it chose")
        profile(bob, policy = "friends")
        assertNull(client.linked(dave), "or states one we don't know")
    }

    @Test
    fun followersAdmitsAnEffectiveFollowAlone() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.FOLLOWERS, extra = """"followPolicy":"approve",""")
        mentionBob()
        assertNull(client.linked(alice))
        follow(alice, bob)
        assertNull(client.linked(alice), "waiting for his approval")
        approve(bob, alice)
        assertEquals(listOf(bob), client.linked(alice))
    }

    @Test
    fun aChangeOfPolicyAppliesToOldMentions() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC)
        mentionBob()
        for (viewer in listOf(alice, bob, dave, null)) assertEquals(listOf(bob), client.linked(viewer), "for $viewer")
        profile(bob, policy = MentionPolicy.MUTUALS)
        for (viewer in listOf(alice, bob, dave, null)) assertNull(client.linked(viewer), "for $viewer")
        profile(bob, policy = MentionPolicy.PUBLIC)
        assertEquals(listOf(bob), client.linked(alice))
    }

    @Test
    fun aBlockBetweenTheTwoCountsUnderPublic() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC)
        mentionBob()
        block(bob, alice)
        assertNull(client.linked(alice), "for the writer")
        assertNull(client.linked(dave), "for anyone")
        unblock(bob, alice)
        block(alice, bob)
        assertNull(client.linked(dave), "whoever made it")
        unblock(alice, bob)
        assertEquals(listOf(bob), client.linked(dave))
    }

    @Test
    fun anAthleteMayNameThemselves() = testApplication {
        start()
        mentionBob(author = bob)
        assertEquals(listOf(bob), client.linked(dave))
    }

    @Test
    fun theRulesFollowsAndBlocksAreTheAppsOwn() {
        val everyone = listOf(alice, bob, carol, dave, erin)
        profile(bob, extra = """"followPolicy":"approve",""")
        follow(alice, bob)
        follow(carol, bob)
        approve(bob, carol)
        follow(bob, carol)
        follow(dave, erin)
        follow(erin, dave)
        block(erin, dave)
        block(alice, carol)
        runBlocking {
            db.tx {
                val relations = relationsBetween(everyone, everyone)
                for (a in everyone) for (b in everyone) {
                    assertEquals(follows(a, b), relations.follows(a, b), "$a follows $b")
                    val rule = blocked(stringParam(a), stringParam(b))
                    val blocks = Actors.select(Actors.did).where { rule }.any()
                    assertEquals(blocks, relations.blocked(a, b), "$a and $b")
                }
            }
        }
    }

    // ---------------------------------------------------------------- Who sees a person's mention

    @Test
    fun aReaderInABlockWithThePersonReadsPlainText() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC)
        mentionBob()
        block(bob, erin)
        assertNull(client.linked(erin))
        assertEquals(listOf(bob), client.linked(dave))
    }

    @Test
    fun someoneHiddenSignedOutIsPlainTextSignedOut() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC, extra = """"hideWhenSignedOut":true,""")
        mentionBob()
        assertNull(client.linked(null))
        assertEquals(listOf(bob), client.linked(dave))
    }

    @Test
    fun anAccountThatIsntServedOrIndexedIsPlainText() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC)
        mentionBob()
        account(bob, active = false, status = "deactivated")
        assertNull(client.linked(dave))
        account(bob, active = true, status = null)
        label(bob, "!hide")
        assertNull(client.linked(dave), "hidden by a label")
        label(bob, "!hide", neg = true)
        assertEquals(listOf(bob), client.linked(dave))
        account(bob, active = false, status = "deleted")
        assertNull(client.linked(dave), "gone")
        assertEquals(hello, client.comments(dave).single().text)
    }

    @Test
    fun aMentionNeverWidensWhoReads() = testApplication {
        start()
        activity("3kfol", tier = Visibility.FOLLOWERS, did = carol)
        follow(alice, carol)
        profile(dave, policy = MentionPolicy.PUBLIC)
        val text = "@dave.test look"
        val ride = activityUri("3kfol", carol)
        comment("3kc1", text, listOf(facet(text, "@dave.test", person(dave))), subject = ride, audience = Visibility.FOLLOWERS)
        assertEquals("NotFound", client.xrpcError(GetComments.method, mapOf("uri" to ride), dave))
        assertEquals(1, client.comments(alice, ride).single().facets?.size)
    }

    // ---------------------------------------------------------------- Places

    @Test
    fun placesOpenForWhoeverTheirPageOpensFor() = testApplication {
        start()
        trail("wiggly", "Wiggly Woods")
        segment("3ks", name = "Hill")
        site("reef", "Blue Hole", east = 9000.0)
        val text = "Wiggly Woods, Hill, Blue Hole"
        val places = listOf(pathUri("wiggly"), segmentUri("3ks"), siteUri("reef"))
        comment("3kc1", text, text.split(", ").zip(places) { name, uri -> facet(text, name, place(uri)) })
        suspend fun served(viewer: String?) =
            client.comments(viewer).single().facets.orEmpty().flatMap { it.features }.mapNotNull { it.placeOrNull()?.value }
        for (viewer in listOf(alice, dave, null)) assertEquals(places, served(viewer), "for $viewer")
        label(siteUri("reef"), "!takedown")
        assertEquals(places.take(2), served(dave), "the site taken down")
        label(pathUri("wiggly"), "!hide")
        assertEquals(listOf(segmentUri("3ks")), served(dave), "the trail hidden")
        account(alice, active = false, status = "suspended")
        assertEquals(emptyList(), client.comments(dave), "her comment goes with her")
        account(alice, active = true, status = null)
        commit(alice, Nsid.FEED_SEGMENT, "3ks", null)
        assertNull(client.comments(dave).single().facets, "the segment deleted")
    }

    @Test
    fun aHandedOffSegmentsMentionStillOpens() = testApplication {
        start()
        segment("3ks", name = "Hill")
        setStatus(segmentUri("3ks"), "active")
        comment("3kc1", "Hill", listOf(facet("Hill", "Hill", place(segmentUri("3ks")))), author = dave)
        commit(alice, Nsid.FEED_SEGMENT, "3ks", null)
        assertNull(client.comments(dave).single().facets, "waiting to be republished")
        val id = io.github.solcott.activitytracker.appview.index.handoffId(segmentUri("3ks"))
        commit(importer, Nsid.FEED_SEGMENT, id, segmentJson())
        assertEquals(1, client.comments(dave).single().facets?.size)
    }

    @Test
    fun aRecordThatIsntAPlaceIsPlainText() = testApplication {
        start()
        val text = "this ride"
        val json =
            """{"subject":{"uri":"${activityUri("3krun", carol)}","cid":"bafyrun"},"text":"$text","facets":[{"index":{"byteStart":0,""" +
                """"byteEnd":9},"features":[{"${'$'}type":"${Nsid.RICHTEXT_FACET}#place","uri":"${activityUri("3krun", carol)}"}]}],""" +
                """"createdAt":"2026-10-14T10:00:00Z"}"""
        commit(alice, Nsid.FEED_COMMENT, "3kc1", json)
        assertNull(client.comments(dave).single().facets)
    }

    // ---------------------------------------------------------------- Malformed mentions

    @Test
    fun malformedRangesAreLeftOutAndTheRestServed() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC)
        val text = "Très 🚵 @bob.test"
        val sound = facet(text, "@bob.test", person(bob))
        fun range(start: Int, end: Int) = RichTextFacet(RichTextFacet.ByteSlice(start, end), listOf(person(bob)))
        val size = text.encodeToByteArray().size
        val malformed =
            mapOf(
                "empty" to range(3, 3),
                "backwards" to range(4, 1),
                "before the text" to range(-1, 2),
                "past its end" to range(0, size + 1),
                "within è" to range(0, 3),
                "within the emoji" to range(8, 10),
                "over a sound one" to range(size - 2, size),
                "of nothing" to sound.copy(index = RichTextFacet.ByteSlice(0, 2), features = emptyList()),
                "of a link" to sound.copy(features = listOf(FacetFeature.Link("https://example.com"))),
            )
        for ((what, facet) in malformed) {
            comment("3kc1", text, listOf(facet, sound))
            val view = client.comments(dave).single()
            assertEquals(listOf(sound), view.facets, what)
            assertEquals(text, view.text, what)
        }
        comment("3kc1", text, listOf(range(0, size + 1)))
        assertNull(client.comments(dave).single().facets, "none left is no field")
        comment("3kc1", text, listOf(sound, range(0, 2)))
        assertEquals(listOf(0, size - 9), client.comments(dave).single().facets?.map { it.index.byteStart }, "in the text's order")
    }

    // ---------------------------------------------------------------- Every way comments are read

    @Test
    fun threadsRepliesAndLookupsServeMentions() = testApplication {
        start()
        profile(bob, policy = MentionPolicy.PUBLIC)
        val root = mentionBob()
        val reply = comment("3kc2", hello, listOf(facet(hello, "@bob.test", person(bob))), author = dave, root = root, minute = 1)
        val ride = mapOf("uri" to activityUri("3krun", carol))
        val thread = client.xrpcOk(GetComments.method, ride, erin).threads!!.single()
        assertEquals(listOf(1, 1), (listOfNotNull(thread.root) + thread.replies).map { it.facets?.size })
        val replies = client.xrpcOk(GetComments.method, ride + ("root" to root.value), erin).comments
        assertEquals(listOf(1), replies.map { it.facets?.size })
        val asked = client.xrpcOk(GetComments.method, ride + ("uris" to reply.value), erin).comments
        assertEquals(listOf(1), asked.map { it.facets?.size })
    }

    @Test
    fun aPagesQueriesDontGrowWithItsMentions() {
        trail("wiggly", "Wiggly Woods")
        val people = (0 until 12).map { "did:plc:p$it" }.onEach { profile(it, policy = MentionPolicy.PUBLIC) }
        people.forEachIndexed { i, did ->
            val text = "@someone Wiggly Woods"
            val facets = listOf(facet(text, "@someone", person(did)), facet(text, "Wiggly Woods", place(pathUri("wiggly"))))
            comment("3kc$i", text, facets, author = people[(i + 1) % people.size], minute = i)
        }
        fun statements(uris: List<String>): Int = runBlocking {
            db.tx {
                val rows = Comments.selectAll().where { Comments.uri inList uris }.toList()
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
                val views = commentViews(rows, Subject.ACTIVITY, Did(erin), carol, AvatarUrls("http://localhost"))
                assertEquals(uris.size * 2, views.sumOf { it.facets.orEmpty().size })
                count
            }
        }
        val all = people.indices.map { i -> "at://${people[(i + 1) % people.size]}/${Nsid.FEED_COMMENT}/3kc$i" }
        statements(all.take(1)) // The first read also loads the reserved names, which the process then keeps.
        assertEquals(statements(all.take(1)), statements(all))
    }
}
