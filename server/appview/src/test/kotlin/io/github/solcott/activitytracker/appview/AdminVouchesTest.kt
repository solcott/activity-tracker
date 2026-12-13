package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AccountsPage
import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.admin.IdentityAdminQueries
import io.github.solcott.activitytracker.appview.admin.ReservedNamesPage
import io.github.solcott.activitytracker.appview.admin.StewardsPage
import io.github.solcott.activitytracker.appview.admin.VerifiersPage
import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AdminActions
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.VouchMayVouch
import io.github.solcott.activitytracker.appview.db.Vouches
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.reindex.RepoReindexer
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.sync.BskyBlockBackfill
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Delegated verification on the admin site (admin/account-tools, clubs/delegated-verification): a trust's scope set as audited actions, the
 * unverified-domain warning, a verifier's page with its vouches and delegates, and vouches on the account, Stewards and Reserved names
 * pages.
 */
class AdminVouchesTest : AdminTestBase() {
    private val nica = "did:plc:nica"
    private val league = "did:plc:utahleague"
    private val team = "did:plc:pcc"

    private val operations = IdentityOperations(db, clock = clock)
    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" })
    private val unusedHttp = HttpClient(MockEngine { respond("unused", HttpStatusCode.NotFound) })

    private val utah = """{"type":"Polygon","coordinates":[[[-114.05,37.0],[-109.04,37.0],[-109.04,42.0],[-114.05,42.0],[-114.05,37.0]]]}"""

    private fun vouchSite(): AdminSite =
        site(
            pages =
                listOf(
                    VerifiersPage(db, operations, BoundaryCandidateStore(db, null, clock)) { null },
                    ReservedNamesPage(db, operations),
                    AccountsPage(
                        db,
                        indexer,
                        BskyBlockBackfill(db, indexer, unusedHttp, PdsLookup { null }),
                        RepoReindexer(db, indexer, unusedHttp, { error("not resolved") }, null),
                        null,
                    ),
                    StewardsPage(StewardshipDecisions(db, ClubDomains.ANY, clock), BoundaryCandidateStore(db, null, clock)) {
                        IdentityAdminQueries.organization(db, it)
                    },
                ),
        )

    /** An organization account of [kind] named [name] at [handle]. */
    private fun org(did: String, handle: String, name: String, kind: String) = runBlocking {
        db.tx {
            Actors.insert {
                it[Actors.did] = did
                it[Actors.handle] = handle
                it[displayName] = name
                it[indexedAt] = 0
            }
            Organizations.insert {
                it[Organizations.did] = did
                it[Organizations.kind] = kind
                it[createdAt] = 0
                it[indexedAt] = 0
            }
        }
    }

    @Suppress("LongParameterList")
    private fun vouch(author: String, subject: String, handle: String, name: String, kind: String, mayVouch: List<String> = emptyList()) =
        runBlocking {
            db.tx {
                Vouches.insert {
                    it[authorDid] = author
                    it[subjectDid] = subject
                    it[Vouches.handle] = handle
                    it[displayName] = name
                    it[Vouches.kind] = kind
                    it[relation] = VouchRelation.MEMBER
                    it[createdAt] = 1_776_000_000_000
                    it[indexedAt] = 0
                }
                mayVouch.forEach { k ->
                    VouchMayVouch.insert {
                        it[authorDid] = author
                        it[subjectDid] = subject
                        it[VouchMayVouch.kind] = k
                    }
                }
            }
        }

