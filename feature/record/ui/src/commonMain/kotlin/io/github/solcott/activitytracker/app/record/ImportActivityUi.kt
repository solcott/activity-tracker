package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.detail.ITEM_GAP
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.PublishBar
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.ScrollbarBox
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.rememberMovable
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toImportSource
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.training.ThresholdChange
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(ImportActivityScreen::class, SessionScope::class)
@Composable
fun ImportActivityUi(state: ImportActivityState, modifier: Modifier = Modifier) {
    // Unfiltered: Android and iOS have no MIME type or UTType for .fit, so an extension filter hides the files. The presenter checks them.
    // Each picked file is read a range at a time, never whole: an account export can be gigabytes.
    val pick =
        rememberFilePickerLauncher(type = FileKitType.File(), mode = FileKitMode.Multiple()) { files ->
            if (!files.isNullOrEmpty()) {
                state.eventSink(ImportActivityEvent.FilesPicked(files.map { it.toImportSource() }.toImmutableList()))
            }
        }
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    val preview = state.preview
    val defaultTitle = state.defaultTitle?.let { defaultTitleLabel(it) }
    val save = { state.eventSink(ImportActivityEvent.Save(defaultTitle)) }
    // The form and save panel move between the narrow column and the wide layout rather than starting again, so crossing 840dp keeps an
    // open strip, the gear sheet and what has focus; the preview's scroll is one state for both layouts.
    val form = rememberMovable { p: ImportPreview -> ImportForm(state, p) }
    val savePanel = rememberMovable { onSave: (() -> Unit)? -> SavePanel(state, onSave) }
    val scroll = rememberScrollState()
    val layout = remember(form, savePanel, scroll) { ImportLayout(form, savePanel, scroll) }
    WithWindowWidth(modifier) { width ->
        // Below 840dp the save panel follows the preview, so Save stays in reach, in a bottom bar.
        val wide = width == WindowWidth.Expanded
        // Once saved, the after-save panel replaces the form, and Save with it.
        val pinnedSave = state.showsSave && !wide
        // Compare is a page over the import (D2), except in a wide batch, whose side pane holds it (D9). The import stays composed under
        // it, hidden, so closing Compare comes back to the same scroll, open strips and fields.
        val compare = state.compare?.takeUnless { wide && state.panel == ImportPanel.Batch }
        val covered = if (compare != null) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier
        MentionHost(state.details?.mentions) {
            AppScaffold(
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection).then(covered),
                topBar = {
                    AppTopBar(
                        title = ImportActivityTexts.title(state.addsRecording).string(),
                        onBack = { state.eventSink(ImportActivityEvent.Back) },
                        scrollBehavior = scrollBehavior,
                    )
                },
                bottomBar = {
                    when {
                        pinnedSave -> PublishBar(state, onPublish = save, descriptions = state.details?.descriptions)
                        state.panel == ImportPanel.Batch -> state.batch?.let { BatchSaveBar(state, it) }
                    }
                },
            ) { padding ->
                when (state.panel) {
                    ImportPanel.AfterImport -> AfterImportPanel(checkNotNull(state.afterImport), state.eventSink, padding)
                    ImportPanel.Saved -> SavedSuggestions(state.batchSaved, state.savedSuggestions, state.eventSink, padding)
                    ImportPanel.Batch -> BatchContent(state, checkNotNull(state.batch), padding, pick::launch, wide)
                    ImportPanel.Preview ->
                        if (wide) WidePreview(state, checkNotNull(preview), padding, save, pick::launch, layout)
                        else NarrowContent(state, padding, width, pick::launch, layout)
                    ImportPanel.Pick -> NarrowContent(state, padding, width, pick::launch, layout)
                }
            }
        }
        compare?.let { DuplicateComparePage(it, state.eventSink) }
    }
}

/** Under 840dp: one scrolling column, the preview then the save panel, Save pinned by the scaffold. */
@Composable
private fun NarrowContent(
    state: ImportActivityState,
    padding: PaddingValues,
    width: WindowWidth,
    onPick: () -> Unit,
    layout: ImportLayout,
) {
    ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(ITEM_GAP), state = layout.scroll) {
        PickSection(state, onPick)
        val preview = state.preview
        if (preview != null) {
            PreviewContent(state, preview)
            layout.form(preview)
            layout.savePanel(null)
            PreviewRest(state.page, medium = width == WindowWidth.Medium)
        }
    }
}

/** From 840dp: the preview, scrolling on its own, with the save panel and Save beside it. */
@Composable
@Suppress("LongParameterList") // The page's state, where it sits, its two actions and what moves between layouts.
private fun WidePreview(
    state: ImportActivityState,
    preview: ImportPreview,
    padding: PaddingValues,
    save: () -> Unit,
    onPick: () -> Unit,
    layout: ImportLayout,
) {
    val previewScroll = layout.scroll
    val panelScroll = rememberScrollState()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
        ScrollbarBox(previewScroll, Modifier.weight(1f, fill = false).widthIn(max = PREVIEW_MAX_WIDTH), contentPadding = padding) {
            Column(
                Modifier.verticalScroll(previewScroll).padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
            ) {
                PickSection(state, onPick)
                PreviewContent(state, preview)
                layout.form(preview)
                PreviewRest(state.page, medium = true)
            }
        }
        ScrollbarBox(panelScroll, Modifier.width(SAVE_PANEL_WIDTH), contentPadding = padding) {
            Column(Modifier.verticalScroll(panelScroll).padding(padding).padding(16.dp)) { layout.savePanel(save) }
        }
    }
}

