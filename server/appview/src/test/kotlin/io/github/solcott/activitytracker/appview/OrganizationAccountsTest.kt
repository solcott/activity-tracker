package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.ClubViews
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.Boundary
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.appview.segments.actingClubsOf
import io.github.solcott.activitytracker.appview.segments.autoClassOf
import io.github.solcott.activitytracker.appview.segments.grantStanding
import io.github.solcott.activitytracker.appview.segments.orgClassesOf
import io.github.solcott.activitytracker.appview.segments.recordStewardDomain
import io.github.solcott.activitytracker.appview.segments.stewardedSubjects
import io.github.solcott.activitytracker.appview.segments.stewardshipStanding
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationClassSource
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Organization accounts (clubs/organization-accounts) and the grants they hold through a linked club (clubs/trail-stewards,
 * segments/trail-updates): the declaration, the two-way link, classes, land managers' boundaries and how a grant ends.
 */
class OrganizationAccountsTest : StewardTestBase() {
    /** Salt Lake County's own account, verified as `slco.gov`. */
    private val county = "did:plc:slco"

    /** Its staff club, on the group host's domain, so it has no domain of its own. */
    private val staff = "did:plc:slcostaff"

    private fun account(did: String, handle: String) = runBlocking {
        db.tx {
            Actors.insert {
                it[Actors.did] = did
                it[Actors.handle] = handle
                it[indexedAt] = now()
            }
        }
    }

    /** [did]'s `actor.organization`, naming [club]; null deletes it. */
    private fun declare(did: String = county, kind: String? = OrganizationKind.LAND_MANAGER, club: String? = staff, rkey: String = "self") =
        commitAs(
            did,
            Nsid.ACTOR_ORGANIZATION,
            rkey,
            kind?.let {
                """{"${'$'}type":"${Nsid.ACTOR_ORGANIZATION}","kind":"$it",${club?.let { c -> """"club":"$c",""" }.orEmpty()}""" +
                    """"about":"Parks and recreation","createdAt":"2026-11-01T00:00:00Z"}"""
            },
        )

    private fun staffClub(did: String = staff, org: String? = county) =
        organization(did, "SLCo Trails Staff", handle = "${did.substringAfterLast(':')}.clubs.test", kind = "club", org = org)

    private fun acting(org: String = county) = runBlocking { db.tx { actingClubsOf(listOf(org))[org] } }

    private fun standing(org: String = county) = runBlocking { db.tx { grantStanding(org, now()) } }

    private fun clubStanding(club: String = staff) = runBlocking { db.tx { stewardshipStanding(club, now()) } }

