package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.admin.StewardsPage
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AdminActions
import io.github.solcott.activitytracker.appview.db.BrandReviews
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.BrandDecision
import io.github.solcott.activitytracker.appview.segments.BrandDecisionResult
import io.github.solcott.activitytracker.appview.segments.BrandReviewDecisions
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.ktor.client.HttpClient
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** The Stewards page's Brands section (admin/segment-tools "Operators review brands", "Approving a brand reserves its name"). */
class AdminBrandsTest : AdminTestBase() {
    private val specialized = "did:plc:specialized"
    private val spesh = "did:plc:speshbikes"
    private val domains = ClubDomains(setOf(".bsky.test"))
    private val identity = IdentityOperations(db, clock = clock)
    private val brands = BrandReviewDecisions(db, domains, identity, clock)

    private fun brandsSite() =
        site(
            pages =
                listOf(
                    StewardsPage(
                        StewardshipDecisions(db, domains, clock),
                        BoundaryCandidateStore(db, Did("did:plc:importer"), clock),
                        brands = brands,
                    ),
                ),
        )

    /** [did] declares itself a brand named [name], its handle verified as [handle]. */
    private fun brand(did: String = specialized, handle: String = "specialized.com", name: String = "Specialized") = runBlocking {
        db.tx {
            Actors.insert {
                it[Actors.did] = did
                it[Actors.handle] = handle
                it[displayName] = name
                it[indexedAt] = 0
            }
            Organizations.insert {
                it[Organizations.did] = did
                it[kind] = OrganizationKind.BRAND
                it[about] = "Bikes since 1974"
                it[createdAt] = 0
                it[indexedAt] = 0
            }
        }
    }

    private fun setHandle(did: String, handle: String) = runBlocking {
        db.tx { Actors.update({ Actors.did eq did }) { it[Actors.handle] = handle } }
    }

    private fun review(did: String = specialized) = runBlocking {
        db.tx {
            BrandReviews.selectAll()
                .where { BrandReviews.did eq did }
                .singleOrNull()
                ?.let {
                    Triple(it[BrandReviews.domain], it[BrandReviews.decision], it[BrandReviews.decidedBy])
                }
        }
    }

    private fun audits() = runBlocking {
        db.tx { AdminActions.selectAll().orderBy(AdminActions.id).map { it[AdminActions.action] to it[AdminActions.outcome] } }
    }

    private suspend fun HttpClient.act(path: String, cookie: String, vararg fields: Pair<String, String>): HttpResponse {
        val csrf = csrfOf(get("/admin/stewards") { session(cookie) }.bodyAsText())
        return submitForm(path, Parameters.build { fields.forEach { (k, v) -> append(k, v) } }) {
            session(cookie)
            header(AdminSite.CSRF_HEADER, csrf)
        }
    }

    private suspend fun HttpClient.page(cookie: String) = get("/admin/stewards") { session(cookie) }.bodyAsText()

    @Test
    fun aWaitingBrandIsListedWithItsEvidence() =
        adminTest({ brandsSite() }) { http ->
            brand()
            brand("did:plc:hosted", "hosted.bsky.test", "Hosted")
            val cookie = http.signIn("alice.test")!!
            val page = http.page(cookie)
            assertTrue("specialized.com" in page && "Specialized" in page && "Bikes since 1974" in page, page)
            assertTrue("✓ specialized.com" in page, "its domain verifies")
            assertTrue("/admin/stewards/brand-approve" in page)
            assertFalse("hosted.bsky.test" in page, "a host's handle is no domain of its own, so it never reaches the queue")
        }

    @Test
    fun approvingReservesItsNameAndIsAudited() =
        adminTest({ brandsSite() }) { http ->
            brand()
            val cookie = http.signIn("alice.test")!!
            val approved =
                http.act(
                    "/admin/stewards/brand-approve",
                    cookie,
                    "target" to specialized,
                    "seenHandle" to "specialized.com",
                    "reserve" to "yes",
                )
            assertEquals(HttpStatusCode.OK, approved.status, approved.bodyAsText())
            assertEquals(Triple("specialized.com", BrandDecision.APPROVED, alice), review())
            val reservation = identity.reservations().single()
            assertEquals("Specialized", reservation.name)
            assertEquals(setOf(specialized), reservation.ownerDids)
            assertEquals(setOf("specialized.com"), reservation.ownerDomains)
            assertEquals(listOf("brands.approve" to "ok"), audits().filter { it.first.startsWith("brands.") })
            assertFalse("/admin/stewards/brand-approve" in http.page(cookie), "decided for its domain")
            assertTrue("/admin/stewards/brand-revoke" in http.page(cookie), "listed under Decided brands")
        }

