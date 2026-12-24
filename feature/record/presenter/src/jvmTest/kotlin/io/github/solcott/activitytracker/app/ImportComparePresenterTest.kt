package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.ByteArrayImportSource
import io.github.solcott.activitytracker.activityfile.DecodedActivity
import io.github.solcott.activitytracker.activityfile.DecodedSample
import io.github.solcott.activitytracker.activityfile.DecodedSource
import io.github.solcott.activitytracker.activityfile.DecodedSummary
import io.github.solcott.activitytracker.app.record.BatchSaveRunner
import io.github.solcott.activitytracker.app.record.CompareChannel
import io.github.solcott.activitytracker.app.record.CompareWhere
import io.github.solcott.activitytracker.app.record.DuplicateAction
import io.github.solcott.activitytracker.app.record.DuplicateCheck
import io.github.solcott.activitytracker.app.record.ImportActivityEvent
import io.github.solcott.activitytracker.app.record.ImportActivityPresenter
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.compareSide
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.io.bytestring.ByteString

/** Compare (feed/duplicate-compare): a duplicate beside what it repeats, or a recording beside the activity it's added to. */
class ImportComparePresenterTest {
    private val fixture = SessionTestFixture()
    private val start = Instant.parse("2026-09-20T07:00:00Z")

    private val ride =
        DecodedActivity(
            fileId = DecodedSource("activity", "garmin", "edge840", start.toEpochMilliseconds()),
            sessions =
                listOf(
                    DecodedSummary(
                        "cycling",
                        null,
                        start.toEpochMilliseconds(),
                        1800.0,
                        1750.0,
                        15000.0,
                        30.0,
                        null,
                        8.0,
                        140,
                        171,
                        null,
                        null,
                        null,
                    ),
                ),
            laps = emptyList(),
            records =
                (0L..2L).map { i ->
                    DecodedSample(
                        (start + (i * 60).seconds).toEpochMilliseconds(),
                        47.6 + i * 0.001,
                        -122.3,
                        null,
                        140,
                        null,
                        null,
                        null,
                        null,
                        null,
                    )
                },
        )

    /** Just a FIT header: the fake decoder ignores the rest. */
    private val bytes = ByteString(14, 16, 0, 0, 0, 0, 0, 0, '.'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'T'.code.toByte())

    private fun logged(rkey: String, from: Instant, minutes: Int) =
        ActivityView(
            uri = AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, rkey),
            cid = Cid("bafy$rkey"),
            author = ProfileViewBasic(did = fixture.did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.RIDE,
                    startedAt = from,
                    elapsedTime = minutes * 60L,
                    createdAt = Instant.parse("2026-09-21T00:00:00Z"),
                    title = "Lunch loop",
                    device = "Apple Watch",
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-09-21T00:00:00Z"),
        )

