package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.edit_discard
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_message
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_title
import io.github.solcott.uistate.ContentState
import org.jetbrains.compose.resources.stringResource

/** The gap between an edit form's cards (DESIGN.md "Card pages"). */
val EditFormCardGap = 12.dp

/**
 * An edit form's frame (edit gear, edit collection, edit activity, the zones forms, edit profile; DESIGN.md "Save bar"): a bar titled
 * [title] whose back sends [onBack], [content] loading with [loadError] and [onRetry], then the [form]'s cards in a readable column.
 * [saveBar] draws Save naming what changed: at the bottom while [showsSaveBar], or, with a [sidePane], from Expanded at the top of a side
 * pane over [pane]. A form without one keeps its bar at the bottom at every width. The list of the form's [mentions] shows over its foot
 * while it's open (feed/mentions).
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
    sidePane: Boolean = true,
    pane: @Composable ColumnScope.() -> Unit = {},
    mentions: MentionPickerState? = null,
    form: @Composable ColumnScope.() -> Unit,
) {
    // Each slot is placed once, as movable content, so the form, Save and the pane keep their state when the window crosses Expanded.
    val currentForm by rememberUpdatedState(form)
    val currentSaveBar by rememberUpdatedState(saveBar)
    val currentPane by rememberUpdatedState(pane)
    val movableForm = remember { movableContentWithReceiverOf<ColumnScope> { currentForm() } }
    val movablePane = remember { movableContentWithReceiverOf<ColumnScope> { currentPane() } }
    val movableSaveBar = remember { movableContentOf { inPane: Boolean -> currentSaveBar(inPane) } }
    WithWindowWidth(modifier) { width ->
        val wide = sidePane && width == WindowWidth.Expanded
        val scrollBehavior = rememberAppTopBarScrollBehavior()
        MentionHost(mentions) {
            AppScaffold(
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                topBar = { AppTopBar(title = title, onBack = onBack, scrollBehavior = scrollBehavior) },
                bottomBar = { if (!wide && showsSaveBar) movableSaveBar(false) },
            ) { padding ->
                ContentStateLayout(content, loadError, onRetry, contentPadding = padding) {
                    if (wide && contentAlignment() is ContentAlignment.Start) {
                        WebFormWithPane(padding, movableForm) {
                            movableSaveBar(true)
                            movablePane()
                        }
                    } else if (wide) {
                        Row(Modifier.fillMaxSize()) {
                            ReadableScrollColumn(
                                padding,
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(EditFormCardGap),
                            ) {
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
                                movablePane()
                            }
                        }
                    } else {
                        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(EditFormCardGap)) { movableForm() }
                    }
                }
            }
        }
    }
}

/**
 * A wide web page's form and its side pane in the shell's row (ui/web-shell): the [form]'s cards from the heading's edge, [pane] 24dp right
 * of them, ending where the row does. The page scrolls as one, ending with the site footer under both; the pane stays in view as it does,
 * scrolling on its own when taller than the window, and stops at the form's end, clear of the footer.
 */
@Composable
private fun WebFormWithPane(
    padding: PaddingValues,
    form: @Composable ColumnScope.() -> Unit,
    pane: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberScrollState()
    var rowHeight by remember { mutableIntStateOf(0) }
    var paneHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // What the window shows between the bars and the column's margins.
        val room = (maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding() - 32.dp).coerceAtLeast(0.dp)
        ReadableScrollColumn(padding, state = state, max = WebChromeMaxWidth) {
            Row(Modifier.onSizeChanged { rowHeight = it.height }, horizontalArrangement = Arrangement.spacedBy(WEB_SIDE_GAP)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EditFormCardGap), content = form)
                Column(
                    Modifier.offset { IntOffset(0, state.value.coerceIn(0, (rowHeight - paneHeight).coerceAtLeast(0))) }
                        .width(WEB_SIDE_WIDTH)
                        .heightIn(max = room)
                        .onSizeChanged { paneHeight = it.height }
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(EditFormCardGap),
                    content = pane,
                )
            }
        }
    }
}

/** "Discard changes?" over [form] while its Back asks ([DiscardsChanges.confirmDiscard]), answering through its events. */
@Composable
fun DiscardChangesDialog(form: DiscardsChanges) {
    if (form.confirmDiscard) DiscardChangesDialog(onDiscard = form::discard, onKeepEditing = form::keepEditing)
}

/**
 * "Discard changes?" over an edit form whose Back found unsaved changes: Discard sends [onDiscard], Cancel or dismissing [onKeepEditing].
 */
@Composable
fun DiscardChangesDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AppConfirmDialog(
        title = stringResource(Res.string.edit_discard_title),
        message = stringResource(Res.string.edit_discard_message),
        confirmLabel = stringResource(Res.string.edit_discard),
        destructive = true,
        onConfirm = onDiscard,
        onDismiss = onKeepEditing,
    )
}
