package io.github.solcott.activitytracker.app.report

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.moderation.BlockTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * The one Block confirmation, wherever blocking is offered (a profile, a report's offer, a trail report or photo): [title] names who is
 * blocked ([BlockTexts.confirmTitle]), and [BlockTexts]' message and destructive Block follow.
 */
@Composable
fun BlockConfirmDialog(title: AppText, onBlock: () -> Unit, onDismiss: () -> Unit) {
    AppAlertDialog(
        title = title.string(),
        message = BlockTexts.confirmMessage.string(),
        actions = persistentListOf(AppDialogAction(BlockTexts.confirmAction.string(), destructive = true, onClick = onBlock)),
        cancelLabel = stringResource(Res.string.action_cancel),
        onDismiss = onDismiss,
    )
}
