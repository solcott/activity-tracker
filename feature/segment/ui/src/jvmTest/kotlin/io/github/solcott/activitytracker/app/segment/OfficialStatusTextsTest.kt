package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailConditions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** What the official status says on the Conditions cards (segments/official-trail-status). */
class OfficialStatusTextsTest {
    private val now = Instant.parse("2026-11-28T16:00:00Z")
    private val zone = TimeZone.UTC
    private val checked = now - 15.minutes

    private fun status(state: String, since: Instant? = null) =
        OfficialStatus(state, since = since, checkedAt = checked, source = "Draper City")

    private fun segment(conditions: TrailConditions? = null, official: OfficialStatus? = null) =
        SegmentView(
            uri = AtUri.of(Did("did:plc:importer"), Nsid.FEED_SEGMENT, "osm-1"),
            cid = Cid("bafyseg"),
            creator = ProfileViewBasic(did = Did("did:plc:importer"), handle = Handle("importer.test")),
            record =
                SegmentRecord(
                    "Oak Vista",
                    sport = "ride",
                    line = "_p~iF~ps|U",
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                ),
            distanceMeters = 2400,
            conditions = conditions,
            officialStatus = official,
        )

    @Test
    fun closedByTheCitySinceThisMorning() {
        val since = now - 7.hours - 45.minutes
        val band = OfficialStatusTexts.band(status(OfficialTrailState.CLOSED, since), now, zone)
        assertTrue(band.closed)
        assertEquals(AppText.named("official_closed_by", AppText.written("Draper City")), band.title)
        assertEquals(
            AppText.dotted(
                AppText.named("official_since_time", AppText.Time(since.epochSeconds)),
                AppText.named("official_checked", AppText.Time(checked.epochSeconds)),
            ),
            band.detail,
        )
    }

    @Test
    fun openPerTheCityWithNoKnownStart() {
        val band = OfficialStatusTexts.band(status(OfficialTrailState.OPEN), now, zone)
        assertFalse(band.closed)
        assertEquals(AppText.named("official_open_per", AppText.written("Draper City")), band.title)
        assertEquals(AppText.named("official_checked", AppText.Time(checked.epochSeconds)), band.detail)
    }

    @Test
    fun olderStartsReadByDay() {
        assertEquals(AppText.named("official_since_yesterday"), OfficialStatusTexts.since(now - 1.days, now, zone))
        val older = OfficialStatusTexts.since(Instant.parse("2026-10-26T09:00:00Z"), now, zone)
        assertEquals("official_since_day", (older as AppText.Named).name)
    }

    @Test
    fun theBandLeadsOverRidersWhoDisagree() {
        val dry =
            TrailConditions(
                lead = TrailCondition.DRY,
                leadRiders = 2,
                riders = 2,
                latestAt = now - 1.days,
                tags = emptyList(),
                photoCount = 0,
            )
        val card = assertNotNull(TrailReportTexts.card(segment(dry, status(OfficialTrailState.CLOSED)), now, zone, canWrite = false))
        assertTrue(card.official!!.closed)
        assertEquals(AppText.named("trail_condition_dry"), card.lead, "the riders keep their own word")
    }

    @Test
    fun anOfficialStatusAloneShowsTheCard() {
        val card = assertNotNull(TrailReportTexts.card(segment(official = status(OfficialTrailState.OPEN)), now, zone, canWrite = false))
        assertEquals(AppText.named("trail_conditions_none"), card.empty)
        assertNull(TrailReportTexts.card(segment(), now, zone, canWrite = false), "nothing official, nothing reported: no card")
    }

    @Test
    fun anOfficiallyClosedRowLeadsTheTrailCard() {
        val importer = Did("did:plc:importer")
        val lone =
            GetPathConditions.SegmentConditions(
                AtUri.of(importer, Nsid.FEED_SEGMENT, "lone"),
                name = "Lone Peak",
                conditions = TrailConditions(riders = 0, tags = emptyList(), photoCount = 0),
                officialStatus = status(OfficialTrailState.CLOSED),
            )
        val card =
            assertNotNull(
                PathConditionsTexts.card(
                    GetPathConditions.Output(listOf(lone), segmentCount = 6, photoCount = 0),
                    now,
                    zone,
                    official = status(OfficialTrailState.CLOSED),
                ),
            )
        assertTrue(card.official!!.closed)
        assertNull(card.summary, "no row has reports")
        val row = card.segments.single()
        assertTrue(row.closed)
        assertFalse(row.ridersClosed)
        val closedBy = AppText.named("official_closed_by", AppText.written("Draper City"))
        assertEquals(closedBy, row.officialClosed)
        assertEquals(closedBy, card.closedLine(row.uri), "the list row says who closed it")
    }

    @Test
    fun aTrailWithOnlyAnOfficialStatusStillHasACard() {
        val card =
            PathConditionsTexts.card(
                GetPathConditions.Output(emptyList(), segmentCount = 6, photoCount = 0),
                now,
                zone,
                status(OfficialTrailState.OPEN),
            )
        assertFalse(assertNotNull(card).official!!.closed)
        assertNull(PathConditionsTexts.card(GetPathConditions.Output(emptyList(), segmentCount = 6, photoCount = 0), now, zone))
    }

    @Test
    fun aTrailWithOnlyItsOfficialPhotoHasNoCard() {
        // The AppView counts the official photo (segments/path-media) but leaves it out of the riders' photos.
        assertNull(PathConditionsTexts.card(GetPathConditions.Output(emptyList(), segmentCount = 5, photoCount = 1), now, zone))
    }
}
