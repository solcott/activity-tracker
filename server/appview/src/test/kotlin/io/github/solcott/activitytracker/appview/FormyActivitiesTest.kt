package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.FormyActivities
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.index.formyBackfillsDue
import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activities
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.http.headersOf
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.junit.Rule

/**
 * Shared activities (feed/formy-activities): other apps' `space.for-my.activity` records indexed from the repos of athletes with a profile,
 * paired with their own activities, and served beside them only to clients that name the feature.
 */
class FormyActivitiesTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val keys = listOf(alice, bob).associateWith { TestAccountKey() }
    private val clientId = "https://treeline.world/oauth/client-metadata.json"

    @get:Rule val h2 = TestH2()
    private val db = h2.db
    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" }).checkingNewHandles()
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })

    private val metadata =
        """{"client_id":"$clientId","client_name":"Treeline","client_uri":"https://treeline.world",""" +
            """"${FormyClients.TEMPLATE_KEY}":"https://treeline.world/activity/{did}/{rkey}"}"""
    private val formyClients =
        FormyClients(
            HttpClient(MockEngine { respond(metadata, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }),
        )

    private fun commit(did: String, collection: String, rkey: String, record: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-10-21T12:00:00.000000Z",
                operation = if (record == null) "delete" else "create",
                collection = collection,
                rkey = rkey,
                record = record?.let { AtJson.parseToJsonElement(it).jsonObject },
                cid = "bafy$rkey",
            ),
        )
    }

    private fun profile(did: String) = commit(did, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${did.last()}"}""")

    private fun follow(author: String, subject: String) =
        commit(
            author,
            Nsid.GRAPH_FOLLOW,
            "3kf${author.last()}${subject.last()}",
            """{"subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    /** A shared record of a 30-minute run, at [start] unless given, written with Treeline. */
    private fun shared(
        author: String,
        rkey: String,
        start: String = "2026-10-02T07:00:00Z",
        extra: String = """"elapsedTime":1800,"distance":"5012.4","createdWith":{"clientId":"$clientId"}""",
    ) = commit(author, Nsid.FORMY_ACTIVITY, rkey, """{"sport":"run","startedAt":"$start","createdAt":"2026-10-02T08:00:00Z",$extra}""")

    /** One of [author]'s own activities: a 30-minute run at [start], public or at [tier]. */
    private fun own(
        author: String,
        rkey: String,
        start: String = "2026-10-02T07:00:00Z",
        tier: String = Visibility.PUBLIC,
        recorded: String? = null,
    ) {
        val moved = recorded?.let { """"recordedStart":{"at":"$it"},""" }.orEmpty()
        val json = """{"sport":"run","startedAt":"$start",$moved"elapsedTime":1800,"createdAt":"2026-10-02T07:31:00Z"}"""
        if (tier == Visibility.PUBLIC) commit(author, Nsid.FEED_ACTIVITY, rkey, json)
        else
            runBlocking {
                indexer.spaceWrite(
                    SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, tier),
                    Nsid.FEED_ACTIVITY,
                    rkey,
                    "bafy$rkey",
                    AtJson.parseToJsonElement(json).jsonObject,
                )
            }
    }

    private fun sharedUri(author: String, rkey: String) = "at://$author/${Nsid.FORMY_ACTIVITY}/$rkey"

    private suspend fun HttpClient.raw(nsid: String, viewer: String?, query: String, shows: Boolean): HttpResponse =
        get("/xrpc/$nsid$query") {
            viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
            if (shows) header(ClientFeatures.HEADER, ClientFeatures.SHARED_ACTIVITIES)
        }

    private suspend fun <P, O> HttpClient.query(method: XrpcQuery<P, O>, viewer: String?, query: String, shows: Boolean = true): O {
        val response = raw(method.nsid, viewer, query, shows)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(method.output, response.bodyAsText())
    }

    private suspend fun HttpClient.listOf(author: String, viewer: String? = null, shows: Boolean = true): List<ActivityView> =
        query(GetAuthorActivities.method, viewer, "?actor=$author", shows).activities

    private suspend fun HttpClient.uris(author: String, viewer: String? = null, shows: Boolean = true): List<String> =
        listOf(author, viewer, shows).map { it.uri.value }

    private suspend fun HttpClient.timeline(viewer: String, shows: Boolean = true): List<String> =
        query(GetTimeline.method, viewer, "?limit=50", shows).activities.map { it.uri.value }

    /** `getActivity`'s answer for [uri]: "OK", or the XRPC error's name (`NotFound` comes as a 400, as XRPC errors do). */
    private suspend fun HttpClient.sharedAnswer(uri: String, viewer: String?, shows: Boolean = true): String {
        val response = raw(GetActivity.method.nsid, viewer, "?uri=${uri.encodeURLParameter()}", shows)
        if (response.status == HttpStatusCode.OK) return "OK"
        return AtJson.parseToJsonElement(response.bodyAsText()).jsonObject["error"].toString().trim('"')
    }

    private fun ApplicationTestBuilder.app(names: FormyClients? = null) {
        application { appView(config, db, verifier, formyClients = names) }
    }

    @Test
    fun servesASharedActivityOnlyToClientsThatShowThem() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kshare")
        assertEquals(listOf(sharedUri(alice, "3kshare")), client.uris(alice))
        assertEquals(emptyList(), client.uris(alice, shows = false), "an older client gets none")
        assertEquals("NotFound", client.sharedAnswer(sharedUri(alice, "3kshare"), null, shows = false))
        assertEquals("OK", client.sharedAnswer(sharedUri(alice, "3kshare"), null))
    }

    @Test
    fun aChangeNearOneOfTwoCompetingRecordsLeavesBothUnpaired() = testApplication {
        app()
        profile(alice)
        // A four-day activity that two other apps' records both match by time, so neither is its unique match.
        val fourDays = """"elapsedTime":345600,"createdWith":{"clientId":"$clientId"}"""
        commit(
            alice,
            Nsid.FEED_ACTIVITY,
            "3kown",
            """{"sport":"run","startedAt":"2026-10-10T00:00:00Z","elapsedTime":345600,"createdAt":"2026-10-14T01:00:00Z"}""",
        )
        shared(alice, "3kwhole", start = "2026-10-10T00:00:00Z", extra = fourDays)
        shared(alice, "3klater", start = "2026-10-11T22:00:00Z", extra = """"elapsedTime":180000,"createdWith":{"clientId":"$clientId"}""")
        val both = setOf(sharedUri(alice, "3kwhole"), sharedUri(alice, "3klater"))
        assertEquals(both, client.uris(alice).filter { Nsid.FORMY_ACTIVITY in it }.toSet())

        // A record near the first but more than two days from the second pairs again around it: the second still competes.
        shared(alice, "3kearlier", start = "2026-10-08T12:00:00Z", extra = """"elapsedTime":1800,"createdWith":{"clientId":"$clientId"}""")
        assertEquals(both + sharedUri(alice, "3kearlier"), client.uris(alice).filter { Nsid.FORMY_ACTIVITY in it }.toSet())
    }

    @Test
    fun indexesNothingFromAnAccountWithoutAProfile() = testApplication {
        app()
        shared(bob, "3kshare")
        assertTrue(db.tx { FormyActivities.selectAll().empty() })
        profile(bob)
        assertEquals(
            listOf(Did(bob)),
            db.tx { formyBackfillsDue(10, now = 0L) },
            "its profile makes its repo due to be read",
        )
    }

    @Test
    fun aDeletedProfileTakesItsSharedActivitiesAndMakesThemDueAgain() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kshare")
        commit(alice, Nsid.ACTOR_PROFILE, "self", null)
        assertTrue(db.tx { FormyActivities.selectAll().empty() })
        assertNull(
            db.tx { Actors.select(Actors.formyBackfillQueuedAt).where { Actors.did eq alice }.single()[Actors.formyBackfillQueuedAt] },
        )
    }

    @Test
    fun dropsARecordThatBreaksItsLexicon() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kshare")
        commit(
            alice,
            Nsid.FORMY_ACTIVITY,
            "3kshare",
            """{"sport":"","startedAt":"2026-10-02T07:00:00Z","createdAt":"2026-10-02T08:00:00Z"}""",
        )
        assertEquals(emptyList(), client.uris(alice), "a rewrite with no sport drops the earlier version")
    }

    @Test
    fun neverShowsOurOwnActivityTwiceUnderOneRkey() = testApplication {
        app()
        profile(alice)
        own(alice, "3kboth", tier = AthleteSpace.FOLLOWERS)
        shared(alice, "3kboth")
        assertEquals(emptyList(), client.uris(alice), "the own activity stands for it at any tier, even one the viewer can't see")
        commit(alice, Nsid.FEED_ACTIVITY, "3kboth", null)
        runBlocking {
            indexer.spaceDelete(SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, AthleteSpace.FOLLOWERS), Nsid.FEED_ACTIVITY, "3kboth")
        }
        assertEquals(listOf(sharedUri(alice, "3kboth")), client.uris(alice), "it shows once the own activity is gone")
    }

    @Test
    fun hidesASharedActivityThatRepeatsOneOfOurs() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kshare")
        own(alice, "3kown")
        assertEquals(listOf("at://$alice/${Nsid.FEED_ACTIVITY}/3kown"), client.uris(alice), "the same time and stats pair them")
        commit(alice, Nsid.FEED_ACTIVITY, "3kown", null)
        assertEquals(listOf(sharedUri(alice, "3kshare")), client.uris(alice), "deleting ours shows it again")
    }

    @Test
    fun keepsAnUnrelatedSharedActivity() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kshare", start = "2026-10-03T18:00:00Z")
        own(alice, "3kown")
        assertEquals(
            listOf(sharedUri(alice, "3kshare"), "at://$alice/${Nsid.FEED_ACTIVITY}/3kown"),
            client.uris(alice),
            "both, newest started first",
        )
    }

    @Test
    fun timelineMergesSharedActivitiesLessBlocksAndMutes() = testApplication {
        app()
        profile(alice)
        profile(bob)
        follow(bob, alice)
        shared(alice, "3kshare")
        assertEquals(listOf(sharedUri(alice, "3kshare")), client.timeline(bob))
        assertEquals(emptyList(), client.timeline(bob, shows = false))
        runBlocking {
            indexer.spaceWrite(
                SpaceUri.of(Did(bob), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS),
                Nsid.GRAPH_MUTE,
                alice,
                "bafymute",
                AtJson.parseToJsonElement("""{"subject":"$alice","createdAt":"2026-10-21T09:00:00Z"}""").jsonObject,
            )
        }
        assertEquals(emptyList(), client.timeline(bob), "a mute hides it from the muter's timeline")
        assertEquals(1, client.listOf(alice, bob).size, "but not from the profile")
        runBlocking {
            indexer.spaceWrite(
                SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS),
                Nsid.GRAPH_BLOCK,
                bob,
                "bafyblock",
                AtJson.parseToJsonElement("""{"subject":"$bob","createdAt":"2026-10-21T09:00:00Z"}""").jsonObject,
            )
        }
        assertEquals("NotFound", client.sharedAnswer(sharedUri(alice, "3kshare"), bob), "a block hides it both ways")
    }

    @Test
    fun showsOnlyWhatTheSharedRecordHolds() = testApplication {
        app()
        profile(alice)
        shared(
            alice,
            "3kday",
            start = "2026-10-02T12:00:00Z",
            extra = """"startedAtPrecision":"day","utcOffsetMinutes":-420,"title":"Lunch run","distance":"5012.6","avgSpeed":"2.5"""",
        )
        val view = client.query(GetActivity.method, null, "?uri=${sharedUri(alice, "3kday").encodeURLParameter()}").activity
        assertEquals("2026-10-02T00:00:00Z", view.record.startedAt.toString(), "a day's start, with no time")
        assertNull(view.record.utcOffset)
        assertEquals(true, view.sharedFrom?.dateOnly)
        assertEquals("Lunch run", view.record.title)
        assertEquals(5013L, view.record.distance)
        assertEquals(2500L, view.record.avgSpeed, "mm/s")
        assertEquals(0L, view.likeCount)
        assertNull(view.viewer)
        assertNull(view.details)
    }

    @Test
    fun aSharedDistanceAndTimeGiveTheirAverageSpeed() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kpace", extra = """"distance":"10000","movingTime":3000""")
        val view = client.query(GetActivity.method, null, "?uri=${sharedUri(alice, "3kpace").encodeURLParameter()}").activity
        assertEquals(3333L, view.record.avgSpeed, "the app left its avgSpeed out, which isn't hiding the pace")
    }

    @Test
    fun namesTheWritingApp() = testApplication {
        app(formyClients)
        profile(alice)
        shared(alice, "3kshare")
        val from = assertNotNull(client.listOf(alice).single().sharedFrom)
        assertEquals("Treeline", from.name)
        assertEquals("https://treeline.world/activity/did%3Aplc%3Aalice/3kshare", from.url)
    }

    @Test
    fun anUnnamedAppIsAnotherApp() = testApplication {
        app(formyClients)
        profile(alice)
        shared(alice, "3kshare", extra = """"elapsedTime":1800""")
        val from = assertNotNull(client.listOf(alice).single().sharedFrom)
        assertNull(from.name)
        assertNull(from.url)
    }

    @Test
    fun aMovedActivityStillHidesTheCopyThatKeptTheRecordedTime() = testApplication {
        app()
        profile(alice)
        shared(alice, "3kshare")
        own(alice, "3kown")
        val ownOnly = listOf("at://$alice/${Nsid.FEED_ACTIVITY}/3kown")
        assertEquals(ownOnly, client.uris(alice))
        // Weeks away, further than any record near its new start is compared.
        own(alice, "3kown", start = "2026-11-20T14:00:00Z", recorded = "2026-10-02T07:00:00Z")
        assertEquals(ownOnly, client.uris(alice))
        shared(alice, "3kshare")
        assertEquals(ownOnly, client.uris(alice), "and when the copy is written again")
        own(alice, "3kown", start = "2026-10-02T09:00:00Z", recorded = "2026-10-02T07:00:00Z")
        shared(alice, "3kshare", start = "2026-10-02T09:00:00Z")
        assertEquals(ownOnly, client.uris(alice), "one that has the right time, too")
        own(alice, "3kown", start = "2026-11-20T14:00:00Z")
        assertEquals(2, client.uris(alice).size, "two workouts, when nothing says it was moved")
    }
}
