package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityLayout
import io.github.solcott.activitytracker.data.activity.SegmentedPolyline
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TierStreams
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.RecordingResult
import io.github.solcott.activitytracker.location.RecordingState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** The categories a new activity's form offers (`feed/detail-visibility`): those its draft has data in. */
class DraftCategoriesTest {
    private val start = Instant.parse("2026-10-14T07:00:00Z")

    private fun sample(i: Int) = LocationSample(45.0 + i * 1e-4, -122.0, 100.0, 5.0, 5.0, start + i.seconds)

    private val route = (0..4).map(::sample)

    private fun draft(type: ActivityType = ActivityType(Sport.RIDE, SubSport.MOUNTAIN)) =
        ActivityDraft(type = type, title = null, description = null, startedAt = start, elapsed = 30.minutes)

    private val mtbRide =
        draft()
            .copy(
                distanceMeters = 12_000.0,
                avgHeartRate = 150,
                avgPowerWatts = 210,
                avgCadence = 80,
                calories = 600,
                route = route,
                streams =
                    ActivityStreamData(
                        time = listOf(0, 1, 2),
                        speed = listOf(5000, 5000, 5000),
                        heartRate = listOf(150, 151, 152),
                        power = listOf(200, 210, 220),
                        cadence = listOf(80, 81, 82),
                    ),
            )

    @Test
    fun mountainBikeRideHasNoDiveOrPhysiology() {
        assertEquals(
            setOf(
                DetailCategory.START_TIME,
                DetailCategory.HEART_RATE,
                DetailCategory.POWER,
                DetailCategory.SPEED,
                DetailCategory.CALORIES,
                DetailCategory.MAP,
                DetailCategory.CADENCE,
            ),
            mtbRide.heldCategories(),
        )
        assertFalse(mtbRide.hasRunningForm)
    }

    @Test
    fun diveWithoutRouteHasNoMap() {
        val dive =
            draft(ActivityType(Sport.DIVE))
                .copy(
                    dive = ActivityDive(),
                    streams = ActivityStreamData(time = listOf(0, 1), depth = listOf(0, 500), heartRate = listOf(80, 82)),
                )
        assertEquals(setOf(DetailCategory.START_TIME, DetailCategory.DIVE, DetailCategory.HEART_RATE), dive.heldCategories())
    }

    @Test
    fun manualEntryHasStartTimeAndSpeedOnlyWithADistance() {
        val manual = draft(ActivityType(Sport.RUN)).copy(movingSeconds = 1800)
        assertEquals(setOf(DetailCategory.START_TIME), manual.heldCategories())
        assertEquals(
            setOf(DetailCategory.START_TIME, DetailCategory.SPEED),
            manual.copy(distanceMeters = 5000.0).heldCategories(),
        )
    }

    /** record/manual-entry: a pick's category is offered, and placed at its own tier, narrower than the activity or not. */
    @Test
    fun picksHoldTheirCategoriesAndGoToTheirTiers() {
        val site = AtUri("at://did:plc:importer/app.activitytracker.feed.site/osm-way-1")
        val tick =
            Tick(
                StrongRef(AtUri("at://did:plc:importer/app.activitytracker.feed.route/osm-node-1"), Cid("bafyroute")),
                result = TickResult.FLASH,
            )
        val climb = draft(ActivityType(Sport.CLIMB))
        assertEquals(setOf(DetailCategory.START_TIME), climb.heldCategories(), "no pick, nothing more")
        assertEquals(setOf(DetailCategory.START_TIME, DetailCategory.MAP), climb.copy(crag = site).heldCategories())
        assertEquals(setOf(DetailCategory.START_TIME, DetailCategory.MAP), climb.copy(venue = site).heldCategories())
        assertEquals(setOf(DetailCategory.START_TIME, DetailCategory.TICKS), climb.copy(ticks = listOf(tick)).heldCategories())

        val record = climb.copy(crag = site, venue = site, ticks = listOf(tick)).toRecord(start)
        val uri = AtUri("at://did:plc:alice/app.activitytracker.feed.activity/3kclimb")
        val tiers = mapOf(DetailCategory.MAP to Visibility.SELF, DetailCategory.TICKS to Visibility.FOLLOWERS)
        val layout = ActivityLayout.split(record, null, uri, Visibility.PUBLIC, tiers)
        assertNull(layout.record.crag)
        assertNull(layout.record.venue)
        assertNull(layout.record.ticks)
        assertEquals(site, layout.details[Visibility.SELF]?.crag?.site)
        assertEquals(site, layout.details[Visibility.SELF]?.venue?.site)
        assertEquals(listOf(tick), layout.details[Visibility.FOLLOWERS]?.ticks)
    }

    @Test
    fun aDraftWithNoPicksWritesNone() {
        val record = draft(ActivityType(Sport.CLIMB)).toRecord(start)
        assertNull(record.crag)
        assertNull(record.venue)
        assertNull(record.ticks)
    }

    @Test
    fun runningFormNamesTheCadenceCategory() {
        val run =
            draft(ActivityType(Sport.RUN))
                .copy(streams = ActivityStreamData(time = listOf(0, 1), cadence = listOf(170, 172), stanceTime = listOf(250, 248)))
        assertTrue(run.hasRunningForm)
        assertTrue(DetailCategory.CADENCE in run.heldCategories())
    }

    @Test
    fun recordingHoldsOnlyRecordedCategories() {
        val state =
            RecordingState(
                status = RecordingState.Status.Recording,
                startedAt = start,
                activeBeforeSegment = 4.seconds,
                distanceMeters = 50.0,
                movingMillis = 4_000,
            )
        val recorded = ActivityDraft.fromRecording(RecordingResult(state, start + 4.seconds, route), draft().type, null, TimeZone.UTC)
        assertTrue(ActivityDraft.RECORDED_CATEGORIES.containsAll(recorded.heldCategories()), "${recorded.heldCategories()}")
    }

    @Test
    fun agreesWithWhatPublishingWillRead() {
        val record = mtbRide.toRecord(start, polyline = SegmentedPolyline("_p~iF~ps|U_ulLnnqC", null))
        val read =
            DetailCategory.currentTiers(Visibility.PUBLIC, record, emptyList(), listOf(TierStreams(Visibility.PUBLIC, mtbRide.streams!!)))
        assertEquals(read.keys, mtbRide.heldCategories())
    }
}
