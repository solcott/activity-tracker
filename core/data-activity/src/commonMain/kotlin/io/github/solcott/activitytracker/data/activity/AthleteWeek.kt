package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable

/** The device's time zone, read each time it's needed, so a zone change shows at the next rebuild. A seam for tests. */
fun interface LocalZone {
    fun current(): TimeZone

    companion object {
        val System: LocalZone = LocalZone { TimeZone.currentSystemDefault() }
    }
}

/**
 * The signed-in athlete's week (goals/athlete-week): this week and last week, per day and in total, which every shell draws from this one
 * source. Built on the device only, from the athlete's own activities as the AppView serves them ([ActivityViews.ownViewsStartedBetween],
 * every visibility), with the outbox's activity puts and deletes laid over by rkey, so a save shows at once; nothing is sent anywhere.
 *
 * It rebuilds when [run] starts, when the outbox changes (debounced, so an import's burst rebuilds it once), once the local day changes
 * (checked at least every [DAY_CHECK], so a device that slept past midnight catches up) and on [refresh]. Only a refresh, a new week or a
 * read over a minute old asks the AppView again; otherwise the outbox is laid over the last served list. A put the outbox has just sent is
 * laid over the served list until the AppView serves it, or a read a minute later still doesn't, so the week doesn't drop back while
 * Jetstream catches up. The last served list is kept in Room for its window, so the week shows offline and on a cold start;
 * [AthleteWeekCleanup] drops it on sign-out.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // The run, the rebuild and the pieces it lays over one another.
class AthleteWeek(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val views: ActivityViews,
    private val clock: Clock,
    logger: Logger,
    private val zone: LocalZone = LocalZone.System,
) {
    private val log = logger.withTag("AthleteWeek")
    private val did: Did
        get() = clients.did

    /** The week, or null until the first build. */
    val week: StateFlow<WeekSummary?>
        field = MutableStateFlow<WeekSummary?>(null)

    private val lock = Mutex()

    /** What the AppView last served for a window (or what Room kept of it), and when it was read. */
    private var served: Served? = null

    /** The outbox's activity changes at the last build, by rkey, to tell which have since been sent. */
    private var lastPending: Map<String, Change> = emptyMap()

    /** Changes the outbox has sent that the AppView may not serve yet, by rkey, with when they left. */
    private val sent = mutableMapOf<String, Sent>()

    private val rechecks = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Keeps the week built for as long as it runs: see the class's rules. */
    @OptIn(FlowPreview::class)
    suspend fun run(): Unit = coroutineScope {
        rebuild(reread = true)
        // Room emits the current state first, which the build above already covers.
        launch {
            db.outbox().queueState(did.value).withOtherTabs(clients.pacing).drop(1).debounce(OUTBOX_DEBOUNCE).collect {
                rebuild(reread = false)
            }
        }
        // A delay's clock can stop while the device sleeps, so the day is checked against the wall clock at least every DAY_CHECK.
        launch {
            while (true) {
                delay(untilMidnight().coerceAtMost(DAY_CHECK))
                if (week.value?.today != clock.todayIn(zone.current())) rebuild(reread = false)
            }
        }
        // While a sent put waits for the AppView, ask again once the last read is stale.
        launch {
            rechecks.collectLatest {
                delay(FRESH)
                rebuild(reread = false)
            }
        }
    }

    /**
     * [rkey]'s queued change was discarded, never sent: it's no longer laid over the served week, which is built again once it has been.
     */
    suspend fun discarded(rkey: String) {
        lock.withLock {
            lastPending = lastPending - rkey
            sent.remove(rkey)
        }
        if (week.value != null) rebuild(reread = false)
    }

    /** Builds the week again from a fresh read: the feed's pull to refresh. */
    suspend fun refresh() = rebuild(reread = true)

    private suspend fun rebuild(reread: Boolean) = lock.withLock {
        val tz = zone.current()
        val now = clock.now()
        val today = clock.todayIn(tz)
        val window = Window.of(today, tz)
        val pending = pendingChanges(window)
        noteSent(pending, now)
        val current = served?.takeIf { it.window == window }
        if (reread || current == null || now - current.readAt >= FRESH) read(window, now)
        week.value = WeekSummary.build(today, tz, overlay(served?.takeIf { it.window == window }?.activities.orEmpty(), pending))
        if (sent.isNotEmpty()) rechecks.tryEmit(Unit)
    }

    private suspend fun read(window: Window, now: Instant) {
        runSuspendCatching { views.ownViewsStartedBetween(window.since, window.until) }
            .onSuccess { list ->
                val activities = list.map { WeekActivity(it.uri, it.effectiveRecord(), it.combinedInto) }
                served = Served(window, now, activities)
                settleSent(activities, now)
                runSuspendCatching { keep(Kept(window.monday, now, activities.map(KeptActivity::of))) }
                    .onFailure { e -> log.w(e) { "Couldn't keep the week" } }
            }
            .onFailure { e ->
                log.i(e) { "Couldn't read the week; showing the last one kept" }
                if (served?.window != window) served = kept(window)
            }
    }

    /** Stops laying sent changes over a read that serves them, or that was made a minute after they left and still doesn't. */
    private fun settleSent(activities: List<WeekActivity>, readAt: Instant) {
        val byRkey = activities.associateBy { it.uri.rkey }
        sent.entries.removeAll { (rkey, it) ->
            val served = byRkey[rkey]
            val caughtUp =
                when (val change = it.change) {
                    is Change.Put -> served?.record == change.activity.record
                    Change.Delete -> served == null
                }
            caughtUp || readAt - it.at >= FRESH
        }
    }

    /** Notes the changes that left the outbox since the last build as sent at [now]. */
    private fun noteSent(pending: Map<String, Change>, now: Instant) {
        for ((rkey, change) in lastPending) if (rkey !in pending) sent[rkey] = Sent(change, now)
        sent.keys.removeAll(pending.keys)
        lastPending = pending
    }

    /** [served] with the sent changes, then the queued ones, laid over it by rkey. */
    private fun overlay(served: List<WeekActivity>, pending: Map<String, Change>): List<WeekActivity> {
        val byRkey = LinkedHashMap<String, WeekActivity>()
        served.forEach { byRkey[it.uri.rkey.orEmpty()] = it }
        for ((rkey, change) in sent.mapValues { it.value.change } + pending) {
            when (change) {
                is Change.Put ->
                    byRkey[rkey] = change.activity.copy(combinedInto = byRkey[rkey]?.combinedInto ?: change.activity.combinedInto)
                Change.Delete -> byRkey.remove(rkey)
            }
        }
        return byRkey.values.toList()
    }

    /**
     * The outbox's activity changes, by rkey, in the order they were queued: the last put of each with its queued details laid over, a put
     * that starts it outside [window] counting as a delete (it leaves the week), each delete, and each edit of an entry's figures
     * (record/manual-entry). Rows of every other kind are skipped.
     */
    private suspend fun pendingChanges(window: Window): Map<String, Change> {
        val rows = db.outbox().pending(did.value)
        val details = mutableMapOf<String, MutableList<ActivityDetailsRecord>>()
        for (row in rows) {
            if (row.collection == Nsid.FEED_ACTIVITY_DETAILS && row.operation == OutboxProcessor.OP_PUT) {
                val record = row.recordJson?.let { AtJson.decodeOrNull(ActivityDetailsRecord.serializer(), it) } ?: continue
                details.getOrPut(row.rkey) { mutableListOf() } += record
            }
        }
        val changes = LinkedHashMap<String, Change>()
        for (row in rows) {
            if (row.collection != Nsid.FEED_ACTIVITY) continue
            when (row.operation) {
                OutboxProcessor.OP_DELETE -> changes[row.rkey] = Change.Delete
                OutboxProcessor.OP_PUT -> row.put(details[row.rkey].orEmpty(), window)?.let { changes[row.rkey] = it }
                ActivityMoves.KIND -> row.edited(window)?.let { changes[row.rkey] = it }
            }
        }
        return changes
    }

    /**
     * This put's change to the week: the activity as queued, or a delete when it now starts outside [window]; null when it doesn't decode.
     */
    private fun OutboxEntity.put(details: List<ActivityDetailsRecord>, window: Window): Change? {
        val own = pendingActivity(this@AthleteWeek.did) ?: return null
        return change(WeekActivity(own.uri, effectiveRecord(own.record, details)), window)
    }

    /** What this move's edit of an entry's figures does to the week; null when it changes none. */
    private fun OutboxEntity.edited(window: Window): Change? {
        val payload = payload?.let { AtJson.decodeOrNull(MovePayload.serializer(), it) }
        return payload?.edited?.let { change(WeekActivity(AtUri(payload.uri), it.record, it.combinedInto), window) }
    }

    /** [activity] as the week counts it, or gone from it when it starts outside [window]. */
    private fun change(activity: WeekActivity, window: Window): Change =
        if (activity.record.startedAt >= window.since && activity.record.startedAt < window.until) Change.Put(activity) else Change.Delete

    private fun untilMidnight(): Duration {
        val tz = zone.current()
        val tomorrow = clock.todayIn(tz).plus(DatePeriod(days = 1)).atStartOfDayIn(tz)
        return (tomorrow - clock.now()).coerceAtLeast(MIN_WAIT)
    }

    private suspend fun keep(kept: Kept) = db.keyValue().put(KeyValueEntity(key(did), AtJson.encodeToString(Kept.serializer(), kept)))

    /** What Room kept for [window], or null when it kept nothing or another week. */
    private suspend fun kept(window: Window): Served? =
        db.keyValue()
            .get(key(did))
            ?.let { AtJson.decodeOrNull(Kept.serializer(), it) }
            ?.takeIf { it.monday == window.monday }
            ?.let { kept -> Served(window, kept.readAt, kept.activities.map(KeptActivity::toWeekActivity)) }

    /** Last week and this week, from last Monday's start to next Monday's in the device's zone. */
    private data class Window(val monday: LocalDate, val since: Instant, val until: Instant) {
        companion object {
            fun of(today: LocalDate, tz: TimeZone): Window {
                val monday = WeekSummary.weekStart(today)
                return Window(
                    monday,
                    since = monday.plus(DatePeriod(days = -WeekSummary.DAYS)).atStartOfDayIn(tz),
                    until = monday.plus(DatePeriod(days = WeekSummary.DAYS)).atStartOfDayIn(tz),
                )
            }
        }
    }

    private class Served(val window: Window, val readAt: Instant, val activities: List<WeekActivity>)

    private sealed interface Change {
        data class Put(val activity: WeekActivity) : Change

        data object Delete : Change
    }

    private class Sent(val change: Change, val at: Instant)

    companion object {
        /** How long a read stays fresh, and how long a sent put is laid over reads that don't serve it. */
        val FRESH: Duration = 1.minutes

        /** The longest the week waits before checking whether the local day has changed. */
        val DAY_CHECK: Duration = 5.minutes

        /** How long the outbox must stay still before a rebuild. */
        val OUTBOX_DEBOUNCE: Duration = 1.seconds

        private val MIN_WAIT = 1.seconds

        /** The key-value entry the last served list is kept under, per account. */
        fun key(did: Did): String = "athleteWeek.${did.value}"
    }
}

/** The last served list as Room keeps it. */
@Serializable private class Kept(val monday: LocalDate, val readAt: Instant, val activities: List<KeptActivity>)

@Serializable
private class KeptActivity(val uri: AtUri, val record: ActivityRecord, val combinedInto: AtUri? = null) {
    fun toWeekActivity() = WeekActivity(uri, record, combinedInto)

    companion object {
        fun of(activity: WeekActivity) = KeptActivity(activity.uri, activity.record, activity.combinedInto)
    }
}

/** The kept week is the account's alone, on this device (goals/athlete-week). */
@ContributesIntoSet(AppScope::class)
@Inject
class AthleteWeekCleanup(private val db: AppDatabase) : AccountCleanup {
    override suspend fun signedOut(did: Did) {
        db.keyValue().delete(AthleteWeek.key(did))
    }
}

/**
 * What the week forgets when the athlete discards a refused activity write (data/outbox): it left the outbox unsent, so it isn't laid over
 * the served week as sent.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class AthleteWeekDiscards(private val week: AthleteWeek) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        if (row.collection == Nsid.FEED_ACTIVITY) week.discarded(row.rkey)
        return emptyList()
    }
}
