package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.ByteArrayImportSource
import io.github.solcott.activitytracker.activityfile.ImportSource
import io.github.solcott.activitytracker.app.record.BatchSaveRunner
import io.github.solcott.activitytracker.data.account.AccountJobLauncher
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.PendingWritesException
import io.github.solcott.activitytracker.data.activity.TestBrowser
import io.github.solcott.activitytracker.data.activity.UploadSource
import io.github.solcott.activitytracker.data.db.ImportSaveEntity
import io.github.solcott.activitytracker.data.db.ImportSaveItemEntity
import io.github.solcott.activitytracker.data.importsave.ImportCounts
import io.github.solcott.activitytracker.data.importsave.ImportSaveStore
import io.github.solcott.activitytracker.data.importsave.KeepNothing
import io.github.solcott.activitytracker.data.importsave.NewImportSave
import io.github.solcott.activitytracker.data.importsave.PlannedActivity
import io.github.solcott.activitytracker.data.importsave.PlannedChoices
import io.github.solcott.activitytracker.data.importsave.PlannedInto
import io.github.solcott.activitytracker.data.importsave.encodePath
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.jsonPrimitive

/**
 * A persisted batch save worked through by its runner (feed/batch-import): resumed after a run stopped anywhere, it saves only what's left,
 * each activity under its planned record key; a file it can't reopen skips its activities, one it never kept stops the save, and a
 * cancelled save stops between activities. A session's start resumes a save left unfinished.
 */
@Suppress("InjectDispatcher") // Saves run app-wide on real threads, as the app's do.
class ImportSaveRunnerTest {
    private val fixture = SessionTestFixture()
    private val files = ActivityFileReader { error("not FIT") }

    /** A GPX run of 10 minutes on day [day]. */
    private fun gpx(day: Int): ByteArray {
        val begin = Instant.parse("2026-09-${day.toString().padStart(2, '0')}T07:00:00Z")
        return buildString {
            append("""<gpx creator="Test" version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><type>running</type><trkseg>""")
            repeat(61) { i ->
                append("""<trkpt lat="${47.6 + i * 0.0001}" lon="-122.3"><time>${begin + (i * 10).seconds}</time></trkpt>""")
            }
            append("</trkseg></trk></gpx>")
        }
            .encodeToByteArray()
    }

    /** A save of one run from each of [sources], in order. */
    private fun saveOf(batchId: String, sources: List<ImportSource>, choicesJson: String = PlannedChoices().encode()) =
        NewImportSave(
            batchId,
            UploadSource.Files("day1.gpx", sources.size),
            sources,
            sources.indices.map { idx ->
                ImportSaveItemEntity(
                    batchId,
                    position = idx,
                    batchIndex = idx,
                    sourceIdx = idx,
                    pathJson = encodePath(emptyList()),
                    entry = 0,
                    rkey = Tid.next(),
                    planJson =
                        PlannedActivity(
                                title = "Run ${idx + 1}",
                                type = ActivityType(Sport.RUN),
                                visibility = Visibility.PUBLIC,
                                startedAt = 0,
                            )
                            .encode(),
                )
            },
            choicesJson,
        )

    private fun runs(count: Int) = (1..count).map { ByteArrayImportSource("day$it.gpx", gpx(it)) }

    private fun SessionTestFixture.Repos.runner() = BatchSaveRunner(saveStore, saves, clients, activities, manager, files)

    private fun savedRkeys(): List<String> =
        fixture.putRecords
            .filter { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
            .map { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it).title.orEmpty() }

    /** A file whose reads wait for [open], so a run can be stopped while it's read. */
    private class Gated(private val of: ImportSource, val open: CompletableDeferred<Unit>) : ImportSource by of {
        override suspend fun read(offset: Long, length: Int): ByteArray {
            open.await()
            return of.read(offset, length)
        }
    }

