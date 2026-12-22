package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.BlueskyPostDelete
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.LinkCards
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock

/**
 * Posting to Bluesky over [clients] (feed/bluesky-cross-post), its link cards read through [http]: by default one that finds no page, so
 * the composer's card falls back to the title.
 */
fun testBlueskyPosting(
    db: AppDatabase,
    clients: SessionClients,
    http: HttpClient = HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }),
): BlueskyPosting =
    BlueskyPosting(
        clients,
        LinkCards(http, Logger),
        BlueskyPostOperation(db, clients, Clock.System),
        BlueskyPostDelete(db, clients, Clock.System),
    )
