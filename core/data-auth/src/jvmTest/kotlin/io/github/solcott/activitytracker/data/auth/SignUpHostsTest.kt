package io.github.solcott.activitytracker.data.auth

import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/** auth/create-account: each host is checked live for private data (Spaces) and how sign-up works there. */
class SignUpHostsTest {
    private val host = SignUpHost("Test", "https://pds.test", "https://pds.test/signup")

    private fun checker(network: MockRequestHandler): SignUpHostChecker {
        val http = HttpClient(MockEngine(network)) { expectSuccess = false }
        val config =
            AtprotoConfig(
                plcUrl = "http://localhost:2582",
                handleResolverUrl = "http://localhost:2583",
                appViewUrl = "http://localhost:8081",
                appViewDid = "did:web:localhost%3A8081",
                oauth = OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
            )
        return SignUpHostChecker(http, OAuthClient(http, IdentityResolver(http, config), config.oauth))
    }

    /**
     * A host whose answer to the spaces probe (`getSpace` without its `space`) is Spaces' lexicon refusal, a forwarded call's
     * `MethodNotImplemented`, or, when [spaces] is null, an entryway's `AuthMissing`; and whose server lists [prompts].
     */
    private fun host(spaces: Boolean?, prompts: String): MockRequestHandler = { request ->
        val json = headersOf("Content-Type", "application/json")
        when (request.url.encodedPath) {
            "/xrpc/com.atproto.space.getSpace" -> {
                when (spaces) {
                    true ->
                        respond(
                            """{"error":"InvalidRequest","message":"${Space.GetSpace.INVALID_PARAMS}"}""",
                            HttpStatusCode.BadRequest,
                            json,
                        )
                    false -> respond("""{"error":"MethodNotImplemented"}""", HttpStatusCode.NotImplemented, json)
                    null -> respond("""{"error":"AuthMissing"}""", HttpStatusCode.Unauthorized, json)
                }
            }

            "/.well-known/oauth-protected-resource" -> {
                respond("""{"resource":"https://pds.test","authorization_servers":["https://pds.test"]}""", headers = json)
            }

            "/.well-known/oauth-authorization-server" -> {
                respond(
                    """{"issuer":"https://pds.test","authorization_endpoint":"https://pds.test/oauth/authorize",
                    "token_endpoint":"https://pds.test/oauth/token","pushed_authorization_request_endpoint":"https://pds.test/oauth/par",
                    "prompt_values_supported":[$prompts]}""",
                    headers = json,
                )
            }

            else -> {
                respond("not found", HttpStatusCode.NotFound)
            }
        }
    }

    @Test
    fun aHostWithSpacesKeepsPrivateData() = runTest {
        val check = checker(host(spaces = true, prompts = """"create"""")).check(host)
        assertEquals(HostCheck(PrivateData.Kept, SignUpMethod.InBrowser), check)
    }

    @Test
    fun aHostWithoutSpacesIsPublicOnly() = runTest {
        val check = checker(host(spaces = false, prompts = """"login","consent"""")).check(host)
        assertEquals(HostCheck(PrivateData.PublicOnly, SignUpMethod.HostPage), check)
    }

    @Test
    fun anEntrywayThatWantsAuthIsUnchecked() = runTest {
        val check = checker(host(spaces = null, prompts = """"create"""")).check(host)
        assertEquals(HostCheck(PrivateData.Unchecked, SignUpMethod.InBrowser), check)
    }

    @Test
    fun anUnreachableHostCouldNotBeChecked() = runTest {
        val check = checker { throw IOException("offline") }.check(host)
        assertEquals(HostCheck(PrivateData.Unchecked, SignUpMethod.Unchecked), check)
    }

    @Test
    fun aTypedAddressIsAnHttpsHost() {
        assertEquals("https://pds.example.com", SignUpHosts.addressOf("pds.example.com")?.url)
        assertEquals("https://pds.example.com", SignUpHosts.addressOf(" https://PDS.example.com/ ")?.url)
        assertEquals("https://pds.example.com:8443", SignUpHosts.addressOf("pds.example.com:8443")?.url)
        for (typed in
            listOf(
                "hello",
                "",
                "http://pds.example.com",
                "pds.example.com/signup",
                "javascript:alert(1)",
                "two words.com",
                "192.168.1.10",
            )) {
            assertNull(SignUpHosts.addressOf(typed), typed)
        }
    }
}
