package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.admin.StewardsPage
import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.OrgClasses
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.Boundary
import io.github.solcott.activitytracker.lexicon.app.FinishBoundaries
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.PutBoundaries
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** The Stewards page's organization actions (admin/segment-tools "Operators set organization classes", "Operators confirm a new club"). */
class AdminStewardsTest : AdminTestBase() {
    private val county = "did:plc:slco"

    private val importer = Did("did:plc:importer")

    private val boundaries by lazy { BoundaryCandidateStore(db, importer, clock) }

    private fun stewardsSite() = site(pages = listOf(StewardsPage(StewardshipDecisions(db, ClubDomains.ANY, clock), boundaries)))

    /** Draper's parks department, a club-only land manager that applied naming its city. */
    private val draper = "did:plc:draperparks"

    private fun draperApplied() = runBlocking {
        db.tx {
            Clubs.insert {
                it[did] = draper
                it[handle] = "parks.draper.gov"
                it[kind] = "landManager"
                it[createdAt] = 0
                it[updatedAt] = 0
            }
            StewardshipApplications.insert {
                it[clubDid] = draper
                it[about] = "Draper City Parks"
                it[relationship] = "We are the city"
                it[contact] = "parks@draper.gov"
                it[subjects] = "[]"
                it[role] = GrantRole.LAND_MANAGER
                it[jurisdiction] = "Draper"
                it[createdAt] = 0
                it[indexedAt] = 1
            }
        }
    }

    private fun square(minLng: Double, minLat: Double, size: Double) =
        """{"type":"Polygon","coordinates":[[[$minLng,$minLat],[${minLng + size},$minLat],[${minLng + size},${minLat + size}],""" +
            """[$minLng,${minLat + size}],[$minLng,$minLat]]]}"""

    private fun stageCities(revision: String = "r1", vararg names: String = arrayOf("Draper", "Sandy")) = runBlocking {
        boundaries.put(
            importer,
            PutBoundaries.Input(
                dataset = "us-ut-cities",
                revision = revision,
                title = "Utah Municipal Boundaries",
                license = "CC-BY-4.0",
                attribution = "UGRC",
                boundaries =
                    names.mapIndexed { i, name ->
                        Boundary(name.lowercase(), name = name, kind = "city", geometry = square(-111.9 + i, 40.5, 0.1))
                    },
            ),
        )
    }

    private fun approvedBoundary() = runBlocking {
        db.tx {
            Stewardships.selectAll()
                .where { Stewardships.orgDid eq draper }
                .singleOrNull()
                ?.let {
                    listOf(it[Stewardships.boundaryName], it[Stewardships.boundarySource], it[Stewardships.boundary])
                }
        }
    }

    private fun declaredCounty() = runBlocking {
        db.tx {
            Actors.insert {
                it[did] = county
                it[handle] = "slco.gov"
                it[indexedAt] = 0
            }
            Organizations.insert {
                it[did] = county
                it[kind] = OrganizationKind.LAND_MANAGER
                it[createdAt] = 0
                it[indexedAt] = 0
            }
        }
    }

    private suspend fun HttpClient.act(path: String, cookie: String, form: Map<String, String>): io.ktor.client.statement.HttpResponse {
        val csrf = csrfOf(get("/admin/stewards") { session(cookie) }.bodyAsText())
        return submitForm(path, Parameters.build { form.forEach { (k, v) -> append(k, v) } }) {
            session(cookie)
            header(AdminSite.CSRF_HEADER, csrf)
        }
    }

    private fun classes() = runBlocking { db.tx { OrgClasses.selectAll().associate { it[OrgClasses.did] to it[OrgClasses.orgClass] } } }

    @Test
    fun theImporterStagesBoundariesByRunAndNoOneElseMay(): Unit = runBlocking {
        val bad = Boundary("bad", name = "Nowhere", kind = "city", geometry = """{"type":"LineString","coordinates":[[0,0],[1,1]]}""")
        val out =
            boundaries.put(
                importer,
                PutBoundaries.Input(
                    "us-ut-cities",
                    revision = "r1",
                    title = "Utah Municipal Boundaries",
                    license = "CC-BY-4.0",
                    boundaries = listOf(bad),
                    attribution = "UGRC",
                ),
            )
        assertEquals(listOf("bad"), out.rejected.map { it.id })
        stageCities("r1", "Draper", "Sandy")
        stageCities("r2", "Draper")
        assertEquals(1, boundaries.finish(importer, FinishBoundaries.Input("us-ut-cities", revision = "r2")).removed)
        assertEquals(listOf("Draper"), boundaries.search("a").map { it.name })
        val refused =
            assertFailsWith<XrpcError> {
                boundaries.finish(Did("did:plc:someone"), FinishBoundaries.Input("us-ut-cities", revision = "r2"))
            }
        assertEquals("NotImporter", refused.error)
    }