    @Test
    fun aRunStoppedPartwaySavesOnlyTheRestWhenResumed() = runTest {
        val repos = fixture.repos()
        val sources = runs(8)
        val gate = CompletableDeferred<Unit>()
        val save = saveOf("3kbatch", sources.mapIndexed { i, source -> if (i == 3) Gated(source, gate) else source })
        repos.saveStore.start(save)
        withContext(Dispatchers.Default) {
            val run = launch { repos.runner().runAll() }
            repos.saveStore.counts.first { it.single().done == 3 }
            // The process dies while the fourth file is read.
            run.cancel()
            run.join()
        }
        // A new process reopens the files.
        repos.saves.hold("3kbatch", sources)
        withContext(Dispatchers.Default) { repos.runner().runAll() }

        assertNull(repos.saveStore.save("3kbatch"), "a finished save is dropped")
        assertEquals(setOf(ImportCounts(8, 0)), setOfNotNull(repos.saveStore.importCounts("3kbatch")))
        val rkeys = repos.saveStore.savedUris("3kbatch").map { it.rkey }
        assertEquals(save.items.map { it.rkey }.toSet(), rkeys.toSet(), "each activity under its planned key, once")
        assertEquals(8, rkeys.size)
    }

    /** [saveOf] with its items combined two by two, each pair under a key chosen now. */
    private fun pairsOf(batchId: String, sources: List<ImportSource>): NewImportSave {
        val save = saveOf(batchId, sources)
        val items =
            save.items.chunked(2).flatMapIndexed { group, pair ->
                val combined = Tid.next()
                pair.map { item ->
                    val plan = PlannedActivity("Run", ActivityType(Sport.RUN), Visibility.PUBLIC, startedAt = 0, combinedRkey = combined)
                    item.copy(groupKey = group, planJson = plan.encode())
                }
            }
        return NewImportSave(save.batchId, save.source, save.sources, items, save.choicesJson)
    }

    @Test
    fun pairsLeftByAStoppedRunAreCombinedUnderTheirPlannedKeys() = runTest {
        val repos = fixture.repos()
        val sources = (1..3).flatMap { day -> List(2) { ByteArrayImportSource("day$day-$it.gpx", gpx(day)) } }
        val gate = CompletableDeferred<Unit>()
        val save = pairsOf("3kbatchaaaaaa", sources.mapIndexed { i, source -> if (i == 3) Gated(source, gate) else source })
        repos.saveStore.start(save)
        withContext(Dispatchers.Default) {
            val run = launch { repos.runner().runAll() }
            repos.saveStore.counts.first { it.single().done == 2 }
            // The process dies while the second pair is read.
            run.cancel()
            run.join()
        }
        repos.saves.hold("3kbatchaaaaaa", sources)
        withContext(Dispatchers.Default) { repos.runner().runAll() }

        assertNull(repos.saveStore.save("3kbatchaaaaaa"), "a finished save is dropped")
        assertEquals(emptyList(), fixture.putRecords, "nothing waited for an upload")
        withContext(Dispatchers.Default) { repos.pacer.runUntilIdleOrPaused() }
        val records =
            fixture.putRecords
                .filter { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
                .map { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it) }
        val members = records.mapNotNull { it.combined }.map { combined -> combined.members.map { it.rkey } }
        assertEquals(save.items.chunked(2).map { pair -> pair.map { it.rkey } }, members, "each pair combined once, under planned keys")
        assertEquals(6, records.count { it.combined == null }, "each activity once")
    }

    @Test
    fun aCombineWaitingOnTheLoggedActivityHoldsUpNothingElse() = runTest {
        val repos = fixture.repos()
        val ride = Tid.next()
        // An import the athlete paused left the logged activity's last change queued.
        repos.uploads.pauseImports()
        val start = Instant.parse("2026-09-01T07:00:00Z")
        val draft = ActivityDraft(ActivityType(Sport.RUN), "Logged", null, start, 600.seconds, rkey = ride)
        repos.activities.publishBatch(flowOf(draft), drain = false)
        val record = ActivityRecord(sport = Sport.RUN, title = "Logged", startedAt = start, elapsedTime = 600, createdAt = start)
        val into = PlannedInto(AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, ride), Cid("bafyride"), record, Visibility.PUBLIC)
        val save = saveOf("3kbatch", runs(3))
        val items =
            save.items.mapIndexed { i, item ->
                val plan =
                    PlannedActivity(
                        "Run",
                        ActivityType(Sport.RUN),
                        Visibility.PUBLIC,
                        startedAt = 0,
                        into = into,
                        combinedRkey = Tid.next(),
                    )
                if (i == 0) item.copy(groupKey = 0, planJson = plan.encode()) else item
            }
        repos.saveStore.start(NewImportSave(save.batchId, save.source, save.sources, items, save.choicesJson))

