package io.github.solcott.activitytracker.atproto.xrpc

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.XrpcErrorBody
import io.github.solcott.activitytracker.lexicon.XrpcParams
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.UploadBlob
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.KSerializer

/**
 * Minimal XRPC client. One instance talks to one service (a user's PDS or the AppView); auth is pluggable via [RequestAuthenticator] (DPoP
 * for the PDS, service-auth JWTs for the AppView). [onRateLimit] hears the [RateLimit] of every response that states one, success or not.
 * [recordCheck], where given, checks every record a repo or space write carries before it's sent and sets the write's `validate`
 * (data/record-validation); [logger] hears its refusals.
 */
@Suppress("LongParameterList") // Every one but the first two defaulted, each a separate concern of the transport.
class XrpcClient(
    private val http: HttpClient,
    private val serviceUrl: () -> String,
    private val authenticator: RequestAuthenticator? = null,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val onRateLimit: ((RateLimit) -> Unit)? = null,
    private val clock: Clock = Clock.System,
    private val recordCheck: RecordCheck? = null,
    logger: Logger = Logger,
) {
    private val log = logger.withTag("XrpcClient")

    constructor(
        http: HttpClient,
        serviceUrl: String,
        authenticator: RequestAuthenticator? = null,
    ) : this(http, { serviceUrl }, authenticator)

    suspend fun <P, O> query(method: XrpcQuery<P, O>, params: P): O = queryWithHeaders(method, params).value

    /**
     * [query] that also returns the response's headers (a Spaces read's MAC signature headers). [headers] are sent with this call only,
     * after the client's own. A browser reads only the response headers the server lists in `Access-Control-Expose-Headers`.
     */
    suspend fun <P, O> queryWithHeaders(method: XrpcQuery<P, O>, params: P, headers: Map<String, String> = emptyMap()): XrpcResponse<O> {
        val response =
            execute(method.nsid, HttpMethod.Get) {
                XrpcParams.encode(method.params, params).forEach { (k, v) -> url.parameters.append(k, v) }
                headers.forEach { (k, v) -> header(k, v) }
            }
        return XrpcResponse(decode(response, method.output), response.headers)
    }

    /** A query whose output is raw bytes (a blob), not JSON. */
    suspend fun <P> queryBytes(method: XrpcQuery<P, *>, params: P): XrpcBytes {
        val response =
            execute(method.nsid, HttpMethod.Get) {
                XrpcParams.encode(method.params, params).forEach { (k, v) -> url.parameters.append(k, v) }
            }
        return XrpcBytes(response.bodyAsBytes(), response.headers[HttpHeaders.ContentType])
    }

    /** [headers] are sent with this call only, after the client's own (e.g. [atprotoProxy]). */
    suspend fun <I, O> procedure(method: XrpcProcedure<I, O>, input: I, headers: Map<String, String> = emptyMap()): O {
        val sent = recordCheck?.gate(input, log) ?: input
        val body = AtJson.encodeToString(method.input, sent)
        val response =
            execute(method.nsid, HttpMethod.Post) {
                headers.forEach { (k, v) -> header(k, v) }
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        return decode(response, method.output)
    }

    suspend fun uploadBlob(bytes: ByteArray, mimeType: String): BlobRef {
        val response =
            execute(UploadBlob.NSID, HttpMethod.Post) {
                header(HttpHeaders.ContentType, mimeType)
                setBody(bytes)
            }
        return decode(response, UploadBlob.Output.serializer()).blob
    }

    private suspend fun execute(
        nsid: String,
        method: HttpMethod,
        configure: HttpRequestBuilder.() -> Unit,
    ): HttpResponse {
        var attempt = 0
        while (true) {
            val response = http.request {
                this.method = method
                url.takeFrom(URLBuilder(serviceUrl()).appendPathSegments("xrpc", nsid))
                extraHeaders.forEach { (k, v) -> header(k, v) }
                configure()
                authenticator?.authenticate(this, nsid)
            }
            val now = clock.now()
            if (onRateLimit != null) RateLimit.of(response.headers, now)?.copy(method = nsid)?.let(onRateLimit)
            if (response.status.isSuccess()) return response
            if (attempt++ < MAX_RETRIES && authenticator?.shouldRetry(response) == true) continue
            throw response.toXrpcException(now)
        }
    }

    private suspend fun <O> decode(response: HttpResponse, serializer: KSerializer<O>): O {
        val text = response.bodyAsText()
        return AtJson.decodeFromString(serializer, text.ifBlank { "{}" })
    }

    private companion object {
        /** One retry covers both a fresh DPoP nonce and a refreshed access token. */
        const val MAX_RETRIES = 2
    }
}

private fun URLBuilder.takeFrom(other: URLBuilder) {
    protocol = other.protocol
    host = other.host
    port = other.port
    pathSegments = other.pathSegments
}

/** Caps how much of a non-JSON error body ends up in an exception message. */
private const val MAX_ERROR_BODY_CHARS = 500

internal suspend fun HttpResponse.toXrpcException(now: Instant = Clock.System.now()): XrpcException {
    val text = runSuspendCatching { bodyAsText() }.getOrDefault("")
    val body = runCatching { AtJson.decodeFromString(XrpcErrorBody.serializer(), text) }.getOrNull()
    return XrpcException(
        status.value,
        body?.error ?: XrpcException.HTTP_ERROR,
        body?.message ?: text.take(MAX_ERROR_BODY_CHARS),
        rateLimit = RateLimit.of(headers, now),
        retryAfter = RateLimit.retryAfter(headers, now),
    )
}

/**
 * Asks the PDS to forward the call to [did]'s service [serviceId] (`#atproto_labeler` for a labeler), with service auth the PDS mints
 * itself.
 */
fun atprotoProxy(did: Did, serviceId: String): Map<String, String> = mapOf("atproto-proxy" to "${did.value}#$serviceId")

/** The output of [XrpcClient.queryWithHeaders]: the decoded body and the response's headers. */
class XrpcResponse<O>(val value: O, val headers: Headers)

/** The output of [XrpcClient.queryBytes]. */
class XrpcBytes(val bytes: ByteArray, val contentType: String?)

/**
 * A failed XRPC call. [rateLimit] is the limit the response stated, and [retryAfter] when a 429 said to try again; both null when the
 * server sent no such headers.
 */
open class XrpcException(
    val status: Int,
    val error: String,
    override val message: String?,
    val rateLimit: RateLimit? = null,
    val retryAfter: Instant? = null,
) : Exception("XRPC $status $error: $message") {
    /** Whether the body was an XRPC error, which names what failed; otherwise only [status] says anything. */
    val isXrpcError: Boolean
        get() = error != HTTP_ERROR

    companion object {
        /** [error] for a failed response whose body isn't an XRPC error (a proxy's HTML page, an empty 404). */
        const val HTTP_ERROR = "HttpError"
    }
}

/** Adds credentials to outgoing requests and decides whether a failed response is retryable. */
interface RequestAuthenticator {
    suspend fun authenticate(request: HttpRequestBuilder, nsid: String)

    /** Called for non-2xx responses; update state (nonce, tokens) and return true to retry. */
    suspend fun shouldRetry(response: HttpResponse): Boolean
}
