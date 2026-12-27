package io.github.solcott.activitytracker.data.importsave

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.activityfile.ImportSource
import io.github.solcott.activitytracker.data.account.AccountJobLauncher
import io.github.solcott.activitytracker.data.account.AccountRunner
import io.github.solcott.activitytracker.data.activity.AppTabs
import io.github.solcott.activitytracker.data.activity.QueuedSaves
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.ImportSaveEntity
import io.github.solcott.activitytracker.data.db.ImportSaveSourceEntity
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Works through an account's persisted batch saves (feed/batch-import), in whichever session graph runs it. */
interface ImportSaveRunner {
    /** Runs each of the account's saves still to run, oldest first, unless another runner has them; returns when none is left to run. */
    suspend fun runAll()
}

/**
 * The batch saves running app-wide (feed/batch-import): one runner per account at a time, whichever session graph or process entry point
 * (the screen, a background job) starts it; the picked files of saves started in this process, which reach a save before any kept handle
 * does; and why the last run of a save failed, for the screen that started it. Cancelled per account at sign-out. On the web only the
 * browser tab whose athlete picked a save's files can read them, so that tab holds the save's lock ([hold]) and the others leave it alone.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
@OptIn(ExperimentalAtomicApi::class)
@Suppress("TooManyFunctions") // One per step of a save's life: holding files, running, ending, signing out.
class ImportSaves(private val db: AppDatabase, private val keeper: SourceKeeper, private val tabs: AppTabs) : QueuedSaves {
    private val runner = AccountRunner()

    @Suppress("InjectDispatcher") // App-wide, as the saves are: a lock outlives the screen that picked the files.
    private val locks = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * The platform's way of keeping a save alive, set at startup: Android's foreground WorkManager job, iOS's background task; null runs
     * saves in this process.
     */
    var launcher: AccountJobLauncher? by runner::launcher

    /** Batch saves whose runner is working on them now, by batch id. */
    override val running: StateFlow<Set<String>>
        field = MutableStateFlow(emptySet<String>())

    /** Why each save's last run stopped short, by batch id, until it runs again. */
    val failures: StateFlow<Map<String, Throwable>>
        field = MutableStateFlow(emptyMap<String, Throwable>())

    private val picked = AtomicReference(emptyMap<String, List<ImportSource>>())

    /** The jobs holding the locks of the saves in [picked], where there are other browser tabs. */
    private val held = AtomicReference(emptyMap<String, Job>())

    /**
     * Keeps [sources], the files picked for save [batchId], for runs in this process, and the save's lock until [drop]. Called before the
     * save is written, so no other tab finds it unheld.
     */
    suspend fun hold(batchId: String, sources: List<ImportSource>) {
        picked.update { it + (batchId to sources) }
        if (!tabs.shared || batchId in held.load()) return
        val locked = CompletableDeferred<Unit>()
        val job = locks.launch {
            tabs.withLock(lockOf(batchId)) {
                locked.complete(Unit)
                awaitCancellation()
            }
        }
        job.invokeOnCompletion { locked.completeExceptionally(it ?: CancellationException("Save $batchId was let go")) }
        held.update { it + (batchId to job) }
        locked.await()
    }

    /** Whether another browser tab has the files of save [batchId], and so runs it. */
    suspend fun heldElsewhere(batchId: String): Boolean =
        tabs.shared && picked(batchId) == null && tabs.tryLock(lockOf(batchId)) { Unit } == null

    private fun lockOf(batchId: String) = "import/$batchId"

    /** The files picked for [batchId] in this process, if it was started here. */
    fun picked(batchId: String): List<ImportSource>? = picked.load()[batchId]

    /** Lets go of [batchId]'s picked files once its save is over. */
    fun drop(batchId: String) {
        picked.update { it - batchId }
        held.load()[batchId]?.cancel()
        held.update { it - batchId }
    }

    /**
     * Runs [block] holding [did]'s save lock, or returns null at once when another runner holds it: that one finishes what's queued,
     * including saves written after it started.
     */
    suspend fun <T> exclusive(did: Did, block: suspend () -> T): T? = runner.exclusive(did, block)

    /** Starts [did]'s saves: through the platform's [launcher], else [inProcess] in this app-wide scope. */
    fun launch(did: Did, inProcess: suspend () -> Unit) = runner.launch(did, inProcess)

    /** Runs [block], [did]'s saves, in this app-wide scope, until it ends or [did] signs out. */
    fun runInProcess(did: Did, block: suspend () -> Unit) = runner.runInProcess(did, block)

    /** Stops [did]'s in-process saves: the athlete signed out. */
    fun cancel(did: Did) = runner.cancel(did)

    /** Stops every in-process save, for tests. */
    fun cancelAll() {
        runner.cancelAll()
        locks.coroutineContext[Job]?.cancelChildren()
    }

    /** Marks [batchId] running; a runner calls it as it starts the save. */
    fun started(batchId: String) {
        running.update { it + batchId }
        failures.update { it - batchId }
    }

    /** Marks [batchId] no longer running, with why it stopped short if it did. */
    fun ended(batchId: String, failure: Throwable?) {
        running.update { it - batchId }
        if (failure != null) failures.update { it + (batchId to failure) }
    }

    /** Ends save [batchId]: lets go of its files and drops it. Its import stays in the upload queue with what it saved. */
    override suspend fun end(batchId: String): Unit =
        withContext(NonCancellable) {
            release(batchId)
            db.importSaves().delete(batchId)
        }

    /** Lets go of what keeps save [batchId]'s files (grants, copies, the files picked in this process), once. */
    suspend fun release(batchId: String) =
        withContext(NonCancellable) {
            val kept = db.importSaves().sources(batchId).mapNotNull { row -> row.kept() }
            if (kept.isNotEmpty()) keeper.release(batchId, kept)
            db.importSaves().clearHandles(batchId)
            drop(batchId)
        }

    /** Whether [did] has a save not yet finished, running or waiting to resume: [signedOut] would drop its unsaved activities. */
    suspend fun hasSaves(did: Did): Boolean = db.importSaves().idsOf(did.value).isNotEmpty()

    /** [did] signed out: their saves stop, and are dropped with what keeps their files (feed/batch-import). */
    suspend fun signedOut(did: Did) =
        withContext(NonCancellable) {
            cancel(did)
            db.importSaves().idsOf(did.value).forEach { end(it) }
        }

    /** Lets go of grants and copies that no save names any more: a crash between a save's end and its release. */
    suspend fun sweep() {
        keeper.sweep(db.importSaves().allSources().groupBy({ it.batchId }) { it.kept() }.mapValues { (_, kept) -> kept.filterNotNull() })
    }

    /**
     * A session for [did] started: lets go of what no save names, then [launch]es [runner] if [store] holds a save left unfinished (the app
     * was killed, or quit, mid-save). Where there can be other browser tabs, runs until cancelled instead: a save is [runner]'s once the
     * tab with its files closed without finishing it, which says that it stopped.
     */
    suspend fun resume(did: Did, store: ImportSaveStore, runner: ImportSaveRunner) {
        sweep()
        if (store.runnable().any { !tabs.shared || picked(it.batchId) != null }) launch(did) { runner.runAll() }
        if (tabs.shared) followOtherTabs(store, runner)
    }

    private suspend fun followOtherTabs(store: ImportSaveStore, runner: ImportSaveRunner) = coroutineScope {
        val followed = mutableSetOf<String>()
        store.counts.collect { saves ->
            for (save in saves) {
                val id = save.batchId
                if (save.state != ImportSaveEntity.STATE_RUNNING || picked(id) != null || !followed.add(id)) continue
                launch {
                    // Free at once if its tab is gone already, else once that tab finishes the save or closes.
                    tabs.withLock(lockOf(id)) {}
                    if (store.runnable().any { it.batchId == id }) runner.runAll()
                }
            }
        }
    }

    private fun ImportSaveSourceEntity.kept(): KeptSource? = kind?.let { kind -> handle?.let { KeptSource.of(kind, it) } }
}
