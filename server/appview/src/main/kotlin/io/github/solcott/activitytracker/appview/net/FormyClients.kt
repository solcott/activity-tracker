package io.github.solcott.activitytracker.appview.net

import io.github.solcott.activitytracker.appview.boundedAsyncCache
import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.appview.getOrFetch
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.formy.FormyRecords
import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.encodeURLParameter
import io.ktor.utils.io.readRemaining
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.slf4j.LoggerFactory

/**
 * The apps that wrote shared activities (feed/formy-activities), from the OAuth client metadata at each record's `createdWith.clientId`, as
 * for-my.space's conventions tell readers to resolve it: over [http], the guarded client (no private, loopback or link-local addresses, no
 * redirects), https only, at most [MAX_BYTES], and used only when its `client_id` is exactly the one asked for. The template is read from
 * the raw JSON. Each app is kept for [SUCCESS_TTL]; a failed fetch for [FAILURE_TTL], so no view fetches more than once a while.
 */
class FormyClients(private val http: HttpClient, clock: Clock = Clock.System) {
    private val log = LoggerFactory.getLogger(FormyClients::class.java)
    private val fetched = boundedAsyncCache<String, App>(MAX_APPS, SUCCESS_TTL, clock)
    private val failed = boundedCache<String, Unit>(MAX_APPS, FAILURE_TTL, clock)

    /** What a writing app's metadata says about it, with only the parts that passed the checks. */
    data class App(val clientId: String, val name: String?, val clientUri: String?, val logoUri: String?, val template: String?) {
        /** The record's page in the app, from [template], or null without a valid one or when it expands off the app's domains. */
        fun linkTo(did: String, rkey: String): String? {
            val link = template?.replace(DID, did.encodeURLParameter())?.replace(RKEY, rkey.encodeURLParameter())
            val url = link?.toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return null
            return link.takeIf { sameSite(url, clientId) || clientUri?.let { site -> sameSite(url, site) } == true }
        }
    }

    /** Each of [clientIds]' apps ([app]), each distinct one asked once, all at once. */
    suspend fun apps(clientIds: Collection<String>): Map<String, App?> = coroutineScope {
        clientIds.distinct().map { id -> id to async { app(id) } }.associate { (id, app) -> id to app.await() }
    }

    /**
     * The app at [clientId], or null when it can't be fetched or fails a check. Waits at most [WAIT] for a fetch: one still running
     * finishes in the background for the next view, and this one says "Another app".
     */
    suspend fun app(clientId: String): App? {
        val fetchable = FormyRecords.validClientId(clientId) && clientId.toHttpUrlOrNull()?.isHttps == true
        if (!fetchable || failed.getIfPresent(clientId) != null) return null
        return withTimeoutOrNull(WAIT) {
            try {
                fetched.getOrFetch(clientId, ::fetch)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // The network, or metadata that failed a check: either way the app goes unnamed for a while.
                log.debug("No client metadata for {}: {}", clientId, e::class.simpleName)
                failed.put(clientId, Unit)
                null
            }
        }
    }

    private suspend fun fetch(clientId: String): App =
        http
            .prepareGet(clientId) { accept(ContentType.Application.Json) }
            .execute { response ->
                check(response.status == HttpStatusCode.OK) { "answered ${response.status.value}" }
                check((response.contentLength() ?: 0) <= MAX_BYTES) { "too large" }
                val bytes = response.bodyAsChannel().readRemaining(MAX_BYTES + 1).readByteArray()
                check(bytes.size <= MAX_BYTES) { "too large" }
                parse(clientId, AtJson.parseToJsonElement(bytes.decodeToString()).jsonObject)
            }

    companion object {
        private const val DID = "{did}"
        private const val RKEY = "{rkey}"
        private val PLACEHOLDER = Regex("\\{[^}]*}")
        private const val MAX_APPS = 10_000L
        private const val MAX_NAME_LENGTH = 100
        private const val MAX_URI_LENGTH = 2048

        /** The most of a metadata document read. */
        const val MAX_BYTES = 64L * 1024
        val SUCCESS_TTL: Duration = 24.hours
        val FAILURE_TTL: Duration = 1.hours

        /** How long a view waits for an app's metadata before naming it "Another app". */
        val WAIT: Duration = 3.seconds

        /**
         * [json] as the app at [clientId]: its `client_id` must be exactly [clientId]; `client_uri` and `logo_uri` are kept only as https
         * on [clientId]'s site, and the template only with nothing but `{did}` and `{rkey}` in it and as an https URL ([App.linkTo] checks
         * the expanded link's site too).
         */
        internal fun parse(clientId: String, json: JsonObject): App {
            fun string(key: String) = (json[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            check(string("client_id") == clientId) { "client_id mismatch" }
            val clientUri = string("client_uri")?.takeIf { it.length <= MAX_URI_LENGTH && it.httpsOn(clientId) }
            val logoUri =
                string("logo_uri")?.takeIf { uri ->
                    uri.length <= MAX_URI_LENGTH && (uri.httpsOn(clientId) || clientUri?.let { uri.httpsOn(it) } == true)
                }
            val template =
                string(TEMPLATE_KEY)?.takeIf { template ->
                    template.length <= MAX_URI_LENGTH &&
                        PLACEHOLDER.findAll(template).all { it.value == DID || it.value == RKEY } &&
                        template.replace(DID, "d").replace(RKEY, "r").toHttpUrlOrNull()?.isHttps == true
                }
            val name = string("client_name")?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NAME_LENGTH)
            return App(clientId, name, clientUri, logoUri, template)
        }

        /** The client metadata key for-my.space's conventions define for a record's page in the app. */
        const val TEMPLATE_KEY = "space.for-my.activity_url_template"

        private fun String.httpsOn(site: String): Boolean = toHttpUrlOrNull()?.takeIf { it.isHttps }?.let { sameSite(it, site) } == true

        /** Whether [url] has [site]'s origin, or its registrable domain (from OkHttp's public suffix list). */
        internal fun sameSite(url: HttpUrl, site: String): Boolean {
            val other = site.toHttpUrlOrNull() ?: return false
            val sameOrigin = url.scheme == other.scheme && url.host == other.host && url.port == other.port
            val domain = url.topPrivateDomain()
            return sameOrigin || url.isHttps && other.isHttps && domain != null && domain == other.topPrivateDomain()
        }
    }
}
