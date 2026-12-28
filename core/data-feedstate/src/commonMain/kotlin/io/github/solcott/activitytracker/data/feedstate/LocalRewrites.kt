package io.github.solcott.activitytracker.data.feedstate

import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.mediaViews
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Activity records the athlete rewrote this session (a merge or an edit), and the visibility they moved them to, by URI. The AppView serves
 * the old record until Jetstream brings it the new one, so its reads are laid over with these until they match. A photo the AppView hasn't
 * indexed yet shows from the bytes this device uploaded ([held]), or, for a public activity, from the athlete's PDS ([ownBlobUrl]).
 */
@Suppress("TooManyFunctions") // Each kind of rewrite is set, laid over a view and settled apart.
class LocalRewrites(private val held: HeldPhotos, private val ownBlobUrl: (cid: String) -> String) {
    private val records = MutableStateFlow(emptyMap<String, ActivityRecord>())
    private val visibilities = MutableStateFlow(emptyMap<String, String>())
    private val ticks = MutableStateFlow(emptyMap<String, ShownTicks>())
    private val details = MutableStateFlow(emptyMap<String, ShownDetails>())

    fun set(uri: AtUri, record: ActivityRecord) = records.update { it + (uri.value to record) }

    /** The record the athlete last rewrote [uri] to, while the AppView hasn't caught up; null otherwise. */
    fun current(uri: AtUri): ActivityRecord? = records.value[uri.value]

    /** Shows [uri] at [visibility], which the athlete moved it to (feed/activity-visibility), until the AppView serves it there. */
    fun setVisibility(uri: AtUri, visibility: String) = visibilities.update { it + (uri.value to visibility) }

    /** Shows [uri] with the ticks the athlete's edit gave it (climbing/route-ticks), until the AppView serves the same ticks. */
    fun setTicks(uri: AtUri, shown: ShownTicks) = ticks.update { it + (uri.value to shown) }

    /**
     * Shows [uri] with [shown], the details narrower than it as an edit of its figures left them (record/manual-entry), until the AppView
     * serves them. A change that isn't [started] by such an edit only follows one still shown.
     */
    fun setDetails(uri: AtUri, shown: List<DetailsView>?, started: Boolean) = details.update {
        if (started || uri.value in it) it + (uri.value to ShownDetails(shown)) else it
    }

    /** Stops laying a rewrite over [uri]: the athlete discarded it before it was sent (data/outbox). */
    fun forget(uri: AtUri) {
        records.update { it - uri.value }
        visibilities.update { it - uri.value }
        ticks.update { it - uri.value }
        details.update { it - uri.value }
    }

    /** The record the athlete rewrote [uri] to, while the AppView hasn't caught up; null otherwise. */
    fun observe(uri: AtUri): Flow<ActivityRecord?> = records.map { it[uri.value] }.distinctUntilChanged()

    /** [view] with the record the athlete rewrote it to, until the AppView serves that record itself. */
    fun applyTo(view: ActivityView): ActivityView {
        val moved = visibilities.value[view.uri.value]
        if (moved != null && view.visibility == moved) visibilities.update { it - view.uri.value }
        val shown = if (moved == null || view.visibility == moved) view else view.copy(visibility = moved)
        val mine = records.value[view.uri.value]
        val caughtUp = mine != null && shown.record == mine.withServedRouteCids(shown.record)
        if (caughtUp) records.update { it - view.uri.value }
        settleDetails(shown)
        val withRecord = if (mine == null || caughtUp) withDetails(shown) else rewritten(shown, mine)
        return withTicks(withRecord)
    }

    /** Stops laying details over [view] once the AppView serves the same ones. */
    private fun settleDetails(view: ActivityView) {
        val edited = details.value[view.uri.value] ?: return
        fun List<DetailsView>?.byTier() = orEmpty().associate { it.visibility to it.record }
        if (edited.details.byTier() == view.details.byTier()) details.update { it - view.uri.value }
    }

    private fun withDetails(view: ActivityView): ActivityView =
        details.value[view.uri.value]?.let { view.copy(details = it.details) } ?: view

    /**
     * [view] with the ticks the athlete's edit gave it, until the AppView serves the same routes and results in the same order (a tick of a
     * route it doesn't serve counted but not viewed). Its first sends and summary then replace the ones guessed here, which only the
     * AppView can tell from the athlete's other activities.
     */
    private fun withTicks(view: ActivityView): ActivityView {
        val edited = ticks.value[view.uri.value] ?: return view
        val served = view.tickSummary
        val sameCounts = (served?.count ?: 0) == edited.summary.count && (served?.sends ?: 0) == edited.summary.sends
        // The AppView views only the ticks whose route it serves, in order, so those must be the edit's, less any it can't resolve.
        val servedKeys = view.ticks.orEmpty().map(::tickKey)
        val caughtUp = sameCounts && servedKeys == edited.views.map(::tickKey).filter { it in servedKeys }
        if (caughtUp) ticks.update { it - view.uri.value }
        return if (caughtUp) view
        else view.copy(ticks = edited.views.ifEmpty { null }, tickSummary = edited.summary.takeIf { it.count > 0 })
    }

    private fun tickKey(view: TickView) = view.route.uri.value to view.tick.result

    /**
     * [view] showing [record], which the athlete just wrote, photos and all. Its description's mentions are the record's own, until the
     * AppView has judged them; while the text and they are as before, what it judged of them stays (feed/mentions). The goals it met go
     * once something a goal counts changed, until the AppView says which the new figures meet (goals/goal-met-marks).
     */
    fun rewritten(view: ActivityView, record: ActivityRecord): ActivityView =
        withDetails(view)
            .copy(
                record = record,
                descriptionFacets =
                    if (record.description == view.record.description && record.descriptionFacets == view.record.descriptionFacets)
                        view.descriptionFacets
                    else record.descriptionFacets,
                goalsMet = view.goalsMet.takeIf { record.countedByGoals() == view.record.countedByGoals() },
                media = mediaViews(record, view.media, view.visibilityOrPublic, held, ownBlobUrl),
            )
}

/** What a goal counts of an activity: its sport, when it was, and how far, long and high it went. */
private fun ActivityRecord.countedByGoals() = listOf<Any?>(sport, startedAt, distance, elapsedTime, movingTime, elevationGain)

/**
 * This record with each tick of a route added in the same edit, whose CID wasn't known when it was queued (blank), naming the CID [served]
 * gives the same route at the same place, so the record compares equal to what the AppView serves once it was sent.
 */
private fun ActivityRecord.withServedRouteCids(served: ActivityRecord): ActivityRecord {
    val mine = ticks?.takeIf { list -> list.any { it.route.cid.value.isEmpty() } } ?: return this
    val theirs = served.ticks.orEmpty()
    return copy(
        ticks =
            mine.mapIndexed { i, tick ->
                val match = theirs.getOrNull(i)?.takeIf { tick.route.cid.value.isEmpty() && it.route.uri == tick.route.uri }
                match?.let { tick.copy(route = tick.route.copy(cid = it.route.cid)) } ?: tick
            },
    )
}

/** The details an edit left an activity, null for none, as [LocalRewrites] shows them. */
private class ShownDetails(val details: List<DetailsView>?)
