package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.activityfile.ActivityFileFormat
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.GarminJavaFitDecoder
import io.github.solcott.activitytracker.activityfile.ImportedFile
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.activityfile.readGpxTrack
import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.DraftSource
import io.github.solcott.activitytracker.data.activity.ExportFormat
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.RecordingCharts
import io.github.solcott.activitytracker.data.activity.RecordingTime
import io.github.solcott.activitytracker.data.activity.StartCorrection
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.trim.KeptSpan
import io.github.solcott.activitytracker.data.db.FeedItemEntity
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
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.location.Gpx
import io.github.solcott.activitytracker.location.LocationSample
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject

/** Moving a recording to the right time (feed/time-correction), against the fake PDS: where it's stored, and that its track goes along. */
class RecordingMoveTest {
    private val pds = FakeAthletePds()
    private val start = Instant.parse("2026-12-08T07:12:34Z")
    private val time = (0..1200 step 10).toList()

    /** 20 minutes with a point and a heart rate every 10 seconds. */
    private fun ride(at: Instant = start, sport: String = Sport.RIDE): ActivityDraft {
        val route = time.map { LocationSample(40.0 + it * 0.00005, -111.0, 1500.0, null, null, at + it.seconds) }
        return ActivityDraft(
                type = ActivityType(sport),
                title = "Loop",
                description = null,
                startedAt = at,
                elapsed = 20.minutes,
                distanceMeters = 6_600.0,
                movingSeconds = 1200,
                utcOffsetMinutes = 0,
                route = route,
                gpx = Gpx.write("Loop", sport, route).encodeToByteArray(),
                streams = ActivityStreamData(time = time, heartRate = time.map { 120 + it / 20 }),
            )
            .withVisibility(VisibilityChoice.PUBLIC)
    }

    private fun record(uri: AtUri): ActivityRecord =
        AtJson.decodeFromJsonElement(
            ActivityRecord.serializer(),
            assertNotNull(pds.stored[pds.repo]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")),
        )

    private fun view(uri: AtUri, combinedInto: AtUri? = null) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = record(uri),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = Visibility.PUBLIC,
            combinedInto = combinedInto,
        )

    private fun by(shift: Duration, offset: Int? = 0) =
        FiguresChange(start = StartCorrection(shift.inWholeMilliseconds, offset, recordedOffset = 0))

    private suspend fun FakeAthletePds.Session.saved(draft: ActivityDraft = ride()): AtUri =
        activities.publish(draft).also { outbox.drain() }

    private suspend fun FakeAthletePds.Session.queue(
        uri: AtUri,
        change: FiguresChange,
        choice: VisibilityChoice = VisibilityChoice.PUBLIC,
    ) = manager.setVisibility(view(uri), choice, ActivityChanges(figures = change, recording = RecordingCharts(null)))

    private suspend fun FakeAthletePds.Session.move(uri: AtUri, change: FiguresChange) {
        queue(uri, change)
        outbox.drain()
    }

    /** The times of the full track as its blob holds them. */
    private fun storedTrack(uri: AtUri): List<Instant> {
        val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.FEED_ACTIVITY_TRACK}/${uri.rkey}")
        val cid = stored["track"].toString().substringAfter($$""""$link":"""").substringBefore('"')
        return readGpxTrack(pds.blobs.getValue(cid)).map { it.time }
    }