/** What both layouts place: the form and save panel, each one composition that moves between them, and the preview's scroll. */
@Stable
internal class ImportLayout(
    val form: @Composable (ImportPreview) -> Unit,
    val savePanel: @Composable ((() -> Unit)?) -> Unit,
    val scroll: ScrollState,
)

/** Picking files, and how reading them went: progress and Cancel while they're read. */
@Composable
internal fun PickSection(state: ImportActivityState, onPick: () -> Unit, modifier: Modifier = Modifier) {
    val shared = state.shared
    if (shared != null) {
        SharedImportCard(state, shared, modifier)
        return
    }
    val picked = state.picked
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        val enabled = !state.reading && !state.saving
        val pick = @Composable { Text(ImportActivityTexts.pick(picked).string()) }
        // Before anything is picked, choosing files is the screen's one act, with what it reads under it; after, Save is, so choosing
        // others steps back to outlined (DESIGN.md "Create actions").
        if (!picked) {
            AppButton(onClick = onPick, enabled = enabled) { pick() }
            Text(
                ImportActivityTexts.hint.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            AppSecondaryButton(onClick = onPick, enabled = enabled) { pick() }
        }
        if (state.reading) {
            AppProgressIndicator()
            Text(ImportActivityTexts.reading(state.readProgress).string())
            AppTextButton(onClick = { state.eventSink(ImportActivityEvent.CancelReading) }) { Text(ImportActivityTexts.cancel.string()) }
        }
        // Before a file is read an error is reading's; after, one file's saving, at the top of the page as the edit forms show theirs. A
        // batch's shows under its bar.
        // A save refused for a permission the session lacks offers Sign in again; any other failure is the error's text.
        if (state.panel != ImportPanel.Batch)
            (state.signInAgainNotice?.let { SignInAgainNoticeUi(it, { state.eventSink(ImportActivityEvent.SignInAgain) }) }
                ?: state.error?.let { ErrorText(it) })
        if (!picked) {
            state.savingImport?.let { SavingImportCard(it) { state.eventSink(ImportActivityEvent.Saved.ViewUploads) } }
            state.stoppedImports.forEach { stopped ->
                StoppedImportNotice(stopped) { state.eventSink(ImportActivityEvent.StoppedImportDismissed(stopped.batchId)) }
            }
        }
        if (picked && state.originalTooLarge) {
            Text(ImportActivityTexts.originalTooLarge.string(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Another app's shared workout being brought in, in place of picking files (feed/formy-adoption): the app it came from, what bringing it in
 * does, why it holds only its summary when it does, and reading it or why it couldn't be read.
 */
@Composable
private fun SharedImportCard(state: ImportActivityState, shared: SharedImport, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
            Text(ImportActivityTexts.sharedFrom(shared).string(), style = MaterialTheme.typography.titleMedium)
            Text(ImportActivityTexts.sharedExplained.string(), style = MaterialTheme.typography.bodyMedium)
            shared.note?.let { Text(ImportActivityTexts.sharedNote(it).string(), style = MaterialTheme.typography.bodySmall) }
            if (shared.loading) {
                AppProgressIndicator()
                Text(ImportActivityTexts.sharedReading.string())
            }
            // Once it's read, errors are saving's, shown by Save.
            val error = state.error
            if (state.preview == null && error != null) {
                ErrorRetryRow(error, onRetry = { state.eventSink(ImportActivityEvent.RetryShared) })
            }
        }
    }
}

/**
 * What saving also does beyond the shared form (above it in [ImportForm]): threshold changes, gear the sensors matched twice and new
 * devices to add as gear; under the publish bar (DESIGN.md "Save bar") at the top of the side pane when [save] is given.
 */
@Composable
private fun SavePanel(state: ImportActivityState, save: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        if (save != null && state.preview != null)
            PublishBar(state, onPublish = save, inPane = true, descriptions = state.details?.descriptions)
        if (state.thresholdChanges.isNotEmpty()) ThresholdChanges(state.thresholdChanges)
        state.gear?.let { GearConflicts(it.conflicts) }
        NewDevicesForm(state.newDevices, enabled = !state.saving)
    }
}

private val SAVE_PANEL_WIDTH = 380.dp
private val PREVIEW_MAX_WIDTH = 900.dp

/** The thresholds saving updates from the device's settings: "FTP: 231 → 240 W", or "Run · FTP: …" for a sport's override. */
@Composable
private fun ThresholdChanges(changes: ImmutableList<ThresholdChange>, modifier: Modifier = Modifier) {
    AppBanner(AppBannerTone.Info, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(ImportActivityTexts.thresholdsHeading.string(), style = MaterialTheme.typography.titleSmall)
            changes.forEach { change -> Text(ImportActivityTexts.thresholdChange(change).string()) }
        }
    }
}

/** "Morning Mountain Bike Ride". */
@Composable internal fun defaultTitleLabel(title: DefaultTitle): String = ImportActivityTexts.defaultTitle(title).string()
