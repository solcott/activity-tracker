package io.github.solcott.activitytracker.appview

import io.ktor.server.application.Application
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install

/** The header that asks search engines to leave a response out of their index. */
internal const val ROBOTS_HEADER = "X-Robots-Tag"

/**
 * Every response says `noindex` (feed/signed-out-pages): the app has no server rendering, so nothing it serves is meant for search results,
 * and pages shared signed out stay reachable from their links alone.
 */
private val NoIndex = createApplicationPlugin("NoIndex") { onCall { call -> call.response.headers.append(ROBOTS_HEADER, "noindex") } }

internal fun Application.installNoIndex() {
    install(NoIndex)
}
