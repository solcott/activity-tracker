package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.DiveChange
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.GasEdit
import io.github.solcott.activitytracker.data.activity.RecordedTanksChange
import io.github.solcott.activitytracker.data.activity.RecordingCharts
import io.github.solcott.activitytracker.data.activity.TankEdit
import io.github.solcott.activitytracker.data.activity.TankPlace
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.Visibility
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
import kotlinx.serialization.json.jsonObject

/** Where what an athlete completes or corrects of a recorded dive is stored, however the change is sent (feed/dive-editor). */
class DiveCorrectionPlacesTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:34Z")
    private val air = ActivityDiveGas(21, helium = 0)
    private val ean32 = ActivityDiveGas(32, helium = 0)

    /** A dive computer's, with no transmitter. */
    private val computer = ActivityDive(maxDepth = 3020, avgDepth = 1450, diveNumber = 14, gases = listOf(air), site = "Blue Hole")
    private val charts =
        (0..3000 step 10).toList().let { time -> ActivityStreamData(time = time, depth = time.map { if (it in 60..2900) 1800 else 0 }) }

    private fun dive(at: Instant = start, dive: ActivityDive? = computer) =
        ActivityDraft(
                type = ActivityType(Sport.DIVE),
                title = "Dive",
                description = null,
                startedAt = at,
                elapsed = 50.minutes,
                streams = charts,
                dive = dive,
            )
            .withVisibility(VisibilityChoice.PUBLIC)

    private fun record(uri: AtUri): ActivityRecord? =
        pds.stored[repo]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")?.let { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it) }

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

    private suspend fun FakeAthletePds.Session.saved(draft: ActivityDraft = dive()): AtUri =
        activities.publish(draft).also { outbox.drain() }

    private suspend fun FakeAthletePds.Session.correct(uri: AtUri, change: DiveChange, of: ActivityView = view(uri)) =
        send(of, change, RecordingCharts(feed.streams(uri)))

    private suspend fun FakeAthletePds.Session.send(of: ActivityView, change: DiveChange, charts: RecordingCharts) =
        manager.setVisibility(of, VisibilityChoice.PUBLIC, ActivityChanges(figures = FiguresChange(dive = change), recording = charts))

    private val number = DiveChange(diveNumber = FigureEdit(212))
    private val sight = DiveChange(visibility = FigureEdit(2500))
    private val nitrox =
        DiveChange(
            recordedTanks =
                RecordedTanksChange.of(computer)
                    .with(
                        TankPlace(gas = air),
                        TankEdit(GasEdit(ean32), FigureEdit(11_100), FigureEdit(200_000), FigureEdit(60_000)),
                    ),
        )

    @Test
    fun whatIsFilledInIsStoredBesideWhatWasRecordedAndRestored() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val before = record(uri)
        s.correct(uri, number.then(sight).then(nitrox))
        s.outbox.drain()
        val stored = assertNotNull(record(uri)?.dive)
        assertEquals(listOf<Any?>(212, 14, 2500L), listOf(stored.diveNumber, stored.recorded?.diveNumber, stored.visibility))
        assertEquals(listOf(listOf(ean32), listOf(air)), listOf(stored.gases, stored.recorded?.gases))
        assertEquals(11_100, stored.tanks?.single()?.volume)
        assertNotNull(stored.rmv)
        assertEquals(listOf(3020L, 1450L), listOf(stored.maxDepth, stored.avgDepth))
        val none = FigureEdit(null)
        val cleared = RecordedTanksChange.of(stored).with(TankPlace(gas = air), TankEdit(GasEdit(), none, none, none))
        s.correct(uri, DiveChange(diveNumber = none, visibility = none, recordedTanks = cleared))
        s.outbox.drain()
        assertEquals(before, record(uri))
    }

    @Test
    fun aMoveSentTwiceEndsTheSame() = runTest {
        val s = pds.session()
        val uri = s.saved()
        s.correct(uri, number.then(nitrox))
        s.outbox.drain()
        val once = record(uri)
        s.correct(uri, number.then(nitrox))
        s.outbox.drain()
        assertEquals(once, record(uri))
        assertEquals(14, once?.dive?.recorded?.diveNumber, "the first recorded number")
    }

    @Test
    fun aValueAddedOnAnotherDeviceStays() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val opened = view(uri)
        val other = pds.session()
        other.correct(uri, sight)
        other.outbox.drain()
        s.correct(uri, number, of = opened)
        s.outbox.drain()
        val stored = assertNotNull(record(uri)?.dive)
        assertEquals(listOf<Any?>(212, 2500L), listOf(stored.diveNumber, stored.visibility))
        assertEquals(listOf(TypedDiveFigure.DIVE_NUMBER, TypedDiveFigure.VISIBILITY), stored.typedFigures)
    }

    @Test
    fun tanksRecordedAnewStayAndTheRestIsSaved() = runTest {
        val s = pds.session()
        val uri = s.saved()
        val opened = view(uri)
        val charts = RecordingCharts(s.feed.streams(uri))
        pds.offline = true
        s.send(opened, number.then(nitrox), charts)
        pds.offline = false
        // Another device imported the dive again: its computer had a transmitter.
        val now = computer.copy(tanks = listOf(ActivityDiveTank(startPressure = 210_000, endPressure = 50_000)))
        val key = "${Nsid.FEED_ACTIVITY}/${uri.rkey}"
        val changed = assertNotNull(record(uri)).copy(dive = now)
        pds.stored.getValue(repo)[key] = AtJson.encodeToJsonElement(ActivityRecord.serializer(), changed).jsonObject
        s.outbox.drain()
        val stored = assertNotNull(record(uri)?.dive)
        assertEquals(212, stored.diveNumber)
        assertEquals(now.tanks, stored.tanks)
        assertEquals(listOf(air), stored.gases)
        val item = s.db.uploads().items(pds.did.value).first().last()
        assertEquals(UploadItemEntity.NOTE_TANKS_KEPT, item.note)
        assertNotNull(item.finishedAt)
    }

    @Test
    fun aTitleAndSiteChangedAfterItKeepBoth() = runTest {
        for (first in listOf(true, false)) {
            val s = pds.session()
            val uri = s.saved(dive(at = start + if (first) 0.minutes else 120.minutes))
            val before = view(uri)
            val edit = ActivityEdit("Wall dive", description = "", diveSite = "Dean's", media = emptyList())
            if (!first) s.manager.edit(before, edit)
            s.correct(uri, number, of = before)
            if (first) s.manager.edit(before, edit)
            s.outbox.drain()
            val stored = assertNotNull(record(uri))
            assertEquals(listOf<Any?>("Wall dive", "Dean's", 212), listOf(stored.title, stored.dive?.site, stored.dive?.diveNumber))
            assertEquals(ActivityDiveRecorded(diveNumber = 14), stored.dive?.recorded)
        }
    }

    @Test
    fun aDiveWithNoSummaryIsGivenOne() = runTest {
        val s = pds.session()
        val uri = s.saved(dive(dive = null))
        s.correct(uri, sight)
        s.outbox.drain()
        assertEquals(ActivityDive(visibility = 2500, typedFigures = listOf(TypedDiveFigure.VISIBILITY)), record(uri)?.dive)
    }

    // Combined dives (feed/combined-activities)

    private suspend fun FakeAthletePds.Session.two(): Triple<AtUri, AtUri, AtUri> {
        val first = saved()
        val second = saved(dive(start, computer.copy(diveNumber = 80)))
        val both = manager.combine(view(first), view(second))
        outbox.drain()
        return Triple(first, second, both)
    }

    @Test
    fun aCompletedMemberRebuildsItsCombinedDive() = runTest {
        val s = pds.session()
        val (first, second, both) = s.two()
        val shown = assertNotNull(record(both)?.dive)
        val (used, other) = if (shown.diveNumber == 14) first to second else second to first
        val entry = view(used, combinedInto = both)
        val rebuild = assertNotNull(s.manager.readForRebuild(entry))
        val change = FiguresChange(dive = sight.then(nitrox))
        s.manager.setVisibility(
            entry,
            VisibilityChoice.PUBLIC,
            ActivityChanges(figures = change, rebuild = rebuild, recording = RecordingCharts(s.feed.streams(used))),
        )
        s.outbox.drain()
        val member = assertNotNull(record(used)?.dive)
        assertEquals(2500, member.visibility)
        assertEquals(member, record(both)?.dive, "with its marks")
        assertNull(record(other)?.dive?.typedFigures)
    }

    @Test
    fun offlineAMembersFiguresSaveNothing() = runTest {
        val s = pds.session()
        val (first, _, both) = s.two()
        val before = listOf(record(first), record(both))
        pds.offline = true
        assertFails { s.manager.readForRebuild(view(first, combinedInto = both)) }
        pds.offline = false
        assertEquals(0, s.outbox.drain())
        assertEquals(before, listOf(record(first), record(both)))
    }
}
