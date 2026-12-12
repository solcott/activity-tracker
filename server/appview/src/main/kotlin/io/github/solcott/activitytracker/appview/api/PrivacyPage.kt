package io.github.solcott.activitytracker.appview.api

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/**
 * The public privacy page (ui/privacy-page): what the app keeps, where it lives and who sees it, in plain language, readable signed out.
 * Two static files from resources, `privacy/privacy.html` and its stylesheet, under a CSP that allows nothing else: no scripts, no
 * trackers, and no cookies set. The web footer, the app stores and the signed-out site link to it.
 */
internal fun Route.privacyPage() {
    get("/privacy") { call.respondStatic("privacy/privacy.html", ContentType.Text.Html.withParameter("charset", "utf-8")) }
    get("/privacy/privacy.css") { call.respondStatic("privacy/privacy.css", ContentType.Text.CSS) }
}

private suspend fun ApplicationCall.respondStatic(path: String, type: ContentType) {
    val bytes = PrivacyPageResources::class.java.classLoader.getResourceAsStream(path)?.use { it.readBytes() }
    if (bytes == null) return respondText("Not found", status = HttpStatusCode.NotFound)
    response.header("Content-Security-Policy", "default-src 'none'; style-src 'self'; frame-ancestors 'none'; base-uri 'none'")
    response.header(HttpHeaders.CacheControl, "public, max-age=3600")
    respondBytes(bytes, type)
}

/** Anchors the class loader the page's resources come from. */
private object PrivacyPageResources
