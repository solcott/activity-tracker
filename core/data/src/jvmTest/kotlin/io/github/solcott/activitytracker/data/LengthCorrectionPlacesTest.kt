package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.LengthEdits
import io.github.solcott.activitytracker.data.activity.LengthsChange
import io.github.solcott.activitytracker.data.activity.RecordingCharts
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.trim.KeptSpan
import io.github.solcott.activitytracker.data.db.UploadItemEntity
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
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Where a recorded swim's corrected lengths are stored, and what is worked out again from them (feed/length-editor). */
class LengthCorrectionPlacesTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:34Z")
    private val lengths = List(20) { Length(start = it * 30, elapsed = 30, stroke = "freestyle", strokes = 18) }

    /** 500 m in a 25 m pool in 10:00, in two laps. */
    private val charts =
        (0..600 step 10).toList().let { time ->
            ActivityStreamData(
                time = time,
                distance = time.map { it * 50_000 / 600 },
                speed = time.map { 833 },
                laps = List(2) { Lap(start = it * 300, elapsed = 300, moving = 300, distance = 250, avgSpeed = 833) },
                lengths = lengths,
            )
        }

    private fun swim(at: Instant = start) =
        ActivityDraft(
                type = ActivityType(Sport.SWIM, SubSport.POOL),
                title = "Lengths",
                description = null,
                startedAt = at,
                elapsed = 10.minutes,
                distanceMeters = 500.0,
                movingSeconds = 600,
                poolLengthCentimeters = 2_500,
                streams = charts,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun record(uri: AtUri, place: String = repo): ActivityRecord? =
        pds.stored[place]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")?.let { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it) }

    private fun details(uri: AtUri, tier: String): ActivityDetailsRecord? =
        pds.stored[tier]?.get("${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}")?.let {
            AtJson.decodeFromJsonElement(ActivityDetailsRecord.serializer(), it)
        }

    private fun view(uri: AtUri, combinedInto: AtUri? = null, visibility: String = Visibility.PUBLIC) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = requireNotNull(record(uri, if (visibility == Visibility.PUBLIC) repo else visibility)),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
            combinedInto = combinedInto,
        )

    private suspend fun FakeAthletePds.Session.saved(draft: ActivityDraft = swim()): AtUri =
        activities.publish(draft).also { outbox.drain() }

    private fun FakeAthletePds.Session.places() = ActivityPlaces(clients, Clock.System, Logger)

    private suspend fun FakeAthletePds.Session.stored(uri: AtUri): ActivityStreamData = assertNotNull(places().read(uri).data)

    private suspend fun FakeAthletePds.Session.correct(
        uri: AtUri,
        change: LengthsChange,
        choice: VisibilityChoice = VisibilityChoice.PUBLIC,
    ) =
        manager.setVisibility(
            view(uri),
            choice,
            ActivityChanges(figures = FiguresChange(lengths = change), recording = RecordingCharts(feed.streams(uri))),
        )

    private fun split(at: Int = 3, pool: Int = 2_500) = LengthsChange(LengthEdits.split(lengths, at, 2), pool, lengths)

    private val asRecorded = LengthsChange(lengths, 2_500, lengths)

    private fun title(value: String) = ActivityEdit(value, description = "", diveSite = null, media = emptyList())

    @Test
    fun aSplitIsStoredWithWhatWasRecordedAndRestoreBringsItBack() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = assertNotNull(record(uri))
        s.correct(uri, split())
        s.outbox.drain()
        val stored = assertNotNull(record(uri))
        assertEquals(listOf(525L, 500L, 21L), listOf(stored.distance, stored.recordedDistance, stored.lengthCount?.toLong()))
        assertEquals(listOf("lengths"), stored.typedFigures)
        assertEquals(lengths, s.stored(uri).recordedLengths)
        assertEquals(52_500, s.stored(uri).distance?.last())
        assertEquals(listOf(275, 250), s.stored(uri).laps?.map { it.distance })
        s.correct(uri, asRecorded)
        s.outbox.drain()
        val back = assertNotNull(record(uri))
        assertEquals(lengths, s.stored(uri).lengths)
        assertNull(s.stored(uri).recordedLengths)
        assertEquals(
            listOf(before.distance, before.movingTime, before.poolLength, before.lengthCount, before.typedFigures, before.recordedDistance),
            listOf(back.distance, back.movingTime, back.poolLength, back.lengthCount, back.typedFigures, back.recordedDistance),
        )
    }

    @Test
    fun aPoolAloneChangesTheRecordAndTheCharts() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.correct(uri, LengthsChange(lengths, 5_000, lengths))
        s.outbox.drain()
        val stored = assertNotNull(record(uri))
        assertEquals(
            listOf<Any?>(1_000L, 500L, 5_000, 2_500),
            stored.run { listOf(distance, recordedDistance, poolLength, recordedPoolLength) },
        )
        assertEquals(100_000, s.stored(uri).distance?.last())
        assertNull(s.stored(uri).recordedLengths)
    }

    @Test
    fun aMoveCutShortAtAnyWriteEndsTheSame() = runTest {
        // Speed at Only me, so the streams are in two places and a stop falls between them.
        val choice = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.SPEED to Visibility.SELF))
        val removed = LengthsChange(LengthEdits.remove(lengths, 3), 5_000, lengths)
        for (change in listOf(LengthsChange(lengths, 5_000, lengths), removed)) {
            val clean = pds.session()
            val whole = clean.saved(swim().withVisibility(choice))
            clean.correct(whole, change, choice)
            clean.outbox.drain()
            val wanted = assertNotNull(clean.places().read(whole).full)
            val data = clean.stored(whole)
            for (failing in listOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_STREAMS, Nsid.FEED_ACTIVITY_DETAILS)) {
                for (stopAfter in 0..3) {
                    val s = pds.session()
                    val uri = s.saved(swim().withVisibility(choice))
                    s.correct(uri, change, choice)
                    var puts = 0
                    pds.failPutsStatus = HttpStatusCode.ServiceUnavailable
                    pds.onPut = { _, _ -> if (++puts > stopAfter) pds.failPutsOf = failing }
                    if (stopAfter == 0) pds.failPutsOf = failing
                    s.outbox.drain()
                    pds.onPut = null
                    pds.failPutsOf = null
                    s.outbox.drain()
                    val at = "$failing after $stopAfter"
                    assertEquals(data, s.stored(uri), at)
                    assertEquals(wanted.copy(createdAt = start), assertNotNull(s.places().read(uri).full).copy(createdAt = start), at)
                    assertNull(record(uri)?.avgSpeed, at)
                    assertEquals(0, s.db.outbox().pending(pds.did.value).size, at)
                }
            }
        }
    }

    @Test
    fun aTitleChangedBehindItKeepsBoth() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        s.correct(uri, split())
        s.manager.edit(before, title("Drills"))
        s.outbox.drain()
        val stored = assertNotNull(record(uri))
        assertEquals("Drills", stored.title)
        assertEquals(listOf(525L, 500L, 21L), listOf(stored.distance, stored.recordedDistance, stored.lengthCount?.toLong()))
        assertEquals(listOf("lengths"), stored.typedFigures)
        assertEquals(52_500, s.stored(uri).distance?.last())
    }

    @Test
    fun itShowsAtOnceAsItWillBeStored() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = view(uri)
        val read = s.feed.streams(uri)
        s.correct(uri, split(pool = 5_000))
        val shown = s.feed.state.rewrites.applyTo(before).effectiveRecord()
        val drawn = s.feed.state.localStreams.applyTo(uri, read)?.data
        s.outbox.drain()
        assertEquals(record(uri), shown)
        assertEquals(s.stored(uri), drawn)
    }

    @Test
    fun lengthsTrimmedMeanwhileStayAndTheRestIsSaved() = runTest {
        // Speed at Only me: nothing of it may reach the record the title rewrites.
        val choice = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.SPEED to Visibility.SELF))
        val s = pds.session()
        val uri = s.saved(swim().withVisibility(choice))
        val before = view(uri)
        val held = view(uri)
        val change = FiguresChange(lengths = split(), calories = FigureEdit(300))
        s.manager.setVisibility(before, choice, ActivityChanges(figures = change, recording = RecordingCharts(s.feed.streams(uri))))
        val other = pds.session()
        other.manager.trim(other.manager.loadForTrim(held), KeptSpan(0, 480))
        other.outbox.drain()
        s.manager.edit(before, title("Drills"))
        s.outbox.drain()
        val stored = assertNotNull(record(uri))
        assertEquals(listOf<Any?>("Drills", 400L, 16, null), stored.run { listOf(title, distance, lengthCount, recordedDistance) })
        assertEquals(listOf("calories"), stored.typedFigures)
        assertEquals(300, stored.calories)
        assertNull(stored.avgSpeed)
        assertNotNull(details(uri, Visibility.SELF)?.avgSpeed)
        assertEquals(lengths.take(16), s.stored(uri).lengths)
        assertNull(s.stored(uri).recordedLengths)
        val item = s.db.uploads().items(pds.did.value).first().last()
        assertEquals(listOf<Any?>(UploadItemEntity.NOTE_LENGTHS_KEPT, "Drills"), listOf(item.note, item.title))
        assertNotNull(item.finishedAt)
        assertEquals(400, s.feed.state.rewrites.applyTo(view(uri)).record.distance)
    }

    @Test
    fun aCorrectedMemberRebuildsItsCombinedActivity() = runTest {
        val s = pds.session()
        val first = s.saved()
        val second = s.saved(swim(start + 20.minutes))
        val both = s.manager.combine(view(first), view(second))
        s.outbox.drain()
        assertEquals(1_000, record(both)?.distance)
        val entry = view(first, combinedInto = both)
        val rebuild = assertNotNull(s.manager.readForRebuild(entry))
        s.manager.setVisibility(
            entry,
            VisibilityChoice.PUBLIC,
            ActivityChanges(
                figures = FiguresChange(lengths = split()),
                rebuild = rebuild,
                recording = RecordingCharts(s.feed.streams(first)),
            ),
        )
        s.outbox.drain()
        assertEquals(listOf(525L, 21L), record(first)?.run { listOf(distance, lengthCount?.toLong()) })
        val whole = assertNotNull(record(both))
        assertEquals(
            listOf<Any?>(1_025L, 41, listOf("lengths"), null),
            whole.run { listOf(distance, lengthCount, typedFigures, recordedDistance) },
        )
        assertEquals(41, s.stored(both).lengths?.size)
        assertNull(s.stored(both).recordedLengths)
    }

    /** feed/combined-activities: what a rebuild reads can't be read offline, so nothing of the correction is kept either. */
    @Test
    fun offlineAMembersCorrectionSavesNothing() = runTest {
        val s = pds.session()
        val first = s.saved()
        val both = s.manager.combine(view(first), view(s.saved(swim(start + 20.minutes))))
        s.outbox.drain()
        val before = listOf(record(first), record(both))
        pds.offline = true
        assertFails { s.manager.readForRebuild(view(first, combinedInto = both)) }
        pds.offline = false
        assertEquals(0, s.outbox.drain())
        assertEquals(before, listOf(record(first), record(both)))
        assertNull(s.stored(first).recordedLengths)
    }

    /** feed/activity-visibility: lengths left narrower than the record take the mark off it, and give it back at its tier again. */
    @Test
    fun theMarkIsOnlyBesideTheLengths() = runTest {
        val s = pds.session()
        val uri = s.saved(swim().withVisibility(VisibilityChoice(Visibility.SELF)))
        s.manager.setVisibility(
            view(uri, visibility = Visibility.SELF),
            VisibilityChoice(Visibility.SELF),
            ActivityChanges(figures = FiguresChange(lengths = split()), recording = RecordingCharts(s.feed.streams(uri))),
        )
        s.outbox.drain()
        assertEquals(listOf("lengths"), record(uri, Visibility.SELF)?.typedFigures)
        s.manager.setVisibility(view(uri, visibility = Visibility.SELF), VisibilityChoice.PUBLIC, widenCoreCharts = false)
        s.outbox.drain()
        assertEquals(listOf<Any?>(null, null), assertNotNull(record(uri)).run { listOf(typedFigures, lengthCount) })
        assertEquals(lengths, s.stored(uri).recordedLengths)
        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.SELF))
        s.outbox.drain()
        assertEquals(
            listOf<Any?>(listOf("lengths"), 21),
            assertNotNull(record(uri, Visibility.SELF)).run { listOf(typedFigures, lengthCount) },
        )
        assertEquals(lengths, s.stored(uri).recordedLengths)
    }

    @Test
    fun aTrimCutsBothLists() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.correct(uri, split())
        s.outbox.drain()
        s.manager.trim(s.manager.loadForTrim(view(uri)), KeptSpan(0, 480))
        s.outbox.drain()
        val cut = assertNotNull(record(uri))
        assertEquals(listOf<Any?>(17, 425L, 400L), cut.run { listOf(lengthCount, distance, recordedDistance) })
        assertEquals(16, s.stored(uri).recordedLengths?.size)
        s.manager.trim(s.manager.loadForTrim(view(uri)), KeptSpan(0, 90))
        s.outbox.drain()
        val gone = assertNotNull(record(uri))
        assertEquals(listOf<Any?>(3, 75L, null, null), gone.run { listOf(lengthCount, distance, recordedDistance, typedFigures) })
        assertNull(s.stored(uri).recordedLengths)
    }
}
