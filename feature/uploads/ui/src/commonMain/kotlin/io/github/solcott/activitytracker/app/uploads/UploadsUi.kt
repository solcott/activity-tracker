package io.github.solcott.activitytracker.app.uploads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppListSectionTitle
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.uploads_by_month
import io.github.solcott.activitytracker.composeApp.resources.uploads_cancel_confirm
import io.github.solcott.activitytracker.composeApp.resources.uploads_cancel_message
import io.github.solcott.activitytracker.composeApp.resources.uploads_cancel_rest
import io.github.solcott.activitytracker.composeApp.resources.uploads_cancel_rest_title
import io.github.solcott.activitytracker.composeApp.resources.uploads_cancel_title
import io.github.solcott.activitytracker.composeApp.resources.uploads_clear
import io.github.solcott.activitytracker.composeApp.resources.uploads_clear_description
import io.github.solcott.activitytracker.composeApp.resources.uploads_empty
import io.github.solcott.activitytracker.composeApp.resources.uploads_finished
import io.github.solcott.activitytracker.composeApp.resources.uploads_import_activities
import io.github.solcott.activitytracker.composeApp.resources.uploads_imports_paused
import io.github.solcott.activitytracker.composeApp.resources.uploads_keep
import io.github.solcott.activitytracker.composeApp.resources.uploads_needs_you
import io.github.solcott.activitytracker.composeApp.resources.uploads_open_only
import io.github.solcott.activitytracker.composeApp.resources.uploads_pause_imports
import io.github.solcott.activitytracker.composeApp.resources.uploads_refused_other
import io.github.solcott.activitytracker.composeApp.resources.uploads_resume_imports
import io.github.solcott.activitytracker.composeApp.resources.uploads_title
import io.github.solcott.activitytracker.composeApp.resources.uploads_uploading_now
import io.github.solcott.activitytracker.composeApp.resources.uploads_yours
import io.github.solcott.activitytracker.data.activity.ImportSaveStatus
import io.github.solcott.activitytracker.data.activity.UploadImport
import io.github.solcott.activitytracker.data.activity.UploadItem
import io.github.solcott.activitytracker.data.activity.UploadQueueView
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The upload queue (data/upload-queue): pauses and time left, the item uploading now, the athlete's own items, each import's group, the
 * finished items and the refused other changes. Waiting and refused items can be cancelled, which asks first.
 */
