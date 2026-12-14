package io.github.solcott.activitytracker.data.feedstate

import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.mediaViews
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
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
class LocalRewrites(private val held: HeldPhotos, private val ownBlobUrl: (cid: String) -> String) {
    private val records = MutableStateFlow(emptyMap<String, ActivityRecord>())
    private val visibilities = MutableStateFlow(emptyMap<String, String>())
    private val ticks = MutableStateFlow(emptyMap<String, ShownTicks>())

    fun set(uri: AtUri, record: ActivityRecord) = records.update { it + (uri.value to record) }

    /** Shows [uri] at [visibility], which the athlete moved it to (feed/activity-visibility), until the AppView serves it there. */
    fun setVisibility(uri: AtUri, visibility: String) = visibilities.update { it + (uri.value to visibility) }

    /** Shows [uri] with the ticks the athlete's edit gave it (climbing/route-ticks), until the AppView serves the same ticks. */
    fun setTicks(uri: AtUri, shown: ShownTicks) = ticks.update { it + (uri.value to shown) }

    /** Stops laying a rewrite over [uri]: the athlete discarded it before it was sent (data/outbox). */
    fun forget(uri: AtUri) {
        records.update { it - uri.value }
        visibilities.update { it - uri.value }
        ticks.update { it - uri.value }
    }

    /** The record the athlete rewrote [uri] to, while the AppView hasn't caught up; null otherwise. */
    fun observe(uri: AtUri): Flow<ActivityRecord?> = records.map { it[uri.value] }.distinctUntilChanged()

    /** [view] with the record the athlete rewrote it to, until the AppView serves that record itself. */
    fun applyTo(view: ActivityView): ActivityView {
        val moved = visibilities.value[view.uri.value]
        if (moved != null && view.visibility == moved) visibilities.update { it - view.uri.value }
        val shown = if (moved == null || view.visibility == moved) view else view.copy(visibility = moved)
        val mine = records.value[view.uri.value]
        val caughtUp = mine != null && shown.record == mine
        if (caughtUp) records.update { it - view.uri.value }
        val withRecord = if (mine == null || caughtUp) shown else rewritten(shown, mine)
        return withTicks(withRecord)
    }

    /**
     * [view] with the ticks the athlete's edit gave it, until the AppView serves the same routes and results in the same order. Its first
     * sends and summary then replace the ones guessed here, which only the AppView can tell from the athlete's other activities.
     */
    private fun withTicks(view: ActivityView): ActivityView {
        val edited = ticks.value[view.uri.value] ?: return view
        val served = view.tickSummary
        val sameCounts = (served?.count ?: 0) == edited.summary.count && (served?.sends ?: 0) == edited.summary.sends
        val caughtUp = sameCounts && view.ticks.orEmpty().map(::tickKey) == edited.views.map(::tickKey)
        if (caughtUp) ticks.update { it - view.uri.value }
        return if (caughtUp) view
        else view.copy(ticks = edited.views.ifEmpty { null }, tickSummary = edited.summary.takeIf { it.count > 0 })
    }

    private fun tickKey(view: TickView) = view.route.uri.value to view.tick.result

    /** [view] showing [record], which the athlete just wrote, photos and all. */
    fun rewritten(view: ActivityView, record: ActivityRecord): ActivityView =
        view.copy(
            record = record,
            media = mediaViews(record, view.media, view.visibilityOrPublic, held, ownBlobUrl),
        )
}