    /** The county, declared and linked to its staff club, which applied as its land manager over [subjects] or [area]. */
    private fun linkedLandManager(subjects: List<String> = emptyList(), area: StewardBox? = null) {
        account(county, "slco.gov")
        declare()
        staffClub()
        apply(staff, subjects = subjects, area = area, extra = ""","role":"landManager","jurisdiction":"Salt Lake County"""")
    }

    /** [seg]'s stored box. */
    private fun boxOf(uri: String = seg) = runBlocking {
        db.tx {
            val row = Segments.selectAll().where { Segments.uri eq uri }.single()
            StewardBox(row[Segments.minLatE7], row[Segments.minLngE7], row[Segments.maxLatE7], row[Segments.maxLngE7])
        }
    }

    /** A GeoJSON polygon over [box] grown by [margin] (1e-7 degrees). */
    private fun polygon(box: StewardBox, margin: Int = 1000): String = rings(listOf(ring(box, margin)))

    private fun ring(box: StewardBox, margin: Int = 1000): String {
        fun d(e7: Int) = "%.7f".format(Locale.ROOT, e7 / 1e7)
        val (s, w, n, e) = listOf(box.minLat - margin, box.minLng - margin, box.maxLat + margin, box.maxLng + margin).map(::d)
        return "[[$w,$s],[$e,$s],[$e,$n],[$w,$n],[$w,$s]]"
    }

    private fun rings(polygons: List<String>) =
        if (polygons.size == 1) """{"type":"Polygon","coordinates":[${polygons.single()}]}"""
        else """{"type":"MultiPolygon","coordinates":[${polygons.joinToString(",") { "[$it]" }}]}"""

    private fun approveLandManager(boundary: String?, subjects: List<String>? = null) = runBlocking {
        decisions.approve(staff, subjects, null, operator, boundary = boundary, boundaryName = "Salt Lake County", boundarySource = "test")
    }

    @Test
    fun theDeclarationIsIndexedOnceAndGoesWithItsRecord() {
        account(county, "slco.gov")
        declare()
        val first = runBlocking { db.tx { Organizations.selectAll().single() } }
        assertEquals(OrganizationKind.LAND_MANAGER, first[Organizations.kind])
        assertEquals(staff, first[Organizations.clubDid])
        later(1.days)
        declare()
        val again = runBlocking { db.tx { Organizations.selectAll().single() } }
        assertEquals(first[Organizations.indexedAt], again[Organizations.indexedAt], "a redelivery keeps its first indexing")
        declare(did = "did:plc:other", rkey = "3kabc")
        assertEquals(1, runBlocking { db.tx { Organizations.selectAll().count() } }, "only the self record counts")
        declare(kind = null)
        assertEquals(0, runBlocking { db.tx { Organizations.selectAll().count() } })
    }

    @Test
    fun aLinkCountsOnlyWhileEachSideNamesTheOther() {
        account(county, "slco.gov")
        declare(club = null)
        staffClub()
        assertNull(acting(), "the club alone names it")
        declare()
        assertEquals(staff, acting(), "both sides agree")
        staffClub("did:plc:rival")
        assertEquals(staff, acting(), "another club naming it changes nothing")
        staffClub(org = null)
        assertNull(acting(), "the club unlinked")
        staffClub()
        declare(club = "did:plc:rival")
        assertEquals("did:plc:rival", acting(), "the account moved to the club that names it")
    }

    @Test
    fun classesComeFromRegistryDomainsOrAnOperatorWhileTheDomainVerifies(): Unit = runBlocking {
        assertEquals(OrganizationClass.GOVERNMENT, autoClassOf("slco.gov"))
        assertEquals(OrganizationClass.GOVERNMENT, autoClassOf("army.mil"))
        assertEquals(OrganizationClass.EDUCATION, autoClassOf("utah.edu"))
        assertNull(autoClassOf("draper.ut.us"))
        assertNull(autoClassOf("drapertrails.org"))
        account(county, "slco.gov")
        declare()
        account("did:plc:draper-city", "draper.ut.us")
        declare(did = "did:plc:draper-city", club = null)
        fun classes(handles: Map<String, String>) = runBlocking { db.tx { orgClassesOf(handles, domains) } }
        assertEquals(OrganizationClassSource.AUTO, classes(mapOf(county to "slco.gov"))[county]?.source)
        assertNull(classes(mapOf("did:plc:draper-city" to "draper.ut.us"))["did:plc:draper-city"])
        assertEquals(StewardshipDecision.Done, decisions.setOrgClass("did:plc:draper-city", OrganizationClass.GOVERNMENT, operator))
        val set = assertNotNull(classes(mapOf("did:plc:draper-city" to "draper.ut.us"))["did:plc:draper-city"])
        assertEquals(OrganizationClass.GOVERNMENT to OrganizationClassSource.OPERATOR, set.value to set.source)
        assertNull(classes(mapOf("did:plc:draper-city" to "draper.clubs.test"))["did:plc:draper-city"], "a failing domain drops it")
        assertNull(classes(mapOf(county to "handle.invalid"))[county])
        assertIs<StewardshipDecision.Refused>(decisions.setOrgClass(county, "royalty", operator))
        assertIs<StewardshipDecision.Refused>(decisions.setOrgClass("did:plc:nobody", OrganizationClass.GOVERNMENT, operator))
    }

    @Test
    fun aLinkedClubAppliesAndPostsForItsOrganization() {
        linkedLandManager(subjects = listOf(seg))
        assertEquals(ClubStewardshipState.WAITING, runBlocking { decisions.entry(staff) }?.state)
        assertEquals(StewardshipDecision.Done, approveLandManager(boundary = null))
        val entry = assertNotNull(runBlocking { decisions.entry(staff) })
        assertEquals(county to GrantRole.LAND_MANAGER, entry.org to entry.role)
        assertEquals("Salt Lake County", entry.jurisdiction)
        update("3ku1", status = OfficialTrailState.CLOSED, club = staff)
        val segment = segmentView()
        val manager = assertNotNull(segment.landManager)
        assertEquals(GrantRole.LAND_MANAGER, manager.role)
        assertEquals(OfficialTrailState.CLOSED, manager.status?.state)
        assertEquals("slco.gov", manager.club.org?.domain?.value, "shown as the county's")
        assertNull(segment.stewardship, "a land manager isn't a steward")
    }

    @Test
    fun aSteward_sLandManagerRoleNeedsALandManager() {
        account(county, "slco.gov")
        declare(kind = OrganizationKind.TRAIL_ORGANIZATION)
        staffClub()
        apply(staff, extra = ""","role":"landManager"""")
        assertEquals("not-land-manager", (approveLandManager(boundary = null) as StewardshipDecision.Refused).reason)
    }

    @Test
    fun aBrokenLinkEndsTheGrantAtOnce() {
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        update("3ku1", status = OfficialTrailState.CLOSED, club = staff, photos = listOf("bafyphoto"))
        assertTrue(servesPhoto("bafyphoto", staff))
        staffClub(org = null)
        assertEquals(ClubStewardshipState.UNLINKED, standing()?.state)
        assertNull(segmentView().landManager, "its updates count for nothing")
        assertTrue(!servesPhoto("bafyphoto", staff))
        staffClub()
        assertEquals(ClubStewardshipState.APPROVED, standing()?.state, "relinking the confirmed club restores it")
    }

    @Test
    fun aClubTheOrganizationUnlinksStillSeesTheGrantAsUnlinked() {
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        declare(club = null)
        val club = assertNotNull(clubStanding())
        assertEquals(county to ClubStewardshipState.UNLINKED, club.org to club.state, "its Manage club reads Lapsed: no linked club")
        assertNull(club.active)
        val entry = assertNotNull(runBlocking { decisions.entry(staff) })
        assertEquals(
            county to ClubStewardshipState.UNLINKED,
            entry.org to entry.state,
            "operators see the dormant grant, not an application",
        )
        assertEquals(listOf(ClubStewardshipState.UNLINKED), runBlocking { decisions.entries() }.map { it.state })
        declare(club = "did:plc:slconew")
        staffClub("did:plc:slconew")
        assertEquals(ClubStewardshipState.WAITING_FOR_CLUB, clubStanding()?.state, "the grant waits for the new club")
        staffClub(org = null)
        later(1.days)
        apply(staff, subjects = listOf(seg))
        assertEquals(staff, clubStanding()?.org, "applying again is the club's own application")
    }

    @Test
    fun aNewClubWaitsForAnOperator() {
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        val next = "did:plc:slconew"
        staffClub(next)
        declare(club = next)
        assertEquals(ClubStewardshipState.WAITING_FOR_CLUB, standing()?.state)
        update("3ku2", status = OfficialTrailState.CLOSED, club = next)
        assertNull(segmentView().landManager)
        runBlocking { assertEquals(StewardshipDecision.Done, decisions.confirmClub(county, operator)) }
        assertEquals(ClubStewardshipState.APPROVED, standing()?.state)
        assertEquals(OfficialTrailState.CLOSED, segmentView().landManager?.status?.state)
        assertEquals("unchanged", (runBlocking { decisions.confirmClub(county, operator) } as StewardshipDecision.Refused).reason)
    }

    @Test
    fun theGrantLapsesWithTheOrganization_sDomain() {
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        runBlocking { db.tx { recordStewardDomain(county, "slco.clubs.test", domains, now()) } }
        assertEquals(ClubStewardshipState.LAPSING, standing()?.state)
        later(1.days)
        assertNotNull(standing()?.active, "still counts on day one")
        later(7.days)
        assertEquals(ClubStewardshipState.LAPSED, standing()?.state)
        runBlocking { db.tx { recordStewardDomain(county, "slco.gov", domains, now()) } }
        assertEquals(ClubStewardshipState.APPROVED, standing()?.state)
    }

    @Test
    fun aBoundaryHoldsTrailsWhollyInsideIt() {
        val far = segmentUri("3kfar", importer)
        commitAs(importer, Nsid.FEED_SEGMENT, "3kfar", segmentJson(path = listOf(20000.0 to 0.0, 20000.0 to 1000.0), sport = "ride"))
        runBlocking { db.tx { Segments.update({ Segments.uri eq far }) { it[status] = SegmentStatus.ACTIVE } } }
        val box = boxOf()
        linkedLandManager()
        assertEquals(StewardshipDecision.Done, approveLandManager(boundary = polygon(box)))
        update("3ku1", subjects = listOf(seg, far), status = OfficialTrailState.CLOSED, club = staff)
        assertNotNull(segmentView().landManager, "inside")
        assertNull(segmentView(far).landManager, "outside")
        // Two pieces whose box holds the whole line, with a gap across its middle: the line isn't wholly inside.
        val midLat = (box.minLat + box.maxLat) / 2
        val south = StewardBox(box.minLat, box.minLng, midLat - 2000, box.maxLng)
        val north = StewardBox(midLat + 2000, box.minLng, box.maxLat, box.maxLng)
        assertEquals(StewardshipDecision.Done, approveLandManager(boundary = rings(listOf(ring(south), ring(north)))))
        assertNull(segmentView().landManager, "crossing out of it")
        assertEquals(
            StewardshipDecision.Done,
            approveLandManager(boundary = rings(listOf(ring(south), ring(north))), subjects = emptyList()),
        )
        apply(staff, subjects = listOf(seg), extra = ""","role":"landManager","jurisdiction":"Salt Lake County"""")
        assertEquals(
            StewardshipDecision.Done,
            approveLandManager(boundary = rings(listOf(ring(south), ring(north))), subjects = listOf(seg)),
        )
        assertNotNull(segmentView().landManager, "named")
        val clubs =
            ClubViews(db, AvatarUrls("https://appview.test"), ClubImageUrls("https://appview.test"), Did("did:web:appview.test"), stewards)
        val shown = runBlocking { clubs.club(Did("did:plc:stranger"), GetClub.Params(staff)).club.stewardship }
        assertEquals(GrantRole.LAND_MANAGER, shown?.role, "everyone sees what the grant is for")
        assertEquals("Salt Lake County", shown?.boundaryName)
    }

    @Test
    fun aBoundaryWithManyTrailsInItsBoxTestsThemAPageAtATimeUpToTheLimit() {
        val more = (1..6).map { "3ka$it" }
        more.forEach { activeSegment(it) }
        val box = boxOf()
        linkedLandManager()
        assertEquals(StewardshipDecision.Done, approveLandManager(boundary = polygon(box)))
        val active = assertNotNull(clubStanding()?.active)
        fun subjects(limit: Int, page: Int) = runBlocking { db.tx { stewardedSubjects(active, null, limit = limit, page = page) } }
        val all = (more.map { segmentUri(it, importer) } + seg + other).sorted()
        assertEquals(all.take(3), subjects(limit = 3, page = 2), "the first held, by URI, and no more than the limit")
        assertEquals(all, subjects(limit = 100, page = 2), "every page tested until the candidates run out")
        assertEquals(all, subjects(limit = 100, page = 200))
        // A boundary with a gap across every line's middle holds none of them, however many pages it reads.
        val midLat = (box.minLat + box.maxLat) / 2
        val south = StewardBox(box.minLat, box.minLng, midLat - 2000, box.maxLng)
        val north = StewardBox(midLat + 2000, box.minLng, box.maxLat, box.maxLng)
        assertEquals(StewardshipDecision.Done, approveLandManager(boundary = rings(listOf(ring(south), ring(north)))))
        val gapped = assertNotNull(clubStanding()?.active)
        assertEquals(emptyList(), runBlocking { db.tx { stewardedSubjects(gapped, null, limit = 3, page = 2) } })
    }

    @Test
    fun aBoundary_sBoxRoundsOutwardsBelowZero() {
        // West of Greenwich and south of the equator, truncating would round each minimum up and cut the polygon's edge off.
        val shape =
            assertNotNull(
                Boundary.of("""{"type":"Polygon","coordinates":[[[-1.00000005,-2.00000005],[1,-2],[1,1],[-1.00000005,-2.00000005]]]}"""),
            )
        assertEquals(StewardBox(-20_000_001, -10_000_001, 10_000_000, 10_000_000), shape.box)
    }

    @Test
    fun aBoundaryMustBeAPolygonOnALandManager_sGrant() {
        assertNull(Boundary.of("""{"type":"Point","coordinates":[0,0]}"""))
        assertNull(Boundary.of("not json"))
        assertNotNull(Boundary.of(polygon(StewardBox(0, 0, 10_000, 10_000))))
        apply()
        val refused = runBlocking { decisions.approve(draper, null, null, operator, boundary = polygon(StewardBox(0, 0, 10_000, 10_000))) }
        assertEquals("invalid", (refused as StewardshipDecision.Refused).reason)
    }

    @Test
    fun aStewardAndALandManagerBothShow() {
        apply()
        approve()
        update("3ku1", status = OfficialTrailState.OPEN)
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        update("3ku2", status = OfficialTrailState.CLOSED, club = staff)
        val segment = segmentView()
        assertEquals(OfficialTrailState.OPEN, segment.stewardship?.status?.state)
        assertEquals(OfficialTrailState.CLOSED, segment.landManager?.status?.state)
    }

    @Test
    fun theOrganizationProfileShowsItsLinkAndGrant() {
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        val profile = assertNotNull(runBlocking { db.tx { with(stewards) { organizationProfileOf(county, viewer = null) } } })
        assertEquals("slco.gov", profile.domain?.value)
        assertEquals(OrganizationClass.GOVERNMENT, profile.organizationClass)
        assertEquals(staff, profile.club?.did?.value)
        assertEquals(GrantRole.LAND_MANAGER, profile.grant?.role)
        assertEquals(1, profile.grant?.trailCount)
        staffClub(org = null)
        val unlinked = assertNotNull(runBlocking { db.tx { with(stewards) { organizationProfileOf(county, viewer = null) } } })
        assertNull(unlinked.club)
        assertNull(unlinked.grant)
        assertNull(unlinked.clubClaimed, "only the account itself is told which club it names")
        val own = runBlocking {
            db.tx { with(stewards) { organizationProfileOf(county, io.github.solcott.activitytracker.lexicon.Did(county)) } }
        }
        assertEquals(staff, own?.clubClaimed?.value)
    }

    @Test
    fun aLandManagerThatBecomesABrandLosesItsGrantAtOnce() {
        linkedLandManager(subjects = listOf(seg))
        approveLandManager(boundary = null)
        update("3ku1", status = OfficialTrailState.CLOSED, club = staff)
        assertNotNull(segmentView().landManager)
        declare(kind = OrganizationKind.BRAND)
        assertNull(acting(), "a brand is never linked")
        assertEquals(ClubStewardshipState.UNLINKED, standing()?.state, "operators still see the grant, and may suspend it")
        assertNull(segmentView().landManager, "its trail updates no longer apply")
    }

    @Test
    fun aClubNamingABrandCountsNoLink() {
        account(county, "specialized.com")
        declare(kind = OrganizationKind.BRAND)
        staffClub()
        assertNull(acting())
        assertNull(runBlocking { db.tx { Organizations.selectAll().single()[Organizations.clubDid] } }, "its record's club is dropped")
    }
}
