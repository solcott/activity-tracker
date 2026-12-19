package io.github.solcott.activitytracker.tools.lexicon

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** An answer: its [status], its [body] and, for a redirect, where it points. */
data class HttpAnswer(val status: Int, val body: String, val location: String? = null)

/** The upstream watch's HTTP (dev/upstream-tracking): [JdkHttp] over the network, recorded answers in tests. Redirects aren't followed. */
fun interface UpstreamHttp {
    fun get(url: String): HttpAnswer
}

/** GETs [url] and parses its JSON, failing on anything but a 200. */
fun UpstreamHttp.json(url: String): JsonElement {
    val answer = get(url)
    if (answer.status != HTTP_OK) throw IOException("$url answered ${answer.status}")
    return Json.parseToJsonElement(answer.body)
}

const val HTTP_OK = 200

/** [UpstreamHttp] by the JDK's client. [githubToken] (the workflow's own token) raises GitHub's rate limit; it is sent to GitHub only. */
class JdkHttp(private val githubToken: String?) : UpstreamHttp {
    private val client = HttpClient.newBuilder().connectTimeout(TIMEOUT).followRedirects(HttpClient.Redirect.NEVER).build()

    override fun get(url: String): HttpAnswer {
        val request =
            HttpRequest.newBuilder(URI(url)).timeout(TIMEOUT).header("User-Agent", "activitytracker-upstream-watch").apply {
                if (githubToken != null && URI(url).host == "api.github.com") header("Authorization", "Bearer $githubToken")
            }
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        return HttpAnswer(response.statusCode(), response.body(), response.headers().firstValue("location").orElse(null))
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(30)
    }
}

/** [key]'s object, failing as a bad answer (so the source is reported as not checked) when it is missing. */
fun JsonElement.obj(key: String): JsonObject = (jsonObject[key] as? JsonObject) ?: throw IOException("answer has no object '$key'")

fun JsonElement.arr(key: String): JsonArray = (jsonObject[key] as? JsonArray) ?: throw IOException("answer has no array '$key'")

fun JsonElement.str(key: String): String =
    (jsonObject[key] as? JsonPrimitive)?.contentOrNull ?: throw IOException("answer has no string '$key'")

fun JsonElement.strOrNull(key: String): String? = ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull
