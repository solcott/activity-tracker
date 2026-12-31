package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.RecordingCharts
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.location.LocationSample
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Where figures typed into a recording are stored, and what a corrected distance does to its charts (feed/figure-corrections). */
class FigureCorrectionPlacesTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:34Z")
    private val time = (0..2400 step 10).toList()

    /** 8 km on a treadmill in 40:00, in four laps, with no calories. */
    private val charts =
        ActivityStreamData(
            time = time,
            distance = time.map { it * 800_000 / 2400 },
            speed = time.map { 3333 },
            laps = (0..3).map { Lap(start = it * 600, elapsed = 600, distance = 2000, avgSpeed = 3333) },
        )

    private fun run(at: Instant = start) =
        ActivityDraft(
                type = ActivityType(Sport.RUN),
                title = "Treadmill",
                description = null,
                startedAt = at,
                elapsed = 40.minutes,
                distanceMeters = 8_000.0,
                movingSeconds = 2400,
                streams = charts,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun record(uri: AtUri): ActivityRecord? =
        pds.stored[repo]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")?.let { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it) }

    private fun details(uri: AtUri, tier: String): ActivityDetailsRecord? =
        pds.stored[tier]?.get("${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}")?.let {
            AtJson.decodeFromJsonElement(ActivityDetailsRecord.serializer(), it)
        }

    private fun view(uri: AtUri, combinedInto: AtUri? = null) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = requireNotNull(record(uri)),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = Visibility.PUBLIC,
            combinedInto = combinedInto,
        )

    private suspend fun FakeAthletePds.Session.saved(draft: ActivityDraft = run()): AtUri =
        activities.publish(draft).also { outbox.drain() }

    /** Every place's streams, merged as the owner is served them. */
    private suspend fun FakeAthletePds.Session.stored(uri: AtUri): ActivityStreamData = assertNotNull(places().read(uri).data)

    private fun FakeAthletePds.Session.places() = ActivityPlaces(clients, Clock.System, Logger)

    private suspend fun FakeAthletePds.Session.correct(
        uri: AtUri,
        change: FiguresChange,
        choice: VisibilityChoice = VisibilityChoice.PUBLIC,
    ) = manager.setVisibility(view(uri), choice, ActivityChanges(figures = change, recording = RecordingCharts(null)))

    private fun meters(value: Long?) = FiguresChange(distance = FigureEdit(value))

    private fun only(category: String, tier: String) = VisibilityChoice(Visibility.PUBLIC, mapOf(category to tier))

    @Test
    fun aCorrectedDistanceRescalesTheStoredChartsAndRestoreBringsThemBack() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.correct(uri, meters(8_400))
        s.outbox.drain()
        val stored = assertNotNull(record(uri))
        assertEquals(listOf(8_400L, 8_000L), listOf(stored.distance, stored.recordedDistance))
        assertEquals(840_000, s.stored(uri).distance?.last())
        assertEquals(listOf(2100, 2100, 2100, 2100), s.stored(uri).laps?.map { it.distance })
        s.correct(uri, meters(null))
        s.outbox.drain()
        assertEquals(8_000, record(uri)?.distance)
        assertNull(record(uri)?.typedFigures)
        assertEquals(charts.distance, s.stored(uri).distance)
    }

    @Test
    fun speedKeptNarrowerIsRescaledWhereItIs() = runTest {
        val s = pds.session()
        val uri = s.saved(run().withVisibility(only(DetailCategory.SPEED, Visibility.SELF)))
        s.correct(uri, meters(8_400), only(DetailCategory.SPEED, Visibility.SELF))
        s.outbox.drain()
        val own = s.places().read(uri)
        assertEquals(840_000, own.places.getValue(Visibility.PUBLIC).streams?.distance?.last())
        assertNull(own.places.getValue(Visibility.PUBLIC).streams?.speed)
        assertEquals(3_500, own.places.getValue(Visibility.SELF).streams?.speed?.last())
        assertEquals(3_500, details(uri, Visibility.SELF)?.avgSpeed)
        assertNull(record(uri)?.avgSpeed)
    }

    @Test
    fun aHiddenFigureLeavesNoSignOfItselfInTheRepo() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val hidden = only(DetailCategory.HEART_RATE, Visibility.SELF)
        s.correct(uri, FiguresChange(avgHeartRate = FigureEdit(142)), hidden)
        s.outbox.drain()
        assertNull(record(uri)?.typedFigures)
        assertNull(record(uri)?.avgHeartRate)
        assertEquals(listOf("avgHeartRate"), details(uri, Visibility.SELF)?.typedFigures)
        s.manager.setVisibility(view(uri), VisibilityChoice.PUBLIC)
        s.outbox.drain()
        assertEquals(142 to listOf("avgHeartRate"), record(uri)?.let { it.avgHeartRate to it.typedFigures })
    }

    @Test
    fun aMoveCutShortAtAnyWriteFinishesWithTheChartsScaledOnce() = runTest {
        // Speed at Only me, so the streams are in two places and a stop falls between them.
        val choice = only(DetailCategory.SPEED, Visibility.SELF)
        for (failing in listOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_STREAMS, Nsid.FEED_ACTIVITY_DETAILS)) {
            for (stopAfter in 0..3) {
                val s = pds.session()
                val uri = s.saved(run().withVisibility(choice))
                s.correct(uri, meters(8_400), choice)
                var puts = 0
                pds.failPutsStatus = HttpStatusCode.ServiceUnavailable
                pds.onPut = { _, _ -> if (++puts > stopAfter) pds.failPutsOf = failing }
                if (stopAfter == 0) pds.failPutsOf = failing
                s.outbox.drain()
                pds.onPut = null
                pds.failPutsOf = null
                s.outbox.drain()
                val at = "$failing after $stopAfter"
                val whole = assertNotNull(s.places().read(uri).full, at)
                assertEquals(listOf(8_400L, 8_000L, 3_500L), listOf(whole.distance, whole.recordedDistance, whole.avgSpeed), at)
                assertEquals(840_000, s.stored(uri).distance?.last(), at)
                assertEquals(3_500, s.stored(uri).speed?.last(), at)
                assertEquals(0, s.db.outbox().pending(pds.did.value).size, at)
            }
        }
    }

    @Test
    fun aTrackThatArrivedSinceKeepsItsDistance() = runTest {
        val s = pds.session()
        val route = List(20) { LocationSample(40.0 + it * 0.001, -111.0, null, null, null, start + it.minutes) }
        // In `self` alone, as when the map is hidden: nothing on the record shows it.
        val hidden = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.MAP to Visibility.SELF))
        val uri = s.saved(run().copy(route = route, gpx = "<gpx/>".encodeToByteArray()).withVisibility(hidden))
        val before = record(uri)?.distance
        s.correct(uri, FiguresChange(distance = FigureEdit(9_000), calories = FigureEdit(500)), hidden)
        s.outbox.drain()
        assertEquals(before, record(uri)?.distance)
        assertEquals(500, record(uri)?.calories, "what it left out is still typed")
    }

    @Test
    fun anUnreadableDetailsRecordIsNeverTakenForAMissingFigure() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val key = "${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}"
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }[key] =
            JsonObject(mapOf("activity" to JsonPrimitive(uri.value), "avgHeartRate" to JsonPrimitive("fast")))
        s.correct(uri, FiguresChange(avgHeartRate = FigureEdit(142)))
        s.outbox.drain()
        assertNull(record(uri)?.avgHeartRate)
        assertNull(record(uri)?.typedFigures)
    }

    @Test
    fun aTitleChangedBehindAQueuedCorrectionKeepsIt() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        s.correct(uri, FiguresChange(distance = FigureEdit(8_400), calories = FigureEdit(480)))
        s.manager.edit(before, ActivityEdit("Hills", description = "", diveSite = null, media = emptyList()))
        s.outbox.drain()
        val stored = assertNotNull(record(uri))
        assertEquals("Hills", stored.title)
        assertEquals(listOf(8_400L, 8_000L, 3_500L), listOf(stored.distance, stored.recordedDistance, stored.avgSpeed))
        assertEquals(setOf("distance", "calories"), stored.typedFigures?.toSet())
        assertEquals(840_000, s.stored(uri).distance?.last())
    }

    @Test
    fun itShowsAtOnceAsItWillBeStored() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        val read = s.feed.streams(uri)
        s.manager.setVisibility(
            before,
            VisibilityChoice.PUBLIC,
            ActivityChanges(figures = meters(8_400), recording = RecordingCharts(read)),
        )
        val shown = s.feed.state.rewrites.applyTo(before).effectiveRecord()
        val drawn = s.feed.state.localStreams.applyTo(uri, read)?.data
        s.outbox.drain()
        assertEquals(record(uri), shown)
        assertEquals(s.stored(uri), drawn)
    }

    @Test
    fun aCorrectedMemberRebuildsItsCombinedActivity() = runTest {
        val s = pds.session()
        val warmUp = s.saved()
        val race = s.saved(run(start + 60.minutes))
        val both = s.manager.combine(view(race), view(warmUp))
        s.outbox.drain()
        val whole = assertNotNull(record(both)?.distance)
        val entry = view(warmUp, combinedInto = both)
        pds.offline = true
        assertFails { s.manager.readForRebuild(entry) }
        assertTrue(s.db.outbox().pending(pds.did.value).isEmpty(), "both or neither")
        pds.offline = false
        val rebuild = assertNotNull(s.manager.readForRebuild(entry))
        s.manager.setVisibility(
            entry,
            VisibilityChoice.PUBLIC,
            ActivityChanges(figures = meters(8_500), rebuild = rebuild, recording = RecordingCharts(null)),
        )
        s.outbox.drain()
        assertEquals(8_500, record(warmUp)?.distance)
        assertEquals(whole + 500, record(both)?.distance)
        assertEquals(listOf("distance"), record(both)?.typedFigures)
        assertNull(record(both)?.recordedDistance)
    }
}