        withContext(Dispatchers.Default) { repos.runner().runAll() }

        assertEquals(
            items.drop(1).map { it.rkey }.toSet(),
            repos.saveStore.savedUris("3kbatch").map { it.rkey }.toSet(),
            "the rest are saved",
        )
        assertEquals(listOf(items.first().rkey), repos.saveStore.pending("3kbatch").map { it.rkey }, "the copy is left to save again")
        assertTrue(repos.saves.failures.value["3kbatch"] is PendingWritesException)

        repos.uploads.resumeImports()
        fixture.activityRecordsAt[ride] = AtJson.encodeToString(ActivityRecord.serializer(), record)
        withContext(Dispatchers.Default) { repos.runner().runAll() }
        assertNull(repos.saveStore.save("3kbatch"), "saved once the change is sent")
        assertEquals(ImportCounts(3, 0), repos.saveStore.importCounts("3kbatch"))
    }

    @Test
    fun aSessionStartResumesASaveLeftInTheDatabase() = runTest {
        val repos = fixture.repos()
        val sources = runs(4)
        val save = saveOf("3kbatch", sources)
        repos.saveStore.start(save)
        // The app was killed before the save ran; the next launch reopens the files and starts a session.
        repos.saves.hold("3kbatch", sources)
        val launched = mutableListOf<Did>()
        repos.saves.launcher = AccountJobLauncher { did, inProcess ->
            launched += did
            repos.saves.runInProcess(did, inProcess)
        }

        repos.saves.resume(repos.saveStore.account, repos.saveStore, repos.runner())
        withContext(Dispatchers.Default) { withTimeout(30.seconds) { repos.saveStore.counts.first { it.isEmpty() } } }

        assertEquals(listOf(repos.saveStore.account), launched, "handed to the platform's launcher, once")
        assertEquals(save.items.map { it.rkey }.toSet(), repos.saveStore.savedUris("3kbatch").map { it.rkey }.toSet())
    }

    @Test
    fun aSessionStartWithNothingLeftLaunchesNothing() = runTest {
        val repos = fixture.repos()
        val launched = mutableListOf<Did>()
        repos.saves.launcher = AccountJobLauncher { did, _ -> launched += did }

        repos.saves.resume(repos.saveStore.account, repos.saveStore, repos.runner())

        assertEquals(emptyList(), launched)
    }

    @Test
    fun aFileNeverKeptStopsTheSaveWithWhatItSaved() = runTest {
        val repos = fixture.repos()
        repos.saveStore.start(saveOf("3kbatch", runs(4)))
        // A new process (a reloaded web page) has no picked files, and nothing kept them.
        repos.saves.drop("3kbatch")
        withContext(Dispatchers.Default) { repos.runner().runAll() }

        assertEquals(ImportSaveEntity.STATE_STOPPED, repos.saveStore.save("3kbatch")?.state)
        val counts = repos.saveStore.counts.first().single()
        assertEquals(0 to 4, counts.done to counts.total)
        assertEquals(emptyList(), savedRkeys())
    }

    /** A browser tab over [repos]' database, with the files picked in it alone. */
    private inner class Tab(repos: SessionTestFixture.Repos, browser: TestBrowser) {
        val saves = testImportSaves(repos.db, browser.tab())
        val store = ImportSaveStore(repos.db, repos.clients, KeepNothing, saves, Clock.System)
        val runner = BatchSaveRunner(store, saves, repos.clients, repos.activities, repos.manager, files)

        suspend fun open() = saves.resume(store.account, store, runner)

        fun close() = saves.cancelAll()
    }

    @Test
    fun aTabOpenedMidSaveLeavesTheSaveToTheTabWithItsFiles() = runTest {
        val repos = fixture.repos()
        val browser = TestBrowser()
        val first = Tab(repos, browser)
        val second = Tab(repos, browser)
        val gate = CompletableDeferred<Unit>()
        first.store.start(saveOf("3kbatch", runs(4).mapIndexed { i, source -> if (i == 2) Gated(source, gate) else source }))
        withContext(Dispatchers.Default) {
            val saving = launch { first.runner.runAll() }
            first.store.counts.first { it.single().done == 2 }
            val following = launch { second.open() }
            second.runner.runAll()
            assertEquals(ImportSaveEntity.STATE_RUNNING, second.store.save("3kbatch")?.state, "the second tab has no files to save it from")

            // What the second tab imports is its own to save, whatever the first is doing.
            second.store.start(saveOf("3kother", runs(1)))
            first.runner.runAll()
            second.runner.runAll()
            assertEquals(ImportCounts(1, 0), second.store.importCounts("3kother"))

            gate.complete(Unit)
            saving.join()
            following.cancel()
        }
        assertNull(first.store.save("3kbatch"), "a finished save is dropped")
        assertEquals(ImportCounts(4, 0), first.store.importCounts("3kbatch"))
    }

    @Test
    fun aTabClosedMidSaveIsReportedByTheOneStillOpen() = runTest {
        val repos = fixture.repos()
        val browser = TestBrowser()
        val first = Tab(repos, browser)
        val second = Tab(repos, browser)
        val gate = CompletableDeferred<Unit>()
        first.store.start(saveOf("3kbatch", runs(4).mapIndexed { i, source -> if (i == 2) Gated(source, gate) else source }))
        withContext(Dispatchers.Default) {
            val following = launch { second.open() }
            val saving = launch { first.runner.runAll() }
            first.store.counts.first { it.single().done == 2 }
            saving.cancelAndJoin()
            first.close()
            val stopped = withTimeout(30.seconds) { second.store.counts.first { it.single().state == ImportSaveEntity.STATE_STOPPED } }
            assertEquals(2 to 4, stopped.single().let { it.done to it.total })
            following.cancel()
            second.close()
        }
    }

    @Test
    fun aSaveThatKeepsFailingHoldsBackNoLaterSave() = runTest {
        val repos = fixture.repos()
        // Its choices can't be read, however often it runs.
        repos.saveStore.start(saveOf("3kafailing", runs(1), choicesJson = "{"))
        val later = saveOf("3kblater", runs(2))
        repos.saveStore.start(later)
        withContext(Dispatchers.Default) { repos.runner().runAll() }

        assertEquals(ImportSaveEntity.STATE_RUNNING, repos.saveStore.save("3kafailing")?.state, "the failing save stays to run again")
        assertNull(repos.saveStore.save("3kblater"), "the later save ran to its end")
        assertEquals(later.items.map { it.rkey }.toSet(), repos.saveStore.savedUris("3kblater").map { it.rkey }.toSet())
    }

    @Test
    fun aCancelledSaveStopsBetweenActivities() = runTest {
        val repos = fixture.repos()
        val sources = runs(4)
        val gate = CompletableDeferred<Unit>()
        repos.saveStore.start(saveOf("3kbatch", sources.mapIndexed { i, source -> if (i == 2) Gated(source, gate) else source }))
        withContext(Dispatchers.Default) {
            val run = launch { repos.runner().runAll() }
            repos.saveStore.counts.first { it.single().done == 2 }
            repos.saveStore.cancel("3kbatch")
            gate.complete(Unit)
            run.join()
        }

        assertNull(repos.saveStore.save("3kbatch"), "a cancelled save is dropped")
        assertEquals(2, repos.saveStore.savedUris("3kbatch").size, "the two saved stay")
    }
}
