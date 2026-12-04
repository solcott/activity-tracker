package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.edit_discard
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_message
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_title
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** The gap between an edit form's cards (DESIGN.md "Card pages"). */
val EditFormCardGap = 12.dp

/**
 * An edit form's frame (edit gear, edit collection, edit activity; DESIGN.md "Save bar"): a bar titled [title] whose back sends [onBack],
 * [content] loading with [loadError] and [onRetry], then the [form]'s cards in a readable column. [saveBar] draws Save naming what changed:
 * at the bottom while [showsSaveBar], or from Expanded at the top of a side pane over [pane].
 */
@Composable
fun <T> EditFormScaffold(
    title: String,
    onBack: () -> Unit,
    content: ContentState<T>,
    loadError: UiError.Kind,
    onRetry: () -> Unit,
    showsSaveBar: Boolean,
    saveBar: @Composable (inPane: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pane: @Composable ColumnScope.() -> Unit = {},
    form: @Composable ColumnScope.() -> Unit,
) {
    // Each slot is placed once, as movable content, so the form and Save keep their state when the window crosses Expanded.
    val currentForm by rememberUpdatedState(form)
    val currentSaveBar by rememberUpdatedState(saveBar)
    val movableForm = remember { movableContentWithReceiverOf<ColumnScope> { currentForm() } }
    val movableSaveBar = remember { movableContentOf { inPane: Boolean -> currentSaveBar(inPane) } }
    WithWindowWidth(modifier) { width ->
        val wide = width == WindowWidth.Expanded
        val scrollBehavior = rememberAppTopBarScrollBehavior()
        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = { AppTopBar(title = title, onBack = onBack, scrollBehavior = scrollBehavior) },
            bottomBar = { if (!wide && showsSaveBar) movableSaveBar(false) },
        ) { padding ->
            ContentStateLayout(content, loadError, onRetry, contentPadding = padding) {
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        ReadableScrollColumn(padding, Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EditFormCardGap)) {
                            movableForm()
                        }
                        Column(
                            Modifier.width(SidePaneWidth)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(padding)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(EditFormCardGap),
                        ) {
                            movableSaveBar(true)
                            pane()
                        }
                    }
                } else {
                    ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(EditFormCardGap)) { movableForm() }
                }
            }
        }
    }
}

/**
 * "Discard changes?" over an edit form whose Back found unsaved changes: Discard sends [onDiscard], Cancel or dismissing [onKeepEditing].
 */
@Composable
fun DiscardChangesDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AppAlertDialog(
        title = stringResource(Res.string.edit_discard_title),
        message = stringResource(Res.string.edit_discard_message),
        actions = persistentListOf(AppDialogAction(stringResource(Res.string.edit_discard), destructive = true, onClick = onDiscard)),
        cancelLabel = stringResource(Res.string.action_cancel),
        onDismiss = onKeepEditing,
    )
}
