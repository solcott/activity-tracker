package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.ArchiveHandOffResult
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.errorText
import io.github.solcott.activitytracker.app.ui.rememberArchiveHandOff
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.account_did
import io.github.solcott.activitytracker.composeApp.resources.account_handle
import io.github.solcott.activitytracker.composeApp.resources.account_leave_summary
import io.github.solcott.activitytracker.composeApp.resources.account_section_export
import io.github.solcott.activitytracker.composeApp.resources.account_section_identity
import io.github.solcott.activitytracker.composeApp.resources.account_section_leave
import io.github.solcott.activitytracker.composeApp.resources.account_section_managed
import io.github.solcott.activitytracker.composeApp.resources.account_section_sign_in
import io.github.solcott.activitytracker.composeApp.resources.account_server
import io.github.solcott.activitytracker.composeApp.resources.account_sign_out_forget
import io.github.solcott.activitytracker.composeApp.resources.account_technical_details
import io.github.solcott.activitytracker.composeApp.resources.account_title
import io.github.solcott.activitytracker.composeApp.resources.action_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.export_data_keep_open
import io.github.solcott.activitytracker.composeApp.resources.leave_title
import io.github.solcott.activitytracker.composeApp.resources.profile_sign_out
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The Account page (auth/account-page): the account and the server hosting it, its DID folded under Technical details, whether the sign-in
 * is up to date, where the password and deleting the account live, and sign out, which asks first when work is still pending on this
 * device.
 */
@CircuitInject(AccountScreen::class, SessionScope::class)
@Composable
fun AccountUi(state: AccountState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.account_title),
                onBack = { state.eventSink(AccountEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Identity(state)
            SettingsGroup(stringResource(Res.string.account_section_sign_in)) { Grant(state) }
            SettingsGroup(stringResource(Res.string.account_section_managed)) {
                Explanation(AccountTexts.managedExplanation(state.pdsHost), Modifier.padding(vertical = 12.dp))
            }
            SettingsGroup(stringResource(Res.string.account_section_export)) { ExportSection(state) }
            SettingsGroup(null) {
                AppListRow(
                    stringResource(Res.string.profile_sign_out),
                    onClick = { state.eventSink(AccountEvent.SignOut()) },
                    enabled = !state.ending,
                    placement = HighlightPlacement.Fill,
                )
                AppStripDivider()
                // Signs out the same way, then stops offering the account at sign-in on this device (auth/handle-typeahead).
                AppListRow(
                    stringResource(Res.string.account_sign_out_forget),
                    onClick = { state.eventSink(AccountEvent.SignOut(forget = true)) },
                    enabled = !state.ending,
                    placement = HighlightPlacement.Fill,
                )
            }
            // Apart from Sign out and from the server's page, where the account itself is deleted (auth/leaving).
            SettingsGroup(stringResource(Res.string.account_section_leave)) {
                AppListRow(
                    stringResource(Res.string.leave_title),
                    summary = stringResource(Res.string.account_leave_summary, state.handle),
                    onClick = { state.eventSink(AccountEvent.Leave) },
                    enabled = !state.ending,
                    placement = HighlightPlacement.Fill,
                    trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                )
            }
        }
    }
    state.confirming?.let { EndDialog(it, state.eventSink) }
}

/** The data export (auth/data-export): what it holds, then its progress, or the finished archive to save. */
@Composable
private fun ExportSection(state: AccountState) {
    val handOff = rememberArchiveHandOff { result ->
        when (result) {
            ArchiveHandOffResult.Saved -> state.eventSink(AccountEvent.ExportSaved)
            ArchiveHandOffResult.Failed -> state.eventSink(AccountEvent.ExportSaveFailed)
            ArchiveHandOffResult.Dismissed -> Unit
        }
    }
    val body = MaterialTheme.typography.bodyMedium
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val export = state.export
        AccountTexts.exportExplanation(export)?.let { Explanation(it) }
        val lines = AccountTexts.exportLines(export)
        if (export is DataExportStatus.Running) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AppProgressIndicator(small = true)
                Text(AccountTexts.running(export).string(), style = body)
            }
            if (LocalUiPlatform.current == UiPlatform.Web) Text(stringResource(Res.string.export_data_keep_open), style = body)
        } else {
            lines.forEach { Text(it.string(), style = body) }
        }
        AccountTexts.exportControls(export).forEach { control ->
            ExportButton(control) {
                when (control.action) {
                    ExportAction.Export -> state.eventSink(AccountEvent.Export)
                    ExportAction.Cancel -> state.eventSink(AccountEvent.CancelExport)
                    ExportAction.Save -> (export as? DataExportStatus.Ready)?.let { handOff(it.archive) }
                }
            }
        }
        state.exportError?.let { Text(errorText(it), style = body, color = MaterialTheme.colorScheme.error) }
    }
}

/** An export step's button: the primary one filled, the others outlined. */
@Composable
internal fun ExportButton(control: ExportControl, onClick: () -> Unit) {
    if (control.primary) AppButton(onClick = onClick, enabled = control.enabled) { Text(control.label.string()) }
    else AppSecondaryButton(onClick = onClick, enabled = control.enabled) { Text(control.label.string()) }
}

@Composable
private fun Identity(state: AccountState) {
    // Compose's newer clipboard API has no common way to build a plain-text entry yet; this one still works on every target.
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var technicalOpen by rememberSaveable { mutableStateOf(false) }
    SettingsGroup(stringResource(Res.string.account_section_identity), first = true) {
        AccountHeader(state.avatar, state.accountName, state.handle, Modifier.fillMaxWidth().padding(vertical = 12.dp))
        AppStripDivider()
        AppListRow(stringResource(Res.string.account_handle), summary = state.handle, placement = HighlightPlacement.Fill)
        AppStripDivider()
        AppListRow(stringResource(Res.string.account_server), summary = state.pdsHost, placement = HighlightPlacement.Fill)
        AppStripDivider()
        // The DID, which few athletes need, folded away as the account's ID (auth/account-page).
        AppSummaryStrip(stringResource(Res.string.account_technical_details), null, technicalOpen, { technicalOpen = !technicalOpen }) {
            AppListRow(
                stringResource(Res.string.account_did),
                summary = state.did,
                placement = HighlightPlacement.Fill,
                trailing = {
                    AppSecondaryButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(state.did))
                            copied = true
                        },
                    ) {
                        Text(AccountTexts.didCopy(copied).string())
                    }
                },
            )
        }
    }
}

@Composable
private fun Grant(state: AccountState) {
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(AccountTexts.signIn(state.grant).string(), style = MaterialTheme.typography.bodyMedium)
        AccountTexts.missingFeatures(state.grant).takeIf { it.isNotEmpty() }?.let { Bullets(it.toImmutableList()) }
        if (state.offersSignInAgain) {
            AppSecondaryButton(onClick = { state.eventSink(AccountEvent.SignInAgain) }, enabled = !state.ending) {
                Text(stringResource(Res.string.action_sign_in_again))
            }
        }
    }
}

@Composable
private fun EndDialog(ending: EndingSession, eventSink: (AccountEvent) -> Unit) {
    AppConfirmDialog(
        title = AccountTexts.endTitle(ending).string(),
        message = AccountTexts.endMessage(ending).string(),
        confirmLabel = AccountTexts.endAction(ending).string(),
        destructive = true,
        onConfirm = {
            eventSink(AccountEvent.Confirm(ending.signInAgain, ending.forget))
        },
        onDismiss = { eventSink(AccountEvent.Dismiss) },
    )
}
