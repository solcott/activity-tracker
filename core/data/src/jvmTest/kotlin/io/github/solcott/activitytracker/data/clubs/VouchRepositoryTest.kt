package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.SearchVouchable
import io.github.solcott.activitytracker.lexicon.app.VouchRecord
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * [VouchRepository] (clubs/delegated-verification): an account's vouch and revoke through the outbox to its own repo, a club's as the club
 * through its own session, and the AppView reads, naming the club only when it isn't the account.
 */
class VouchRepositoryTest : ClubRepositoryFixture() {
    private val team = Did("did:plc:pcc")

    private suspend fun vouches(clubGrant: String = "atproto"): VouchRepository {
        answersRepoPuts = true
        repository()
        val config = testClubConfig()
        val store = testClubSessions(test.db)
        store.save(alice, club, clubSession(clubGrant))
        val account = test.manager.restore()!!
        val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
        val sessions = GroupSessions(account, store, oauth, http, Clock.System, Logger)
        return VouchRepository(
            test.clients,
            OutboxWriter(test.db, test.clients, Clock.System),
            OutboxProcessor(test.db, test.clients, Logger),
            sessions,
            Clock.System,
        )
    }

    private suspend fun clubSession(granted: String) =
        OAuthSession(
            did = club,
            handle = Handle("utahmtb.clubs.test"),
            pdsUrl = "https://host.test",
            issuer = "https://host.test",
            tokenEndpoint = "https://host.test/oauth/token",
            accessToken = "at",
            refreshToken = "rt",
            expiresAt = Clock.System.now() + 1.hours,
            scope = granted,
            dpopKey = DpopKey.generate().serialize(),
        )

    private fun bodies(host: String, method: String): List<JsonObject> =
        calls.filter { it.first == host && it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    @Test
    fun anAccountVouchesAndRevokesThroughItsOwnRepo() = runTest {
        val vouches = vouches()
        vouches.vouch(
            team,
            Handle("pcmtb.org"),
            "  Park City Composite ",
            OrganizationKind.TEAM,
            relation = "squad",
            mayVouch = listOf(OrganizationKind.TEAM, OrganizationKind.TEAM),
        )
        val put = bodies("pds.test", "com.atproto.repo.putRecord").single()
        assertEquals(alice.value, put.str("repo"))
        assertEquals(Nsid.ACTOR_VOUCH, put.str("collection"))
        assertEquals(team.value, put.str("rkey"), "keyed by the subject, so vouching again replaces it")
        val record = AtJson.decodeFromJsonElement(VouchRecord.serializer(), put.getValue("record"))
        assertEquals("Park City Composite", record.displayName)
        assertEquals(VouchRelation.MEMBER, record.relation, "an unknown relation is written as member")
        assertEquals(listOf(OrganizationKind.TEAM), record.mayVouch)

        vouches.revoke(team)
        val delete = bodies("pds.test", "com.atproto.repo.deleteRecord").single()
        assertEquals(alice.value, delete.str("repo"))
        assertEquals(team.value, delete.str("rkey"))
        assertTrue(calls.none { it.first == "host.test" && it.second.startsWith("com.atproto.repo.") })
    }

    @Test
    fun aClubVouchesAndRevokesAsTheClub() = runTest {
        val vouches = vouches()
        vouches.vouch(team, Handle("pcmtb.org"), "Park City Composite", OrganizationKind.TEAM, VouchRelation.TEAM, author = club)
        val put = bodies("host.test", "com.atproto.repo.putRecord").single()
        assertEquals(club.value, put.str("repo"), "written into the club's own repo")
        assertEquals(team.value, put.str("rkey"))
        assertNull(AtJson.decodeFromJsonElement(VouchRecord.serializer(), put.getValue("record")).mayVouch)

        vouches.revoke(team, author = club)
        assertEquals(club.value, bodies("host.test", "com.atproto.repo.deleteRecord").single().str("repo"))
        assertTrue(calls.none { it.first == "pds.test" && it.second.startsWith("com.atproto.repo.") }, "nothing in the athlete's repo")
    }

    @Test
    fun aHostThatRefusesTheScopeAsksForTheClubsSignIn() = runTest {
        provisionScope = AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_VOUCH_SCOPE}", "")
        val vouches = vouches()
        assertFailsWith<ClubVouchScopeMissingException> {
            vouches.vouch(team, Handle("pcmtb.org"), "Park City Composite", OrganizationKind.TEAM, VouchRelation.TEAM, author = club)
        }
        assertFailsWith<ClubVouchScopeMissingException> { vouches.revoke(team, author = club) }
    }

    @Test
    fun onlyAGrantForEveryWriteOfAVouchCounts() = runTest {
        val before = AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_VOUCH_SCOPE}", "")
        assertTrue(vouches(AppScopes.CLUB_SCOPE).canVouchAs(club))
        assertTrue(vouches(AppScopes.club(permissionSets = true)).canVouchAs(club))
        assertFalse(vouches(before).canVouchAs(club), "granted before the app asked for vouches")
        assertFalse(vouches("$before repo:${Nsid.ACTOR_VOUCH}?action=create").canVouchAs(club), "Verify again and Revoke need the rest")
        assertFalse(vouches().canVouchAs(Did("did:plc:other")), "no session as it here")
    }

    @Test
    fun aSubjectWhoseDidIsNoRecordKeyIsRefusedBeforeAnythingIsQueued() = runTest {
        val vouches = vouches()
        val unkeyable = Did("did:web:localhost%3A8081")
        assertFalse(vouches.canVouch(unkeyable))
        assertTrue(vouches.canVouch(team))
        assertFailsWith<IllegalArgumentException> {
            vouches.vouch(unkeyable, Handle("local.test"), "Local", OrganizationKind.TEAM, VouchRelation.TEAM)
        }
        assertFailsWith<IllegalArgumentException> {
            vouches.vouch(unkeyable, Handle("local.test"), "Local", OrganizationKind.TEAM, VouchRelation.TEAM, author = club)
        }
        assertTrue(calls.none { it.second.startsWith("com.atproto.repo.") }, "no put the PDS would refuse for good")
        assertTrue(test.db.outbox().pending(alice.value).isEmpty())
    }

    @Test
    fun readsNameTheClubOnlyWhenItIsntTheAccount() = runTest {
        val vouches = vouches()
        appViewAnswers[GetOwnVouches.NSID] = """{"vouches":[]}"""
        appViewAnswers[SearchVouchable.NSID] = """{"organizations":[]}"""
        vouches.own()
        vouches.own(alice)
        vouches.own(club)
        vouches.search(" pcc ", club)
        val queries = calls.filter { it.first == "appview.test" }.map { it.third }
        assertFalse(queries[0].contains("as="))
        assertFalse(queries[1].contains("as="), "the account itself is the default")
        assertTrue(queries[2].contains("as=${club.value.replace(":", "%3A")}"), queries[2])
        assertTrue(queries[3].contains("q=pcc"), queries[3])
    }
}
