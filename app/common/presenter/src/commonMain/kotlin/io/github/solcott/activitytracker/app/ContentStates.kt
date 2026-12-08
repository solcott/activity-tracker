package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.lexicon.app.AppViewErrors
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasLoaded

/** [this] in the phase it's in (loading, failed, loaded, and from where), holding what [transform] makes of its data. */
inline fun <T, R> ContentState<T>.mapContent(transform: (T) -> R): ContentState<R> = ContentState(transform(data), origin, status)

/** Whether [this] failed because the AppView answered `NotFound`: what it names doesn't exist, or the viewer may not see it. */
val LoadStatus.isNotFound: Boolean
    get() = this is LoadStatus.Failed && error.let { it is DataError.Api && it.code == AppViewErrors.NOT_FOUND }

/** Whether [this] never loaded and its load failed with `NotFound` ([LoadStatus.isNotFound]), so the page says so instead of an error. */
val ContentState<*>.isNotFound: Boolean
    get() = !hasLoaded && status.isNotFound

/** The load has ended once: it answered, or it failed and keeps what it had. A reload of loaded content stays settled. */
val ContentState<*>.settled: Boolean
    get() = hasLoaded || status is LoadStatus.Failed

/** A form with nothing to load (a new item, or one the session can't read): loaded from the start. */
fun readyFormContent(): ContentState<Unit> = ContentState(Unit, Origin.Network, LoadStatus.Idle)

/**
 * [this] as a form's load (ui/content-loading): loading or failed until the form is [seeded] from it, then loaded for good. A later reload
 * and its failure aren't shown, since they never change what the athlete is editing.
 */
fun ContentState<*>.formContent(seeded: Boolean): ContentState<Unit> =
    when {
        seeded -> ContentState(Unit, origin ?: Origin.Network, LoadStatus.Idle)
        status is LoadStatus.Failed -> ContentState(Unit, null, status)
        else -> ContentState(Unit, null, LoadStatus.Loading)
    }

/**
 * Something extra a page shows beside its content (a board's leader, a trail's conditions), read by [load] each time [keys] change while
 * [enabled], and never an error: the page shows without it. A failed read, [load] answering null, keeps the last value, or clears it when
 * [clearOnFailure]. Null before the first answer and while not [enabled]. Retained, so coming back to the page shows the last value at
 * once.
 */
@Composable
fun <T : Any> rememberRetainedExtra(
    vararg keys: Any?,
    enabled: Boolean = true,
    clearOnFailure: Boolean = false,
    load: suspend () -> T?,
): T? {
    var value by rememberRetained { mutableStateOf<T?>(null) }
    val latestLoad by rememberUpdatedState(load)
    LaunchedEffect(enabled, *keys) {
        if (!enabled) {
            value = null
            return@LaunchedEffect
        }
        val loaded = latestLoad()
        if (loaded != null || clearOnFailure) value = loaded
    }
    return value
}
