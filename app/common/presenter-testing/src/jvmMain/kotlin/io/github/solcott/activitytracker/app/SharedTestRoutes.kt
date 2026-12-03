package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf

/**
 * The fake PDS's and AppView's answers that every test engine gives the same way ([ActivityTestBase], [SessionTestFixture]): a service-auth
 * token, and the AppView's DID document naming its space service. Null for any other [path], which the engine answers itself.
 */
internal fun MockRequestHandleScope.sharedTestRoute(path: String): HttpResponseData? {
    val json = headersOf("Content-Type", "application/json")
    return when (path) {
        "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
        "/.well-known/did.json" ->
            respond(
                """{"id":"did:web:appview.test","service":[
                   {"id":"#activitytracker_space","type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                headers = json,
            )
        else -> null
    }
}

/**
 * The fake PDS's answer to the app's spaces probe, `getSpace` without its `space` (`probeSpacesSupport`): the lexicon refusal a PDS with
 * Spaces gives when [supported], else 501 `MethodNotImplemented` as from the AppView a PDS without them forwards it to. Null for any other
 * request.
 */
internal fun MockRequestHandleScope.spacesProbeAnswer(request: HttpRequestData, supported: Boolean): HttpResponseData? {
    if (request.url.encodedPath != "/xrpc/com.atproto.space.getSpace" || request.url.parameters["space"] != null) return null
    val json = headersOf("Content-Type", "application/json")
    return if (supported) {
        respond("""{"error":"InvalidRequest","message":"${Space.GetSpace.INVALID_PARAMS}"}""", HttpStatusCode.BadRequest, json)
    } else {
        respond("""{"error":"MethodNotImplemented","message":"Method Not Implemented"}""", HttpStatusCode.NotImplemented, json)
    }
}