    /** NICA trusted for leagues and teams with one level, the league vouched for by NICA, the team by the league. */
    private fun chain() {
        org(nica, "nica.org", "NICA", OrganizationKind.LEAGUE)
        org(league, "utahmtb.org", "Utah League", OrganizationKind.LEAGUE)
        org(team, "pcmtb.org", "Park City Composite", OrganizationKind.TEAM)
        runBlocking {
            operations.trustVerifier(Did(nica), "NICA", Did(alice))
            operations.setVouchTrust(Did(nica), setOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM), depth = 1)
        }
        vouch(nica, league, "utahmtb.org", "Utah League", OrganizationKind.LEAGUE, mayVouch = listOf(OrganizationKind.TEAM))
        vouch(league, team, "pcmtb.org", "Park City Composite", OrganizationKind.TEAM)
    }

    private fun audits() = runBlocking {
        db.tx { AdminActions.selectAll().orderBy(AdminActions.id).map { it[AdminActions.action] to it[AdminActions.outcome] } }
    }

    private suspend fun HttpClient.act(path: String, cookie: String, vararg fields: Pair<String, String>): HttpResponse {
        val csrf = csrfOf(get("/admin/verifiers") { session(cookie) }.bodyAsText())
        return submitForm(path, Parameters.build { fields.forEach { (k, v) -> append(k, v) } }) {
            session(cookie)
            header(AdminSite.CSRF_HEADER, csrf)
        }
    }

    private suspend fun HttpClient.html(path: String, cookie: String) = get(path) { session(cookie) }.bodyAsText()

    @Test
    fun operatorsSetWhatATrustCountsEachAudited() =
        adminTest({ vouchSite() }) { http ->
            org(nica, "nica.org", "NICA", OrganizationKind.LEAGUE)
            runBlocking { operations.trustVerifier(Did(nica), "NICA", Did(alice)) }
            val cookie = http.signIn("alice.test")!!
            val scope =
                http.act(
                    "/admin/verifiers/vouch-scope",
                    cookie,
                    "target" to nica,
                    "kind.league" to "yes",
                    "kind.team" to "yes",
                    "delegate" to "yes",
                    "boundary" to utah,
                    "regionName" to "Utah",
                )
            assertEquals(HttpStatusCode.OK, scope.status, scope.bodyAsText())
            val trust = runBlocking { operations.verifiers().single() }
            assertEquals(listOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM), trust.vouchKinds)
            assertEquals(1, trust.vouchDepth)
            assertEquals("Utah", trust.regionName)
            // Saved again with no region given, it keeps its region.
            http.act("/admin/verifiers/vouch-scope", cookie, "target" to nica, "kind.team" to "yes")
            assertEquals("Utah", runBlocking { operations.verifiers().single().regionName })
            assertEquals(0, runBlocking { operations.verifiers().single().vouchDepth })
            assertEquals(
                422,
                http.act("/admin/verifiers/vouch-scope", cookie, "target" to nica).status.value,
                "no kind ticked is refused",
            )
            assertEquals(HttpStatusCode.OK, http.act("/admin/verifiers/counts-outside", cookie, "target" to nica).status)
            assertEquals(false, runBlocking { operations.verifiers().single().countsOutside })
            assertEquals(HttpStatusCode.OK, http.act("/admin/verifiers/vouches-off", cookie, "target" to nica).status)
            assertNull(runBlocking { operations.verifiers().single().vouchKinds })
            val actions = audits().map { it.first }
            assertTrue(
                actions.containsAll(listOf("verifiers.vouchScope", "verifiers.countsOutside", "verifiers.vouchesOff")),
                actions.toString(),
            )
            assertTrue(audits().any { it.first == "verifiers.vouchScope" && it.second.startsWith("refused") })
        }

    @Test
    fun aVerifierWhoseVouchesCantCountIsWarned() =
        adminTest({ vouchSite() }) { http ->
            chain()
            val cookie = http.signIn("alice.test")!!
            assertTrue("count for nothing" !in http.html("/admin/verifiers", cookie))
            runBlocking { db.tx { Actors.update({ Actors.did eq nica }) { it[handle] = Handle.INVALID.value } } }
            val page = http.html("/admin/verifiers", cookie)
            assertTrue("Its handle isn&#39;t a domain of its own" in page || "Its handle isn't a domain of its own" in page, page)
        }

    @Test
    fun aVerifiersPageListsItsVouchesAndDelegatesWithStatuses() =
        adminTest({ vouchSite() }) { http ->
            chain()
            val cookie = http.signIn("alice.test")!!
            val page = http.html("/admin/verifiers/one?did=$nica", cookie)
            assertTrue("Utah League (@utahmtb.org)" in page, page)
            assertTrue("Park City Composite (@pcmtb.org)" in page, "its delegate's vouch is listed")
            assertTrue("counted" in page)
            assertTrue("one level" in page)
        }

    @Test
    fun theAccountPageShowsVouchesAboutItAndByIt() =
        adminTest({ vouchSite() }) { http ->
            chain()
            val cookie = http.signIn("alice.test")!!
            val page = http.html("/admin/accounts/$league", cookie)
            assertTrue("Vouches about it" in page && "@nica.org" in page, page)
            assertTrue("Vouches it wrote" in page && "Park City Composite (@pcmtb.org)" in page, page)
        }

    @Test
    fun aVerifierOwnerOwnsThroughItsVouchesOnTheReservedNamesPage() =
        adminTest({ vouchSite() }) { http ->
            chain()
            val cookie = http.signIn("alice.test")!!
            val csrf = csrfOf(http.html("/admin/names", cookie))
            val reserved =
                http.submitForm(
                    "/admin/names/reserve",
                    Parameters.build {
                        append("name", "Park City Composite")
                        append("owners", "verifier:$nica")
                    },
                ) {
                    session(cookie)
                    header(AdminSite.CSRF_HEADER, csrf)
                }
            assertEquals(HttpStatusCode.OK, reserved.status, reserved.bodyAsText())
            val id = runBlocking { operations.reservations().single().id }
            val page = http.html("/admin/names/$id", cookie)
            assertTrue("$nica (verifier)" in page, page)
            assertTrue("NICA&#39;s vouch" in page || "NICA's vouch" in page, "the team owns it through the league's vouch under NICA")
        }

    @Test
    fun theStewardsReviewShowsCountedVouchesAsEvidence() =
        adminTest({ vouchSite() }) { http ->
            chain()
            runBlocking {
                db.tx {
                    Clubs.insert {
                        it[did] = league
                        it[handle] = "utahmtb.org"
                        it[kind] = "league"
                        it[createdAt] = 0
                        it[updatedAt] = 0
                    }
                    StewardshipApplications.insert {
                        it[clubDid] = league
                        it[about] = "The league"
                        it[relationship] = "Trail work days"
                        it[contact] = "trails@utahmtb.org"
                        it[subjects] = "[]"
                        it[role] = GrantRole.STEWARD
                        it[createdAt] = 0
                        it[indexedAt] = 1
                    }
                }
            }
            val cookie = http.signIn("alice.test")!!
            val page = http.html("/admin/stewards/club?did=$league", cookie)
            assertTrue("Verified by NICA" in page && "(vouch as member)" in page, page)
        }
}
