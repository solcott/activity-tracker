package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.DecodedActivity
import io.github.solcott.activitytracker.activityfile.DecodedSummary
import io.github.solcott.activitytracker.app.record.BatchSaveRunner
import io.github.solcott.activitytracker.app.record.ImportActivityEvent
import io.github.solcott.activitytracker.app.record.ImportActivityPresenter
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.SharedImportNote
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SharedFrom
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.Source
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

/** Bringing another app's shared activity into the app from the import screen (feed/formy-adoption). */
class ImportSharedActivityTest {
    private val fixture = SessionTestFixture()
    private val start = Instant.parse("2026-11-02T07:00:00Z")
    private val rkey = "3kshared"
    private val shared = "at://${fixture.did.value}/${Nsid.FORMY_ACTIVITY}/$rkey"

    /** Just a FIT header: the reader picks the decoder by the ".FIT" signature, and the fake decoder ignores the rest. */
    private val fitBytes = byteArrayOf(14, 16, 0, 0, 0, 0, 0, 0) + ".FIT".encodeToByteArray() + ByteArray(4)
    private val reader = ActivityFileReader {
        DecodedActivity(
            fileId = null,
            sessions =
                listOf(
                    DecodedSummary(
                        "running",
                        null,
                        start.toEpochMilliseconds(),
                        3000.0,
                        2900.0,
                        10_000.0,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                    ),
                ),
            laps = emptyList(),
            records = emptyList(),
        )
    }

    private fun record(file: BlobRef? = null) =
        FormyActivityRecord(
            sport = "run",
            startedAt = start,
            createdAt = start,
            title = "Lunch loop",
            distance = "9876.4",
            movingTime = 2800,
            elapsedTime = 3000,
            polyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            sources = file?.let { listOf(Source(service = "kimbia", file = it)) },
        )

    private fun serve(record: FormyActivityRecord) {
        fixture.formyRecords[rkey] = AtJson.encodeToString(FormyActivityRecord.serializer(), record)
        // No activity of ours at the rkey yet: the still-free check passes.
        fixture.activityRecordsAt[rkey] = null
    }

    private fun presenter(repos: SessionTestFixture.Repos, navigator: FakeNavigator) =
        @androidx.compose.runtime.Composable {
            ImportActivityPresenter(
                ImportActivityScreen(shared = shared),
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

    @Test
    fun aFileBackedSharedActivityIsPreviewedFromItsFileAndSavedAtItsRkey() = runTest {
        serve(record(BlobRef(ref = BlobRef.Link("bafyfitx"), mimeType = "application/octet-stream", size = fitBytes.size.toLong())))
        fixture.blobs["bafyfitx"] = fitBytes
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen(shared = shared))
        presenterTestOf(presenter(repos, navigator)) {
            val read = awaitUntil { it.preview != null && it.shared?.loading == false }
            assertNull(read.shared?.note, "read from the file")
            assertEquals("Lunch loop", read.title.text.toString(), "the record's title")
            read.eventSink(ImportActivityEvent.Save(defaultTitle = null))
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }

        val put = fixture.putRecords.single { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
        assertEquals(rkey, fixture.putRkeys[fixture.putRecords.indexOf(put)], "saved at the shared record's rkey")
        assertEquals("10000", put.getValue("distance").jsonPrimitive.content, "the file's figures")
        assertTrue(
            fixture.spacePuts.any { (_, it) -> it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY_SOURCE },
            "the attached file is kept as the original",
        )
    }

    /** feed/formy-adoption: the preview's Who sees it names the app whose public copy stays whatever is chosen. */
    @Test
    fun theVisibilityFieldsNameTheAppThatKeepsItPublic() = runTest {
        serve(record())
        fixture.servedActivity =
            ActivityView(
                uri = AtUri(shared),
                cid = Cid("bafyshared"),
                author = ProfileViewBasic(did = fixture.did, handle = Handle("alice.test")),
                record = ActivityRecord(Sport.RUN, startedAt = start, elapsedTime = 3000, createdAt = start),
                likeCount = 0,
                commentCount = 0,
                indexedAt = start,
                sharedFrom = SharedFrom(name = "Kimbia"),
            )
        val repos = fixture.repos()
        presenterTestOf(presenter(repos, FakeNavigator(ImportActivityScreen(shared = shared)))) {
            assertEquals("Kimbia", awaitUntil { it.visibility.keptPublicBy == "Kimbia" }.visibility.keptPublicBy)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSummaryOnlySharedActivityIsSavedWithItsRouteButNoTrack() = runTest {
        serve(record())
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen(shared = shared))
        presenterTestOf(presenter(repos, navigator)) {
            val read = awaitUntil { it.preview != null && it.shared?.loading == false }
            assertEquals(SharedImportNote.NoFile, read.shared?.note)
            read.eventSink(ImportActivityEvent.Save(defaultTitle = null))
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }

        val put = fixture.putRecords.single { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
        assertEquals(rkey, fixture.putRkeys[fixture.putRecords.indexOf(put)])
        assertEquals("9876", put.getValue("distance").jsonPrimitive.content, "the record's figures")
        assertNotNull(put["polyline"], "the record's route")
        assertTrue(
            fixture.spacePuts.none { (_, it) ->
                it.getValue("\$type").jsonPrimitive.content in setOf(Nsid.FEED_ACTIVITY_TRACK, Nsid.FEED_SEGMENT_TRACK)
            },
            "no times, so no track and nothing to match segments on",
        )
    }

    @Test
    fun bringingInWhatAnotherDeviceAlreadyBroughtInIsRefused() = runTest {
        serve(record())
        fixture.activityRecordsAt[rkey] = """{"${'$'}type":"${Nsid.FEED_ACTIVITY}"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen(shared = shared))
        presenterTestOf(presenter(repos, navigator)) {
            awaitUntil { it.preview != null && it.shared?.loading == false }.eventSink(ImportActivityEvent.Save(defaultTitle = null))
            assertEquals(UiError.Kind.AlreadyBroughtIn, awaitUntil { it.error != null }.error?.kind)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.putRecords.none { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY })
    }

    @Test
    fun aSharedActivityThatsGoneSaysSo() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen(shared = shared))
        presenterTestOf(presenter(repos, navigator)) {
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.ReadSharedActivity, failed.error?.kind)
            assertNull(failed.preview)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
