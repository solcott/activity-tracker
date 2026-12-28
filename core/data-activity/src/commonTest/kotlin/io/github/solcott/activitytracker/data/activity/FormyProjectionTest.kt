package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyMatch
import io.github.solcott.activitytracker.lexicon.formy.FormyRecords
import io.github.solcott.activitytracker.lexicon.formy.FormyValues
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class FormyProjectionTest {
    private val uri = AtUri.of(Did("did:plc:alice"), Nsid.FEED_ACTIVITY, "3kabc")
    private val client = "https://appview.example/oauth/client-metadata.json"

    // 6:12 AM at UTC-7 on 2026-12-08.
    private val start = Instant.parse("2026-12-08T13:12:00Z")

    private val route = (0 until 6000).map { i -> sample(40.0 + i * 0.0001, -111.0 + (i % 7) * 0.00003, altitude = 1500.0 + i % 50) }

    /** Every field our projection can carry, set. */
    private val full =
        ActivityRecord(
            sport = Sport.RUN,
            subSport = SubSport.TRAIL,
            startedAt = start,
            utcOffset = -420,
            elapsedTime = 3600,
            movingTime = 3500,
            createdAt = Instant.parse("2026-12-08T15:00:00Z"),
            title = "Morning run",
            description = "Up the canyon",
            distance = 10_250,
            elevationGain = 412,
            elevationLoss = 405,
            avgSpeed = 2_928,
            maxSpeed = 4_501,
            avgHeartRate = 152,
            maxHeartRate = 181,
            avgCadence = 86,
            maxCadence = 95,
            avgPower = 260,
            maxPower = 480,
            normalizedPower = 270,
            work = 936,
            calories = 812,
            polyline = TrackMath.encodePolyline(route.take(300)),
            device = "Forerunner 965",
        )

    private fun sample(lat: Double, lng: Double, altitude: Double? = null) =
        LocationSample(lat, lng, altitude, null, null, Instant.DISTANT_PAST)

    /** [record] published Public with [categories], read back as the athlete's repo holds it. */
    private fun publicForm(
        record: ActivityRecord = full,
        categories: Map<String, String> = emptyMap(),
        source: FormySource = FormySource.Recorded,
        track: List<LocationSample>? = null,
    ): FormyActivityRecord {
        val layout = ActivityLayout.split(record, ActivityStreamData(time = listOf(0)), uri, Visibility.PUBLIC, categories)
        val stored =
            StoredActivity(
                uri,
                Visibility.all.associateWith { tier ->
                    PlaceRecords(
                        activity = layout.record.takeIf { tier == layout.activity },
                        details = layout.details[tier],
                        streams = layout.streams[tier],
                    )
                },
            )
        return assertNotNull(FormyProjection.of(stored, source, client, track))
    }

    @Test
    fun aPublicRunCarriesItsFiguresInTheSharedUnits() {
        val r = publicForm()
        assertEquals("run", r.sport)
        assertEquals("trail", r.discipline)
        assertEquals(start, r.startedAt)
        assertNull(r.startedAtPrecision)
        assertEquals(-420L, r.utcOffsetMinutes)
        assertEquals("10250", r.distance)
        assertEquals("2.928", r.avgSpeed)
        assertEquals("4.501", r.maxSpeed)
        assertEquals("412", r.elevationGain)
        assertEquals(152L, r.metrics?.avgHeartRate)
        assertEquals("86", r.metrics?.avgCadence)
        assertEquals(270L, r.metrics?.weightedAvgPower)
        assertEquals(client, r.createdWith?.clientId)
        assertEquals("Forerunner 965", r.device?.model)
    }

    @Test
    fun aHiddenStartGivesNoonOnTheLocalDayWithNoOffset() {
        val r = publicForm(categories = mapOf(DetailCategory.START_TIME to Visibility.FOLLOWERS))
        assertEquals(Instant.parse("2026-12-08T12:00:00Z"), r.startedAt)
        assertEquals(FormyMatch.DAY, r.startedAtPrecision)
        assertNull(r.utcOffsetMinutes)
    }

    @Test
    fun aHiddenMapWritesNoRouteAltitudeOrLocation() {
        val r = publicForm(categories = mapOf(DetailCategory.MAP to Visibility.SELF), track = route)
        assertNull(r.polyline)
        assertNull(r.altitude)
        assertNull(r.location)
    }

    @Test
    fun hiddenHeartRateWritesNoHeartRate() {
        val r = publicForm(categories = mapOf(DetailCategory.HEART_RATE to Visibility.MUTUALS))
        assertNull(r.metrics?.avgHeartRate)
        assertNull(r.metrics?.maxHeartRate)
        assertEquals(260L, r.metrics?.avgPower)
    }

    @Test
    fun anImportWithAHashNamesItsFileButNeverTheFileOrAnId() {
        val hash = "a".repeat(64)
        val source = publicForm(source = FormySource.Imported(hash)).sources.orEmpty().single()
        assertEquals("file", source.service)
        assertEquals(hash, source.originalFileSha256)
        assertNull(source.file)
        assertNull(source.id)
    }

    @Test
    fun anImportWithoutAHashOrARecordingWritesNoSource() {
        assertNull(publicForm(source = FormySource.Imported(null)).sources)
        assertNull(publicForm(source = FormySource.Recorded).sources)
        assertEquals("manual", publicForm(source = FormySource.Manual).sources?.single()?.service)
    }

    @Test
    fun aLongRouteIsSimplifiedEndToEndWithOneAltitudePerPoint() {
        val r = publicForm(full.copy(polyline = TrackMath.encodePolyline(route)), track = route)
        val points = assertNotNull(TrackMath.decodePolylineOrNull(assertNotNull(r.polyline)))
        assertTrue(points.size in 2..FormyProjection.MAX_POINTS, "${points.size} points")
        assertEquals(route.first().latitude, points.first().lat, 1e-5)
        assertEquals(route.last().latitude, points.last().lat, 1e-5)
        val altitudes = assertNotNull(FormyValues.altitude(r.altitude, points.size))
        assertEquals(points.size, altitudes.size)
        assertEquals(1500, altitudes.first())
    }

    @Test
    fun aRouteBrokenIntoTooManyPiecesToFitIsLeftOutRatherThanSimplifiedForever() {
        // Over 600 pieces of three points: each simplifies to its two ends, still over the limit, so no route fits.
        val gaps = (2 until 2000 step 3).toList()
        val r = publicForm(full.copy(polyline = TrackMath.encodePolyline(route.take(2000)), polylineGaps = gaps), track = route)
        assertNull(r.polyline)
    }

    @Test
    fun aRouteWithoutATrackHasNoAltitude() {
        val r = publicForm()
        assertNotNull(r.polyline)
        assertNull(r.altitude)
    }

    @Test
    fun aVirtualRideHasNoRoute() {
        assertNull(publicForm(full.copy(sport = Sport.RIDE, subSport = SubSport.VIRTUAL)).polyline)
    }

    @Test
    fun anActivityNotInTheRepoHasNoProjection() {
        val stored = StoredActivity(uri, mapOf(Visibility.FOLLOWERS to PlaceRecords(activity = full)))
        assertNull(FormyProjection.of(stored, FormySource.Recorded, client, null))
    }

    @Test
    fun aProjectionPassesTheReadersSanitizerUnchanged() {
        val r = publicForm(source = FormySource.Imported("b".repeat(64)), track = route)
        assertEquals(r, FormyRecords.sanitize(r))
        val day = publicForm(categories = mapOf(DetailCategory.START_TIME to Visibility.SELF))
        assertEquals(day, FormyRecords.sanitize(day))
    }

    @Test
    fun aProjectionMatchesItsOwnWorkout() {
        val ours = FormyProjection.workout("3kabc", publicForm())
        val theirs = FormyProjection.workout("3kzzz", publicForm().copy(createdWith = null, title = "Their copy"))
        assertEquals(mapOf("3kzzz" to "3kabc"), FormyMatch.pairs(listOf(theirs), listOf(ours)))
    }

    /**
     * Whether a for-my record holds anything of each category. Every [DetailCategory] must be listed, so a category added later fails
     * [noCategoryNarrowerThanPublicIsShared] until it's mapped here and in the projection.
     */
    private val sharedFields: Map<String, (FormyActivityRecord) -> Boolean> =
        mapOf(
            DetailCategory.START_TIME to { it.startedAtPrecision != FormyMatch.DAY || it.utcOffsetMinutes != null },
            DetailCategory.HEART_RATE to { it.metrics?.avgHeartRate != null || it.metrics?.maxHeartRate != null },
            DetailCategory.POWER to
                {
                    it.metrics?.let { m ->
                        m.avgPower != null || m.maxPower != null || m.weightedAvgPower != null || m.totalWork != null
                    } == true
                },
            DetailCategory.SPEED to { it.avgSpeed != null || it.maxSpeed != null },
            DetailCategory.CALORIES to { it.metrics?.calories != null },
            DetailCategory.MAP to { it.polyline != null || it.altitude != null || it.location != null },
            DetailCategory.CADENCE to { it.metrics?.avgCadence != null },
            // No for-my field holds these.
            DetailCategory.PHYSIOLOGY to { false },
            DetailCategory.DIVE to { false },
            DetailCategory.GEAR to { false },
            DetailCategory.TICKS to { false },
            DetailCategory.SETS to { false },
        )

    private val unshared =
        setOf(DetailCategory.PHYSIOLOGY, DetailCategory.DIVE, DetailCategory.GEAR, DetailCategory.TICKS, DetailCategory.SETS)

    @Test
    fun everyCategoryIsMapped() {
        assertEquals(DetailCategory.all.toSet(), sharedFields.keys)
    }

    @Test
    fun noCategoryNarrowerThanPublicIsShared() {
        for (category in DetailCategory.all) {
            val holds = sharedFields.getValue(category)
            if (category !in unshared) {
                assertTrue(holds(publicForm(track = route)), "$category is shared when Public")
            }
            for (tier in Visibility.all - Visibility.PUBLIC) {
                assertFalse(holds(publicForm(categories = mapOf(category to tier), track = route)), "$category at $tier")
            }
        }
    }
}
