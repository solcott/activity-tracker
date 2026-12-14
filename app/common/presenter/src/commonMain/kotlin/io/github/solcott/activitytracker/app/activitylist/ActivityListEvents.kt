package io.github.solcott.activitytracker.app.activitylist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.uistate.circuit.Paging

/**
 * Handles [ActivityListEvent]s for a host presenter: opens navigate (the comment count to the Comments screen), and like toggles once per
 * activity at a time. A like the session can't give goes to [onError] ([interactionErrorOf]). A list that isn't cached (a paged one) lays a
 * queued like over its item in [onLike].
 */
@Composable
fun rememberActivityListEventSink(
    navigator: Navigator,
    activities: ActivityRepository,
    onLike: (ActivityView) -> Unit = {},
    onError: (UiError) -> Unit,
): (ActivityListEvent) -> Unit {
    val flights = rememberSingleFlight()
    val currentOnError by rememberUpdatedState(onError)
    val currentOnLike by rememberUpdatedState(onLike)
    return remember(navigator, activities, flights) {
        { event ->
            when (event) {
                is ActivityListEvent.Open -> {
                    navigator.goTo(ActivityDetailScreen(event.activity.uri.value))
                }

                is ActivityListEvent.OpenAuthor -> {
                    navigator.goTo(ProfileScreen(event.activity.author.did.value))
                }

                is ActivityListEvent.OpenMedia -> {
                    navigator.goTo(MediaGalleryScreen(event.activity.uri.value, event.index))
                }

                is ActivityListEvent.OpenComments -> {
                    navigator.goTo(CommentsScreen(event.activity.uri.value))
                }

                is ActivityListEvent.ToggleLike -> {
                    // Another app's shared activity takes no likes here (feed/formy-activities).
                    if (event.activity.sharedFrom == null) {
                        flights.launch(event.activity.uri) {
                            runSuspendCatching { activities.toggleLike(event.activity) }
                                .onSuccess { currentOnLike(event.activity) }
                                .onFailure { interactionErrorOf(it)?.let(currentOnError) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lays [liked]'s queued like over its item in a paged list, whose pages aren't cached: the `onLike` a paged host gives
 * [rememberActivityListEventSink].
 */
fun <M> Paging<ActivityView, M>.showLocalLike(feed: FeedRepository, liked: ActivityView) {
    update { list -> list.map { if (it.uri == liked.uri) feed.withLocalChanges(it) else it } }
}

/**
 * What to show for a like or comment that failed: a session whose scope doesn't cover it in spaces is told to sign in again, and one whose
 * PDS doesn't host spaces is told so; nothing was written. Anything else is left to the outbox, which retries.
 */
fun interactionErrorOf(cause: Throwable): UiError? =
    uiErrorOf(UiError.Kind.SaveActivity, cause).takeIf { it.kind == UiError.Kind.SignInAgain || it.kind == UiError.Kind.SpacesUnsupported }
