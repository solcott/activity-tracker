package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthException
import io.github.solcott.activitytracker.atproto.oauth.SignUpNotFinishedException
import io.github.solcott.activitytracker.atproto.oauth.SignUpUnsupportedException
import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.http.content.OutgoingContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * auth/create-account: sign-up starts OAuth at a host with `prompt=create`, and the new account is kept only when its PDS names the server
 * that issued the tokens.
 */
class OAuthSignUpTest {
    private val host = "https://pds.test"
    private val newDid = "did:plc:newbie"

    /** A host whose server offers [prompts], and a token whose `sub` is [sub], a DID whose PDS is [subPds]. */
    private fun network(
        prompts: List<String> = listOf("login", "consent", "create"),
        sub: String = newDid,
        subPds: String = host,
    ) =
        MockNetwork().apply {
            on("pds.test/.well-known/oauth-protected-resource") {
                respondJson("""{"resource":"$host","authorization_servers":["$host"]}""")
            }
            val values = prompts.joinToString(",") { "\"$it\"" }
            on("pds.test/.well-known/oauth-authorization-server") {
                respondJson(
                    """{"issuer":"$host","authorization_endpoint":"$host/oauth/authorize","token_endpoint":"$host/oauth/token",
                   "pushed_authorization_request_endpoint":"$host/oauth/par","prompt_values_supported":[$values]}""",
                )
            }
            on("pds.test/oauth/par") { respondJson("""{"request_uri":"urn:req:1","expires_in":60}""") }
            on("pds.test/oauth/token") {
                respondJson("""{"access_token":"at1","token_type":"DPoP","refresh_token":"rt1","scope":"atproto","sub":"$sub"}""")
            }
            on("plc.test/$sub") {
                respondJson(
                    """{"id":"$sub","alsoKnownAs":["at://newbie.pds.test"],
                   "service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"$subPds"}]}""",
                )
            }
            on("other.test/.well-known/oauth-protected-resource") {
                respondJson("""{"resource":"https://other.test","authorization_servers":["https://other.test"]}""")
            }
            on("other.test/.well-known/oauth-authorization-server") {
                respondJson(
                    """{"issuer":"https://other.test","authorization_endpoint":"https://other.test/oauth/authorize",
                   "token_endpoint":"https://other.test/oauth/token",
                   "pushed_authorization_request_endpoint":"https://other.test/oauth/par"}""",
                )
            }
            on("newbie.pds.test/.well-known/atproto-did") { respondJson(sub) }
        }

    private fun MockNetwork.oauth() =
        OAuthClient(client, IdentityResolver(client, "http://plc.test", host), OAuthClientConfig.loopback("http://127.0.0.1:8080/"))

    private fun MockNetwork.parForm(): String {
        val par = requests.single { it.url.encodedPath == "/oauth/par" }
        return (par.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
    }

    @Test
    fun signingUpAsksTheHostToCreateAnAccountWithNoHint() = runTest {
        val network = network()
        val request = network.oauth().startSignUp(host)

        val form = network.parForm()
        assertTrue("prompt=create" in form, form)
        assertFalse("login_hint" in form, form)
        assertNull(request.pending.expectedDid)
        assertTrue(request.pending.signUp)
        assertEquals(host, request.pending.issuer)
        assertTrue(request.authorizeUrl.startsWith("$host/oauth/authorize?"))
    }

    @Test
    fun theNewAccountComesBackSignedIn() = runTest {
        val network = network()
        val oauth = network.oauth()
        val pending = oauth.startSignUp(host).pending

        val session = oauth.completeAuthorization(pending, mapOf("code" to "c1", "state" to pending.state, "iss" to host))
        assertEquals(Did(newDid), session.did)
        assertEquals(host, session.pdsUrl)
    }

    @Test
    fun aNewDidOnAnotherServerIsRefused() = runTest {
        val network = network(subPds = "https://other.test")
        val oauth = network.oauth()
        val pending = oauth.startSignUp(host).pending

        val error =
            assertFailsWith<SignUpNotFinishedException> {
                oauth.completeAuthorization(pending, mapOf("code" to "c1", "state" to pending.state, "iss" to host))
            }
        assertEquals("Authorization server is not authoritative for $newDid", error.cause?.message)
    }

    @Test
    fun aRefusedSignUpFailsAsItself() = runTest {
        val oauth = network().oauth()
        val pending = oauth.startSignUp(host).pending

        val error =
            assertFailsWith<OAuthException> {
                oauth.completeAuthorization(pending, mapOf("error" to "access_denied", "state" to pending.state, "iss" to host))
            }
        assertFalse(error is SignUpNotFinishedException, "no account came back, so there's no handle to sign in with")
    }

    @Test
    fun aHostWithNoServerToFindIsUnsupported() = runTest {
        val unreachable = network(prompts = listOf("create"))
        assertFailsWith<SignUpUnsupportedException> { unreachable.oauth().startSignUp("https://nowhere.test") }
    }

    @Test
    fun aHostWithoutCreateIsNotAskedToSignAnyoneUp() = runTest {
        val network = network(prompts = listOf("login", "consent"))
        val oauth = network.oauth()

        assertFalse(oauth.supportsSignUp(host))
        assertFailsWith<SignUpUnsupportedException> { oauth.startSignUp(host) }
        assertTrue(network.requests.none { it.url.encodedPath == "/oauth/par" })
    }

    @Test
    fun aHostThatIsNotHttpsIsRefusedBeforeAnyRequest() = runTest {
        val network = network()
        val oauth = network.oauth()

        for (address in listOf("http://pds.test", "javascript:alert(1)", "pds.test")) {
            assertFailsWith<OAuthException> { oauth.startSignUp(address) }
        }
        assertTrue(network.requests.isEmpty())
    }

    @Test
    fun anEntrywayWithNoResourceMetadataIsItsOwnServer() = runTest {
        val network = network()
        val serves = network.handlerFor("pds.test/.well-known/oauth-authorization-server")
        val entryway =
            MockNetwork().apply {
                on("pds.test/.well-known/oauth-authorization-server", serves)
                on("pds.test/oauth/par", network.handlerFor("pds.test/oauth/par"))
            }
        val request = entryway.oauth().startSignUp(host)
        assertEquals(host, request.pending.issuer)
    }

    @Test
    fun anEntrywayNamingAnotherIssuerIsRefused() = runTest {
        val entryway =
            MockNetwork().apply {
                on("pds.test/.well-known/oauth-authorization-server") {
                    respondJson(
                        """{"issuer":"https://other.test","authorization_endpoint":"https://other.test/oauth/authorize",
                   "token_endpoint":"https://other.test/oauth/token","pushed_authorization_request_endpoint":"https://other.test/oauth/par",
                   "prompt_values_supported":["create"]}""",
                    )
                }
            }
        assertFailsWith<OAuthException> { entryway.oauth().startSignUp(host) }
        assertTrue(entryway.requests.none { it.url.encodedPath == "/oauth/par" })
    }

    @Test fun aHostWithCreateSupportsSignUp() = runTest { assertTrue(network().oauth().supportsSignUp("$host/")) }
}
