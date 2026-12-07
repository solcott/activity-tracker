package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class TrailStewardTextsTest {
    private val now = Instant.parse("2026-04-20T15:00:00Z")
    private val zone = TimeZone.UTC
    private val club =
        TrailClubView(
            Did("did:plc:draper"),
            handle = Handle("drapertrails.org"),
            displayName = "Draper Trail Alliance",
            domain = Handle("drapertrails.org"),
        )

    private fun stewardship(state: String, reopens: Instant? = null) =
        TrailStewardship(
            club,
            status =
                StewardStatus(
                    state,
                    setAt = now - 2.days,
                    update = AtUri("at://did:plc:draper/app.activitytracker.club.trailUpdate/3k"),
                    reopensAt = reopens,
                ),
        )

    private fun official(state: String) = OfficialStatus(state, checkedAt = now, source = "Draper City")

    private fun name(text: AppText?) = (text as AppText.Named).name

    @Test
    fun aStewardsStatusAloneLeadsWithItsSource() {
        val lines =
            TrailStewardTexts.statusLines(null, stewardship(OfficialTrailState.CLOSED, Instant.parse("2026-05-03T00:00:00Z")), now, zone)
        val line = lines.single()
        assertEquals("steward_closed_until", name(line.title))
        assertTrue(line.closed)
        assertEquals("text_dot_pair", name(line.source))
    }

    @Test
    fun disagreementShowsBothTheStricterFirst() {
        val lines = TrailStewardTexts.statusLines(official(OfficialTrailState.CLOSED), stewardship(OfficialTrailState.OPEN), now, zone)
        assertEquals(listOf("steward_closed_per", "steward_open_per"), lines.map { name(it.title) })
        val reversed = TrailStewardTexts.statusLines(official(OfficialTrailState.OPEN), stewardship(OfficialTrailState.CLOSED), now, zone)
        assertEquals(listOf("steward_closed_per", "steward_open_per"), reversed.map { name(it.title) })
        assertEquals(AppText.written("Draper Trail Alliance"), (reversed.first().title as AppText.Named).args.single())
    }

    @Test
    fun agreementLeavesTheLandManagersBandAlone() {
        assertEquals(
            emptyList(),
            TrailStewardTexts.statusLines(official(OfficialTrailState.OPEN), stewardship(OfficialTrailState.OPEN), now, zone),
        )
        assertEquals(emptyList(), TrailStewardTexts.statusLines(official(OfficialTrailState.OPEN), null, now, zone))
    }

    @Test
    fun aSegmentRowSaysOnlyAClosure() {
        assertEquals("steward_row_closed", name(TrailStewardTexts.segmentRow(stewardship(OfficialTrailState.CLOSED))))
        assertNull(TrailStewardTexts.segmentRow(stewardship(OfficialTrailState.OPEN)))
    }

    @Test
    fun aQuietRowSaysSo() {
        assertEquals("steward_no_update", name(TrailStewardTexts.rowLine(null, emptyList(), null, now)))
        assertEquals("steward_no_update", name(TrailStewardTexts.rowLine("Bridge out", emptyList(), now - 31.days, now)))
        assertEquals("text_dot_pair", name(TrailStewardTexts.rowLine("Bridge out", emptyList(), now - 2.days, now)))
        assertEquals("steward_updated", name(TrailStewardTexts.rowLine(null, emptyList(), now - 2.days, now)))
    }

    @Test
    fun aClosedRowsLineLeadsWithItsReopeningDate() {
        val reopens = TrailStewardTexts.until(stewardship(OfficialTrailState.CLOSED, reopens = now + 3.days).status!!, now, zone)
        assertEquals("steward_until", name(reopens))
        assertNull(TrailStewardTexts.until(stewardship(OfficialTrailState.CLOSED).status!!, now, zone))
        val line = TrailStewardTexts.rowLine("Bridge out", emptyList(), now - 2.days, now, reopens) as AppText.Named
        assertEquals("steward_until", name(((line.args[0] as AppText.Named).args[0])))
    }

    @Test
    fun aWorkDayIsOnItsOwnClockNamingItsZoneWhenTheViewersDiffers() {
        val workday =
            TrailWorkdayView(
                event = AtUri("at://did:plc:draper/community.lexicon.calendar.event/3kwork"),
                club = club,
                name = "Bridge approach",
                startsAt = Instant.parse("2026-04-25T14:00:00Z"),
                timeZone = "America/Denver",
                goingCount = 9,
            )
        fun timed(viewer: TimeZone): AppText {
            val title = TrailStewardTexts.workdayTitle(workday, now, viewer) as AppText.Named
            return ((title.args[0] as AppText.Named).args[1])
        }
        assertEquals(AppText.Time(workday.startsAt.epochSeconds, -6 * 60), timed(TimeZone.of("America/Denver")))
        val zoned = timed(TimeZone.UTC) as AppText.Named
        assertEquals("club_event_time_zone", zoned.name)
        assertEquals(AppText.Time(workday.startsAt.epochSeconds, -6 * 60), zoned.args[0])
    }

    @Test
    fun aLongNoticeIsCutToItsFirstWords() {
        assertEquals(
            "one two three four five six seven eight…",
            TrailStewardTexts.firstWords("one two three four five six seven eight nine"),
        )
        assertEquals("Bridge out", TrailStewardTexts.firstWords(" Bridge out "))
    }

    @Test
    fun theStewardLineNamesTheDomainOnlyWhileItVerifies() {
        assertEquals("steward_looked_after_verified", name(TrailStewardTexts.stewardLineDescription(club)))
        assertEquals("steward_looked_after", name(TrailStewardTexts.stewardLineDescription(club.copy(domain = null))))
    }

    @Test
    fun postAsOffersOrganizationsWhereTheViewerMayPost() {
        fun club(did: String, name: String, kind: String, roles: List<String>, banned: Boolean? = null) =
            ClubViewBasic(
                Did(did),
                handle = Handle("$name.test"),
                displayName = name,
                sports = emptyList(),
                kind = kind,
                joinPolicy = "open",
                visibility = "public",
                memberCount = 3,
                access = "full",
                viewer = ClubViewerState(member = true, roles = roles, banned = banned),
            )
        val choices =
            PostAsClub.choices(
                listOf(
                    club("did:plc:b", "Wasatch Trails", ClubKind.ORGANIZATION, listOf(ClubRole.STEWARD, ClubRole.MEMBER)),
                    club("did:plc:a", "Draper Alliance", ClubKind.ORGANIZATION, listOf(ClubRole.ADMIN, ClubRole.MEMBER)),
                    club("did:plc:c", "Lone Peak Riders", ClubKind.CLUB, listOf(ClubRole.OWNER, ClubRole.MEMBER)),
                    club("did:plc:d", "Corner Crew", ClubKind.ORGANIZATION, listOf(ClubRole.MEMBER)),
                    club("did:plc:e", "Banned Org", ClubKind.ORGANIZATION, listOf(ClubRole.ADMIN), banned = true),
                ),
            )
        assertEquals(listOf("Draper Alliance", "Wasatch Trails"), choices.map { it.name }, "organizations, by name, with a posting role")
    }
}
