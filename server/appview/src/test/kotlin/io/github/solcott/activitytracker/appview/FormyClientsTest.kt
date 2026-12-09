package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.appview.net.GuardedHttp
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

/**
 * Naming the apps that wrote shared activities from their client metadata, as for-my.space's conventions say to (feed/formy-activities).
 */
class FormyClientsTest {
    private val clientId = "https://treeline.world/oauth/client-metadata.json"
    private val calls = AtomicInteger()

    private fun clients(status: HttpStatusCode = HttpStatusCode.OK, body: (String) -> String): FormyClients =
        FormyClients(
            HttpClient(
                MockEngine { request ->
                    calls.incrementAndGet()
                    respond(body(request.url.toString()), status, headersOf(HttpHeaders.ContentType, "application/json"))
                },
            ),
        )

    private fun metadata(
        id: String = clientId,
        name: String? = "Treeline",
        clientUri: String? = "https://treeline.world",
        template: String? = "https://treeline.world/activity/{did}/{rkey}",
    ): String = buildList {
        add(""""client_id":"$id"""")
        name?.let { add(""""client_name":"$it"""") }
        clientUri?.let { add(""""client_uri":"$it"""") }
        template?.let { add(""""${FormyClients.TEMPLATE_KEY}":"$it"""") }
    }
        .joinToString(",", "{", "}")

    @Test
    fun namesTheAppAndLinksToTheRecordOnItsSite() = runBlocking {
        val app = clients { metadata() }.app(clientId)!!
        assertEquals("Treeline", app.name)
        assertEquals("https://treeline.world/activity/did%3Aplc%3Aalice/3kabc", app.linkTo("did:plc:alice", "3kabc"))
    }

    @Test
    fun refusesMetadataWhoseClientIdDiffers() = runBlocking {
        assertNull(clients { metadata(id = "https://evil.example/client.json") }.app(clientId))
    }

    @Test
    fun refusesAClientIdThatIsntHttps() = runBlocking {
        assertNull(clients { metadata(id = "http://treeline.world/client.json") }.app("http://treeline.world/client.json"))
        assertEquals(0, calls.get(), "nothing is fetched")
    }

    @Test
    fun neverFetchesFromAPrivateAddress() = runBlocking {
        // The guarded client main hands it refuses loopback before connecting, so the app goes unnamed.
        val guarded = FormyClients(GuardedHttp.create(allowPrivate = false))
        assertNull(guarded.app("https://127.0.0.1/oauth/client-metadata.json"))
        assertNull(guarded.app("https://localhost/oauth/client-metadata.json"))
    }

    @Test
    fun refusesARedirect() = runBlocking {
        assertNull(clients(HttpStatusCode.Found) { metadata() }.app(clientId))
    }

    @Test
    fun ignoresATemplateWithAnUnknownPlaceholder() = runBlocking {
        val app = clients { metadata(template = "https://treeline.world/{user}/{rkey}") }.app(clientId)!!
        assertNull(app.template)
        assertNull(app.linkTo("did:plc:alice", "3kabc"))
    }

    @Test
    fun linksOnlyOnTheAppsOwnSite() = runBlocking {
        assertNull(clients { metadata(template = "https://elsewhere.example/a/{rkey}") }.app(clientId)!!.linkTo("did:plc:alice", "3kabc"))
        // The same registrable domain counts as the app's own site.
        assertEquals(
            "https://www.treeline.world/a/3kabc",
            clients { metadata(template = "https://www.treeline.world/a/{rkey}") }.app(clientId)!!.linkTo("did:plc:alice", "3kabc"),
        )
    }

    @Test
    fun dropsAClientUriOffTheAppsSite() = runBlocking {
        assertNull(clients { metadata(clientUri = "https://elsewhere.example") }.app(clientId)!!.clientUri)
    }

    @Test
    fun refusesADocumentPastTheLimit() = runBlocking {
        val padded = metadata().dropLast(1) + ""","pad":"${"x".repeat(FormyClients.MAX_BYTES.toInt())}"}"""
        assertNull(clients { padded }.app(clientId))
    }

    @Test
    fun remembersAFailureForAWhile() = runBlocking {
        val clients = clients(HttpStatusCode.InternalServerError) { "{}" }
        assertNull(clients.app(clientId))
        assertNull(clients.app(clientId))
        assertEquals(1, calls.get(), "the second view doesn't fetch again")
    }

    @Test
    fun fetchesEachAppOnce() = runBlocking {
        val clients = clients { metadata() }
        clients.app(clientId)
        clients.app(clientId)
        assertEquals(1, calls.get())
    }
}
