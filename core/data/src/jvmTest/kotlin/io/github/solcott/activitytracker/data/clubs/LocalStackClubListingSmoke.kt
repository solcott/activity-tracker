package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.cookies.cookies
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.contentType
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assume.assumeTrue

/**
 * The public-club-members change (task 5.1) against the running local stack, through the app's own repositories: an owner creates a Public
 * club showing members, a member opts in and another doesn't, and an outsider's AppView answers hold only the first; then the club goes
 * Private and lists no one. Runs only when `build/local-stack-smoke.properties` exists (password, appViewUrl, appViewDid, plcUrl,
 * groupHostUrl and the four accounts' DIDs), so `check` and CI skip it. Each account signs in through the PDS's own sign-in and consent
 * steps, scripted as its authorize page calls them.
 */
class LocalStackClubListingSmoke {
    private val props = File("build/local-stack-smoke.properties")

    @Suppress("LongMethod") // One story against the live stack, step by step.
    @Test
    fun nonMembersSeeOnlyListedMembersUntilTheClubGoesPrivate() = runBlocking {
        assumeTrue("no local stack configured", props.exists())
        val p = Properties().apply { props.inputStream().use(::load) }
        val config =
            AtprotoConfig(
                p.getProperty("plcUrl"),
                null,
                p.getProperty("appViewUrl"),
                p.getProperty("appViewDid"),
                OAuthClientConfig.appLoopback("http://127.0.0.1/"),
                groupHostUrl = p.getProperty("groupHostUrl"),
            )
        val http = HttpClient { expectSuccess = false }
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val password = p.getProperty("password")

        val owner = Athlete(signIn(oauth, Did(p.getProperty("owner")), password), http, config, identity, oauth)
        val listed = Athlete(signIn(oauth, Did(p.getProperty("listed")), password), http, config, identity, oauth)
        val unlisted = Athlete(signIn(oauth, Did(p.getProperty("unlisted")), password), http, config, identity, oauth)
        val outsider = Athlete(signIn(oauth, Did(p.getProperty("outsider")), password), http, config, identity, oauth)
        println("signed in: owner ${owner.did}, listed ${listed.did}, unlisted ${unlisted.did}, outsider ${outsider.did}")

        val domain = checkNotNull(owner.clubs.clubHandleDomain()) { "the group host has no handle domain" }
        val now = Clock.System.now()
        val club =
            owner.clubs.create(
                ClubDraft(
                    handle = "pcm${now.epochSeconds}$domain",
                    about = AboutRecord("Listing Smoke Riders", description = "public-club-members 5.1"),
                    joinPolicy = JoinPolicy.APPROVAL,
                    metaPublic = true,
                    profile = ClubProfileRecord(listOf(SegmentSportGroup.RIDE), createdAt = now, membersShown = true),
                ),
            )
        println("created $club")

        for (member in listOf(listed, unlisted)) {
            val asked = member.clubs.requestJoin(club)
            println("${member.did} asked to join: ${asked.status}")
            owner.clubs.approve(club, member.did)
            member.clubs.confirm(club)
        }
        listed.prefs.setListedIn(club, true)
        unlisted.prefs.setListedIn(club, false)
        println("listed: ${listed.prefs.load().listedClubs}, unlisted: ${unlisted.prefs.load().listedClubs}")

        // Each member's public activity: only the listed one's may reach the outsider through the club feed.
        listed.publicActivity("Listed member's ride")
        unlisted.publicActivity("Unlisted member's ride")

        // The AppView syncs the club's spaces on notice, and each athlete's self space once announced; give it a moment to catch up.
        val listedAndOwnerConfirmed =
            await("the outsider sees the listed member") {
                outsider.members(club).contains(listed.did.value)
            }
        assertTrue(listedAndOwnerConfirmed)
        val members = outsider.members(club)
        println("outsider's getMembers: $members")
        assertEquals(listOf(listed.did.value), members, "an outsider sees only the member who chose to be listed")

        val insider = unlisted.members(club)
        println("a member's getMembers: $insider")
        assertTrue(insider.containsAll(listOf(owner.did.value, listed.did.value, unlisted.did.value)), "members see every member")

        await("the listed member's activity reaches the club feed") { outsider.feed(club).isNotEmpty() }
        val feed = outsider.feed(club)
        println("outsider's getClubFeed: $feed")
        assertEquals(setOf(listed.did.value), feed.toSet(), "the outsider's club feed holds only the listed member's activities")
        println("a member's getClubFeed authors: ${unlisted.feed(club).toSet()}")

        val stats = runCatching { outsider.stats(club) }
        println("outsider's getClubStats: ${stats.exceptionOrNull() ?: stats.getOrNull()}")
        assertTrue((stats.exceptionOrNull() as? XrpcException)?.status == FORBIDDEN, "stats are members-only")

        owner.clubs.saveVisibility(club, "private")
        await("a Private club lists no one to the outsider") { runCatching { outsider.members(club) }.getOrNull().isNullOrEmpty() }
        val after = runCatching { outsider.members(club) }
        println("outsider's getMembers once Private: ${after.exceptionOrNull() ?: after.getOrNull()}")
        assertTrue(after.getOrNull().isNullOrEmpty(), "a Private club lists no member to a non-member")
        val feedAfter = runCatching { outsider.feed(club) }
        println("outsider's getClubFeed once Private: ${feedAfter.exceptionOrNull() ?: feedAfter.getOrNull()}")
        assertTrue(feedAfter.getOrNull().isNullOrEmpty(), "a Private club's feed reaches no non-member")
        println("PASS $club")
    }

