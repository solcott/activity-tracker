package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_delete
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_delete_message
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_delete_title
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_empty
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_items
import io.github.solcott.activitytracker.composeApp.resources.gear_page_edit
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * A gear collection (gear-redesign): the name as the title, its notes under an Items heading, then a card of its items in the athlete's
 * order, retired ones badged; Edit in the bar and Delete collection, outlined, at the end.
 */
@CircuitInject(GearCollectionScreen::class, SessionScope::class)
@Composable
fun GearCollectionUi(state: GearCollectionState, modifier: Modifier = Modifier) {
    val enabled = state.actionsEnabled
    val retry = { state.eventSink(GearCollectionEvent.Retry) }
    ListScreen(
        title = state.title.string(),
        onBack = { state.eventSink(GearCollectionEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadGearCollection,
        onRetry = retry,
        modifier = modifier,
        actions = {
            if (state.showsActions) {
                AppTextButton(onClick = { state.eventSink(GearCollectionEvent.Edit) }, enabled = enabled) {
                    Text(stringResource(Res.string.gear_page_edit))
                }
            }
        },
    ) { detail ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGearCollection, onRetry = retry) }
        errorItem(state.error)
        item(key = "items") {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                AppSectionHeader(stringResource(Res.string.gear_collection_items), help = detail.notes)
                AppStripCard {
                    if (detail.members.isEmpty()) {
                        Text(
                            stringResource(Res.string.gear_collection_empty),
                            Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    detail.members.forEachIndexed { index, row ->
                        if (index > 0) AppStripDivider()
                        GearRowItem(row, onOpen = { state.eventSink(GearCollectionEvent.Open(row.rkey)) }, showRetired = true)
                    }
                }
            }
        }
        if (state.showsActions) {
            item(key = "delete") {
                AppDestructiveButton(
                    onClick = { state.eventSink(GearCollectionEvent.Delete) },
                    Modifier.padding(top = 24.dp),
                    enabled = enabled,
                ) {
                    Text(stringResource(Res.string.gear_collection_delete))
                }
            }
        }
    }
    if (state.confirmingDelete) {
        AppAlertDialog(
            title = stringResource(Res.string.gear_collection_delete_title),
            message = stringResource(Res.string.gear_collection_delete_message),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.gear_collection_delete), destructive = true) {
                        state.eventSink(GearCollectionEvent.ConfirmDelete)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(GearCollectionEvent.DismissDelete) },
        )
    }
}
