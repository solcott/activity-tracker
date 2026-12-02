package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.atproto.DescribeServer
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** An ATProto host someone can create an account at (auth/create-account): its [name], its PDS's [url] and its own [signUpPage]. */
@Immutable data class SignUpHost(val name: String, val url: String, val signUpPage: String)

/** The hosts the Create an account page lists. The app runs no PDS: each is someone else's, checked live when the page opens. */
object SignUpHosts {
    /**
     * Checked by hand against the real host on 2026-12-01 (recorded in signin-safety-redesign's design.md): `bsky.social` answers
     * `describeServer` without `spacesAlpha`, so it lists as public only, and its authorization server offers `prompt=create`.
     */
    val listed: List<SignUpHost> = listOf(SignUpHost("Bluesky", "https://bsky.social", "https://bsky.app"))

    /**
     * The host [typed] names, as an https URL with no path, or null when it isn't a host's address: a name with a dot and no spaces, given
     * bare or with `https://`. Plain http and anything else is refused, since sign-up sends the athlete there.
     */
    fun addressOf(typed: String): SignUpHost? {
        val trimmed = typed.trim().trimEnd('/')
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val url =
            runCatching { Url(withScheme) }
                .getOrNull()
                ?.takeIf { url ->
                    trimmed.isNotEmpty() &&
                        trimmed.none { it.isWhitespace() } &&
                        url.protocol == URLProtocol.HTTPS &&
                        withScheme.startsWith("https://", ignoreCase = true) &&
                        url.encodedPath.trim('/').isEmpty() &&
                        HOST_NAME.matches(url.host.lowercase())
                } ?: return null
        val host = url.host.lowercase()
        val base = if (url.specifiedPort == 0 || url.specifiedPort == 443) "https://$host" else "https://$host:${url.specifiedPort}"
        return SignUpHost(name = host, url = base, signUpPage = base)
    }
}

/** What a host's check found. */
@Immutable data class HostCheck(val privateData: PrivateData, val signUp: SignUpMethod)

/** Whether a host keeps private data: it serves Spaces (`describeServer`'s `spacesAlpha`, as session start reads it). */
enum class PrivateData {
    Kept,
    PublicOnly,

    /** Its `describeServer` didn't answer. */
    Unchecked,
}

/** How signing up at a host works. */
enum class SignUpMethod {
    /** Its authorization server offers `prompt=create`: the athlete signs up in the browser and comes back signed in. */
    InBrowser,

    /** It doesn't: its own sign-up page opens, and the athlete signs in once the account exists. */
    HostPage,

    /** Its authorization server didn't answer; Sign up tries OAuth and falls back to the page. */
    Unchecked,
}

/** Checks a host for the Create an account page: whether it keeps private data, and how sign-up works there. */
@SingleIn(AppScope::class)
@Inject
class SignUpHostChecker(private val http: HttpClient, private val oauth: OAuthClient) {
    suspend fun check(host: SignUpHost): HostCheck = coroutineScope {
        val privateData = async { privateData(host.url) }
        val signUp = async {
            runSuspendCatching { if (oauth.supportsSignUp(host.url)) SignUpMethod.InBrowser else SignUpMethod.HostPage }
                .getOrDefault(SignUpMethod.Unchecked)
        }
        HostCheck(privateData.await(), signUp.await())
    }

    private suspend fun privateData(url: String): PrivateData = runSuspendCatching {
        val response = http.get("$url/xrpc/${DescribeServer.method.nsid}")
        if (!response.status.isSuccess()) return@runSuspendCatching PrivateData.Unchecked
        val described = AtJson.decodeFromString(DescribeServer.Output.serializer(), response.bodyAsText())
        if (described.spacesAlpha == true) PrivateData.Kept else PrivateData.PublicOnly
    }
        .getOrDefault(PrivateData.Unchecked)
}

/** A DNS name with at least one dot, whose last label starts with a letter, so an IP address (a LAN host) isn't taken for one. */
private val HOST_NAME = Regex("^([a-z0-9]([a-z0-9-]*[a-z0-9])?\\.)+[a-z][a-z0-9-]*[a-z0-9]$")