    /** Retries [check] every 3 seconds for up to 7 minutes (the AppView pulls every space at least every 5). */
    private suspend fun await(what: String, check: suspend () -> Boolean): Boolean {
        repeat(ATTEMPTS) { attempt ->
            if (runCatching { check() }.getOrDefault(false)) return true
            if (attempt % 10 == 0) println("waiting: $what")
            delay(RETRY_MILLIS)
        }
        fail("timed out: $what")
    }

    /** Signs [did] in through the PDS's authorize page, as its own script does: sign in, then consent, then the redirect's code. */
    private suspend fun signIn(oauth: OAuthClient, did: Did, password: String): OAuthSession {
        val request = oauth.startAuthorization(did.value)
        val browser = HttpClient {
            expectSuccess = false
            install(HttpCookies)
        }
        val page = Url(request.authorizeUrl)
        val issuer = page.toString().substringBefore(page.encodedPath)
        browser.get(request.authorizeUrl)
        val csrf = browser.cookies(issuer).firstOrNull { it.name == "csrf-token" }?.value ?: error("no CSRF cookie from $issuer")
        suspend fun api(endpoint: String, body: String): String =
            browser
                .post("$issuer/@atproto/oauth-provider/~api$endpoint") {
                    header("Origin", issuer)
                    header("Referer", request.authorizeUrl)
                    header("Sec-Fetch-Mode", "same-origin")
                    header("Sec-Fetch-Site", "same-origin")
                    header("x-csrf-token", csrf)
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
                .bodyAsText()
        val signedIn = api("/sign-in", """{"locale":"en","identifier":"${did.value}","password":"$password","remember":true}""")
        check("account" in signedIn) { "sign-in refused for $did: $signedIn" }
        val consent = api("/consent", """{"did":"${did.value}"}""")
        val url = AtJson.parseToJsonElement(consent).jsonObject["url"]?.jsonPrimitive?.content ?: error("consent refused: $consent")
        val params = Url(url).parameters.let { q -> q.names().associateWith { q[it].orEmpty() } }
        browser.close()
        return oauth.completeAuthorization(request.pending, params)
    }

    /** One signed-in athlete with the app's clients and the repositories under test. */
    private class Athlete(session: OAuthSession, http: HttpClient, config: AtprotoConfig, identity: IdentityResolver, oauth: OAuthClient) {
        val did = session.did
        private val db = inMemoryDatabase()
        private val manager: OAuthSessionManager
        val clients: SessionClients
        val clubs: ClubRepository
        val prefs: ClubPrefsRepository

        init {
            val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
            runBlocking { store.saveSession(session) }
            manager = OAuthSessionManager(oauth, store).apply { runBlocking { restore() } }
            clients = SessionClients(session, http, manager, config, identity, Clock.System, OutboxPacing(), AccountMarks(db))
            val groups = GroupSessions(session, testClubSessions(db), oauth, http, Clock.System, Logger)
            clubs = ClubRepository(clients, groups, oauth, identity, http, db, Clock.System, config)
            prefs = ClubPrefsRepository(clients, Clock.System, SelfRecordSaves(db, clients, Clock.System))
        }

        suspend fun members(club: Did): List<String> =
            clients.appView.query(GetMembers.method, GetMembers.Params(club, limit = 50)).members.map { it.actor.did.value }

        suspend fun feed(club: Did): List<String> =
            clients.appView.query(GetClubFeed.method, GetClubFeed.Params(club, limit = 50)).activities.map { it.author.did.value }

        suspend fun stats(club: Did) = clients.appView.query(GetClubStats.method, GetClubStats.Params(club))

        suspend fun publicActivity(title: String) {
            val now = Clock.System.now()
            val record =
                ActivityRecord(sport = "ride", startedAt = now, elapsedTime = 3600, createdAt = now, title = title, distance = 20_000)
            clients.pds.procedure(
                PutRecord.method,
                PutRecord.Input(
                    did,
                    Nsid.FEED_ACTIVITY,
                    "pcm${now.toEpochMilliseconds()}",
                    AtJson.encodeToJsonElement(ActivityRecord.serializer(), record),
                ),
            )
        }
    }

    private companion object {
        const val FORBIDDEN = 403
        const val ATTEMPTS = 140
        const val RETRY_MILLIS = 3_000L
    }
}
