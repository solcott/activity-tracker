package io.github.solcott.activitytracker.atproto.oauth

import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.crypto.base64Url
import io.github.solcott.activitytracker.atproto.crypto.randomToken
import io.github.solcott.activitytracker.atproto.crypto.sha256
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.identity.ResolvedIdentity
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Parameters
import io.ktor.http.ParametersBuilder
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * ATProto OAuth public client: identity → PDS → authorization server discovery, PAR with PKCE (S256), DPoP-bound tokens, and refresh.
 * Stateless; persistence lives in [OAuthSessionManager].
 */
// Sign-in, sign-up, refresh and revocation share one client so their discovery and DPoP handling can't drift apart.
@Suppress("TooManyFunctions")
class OAuthClient(
    private val http: HttpClient,
    private val identity: IdentityResolver,
    private val config: OAuthClientConfig,
    private val clock: Clock = Clock.System,
) {
    private val proofs = DpopProofs(clock)

    /**
     * This client as it acts as a group's account ([provisionGroup], signing in as one, and those sessions' refreshes), under
     * [OAuthClientConfig.groupClientId]. A session is refreshed only by the client id it was granted to.
     */
    val forGroups: OAuthClient by lazy {
        if (config.groupClientId == config.clientId) this
        else OAuthClient(http, identity, config.copy(clientId = config.groupClientId), clock)
    }

    /**
     * Starts sign-in for a handle or DID, asking for [scope] (the app's own by default; a club's account asks for the club scope). Open
     * [AuthorizationRequest.authorizeUrl] in a browser.
     */
    suspend fun startAuthorization(identifier: String, scope: String = config.scope): AuthorizationRequest {
        val account = identity.resolve(identifier)
        return authorize(authorizationServerFor(account.pdsUrl), expectedDid = account.did, scope = scope) {
            append("login_hint", identifier.trim().removePrefix("@"))
        }
    }

    /**
     * Starts creating an account at [host], a PDS's URL, with `prompt=create` and no `login_hint` (auth/create-account). No DID is known
     * ahead, so [completeAuthorization] keeps the session only when the new account's PDS names the server that issued the tokens. Throws
     * [SignUpUnsupportedException] when the host's server doesn't offer `create` or can't be discovered; the caller opens the host's
     * sign-up page instead.
     */
    suspend fun startSignUp(host: String): AuthorizationRequest {
        val secure = secureHost(host)
        // A server that can't be found can't sign anyone up either: the host's own page is the way left.
        val server = runSuspendCatching { signUpServerFor(secure) }.getOrElse { throw SignUpUnsupportedException(host, it) }
        if (SIGN_UP_PROMPT !in server.promptValues) throw SignUpUnsupportedException(host)
        return authorize(server, expectedDid = null, signUp = true) { append("prompt", SIGN_UP_PROMPT) }
    }

    /** Whether [host]'s authorization server can sign someone up through OAuth (`create` in `prompt_values_supported`). */
    suspend fun supportsSignUp(host: String): Boolean = SIGN_UP_PROMPT in signUpServerFor(secureHost(host)).promptValues

    /**
     * The authorization server that signs people up at [host]: the one its protected-resource metadata names, as for a PDS, else, for an
     * entryway that serves none (`bsky.social`), [host] itself when its own metadata names it as the issuer. Either way the new account is
     * kept only when its PDS names this issuer ([verifiedAccount]).
     */
    private suspend fun signUpServerFor(host: String): AuthorizationServerMetadata {
        val asResource = runSuspendCatching { authorizationServerFor(host) }
        val own = if (asResource.isSuccess) null else runSuspendCatching { ownServerMetadata(host) }.getOrNull()
        return own ?: asResource.getOrThrow()
    }

    /** An entryway's own authorization-server metadata, once its issuer is [host] and every endpoint is secure. */
    // False positive, as for authorizationServerFor: detekt can't see that getJson suspends.
    @Suppress("RedundantSuspendModifier")
    private suspend fun ownServerMetadata(host: String): AuthorizationServerMetadata {
        val metadata = getJson("$host/.well-known/oauth-authorization-server", AuthorizationServerMetadata.serializer())
        if (metadata.issuer.trimEnd('/') != host) throw OAuthException("Authorization server issuer mismatch")
        return metadata.requireSecureEndpoints()
    }

    /** [host] without a trailing slash, once it passes [isSecureEndpoint]: an address from the athlete or a list is never trusted as is. */
    private fun secureHost(host: String): String {
        val trimmed = host.trim().trimEnd('/')
        if (!isSecureEndpoint(trimmed)) throw OAuthException("$host isn't an https address")
        return trimmed
    }

    /** Pushes an authorization request to [server] for [scope] with PKCE and a fresh DPoP key, plus [extra] parameters. */
    private suspend fun authorize(
        server: AuthorizationServerMetadata,
        expectedDid: Did?,
        signUp: Boolean = false,
        scope: String = config.scope,
        extra: ParametersBuilder.() -> Unit,
    ): AuthorizationRequest {
        val verifier = randomToken(32)
        val challenge = sha256(verifier.encodeToByteArray()).base64Url()
        val state = randomToken(16)
        val key = DpopKey.generate()

        val params = Parameters.build {
            append("client_id", config.clientId)
            append("response_type", "code")
            append("redirect_uri", config.redirectUri)
            append("scope", scope)
            append("state", state)
            append("code_challenge", challenge)
            append("code_challenge_method", "S256")
            extra()
        }
        val (par, nonce) = postWithDpop(server.parEndpoint, params, key, null, ParResponse.serializer())

        val authorizeUrl =
            server.authorizationEndpoint +
                "?client_id=${config.clientId.encodeURLParameter()}&request_uri=${par.requestUri.encodeURLParameter()}"
        return AuthorizationRequest(
            authorizeUrl = authorizeUrl,
            pending =
                PendingAuthorization(
                    state = state,
                    pkceVerifier = verifier,
                    dpopKey = key.serialize(),
                    issuer = server.issuer,
                    tokenEndpoint = server.tokenEndpoint,
                    revocationEndpoint = server.revocationEndpoint,
                    expectedDid = expectedDid,
                    dpopNonce = nonce,
                    issRequired = server.issParameterSupported,
                    signUp = signUp,
                ),
        )
    }

    /** Exchanges the redirect's `code` for tokens. [callback] are the redirect URI's query params. */
    suspend fun completeAuthorization(
        pending: PendingAuthorization,
        callback: Map<String, String>,
    ): OAuthSession {
        val code = authorizationCode(pending, callback)
        if (!pending.signUp) return exchange(pending, code)
        // A code came back, so the new account exists; if it can't be kept, the athlete signs in with its handle. A refused or cancelled
        // sign-up fails above, as itself.
        return try {
            exchange(pending, code)
        } catch (e: OAuthException) {
            throw SignUpNotFinishedException(e)
        }
    }

    /** Trades [code] for [pending]'s tokens and checks whose they are. */
    private suspend fun exchange(pending: PendingAuthorization, code: String): OAuthSession {
        val key = DpopKey.restore(pending.dpopKey)
        val params = Parameters.build {
            append("grant_type", "authorization_code")
            append("client_id", config.clientId)
            append("redirect_uri", config.redirectUri)
            append("code", code)
            append("code_verifier", pending.pkceVerifier)
        }
        val (token, nonce) =
            postWithDpop(
                pending.tokenEndpoint,
                params,
                key,
                pending.dpopNonce,
                TokenResponse.serializer(),
            )

        if ("atproto" !in token.scope.split(' ')) throw OAuthException("Token is missing the atproto scope")
        val account = verifiedAccount(pending, Did(token.sub))

        return OAuthSession(
            did = account.did,
            handle = account.handle,
            pdsUrl = account.pdsUrl,
            issuer = pending.issuer,
            tokenEndpoint = pending.tokenEndpoint,
            revocationEndpoint = pending.revocationEndpoint,
            accessToken = token.accessToken,
            refreshToken = token.refreshToken,
            expiresAt = token.expiresIn?.let { clock.now() + it.seconds },
            scope = token.scope,
            dpopKey = pending.dpopKey,
            authServerNonce = nonce,
        )
    }

    /**
     * Validates the redirect's query params against [pending] and returns the authorization code. An `iss` must be the expected issuer, and
     * must be there when the server advertised it (RFC 9207), so another server's response can't be replayed into this sign-in.
     */
    private fun authorizationCode(pending: PendingAuthorization, callback: Map<String, String>): String {
        val code = callback["code"]
        callback["error"]?.let { error ->
            val description = callback["error_description"]
            throw OAuthErrorException(
                status = 0,
                error = error,
                message = "Authorization failed: $error ${description.orEmpty()}",
                description = description,
                host = runCatching { Url(pending.issuer).host }.getOrNull(),
            )
        }
        val failure =
            when {
                callback["state"] != pending.state -> "State mismatch"
                callback["iss"] != null && callback["iss"] != pending.issuer -> "Issuer mismatch"
                callback["iss"] == null && pending.issRequired -> "Missing issuer"
                code == null -> "Missing authorization code"
                else -> return code
            }
        throw OAuthException(failure)
    }

    /**
     * The token's `sub` must be an account whose PDS delegates to this same authorization server; otherwise a malicious server could mint
     * tokens for someone else's DID. A sign-up ([PendingAuthorization.signUp]) knows no DID ahead, so this check is all that binds it.
     */
    private suspend fun verifiedAccount(pending: PendingAuthorization, sub: Did): ResolvedIdentity {
        if (pending.expectedDid != null && pending.expectedDid != sub) throw OAuthException("Signed in as unexpected account $sub")
        val account = identity.resolve(sub.value)
        if (authorizationServerFor(account.pdsUrl).issuer != pending.issuer) {
            throw OAuthException("Authorization server is not authoritative for $sub")
        }
        return account
    }

    /**
     * Refreshes [session]'s tokens. Throws [SessionExpiredException] when the session is dead (the grant was refused, there's no refresh
     * token, or the refresh named another account) and [OAuthServerException] for any other answer that isn't a success. A transport
     * failure passes through as itself.
     */
    suspend fun refresh(session: OAuthSession): OAuthSession {
        val refreshToken = session.refreshToken ?: throw SessionExpiredException("Session has no refresh token")
        val key = DpopKey.restore(session.dpopKey)
        val params = Parameters.build {
            append("grant_type", "refresh_token")
            append("client_id", config.clientId)
            append("refresh_token", refreshToken)
        }
        val (token, nonce) =
            classifyingRefreshFailure {
                postWithDpop(
                    session.tokenEndpoint,
                    params,
                    key,
                    session.authServerNonce,
                    TokenResponse.serializer(),
                )
            }
        if (token.sub != session.did.value) throw SessionExpiredException("Refresh returned a different account")
        return session.copy(
            accessToken = token.accessToken,
            refreshToken = token.refreshToken ?: refreshToken,
            expiresAt = token.expiresIn?.let { clock.now() + it.seconds },
            scope = token.scope,
            authServerNonce = nonce,
        )
    }

    /**
     * Runs a refresh's token request, turning a refused grant into [SessionExpiredException] and any other failed answer into
     * [OAuthServerException].
     */
    private suspend fun <T> classifyingRefreshFailure(request: suspend () -> T): T =
        try {
            request()
        } catch (e: OAuthErrorException) {
            throw if (e.error in DEAD_GRANT_ERRORS) SessionExpiredException("Refresh refused: ${e.error}", e)
            else OAuthServerException(e.status, e)
        }

    /**
     * Starts a club at the group host [hostUrl] for the signed-in person and signs this app in to it (`org.atgrp.internal.provisionGroup`,
     * clubs/club-hosting): [serviceAuth] mints their PDS's service auth for the host, naming them as founder, once per attempt (a token
     * carries a `jti` the host may take only once, so a DPoP-nonce retry asks for a new one), and the app authenticates as its public
     * client with a DPoP proof by a fresh key, which the returned session is bound to. [request] is the method's input less the client id,
     * which this adds. A refusal throws [OAuthErrorException] with the host's error name (`HandleTaken`, `UntrustedApp`, …).
     */
    suspend fun provisionGroup(
        hostUrl: String,
        serviceAuth: suspend () -> String,
        request: JsonObject,
        scope: String,
    ): ProvisionedGroup {
        val server = authorizationServerFor(hostUrl)
        val key = DpopKey.generate()
        val url = "${hostUrl.trimEnd('/')}/xrpc/$PROVISION_GROUP"
        val body = JsonObject(request + mapOf("clientId" to JsonPrimitive(config.clientId), "scope" to JsonPrimitive(scope)))
        var nonce: String? = null
        repeat(2) { attempt ->
            val token = serviceAuth()
            val response =
                http.post(url) {
                    header("Authorization", "Bearer $token")
                    header("DPoP", proofs.create(key, "POST", url, nonce))
                    contentType(ContentType.Application.Json)
                    setBody(body.toString())
                }
            response.dpopNonce()?.let { nonce = it }
            val text = response.bodyAsText()
            if (response.status.isSuccess()) {
                val answer = AtJson.decodeFromString(ProvisionGroupAnswer.serializer(), text)
                val token = answer.session
                val did = Did(answer.did)
                if (token.sub != did.value) throw OAuthException("provisionGroup signed in as ${token.sub}, not $did")
                val session =
                    OAuthSession(
                        did = did,
                        handle = Handle(request.getValue("handle").jsonPrimitive.content),
                        pdsUrl = hostUrl.trimEnd('/'),
                        issuer = server.issuer,
                        tokenEndpoint = server.tokenEndpoint,
                        revocationEndpoint = server.revocationEndpoint,
                        accessToken = token.accessToken,
                        refreshToken = token.refreshToken,
                        expiresAt = token.expiresIn?.let { clock.now() + it.seconds },
                        scope = token.scope,
                        dpopKey = key.serialize(),
                        authServerNonce = nonce,
                    )
                return ProvisionedGroup(session, answer.meta, answer.members)
            }
            val error = runCatching { AtJson.decodeFromString(XrpcOrOAuthError.serializer(), text) }.getOrNull()
            val name = error?.error
            if (name == "use_dpop_nonce" && attempt == 0) return@repeat
            throw OAuthErrorException(
                response.status.value,
                name,
                "provisionGroup failed: ${response.status} $name ${error?.message.orEmpty()}",
            )
        }
        error("unreachable: the second attempt returns or throws")
    }

    /** Best-effort token revocation on sign-out. */
    suspend fun revoke(session: OAuthSession) {
        val endpoint = session.revocationEndpoint ?: return
        runSuspendCatching {
            val key = DpopKey.restore(session.dpopKey)
            val params = Parameters.build {
                append("client_id", config.clientId)
                append("token", session.refreshToken ?: session.accessToken)
            }
            val proof = proofs.create(key, "POST", endpoint, session.authServerNonce)
            http.submitForm(endpoint, params) { header("DPoP", proof) }
        }
    }

    // False positive: detekt's type resolution runs without the serialization compiler plugin, so it can't see that getJson suspends.
    @Suppress("RedundantSuspendModifier")
    private suspend fun authorizationServerFor(pdsUrl: String): AuthorizationServerMetadata {
        val resource =
            getJson(
                "$pdsUrl/.well-known/oauth-protected-resource",
                ProtectedResourceMetadata.serializer(),
            )
        val issuer = resource.authorizationServers.firstOrNull() ?: throw OAuthException("PDS $pdsUrl lists no authorization server")
        val metadata =
            getJson(
                "$issuer/.well-known/oauth-authorization-server",
                AuthorizationServerMetadata.serializer(),
            )
        if (metadata.issuer != issuer) throw OAuthException("Authorization server issuer mismatch")
        return metadata.requireSecureEndpoints()
    }

    private suspend fun <T> getJson(url: String, serializer: KSerializer<T>): T {
        val response = http.get(url)
        if (!response.status.isSuccess()) throw OAuthException("GET $url failed: ${response.status}")
        return AtJson.decodeFromString(serializer, response.bodyAsText())
    }

    /** POSTs a form with a DPoP proof, retrying once when the server demands a fresh nonce. */
    private suspend fun <T> postWithDpop(
        url: String,
        params: Parameters,
        key: DpopKey,
        initialNonce: String?,
        serializer: KSerializer<T>,
    ): Pair<T, String?> {
        var nonce = initialNonce
        repeat(2) { attempt ->
            val proof = proofs.create(key, "POST", url, nonce)
            val response = http.submitForm(url, params) { header("DPoP", proof) }
            response.dpopNonce()?.let { nonce = it }
            val body = response.bodyAsText()
            if (response.status.isSuccess()) return AtJson.decodeFromString(serializer, body) to nonce
            val error = runCatching {
                AtJson.decodeFromString(OAuthErrorResponse.serializer(), body)
            }
                .getOrNull()
            if (error?.error == "use_dpop_nonce" && attempt == 0) return@repeat
            val reason = error?.error ?: body.take(MAX_ERROR_BODY_CHARS)
            throw OAuthErrorException(
                response.status.value,
                error?.error,
                "POST $url failed: ${response.status} $reason ${error?.description.orEmpty()}",
                description = error?.description,
                host = runCatching { Url(url).host }.getOrNull(),
            )
        }
        error("unreachable: the second attempt returns or throws")
    }
}

/** A club made by [OAuthClient.provisionGroup]: the app's [session] as the club, and the club's meta and members spaces. */
data class ProvisionedGroup(val session: OAuthSession, val meta: String, val members: String)

@Serializable private data class ProvisionGroupAnswer(val did: String, val meta: String, val members: String, val session: TokenResponse)

/** An error body, as XRPC (`error`, `message`) or OAuth (`error`, `error_description`) writes it. */
@Serializable
private data class XrpcOrOAuthError(
    val error: String,
    val message: String? = null,
    @SerialName("error_description") val description: String? = null,
)

private const val PROVISION_GROUP = "org.atgrp.internal.provisionGroup"

/** The `prompt` value that asks the authorization server to create an account. */
private const val SIGN_UP_PROMPT = "create"

/** OAuth error codes that mean the refresh grant itself is dead, so asking again can't help. */
private val DEAD_GRANT_ERRORS = setOf("invalid_grant", "invalid_client", "unauthorized_client")

/** Caps how much of a non-JSON error body ends up in an exception message. */
private const val MAX_ERROR_BODY_CHARS = 300

internal fun HttpResponse.dpopNonce(): String? = headers["DPoP-Nonce"]
