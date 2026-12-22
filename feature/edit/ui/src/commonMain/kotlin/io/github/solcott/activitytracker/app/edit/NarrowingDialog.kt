package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.activity_visibility_narrowing_confirm
import io.github.solcott.activitytracker.composeApp.resources.activity_visibility_narrowing_title
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** Narrowing a Public activity: Change anyway, and for a posted one also Change and delete post (feed/bluesky-cross-post). */
@Composable
internal fun NarrowingDialog(state: EditActivityState) {
    val keep = stringResource(Res.string.activity_visibility_narrowing_confirm)
    val delete = EditActivityTexts.narrowingDeletePost.string()
    val sink = state.eventSink
    val offersDelete = state.offersPostDelete
    val actions =
        remember(offersDelete, keep, delete, sink) {
            buildList {
                add(AppDialogAction(keep) { sink(EditActivityEvent.ConfirmNarrowing) })
                if (offersDelete) add(AppDialogAction(delete, destructive = true) { sink(EditActivityEvent.ConfirmNarrowingDeletingPost) })
            }
                .toImmutableList()
        }
    AppAlertDialog(
        title = stringResource(Res.string.activity_visibility_narrowing_title),
        message = EditActivityTexts.narrowingBody(state).string(),
        actions = actions,
        cancelLabel = stringResource(Res.string.action_cancel),
        onDismiss = { sink(EditActivityEvent.CancelNarrowing) },
    )
}
