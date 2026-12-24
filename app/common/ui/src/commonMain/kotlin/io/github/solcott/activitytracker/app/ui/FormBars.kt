package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior

/** An edit form's save bar (DESIGN.md "Save bar"), drawn from its state's [SavesChanges]: what changed, then Save. */
@Composable
fun ChangesSaveBar(
    changes: SavesChanges,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    inPane: Boolean = false,
    descriptions: PhotoDescriptions? = null,
) =
    WithPhotoReminder(descriptions, inPane = inPane) {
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
fun PublishBar(
    publishes: PublishesNew,
    onPublish: () -> Unit,
    modifier: Modifier = Modifier,
    inPane: Boolean = false,
    descriptions: PhotoDescriptions? = null,
) =
    WithPhotoReminder(descriptions, inPane = inPane) {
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

/**
 * A create form's frame (add an activity, Record's Save step, a club event, a stewardship application; DESIGN.md "Save bar"): a bar titled
 * [title] (and [subtitle]) whose back sends [onBack], the [form]'s cards in a readable column, and [PublishBar] for [publishes] at the
 * bottom, sending [onPublish], with the list of the form's [mentions] over it while that's open (feed/mentions). While [placeholder] isn't
 * null it shows in the column's place, given the bars' padding (a first load).
 */
@Composable
fun FormScaffold(
    title: String,
    onBack: () -> Unit,
    publishes: PublishesNew,
    onPublish: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    descriptions: PhotoDescriptions? = null,
    placeholder: (@Composable (PaddingValues) -> Unit)? = null,
    mentions: MentionPickerState? = null,
    form: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    MentionHost(mentions, modifier) {
        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = { AppTopBar(title = title, subtitle = subtitle, onBack = onBack, scrollBehavior = scrollBehavior) },
            bottomBar = { PublishBar(publishes, onPublish = onPublish, descriptions = descriptions) },
        ) { padding ->
            if (placeholder != null) {
                placeholder(padding)
            } else {
                ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(EditFormCardGap), content = form)
            }
        }
    }
}
