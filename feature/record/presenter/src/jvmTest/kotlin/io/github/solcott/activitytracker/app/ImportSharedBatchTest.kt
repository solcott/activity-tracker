package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.app.record.BatchSaveRunner
import io.github.solcott.activitytracker.app.record.DuplicateCheck
import io.github.solcott.activitytracker.app.record.ImportActivityEvent
import io.github.solcott.activitytracker.app.record.ImportActivityPresenter
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.data.activity.UploadSource
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.data.db.ImportSaveItemEntity
import io.github.solcott.activitytracker.data.importsave.NewImportSave
import io.github.solcott.activitytracker.data.importsave.PlannedActivity
import io.github.solcott.activitytracker.data.importsave.PlannedChoices
import io.github.solcott.activitytracker.data.importsave.PlannedShared
import io.github.solcott.activitytracker.data.importsave.SHARED_SOURCE
import io.github.solcott.activitytracker.data.importsave.encodePath
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.Client
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonPrimitive

/** Bring in all: the athlete's shared workouts from other apps as a batch import (feed/formy-adoption). */
@Suppress("InjectDispatcher") // Saves run app-wide on real threads, as the app's do.
class ImportSharedBatchTest {
    private val fixture = SessionTestFixture()
    private val reader = ActivityFileReader { error("summary-only records have no file") }
    private val base = Instant.parse("2026-06-01T07:00:00Z")

    private fun startOf(day: Int) = base + day.days

    /** Another app's summary-only run on [day], at [rkey], free for bringing in. */
    private fun share(rkey: String, day: Int, app: String = KIMBIA) {
        val record =
            FormyActivityRecord(
                sport = "run",
                startedAt = startOf(day),
                createdAt = startOf(day),
                title = "Run $day",
                movingTime = 1700,
                elapsedTime = 1800,
                createdWith = Client(app),
            )
        fixture.formyRecords[rkey] = AtJson.encodeToString(FormyActivityRecord.serializer(), record)
        fixture.activityRecordsAt[rkey] = null
    }

