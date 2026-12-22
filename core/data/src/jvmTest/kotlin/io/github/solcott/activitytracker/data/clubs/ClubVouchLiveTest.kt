package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.VouchRecord
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.DescribeServer
import io.github.solcott.activitytracker.lexicon.atproto.GetServiceAuth
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * A club's vouch end to end on the local stack (clubs/delegated-verification), through the app's own repositories over real OAuth sessions
 * and the real group host: the founder makes a league club, a trusted organization vouches for it and lets it vouch in turn, and the club
 * vouches for another organization in its own public repo, changes the vouch, and takes it back. Skipped unless `CLUB_VOUCH_LIVE` names
 * three local accounts (founder, trusted organization, organization to vouch for), signed in with `TEST_ACCOUNT_PASSWORD`, with the AppView
 * at `CLUB_VOUCH_APPVIEW` (default `http://localhost:8081`). Trust the second one first on the admin site's Verifiers page: its vouches
 * count for leagues and the third one's kind, with one level of delegation.
 *
 * ```
 * CLUB_VOUCH_LIVE=a.test,league.test,nica.test TEST_ACCOUNT_PASSWORD=… ./gradlew :core-data:jvmTest --tests "*.ClubVouchLiveTest"
 * ```
 */
class ClubVouchLiveTest {
    @Test
    @Suppress("LongMethod") // One walk through the whole flow, in the order the spec tells it.
    fun aClubVouchesThroughItsHostEndToEnd() {
        val names = System.getenv("CLUB_VOUCH_LIVE")?.split(',')?.map { it.trim() } ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        val appViewUrl = System.getenv("CLUB_VOUCH_APPVIEW") ?: "http://localhost:8081"
        runBlocking {
            withTimeout(10.minutes) {
                val http = createHttpClient()
                val appViewDid =
                    AtJson.parseToJsonElement(http.get("$appViewUrl/.well-known/did.json").bodyAsText())
                        .jsonObject
                        .getValue("id")
                        .jsonPrimitive
                        .content
                val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.appLoopback(REDIRECT), groupHostUrl = HOST)
                val (founder, root) = names.take(2).map { Live.signIn(http, config, it, password) }
                val subjectHandle = names[2]

                // The founder's league club: its session covers vouches, but nobody trusted lets it vouch yet.
                val stamp = Clock.System.now().epochSeconds
                val clubName = "Vouching League $stamp"
                val club = founder.clubs.create(draft("vouch$stamp.clubs.test", clubName))
                println("Made $club; the club session was granted: ${founder.sessions.scope(club)}")
                assertTrue(founder.vouches.canVouchAs(club), "the club session covers its vouches")
                assertTrue(
                    eventually { founder.mayVouchAs(club) == false },
                    "its owner may manage its vouches, but nobody lets it vouch yet",
                )

                // The trusted organization finds the club and lets it vouch for the subject's kind.
                assertNotNull(root.vouches.own().scope, "trust ${names[1]} on the admin site first")
                val listed = found(root, clubName, author = null) { it.organization.did == club }
                val kinds = assertNotNull(root.vouches.own().scope?.delegateKinds, "its trust allows one level of delegation")
                root.vouch(listed, VouchRelation.CHAPTER, author = null, mayVouch = kinds)
                try {
                    assertTrue(eventually { founder.mayVouchAs(club) == true }, "the club may vouch once its root's vouch counts")
                    assertTrue(founder.vouches.own(club).scope?.delegateKinds.isNullOrEmpty(), "a delegate can't delegate further")

                    // The club vouches: the record is in its public repo at the host, and the AppView counts it.
                    val target = found(founder, subjectHandle, club) { it.organization.handle.value == subjectHandle }
                    val subject = target.organization.did
                    founder.vouch(target, VouchRelation.MEMBER, author = club)
                    assertEquals(VouchRelation.MEMBER, assertNotNull(record(http, club, subject), "the host holds the vouch").relation)
                    assertTrue(eventually { founder.vouch(club, subject)?.status == VouchStatus.COUNTED }, "the club's vouch counts")
                    assertTrue(root.vouches.vouched(club).organizations.any { it.organization.did == subject }, "anyone sees it")

                    // Vouching again replaces it.
                    founder.vouch(target, VouchRelation.TEAM, author = club)
                    assertEquals(VouchRelation.TEAM, record(http, club, subject)?.relation)
                    assertTrue(eventually { founder.vouch(club, subject)?.relation == VouchRelation.TEAM }, "the AppView takes the change")

                    // Taking it back removes the record and the listing.
                    founder.vouches.revoke(subject, author = club)
                    assertNull(record(http, club, subject), "the host dropped the vouch")
                    assertTrue(eventually { founder.vouch(club, subject) == null }, "the AppView dropped it")
                    assertTrue(root.vouches.vouched(club).organizations.isEmpty())
                } finally {
                    root.vouches.revoke(club)
                }
                assertTrue(eventually { founder.vouches.own(club).scope == null }, "the club may not vouch once its root takes it back")
                founder.clubs.delete(club)
                println("PASS")
            }
        }
    }

    /** A session from before the app asked for vouches: the host refuses the write in the words the app reads as "sign in again". */
    @Test
    fun anOlderClubSessionIsAskedToSignInAgain() {
        val name = System.getenv("CLUB_VOUCH_LIVE")?.split(',')?.first()?.trim() ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        runBlocking {
            withTimeout(2.minutes) {
                val http = createHttpClient()
                val config =
                    AtprotoConfig(
                        PLC,
                        PDS,
                        "http://localhost:8081",
                        "did:web:unused.test",
                        OAuthClientConfig.appLoopback(REDIRECT),
                        groupHostUrl = HOST,
                    )
                val founder = Live.signIn(http, config, name, password)
                val before = AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_VOUCH_SCOPE}", "")
                val club = founder.provision("old${Clock.System.now().epochSeconds}.clubs.test", before)
                try {
                    assertFalse(founder.vouches.canVouchAs(club), "the page offers the sign-in before any write")
                    val subject = Did("did:plc:5wnp23ajr4k5dyuofgthjw4y")
                    assertFailsWith<ClubVouchScopeMissingException> {
                        founder.vouches.vouch(
                            subject,
                            Handle("league.test"),
                            "League",
                            OrganizationKind.LEAGUE,
                            VouchRelation.MEMBER,
                            author = club,
                        )
                    }
                    assertFailsWith<ClubVouchScopeMissingException> { founder.vouches.revoke(subject, author = club) }
                    assertTrue(founder.sessions.has(club), "the session is kept for everything else")
                } finally {
                    founder.clubs.delete(club)
                }
                println("PASS")
            }
        }
    }

    /** One signed-in account and the app's club and vouch repositories over it. */
    private class Live(
        val clubs: ClubRepository,
        val vouches: VouchRepository,
        val sessions: GroupSessions,
        private val clients: SessionClients,
        private val oauth: OAuthClient,
    ) {
        /** Makes the bare group [handle] at the host with a session granted [scope], and keeps it as the app does. */
        suspend fun provision(handle: String, scope: String): Did {
            val host = XrpcClient(createHttpClient(), HOST).query(DescribeServer.method, NoParams).did
            val auth = suspend {
                clients.pds.query(GetServiceAuth.method, GetServiceAuth.Params(host.value, lxm = "org.atgrp.internal.provisionGroup")).token
            }
            val request = buildJsonObject {
                put("handle", handle)
                put("displayName", "Older session")
            }
            val session = oauth.forGroups.provisionGroup(HOST, auth, request, scope).session
            return session.did.also { sessions.save(it, session) }
        }

        /** [club]'s vouch for [subject] as its owner's list shows it, or null while there is none. */
        suspend fun vouch(club: Did, subject: Did): OwnVouch? = vouches.own(club).vouches.firstOrNull { it.subject == subject }

        /** Whether anyone trusted lets [club] vouch, or null while the AppView hasn't read who owns the club. */
        suspend fun mayVouchAs(club: Did): Boolean? =
            try {
                vouches.own(club).scope != null
            } catch (e: XrpcException) {
                if (e.status == HttpStatusCode.Forbidden.value) null else throw e
            }

        /** Vouches for [target] as the search shows it now, as Verified organizations' sheet does. */
        suspend fun vouch(target: Vouchable, relation: String, author: Did?, mayVouch: List<String> = emptyList()) {
            val organization = target.organization
            val name = checkNotNull(target.name ?: organization.displayName) { "${organization.did} has no name to vouch for" }
            vouches.vouch(organization.did, organization.handle, name, organization.kind, relation, mayVouch, author)
        }

        companion object {
            /** Signs [handle] in through its PDS's authorization pages, as the app's loopback client, and builds its repositories. */
            suspend fun signIn(http: HttpClient, config: AtprotoConfig, handle: String, password: String): Live {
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
                val sessions = GroupSessions(checkNotNull(manager.restore()), testClubSessions(db), oauth, http, Clock.System, Logger)
                val outbox = OutboxProcessor(db, clients, Logger)
                val writer = OutboxWriter(db, clients, Clock.System)
                return Live(
                    ClubRepository(clients, sessions, oauth, identity, http, db, Clock.System, config),
                    VouchRepository(clients, writer, outbox, sessions, Clock.System),
                    sessions,
                    clients,
                    oauth,
                )
            }
        }
    }

    private companion object {
        const val PDS = "http://localhost:2583"
        const val PLC = "http://localhost:2582"
        const val HOST = "http://localhost:2600"
        const val REDIRECT = "http://127.0.0.1:8766/callback"
        const val ATTEMPTS = 90

        fun draft(handle: String, name: String) =
            ClubDraft(
                handle = handle,
                about = AboutRecord(name, description = "Vouches for its teams"),
                joinPolicy = JoinPolicy.APPROVAL,
                metaPublic = true,
                profile = ClubProfileRecord(listOf(SegmentSportGroup.RIDE), createdAt = Clock.System.now(), kind = ClubKind.LEAGUE),
            )

        /** The organization matching [wanted] once [live]'s search for [query] as [author] finds it. */
        suspend fun found(live: Live, query: String, author: Did?, wanted: (Vouchable) -> Boolean): Vouchable {
            var found: Vouchable? = null
            assertTrue(
                eventually { live.vouches.search(query, author).organizations.firstOrNull(wanted).also { found = it } != null },
                query,
            )
            return checkNotNull(found).also { assertTrue(it.allowed, "may vouch for ${it.organization.did}: ${it.reason}") }
        }

        /** [club]'s vouch for [subject] as anyone reads it from the host, or null when it holds none. */
        suspend fun record(http: HttpClient, club: Did, subject: Did): VouchRecord? {
            val answer =
                http.get("$HOST/xrpc/com.atproto.repo.getRecord") {
                    parameter("repo", club.value)
                    parameter("collection", Nsid.ACTOR_VOUCH)
                    parameter("rkey", subject.value)
                }
            if (answer.status != HttpStatusCode.OK) return null
            return AtJson.decodeFromJsonElement(
                VouchRecord.serializer(),
                AtJson.parseToJsonElement(answer.bodyAsText()).jsonObject.getValue("value"),
            )
        }

        suspend fun eventually(check: suspend () -> Boolean): Boolean {
            repeat(ATTEMPTS) {
                if (check()) return true
                delay(500)
            }
            return false
        }
    }
}
