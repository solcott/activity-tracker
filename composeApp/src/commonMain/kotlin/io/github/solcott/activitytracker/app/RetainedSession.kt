package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.RetainObserver
import androidx.compose.runtime.retain.retain
import io.github.solcott.activitytracker.app.di.SessionGraph
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The signed-in account's graph from [create], with its background work running, kept for as long as the caller's place in the composition
 * is. Call it under a `key` of the account.
 *
 * Retained, not remembered: turning an Android phone recreates the activity, and the pages' own retained state (Circuit's
 * `rememberRetained`) holds this graph's repositories, so the graph has to outlive the turn with them, and its uploads needn't start over.
 * The new composition must ask for it in its first frame, as for everything retained; what isn't asked for by then is let go. On a
 * sign-out, another account or the activity finishing, the work stops and then the graph closes. Where no activity is recreated (desktop,
 * web) that is when it leaves the composition.
 */
@Composable
internal fun retainSessionGraph(create: () -> SessionGraph): SessionGraph {
    val dispatcher = rememberCoroutineScope().coroutineContext[ContinuationInterceptor] ?: EmptyCoroutineContext
    return retain { RetainedSession(create(), dispatcher) }.graph
}

/** [graph] and its [io.github.solcott.activitytracker.app.host.SessionRunner]'s work, on the UI's [dispatcher] but no composition's job. */
@Stable
private class RetainedSession(val graph: SessionGraph, dispatcher: CoroutineContext) : RetainObserver {
    private val scope = CoroutineScope(dispatcher + SupervisorJob())

    override fun onRetained() {
        // What the session shows, and when its background work runs, are decided by the runner both shells share (dev/presenter-host): a
        // leave recorded on this device, and one on another device, each take the app over (auth/leaving).
        scope.launch { graph.sessionRunner.run() }
    }

    override fun onEnteredComposition() = Unit

    override fun onExitedComposition() = Unit

    override fun onRetired() = end()

    override fun onUnused() = end()

    private fun end() {
        scope.cancel()
        graph.close()
    }
}
