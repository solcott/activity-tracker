package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** What a steward club's page, Our trails and Manage club's Stewardship section say (clubs/trail-stewards). */
class ClubStewardTextsTest {
    private val now = Instant.parse("2026-04-20T15:00:00Z")
    private val zone = TimeZone.UTC
    private val update = AtUri("at://did:plc:draper/app.activitytracker.club.trailUpdate/3k")

    private fun trail(name: String, status: String? = null, official: String? = null, updated: Instant? = null, notice: String? = null) =
        ClubTrailView(
            uri = AtUri("at://did:plc:importer/app.activitytracker.feed.path/$name"),
            kind = ClubTrailKind.PATH,
            name = name,
            officialStatus = official?.let { OfficialStatus(it, checkedAt = now, source = "Draper City") },
            status = status?.let { StewardStatus(it, setAt = now - 2.days, update = update) },
            notice = notice?.let { TrailNoticeView(update, text = it, postedAt = now - 2.days, expiresAt = now + 5.days) },
            updatedAt = updated,
        )

    private fun name(text: AppText) = (text as? AppText.Named)?.name ?: (text as AppText.Plural).name

    @Test
    fun ourTrailsGroupsClosedFirst() {
        val groups =
            ClubTrailGroups.of(
                listOf(
                    trail("Corner Canyon", status = OfficialTrailState.CLOSED, updated = now - 2.days, notice = "Bridge out"),
                    trail("Oak Vista", official = OfficialTrailState.CLOSED),
                    trail("Ghost Falls", status = OfficialTrailState.OPEN, updated = now - 1.days),
                ),
                now,
                zone,
            )
        assertEquals(listOf("Corner Canyon", "Oak Vista"), groups.closed.map { it.name })
        assertEquals(listOf("Ghost Falls"), groups.open.map { it.name })
        assertEquals(AppText.named("steward_group_closed", AppText.whole(2)), groups.closedHeading)
        assertEquals("steward_no_update", name(groups.row(groups.closed[1].uri)!!.line), "no update from the club yet")
        assertEquals("text_dot_pair", name(groups.closed[0].line), "the notice's first words, then when")
    }

    @Test
    fun thePillSaysClosedAloneAndTheLineSaysUntilWhen() {
        val closed = trail("Corner Canyon", updated = now - 2.days, notice = "Bridge out")
        val row =
            ClubStewardTexts.row(
                closed.copy(
                    status = StewardStatus(OfficialTrailState.CLOSED, setAt = now - 2.days, update = update, reopensAt = now + 3.days),
                ),
                now,
                zone,
            )
        assertEquals(AppText.named("steward_closed"), row.status)
        val until = ((row.line as AppText.Named).args[0] as AppText.Named).args[0]
        assertEquals("steward_until", name(until), "the reopening date leads the line")
    }

    @Test
    fun theSheetOffersNoClosedTagSinceTheStatusSaysIt() {
        val tags = TrailStatusSheet.onTrailToggles(setOf(TrailCondition.CLOSED)).map { it.value }
        assertFalse(TrailCondition.CLOSED in tags)
        assertEquals(listOf(TrailCondition.MUDDY), TrailStatusSheet.postable(listOf(TrailCondition.CLOSED, TrailCondition.MUDDY)))
    }

    @Test
    fun aClubsOwnOpenLeavesALandManagersClosureToTheTrail() {
        val row =
            ClubStewardTexts.row(trail("Oak Vista", status = OfficialTrailState.OPEN, official = OfficialTrailState.CLOSED), now, zone)
        assertFalse(row.closed, "the pill shows what the club set; the trail page shows both")
    }

    @Test
    fun aStaffClubOfAVerifiedOrganizationMayApplyWithoutADomainOfItsOwn() {
        fun org(domain: String?) =
            OrganizationView(
                Did("did:plc:draperparks"),
                handle = Handle("draperparks.org"),
                kind = "landManager",
                domain = domain?.let(::Handle),
            )
        assertFalse(StewardshipSection(handle = "draper-crew.clubs.test").canApply)
        assertTrue(StewardshipSection(handle = "draper-crew.clubs.test", staffOf = org("draperparks.org")).canApply)
        assertFalse(
            StewardshipSection(handle = "draper-crew.clubs.test", staffOf = org(null)).canApply,
            "the organization's domain must verify",
        )
        assertEquals("steward_none_yet", name(StewardshipSection(handle = "x", staffOf = org("draperparks.org")).trailsLine(zone)))
    }

