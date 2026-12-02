package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_retry
import io.github.solcott.activitytracker.composeApp.resources.leave_confirm
import io.github.solcott.activitytracker.composeApp.resources.leave_confirm_label
import io.github.solcott.activitytracker.composeApp.resources.leave_intro
import io.github.solcott.activitytracker.composeApp.resources.leave_section_confirm
import io.github.solcott.activitytracker.composeApp.resources.leave_section_deleted
import io.github.solcott.activitytracker.composeApp.resources.leave_section_device
import io.github.solcott.activitytracker.composeApp.resources.leave_section_export
import io.github.solcott.activitytracker.composeApp.resources.leave_section_places
import io.github.solcott.activitytracker.composeApp.resources.leave_section_stays
import io.github.solcott.activitytracker.composeApp.resources.leave_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.leave_title
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Leave Activity Tracker (auth/leaving): what's deleted and what stays, the shared places that stay without the athlete's name, what this
 * device loses, the export and the grant, then a typed-handle confirmation; once the leave runs, only its progress.
 */
@CircuitInject(LeaveScreen::class, SessionScope::class)
@Composable
fun LeaveUi(state: LeaveState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    val run = state.run
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.leave_title),
                // A leave under way can't be left: the app shows only it until it's done.
                onBack = if (state.canGoBack) ({ state.eventSink(LeaveEvent.Back) }) else null,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (run != null) Progress(run, state.eventSink) else Summary(state)
        }
    }
}

@Composable
private fun Summary(state: LeaveState) {
    val body = MaterialTheme.typography.bodyMedium
    // What leaving deletes and keeps is listed in full: a destructive action's consequences are never folded (DESIGN.md "Explanations").
    Text(stringResource(Res.string.leave_intro, state.handle), Modifier.padding(horizontal = 16.dp), style = body)
    SettingsCard(stringResource(Res.string.leave_section_deleted)) { Bullets(LeaveTexts.deletedLines().toImmutableList(), bulletsPadding) }
    SettingsCard(stringResource(Res.string.leave_section_stays)) {
        Bullets(LeaveTexts.staysLines(state.handle).toImmutableList(), bulletsPadding)
    }
    SettingsCard(stringResource(Res.string.leave_section_places)) { Places(state.places) }
    DeviceWork(state)
    SettingsCard(stringResource(Res.string.leave_section_export)) { Export(state) }
    SettingsCard(stringResource(Res.string.leave_section_confirm)) { Confirm(state) }
}

/** Around a section's bullets. */
private val bulletsPadding = Modifier.padding(vertical = 12.dp)

@Composable
private fun Places(places: SharedPlacesSummary) {
    val body = MaterialTheme.typography.bodyMedium
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (places) {
            SharedPlacesSummary.Loading ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppProgressIndicator(small = true)
                    Text(LeaveTexts.places(places).first().string(), style = body)
                }
            is SharedPlacesSummary.Failed -> {
                ErrorText(places.error, style = body)
                LeaveTexts.places(places).forEach { Text(it.string(), style = body) }
            }
            is SharedPlacesSummary.Loaded -> LeaveTexts.places(places).forEach { Text(it.string(), style = body) }
        }
    }
}

@Composable
private fun DeviceWork(state: LeaveState) {
    if (!state.showsDeviceWork) return
    SettingsCard(stringResource(Res.string.leave_section_device)) {
        Bullets(LeaveTexts.deviceLines(state).toImmutableList(), bulletsPadding)
    }
}

@Composable
private fun Export(state: LeaveState) {
    val body = MaterialTheme.typography.bodyMedium
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val line = LeaveTexts.exportLine(state.export).string()
        if (state.export == LeaveExport.Running) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AppProgressIndicator(small = true)
                Text(line, style = body)
            }
        } else {
            Text(line, style = body)
        }
        LeaveTexts.exportControls(state).forEach { control ->
            ExportButton(control) {
                state.eventSink(
                    when (control.action) {
                        ExportAction.Export -> LeaveEvent.Export
                        ExportAction.Cancel -> LeaveEvent.CancelExport
                        ExportAction.Save -> LeaveEvent.SaveExport
                    },
                )
            }
        }
    }
}

@Composable
private fun Confirm(state: LeaveState) {
    val body = MaterialTheme.typography.bodyMedium
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.needsSignInAgain) {
            SignInAgainNoticeUi(
                SignInAgainNotice(UiError(UiError.Kind.SignInAgain), offersSignInAgain = true),
                { state.eventSink(LeaveEvent.SignInAgain) },
                more = stringResource(Res.string.leave_sign_in_again),
            )
        } else {
            AppTextField(
                state = state.confirmHandle,
                label = stringResource(Res.string.leave_confirm_label, state.handle),
                lineLimits = TextFieldLineLimits.SingleLine,
                enabled = !state.starting,
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        state.error?.let { ErrorText(it, style = body) }
        if (state.starting) {
            AppProgressIndicator(small = true)
        } else if (!state.needsSignInAgain) {
            AppDestructiveButton(onClick = { state.eventSink(LeaveEvent.Leave) }, enabled = state.canLeave) {
                Text(stringResource(Res.string.leave_confirm))
            }
        }
        AppSecondaryButton(onClick = { state.eventSink(LeaveEvent.Back) }, enabled = !state.starting) {
            Text(stringResource(Res.string.action_cancel))
        }
    }
}

@Composable
private fun Progress(run: LeaveRun, eventSink: (LeaveEvent) -> Unit) {
    val body = MaterialTheme.typography.bodyMedium
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val error = run.error
        if (error == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AppProgressIndicator(small = true)
                Text(LeaveTexts.step(run).string(), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            ErrorText(error, style = MaterialTheme.typography.titleMedium)
        }
        LeaveTexts.recordsDeleted(run)?.let { Text(it.string(), style = body) }
        LeaveTexts.paused(run)?.let { Text(it.string(), style = body) }
        Text(LeaveTexts.runNote(run).string(), style = body)
        if (error != null) {
            AppButton(onClick = { eventSink(LeaveEvent.Retry) }) { Text(stringResource(Res.string.action_retry)) }
        }
    }
}
