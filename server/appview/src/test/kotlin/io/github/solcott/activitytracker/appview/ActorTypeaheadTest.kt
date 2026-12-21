package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Sign-in's handle suggestions (auth/handle-typeahead): prefix matches ranked exact handle, handle, name, a word of the name; only accounts
 * served to someone signed out (profile/signed-out-visibility); only did, handle, name and avatar; the same answer signed in.
 */
class ActorTypeaheadTest : IdentityFixture() {
    private val alix = "did:plc:alix"
    private val nora = "did:plc:nora"
    private val maria = "did:plc:maria"

    private suspend fun HttpClient.suggest(q: String, viewer: String? = null, limit: Int? = null): List<String> {
        val response = raw(q, viewer, limit)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), SearchActorsTypeahead.Output.serializer()).actors.map { it.handle.value }
    }

    private suspend fun HttpClient.raw(q: String, viewer: String? = null, limit: Int? = null) =
        query(
            SearchActorsTypeahead.method.nsid,
            "q=${q.encodeURLParameter()}" + limit?.let { "&limit=$it" }.orEmpty(),
            viewer,
        )

    private fun seed() {
        athlete(alice, "al.test", "Alice Rider")
        athlete(alix, "alix.test", "Zed")
        athlete(nora, "nora.test", "Alba Nora")
        athlete(maria, "maria.test", "Maria Albright")
    }

    @Test
    fun ranksExactHandleThenHandleThenNameThenAWordOfIt() = testApplication {
        start()
        seed()
        assertEquals(listOf("al.test", "alix.test", "nora.test"), client.suggest("al"), "a word of the name needs 3 characters")
        assertEquals(listOf("alix.test", "al.test"), client.suggest("ali"), "a handle prefix before a name prefix")
        assertEquals(listOf("nora.test", "maria.test"), client.suggest("alb"), "a name prefix, then a word of a name")
        assertEquals(listOf("al.test", "alix.test", "nora.test"), client.suggest("@AL"), "case and a leading @ ignored")
        assertEquals(listOf("al.test"), client.suggest("al.test"), "the exact handle")
    }

    @Test
    fun matchesByPrefixOnly() = testApplication {
        start()
        seed()
        assertEquals(emptyList(), client.suggest("ix"), "the middle of a handle finds no one")
    }

    @Test
    fun refusesOneOrMoreThan64Characters() = testApplication {
        start()
        seed()
        assertEquals(HttpStatusCode.BadRequest, client.raw("a").status)
        assertEquals(HttpStatusCode.BadRequest, client.raw("@a").status, "the @ doesn't count")
        assertEquals(HttpStatusCode.BadRequest, client.raw("a".repeat(65)).status)
        assertEquals(HttpStatusCode.OK, client.raw("a".repeat(64)).status)
    }

    @Test
    fun answersAtMostTheLimit() = testApplication {
        start()
        seed()
        assertEquals(listOf("al.test"), client.suggest("al", limit = 1))
        assertEquals(3, client.suggest("al", limit = 50).size, "clamped to 8, three match")
    }

    @Test
    fun leavesOutAccountsNotServedSignedOut() = testApplication {
        start()
        seed()
        commit(
            alix,
            Nsid.ACTOR_PROFILE,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","displayName":"Zed","hideWhenSignedOut":true}""",
        )
        commit(
            nora,
            Nsid.BSKY_ACTOR_PROFILE,
            "self",
            """{"${'$'}type":"${Nsid.BSKY_ACTOR_PROFILE}","labels":{"${'$'}type":"com.atproto.label.defs#selfLabels",""" +
                """"values":[{"val":"!no-unauthenticated"}]}}""",
        )
        transaction(db) { Actors.update({ Actors.did eq maria }) { it[Actors.status] = "takendown" } }
        assertEquals(listOf("al.test"), client.suggest("al"))
        assertEquals(listOf("al.test"), client.suggest("al", viewer = bob), "signed in, the same answer")
    }

    @Test
    fun aReservedNameFindsNoOne() = testApplication {
        start()
        seed()
        reserve("Alba Nora")
        assertEquals(listOf("al.test", "alix.test"), client.suggest("al"))
        assertEquals(listOf("nora.test"), client.suggest("nora"), "still found by handle")
    }

    @Test
    fun servesOnlyDidHandleNameAndAvatar() = testApplication {
        start()
        seed()
        val body = client.raw("al.test").bodyAsText()
        val actor = AtJson.parseToJsonElement(body).jsonObject.getValue("actors").jsonArray.single().jsonObject
        assertEquals(setOf("did", "handle", "displayName"), actor.keys)
    }
}
