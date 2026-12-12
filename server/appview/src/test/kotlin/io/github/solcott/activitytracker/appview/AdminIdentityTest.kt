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
import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.TrustedVerifiers
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.reindex.RepoReindexer
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.sync.BskyBlockBackfill
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.GrantRole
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * The outside verifiers and reserved names pages, and what the account and Stewards pages show of them (admin/account-tools, admin/segment-
 * tools): each operator action and its audit row, withheld accounts, suggested owners, paused verifications and the review's evidence.
 */
class AdminIdentityTest : AdminTestBase() {
    private val bluesky = "did:plc:bskyverifier"
    private val maya = "did:plc:maya"
    private val spesh = "did:plc:spesh"
    private val europe = "did:plc:speurope"
    private val county = "did:plc:slco"

    private val reindexed = mutableListOf<Pair<String, String>>()
    private val operations = IdentityOperations(db, { verifier, by -> reindexed += verifier.value to by.value }, clock)
    private val handles = mapOf("verifier.bsky.app" to bluesky)

    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" })
    private val unusedHttp = HttpClient(MockEngine { respond("unused", HttpStatusCode.NotFound) })

    private fun identitySite(): AdminSite =
        site(
            pages =
                listOf(
                    VerifiersPage(db, operations) { handle -> handles[handle]?.let(::Did) },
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

    private fun account(did: String, handle: String, name: String?) = runBlocking {
        db.tx {
            Actors.insert {
                it[Actors.did] = did
                it[Actors.handle] = handle
                it[displayName] = name
                it[indexedAt] = 0
            }
        }
    }

    private fun verification(rkey: String, subject: String, handle: String, name: String, verifier: String = bluesky) = runBlocking {
        db.tx {
            OutsideVerifications.insert {
                it[uri] = "at://$verifier/app.bsky.graph.verification/$rkey"
                it[verifierDid] = verifier
                it[subjectDid] = subject
                it[OutsideVerifications.handle] = handle
                it[displayName] = name
                it[createdAt] = 1_776_000_000_000
                it[indexedAt] = 0
            }
        }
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
    fun operatorsAddRenameReorderAndRemoveVerifiers() =
        adminTest({ identitySite() }) { http ->
            account(maya, "maya.bsky.social", "Maya Lindqvist")
            verification("3kmaya", maya, "maya.bsky.social", "Maya Lindqvist")
            val cookie = http.signIn("alice.test")!!
            assertEquals(
                HttpStatusCode.OK,
                http.act("/admin/verifiers/add", cookie, "account" to "@verifier.bsky.app", "name" to "Bluesky").status,
            )
            assertEquals(listOf(bluesky to alice), reindexed)
            val other = "did:plc:nytimes"
            assertEquals(HttpStatusCode.OK, http.act("/admin/verifiers/add", cookie, "account" to other, "name" to "NYT").status)
            // Adding one already trusted, an unknown handle, or with no name is refused.
            assertEquals(422, http.act("/admin/verifiers/add", cookie, "account" to bluesky, "name" to "Bluesky").status.value)
            assertEquals(422, http.act("/admin/verifiers/add", cookie, "account" to "nobody.test", "name" to "X").status.value)
            assertEquals(422, http.act("/admin/verifiers/add", cookie, "account" to other, "name" to " ").status.value)

            val page = http.html("/admin/verifiers", cookie)
            assertTrue("Bluesky" in page && bluesky in page && "by $alice" in page, page)
            val row = IdentityAdminQueries.verifiers(db).first()
            assertEquals(1 to 1, row.stored to row.counted)

            assertEquals(HttpStatusCode.OK, http.act("/admin/verifiers/rename", cookie, "target" to other, "name" to "The Times").status)
            assertEquals(HttpStatusCode.OK, http.act("/admin/verifiers/move", cookie, "target" to other, "direction" to "up").status)
            assertEquals(listOf("The Times", "Bluesky"), operations.verifiers().map { it.name })
            assertEquals(422, http.act("/admin/verifiers/move", cookie, "target" to other, "direction" to "up").status.value)
            assertEquals(HttpStatusCode.OK, http.act("/admin/verifiers/remove", cookie, "target" to bluesky).status)
            assertTrue(runBlocking { db.tx { OutsideVerifications.selectAll().empty() && TrustedVerifiers.selectAll().count() == 1L } })

            assertEquals(
                listOf(
                    "verifiers.add" to "ok",
                    "verifiers.add" to "ok",
                    "verifiers.add" to "refused: exists",
                    "verifiers.add" to "refused: not-found",
                    "verifiers.add" to "refused: invalid",
                    "verifiers.rename" to "ok",
                    "verifiers.move" to "ok",
                    "verifiers.move" to "refused: cannot-move",
                    "verifiers.remove" to "ok: 1 verifications",
                ),
                audits(),
            )
        }

    @Test
    fun aViewerSeesVerifiersButCannotChangeThem() =
        adminTest({ identitySite() }) { http ->
            runBlocking { operations.trustVerifier(Did(bluesky), "Bluesky", Did(alice)) }
            val cookie = http.signIn("bob.test")!!
            val page = http.html("/admin/verifiers", cookie)
            assertTrue("Bluesky" in page, page)
            assertFalse("Add a verifier" in page, page)
        }

    @Test
    @Suppress("LongMethod") // One flow: reserve, withhold, suggest, adopt.
    fun theReservationListsWithheldAccountsAndSuggestsVerifiedOnes() =
        adminTest({ identitySite() }) { http ->
            runBlocking { operations.trustVerifier(Did(bluesky), "Bluesky", Did(alice)) }
            account(spesh, "spesh-riders.bsky.social", "Specialized")
            account(europe, "specialized-europe.com", "Specialized")
            account("did:plc:owner", "specialized.com", "Specialized")
            verification("3keu", europe, "specialized-europe.com", "Specialized")
            val cookie = http.signIn("alice.test")!!
            val reserved =
                http.act(
                    "/admin/names/reserve",
                    cookie,
                    "name" to "Specialized",
                    "variants" to "Specialized Bicycles\nS-Works",
                    "owners" to "specialized.com",
                    "notes" to "The bike brand",
                )
            assertEquals(HttpStatusCode.OK, reserved.status)
            val id = operations.reservations().single().id
            val page = http.html("/admin/names/$id", cookie)
            assertTrue("spesh-riders.bsky.social" in page, page)
            assertTrue("Specialized Bicycles" in page && "S-Works" in page, page)
            // Europe is withheld too, and suggested: Bluesky verified it under the name.
            assertTrue("Add as owner" in page, page)
            assertEquals(listOf(europe), IdentityAdminQueries.suggestedOwners(db, operations.reservations().single()).map { it.did })
            assertEquals(
                setOf(spesh, europe),
                IdentityAdminQueries.withheld(db, operations.reservations().single()).map { it.did }.toSet(),
            )

            assertEquals(HttpStatusCode.OK, http.act("/admin/names/owner/add", cookie, "target" to "$id", "owner" to europe).status)
            val after = operations.reservations().single()
            assertTrue(europe in after.ownerDids)
            assertEquals(emptyList(), IdentityAdminQueries.suggestedOwners(db, after))
            assertEquals(listOf(spesh), IdentityAdminQueries.withheld(db, after).map { it.did })

            assertEquals(422, http.act("/admin/names/owner/add", cookie, "target" to "$id", "owner" to "not a domain").status.value)
            assertEquals(HttpStatusCode.OK, http.act("/admin/names/owner/remove", cookie, "target" to "$id", "owner" to europe).status)
            assertEquals(HttpStatusCode.OK, http.act("/admin/names/variant/add", cookie, "target" to "$id", "variant" to "Spesh").status)
            assertEquals(
                HttpStatusCode.OK,
                http.act("/admin/names/variant/remove", cookie, "target" to "$id", "variant" to "S-Works").status,
            )
            assertEquals(
                listOf("Specialized Bicycles", "Spesh"),
                operations.reservations().single().variants.sorted(),
            )
            assertEquals(
                HttpStatusCode.OK,
                http.act("/admin/names/edit", cookie, "target" to "$id", "name" to "Specialized", "notes" to "").status,
            )
            assertEquals(null, operations.reservations().single().notes)
            assertEquals(HttpStatusCode.OK, http.act("/admin/names/remove", cookie, "target" to "$id").status)
            assertEquals(emptyList(), operations.reservations())
            assertEquals(422, http.act("/admin/names/remove", cookie, "target" to "$id").status.value)
            assertEquals(
                listOf(
                    "names.reserve",
                    "names.addOwner",
                    "names.addOwner",
                    "names.removeOwner",
                    "names.addVariant",
                    "names.removeVariant",
                    "names.edit",
                    "names.remove",
                    "names.remove",
                ),
                audits().map { it.first },
            )
            assertEquals("refused: invalid", audits()[2].second)
        }

    @Test
    fun theReservationFormOpensFilledIn() =
        adminTest({ identitySite() }) { http ->
            val cookie = http.signIn("alice.test")!!
            val page = http.html(ReservedNamesPage.reserveHref("Salt Lake County", "slco.gov"), cookie)
            assertTrue("value=\"Salt Lake County\"" in page, page)
            assertTrue(">slco.gov</textarea>" in page, page)
        }

    @Test
    fun theAccountPageShowsPausedVerificationsAndWithheldNames() =
        adminTest({ identitySite() }) { http ->
            runBlocking { operations.trustVerifier(Did(bluesky), "Bluesky", Did(alice)) }
            account(maya, "maya.bsky.social", "Maya Berg")
            verification("3kmaya", maya, "maya.bsky.social", "Maya Lindqvist")
            account(spesh, "spesh-riders.bsky.social", "Specialized")
            runBlocking {
                operations.reserve("Specialized", emptyList(), listOf(ReservationOwner.parse("specialized.com")!!), null, Did(alice))
            }
            val cookie = http.signIn("alice.test")!!
            val mayaPage = http.html("/admin/accounts/$maya", cookie)
            assertTrue("paused" in mayaPage && "Maya Lindqvist (@maya.bsky.social)" in mayaPage, mayaPage)
            val speshPage = http.html("/admin/accounts/$spesh", cookie)
            assertTrue("withheld by &quot;Specialized&quot;" in speshPage || "withheld by \"Specialized\"" in speshPage, speshPage)
        }

    @Test
    fun theStewardsReviewShowsVerificationEvidenceAndReserveThisName() =
        adminTest({ identitySite() }) { http ->
            runBlocking { operations.trustVerifier(Did(bluesky), "Bluesky", Did(alice)) }
            account(county, "slco.gov", "Salt Lake County")
            verification("3kslco", county, "slco.gov", "Salt Lake County")
            runBlocking {
                db.tx {
                    Clubs.insert {
                        it[did] = county
                        it[handle] = "slco.gov"
                        it[kind] = "landManager"
                        it[createdAt] = 0
                        it[updatedAt] = 0
                    }
                    StewardshipApplications.insert {
                        it[clubDid] = county
                        it[about] = "The county"
                        it[relationship] = "We are the county"
                        it[contact] = "parks@slco.gov"
                        it[subjects] = "[]"
                        it[role] = GrantRole.STEWARD
                        it[createdAt] = 0
                        it[indexedAt] = 1
                    }
                }
            }
            val cookie = http.signIn("alice.test")!!
            val page = http.html("/admin/stewards/club?did=$county", cookie)
            assertTrue("Verified by Bluesky" in page, page)
            assertTrue("/admin/names?name=Salt%20Lake%20County&amp;owner=slco.gov" in page || "name=Salt+Lake+County" in page, page)
        }
}
