package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.admin.StewardsPage
import io.github.solcott.activitytracker.appview.db.AdminActions
import io.github.solcott.activitytracker.appview.db.ClubEventRaceCourse
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.CourseGrantRequests
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.StewardshipSubjects
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.CourseGrantDecisions
import io.github.solcott.activitytracker.appview.segments.CourseGrantState
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.segments.courseHashOf
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.encodeURLParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * The Stewards page's Course grants (admin/segment-tools "Operators review course grants", "The review names who the course crosses",
 * "Operators decide course grants"): Wasatch Trail Series asks for a grant over a four-segment course that runs over Draper City's land and
 * two trails Draper Trail Alliance stewards.
 */
class AdminCourseGrantsTest : AdminTestBase() {
    private val wasatch = "did:plc:wasatch"
    private val city = "did:plc:drapercity"
    private val alliance = "did:plc:draperalliance"
    private val event = "at://$wasatch/${Nsid.CALENDAR_EVENT}/3race"
    private val course = (1..4).map { "at://did:plc:importer/${Nsid.FEED_SEGMENT}/3seg$it" }
    private val windowStart = Instant.parse("2026-11-21T14:00:00Z").toEpochMilliseconds()
    private val windowEnd = Instant.parse("2026-11-21T21:00:00Z").toEpochMilliseconds()

    private fun site() =
        site(
            pages =
                listOf(
                    StewardsPage(
                        StewardshipDecisions(db, ClubDomains.ANY, clock),
                        BoundaryCandidateStore(db, null, clock),
                        courseGrants = CourseGrantDecisions(db, ClubDomains.ANY, clock),
                    ),
                ),
        )

    private fun club(did: String, handle: String, kind: String) = runBlocking {
        db.tx {
            Clubs.insert {
                it[Clubs.did] = did
                it[Clubs.handle] = handle
                it[Clubs.kind] = kind
                it[createdAt] = 0
                it[updatedAt] = 0
            }
        }
    }

    /** [org], a club-only organization approved as a [role] over [subjects], with its application's [contact]. */
    private fun grant(org: String, role: String, subjects: List<String>, contact: String) = runBlocking {
        db.tx {
            Stewardships.insert {
                it[orgDid] = org
                it[clubDid] = org
                it[Stewardships.role] = role
                it[state] = ClubStewardshipState.APPROVED
                it[applicationIndexedAt] = 1
                it[decidedAt] = 1
                it[decidedBy] = alice
            }
            subjects.forEach { s ->
                StewardshipSubjects.insert {
                    it[orgDid] = org
                    it[subjectUri] = s
                }
            }
            StewardshipApplications.insert {
                it[clubDid] = org
                it[about] = "Trails"
                it[relationship] = "Ours"
                it[StewardshipApplications.contact] = contact
                it[StewardshipApplications.subjects] = "[]"
                it[StewardshipApplications.role] = role
                it[createdAt] = 0
                it[indexedAt] = 1
            }
        }
    }

    private fun asked() {
        club(wasatch, "wasatchtrails.org", ClubKind.RACE_ORGANIZER)
        club(city, "draper.gov", ClubKind.LAND_MANAGER)
        club(alliance, "drapertrails.org", "organization")
        grant(city, GrantRole.LAND_MANAGER, course, "parks@draper.gov")
        grant(alliance, GrantRole.STEWARD, course.subList(1, 3), "info@drapertrails.org")
        runBlocking {
            db.tx {
                ClubEvents.insert {
                    it[clubDid] = wasatch
                    it[rkey] = "3race"
                    it[uri] = event
                    it[cid] = "bafyrace"
                    it[name] = "Corner Canyon Classic"
                    it[startsAt] = windowStart
                    it[endsAt] = windowEnd
                    it[indexedAt] = 0
                }
                ClubEventRaces.insert {
                    it[eventUri] = event
                    it[clubDid] = wasatch
                    it[ClubEventRaces.windowStart] = this@AdminCourseGrantsTest.windowStart
                    it[ClubEventRaces.windowEnd] = this@AdminCourseGrantsTest.windowEnd
                }
                course.forEachIndexed { i, s ->
                    ClubEventRaceCourse.insert {
                        it[eventUri] = event
                        it[position] = i
                        it[segmentUri] = s
                    }
                }
                CourseGrants.insert {
                    it[eventUri] = event
                    it[orgDid] = wasatch
                    it[clubDid] = wasatch
                    it[state] = CourseGrantState.WAITING
                    it[requestedAt] = 5
                    it[CourseGrants.windowStart] = this@AdminCourseGrantsTest.windowStart
                    it[CourseGrants.windowEnd] = this@AdminCourseGrantsTest.windowEnd
                    it[courseHash] = courseHashOf(course)
                }
                CourseGrantRequests.insert {
                    it[eventUri] = event
                    it[contact] = "races@wasatchtrails.org"
                    it[about] = "Draper City permit 2026-114"
                    it[indexedAt] = 5
                }
            }
        }
    }

