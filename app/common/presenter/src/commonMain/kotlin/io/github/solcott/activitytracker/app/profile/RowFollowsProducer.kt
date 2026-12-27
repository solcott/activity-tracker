package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.people.RowFollowEvent
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet

/** A row's follow write, keyed by account, so a double tap on one row writes once while another row's can run. */
private data class RowFollowKey(val did: Did)

/**
 * The follow actions of a list's rows (graph/people-lists, Following from a row): a tap follows, unfollows or cancels the request through
 * [ProfileRepository.toggleFollow], the profile's writes, one at a time per row ([rememberSingleFlight]), and its result is laid over the
 * list's loaded state until the list loads again ([RowFollows.written]); a failure goes to [onError] as [UiError.Kind.UpdateFollow], and
 * each tap sends it null first, clearing the last one. The rows themselves stay where they were loaded, so nothing moves while the athlete
 * looks. Retained with the screen.
 */
@Composable
fun rememberRowFollows(profiles: ProfileRepository, onError: (UiError?) -> Unit): RowFollows {
    var written by rememberRetained { mutableStateOf<PersistentMap<Did, ProfileViewerState>>(persistentMapOf()) }
    var tapped by rememberRetained { mutableStateOf<PersistentSet<Did>>(persistentSetOf()) }
    val flights = rememberSingleFlight()
    return RowFollows(
        viewer = profiles.did,
        written = written,
        pending = flights.runningAmong(tapped.map(::RowFollowKey)).map { it.did }.toImmutableSet(),
    ) { event ->
        when (event) {
            is RowFollowEvent.Toggle -> {
                val account = event.account
                tapped = tapped.adding(account.did)
                onError(null)
                flights.launchAction(RowFollowKey(account.did), UiError.Kind.UpdateFollow, onError) {
                    written = written.putting(account.did, profiles.toggleFollow(account))
                }
            }
        }
    }
}
