package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ChangesSaveBar
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppAddRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.gear_change_name
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_add_items
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_add_items_done
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_empty
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_full
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_item_menu
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_items
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_menu_move_down
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_menu_move_up
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_menu_remove
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_move_down
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_move_up
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_name
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_name_required
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_no_more_items
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_notes
import io.github.solcott.activitytracker.composeApp.resources.gear_collections_help
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableColumn

/**
 * The collection form (gear-redesign): About it (Name and notes, one strip, open on a new collection), then Items, a card of its members
 * moved or removed in place with Add items at its end, and Save in [ChangesSaveBar] naming what changed: at the bottom, or at the top of
 * the side pane from Expanded. Back asks before dropping changes.
 */
@CircuitInject(EditGearCollectionScreen::class, SessionScope::class)
@Composable
fun EditGearCollectionUi(state: EditGearCollectionState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = state.title.string(),
        onBack = { state.eventSink(EditGearCollectionEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadGearCollection,
        onRetry = { state.eventSink(EditGearCollectionEvent.Retry) },
        showsSaveBar = state.showsSave,
        saveBar = { inPane -> CollectionSaveBar(state, inPane) },
        modifier = modifier,
    ) {
        CollectionForm(state)
    }
    DiscardChangesDialog(state)
}

@Composable
private fun CollectionSaveBar(state: EditGearCollectionState, inPane: Boolean) {
    ChangesSaveBar(state, onSave = { state.eventSink(EditGearCollectionEvent.Save) }, inPane = inPane)
}

@Composable
private fun ColumnScope.CollectionForm(state: EditGearCollectionState) {
    val enabled = state.enabled
    val send = state.eventSink
    var adding by remember { mutableStateOf(false) }
    var nameOpen by rememberSaveable { mutableStateOf(state.opensName) }
    SideEffect(state.nameMissing) { if (state.nameMissing) nameOpen = true }
    Column {
        AppSectionHeader(EditGearTexts.aboutTitle.string())
        AppStripCard {
            AppSummaryStrip(
                stringResource(Res.string.gear_change_name),
                EditGearTexts.nameSummary(state.name.text.toString(), state.notes.text.toString()).string(),
                isOpen = nameOpen,
                onToggle = { nameOpen = !nameOpen },
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        state.name,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.gear_collection_name),
                        enabled = enabled,
                        isError = state.nameMissing,
                        supportingText = if (state.nameMissing) stringResource(Res.string.gear_collection_name_required) else null,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.collectionName),
                    )
                    AppTextField(
                        state.notes,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.gear_collection_notes),
                        enabled = enabled,
                        inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.collectionNotes),
                    )
                }
            }
        }
        AppSectionFooter(stringResource(Res.string.gear_collections_help), Modifier.padding(top = 8.dp))
    }
    Column {
        AppSectionHeader(stringResource(Res.string.gear_collection_items))
        AppStripCard {
            if (state.members.isEmpty()) {
                Text(
                    stringResource(Res.string.gear_collection_empty),
                    Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Dragged into order by each row's handle (gear/gear-collections), the move sent once the row settles.
            ReorderableColumn(
                state.members,
                onSettle = { from, to -> if (from != to) send(EditGearCollectionEvent.Move(from, to)) },
                Modifier.fillMaxWidth(),
            ) { index, row, _ ->
                key(row.rkey) {
                    ReorderableItem {
                        Column {
                            if (index > 0) AppStripDivider()
                            MemberRow(row, index, last = state.members.lastIndex, enabled, send) {
                                PlatformIcon(
                                    AppIcon.DragHandle,
                                    null,
                                    Modifier.draggableHandle(enabled = enabled).clearAndSetSemantics {}.padding(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            AppStripDivider()
            if (state.canAdd) {
                AppAddRow(stringResource(Res.string.gear_collection_add_items), onClick = { adding = true }, enabled = enabled)
            } else {
                Text(
                    stringResource(Res.string.gear_collection_full),
                    Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    state.error?.let { ErrorText(it) }
    if (adding) {
        AddItemsSheet(
            state.others,
            onDismiss = { adding = false },
            onAdd = { rkeys ->
                adding = false
                send(EditGearCollectionEvent.Add(rkeys))
            },
        )
    }
}

/**
 * A member with its "…" menu (Move up, Move down and Remove, so a keyboard alone can reorder it) and its [handle] (the Reorderable item's
 * drag handle) after it. Move up and Move down are also its accessibility actions; the handle has no semantics of its own.
 */
@Composable
private fun MemberRow(
    row: GearRow,
    index: Int,
    last: Int,
    enabled: Boolean,
    send: (EditGearCollectionEvent) -> Unit,
    handle: @Composable () -> Unit,
) {
    val moveUp = stringResource(Res.string.gear_collection_move_up, row.name)
    val moveDown = stringResource(Res.string.gear_collection_move_down, row.name)
    val actions =
        listOfNotNull(
            CustomAccessibilityAction(moveUp) { true.also { send(EditGearCollectionEvent.Move(index, index - 1)) } }.takeIf { index > 0 },
            CustomAccessibilityAction(moveDown) { true.also { send(EditGearCollectionEvent.Move(index, index + 1)) } }
                .takeIf { index < last },
        )
    var menuOpen by remember { mutableStateOf(false) }
    val menu =
        listOfNotNull(
                AppMenuItem(stringResource(Res.string.gear_collection_menu_move_up)) {
                        send(EditGearCollectionEvent.Move(index, index - 1))
                    }
                    .takeIf { index > 0 },
                AppMenuItem(stringResource(Res.string.gear_collection_menu_move_down)) {
                        send(EditGearCollectionEvent.Move(index, index + 1))
                    }
                    .takeIf { index < last },
                AppMenuItem(stringResource(Res.string.gear_collection_menu_remove), destructive = true) {
                    send(EditGearCollectionEvent.Remove(row.rkey))
                },
            )
            .toImmutableList()
    GearRowItem(row, onOpen = null, Modifier.semantics { if (enabled) customActions = actions }, showRetired = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                AppIconButton(
                    AppIcon.More,
                    stringResource(Res.string.gear_collection_item_menu, row.name),
                    { menuOpen = true },
                    enabled = enabled,
                )
                AppMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, items = menu)
            }
            handle()
        }
    }
}

/** The athlete's other items to tick; Add adds the ticked ones in the order ticked. */
@Composable
private fun AddItemsSheet(others: ImmutableList<GearRow>, onDismiss: () -> Unit, onAdd: (ImmutableList<String>) -> Unit) {
    var ticked by remember { mutableStateOf(emptyList<String>()) }
    AppBottomSheet(onDismiss = onDismiss, sheetState = rememberAppSheetState()) {
        AppSheetHeader(
            title = stringResource(Res.string.gear_collection_add_items),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = onDismiss,
            confirmLabel = stringResource(Res.string.gear_collection_add_items_done),
            onConfirm = { onAdd(ticked.toImmutableList()) },
        )
        if (others.isEmpty()) {
            Text(
                stringResource(Res.string.gear_collection_no_more_items),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@AppBottomSheet
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(others, key = { it.rkey }) { row ->
                val checked = row.rkey in ticked
                GearRowItem(
                    row,
                    onOpen = null,
                    modifier = Modifier.clickable(role = Role.Checkbox) { ticked = if (checked) ticked - row.rkey else ticked + row.rkey },
                    showRetired = true,
                ) {
                    AppCheckbox(checked, onCheckedChange = null)
                }
            }
        }
    }
}
