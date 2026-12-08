package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar

/** An edit form's save bar (DESIGN.md "Save bar"), drawn from its state's [SavesChanges]: what changed, then Save. */
@Composable
fun ChangesSaveBar(changes: SavesChanges, onSave: () -> Unit, modifier: Modifier = Modifier, inPane: Boolean = false) {
    AppSaveBar(
        title = changes.changesTitle.string(),
        line = changes.changesLine.string(),
        saveLabel = LabelText.save(changes.saving).string(),
        onSave = onSave,
        modifier = modifier,
        enabled = changes.canSave,
        inPane = inPane,
    )
}

/**
 * A create form's bar (DESIGN.md "Save bar"), drawn from its state's [PublishesNew]: what it makes or why it can't yet, then its action.
 */
@Composable
fun PublishBar(publishes: PublishesNew, onPublish: () -> Unit, modifier: Modifier = Modifier, inPane: Boolean = false) {
    AppSaveBar(
        title = publishes.publishTitle.string(),
        line = publishes.publishLine?.string(),
        saveLabel = publishes.publishLabel.string(),
        onSave = onPublish,
        modifier = modifier,
        enabled = publishes.canPublish,
        inPane = inPane,
        busy = publishes.publishing,
    )
}
