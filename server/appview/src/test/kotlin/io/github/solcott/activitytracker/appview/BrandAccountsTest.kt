package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.organizationViewsOf
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.RepoReindexes
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.BrandDecisionResult
import io.github.solcott.activitytracker.appview.segments.BrandReviewDecisions
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Brand accounts (clubs/organization-accounts): an account declaring the kind brand shows as one only while an operator's approval counts
 * for the domain it verifies now; its review status goes to itself alone; it has no class; and it gains no placement.
 */
class BrandAccountsTest : IdentityFixture() {
    private val specialized = carol
    private val brands = BrandReviewDecisions(db, ClubDomains.ANY, operations, clock)

    /** [did]'s `actor.organization` of [kind], naming [club]; null deletes it. */
    private fun declare(did: String = specialized, kind: String? = OrganizationKind.BRAND, club: String? = null) =
        commit(
            did,
            Nsid.ACTOR_ORGANIZATION,
            "self",
            kind?.let {
                """{"${'$'}type":"${Nsid.ACTOR_ORGANIZATION}","kind":"$it",${club?.let { c -> """"club":"$c",""" }.orEmpty()}""" +
                    """"about":"Bikes since 1974","createdAt":"2026-11-01T00:00:00Z"}"""
            },
        )

    private fun approve(handle: String = "specialized.com", reserve: Boolean = false) = runBlocking {
        assertIs<BrandDecisionResult.Done>(brands.approve(specialized, handle, reserve, operatorDid))
    }

    /** The organization view other views name [did] by, or null when it has none. */
    private fun listed(did: String = specialized) = runBlocking {
        db.tx {
            organizationViewsOf(listOf(did), ClubDomains.ANY, AvatarUrls("https://appview.test"), ClubImageUrls("https://appview.test"))[
                did]
        }
    }

    private suspend fun HttpClient.search(q: String): List<String> {
        val response = query(SearchActors.method.nsid, "q=$q", alice)
        return decode(response.bodyAsText(), SearchActors.Output.serializer()).actors.map { it.did.value }
    }

    @Test
    fun theIndexerKeepsBrandAndDropsItsClub() {
        athlete(specialized, "specialized.com", "Specialized")
        declare(club = "did:plc:someclub")
        val row = transactionRow()
        assertEquals(OrganizationKind.BRAND to null, row)
        declare(kind = "chainOfShops")
        assertEquals(
            OrganizationKind.TRAIL_ORGANIZATION to null,
            transactionRow(),
            "another unknown kind still reads as a trail organization",
        )
    }

    private fun transactionRow() = runBlocking {
        db.tx { Organizations.selectAll().single().let { it[Organizations.kind] to it[Organizations.clubDid] } }
    }

    private fun vouchBackfills(did: String = specialized) = runBlocking {
        db.tx { RepoReindexes.selectAll().where { RepoReindexes.did eq did }.map { it[RepoReindexes.collections] } }
    }

    @Test
    fun aBrandsVouchesAreReadAgainOnlyOnceItCounts() {
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        assertEquals(emptyList(), vouchBackfills(), "a brand waiting for review is no organization yet")
        approve()
        assertEquals(listOf(Nsid.ACTOR_VOUCH), vouchBackfills())
    }

    @Test
    fun aBrandDeclaringAnotherKindHasItsVouchesReadAgain() {
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        declare(kind = OrganizationKind.TRAIL_ORGANIZATION)
        assertEquals(listOf(Nsid.ACTOR_VOUCH), vouchBackfills())
    }

    @Test
    fun aBrandWaitingForReviewIsAnOrdinaryAccountToOthers() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        assertNull(client.profileOf(specialized).organization, "no organization side to another viewer")
        assertNull(listed(), "no organization view in lists")
        val own = assertNotNull(client.profileOf(specialized, viewer = specialized).organization)
        assertEquals(OrganizationKind.BRAND to BrandReview.WAITING_FOR_REVIEW, own.kind to own.brandReview)
        assertNull(own.domain, "it sees itself as others do")
    }

    @Test
    fun anApprovedBrandShowsAsOneWithItsDomainAndNoClass() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        approve()
        val shown = assertNotNull(client.profileOf(specialized).organization)
        assertEquals(OrganizationKind.BRAND, shown.kind)
        assertEquals("specialized.com", shown.domain?.value)
        assertNull(shown.brandReview, "the status goes to the brand alone")
        assertNull(shown.grant)
        assertNull(shown.club)
        assertEquals(OrganizationKind.BRAND, listed()?.kind)
        assertEquals(BrandReview.APPROVED, client.profileOf(specialized, viewer = specialized).organization?.brandReview)
    }

    @Test
    fun aBrandOnARegistryDomainHasNoClass() = testApplication {
        start()
        athlete(specialized, "bikes.gov", "Federal Bikes")
        declare()
        approve("bikes.gov")
        val shown = assertNotNull(client.profileOf(specialized).organization)
        assertEquals("bikes.gov", shown.domain?.value)
        assertNull(shown.organizationClass, "no suffix gives a brand a class")
        assertNull(listed()?.organizationClass)
    }

    @Test
    fun aLapsedDomainHidesTheBrandUntilItVerifiesAgain() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        approve()
        setHandle(specialized, Handle.INVALID.value)
        assertNull(client.profileOf(specialized).organization)
        assertEquals(BrandReview.WAITING_FOR_DOMAIN, client.profileOf(specialized, viewer = specialized).organization?.brandReview)
        setHandle(specialized, "specialized.com")
        assertNotNull(client.profileOf(specialized).organization, "back with no new review")
    }

    @Test
    fun aNewDomainNeedsANewReview() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        approve()
        setHandle(specialized, "specialized.bike")
        assertNull(client.profileOf(specialized).organization)
        assertEquals(BrandReview.WAITING_FOR_REVIEW, client.profileOf(specialized, viewer = specialized).organization?.brandReview)
        assertEquals(listOf(specialized), brands.waiting().map { it.did })
    }

    @Test
    fun aDeclinedOrRevokedBrandIsOrdinaryAndSeesDeclined() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        declare()
        approve()
        brands.revoke(specialized, "specialized.com", operatorDid)
        assertNull(client.profileOf(specialized).organization)
        assertEquals(BrandReview.DECLINED, client.profileOf(specialized, viewer = specialized).organization?.brandReview)
        brands.decline(specialized, "specialized.com", operatorDid)
        assertEquals(BrandReview.DECLINED, client.profileOf(specialized, viewer = specialized).organization?.brandReview)
    }

    @Test
    fun approvingReservesTheNameSoAnotherAccountShowsByItsHandle() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        athlete(bob, "spesh.test", "Specialized")
        declare()
        approve(reserve = true)
        assertEquals("Specialized", client.profileOf(specialized).displayName)
        assertNull(client.profileOf(bob).displayName, "the name is withheld from the other account")
    }

    @Test
    fun beingABrandGivesNoPlacementInSearch() = testApplication {
        start()
        athlete(specialized, "specialized.com", "Specialized")
        athlete(bob, "spectrum.test", "Spectrum Runners")
        athlete("did:plc:dave", "specter.test", "Specter")
        val before = client.search("spec")
        declare()
        approve()
        assertEquals(before, client.search("spec"), "a brand ranks as any account would")
    }
}