    /** One of the athlete's own runs on [day], as the AppView serves it. */
    private fun logged(day: Int) =
        ActivityView(
            uri = AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, "3klogged$day"),
            cid = Cid("bafylogged$day"),
            author = ProfileViewBasic(did = fixture.did, handle = Handle("alice.test")),
            record = ActivityRecord(Sport.RUN, startedAt = startOf(day), elapsedTime = 30 * 60L, createdAt = startOf(day)),
            likeCount = 0,
            commentCount = 0,
            indexedAt = startOf(day),
        )

    private fun presenter(repos: SessionTestFixture.Repos, navigator: FakeNavigator) =
        @androidx.compose.runtime.Composable {
            ImportActivityPresenter(
                ImportActivityScreen(bringInAll = true),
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
                repos.runner(),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }

    private fun SessionTestFixture.Repos.runner() = BatchSaveRunner(saveStore, saves, clients, activities, manager, reader)

    private fun savedRkeys(): List<String> =
        fixture.putRecords.indices
            .filter { fixture.putRecords[it].getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
            .map { fixture.putRkeys[it] }

    @Test
    fun everySharedWorkoutIsListedAndTheOnesAlreadyHereAreFlagged() = runTest {
        repeat(120) { share("3kshared$it", day = it) }
        fixture.ownActivities = listOf(10, 50, 90).map(::logged)
        presenterTestOf(presenter(fixture.repos(), FakeNavigator(ImportActivityScreen(bringInAll = true)))) {
            val read = awaitUntil { it.batch?.rows?.size == 120 && it.duplicateCheck == DuplicateCheck.Done }
            val flagged = checkNotNull(read.batch).rows.withIndex().filter { it.value.duplicate?.existing != null }.map { it.index }
            assertEquals(listOf(10, 50, 90), flagged, "oldest first, the three logged here flagged")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun twoAppsCopiesOfOneWorkoutAreFlaggedWithinTheBatch() = runTest {
        share("3kkimbia", day = 3)
        share("3ktreeline", day = 3, app = TREELINE)
        share("3kother", day = 5)
        presenterTestOf(presenter(fixture.repos(), FakeNavigator(ImportActivityScreen(bringInAll = true)))) {
            val rows = checkNotNull(awaitUntil { it.batch?.rows?.size == 3 && it.duplicateCheck == DuplicateCheck.Done }.batch).rows
            assertEquals(0, rows[1].duplicate?.inBatchIndex, "the second app's copy repeats the first")
            assertNull(rows[2].duplicate)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun savingBringsEachInAtItsOwnRkey() = runTest {
        share("3kone", day = 1)
        share("3ktwo", day = 2)
        val repos = fixture.repos()
        presenterTestOf(presenter(repos, FakeNavigator(ImportActivityScreen(bringInAll = true)))) {
            awaitUntil { it.batch?.rows?.size == 2 && it.duplicateCheck == DuplicateCheck.Done && !it.visibility.mustChoose }
                .eventSink(ImportActivityEvent.SaveBatch(persistentMapOf()))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(setOf("3kone", "3ktwo"), savedRkeys().toSet())
        assertEquals(UploadSource.Shared(2), repos.uploads.queue.first().imports.single().source, "named by the shared workouts")
    }

    @Test
    fun aRunStoppedByAFailedReadSavesTheRestWhenResumed() = runTest {
        val rkeys = (1..4).map { "3kshared$it" }
        rkeys.forEachIndexed { i, rkey -> share(rkey, day = i + 1) }
        val good = fixture.formyRecords.getValue(rkeys[2])
        // The third can't be read: the PDS answers with something that isn't a record.
        fixture.formyRecords[rkeys[2]] = "not json"
        val repos = fixture.repos()
        repos.saveStore.start(saveOf(rkeys))
        withContext(Dispatchers.Default) { repos.runner().runAll() }
        // A batch queues its writes for the outbox to send later: what it saved is what it recorded as queued.
        assertEquals(rkeys.take(2), repos.saveStore.savedUris(BATCH).map { it.rkey }, "saved up to the failed read, which stops it")

        fixture.formyRecords[rkeys[2]] = good
        withContext(Dispatchers.Default) { repos.runner().runAll() }

        assertEquals(rkeys, repos.saveStore.savedUris(BATCH).map { it.rkey }, "the rest, each once, at its own rkey")
        assertNull(repos.saveStore.save(BATCH), "a finished save is dropped")
    }

    /** A save bringing in the shared workouts at [rkeys], one run each, as Bring in all plans it. */
    private fun saveOf(rkeys: List<String>) =
        NewImportSave(
            BATCH,
            UploadSource.Shared(rkeys.size),
            emptyList(),
            rkeys.mapIndexed { idx, rkey ->
                ImportSaveItemEntity(
                    BATCH,
                    position = idx,
                    batchIndex = idx,
                    sourceIdx = SHARED_SOURCE,
                    pathJson = encodePath(emptyList()),
                    entry = 0,
                    rkey = rkey,
                    planJson =
                        PlannedActivity(
                                title = "Run ${idx + 1}",
                                type = ActivityType(Sport.RUN),
                                visibility = Visibility.PUBLIC,
                                startedAt = startOf(idx + 1).toEpochMilliseconds(),
                                shared = PlannedShared(AtUri.of(fixture.did, Nsid.FORMY_ACTIVITY, rkey), Cid("bafyrecx")),
                            )
                            .encode(),
                )
            },
            PlannedChoices().encode(),
        )

    private companion object {
        const val KIMBIA = "https://kimbia.app/oauth/client-metadata.json"
        const val TREELINE = "https://treeline.example/oauth/client-metadata.json"
        const val BATCH = "3kbatch"
    }
}