@CircuitInject(UploadsScreen::class, SessionScope::class)
@Composable
fun UploadsUi(state: UploadsState, modifier: Modifier = Modifier) {
    ListScreen(
        title = stringResource(Res.string.uploads_title),
        onBack = { state.eventSink(UploadsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadUploads,
        onRetry = { state.eventSink(UploadsEvent.Retry) },
        modifier = modifier,
        actions = {
            if (state.showsClear) {
                val description = stringResource(Res.string.uploads_clear_description)
                AppTextButton(
                    onClick = { state.eventSink(UploadsEvent.ClearFinished) },
                    Modifier.semantics { contentDescription = description },
                    enabled = state.canClear,
                ) {
                    Text(stringResource(Res.string.uploads_clear))
                }
            }
        },
    ) { view ->
        queueItems(state, view)
    }
    Confirmations(state)
}

private fun LazyListScope.queueItems(state: UploadsState, view: UploadQueueView) {
    item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadUploads, onRetry = { state.eventSink(UploadsEvent.Retry) }) }
    banners(state, view)
    view.current?.let { current ->
        header("current", Res.string.uploads_uploading_now)
        item(key = "current:${current.id}", contentType = "upload") { ItemRow(current, first = true, state) }
    }
    if (view.own.isNotEmpty()) {
        header("own", Res.string.uploads_yours)
        itemRows(view.own, "own", state)
    }
    view.imports.forEach { group -> importGroup(group, state) }
    if (view.finished.isNotEmpty()) {
        header("finished", Res.string.uploads_finished)
        itemRows(view.finished, "finished", state)
    }
    if (view.refusedOther.isNotEmpty()) {
        header("refusedOther", Res.string.uploads_refused_other)
        itemsIndexed(view.refusedOther, key = { _, row -> "refused:${row.holdKey}" }, contentType = { _, _ -> "refused" }) { index, change
            ->
            RefusedChangeRow(change, first = index == 0, state)
        }
    }
    if (view.isEmpty) {
        item(key = "empty") { EmptyListText(stringResource(Res.string.uploads_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The pauses, the time left, the changes counted but not listed, where uploads go on, and why the last action failed. */
private fun LazyListScope.banners(state: UploadsState, view: UploadQueueView) {
    errorItem(state.error)
    if (state.importsPaused) {
        item(key = "paused") {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.uploads_imports_paused), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                AppSecondaryButton(onClick = { state.eventSink(UploadsEvent.ResumeImports) }, enabled = !state.changingPause) {
                    Text(stringResource(Res.string.uploads_resume_imports))
                }
            }
        }
    } else if (state.showsPauseImports) {
        item(key = "pause") {
            AppSecondaryButton(
                onClick = { state.eventSink(UploadsEvent.PauseImports) },
                Modifier.padding(vertical = 4.dp),
                enabled = !state.changingPause,
            ) {
                Text(stringResource(Res.string.uploads_pause_imports))
            }
        }
    }
    if (state.serverPausedUntil != null) item(key = "serverPaused") { serverPaused(state)?.let { Note(it) } }
    UploadsTexts.timeLeft(state)?.let { left -> item(key = "timeLeft") { Note(left.string()) } }
    UploadsTexts.routeCopies(view)?.let { copies -> item(key = "routeCopies") { Note(copies.string()) } }
    UploadsTexts.otherChanges(view)?.let { changes -> item(key = "otherChanges") { Note(changes.string()) } }
    if (state.isOpenOnly) item(key = "openOnly") { Note(stringResource(Res.string.uploads_open_only)) }
}

/** [rows], each keyed under [key]; the first has no hairline over it when they open their group ([opensGroup]). */
private fun LazyListScope.itemRows(rows: List<UploadItem>, key: String, state: UploadsState, opensGroup: Boolean = true) {
    itemsIndexed(rows, key = { _, row -> "$key:${row.id}" }, contentType = { _, _ -> "upload" }) { index, item ->
        ItemRow(item, first = index == 0 && opensGroup, state)
    }
}

private fun LazyListScope.header(key: String, title: StringResource) {
    item(key = "header:$key", contentType = "header") { AppListSectionTitle(stringResource(title)) }
}

/**
 * An import (data/upload-queue, An import leads with its count): its name and when it was saved; how many are uploaded, larger than its
 * label, with a bar; what needs the athlete (refused activities with Send again, skipped ones and why); its progress by month; its
 * activities (the first [UploadsState.IMPORT_PREVIEW] until Show all, then its finished ones); and Cancel the rest last.
 */
private fun LazyListScope.importGroup(group: UploadImport, state: UploadsState) {
    item(key = "import:${group.id}") { ImportHeader(group) }
    if (UploadImportTexts.showsNeedsYou(group)) {
        item(key = "import:${group.id}:needs") {
            Column(Modifier.padding(top = 12.dp)) {
                Text(stringResource(Res.string.uploads_needs_you), style = MaterialTheme.typography.titleSmall)
                UploadImportTexts.skipped(group)?.let { Detail(it.string()) }
            }
        }
        itemRows(UploadImportTexts.needsYou(group), "import:${group.id}:needs", state)
    }
    if (UploadImportTexts.showsByMonth(group)) {
        item(key = "import:${group.id}:months") {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.uploads_by_month), style = MaterialTheme.typography.titleSmall)
                UploadImportTexts.months(group).forEach { MonthRow(it) }
            }
        }
    }
    val live = state.listedLive(group)
    if (state.showsActivitiesHeading(group)) {
        item(key = "import:${group.id}:activities") {
            Text(
                stringResource(Res.string.uploads_import_activities),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
    itemRows(live, "import:${group.id}", state)
    if (state.showsShowAll(group)) {
        item(key = "import:${group.id}:showAll") {
            AppTextButton(onClick = { state.eventSink(UploadsEvent.ShowAll(group.id)) }, Modifier.flushStart()) {
                Text(UploadImportTexts.showAll(group).string())
            }
        }
    }
    itemRows(group.finished, "import:${group.id}:finished", state, opensGroup = live.isEmpty())
    if (state.offersCancelRest(group)) {
        item(key = "import:${group.id}:cancelRest") {
            val description = UploadImportTexts.cancelRest(group).string()
            AppTextButton(
                onClick = { state.eventSink(UploadsEvent.CancelRest(group.id)) },
                Modifier.flushStart().semantics { contentDescription = description },
                enabled = !state.isBusy(group.id),
            ) {
                Text(stringResource(Res.string.uploads_cancel_rest), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ImportHeader(group: UploadImport) {
    Column(Modifier.fillMaxWidth().padding(top = PageRhythm.SectionGap, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppGroupHeader(UploadImportTexts.source(group.source).string(), top = 0.dp, inset = 0.dp, gap = 0.dp)
        Detail(saved(group))
        UploadImportTexts.saveStatus(group)?.let { save ->
            Text(
                save.string(),
                color = if (group.save is ImportSaveStatus.Stopped) MaterialTheme.colorScheme.error else Color.Unspecified,
            )
        }
        // The count leads, larger than its label (DESIGN.md "Decisions lead"; data/upload-queue).
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                UploadImportTexts.uploadedCount(group).string(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                UploadImportTexts.uploadedOf(group).string(),
                Modifier.padding(bottom = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(UploadImportTexts.fraction(group))
    }
}

/** A month of an import: its name, how it stands, and a thin bar. */
@Composable
private fun MonthRow(month: UploadMonth) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(UploadImportTexts.monthName(month).string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                UploadImportTexts.monthState(month).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (month.hasRefused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(month.fraction, height = 4.dp)
    }
}

/** A determinate bar in ink on the outline variant: a status, so never violet (DESIGN.md "The Status Is Ink Rule"). */
@Composable
private fun ProgressBar(fraction: Float, height: Dp = 6.dp) {
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface),
        )
    }
}

@Composable
private fun Confirmations(state: UploadsState) {
    state.confirmingCancel?.let { rkey ->
        AppConfirmDialog(
            title = stringResource(Res.string.uploads_cancel_title),
            message = stringResource(Res.string.uploads_cancel_message),
            confirmLabel = stringResource(Res.string.uploads_cancel_confirm),
            destructive = true,
            onConfirm = {
                state.eventSink(UploadsEvent.ConfirmCancel(rkey))
            },
            onDismiss = { state.eventSink(UploadsEvent.Dismiss) },
            cancelLabel = stringResource(Res.string.uploads_keep),
        )
    }
    state.confirmingCancelRest?.let { batchId ->
        AppConfirmDialog(
            title = stringResource(Res.string.uploads_cancel_rest_title),
            message = UploadsTexts.cancelRestMessage(state).string(),
            confirmLabel = stringResource(Res.string.uploads_cancel_rest),
            destructive = true,
            onConfirm = {
                state.eventSink(UploadsEvent.ConfirmCancelRest(batchId))
            },
            onDismiss = { state.eventSink(UploadsEvent.Dismiss) },
            cancelLabel = stringResource(Res.string.uploads_keep),
        )
    }
}
