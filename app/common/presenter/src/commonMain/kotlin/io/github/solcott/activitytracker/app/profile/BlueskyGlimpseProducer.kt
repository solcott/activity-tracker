package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.people.BlueskyGlimpseEvent
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsScreen
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskySuggestionsDismissal
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.dataresult.Outcome
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The empty feed's and Search's few Bluesky suggestions (graph/bluesky-suggestions): the first page's first [limit], read once while
 * [enabled] and not dismissed on this device, and kept with the screen. A failed read shows nothing and no error, and is tried again the
 * next time the section is wanted. Rows follow through [follows]; Dismiss is stored on the device, See all and a row open their pages.
 */
@Composable
fun rememberBlueskyGlimpse(
    navigator: Navigator,
    bluesky: BlueskyFollows,
    dismissal: BlueskySuggestionsDismissal,
    follows: RowFollows,
    limit: Int,
    enabled: Boolean,
): BlueskyGlimpse {
    // Dismissed until the device says otherwise, so the section never flashes in before the flag is read.
    val dismissed by remember { dismissal.dismissed }.collectAsState(true)
    var loaded by rememberRetained { mutableStateOf<ImmutableList<ProfileViewBasic>?>(null) }
    val wanted = enabled && !dismissed
    LaunchedEffect(wanted) {
        if (wanted && loaded == null) {
            val page = runSuspendCatching { bluesky.suggestionsPage(null) }.getOrNull()
            if (page is Outcome.Data) loaded = page.data.items.take(limit).toImmutableList()
        }
    }
    val flights = rememberSingleFlight()
    return BlueskyGlimpse(accounts = if (wanted) loaded ?: persistentListOf() else persistentListOf(), follows = follows) { event ->
        when (event) {
            BlueskyGlimpseEvent.Dismiss -> flights.launch(BlueskyGlimpseEvent.Dismiss) { runSuspendCatching { dismissal.dismiss() } }
            BlueskyGlimpseEvent.SeeAll -> navigator.goTo(BlueskySuggestionsScreen)
            is BlueskyGlimpseEvent.Open -> navigator.goTo(ProfileScreen(event.did.value))
        }
    }
}
