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
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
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

    /** SLCo Parks Trails, linked to the Salt Lake County Parks account (clubs/organization-accounts), which verifies as Government. */
    private val linked =
        TrailClubView(
            Did("did:plc:slcoparks"),
            handle = Handle("slcoparks.example.com"),
            displayName = "SLCo Parks Trails",
            org =
                OrganizationView(
                    Did("did:plc:slco"),
                    handle = Handle("slco.gov"),
                    kind = OrganizationKind.LAND_MANAGER,
                    displayName = "Salt Lake County",
                    avatar = "https://example.test/slco.jpg",
                    domain = Handle("slco.gov"),
                    organizationClass = OrganizationClass.GOVERNMENT,
                ),
        )

    private fun landManager(state: String?, notice: String? = null) =
        TrailStewardship(
            linked,
            status =
                state?.let {
                    StewardStatus(
                        it,
                        setAt = now - 2.days,
                        update = AtUri("at://did:plc:slcoparks/app.activitytracker.club.trailUpdate/3k"),
                    )
                },
            notice =
                notice?.let {
                    TrailNoticeView(
                        AtUri("at://did:plc:slcoparks/app.activitytracker.club.trailUpdate/3n"),
                        text = it,
                        postedAt = now - 1.days,
                        expiresAt = now + 5.days,
                    )
                },
        )

    @Test
    fun aLinkedClubsWordGoesUnderItsOrganization() {
        val line = TrailStewardTexts.landManagerLine(landManager(OfficialTrailState.CLOSED))
        assertEquals("Salt Lake County", line.name)
        assertEquals("slco.gov", line.domain)
        assertEquals(OrganizationClass.GOVERNMENT, line.organizationClass)
        assertEquals("https://example.test/slco.jpg", line.avatar)
        // Tapping it still opens the club that posts for the organization.
        assertEquals("did:plc:slcoparks", line.club)
        assertEquals("steward_managed_by", name(line.text))
        assertEquals(AppText.written("Salt Lake County"), (line.text as AppText.Named).args.single())
        val source = TrailStewardTexts.statusSource(linked, now - 2.days, now)
        assertTrue(source.toString().contains("Salt Lake County") && !source.toString().contains("SLCo Parks Trails"))
    }

    @Test
    fun aLinkedClubsNoticeNamesTheClubOnlyAsItsPoster() {
        val linkedByline = TrailStewardTexts.byline(linked, now - 1.days, now).toString()
        assertTrue("Salt Lake County" in linkedByline && "steward_posted_by" in linkedByline && "SLCo Parks Trails" in linkedByline)
        val ownByline = TrailStewardTexts.byline(club, now - 1.days, now).toString()
        assertTrue("Draper Trail Alliance" in ownByline && "steward_posted_by" !in ownByline)
    }

    @Test
    fun aLandManagerLeadsWhileItSaysAnythingElseTheSteward() {
        val steward = stewardship(OfficialTrailState.OPEN)
        val speaking = landManager(OfficialTrailState.CLOSED)
        assertEquals(speaking, TrailStewardTexts.leading(speaking, steward, now))
        val noticeOnly = landManager(null, notice = "Bridge out")
        assertEquals(noticeOnly, TrailStewardTexts.leading(noticeOnly, steward, now))
        assertEquals(steward, TrailStewardTexts.leading(landManager(null), steward, now))
        assertNull(TrailStewardTexts.leading(null, null, now))
    }

    /** Draper Trail Alliance's closure for Saturday 7:00 AM to 2:00 PM, posted on Wednesday (segments/trail-updates). */
    private val saturday = Instant.parse("2026-04-25T07:00:00Z")

    private fun scheduled() =
        StewardStatus(
            OfficialTrailState.CLOSED,
            setAt = now,
            update = AtUri("at://did:plc:draper/app.activitytracker.club.trailUpdate/3ksat"),
            reopensAt = saturday + 7.hours,
            startsAt = saturday,
            endsAt = saturday + 7.hours,
        )

    @Test
    fun aScheduledClosureSaysWhenAheadOfItThenUntilWhenAndClosesOnlyInside() {
        val status = scheduled()
        // Wednesday: "Closes Sat 7:00 AM – 2:00 PM", the trail still open.
        val ahead = TrailStewardTexts.statusTitle(status, now, zone) as AppText.Named
        assertEquals("steward_closed_scheduled", ahead.name)
        assertEquals("text_range_pair", (ahead.args.single() as AppText.Named).name)
        assertEquals(false, TrailStewardTexts.closedNow(status, now))
        // A minute before, at the start, a minute before the end, and at the end.
        assertEquals("steward_closed_scheduled", name(TrailStewardTexts.statusTitle(status, saturday - 1.minutes, zone)))
        assertEquals(true, TrailStewardTexts.closedNow(status, saturday))
        val inside = TrailStewardTexts.statusTitle(status, saturday, zone) as AppText.Named
        assertEquals("steward_closed_until", inside.name)
        assertEquals(AppText.Time((saturday + 7.hours).epochSeconds, 0), inside.args.single(), "the time it ends, the day being today")
        assertEquals(true, TrailStewardTexts.closedNow(status, saturday + 7.hours - 1.minutes))
        assertEquals(false, TrailStewardTexts.closedNow(status, saturday + 7.hours), "open again from its end")
    }

    @Test
    fun aScheduledClosureAheadShowsBesideTheLandManagersBand() {
        val ahead = stewardship(OfficialTrailState.CLOSED).copy(status = scheduled())
        val lines = TrailStewardTexts.statusLines(official(OfficialTrailState.OPEN), ahead, now, zone)
        assertEquals(listOf("steward_closed_scheduled"), lines.map { name(it.title) })
        assertEquals(false, lines.single().closed)
    }

    @Test
    fun aRaceOrganizerLeadsTheCardBetweenTheLandManagerAndTheSteward() {
        val race = stewardship(OfficialTrailState.CLOSED).copy(status = scheduled().copy(startsAt = now - 1.hours))
        val steward = stewardship(OfficialTrailState.OPEN)
        val city = stewardship(OfficialTrailState.OPEN)
        assertEquals(race, TrailStewardTexts.leading(null, steward, now, race))
        assertEquals(city, TrailStewardTexts.leading(city, steward, now, race))
        assertEquals(steward, TrailStewardTexts.leading(null, steward, now, race.copy(status = null)))
    }
}
