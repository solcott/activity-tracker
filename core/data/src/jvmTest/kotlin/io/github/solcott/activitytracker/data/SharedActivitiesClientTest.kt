package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SharedFrom
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.GeoPoint
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Other apps' shared activities (feed/formy-activities) on the client: asked for by header, and never asked about what they lack. */
class SharedActivitiesClientTest {
    private val did = Did("did:plc:alice")

    /** Google's example polyline: its first point is (38.5, -120.2). */
    private val sierra = "_p~iF~ps|U_ulLnnqC"

    private fun view(collection: String, rkey: String, start: String, polyline: String?, shared: Boolean) =
        ActivityView(
            uri = AtUri.of(did, collection, rkey),
            cid = Cid("bafyrei$rkey"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.RUN,
                    startedAt = Instant.parse(start),
                    elapsedTime = 1800,
                    createdAt = Instant.parse(start),
                    polyline = polyline,
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse(start),
            sharedFrom = if (shared) SharedFrom(name = "Treeline") else null,
        )

    private var served = emptyList<ActivityView>()
    private val asked = mutableListOf<String>()
    private val features = mutableListOf<String?>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath
                if (path != "/xrpc/com.atproto.server.getServiceAuth") {
                    asked += path
                    features += request.headers[ClientFeatures.HEADER]
                }
                when (path) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_AUTHOR_ACTIVITIES}" ->
                        respond(
                            AtJson.encodeToString(GetAuthorActivities.Output.serializer(), GetAuthorActivities.Output(served)),
                            headers = json,
                        )
                    else -> respondError(HttpStatusCode.NotFound)
                }
            },
        )

    @Test
    fun theAppViewIsToldTheClientShowsSharedActivities() = runTest {
        val (db, _, clients) = signedInTestSession(http, did = did)
        FeedRepository(db, clients, LocalLikes(), Logger).latestOwnStart()
        assertTrue(features.isNotEmpty())
        features.forEach { assertTrue(ClientFeatures.SHARED_ACTIVITIES in ClientFeatures.parse(it)) }
    }

    @Test
    fun aSharedActivityIsNotTheAthletesOwnStart() = runTest {
        val (db, _, clients) = signedInTestSession(http, did = did)
        served =
            listOf(
                view(Nsid.FORMY_ACTIVITY, "3kb", "2026-10-02T08:00:00Z", "??", shared = true),
                view(Nsid.FEED_ACTIVITY, "3ka", "2026-10-01T08:00:00Z", sierra, shared = false),
            )
        assertEquals(GeoPoint(38.5, -120.2), FeedRepository(db, clients, LocalLikes(), Logger).latestOwnStart())
    }

    @Test
    fun aSharedActivityHasNoStreamsCommentsOrLikesAndTheAppViewIsNotAsked() = runTest {
        val (db, _, clients) = signedInTestSession(http, did = did)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        val uri = AtUri.of(did, Nsid.FORMY_ACTIVITY, "3kshared")
        assertNull(feed.streams(uri))
        assertEquals(emptyList(), feed.comments(uri).comments)
        assertEquals(emptyList(), feed.likes(uri))
        assertEquals(emptyList(), asked)
    }
}