    private suspend fun HttpClient.act(path: String, cookie: String, form: Map<String, String>): HttpResponse {
        val csrf = csrfOf(get("/admin/stewards") { session(cookie) }.bodyAsText())
        return submitForm(path, Parameters.build { form.forEach { (k, v) -> append(k, v) } }) {
            session(cookie)
            header(AdminSite.CSRF_HEADER, csrf)
        }
    }

    private fun state() = runBlocking { db.tx { CourseGrants.selectAll().single()[CourseGrants.state] } }

    private fun audits() = runBlocking {
        db.tx {
            AdminActions.selectAll().orderBy(AdminActions.id).map {
                Triple(it[AdminActions.action], it[AdminActions.target], it[AdminActions.outcome])
            }
        }
    }

    @Test
    fun operatorsReviewCourseGrantsAndSeeWhoTheCourseCrosses() =
        adminTest({ site() }) { http ->
            asked()
            val cookie = http.signIn("alice.test")!!
            val list = http.get("/admin/stewards") { session(cookie) }.bodyAsText()
            assertTrue("Course grants" in list && "Corner Canyon Classic" in list && "waiting" in list, list)
            val page = http.get("/admin/stewards/course-grant?event=${event.encodeURLParameter()}") { session(cookie) }.bodyAsText()
            assertTrue("races@wasatchtrails.org" in page && "Draper City permit 2026-114" in page, "the request's text")
            assertTrue("7h" in page || "7 h" in page || "7 hours" in page, "the window's length")
            assertTrue("draper.gov (land manager), contact: parks@draper.gov: 4 of 4 segments" in page, page)
            assertTrue("drapertrails.org (steward), contact: info@drapertrails.org: 2 of 4 segments" in page, page)
            course.forEach { assertTrue(it in page, "the course in order") }
        }

    @Test
    fun operatorsDecideAndEveryActionIsAudited() =
        adminTest({ site() }) { http ->
            asked()
            val cookie = http.signIn("alice.test")!!
            val stale = http.act("/admin/stewards/course-grant-approve", cookie, mapOf("target" to event, "seen" to "4"))
            assertEquals(HttpStatusCode.UnprocessableEntity, stale.status, "Changed meanwhile")
            assertTrue("changed" in stale.bodyAsText())
            assertEquals(
                HttpStatusCode.OK,
                http.act("/admin/stewards/course-grant-approve", cookie, mapOf("target" to event, "seen" to "5")).status,
            )
            assertEquals(CourseGrantState.APPROVED, state())
            assertEquals(
                HttpStatusCode.UnprocessableEntity,
                http.act("/admin/stewards/course-grant-reject", cookie, mapOf("target" to event, "seen" to "5")).status,
                "only a waiting grant is rejected",
            )
            assertEquals(
                HttpStatusCode.OK,
                http.act("/admin/stewards/course-grant-revoke", cookie, mapOf("target" to event, "seen" to "5")).status,
            )
            assertEquals(CourseGrantState.REVOKED, state())
            val viewer = http.signIn("bob.test")!!
            assertEquals(
                HttpStatusCode.Forbidden,
                http.act("/admin/stewards/course-grant-approve", viewer, mapOf("target" to event)).status,
            )
            assertEquals(
                listOf(
                    Triple("courseGrants.approve", event, "refused: changed"),
                    Triple("courseGrants.approve", event, "ok"),
                    Triple("courseGrants.reject", event, "refused: state"),
                    Triple("courseGrants.revoke", event, "ok"),
                ),
                audits().filter { it.first.startsWith("courseGrants.") && it.third != "forbidden" }.take(4),
            )
            assertTrue(audits().count { it.first.startsWith("courseGrants.") } >= 4)
        }
}
