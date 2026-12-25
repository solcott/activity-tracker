package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** What an @ suggests in a club's threads, the comments on them and its description (feed/mentions). */
class ClubMentionSuggestionsTest : ClubMentionFixture() {
    private fun served(block: suspend HttpClient.() -> Unit) = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        client.block()
    }

    private suspend fun HttpClient.ask(viewer: String, vararg params: Pair<String, String>): HttpResponse {
        // As the handle checks would have: an account whose handle isn't verified is never offered.
        transaction(db) { Actors.select(Actors.did).map { Did(it[Actors.did]) } }.forEach { indexer.recheckHandle(it) }
        return query(
            Nsid.FEED_GET_MENTION_SUGGESTIONS,
            params.joinToString("&") { (name, value) -> "$name=${value.encodeURLParameter()}" },
            viewer,
        )
    }

    private suspend fun HttpClient.suggested(viewer: String, vararg params: Pair<String, String>): GetMentionSuggestions.Output {
        val response = ask(viewer, *params)
        val body = response.bodyAsText()
        assertEquals(HttpStatusCode.OK, response.status, body)
        val answer = decode(body, GetMentionSuggestions.Output.serializer())
        assertTrue(answer.people.all { it.within == null && it.refusedBy == null }, "neither is said of a club's text")
        return answer
    }

    private suspend fun HttpClient.newThread(q: String = "", viewer: String = alice) =
        suggested(viewer, "club" to CLUB, "clubText" to "thread", "q" to q)

    private suspend fun HttpClient.onThread(uri: String, q: String = "", viewer: String = alice) =
        suggested(viewer, "subject" to uri, "q" to q)

    private suspend fun HttpClient.description(q: String = "", viewer: String = alice) =
        suggested(viewer, "club" to CLUB, "clubText" to "description", "q" to q)

    /** Each person as `dave member`, and `dan - out` for one outside the club. */
    private fun GetMentionSuggestions.Output.told() = people.map {
        listOfNotNull(it.account.did.value.substringAfterLast(':'), it.role ?: "-", "out".takeIf { _ -> it.notMember == true })
            .joinToString(" ")
    }

    @Test
    fun aMemberIsOfferedWhateverTheyChoseAndSomeoneOutsideIsNot() = served {
        riders()
        admits(DAVE, MentionPolicy.MUTUALS)
        admits("did:plc:dan", MentionPolicy.PUBLIC)
        assertEquals(listOf("dave member", "dan - out"), newThread("da").told())
        block(DAVE, alice)
        assertEquals(listOf("dan - out"), newThread("da").told(), "a block, either way, with nothing said of it")
        unblock(DAVE, alice)
        bans(DAVE)
        assertEquals(listOf("dan - out", "dave - out"), newThread("da").told().sorted())
    }

    @Test
    fun anAccountTheClubTookDownIsOfferedNeitherAsAMemberNorAsSomeoneOutside() = served {
        riders(carolJoins = true)
        joins(bob, "admin", "member")
        admits(DAVE, MentionPolicy.PUBLIC)
        admits(bob, MentionPolicy.PUBLIC)
        val uri = names(alice, "3t1", "Hello")
        threadComment(DAVE, "3c1", uri, minutesIn = 1)
        assertEquals(listOf("dave member"), newThread("dave").told())
        assertEquals(listOf("alice author", "dave commenter"), onThread(uri, viewer = carol).told())
        assertEquals(listOf("alice owner", "bob admin"), newThread(viewer = carol).told())

        clubLabel(members, "3l1", DAVE, "!takedown")
        clubLabel(members, "3l2", bob, "!takedown")
        assertEquals(emptyList(), newThread("dave").told())
        assertEquals(emptyList(), onThread(uri, "dave", viewer = carol).told())
        assertEquals(listOf("alice author"), onThread(uri, viewer = carol).told())
        assertEquals(listOf("alice owner"), newThread(viewer = carol).told(), "one who runs the club too")
        assertEquals(emptyList(), description("dave").told(), "though anyone may mention them")
        assertEquals(emptyList(), suggested(alice, "club" to CLUB, "clubText" to "thread", "mentioned" to DAVE).told())
        assertEquals(listOf("alice owner"), newThread("ali", viewer = DAVE).told(), "they still write there")
    }

    @Test
    fun atMostFourMembersThenTwoOutside() = served {
        riders()
        (1..6).forEach {
            admits("did:plc:mem$it", MentionPolicy.MUTUALS)
            joins("did:plc:mem$it")
        }
        (7..9).forEach { admits("did:plc:mem$it", MentionPolicy.PUBLIC) }
        val told = newThread("mem").told()
        assertEquals(4, told.count { it.endsWith("member") })
        assertEquals(List(4) { false } + List(2) { true }, told.map { it.endsWith("out") })
    }

    @Test
    fun aNewThreadsBareAtOffersThoseWhoRunTheClub() = served {
        riders()
        assertEquals(emptyList(), newThread().told(), "she runs it alone")
        joins(carol, "moderator", "member")
        joins(bob, "admin", "member")
        joins(ERIN, "owner", "member")
        admits(ERIN, null)
        assertEquals(listOf("erin owner", "bob admin", "carol moderator"), newThread().told())
        assertEquals(listOf("alice owner", "erin owner", "bob admin", "carol moderator"), newThread(viewer = DAVE).told())
        bans(bob)
        assertEquals(listOf("erin owner", "carol moderator"), newThread().told())
    }

    @Test
    fun aRoleTheAppDoesntKnowReadsAsTheHighestItDoes() = served {
        riders()
        joins(DAVE, "treasurer", "member")
        joins(bob, "treasurer", "moderator", "admin")
        assertEquals(listOf("dave member"), newThread("dave").told())
        assertEquals(listOf("bob admin"), newThread("bob").told())
        joins(DAVE, "app", "member")
        assertTrue(
            newThread("dave").people.none { it.account.did.value == DAVE },
            "an app that reads the club is nobody to name, in it or out",
        )
    }

    @Test
    fun aCommentsBareAtOffersTheConversationWhileItsPeopleAreMembers() = served {
        riders(carolJoins = true)
        val uri = names(alice, "3t1", "Hello")
        threadComment(carol, "3c1", uri, minutesIn = 1)
        threadComment(bob, "3c2", uri, minutesIn = 2)
        assertEquals(listOf("alice author", "carol commenter"), onThread(uri, viewer = bob).told())
        assertEquals(
            listOf("alice author"),
            onThread(uri, "ali", viewer = bob).told(),
            "the part in the thread before the role in the club",
        )
        leaves(alice)
        assertEquals(listOf("carol commenter"), onThread(uri, viewer = bob).told())
    }

    @Test
    fun onlyThoseWhoMayReadTheDiscussionsAreAnswered() = served {
        riders()
        val uri = names(alice, "3t1", "Hello")
        suspend fun refused(viewer: String, vararg params: Pair<String, String>) {
            val response = ask(viewer, *params, "q" to "a")
            assertEquals(HttpStatusCode.BadRequest, response.status, params.toString())
            assertTrue("NotFound" in response.bodyAsText())
        }
        refused(carol, "subject" to uri)
        refused(carol, "subject" to threadUri(alice, "3none"))
        refused(carol, "club" to CLUB, "clubText" to "thread")
        refused(carol, "club" to "did:plc:none", "clubText" to "thread")
        refused(carol, "club" to CLUB, "clubText" to "description")
        refused(bob, "club" to CLUB, "clubText" to "description")
        bans(bob)
        refused(bob, "subject" to uri)
        for (odd in listOf(arrayOf("club" to CLUB), arrayOf("clubText" to "thread"), arrayOf("club" to CLUB, "clubText" to "rules"))) {
            val response = ask(alice, *odd, "q" to "a")
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertTrue("InvalidRequest" in response.bodyAsText())
        }
    }

    @Test
    fun aDescriptionOffersWhomTheClubCanName() = served {
        riders()
        admits("did:plc:wanda", MentionPolicy.MUTUALS)
        joins("did:plc:wanda")
        admits("did:plc:walt", MentionPolicy.MUTUALS)
        admits("did:plc:wade", MentionPolicy.PUBLIC)
        commit("did:plc:wasatch", Nsid.ACTOR_PROFILE, "self", """{"displayName":"Wasatch","createdAt":"2026-10-01T00:00:00Z"}""")
        organization("did:plc:wasatch")
        assertEquals("wanda member", description("wa").told().first())
        assertEquals(setOf("wanda member", "wade -", "wasatch -"), description("wa").told().toSet())
        assertEquals(emptyList(), description().told(), "nothing before the first letter")
        assertEquals(
            setOf("wade -", "wasatch -"),
            suggested(alice, "clubText" to "description", "q" to "wa").told().toSet(),
            "Create club, with no members yet",
        )
        block("did:plc:wade", CLUB)
        assertEquals(setOf("wanda member", "wasatch -"), description("wa").told().toSet(), "a block with the club, whose words they are")
    }

    @Test
    fun beingListedChangesNothingInTheAnswer() = served {
        riders(membersShown = true)
        suspend fun answer() = ask(alice, "club" to CLUB, "clubText" to "description", "q" to "dave").bodyAsText()
        val listed = answer()
        unlistMember(DAVE, CLUB)
        assertEquals(listed, answer())
        assertTrue("member" in listed)
    }

    @Test
    fun thoseAlreadyMentionedComeWithTheirPlaceInTheClub() = served {
        riders()
        admits(ERIN, MentionPolicy.PUBLIC)
        val ask = arrayOf("mentioned" to DAVE, "mentioned" to ERIN)
        assertEquals(
            setOf("dave member", "erin - out"),
            suggested(alice, "club" to CLUB, "clubText" to "thread", *ask).told().toSet(),
        )
        assertEquals(setOf("dave member", "erin -"), suggested(alice, "club" to CLUB, "clubText" to "description", *ask).told().toSet())
    }
}
