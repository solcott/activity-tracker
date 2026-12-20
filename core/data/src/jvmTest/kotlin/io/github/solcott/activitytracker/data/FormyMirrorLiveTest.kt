package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.listOwn
import io.github.solcott.activitytracker.data.activity.readOwn
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionsLiveTest
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The for-my mirror against the local stack (feed/formy-mirror, task 7.2): with sharing on, a Public run is shared at its rkey; narrowed to
 * Followers its record is gone; sharing turned off leaves none of ours. Skipped unless `FORMY_LIVE` names the account (`alice`), with
 * `TEST_ACCOUNT_PASSWORD` from `docker/.env`:
 * ```
 * FORMY_LIVE=alice TEST_ACCOUNT_PASSWORD=… ./gradlew :core-data:jvmTest --tests "*.FormyMirrorLiveTest"
 * ```
 */
class FormyMirrorLiveTest {
    @Test
    @Suppress("LongMethod") // One walk through the task's steps against the live stack, in order.
    fun sharingFollowsThePublicActivities() {
        val name = System.getenv("FORMY_LIVE") ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the account in" }
        val appViewUrl = System.getenv("FORMY_LIVE_APPVIEW") ?: "http://localhost:8081"
        runBlocking {
            withTimeout(5.minutes) {
                val http = createHttpClient()
                val appViewDid =
                    AtJson.parseToJsonElement(http.get("$appViewUrl/.well-known/did.json").bodyAsText())
                        .jsonObject
                        .getValue("id")
                        .jsonPrimitive
                        .content
                val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.appLoopback(REDIRECT))
                val handle = "$name.test"
                val identity = IdentityResolver(http, config)
                val oauth = OAuthClient(http, identity, config.oauth)
                val request = oauth.startAuthorization(handle)
                val signIn = ClubDiscussionsLiveTest.BrowserSignIn(handle, password).authorize(request.authorizeUrl)
                val session = oauth.completeAuthorization(request.pending, signIn)
                val db = inMemoryDatabase()
                val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
                store.saveSession(session)
                val manager = OAuthSessionManager(oauth, store).apply { restore() }
                val clients = SessionClients(session, http, manager, config, identity, Clock.System, OutboxPacing(), AccountMarks(db))
                val s = FakeAthletePds.athleteSession(db, clients)
                assertTrue(s.sharePrefs.canUse, "the session's grant covers actor.sharePrefs")

                fun ours(records: Map<String, JsonObject>) = records.filterValues {
                    AtJson.decodeFromJsonElement(FormyActivityRecord.serializer(), it).createdWith?.clientId == clients.formyClientId
                }

                // The setting on: a Public run is shared at its rkey.
                s.sharePrefs.save(true)
                s.outbox.drain()
                val draft =
                    ActivityDraft(
                            type = ActivityType(Sport.RUN),
                            title = "Live formy run",
                            description = null,
                            startedAt = Clock.System.now() - 40.minutes,
                            elapsed = 30.minutes,
                        )
                        .withVisibility(VisibilityChoice.PUBLIC)
                val uri = s.activities.publish(draft)
                s.outbox.drain()
                val rkey = checkNotNull(uri.rkey)
                val shared = clients.readOwn(Nsid.FORMY_ACTIVITY, rkey, null)
                println("Published $uri; for-my record at its rkey: $shared")
                assertNotNull(shared, "the Public run is shared at its rkey")
                assertEquals("Live formy run", AtJson.decodeFromJsonElement(FormyActivityRecord.serializer(), shared).title)

                // Narrowed to Followers: the shared record is gone.
                val record =
                    AtJson.decodeFromJsonElement(
                        ActivityRecord.serializer(),
                        checkNotNull(clients.readOwn(Nsid.FEED_ACTIVITY, rkey, null)),
                    )
                val view =
                    ActivityView(
                        uri = uri,
                        cid = Cid("bafyrecx"),
                        author = ProfileViewBasic(did = clients.did, handle = Handle(handle)),
                        record = record,
                        likeCount = 0,
                        commentCount = 0,
                        indexedAt = Clock.System.now(),
                        visibility = Visibility.PUBLIC,
                    )
                s.manager.setVisibility(view, VisibilityChoice(Visibility.FOLLOWERS))
                s.outbox.drain()
                println("Narrowed to Followers; for-my record now: ${clients.readOwn(Nsid.FORMY_ACTIVITY, rkey, null)}")
                assertNull(clients.readOwn(Nsid.FORMY_ACTIVITY, rkey, null), "narrowing withdrew it")

                // The setting off: none of ours is left.
                s.sharePrefs.save(false)
                s.outbox.drain()
                val left = ours(clients.listOwn(Nsid.FORMY_ACTIVITY, null))
                println("Sharing off; our for-my records left: ${left.keys}")
                assertTrue(left.isEmpty(), "turning sharing off withdrew every record of ours")

                // Leave alice's account as it was.
                s.manager.delete(view.copy(visibility = Visibility.FOLLOWERS), withRecordings = false)
                s.outbox.drain()
            }
        }
    }

    private companion object {
        const val PDS = "http://localhost:2583"
        const val PLC = "http://localhost:2582"
        const val REDIRECT = "http://127.0.0.1:8766/callback"
    }
}
