package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.SessionOnce
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamsRecord
import io.github.solcott.activitytracker.lexicon.app.BEST_EFFORT_DISTANCES
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.StreamChannel
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rank
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.keepingUnknown

/**
 * TEMPORARY (openspec no-map-activity-pictures, task 7.4 deletes it): gives the athlete's activities saved before effort pictures the
 * summaries a save now writes, and a run saved before best efforts (goals/goal-marks) those. Once a session it lists the athlete's
 * activities and what their streams hold, and for each that has a source and lacks its summary, newest first, queues its rewritten records
 * as bulk writes. An activity with a write still queued waits for the next session, so a rewrite never undoes an edit, and one carrying its
 * summaries is done, so an interrupted run goes on where it stopped.
 *
 * Nothing gets wider and no field already there moves (privacy-model.md): each new summary goes beside its category's own fields, and one
 * whose source is stored narrower than those is left out, as an activity from before detail categories may have it.
 */
@Suppress("TooManyFunctions") // One temporary job, deleted whole.
@SingleIn(SessionScope::class)
@Inject
class EffortPictureUpgrade(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val places: ActivityPlaces,
    private val writer: OutboxWriter,
    private val blueskyPosts: BlueskyPostOperation,
    logger: Logger,
) {
    private val log = logger.withTag("EffortPictureUpgrade")
    private val once = SessionOnce()

    suspend fun runOncePerSession() = once.run { run() }

    /** Queues every rewrite that is due, and returns how many activities it queued one for. Never throws but for cancellation. */
    suspend fun run(): Int {
        // Without its spaces the session can't see which details are kept narrower.
        if (!clients.canUseSpaces) return 0
        val due = runSuspendCatching {
            candidates()
        }
            .onFailure { log.w(it) { "Couldn't list the activities to upgrade" } }
            .getOrNull()
            .orEmpty()
        return due.count { rkey ->
            runSuspendCatching { upgrade(rkey) }.onFailure { log.w(it) { "Couldn't upgrade activity $rkey" } }.getOrDefault(false)
        }
    }

    /** The rkeys of the activities whose streams hold a summary's source that no place holds the summary of, newest first. */
    private suspend fun candidates(): List<String> {
        val held = mutableMapOf<String, Set<String>>()
        val have = mutableMapOf<String, Set<String>>()
        val started = mutableMapOf<String, ActivityRecord>()
        for (tier in Visibility.all) {
            val place = clients.placeOf(tier)
            for ((rkey, value) in clients.listOwn(Nsid.FEED_ACTIVITY_STREAMS, place)) {
                val channels = AtJson.decodeOrNull(ActivityStreamsRecord.serializer(), value)?.channels.orEmpty()
                held[rkey] = held[rkey].orEmpty() + channels.filter { it in SOURCES }
            }
            for ((rkey, value) in clients.listOwn(Nsid.FEED_ACTIVITY, place)) {
                val record = AtJson.decodeOrNull(ActivityRecord.serializer(), value) ?: continue
                started[rkey] = record
                have[rkey] = have[rkey].orEmpty() + summarizedChannels(record)
            }
            if (place == null) continue
            for ((rkey, value) in clients.listOwn(Nsid.FEED_ACTIVITY_DETAILS, place)) {
                val details = AtJson.decodeOrNull(ActivityDetailsRecord.serializer(), value) ?: continue
                have[rkey] =
                    have[rkey].orEmpty() +
                        listOfNotNull(
                            StreamChannel.DISTANCE.takeIf { details.bestEfforts != null },
                            StreamChannel.HEART_RATE.takeIf { details.heartRateProfile != null },
                            StreamChannel.POWER.takeIf { details.powerProfile != null },
                        )
            }
        }
        return started.keys
            .filter { rkey ->
                val sources = held[rkey].orEmpty() - have[rkey].orEmpty()
                (if (started.getValue(rkey).takesBestEfforts()) sources else sources - StreamChannel.DISTANCE).isNotEmpty()
            }
            .sortedByDescending { started.getValue(it).startedAt }
    }

    private fun summarizedChannels(record: ActivityRecord): List<String> =
        listOfNotNull(
            StreamChannel.SETS.takeIf { record.setPreview != null },
            StreamChannel.LENGTHS.takeIf { record.lengthTimes != null },
            StreamChannel.HEART_RATE.takeIf { record.heartRateProfile != null },
            StreamChannel.POWER.takeIf { record.powerProfile != null },
            StreamChannel.DISTANCE.takeIf { record.bestEfforts != null },
        )

    /** Whether this is a run long enough to have a best effort: a shorter one would be due again every session. */
    private fun ActivityRecord.takesBestEfforts(): Boolean =
        sport == Sport.RUN && (distance ?: 0) >= ActivityRecord.BEST_EFFORT_DISTANCES.first()

    /** Queues the records of the activity at [rkey] that change with its summaries; whether any does. */
    private suspend fun upgrade(rkey: String): Boolean {
        if (hasQueued(rkey)) return false
        val stored = places.read(AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey))
        val puts = rewrites(stored)
        // Asked again, since the athlete may have edited it while it was read.
        val queues = puts.isNotEmpty() && !hasQueued(rkey)
        if (queues) BulkWrites.run { puts.forEach { it() } }
        return queues
    }

    /** The writes that give [stored] its summaries, its details narrowest first and then its record; none when nothing changes. */
    private fun rewrites(stored: StoredActivity): List<suspend () -> Unit> {
        // A record in two places is an interrupted move, which its own repair finishes first.
        val visibility = stored.recordTiers.singleOrNull()
        val full = stored.full
        val upgraded = full?.let { withSummaries(it, stored) }
        if (visibility == null || upgraded == null || upgraded == full) return emptyList()
        val rkey = requireNotNull(stored.uri.rkey)
        val layout = ActivityLayout.split(upgraded, null, stored.uri, visibility, placesNow(stored, visibility))
        return buildList {
            for (tier in layout.tiersNarrowestFirst) {
                val held = stored.places[tier]?.details
                val details = layout.details[tier]?.let { AtJson.keepingUnknown(ActivityDetailsRecord.serializer(), it, held) }
                if (details == null || details == held) continue
                add {
                    writer.put(Nsid.FEED_ACTIVITY_DETAILS, rkey, ActivityDetailsRecord.serializer(), details, space = clients.placeOf(tier))
                }
            }
            val held = stored.places[visibility]?.activity
            val record = AtJson.keepingUnknown(ActivityRecord.serializer(), layout.record, held)
            if (record != held)
                add {
                    writer.put(Nsid.FEED_ACTIVITY, rkey, ActivityRecord.serializer(), record, space = clients.placeOf(visibility))
                    blueskyPosts.relinkAfterRewrite(rkey)
                }
        }
    }

    private suspend fun hasQueued(rkey: String): Boolean = db.outbox().pending(clients.did.value, rkey).isNotEmpty()

    /** [full] with the summaries it lacks, those it has left as they are; none of its sets and lengths when they're stored narrower. */
    private fun withSummaries(full: ActivityRecord, stored: StoredActivity): ActivityRecord {
        val built = CardPreviewData.summarized(full, stored.data).let { if (stored.coreIsNarrower) CardPreviewData.withoutCore(it) else it }
        val withSets =
            if (full.setPreview != null) full
            else full.copy(setPreview = built.setPreview, setCount = built.setCount, setVolume = built.setVolume)
        val withLengths =
            if (full.lengthTimes != null) withSets
            else withSets.copy(lengthTimes = built.lengthTimes, lengthRests = built.lengthRests, lengthCount = built.lengthCount)
        return withLengths.copy(
            heartRateProfile =
                full.heartRateProfile ?: built.heartRateProfile?.takeUnless { stored.hidesSource(DetailCategory.HEART_RATE) },
            powerProfile = full.powerProfile ?: built.powerProfile?.takeUnless { stored.hidesSource(DetailCategory.POWER) },
            bestEfforts = full.bestEfforts ?: bestEfforts(full, stored),
        )
    }

    /** A run's best efforts, from its distance stream; null when that stream, or its pace, is stored narrower than they would be. */
    private fun bestEfforts(full: ActivityRecord, stored: StoredActivity): List<BestEffort>? =
        if (!full.takesBestEfforts() || stored.coreIsNarrower || stored.hidesSource(DetailCategory.SPEED)) null
        else BestEfforts.of(stored.data)

    /** Whether [category]'s channels are stored narrower than its summary fields. */
    private fun StoredActivity.hidesSource(category: String): Boolean {
        val (summary, channels) = narrowestTiers()
        val fields = summary[category] ?: return false
        return channels[category]?.let { Visibility.rank(it) > Visibility.rank(fields) } == true
    }

    /** Where each category's summary fields are now, or its channels when it has none. */
    private fun placesNow(stored: StoredActivity, visibility: String): Map<String, String> {
        val (summary, channels) = stored.narrowestTiers()
        return DetailCategory.tiers(visibility, channels + summary)
    }

    private companion object {
        val SOURCES =
            setOf(StreamChannel.SETS, StreamChannel.LENGTHS, StreamChannel.HEART_RATE, StreamChannel.POWER, StreamChannel.DISTANCE)
    }
}