    @Test
    fun aMoveKeepsWhenItWasRecordedAndRewritesNothingElse() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = record(uri)
        val track = storedTrack(uri)
        s.move(uri, by(7.hours))
        val moved = record(uri)
        assertEquals(before.copy(startedAt = start + 7.hours, recordedStart = RecordedStart(at = start, utcOffset = 0)), moved)
        assertEquals(track, storedTrack(uri), "the track keeps the clock it was recorded by")
        // From the recorded start, never from the last one: the same move again changes nothing.
        s.move(uri, by(7.hours))
        assertEquals(moved, record(uri))
        s.move(uri, by(1.hours))
        assertEquals(start + 1.hours, record(uri).startedAt)
        assertEquals(RecordedStart(at = start, utcOffset = 0), record(uri).recordedStart)
    }

    @Test
    fun aMoveCutShortAtAnyWriteMovesItOnce() = runTest {
        val hidden = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.START_TIME to Visibility.SELF))
        for (choice in listOf(VisibilityChoice.PUBLIC, hidden)) {
            for (failing in listOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS)) {
                for (stopAfter in 0..2) {
                    val s = pds.session()
                    val uri = s.saved(ride().withVisibility(choice))
                    s.queue(uri, by(7.hours, offset = 60), choice)
                    var puts = 0
                    pds.failPutsStatus = HttpStatusCode.ServiceUnavailable
                    pds.onPut = { _, _ -> if (++puts > stopAfter) pds.failPutsOf = failing }
                    if (stopAfter == 0) pds.failPutsOf = failing
                    s.outbox.drain()
                    pds.onPut = null
                    pds.failPutsOf = null
                    s.outbox.drain()
                    val whole = assertNotNull(ActivityPlaces(s.clients, Clock.System, Logger).read(uri).full)
                    val at = "$failing after $stopAfter, $choice"
                    assertEquals(start + 7.hours, whole.startedAt, at)
                    assertEquals(60, whole.utcOffset, at)
                    assertEquals(RecordedStart(at = start, utcOffset = 0), whole.recordedStart, at)
                }
            }
        }
    }

    @Test
    fun aTrimMadeMeanwhileIsKept() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.queue(uri, by(7.hours))
        // Another device cut the first minute before this one was sent.
        val key = "${Nsid.FEED_ACTIVITY}/${uri.rkey}"
        val trimmed = record(uri).copy(startedAt = start + 60.seconds, elapsedTime = 1140)
        pds.stored.getValue(pds.repo)[key] = AtJson.encodeToJsonElement(ActivityRecord.serializer(), trimmed) as JsonObject
        s.outbox.drain()
        assertEquals(start + 60.seconds + 7.hours, record(uri).startedAt)
        assertEquals(start + 60.seconds, record(uri).recordedStart?.at)
        assertEquals(1140, record(uri).elapsedTime)
    }

    @Test
    fun restoringOrPickingTheRecordedMinuteLeavesNoTrace() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = record(uri)
        s.move(uri, by(7.hours, offset = 60))
        s.move(uri, by(Duration.ZERO))
        assertEquals(before, record(uri), "by the button")

        s.move(uri, by(7.hours))
        val times = RecordingTime(record(uri), TimeZone.UTC)
        val picked = times.picked(times.saved, time = LocalTime(7, 12))
        s.move(uri, FiguresChange(start = assertNotNull(times.correction(picked))))
        assertEquals(before, record(uri), "by picking")
    }

    @Test
    fun aZoneAloneMovesNoMoment() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.move(uri, by(Duration.ZERO, offset = -420))
        assertEquals(start, record(uri).startedAt)
        assertEquals(-420, record(uri).utcOffset)
        assertEquals(RecordedStart(at = start, utcOffset = 0), record(uri).recordedStart)
    }

    @Test
    fun aHiddenStartIsMovedWhereItIsAndShowsNoMark() = runTest {
        val s = pds.session()
        val hidden = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.START_TIME to Visibility.SELF))
        val uri = s.saved(ride().withVisibility(hidden))
        s.queue(uri, by(7.hours), hidden)
        s.outbox.drain()
        assertEquals(DetailCategory.localMidnight(start, 0), record(uri).startedAt)
        assertNull(record(uri).recordedStart)
        val details =
            AtJson.decodeFromJsonElement(
                ActivityDetailsRecord.serializer(),
                pds.stored.getValue(Visibility.SELF).getValue("${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}"),
            )
        assertEquals(start + 7.hours to RecordedStart(at = start, utcOffset = 0), details.startedAt to details.recordedStart)
    }

    @Test
    fun aTitleChangedBehindAQueuedMoveKeepsIt() = runTest {
        for (choice in
            listOf(VisibilityChoice.PUBLIC, VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.START_TIME to Visibility.SELF)))) {
            val s = pds.session()
            val uri = s.saved(ride().withVisibility(choice))
            val before = view(uri)
            s.queue(uri, by(26.hours), choice)
            s.manager.edit(before, ActivityEdit("Hills", description = "", diveSite = null, media = emptyList()))
            s.outbox.drain()
            val whole = assertNotNull(ActivityPlaces(s.clients, Clock.System, Logger).read(uri).full)
            assertEquals("Hills", whole.title)
            assertEquals(start + 26.hours, whole.startedAt, "$choice")
            assertEquals(RecordedStart(at = start, utcOffset = 0), whole.recordedStart, "$choice")
        }
    }

    @Test
    fun aQueuedMoveShowsAtOnceAsItWillBeStored() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        s.db.feed().upsert(listOf(FeedItemEntity("timeline", uri.value, 0, AtJson.encodeToString(ActivityView.serializer(), before))))
        s.queue(uri, by(7.hours))
        val shown = s.feed.state.rewrites.applyTo(before).effectiveRecord()
        val listed = s.feed.localOwnActivitiesInRange(start + 6.hours, start + 8.hours).map { it.record.startedAt }
        s.outbox.drain()
        assertEquals(record(uri), shown)
        assertEquals(listOf(start + 7.hours), listed)
    }

    @Test
    fun anExportLinesUpItsTrackWithItsCharts() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.move(uri, by(7.hours))
        pds.streamsVisibility[uri.rkey!!] = Visibility.PUBLIC
        pds.streamsData[uri.rkey!!] = ActivityStreamData(time = time, heartRate = time.map { 120 + it / 20 })

        val gpx = s.exporter.export(view(uri), ExportFormat.GPX).bytes
        assertEquals(start + 7.hours, readGpxTrack(gpx).first().time)
        assertTrue("<gpxtpx:hr>120</gpxtpx:hr>" in gpx.decodeToString(), "joined by time")
        val tcx = s.exporter.export(view(uri), ExportFormat.TCX).bytes.decodeToString()
        assertTrue("2026-12-08T14:12:34" in tcx && "2026-12-08T07:12:34" !in tcx)
        val fit = s.exporter.export(view(uri), ExportFormat.FIT).bytes
        val read = ActivityFileReader(GarminJavaFitDecoder()).read(fit).single()
        assertEquals(start + 7.hours, read.startedAt)
        assertEquals(start + 7.hours, read.samples.first().time)
    }

    @Test
    fun aMovedDivesUddfHoldsTheCorrectedTime() = runTest {
        val s = pds.session()
        val uri = s.saved(ride(sport = Sport.DIVE).copy(route = emptyList(), gpx = null, distanceMeters = null))
        s.move(uri, by(7.hours))
        pds.streamsVisibility[uri.rkey!!] = Visibility.PUBLIC
        pds.streamsData[uri.rkey!!] = ActivityStreamData(time = listOf(0, 60, 120), depth = listOf(0, 1800, 0))
        val xml = s.exporter.export(view(uri), ExportFormat.UDDF).bytes.decodeToString()
        assertTrue("<datetime>2026-12-08T14:12:34</datetime>" in xml, xml.take(2_000))
    }

    /** feed/activity-export, Original file: a move leaves it as it was imported. */
    @Test
    fun aMovedRidesOriginalFileIsAsImported() = runTest {
        val s = pds.session()
        val bytes = byteArrayOf(14, 16, 0, 0, 0, 0, 0, 0) + ".FIT".encodeToByteArray() + ByteArray(64) { it.toByte() }
        val file = ImportedFile(ActivityFileFormat.FIT, gzipped = false, activities = emptyList())
        val uri = s.saved(ride().copy(source = DraftSource(requireNotNull(SourceFile.prepare(bytes, "ride.fit", file)))))
        s.move(uri, by(7.hours))
        assertContentEquals(bytes, s.exporter.original(view(uri)).bytes)
    }

    @Test
    fun aTrimOfAMovedRideCutsTheRightPartAndKeepsTheTracksClock() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.move(uri, by(7.hours))
        s.manager.trim(s.manager.loadForTrim(view(uri)), KeptSpan(300, 900))
        assertEquals(start + 7.hours + 300.seconds, record(uri).startedAt)
        assertEquals(start + 300.seconds, record(uri).recordedStart?.at)
        assertEquals(600, record(uri).elapsedTime)
        assertEquals(start + 300.seconds, storedTrack(uri).first())
        assertEquals(start + 900.seconds, storedTrack(uri).last())
        // Again, now that both moved.
        s.manager.trim(s.manager.loadForTrim(view(uri)), KeptSpan(60, 600))
        assertEquals(start + 360.seconds, record(uri).recordedStart?.at)
        assertEquals(start + 360.seconds, storedTrack(uri).first())
        s.move(uri, by(Duration.ZERO))
        assertEquals(start + 360.seconds, record(uri).startedAt)
        assertNull(record(uri).recordedStart)
    }

    @Test
    fun aMovedRideKeepsItsLineWhenItsRouteIsTrimmedAgain() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val line = assertNotNull(record(uri).polyline)
        s.move(uri, by(7.hours))
        s.routes.sweep()
        assertEquals(line, record(uri).polyline)
        assertEquals(start + 7.hours, record(uri).startedAt)
    }

    @Test
    fun clocksLinedUpRebuildTheCombinedActivity() = runTest {
        val s = pds.session()
        val watch = s.saved()
        val phone = s.saved(ride(start + 3.minutes))
        val both = s.manager.combine(view(watch), view(phone))
        s.outbox.drain()
        assertEquals(start, record(both).startedAt)
        assertEquals(23.minutes.inWholeSeconds, record(both).elapsedTime)
        assertNull(record(both).recordedStart)

        s.moveMember(phone, both, by((-3).minutes))
        assertEquals(start, record(phone).startedAt)
        assertEquals(20.minutes.inWholeSeconds, record(both).elapsedTime)
        assertEquals(RecordedStart(), record(both).recordedStart, "edited, with no one recorded start to say")
        val route = storedTrack(both)
        assertTrue(route.all { it in start..start + 20.minutes }, "the moved recording's points moved too")

        s.moveMember(phone, both, by(Duration.ZERO))
        assertNull(record(both).recordedStart)
        assertEquals(23.minutes.inWholeSeconds, record(both).elapsedTime)
    }

    @Test
    fun aMemberMovedAwayIsStillPartOfItAndAZoneAloneMarksNothing() = runTest {
        val s = pds.session()
        val watch = s.saved()
        val phone = s.saved(ride(start + 3.minutes))
        val both = s.manager.combine(view(watch), view(phone))
        s.outbox.drain()
        s.moveMember(phone, both, by(Duration.ZERO, offset = 60))
        assertNull(record(both).recordedStart)
        s.moveMember(phone, both, by(2.hours))
        assertEquals(setOf(watch, phone), record(both).combined?.members?.toSet())
        assertEquals((2.hours + 23.minutes).inWholeSeconds, record(both).elapsedTime)
    }

    @Test
    fun aMembersMoveOfflineSavesNothing() = runTest {
        val s = pds.session()
        val watch = s.saved()
        val phone = s.saved(ride(start + 3.minutes))
        val both = s.manager.combine(view(watch), view(phone))
        s.outbox.drain()
        pds.offline = true
        assertFails { s.manager.readForRebuild(view(phone, combinedInto = both)) }
        assertTrue(s.db.outbox().pending(pds.did.value).isEmpty())
    }

    private suspend fun FakeAthletePds.Session.moveMember(member: AtUri, combined: AtUri, change: FiguresChange) {
        val entry = view(member, combinedInto = combined)
        val rebuild = assertNotNull(manager.readForRebuild(entry))
        manager.setVisibility(
            entry,
            VisibilityChoice.PUBLIC,
            ActivityChanges(figures = change, rebuild = rebuild, recording = RecordingCharts(null)),
        )
        outbox.drain()
    }

    @Test
    fun aMoveAndAFigureInOneSaveBothLast() = runTest {
        val s = pds.session()
        val uri = s.saved(ride(sport = Sport.RUN))
        s.queue(uri, by(1.days))
        s.queue(uri, FiguresChange(calories = FigureEdit(480)))
        s.outbox.drain()
        assertEquals(start + 1.days, record(uri).startedAt)
        assertEquals(480, record(uri).calories)
    }

    @Test
    fun theSharedRecordTakesItsAltitudeAtTheMovedTime() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.sharePrefs.save(true)
        s.move(uri, by(7.hours))
        s.formy.queueSync(uri)
        s.outbox.drain()
        val shared = assertNotNull(pds.stored[pds.repo]?.get("${Nsid.FORMY_ACTIVITY}/${uri.rkey}")).toString()
        assertTrue("2026-12-08T14:12:34" in shared && "2026-12-08T07:12" !in shared, shared)
    }
}