    @Test
    fun stewardshipLines() {
        assertEquals("steward_apply_needs_domain", name(ClubStewardTexts.trailsLine(null, verified = false, zone)))
        assertEquals("steward_none_yet", name(ClubStewardTexts.trailsLine(null, verified = true, zone)))
        val approved = ClubStewardshipView(ClubStewardshipState.APPROVED, trailCount = 14, decidedAt = now)
        assertEquals("text_dot_pair", name(ClubStewardTexts.trailsLine(approved, verified = true, zone)))
        val lapsed = ClubStewardshipView(ClubStewardshipState.LAPSED)
        assertEquals("steward_lapsed", name(ClubStewardTexts.trailsLine(lapsed, verified = false, zone)))
        assertEquals(AppText.count("steward_of_trails", 14), ClubStewardTexts.badge(approved))
        assertNull(ClubStewardTexts.badge(lapsed))
        // An organization's grant without its club (clubs/organization-accounts): lapsed at once, or waiting on a new club.
        val unlinked = ClubStewardshipView(ClubStewardshipState.UNLINKED)
        assertEquals("steward_unlinked", name(ClubStewardTexts.trailsLine(unlinked, verified = true, zone)))
        assertNull(ClubStewardTexts.badge(unlinked))
        val waiting = ClubStewardshipView(ClubStewardshipState.WAITING_FOR_CLUB)
        assertEquals("steward_waiting_for_club", name(ClubStewardTexts.trailsLine(waiting, verified = true, zone)))
        assertNull(ClubStewardTexts.badge(waiting))
    }

    @Test
    fun applyNeedsAVerifiedDomainAndNothingPending() {
        assertFalse(ClubStewardTexts.canApply(null, verified = false))
        assertTrue(ClubStewardTexts.canApply(null, verified = true))
        assertFalse(ClubStewardTexts.canApply(ClubStewardshipView(ClubStewardshipState.WAITING), verified = true))
        assertTrue(ClubStewardTexts.canApply(ClubStewardshipView(ClubStewardshipState.REJECTED), verified = true))
        assertFalse(ClubStewardTexts.canApply(ClubStewardshipView(ClubStewardshipState.SUSPENDED), verified = true))
    }

    @Test
    fun aQuietRowSaysSo() {
        assertEquals("steward_no_update", name(ClubStewardTexts.rowLine(null, emptyList(), null, now)))
        assertEquals("steward_no_update", name(ClubStewardTexts.rowLine("Bridge out", emptyList(), now - 31.days, now)))
        assertEquals("text_dot_pair", name(ClubStewardTexts.rowLine("Bridge out", emptyList(), now - 2.days, now)))
        assertEquals("steward_updated", name(ClubStewardTexts.rowLine(null, emptyList(), now - 2.days, now)))
    }

    @Test
    fun aClosedRowsLineLeadsWithItsReopeningDate() {
        val closing = StewardStatus(OfficialTrailState.CLOSED, setAt = now - 2.days, update = update, reopensAt = now + 3.days)
        val reopens = ClubStewardTexts.until(closing, now, zone)
        assertEquals("steward_until", name(reopens!!))
        assertNull(ClubStewardTexts.until(closing.copy(reopensAt = null), now, zone))
        val line = ClubStewardTexts.rowLine("Bridge out", emptyList(), now - 2.days, now, reopens) as AppText.Named
        assertEquals("steward_until", name(((line.args[0] as AppText.Named).args[0])))
    }

    @Test
    fun aLongNoticeIsCutToItsFirstWords() {
        assertEquals(
            "one two three four five six seven eight…",
            ClubStewardTexts.firstWords("one two three four five six seven eight nine"),
        )
        assertEquals("Bridge out", ClubStewardTexts.firstWords(" Bridge out "))
    }
}
