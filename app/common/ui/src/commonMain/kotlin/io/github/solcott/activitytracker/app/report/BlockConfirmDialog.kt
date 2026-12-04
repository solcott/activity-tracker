package io.github.solcott.activitytracker.app.report

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.moderation.BlockTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.string

/**
 * The one Block confirmation, wherever blocking is offered (a profile, a report's offer, a trail report or photo): [title] names who is
 * blocked ([BlockTexts.confirmTitle]), and [BlockTexts]' message and destructive Block follow.
 */
@Composable
fun BlockConfirmDialog(title: AppText, onBlock: () -> Unit, onDismiss: () -> Unit) {
    AppConfirmDialog(
        title = title.string(),
        message = BlockTexts.confirmMessage.string(),
        confirmLabel = BlockTexts.confirmAction.string(),
        destructive = true,
        onConfirm = onBlock,
        onDismiss = onDismiss,
    )
}
