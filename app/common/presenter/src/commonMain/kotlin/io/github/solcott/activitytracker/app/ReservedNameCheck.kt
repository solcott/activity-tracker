package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** How long typing in a name field must pause before its name is checked against reservations (identity/reserved-names). */
val NAME_CHECK_DELAY = 500.milliseconds

/**
 * The reservation [field]'s name falls under for someone else, as [check] answers (the reservation's name as written, or null), checked
 * [NAME_CHECK_DELAY] after typing stops while [enabled]. One check runs at a time and typing again cancels it, so the latest name wins; a
 * name the field already had when checked again isn't asked twice. A blank name, and a failed check ([check] answering null), show nothing.
 */
@Composable
fun rememberReservedName(field: TextFieldState, enabled: Boolean = true, check: suspend (name: String) -> String?): String? {
    var reserved by remember(field) { mutableStateOf<String?>(null) }
    val latestCheck by rememberUpdatedState(check)
    LaunchedEffect(field, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { field.text.toString().trim() }
            .distinctUntilChanged()
            .collectLatest { name ->
                if (name.isEmpty()) {
                    reserved = null
                    return@collectLatest
                }
                delay(NAME_CHECK_DELAY)
                reserved = latestCheck(name)
            }
    }
    return reserved
}
