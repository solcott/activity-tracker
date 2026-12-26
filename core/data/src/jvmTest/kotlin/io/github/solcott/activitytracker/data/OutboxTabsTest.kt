package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.AppTabs
import io.github.solcott.activitytracker.data.activity.BulkWrites
import io.github.solcott.activitytracker.data.activity.OutboxPacer
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.db.fileDatabase
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.lexicon.Nsid
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/** Several browser tabs over one database: one uploads the queue at a time, and each shows what's left (data/outbox). */
@OptIn(ExperimentalCoroutinesApi::class)
class OutboxTabsTest {
    private val base = Instant.parse("2026-12-26T14:00:00Z")
    private val folder: Path = Files.createTempDirectory("tabs")

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun deleteDatabase() {
        folder.deleteRecursively()
    }

    private fun TestScope.clock() =
        object : Clock {
            override fun now() = base + testScheduler.currentTime.milliseconds
        }

    /** A browser's locks and channel, as its tabs see them. */
    private class Browser {
        private val locks = mutableMapOf<String, Mutex>()
        private val sent = MutableSharedFlow<Pair<AppTabs, String>>(extraBufferCapacity = 1_000)

        private val waiting = mutableListOf<AppTabs>()
        private val leads = mutableMapOf<AppTabs, (Boolean) -> Unit>()
        private var leader: AppTabs? = null

        /** The athlete switches to [tab], which takes over from the leader. */
        fun show(tab: AppTabs) = appoint(tab)

        private fun appoint(tab: AppTabs?) {
            if (tab === leader) return
            leader?.let { old -> leads[old]?.invoke(false) }
            leader = tab
            tab?.let { leads.getValue(it)(true) }
        }

        fun tab(): AppTabs =
            object : AppTabs {
                override suspend fun lead(name: String, leads: (Boolean) -> Unit): Nothing {
                    this@Browser.leads[this] = leads
                    waiting += this
                    if (leader == null) appoint(this)
                    try {
                        awaitCancellation()
                    } finally {
                        waiting -= this
                        if (leader === this) appoint(waiting.firstOrNull())
                    }
                }

                override val shared = true

                override suspend fun <T> withLock(name: String, block: suspend () -> T): T = lock(name).withLock { block() }

                override suspend fun <T : Any> tryLock(name: String, block: suspend () -> T?): T? {
                    val lock = lock(name)
                    if (!lock.tryLock()) return null
                    try {
                        return block()
                    } finally {
                        lock.unlock()
                    }
                }

                override val messages: Flow<String>
                    get() = sent.filter { (from, _) -> from !== this }.map { it.second }

                override fun send(message: String) {
                    check(sent.tryEmit(this to message))
                }
            }

        private fun lock(name: String) = locks.getOrPut(name) { Mutex() }
    }

    private class Tab(
        val tabs: AppTabs,
        val session: FakeAthletePds.Session,
        val pacer: OutboxPacer,
        val writer: OutboxWriter,
        val uploads: UploadQueue,
    ) {
        val pacing
            get() = session.clients.pacing

        suspend fun import(count: Int) = BulkWrites.run { repeat(count) { put(Nsid.FEED_ACTIVITY, "3kimport$it") } }

        suspend fun like(rkey: String = "3klike") = put(Nsid.FEED_LIKE, rkey)

        suspend fun queued() = session.db.outbox().pending(session.clients.did.value).size

        private suspend fun put(collection: String, rkey: String) =
            writer.put(collection, rkey, JsonObject.serializer(), TestRecords.minimal(collection))
    }

    private suspend fun TestScope.tab(pds: FakeAthletePds, browser: Browser): Tab {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val clock = clock()
        val tabs = browser.tab()
        val pacing = OutboxPacing(tabs)
        val clients = signedInTestSession(pds.http, did = pds.did, pacing = pacing, clock = clock, queryContext = dispatcher).clients
        val db = fileDatabase(folder.resolve("app.db").toString(), dispatcher)
        val session = FakeAthletePds.athleteSession(db, clients, clock)
        return Tab(
            tabs,
            session,
            OutboxPacer(db, clients, session.activities, clock, Logger),
            OutboxWriter(db, clients, clock),
            UploadQueue(db, clients, session.rejected, clock, testImportSaves(db)),
        )
    }

    private fun TestScope.pds() = FakeAthletePds(dispatcher = StandardTestDispatcher(testScheduler))

    private fun TestScope.open(tab: Tab): Job = backgroundScope.launch { tab.pacer.run() }

    private suspend fun until(condition: suspend () -> Boolean) {
        repeat(100_000) { if (condition()) return else delay(100.milliseconds) }
        error("It never happened")
    }

    @Test
    fun oneTabUploadsAndTheOthersSayWhatsLeft() = runTest {
        val pds = pds().apply { rateLimit = FakeRateLimit(limit = 20, resetAt = base + 1.hours, now = clock()::now) }
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        open(first)
        until { first.pacing.isUploader.value }
        open(second)

        first.import(30)
        until { second.uploads.summary.first().other + second.uploads.summary.first().imported > 0 }
        assertFalse(second.pacing.isUploader.value)
        until { second.pacing.shownPause.first() != null }
        assertEquals(first.pacing.shownPause.first(), second.pacing.shownPause.first(), "both say until when the server paused it")

        until { first.queued() == 0 }
        until { second.session.activities.pendingWrites.first() == 0 }
        assertEquals(30, pds.writes.size)
        assertEquals(30, pds.writes.toSet().size, "each write is sent once")
    }