    @Test
    fun approvingWithoutReservingReservesNothing(): Unit = runBlocking {
        brand()
        brands.approve(specialized, "specialized.com", reserve = false, by = Did(alice))
        assertEquals(BrandDecision.APPROVED, review()?.second)
        assertEquals(emptyList(), identity.reservations())
        // A brand that already owns a reservation of its name isn't given another.
        identity.reserve("Specialized", emptyList(), listOfNotNull(ReservationOwner.parse(specialized)), null, Did(alice))
        brands.approve(specialized, "specialized.com", reserve = true, by = Did(alice))
        assertEquals(1, identity.reservations().size)
    }

    @Test
    fun approveIsRefusedForADomainThatDoesntVerifyOrANameReservedForAnother() =
        adminTest({ brandsSite() }) { http ->
            brand(handle = Handle.INVALID.value)
            brand(spesh, "spesh-bikes.com", "Specialized")
            identity.reserve("Specialized", emptyList(), listOfNotNull(ReservationOwner.parse(specialized)), null, Did(alice))
            val cookie = http.signIn("alice.test")!!
            val page = http.page(cookie)
            assertTrue("domain doesn't verify" in page, page)
            assertTrue("reserved for another account" in page, page)
            val notVerifying =
                http.act("/admin/stewards/brand-approve", cookie, "target" to specialized, "seenHandle" to Handle.INVALID.value)
            assertEquals(HttpStatusCode.UnprocessableEntity, notVerifying.status)
            val reserved = http.act("/admin/stewards/brand-approve", cookie, "target" to spesh, "seenHandle" to "spesh-bikes.com")
            assertEquals(HttpStatusCode.UnprocessableEntity, reserved.status)
            assertNull(review(spesh))
            assertEquals(
                listOf("brands.approve" to "refused: not-verifying", "brands.approve" to "refused: name-reserved"),
                audits().filter { it.first.startsWith("brands.") },
            )
        }

    @Test
    fun declineAndRevokeLeaveTheReservationAsItIs() =
        adminTest({ brandsSite() }) { http ->
            brand()
            val cookie = http.signIn("alice.test")!!
            http.act(
                "/admin/stewards/brand-approve",
                cookie,
                "target" to specialized,
                "seenHandle" to "specialized.com",
                "reserve" to "yes",
            )
            val revoked = http.act("/admin/stewards/brand-revoke", cookie, "target" to specialized, "seenHandle" to "specialized.com")
            assertEquals(HttpStatusCode.OK, revoked.status)
            assertEquals(Triple("specialized.com", BrandDecision.DECLINED, alice), review())
            assertEquals(1, identity.reservations().size, "the operator edits the reservation on the Reserved names page")
            brand(spesh, "spesh-bikes.com", "Spesh")
            val declined = http.act("/admin/stewards/brand-decline", cookie, "target" to spesh, "seenHandle" to "spesh-bikes.com")
            assertEquals(HttpStatusCode.OK, declined.status)
            assertEquals(BrandDecision.DECLINED, review(spesh)?.second)
            assertEquals(
                listOf("brands.approve" to "ok", "brands.revoke" to "ok", "brands.decline" to "ok"),
                audits().filter { it.first.startsWith("brands.") },
            )
        }

    @Test
    fun aStalePageIsRefusedAndANewDomainReturnsToTheQueue(): Unit = runBlocking {
        brand()
        assertEquals(
            "stale",
            (brands.approve(specialized, "old.com", reserve = false, by = Did(alice)) as BrandDecisionResult.Refused).reason,
        )
        brands.approve(specialized, "specialized.com", reserve = false, by = Did(alice))
        assertEquals(emptyList(), brands.waiting().map { it.did })
        setHandle(specialized, "specialized.bike")
        assertEquals(listOf(specialized), brands.waiting().map { it.did }, "a new domain is undecided")
        assertEquals("stale", (brands.revoke(specialized, "specialized.com", Did(alice)) as BrandDecisionResult.Refused).reason)
    }
}