    private fun presenter(
        repos: SessionTestFixture.Repos,
        navigator: FakeNavigator,
        screen: ImportActivityScreen = ImportActivityScreen(),
        reader: ActivityFileReader = ActivityFileReader { ride },
    ) =
        @Composable {
            ImportActivityPresenter(
                screen,
                navigator,
                repos.activities,
                repos.manager,
                reader,
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(repos.saveStore, repos.saves, repos.clients, repos.activities, repos.manager, reader),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }

    private fun logAWatchRide(): ActivityView {
        val watch = logged("3kwatch", start - 2.minutes, 33)
        fixture.ownActivities = listOf(watch)
        fixture.activityRecord = AtJson.encodeToString(ActivityRecord.serializer(), watch.record)
        fixture.activityStreams = ActivityStreamData(time = listOf(0, 60), heartRate = listOf(130, 131), power = listOf(200, 210))
        return watch
    }

    @Test
    fun aSingleFilesDuplicateComparesWithTheLoggedActivityAndChoosingClosesIt() = runTest {
        val repos = fixture.repos()
        logAWatchRide()
        presenterTestOf(presenter(repos, FakeNavigator(ImportActivityScreen()))) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("Morning_Ride.FIT", bytes))
            val checked = awaitUntil { it.preview?.duplicate != null && it.duplicateCheck == DuplicateCheck.Done }
            checked.eventSink(ImportActivityEvent.OpenCompare(0))
            val opened = awaitUntil { it.compare?.loading == false }
            val compare = assertNotNull(opened.compare)
            assertEquals(CompareWhere.Log, compare.otherWhere)
            assertEquals("Lunch loop", compare.otherTitle)
            assertNotNull(compare.duplicate)
            val other = assertNotNull(compare.other)
            assertEquals("Apple Watch", other.device)
            assertEquals(listOf(CompareChannel.HEART_RATE, CompareChannel.POWER), other.channels, "from its streams")
            val file = assertNotNull(compare.file)
            assertEquals(CompareWhere.File, file.where)
            assertNotNull(file.polyline)
            assertEquals(listOf(CompareChannel.HEART_RATE), file.channels)
            assertTrue(compare.noRoute.not())
            assertNull(compare.overlapPercent, "the logged ride has no route")
            opened.eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.ImportAnyway))
            val chosen = awaitUntil { it.compare == null }
            assertEquals(DuplicateAction.ImportAnyway, chosen.preview?.duplicate?.action)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backClosesCompareBeforeLeaving() = runTest {
        val repos = fixture.repos()
        logAWatchRide()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("Morning_Ride.FIT", bytes))
            awaitUntil { it.preview?.duplicate != null && it.duplicateCheck == DuplicateCheck.Done }
                .eventSink(ImportActivityEvent.OpenCompare(0))
            awaitUntil { it.compare != null }.eventSink(ImportActivityEvent.Back)
            val closed = awaitUntil { it.compare == null }
            assertNotNull(closed.preview, "still on the import")
            closed.eventSink(ImportActivityEvent.OpenCompare(0))
            awaitUntil { it.compare != null }.eventSink(ImportActivityEvent.CloseCompare)
            awaitUntil { it.compare == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLoadShowsItsErrorRetryReadsItAgainAndChoosingStillWorks() = runTest {
        val repos = fixture.repos()
        logAWatchRide()
        fixture.failActivityStreams = true
        presenterTestOf(presenter(repos, FakeNavigator(ImportActivityScreen()))) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("Morning_Ride.FIT", bytes))
            awaitUntil { it.preview?.duplicate != null && it.duplicateCheck == DuplicateCheck.Done }
                .eventSink(ImportActivityEvent.OpenCompare(0))
            val failed = awaitUntil { it.compare?.error != null }
            val compare = assertNotNull(failed.compare)
            assertEquals(UiError.Kind.LoadActivity, compare.error?.kind)
            assertNotNull(compare.file, "the file's side still shows")
            assertNull(compare.other)
            fixture.failActivityStreams = false
            failed.eventSink(ImportActivityEvent.RetryCompare)
            val loaded = awaitUntil { it.compare?.other != null }
            assertNull(loaded.compare?.error)
            loaded.eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.Ignore))
            assertEquals(DuplicateAction.Ignore, awaitUntil { it.compare == null }.preview?.duplicate?.action)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun addingARecordingComparesWithTheActivityAndOffersNoChoice() = runTest {
        val repos = fixture.repos()
        val watch = logged("3kwatch", start - 10.minutes, 45)
        fixture.servedActivity = watch
        fixture.ownActivities = null
        fixture.activityRecord = AtJson.encodeToString(ActivityRecord.serializer(), watch.record)
        val screen = ImportActivityScreen(combineInto = watch.uri.value)
        presenterTestOf(presenter(repos, FakeNavigator(screen), screen)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("phone.FIT", bytes))
            awaitUntil { it.preview != null && it.addingTo != null }.eventSink(ImportActivityEvent.OpenCompare(0))
            val compare = assertNotNull(awaitUntil { it.compare?.loading == false }.compare)
            assertTrue(compare.addsRecording)
            assertNull(compare.duplicate)
            assertEquals("Apple Watch", compare.other?.device)
            assertEquals(emptyList<String>(), compare.other?.channels?.toList(), "no streams served")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRideRecordedTwiceInTheBatchComparesWithTheEarlierRow() = runTest {
        val repos = fixture.repos()
        val reader = ActivityFileReader { error("not FIT") }
        presenterTestOf(presenter(repos, FakeNavigator(ImportActivityScreen()), reader = reader)) {
            awaitItem()
                .eventSink(
                    ImportActivityEvent.FilesPicked(
                        listOf(
                                ByteArrayImportSource("watch.gpx", gpx("2026-09-01T09:00:00Z", minutes = 60)),
                                ByteArrayImportSource("edge.gpx", gpx("2026-09-01T08:58:00Z", minutes = 63)),
                            )
                            .toImmutableList(),
                    ),
                )
            val read = awaitUntil { it.batch != null && it.duplicateCheck == DuplicateCheck.Done }
            val rows = assertNotNull(read.batch).rows
            assertEquals(0, rows[1].duplicate?.inBatchIndex)
            read.eventSink(ImportActivityEvent.OpenCompare(1))
            val compare = assertNotNull(awaitUntil { it.compare?.loading == false }.compare)
            assertEquals(1, compare.index)
            assertEquals(CompareWhere.Batch, compare.otherWhere)
            assertEquals("edge.gpx", compare.other?.fileName)
            assertEquals(CompareWhere.Batch, compare.other?.where)
            assertTrue(assertNotNull(compare.overlapPercent) >= 95, "along the same track, rounded down")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLoggedActivityStillUploadingListsWhatItsRecordSumsUp() {
        val record =
            ActivityRecord(
                Sport.RIDE,
                startedAt = start,
                elapsedTime = 1800,
                createdAt = start,
                device = "Apple Watch",
                avgHeartRate = 130,
                avgPower = 200,
            )
        val uploading = OwnActivity(AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, "3kqueued"), cid = null, record = record)
        val side = uploading.compareSide(TimeZone.UTC, streams = null)
        assertEquals(listOf(CompareChannel.HEART_RATE, CompareChannel.POWER), side.channels)
        assertEquals(1800, side.elapsedSeconds)
    }

    /** A GPX track of [minutes] minutes from [start], a point every 10 s. */
    private fun gpx(start: String, minutes: Int): ByteArray {
        val begin = Instant.parse(start)
        return buildString {
            append("""<gpx creator="Test" version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><type>cycling</type><trkseg>""")
            repeat(minutes * 6 + 1) { i ->
                append("""<trkpt lat="${47.6 + i * 0.0001}" lon="-122.3"><time>${begin + (i * 10).seconds}</time></trkpt>""")
            }
            append("</trkseg></trk></gpx>")
        }
            .encodeToByteArray()
    }
}