    @Test
    fun aStagedBoundary_sNameIsClampedToItsLexiconGraphemes(): Unit = runBlocking {
        val long = "Salt Lake " + "x".repeat(200)
        boundaries.put(
            importer,
            PutBoundaries.Input(
                "us-ut-counties",
                revision = "r1",
                title = "Utah County Boundaries",
                license = "CC-BY-4.0",
                boundaries = listOf(Boundary("slco", name = long, kind = "county", geometry = square(-112.2, 40.4, 0.5))),
            ),
        )
        assertEquals(long.take(Boundary.MAX_NAME_GRAPHEMES), boundaries.search("salt lake").single().name)
    }

    @Test
    fun anOperatorPicksAStagedBoundaryForALandManager() =
        adminTest({ stewardsSite() }) { http ->
            draperApplied()
            stageCities()
            val cookie = http.signIn("alice.test")!!
            // The picker starts at the jurisdiction the application names, and lists only what matches it.
            val page = http.get("/admin/stewards/club?did=$draper") { session(cookie) }.bodyAsText()
            assertTrue("Utah Municipal Boundaries · UGRC · CC-BY-4.0" in page, page)
            assertTrue("boundaryPick=us-ut-cities%2Fdraper" in page, page)
            assertFalse("Sandy" in page)
            val picked =
                http
                    .get("/admin/stewards/club?did=$draper&boundaryQuery=Draper&boundaryPick=us-ut-cities%2Fdraper") { session(cookie) }
                    .bodyAsText()
            assertTrue("class=\"boundary-outline\"" in picked, picked)
            assertTrue("Picked: Draper" in picked, picked)
            // Both a pick and a drawn boundary are refused; an unknown pick too.
            val both =
                mapOf("target" to draper, "boundaryPick" to "us-ut-cities/draper", "boundary" to square(0.0, 0.0, 1.0), "seen" to "1")
            assertEquals(HttpStatusCode.UnprocessableEntity, http.act("/admin/stewards/approve", cookie, both).status)
            val unknown = mapOf("target" to draper, "boundaryPick" to "us-ut-cities/nowhere", "seen" to "1")
            assertEquals(HttpStatusCode.UnprocessableEntity, http.act("/admin/stewards/approve", cookie, unknown).status)
            val approve =
                mapOf(
                    "target" to draper,
                    "boundaryPick" to "us-ut-cities/draper",
                    "boundaryName" to "Draper",
                    "boundarySource" to "Utah Municipal Boundaries · UGRC · CC-BY-4.0",
                    "seen" to "1",
                )
            assertEquals(HttpStatusCode.OK, http.act("/admin/stewards/approve", cookie, approve).status)
            assertEquals(
                listOf("Draper", "Utah Municipal Boundaries · UGRC · CC-BY-4.0", square(-111.9, 40.5, 0.1)),
                approvedBoundary(),
            )
        }

    @Test
    fun operatorsSetAndClearAnOrganizationsClass() =
        adminTest({ stewardsSite() }) { http ->
            declaredCounty()
            val cookie = http.signIn("alice.test")!!
            val set = http.act("/admin/stewards/class", cookie, mapOf("target" to county, "class" to OrganizationClass.EDUCATION))
            assertEquals(HttpStatusCode.OK, set.status)
            assertEquals(mapOf(county to OrganizationClass.EDUCATION), classes())
            assertEquals(HttpStatusCode.OK, http.act("/admin/stewards/class", cookie, mapOf("target" to county, "class" to "auto")).status)
            assertEquals(emptyMap(), classes())
            val unknown = http.act("/admin/stewards/class", cookie, mapOf("target" to county, "class" to "royalty"))
            assertEquals(HttpStatusCode.UnprocessableEntity, unknown.status)
            val nobody =
                http.act("/admin/stewards/class", cookie, mapOf("target" to "did:plc:nobody", "class" to OrganizationClass.GOVERNMENT))
            assertEquals(HttpStatusCode.UnprocessableEntity, nobody.status)
        }

    @Test
    fun confirmingAClubNeedsAnApprovedGrant() =
        adminTest({ stewardsSite() }) { http ->
            declaredCounty()
            val cookie = http.signIn("alice.test")!!
            assertEquals(
                HttpStatusCode.UnprocessableEntity,
                http.act("/admin/stewards/confirm-club", cookie, mapOf("target" to county)).status,
            )
        }

    @Test
    fun viewersCantSetClasses() =
        adminTest({ stewardsSite() }) { http ->
            declaredCounty()
            val cookie = http.signIn("bob.test")!!
            val response = http.act("/admin/stewards/class", cookie, mapOf("target" to county, "class" to OrganizationClass.GOVERNMENT))
            assertEquals(HttpStatusCode.Forbidden, response.status)
            assertEquals(emptyMap(), classes())
        }
}
