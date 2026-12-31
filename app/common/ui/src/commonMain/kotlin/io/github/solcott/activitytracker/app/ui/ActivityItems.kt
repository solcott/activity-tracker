package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import kotlinx.collections.immutable.ImmutableList

/**
 * [activities] as cards keyed by URI, for any screen that lists them inside its own lazy list. Liking is offered on activities not by
 * [viewerDid]. [authorClickable] is false where the author is the page itself, as on a profile. Labeled photos stay blurred until the
 * viewer reveals them on this screen ([revealed]).
 */
@Suppress("LongParameterList") // What each screen that lists activities varies.
fun LazyListScope.activityItems(
    activities: ImmutableList<ActivityView>,
    viewerDid: String,
    authorClickable: Boolean,
    revealed: Revealed,
    onEvent: (ActivityListEvent) -> Unit,
) {
    itemsIndexed(activities, key = { _, item -> item.uri.value }, contentType = { _, _ -> "activity" }) { i, activity ->
        ActivityListCard(activity, viewerDid, authorClickable, revealed, onEvent, divider = i > 0)
    }
}

/**
 * One of [activityItems]' cards, for a lazy list that mixes activities with other items (the timeline's import cards). Not [likeable] (an
 * import batch), it offers no Like on anyone's activity (ui/card-pages).
 */
@Composable
@Suppress("LongParameterList") // As activityItems.
fun ActivityListCard(
    activity: ActivityView,
    viewerDid: String,
    authorClickable: Boolean,
    revealed: Revealed,
    onEvent: (ActivityListEvent) -> Unit,
    modifier: Modifier = Modifier,
    likeable: Boolean = true,
    /** It sits under a heading that names its day (the feed's), so it says only the time. */
    underItsDay: Boolean = false,
    /** Whether a hairline splits it from the item before: not for the first of a list or under a heading. */
    divider: Boolean = false,
) {
    ActivityCard(
        activity = activity,
        onClick = { onEvent(ActivityListEvent.Open(activity)) },
        onAuthorClick = { onEvent(ActivityListEvent.OpenAuthor(activity)) }.takeIf { authorClickable },
        onOpenMedia = { onEvent(ActivityListEvent.OpenMedia(activity, it)) },
        onOpenComments = { onEvent(ActivityListEvent.OpenComments(activity)) },
        onLike = { onEvent(ActivityListEvent.ToggleLike(activity)) }.takeIf { likeable && activity.author.did.value != viewerDid },
        isOwn = activity.author.did.value == viewerDid,
        revealed = activity.uri.value in revealed,
        onReveal = { revealed.eventSink(activity.uri.value) },
        modifier = modifier,
        underItsDay = underItsDay,
        divider = divider,
    )
}
