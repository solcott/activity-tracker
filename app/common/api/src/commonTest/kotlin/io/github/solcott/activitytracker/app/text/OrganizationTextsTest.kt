package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationGrant
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationProfile
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What organizations' badges, kinds, grants and links say (clubs/organization-accounts). */
class OrganizationTextsTest {
    private val county =
        OrganizationView(
            Did("did:plc:slco"),
            handle = Handle("slco.gov"),
            kind = OrganizationKind.LAND_MANAGER,
            displayName = "Salt Lake County",
        )

    @Test
    fun aBadgeAddsItsClassOnlyForAKnownOne() {
        assertEquals(
            AppText.dotted(AppText.written("slco.gov"), AppText.named("org_class_government")),
            DomainText.badge("slco.gov", OrganizationClass.GOVERNMENT),
        )
        assertEquals(
            AppText.named("domain_badge_description_class", AppText.written("slco.gov"), AppText.named("org_class_government")),
            DomainText.description("slco.gov", OrganizationClass.GOVERNMENT),
        )
        assertEquals(AppText.written("draper.ut.us"), DomainText.badge("draper.ut.us", null))
        assertEquals(AppText.written("draper.ut.us"), DomainText.badge("draper.ut.us", "tribal"))
    }

    @Test
    fun anUnknownKindReadsAsATrailOrganization() {
        assertEquals(AppText.named("org_kind_land_manager"), OrganizationTexts.kind(OrganizationKind.LAND_MANAGER))
        assertEquals(AppText.named("org_kind_trail_organization"), OrganizationTexts.kind(OrganizationKind.TRAIL_ORGANIZATION))
        assertEquals(AppText.named("org_kind_brand"), OrganizationTexts.kind(OrganizationKind.BRAND))
        assertEquals(AppText.named("org_kind_race_organizer"), OrganizationTexts.kind(OrganizationKind.RACE_ORGANIZER))
        assertEquals(
            AppText.named("org_races_in", AppText.written("Wasatch Racing")),
            OrganizationTexts.clubLine(OrganizationKind.RACE_ORGANIZER, "Wasatch Racing"),
        )
        assertEquals(OrganizationTexts.postsThrough("SLCo Parks"), OrganizationTexts.clubLine(OrganizationKind.LAND_MANAGER, "SLCo Parks"))
        assertEquals(AppText.named("org_kind_trail_organization"), OrganizationTexts.kind("chainOfShops"))
    }

    @Test
    fun aBrandShowsAsOneOnlyOnceApproved() {
        val brand = OrganizationProfile(OrganizationKind.BRAND, domain = Handle("trek.test"))
        assertTrue(OrganizationTexts.isShownAsBrand(brand))
        assertTrue(OrganizationTexts.isShownAsBrand(brand.copy(brandReview = BrandReview.APPROVED)))
        for (review in listOf(BrandReview.WAITING_FOR_DOMAIN, BrandReview.WAITING_FOR_REVIEW, BrandReview.DECLINED)) {
            val own = brand.copy(brandReview = review)
            assertFalse(OrganizationTexts.isShownAsBrand(own))
            assertNull(OrganizationTexts.asOthersSeeIt(own))
        }
        assertEquals(brand, OrganizationTexts.asOthersSeeIt(brand))
        val land = OrganizationProfile(OrganizationKind.LAND_MANAGER)
        assertFalse(OrganizationTexts.isShownAsBrand(land))
        assertEquals(land, OrganizationTexts.asOthersSeeIt(land))
        assertNull(OrganizationTexts.asOthersSeeIt(null))
    }

    @Test
    fun aBrandsNoticeSaysWhereItsReviewStands() {
        assertEquals(AppText.named("org_brand_waiting_domain_title"), OrganizationTexts.brandNotice(BrandReview.WAITING_FOR_DOMAIN)?.title)
        assertEquals(AppText.named("org_brand_waiting_review_body"), OrganizationTexts.brandNotice(BrandReview.WAITING_FOR_REVIEW)?.body)
        assertEquals(AppText.named("org_brand_declined_title"), OrganizationTexts.brandNotice(BrandReview.DECLINED)?.title)
        assertNull(OrganizationTexts.brandNotice(BrandReview.APPROVED))
        assertNull(OrganizationTexts.brandNotice(null))
        assertNull(OrganizationTexts.brandNotice("onHold"))
    }

    @Test
    fun aLinkedClubIsStaffOfTheOrganizationByNameElseHandle() {
        assertEquals(AppText.named("org_staff_of", AppText.written("Salt Lake County")), OrganizationTexts.staffOf(county))
        assertEquals(AppText.named("org_staff_of", AppText.written("slco.gov")), OrganizationTexts.staffOf(county.copy(displayName = null)))
    }

    @Test
    fun aGrantNamesItsJurisdictionAndTrailCount() {
        val manager = OrganizationGrant(GrantRole.LAND_MANAGER, trailCount = 212, boundaryName = "Salt Lake County")
        assertEquals(
            AppText.dotted(
                AppText.named("org_land_manager_for", AppText.written("Salt Lake County")),
                AppText.count("steward_trails_count", 212),
            ),
            OrganizationTexts.grant(manager, "Salt Lake County Parks"),
        )
        assertEquals(
            AppText.dotted(
                AppText.named("org_land_manager_for", AppText.written("Salt Lake County Parks")),
                AppText.count("steward_trails_count", 212),
            ),
            OrganizationTexts.grant(manager.copy(boundaryName = null), "Salt Lake County Parks"),
        )
        assertEquals(
            AppText.dotted(AppText.named("org_trail_steward"), AppText.count("steward_trails_count", 14)),
            OrganizationTexts.grant(OrganizationGrant(GrantRole.STEWARD, trailCount = 14), "Draper Trail Alliance"),
        )
    }

    @Test
    fun aContactOpensWhenItsAnEmailOrWebAddress() {
        assertEquals("mailto:trails@slco.gov", OrganizationTexts.contactLink(" trails@slco.gov "))
        assertEquals("https://slco.org/trails", OrganizationTexts.contactLink("https://slco.org/trails"))
        assertEquals(null, OrganizationTexts.contactLink("801-555-0100"))
        assertEquals(null, OrganizationTexts.contactLink("Call the parks office"))
        assertEquals(null, OrganizationTexts.contactLink("https://slco.org/a b"))
    }
}
