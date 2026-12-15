package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.CourseCrossing
import io.github.solcott.activitytracker.lexicon.app.CourseCrossingSegment
import io.github.solcott.activitytracker.lexicon.app.GetCourseCrossings
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.dataresult.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A race's course grant in the data layer (segments/trail-updates): who the course crosses, and scheduled trail updates. */
class CourseGrantDataTest : ClubRepositoryFixture() {
    private fun segment(rkey: String) = AtUri.of(alice, Nsid.FEED_SEGMENT, rkey)

    private fun bodies(host: String, method: String): List<JsonObject> =
        calls.filter { it.first == host && it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    @Test
    fun theCrossingsAreOneReadOfTheCourseInOrder() = runTest {
        val clubs = repository()
        val draper =
            OrganizationView(
                Did("did:plc:draper"),
                handle = Handle("draper.gov"),
                kind = OrganizationKind.LAND_MANAGER,
                displayName = "Draper City",
            )
        val crossings =
            listOf(
                CourseCrossing(draper, role = "landManager", segments = listOf(CourseCrossingSegment(segment("clarks"), name = "Clark's"))),
            )
        appViewAnswers[Nsid.CLUB_GET_COURSE_CROSSINGS] =
            AtJson.encodeToString(GetCourseCrossings.Output.serializer(), GetCourseCrossings.Output(crossings))

        assertEquals(crossings, clubs.courseCrossings(listOf(segment("ghost"), segment("clarks"), segment("ghost"))))
        val query = calls.single { it.second == Nsid.CLUB_GET_COURSE_CROSSINGS }.third
        assertEquals(2, Regex("course=").findAll(query).count(), "each segment asked once, in course order: $query")
        assertTrue(query.indexOf("ghost") < query.indexOf("clarks"))

        calls.clear()
        assertEquals(emptyList(), clubs.courseCrossings(emptyList()))
        assertTrue(calls.none { it.second == Nsid.CLUB_GET_COURSE_CROSSINGS }, "an empty course asks nothing")
    }

    @Test
    fun aScheduledUpdateCarriesItsStartAndEndAndNoReopening() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        val trails = ClubTrailRepository(test.clients, sessions, Clock.System)
        // Ahead of now, as a scheduled closure is: an expiry is kept between posting and 90 days on.
        val start = Instant.fromEpochSeconds(Clock.System.now().epochSeconds + 2 * 86_400)

        trails.post(
            club,
            TrailUpdateDraft(
                subjects = listOf(segment("clarks")),
                closed = true,
                reopensAt = start + 24.hours,
                until = start + 7.hours,
                startsAt = start,
                endsAt = start + 7.hours,
            ),
        )
        val put = bodies("host.test", "com.atproto.space.putRecord").single { it.str("collection") == Nsid.CLUB_TRAIL_UPDATE }
        val record = AtJson.decodeFromJsonElement(ClubTrailUpdateRecord.serializer(), put.getValue("record"))
        assertEquals(OfficialTrailState.CLOSED, record.status)
        assertEquals(start, record.startsAt)
        assertEquals(start + 7.hours, record.endsAt)
        assertNull(record.reopensAt, "the end says when it reopens")
        assertEquals(start + 7.hours, record.expiresAt)
    }

    @Test
    fun aRaceOrganizersClubWithNoGrantYetHasNoTrails() = runTest {
        repository()
        appViewErrors[Nsid.CLUB_GET_CLUB_TRAILS] = "NotSteward"
        val trails = ClubTrailRepository(test.clients, sessions, Clock.System)

        val none =
            assertIs<Outcome.Data<List<ClubTrailView>>>(trails.trails(club, noneWhenNotSteward = true).first { it !is Outcome.Loading })
        assertEquals(emptyList(), none.data)
        assertIs<Outcome.Error>(trails.trails(club).first { it !is Outcome.Loading }, "a steward's NotSteward is still a failure")
    }
}
