package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Whether what a settings page shows could be read (ui/content-loading): a setting's repository gives null for a failed read, so the page
 * would otherwise show it off, or not at all, with nothing to say why.
 */
@Stable
internal class SettingsRead(private val reload: () -> Unit) {
    var error: UiError? by mutableStateOf(null)

    /** Reads the page's settings again. */
    fun retry() = reload()
}

/**
 * Runs [reads] on opening, at once, and again on each retry: each is false, or fails, when a setting this session may read isn't known
 * after it.
 */
@Composable
internal fun rememberSettingsRead(vararg reads: suspend () -> Boolean): SettingsRead {
    val reload = rememberReload()
    val current by rememberUpdatedState(reads)
    val result = remember { SettingsRead(reload::retry) }
    LaunchedEffect(result, reload.key) {
        result.error = null
        val known = coroutineScope {
            current.map { read -> async { runSuspendCatching { read() }.getOrDefault(false) } }.awaitAll().all { it }
        }
        if (!known) result.error = UiError(UiError.Kind.LoadSettings)
    }
    return result
}
