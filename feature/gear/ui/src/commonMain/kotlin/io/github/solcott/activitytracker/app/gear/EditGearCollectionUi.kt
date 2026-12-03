package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.edit_discard
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_message
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_title
import io.github.solcott.activitytracker.composeApp.resources.gear_change_name
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_add_items
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_add_items_done
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_empty
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_full
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_items
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_move_down
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_move_up
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_name
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_name_required
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_no_more_items
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_notes
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_remove
import io.github.solcott.activitytracker.composeApp.resources.gear_collections_help
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The collection form (gear-redesign): About it (Name and notes, one strip, open on a new collection), then Items, a card of its members
 * moved or removed in place with Add items at its end, and Save in [AppSaveBar] naming what changed: at the bottom, or at the top of the
 * side pane from Expanded. Back asks before dropping changes.
 */
@CircuitInject(EditGearCollectionScreen::class, SessionScope::class)
@Composable
fun EditGearCollectionUi(state: EditGearCollectionState, modifier: Modifier = Modifier) {
    WithWindowWidth(modifier) { width ->
        val wide = width == WindowWidth.Expanded
        val scrollBehavior = rememberAppTopBarScrollBehavior()
        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                AppTopBar(
                    title = state.title.string(),
                    onBack = { state.eventSink(EditGearCollectionEvent.Back) },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = { if (!wide && state.showsSave) CollectionSaveBar(state, inPane = false) },
        ) { padding ->
            val retry = { state.eventSink(EditGearCollectionEvent.Retry) }
            ContentStateLayout(state.content, UiError.Kind.LoadGearCollection, retry, contentPadding = padding) {
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        ReadableScrollColumn(padding, Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CollectionForm(state)
                        }
                        Column(Modifier.width(SidePaneWidth).fillMaxHeight().padding(padding).padding(16.dp)) {
                            CollectionSaveBar(state, inPane = true)
                        }
                    }
                } else {
                    ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) { CollectionForm(state) }
                }
            }
        }
    }
    if (state.confirmDiscard) {
        AppAlertDialog(
            title = stringResource(Res.string.edit_discard_title),
            message = stringResource(Res.string.edit_discard_message),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.edit_discard), destructive = true) {
                        state.eventSink(EditGearCollectionEvent.Discard)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(EditGearCollectionEvent.KeepEditing) },
        )
    }
}

@Composable
private fun CollectionSaveBar(state: EditGearCollectionState, inPane: Boolean) {
    AppSaveBar(
        title = state.changesTitle.string(),
        line = state.changesLine.string(),
        saveLabel = LabelText.save(state.saving).string(),
        onSave = { state.eventSink(EditGearCollectionEvent.Save) },
        enabled = state.canSave,
        inPane = inPane,
    )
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
            state.members.forEachIndexed { index, row ->
                if (index > 0) AppStripDivider()
                MemberRow(row, index, last = state.members.lastIndex, enabled = enabled, send = send)
            }
            AppStripDivider()
            if (state.canAdd) {
                ActionRow(stringResource(Res.string.gear_collection_add_items), onClick = { adding = true }, enabled = enabled)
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

/** A member with buttons to move it up or down and to remove it. */
@Composable
private fun MemberRow(row: GearRow, index: Int, last: Int, enabled: Boolean, send: (EditGearCollectionEvent) -> Unit) {
    GearRowItem(row, onOpen = null, showRetired = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(
                AppIcon.ChevronUp,
                stringResource(Res.string.gear_collection_move_up, row.name),
                { send(EditGearCollectionEvent.Move(index, index - 1)) },
                enabled = enabled && index > 0,
            )
            AppIconButton(
                AppIcon.ChevronDown,
                stringResource(Res.string.gear_collection_move_down, row.name),
                { send(EditGearCollectionEvent.Move(index, index + 1)) },
                enabled = enabled && index < last,
            )
            AppIconButton(
                AppIcon.Close,
                stringResource(Res.string.gear_collection_remove, row.name),
                { send(EditGearCollectionEvent.Remove(row.rkey)) },
                enabled = enabled,
            )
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