    @Test
    fun aViewAlreadyOpenInAnotherTabFollowsTheUpload() = runTest {
        val pds = pds()
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        open(first)
        until { first.pacing.isUploader.value }
        open(second)
        val shown = mutableListOf<Int>()
        backgroundScope.launch { second.session.activities.pendingWrites.collect { shown += it } }
        until { shown == listOf(0) }

        pds.pdsUnreachable = true
        first.like()
        until { shown.last() == 1 }
        pds.pdsUnreachable = false
        until { shown.last() == 0 }

        assertEquals(1, pds.writes.size)
    }

    @Test
    fun theNextTabTakesOverWhenTheUploadingOneCloses() = runTest {
        val pds = pds().apply { rateLimit = FakeRateLimit(limit = 20, resetAt = base + 1.hours, now = clock()::now) }
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        first.import(30)
        val uploading = open(first)
        until { first.pacing.isUploader.value && first.pacing.shownPause.first() != null }
        open(second)
        assertTrue(first.queued() > 0)

        uploading.cancel()
        until { second.pacing.isUploader.value }
        until { second.queued() == 0 }

        assertEquals(30, pds.writes.toSet().size)
        assertEquals(30, pds.writes.size, "what the first tab sent isn't sent again")
    }

    @Test
    fun theTabBeingLookedAtTakesOverMidRun() = runTest {
        val pds = pds()
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        first.import(30)
        open(first)
        open(second)
        until { pds.writes.size >= 5 }

        browser.show(second.tabs)
        assertFalse(first.pacing.isUploader.value)
        assertTrue(second.pacing.isUploader.value)
        until { second.queued() == 0 }

        assertEquals(30, pds.writes.size, "the first tab finishes the write it's on, so nothing is sent twice")
        assertEquals(30, pds.writes.toSet().size)
    }

    @Test
    fun anotherTabSendsWhatTheAthleteDoesThereAndLeavesItTheImport() = runTest {
        val pds = pds()
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        // The uploader's tab is open but its pacer hasn't reached the queue: only what the second tab sends goes.
        backgroundScope.launch { first.pacing.takeTurnsUploading() }
        until { first.pacing.isUploader.value }
        second.import(3)
        second.like()

        assertEquals(0, second.session.outbox.drain())

        assertEquals(listOf("put repo ${Nsid.FEED_LIKE}/3klike"), pds.writes)
        assertEquals(3, second.queued())
    }

    @Test
    fun anImportSavedInAnotherTabWakesTheUploader() = runTest {
        val pds = pds()
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        open(first)
        until { first.pacing.isUploader.value }
        open(second)
        delay(1.minutes)

        second.import(3)
        until { first.queued() == 0 }

        assertEquals(3, pds.writes.size)
    }

    @Test
    fun pausingImportsInAnyTabStopsTheUploader() = runTest {
        val pds = pds()
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        open(first)
        until { first.pacing.isUploader.value }
        open(second)
        delay(1.minutes)

        second.uploads.pauseImports()
        until { first.pacing.importsPaused.value == true }
        first.import(3)
        delay(1.minutes)
        assertEquals(emptyList(), pds.writes)

        second.uploads.resumeImports()
        until { first.queued() == 0 }
        assertEquals(3, pds.writes.size)
    }

    @Test
    fun aTabOpenedDuringAPauseSaysSo() = runTest {
        val pds = pds().apply { rateLimit = FakeRateLimit(limit = 20, resetAt = base + 1.hours, now = clock()::now) }
        val browser = Browser()
        val first = tab(pds, browser)
        first.import(30)
        open(first)
        until { first.pacing.shownPause.first() != null }

        val second = tab(pds, browser)
        open(second)
        until { second.pacer.pausedUntil.first() != null }
        assertEquals(first.pacer.pausedUntil.first(), second.pacer.pausedUntil.first())
    }

    @Test
    fun twoTabsSendingAtOnceNeverSendAWriteTwice() = runTest {
        val pds = pds()
        val browser = Browser()
        val tabs = listOf(tab(pds, browser), tab(pds, browser))
        repeat(20) { tabs.first().like("3klike$it") }

        tabs.map { async { it.session.outbox.drain() } }.awaitAll()

        assertEquals(20, pds.writes.size)
        assertEquals(20, pds.writes.toSet().size)
    }

    @Test
    fun aWriteBeingSentInOneTabCantBeCancelledInAnother() = runTest {
        val pds = pds()
        val browser = Browser()
        val first = tab(pds, browser)
        val second = tab(pds, browser)
        second.like()
        val key = assertNotNull(second.session.db.outbox().pending(pds.did.value).single().holdKey)
        val sending = backgroundScope.launch { first.pacing.sendingAlone(key) { delay(1.hours) } }
        delay(1.seconds)

        assertFalse(second.session.rejected.discard(key))
        assertEquals(1, second.queued())

        sending.cancel()
        delay(1.seconds)
        assertTrue(second.session.rejected.discard(key))
        assertEquals(0, second.queued())
    }
}
